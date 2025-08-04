const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { validationResult } = require('express-validator');
const db = require('../utils/database');
let redis;
try {
  redis = require('../utils/redis');
} catch (error) {
  console.log('Redis not available, continuing without Redis');
  redis = null;
}
const logger = require('../utils/logger');

const JWT_SECRET = process.env.JWT_SECRET || 'your-secret-key';
const JWT_EXPIRES_IN = process.env.JWT_EXPIRES_IN || '15m';
const JWT_REFRESH_EXPIRES_IN = process.env.JWT_REFRESH_EXPIRES_IN || '7d';
const BRUTE_FORCE_MAX_ATTEMPTS = parseInt(process.env.BRUTE_FORCE_MAX_ATTEMPTS) || 5;
const BRUTE_FORCE_LOCKOUT_DURATION = parseInt(process.env.BRUTE_FORCE_LOCKOUT_DURATION) || 15 * 60 * 1000; // 15 minutes

class AuthController {
  login = async (req, res, next) => {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      const { email, password } = req.body;
      const clientIp = req.ip;

      // Check for brute force protection
      const lockoutKey = `lockout:${email}:${clientIp}`;
      const attemptKey = `attempts:${email}:${clientIp}`;
      
      if (redis) {
        const isLocked = await redis.get(lockoutKey);
        if (isLocked) {
          const error = new Error('Account temporarily locked');
          error.code = 'ACCOUNT_LOCKED';
          error.lockoutDuration = BRUTE_FORCE_LOCKOUT_DURATION / 1000;
          return next(error);
        }
      }

      // Get user by email
      const userQuery = `
        SELECT id, email, password_hash, role, status, first_name, last_name, face_enrolled
        FROM users 
        WHERE email = $1 AND status IN ('active', 'authorized')
      `;
      const userResult = await db.query(userQuery, [email]);

      if (userResult.rows.length === 0) {
        await this.recordFailedAttempt(email, clientIp, false);
        const error = new Error('Invalid credentials');
        error.code = 'INVALID_CREDENTIALS';
        return next(error);
      }

      const user = userResult.rows[0];

      // Check if user needs face enrollment
      if (user.status === 'authorized' && !user.face_enrolled) {
        return res.json({
          success: true,
          requiresEnrollment: true,
          data: {
            user: {
              id: user.id,
              email: user.email,
              role: user.role,
              firstName: user.first_name,
              lastName: user.last_name,
              status: user.status,
              faceEnrolled: user.face_enrolled
            }
          }
        });
      }

      // Verify password
      const isValidPassword = await bcrypt.compare(password, user.password_hash);
      if (!isValidPassword) {
        await this.recordFailedAttempt(email, clientIp, false);
        const error = new Error('Invalid credentials');
        error.code = 'INVALID_CREDENTIALS';
        return next(error);
      }

      // Clear failed attempts on successful login
      if (redis) {
        await redis.del(attemptKey);
      }
      await this.recordFailedAttempt(email, clientIp, true);

      // Generate tokens
      const tokenPayload = {
        id: user.id,
        email: user.email,
        role: user.role,
        status: user.status,
        faceEnrolled: user.face_enrolled
      };

      const accessToken = jwt.sign(tokenPayload, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });
      const refreshToken = jwt.sign({ id: user.id }, JWT_SECRET, { expiresIn: JWT_REFRESH_EXPIRES_IN });

      // Store refresh token in database
      const refreshTokenHash = await bcrypt.hash(refreshToken, 10);
      const expiresAt = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000); // 7 days
      
      await db.query(
        'INSERT INTO refresh_tokens (user_id, token_hash, expires_at) VALUES ($1, $2, $3)',
        [user.id, refreshTokenHash, expiresAt]
      );

      // Update last login
      await db.query(
        'UPDATE users SET last_login = NOW() WHERE id = $1',
        [user.id]
      );

      logger.info(`User ${email} logged in successfully`);

      res.json({
        success: true,
        data: {
          accessToken,
          refreshToken,
          user: {
            id: user.id,
            email: user.email,
            role: user.role,
            firstName: user.first_name,
            lastName: user.last_name,
            status: user.status,
            faceEnrolled: user.face_enrolled
          }
        }
      });
    } catch (error) {
      next(error);
    }
  }

  async refresh(req, res, next) {
    try {
      const { refreshToken } = req.body;

      if (!refreshToken) {
        return res.status(401).json({
          error: {
            code: 'MISSING_REFRESH_TOKEN',
            message: 'Refresh token is required'
          }
        });
      }

      // Verify refresh token
      const decoded = jwt.verify(refreshToken, JWT_SECRET);
      
      // Check if refresh token exists in database
      const tokenQuery = `
        SELECT rt.id, rt.user_id, u.email, u.role, u.first_name, u.last_name, u.status, u.face_enrolled
        FROM refresh_tokens rt
        JOIN users u ON rt.user_id = u.id
        WHERE rt.user_id = $1 AND rt.expires_at > NOW() AND u.status IN ('active', 'authorized')
      `;
      const tokenResult = await db.query(tokenQuery, [decoded.id]);

      if (tokenResult.rows.length === 0) {
        return res.status(401).json({
          error: {
            code: 'INVALID_REFRESH_TOKEN',
            message: 'Invalid or expired refresh token'
          }
        });
      }

      const user = tokenResult.rows[0];

      // Generate new access token
      const tokenPayload = {
        id: user.user_id,
        email: user.email,
        role: user.role,
        status: user.status,
        faceEnrolled: user.face_enrolled
      };

      const accessToken = jwt.sign(tokenPayload, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });

      res.json({
        success: true,
        data: {
          accessToken,
          user: {
            id: user.user_id,
            email: user.email,
            role: user.role,
            firstName: user.first_name,
            lastName: user.last_name,
            status: user.status,
            faceEnrolled: user.face_enrolled
          }
        }
      });
    } catch (error) {
      next(error);
    }
  }

  async logout(req, res, next) {
    try {
      const { refreshToken } = req.body;
      const userId = req.user?.id;

      if (refreshToken) {
        // Remove refresh token from database
        await db.query(
          'DELETE FROM refresh_tokens WHERE user_id = $1',
          [userId]
        );
      }

      logger.info(`User ${userId} logged out`);

      res.json({
        success: true,
        message: 'Logged out successfully'
      });
    } catch (error) {
      next(error);
    }
  }

  async me(req, res, next) {
    try {
      const userId = req.user.id;

      const userQuery = `
        SELECT id, employee_code, first_name, last_name, email, role, status, profile_picture_url, face_enrolled, face_embeddings, attachment_type, attachment_id, latitude, longitude
        FROM users 
        WHERE id = $1 AND status IN ('active', 'authorized')
      `;
      const userResult = await db.query(userQuery, [userId]);

      if (userResult.rows.length === 0) {
        return res.status(404).json({
          error: {
            code: 'USER_NOT_FOUND',
            message: 'User not found'
          }
        });
      }

      const user = userResult.rows[0];
      
      console.log('DEBUG: User data from database:', {
        id: user.id,
        email: user.email,
        face_enrolled: user.face_enrolled,
        face_embeddings_length: user.face_embeddings ? user.face_embeddings.length : 'null',
        latitude: user.latitude,
        longitude: user.longitude
      });
      
      console.log('DEBUG: Full user object:', JSON.stringify(user, null, 2));

      res.json({
        success: true,
        data: {
          id: user.id,
          employeeCode: user.employee_code,
          firstName: user.first_name,
          lastName: user.last_name,
          email: user.email,
          role: user.role,
          status: user.status,
          profilePicture: user.profile_picture_url,
          faceEnrolled: user.face_enrolled,
          faceEmbeddings: user.face_embeddings,
          latitude: user.latitude,
          longitude: user.longitude
        }
      });
    } catch (error) {
      next(error);
    }
  }

  async register(req, res, next) {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      const { 
        firstName, 
        lastName, 
        email, 
        phone, 
        employeeCode, 
        password, 
        role, 
        attachmentType,
        faceEmbeddings,
        latitude,
        longitude
      } = req.body;
      
      console.log('DEBUG: Registration request data:', {
        email,
        faceEmbeddings: faceEmbeddings ? 'present' : 'null',
        latitude,
        longitude,
        role
      });
      
      console.log('DEBUG: Full registration data:', JSON.stringify(req.body, null, 2));

      // Check if user already exists
      const existingUserQuery = `
        SELECT id FROM users WHERE email = $1 OR employee_code = $2
      `;
      const existingUserResult = await db.query(existingUserQuery, [email, employeeCode]);

      if (existingUserResult.rows.length > 0) {
        const error = new Error('User with this email or employee code already exists');
        error.code = 'USER_EXISTS';
        return next(error);
      }

      // Hash password
      const saltRounds = 12;
      const passwordHash = await bcrypt.hash(password, saltRounds);

      // Insert new user
      const insertUserQuery = `
        INSERT INTO users (
          first_name, last_name, email, phone, employee_code, 
          password_hash, role, attachment_type, face_embeddings, 
          face_enrolled, status, latitude, longitude
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13)
        RETURNING id, email, role, status, first_name, last_name, face_enrolled
      `;

      const faceEnrolled = faceEmbeddings ? true : false;
      const status = faceEmbeddings ? 'active' : 'authorized';

      const insertResult = await db.query(insertUserQuery, [
        firstName,
        lastName,
        email,
        phone,
        employeeCode,
        passwordHash,
        role,
        attachmentType,
        faceEmbeddings ? JSON.stringify(faceEmbeddings.split(',').map(Number)) : null,
        faceEnrolled,
        status,
        latitude ? parseFloat(latitude) : null,
        longitude ? parseFloat(longitude) : null
      ]);

      const newUser = insertResult.rows[0];

      logger.info(`New user registered: ${email} with role: ${role}`);

      res.status(201).json({
        success: true,
        data: {
          id: newUser.id,
          email: newUser.email,
          role: newUser.role,
          firstName: newUser.first_name,
          lastName: newUser.last_name,
          status: newUser.status,
          faceEnrolled: newUser.face_enrolled
        }
      });
    } catch (error) {
      logger.error('Registration error:', error);
      next(error);
    }
  }

  async recordFailedAttempt(email, ip, success) {
    try {
      // Record attempt in database
      await db.query(
        'INSERT INTO login_attempts (email, ip_address, success) VALUES ($1, $2, $3)',
        [email, ip, success]
      );

      if (!success && redis) {
        const attemptKey = `attempts:${email}:${ip}`;
        const attempts = await redis.incr(attemptKey);
        await redis.expire(attemptKey, BRUTE_FORCE_LOCKOUT_DURATION / 1000);

        if (attempts >= BRUTE_FORCE_MAX_ATTEMPTS) {
          const lockoutKey = `lockout:${email}:${ip}`;
          await redis.setEx(lockoutKey, BRUTE_FORCE_LOCKOUT_DURATION / 1000, 'locked');
          logger.warn(`Account locked for ${email} from IP ${ip} due to ${attempts} failed attempts`);
        }
      }
    } catch (error) {
      logger.error('Error recording login attempt:', error);
    }
  }
}

module.exports = new AuthController();