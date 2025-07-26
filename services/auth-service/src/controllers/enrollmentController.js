const { validationResult } = require('express-validator');
const { v4: uuidv4 } = require('uuid');
const db = require('../utils/database');
const logger = require('../utils/logger');
const axios = require('axios');

const FACE_SERVICE_URL = process.env.FACE_SERVICE_URL || 'http://localhost:3003';
const MASTER_SECRET_CODE = 'P@$$word1234#$007';

class EnrollmentController {
  // Start enrollment session (for general users requiring manager assistance)
  startEnrollmentSession = async (req, res, next) => {
    try {
      const userId = req.user.id;
      const userRole = req.user.role;

      // Check if user is already enrolled
      const userCheck = await db.query(
        'SELECT face_enrolled FROM users WHERE id = $1',
        [userId]
      );

      if (userCheck.rows[0]?.face_enrolled) {
        return res.status(400).json({
          error: {
            code: 'ALREADY_ENROLLED',
            message: 'User is already enrolled'
          }
        });
      }

      // Generate session token
      const sessionToken = uuidv4();
      const expiresAt = new Date(Date.now() + 10 * 60 * 1000); // 10 minutes

      // Create enrollment session
      await db.query(
        'INSERT INTO enrollment_sessions (user_id, session_token, expires_at) VALUES ($1, $2, $3)',
        [userId, sessionToken, expiresAt]
      );

      logger.info(`Enrollment session started for user ${userId}`);

      res.json({
        success: true,
        data: {
          sessionToken,
          expiresAt,
          requiresManagerAuth: userRole === 'general_user',
          message: userRole === 'general_user' 
            ? 'Please ask your Manager to authorize your enrollment'
            : 'You can proceed with face enrollment'
        }
      });

    } catch (error) {
      next(error);
    }
  }

  // Manager authorization for general user enrollment
  authorizeEnrollment = async (req, res, next) => {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      const { sessionToken, managerVerification } = req.body;
      const { faceImage, secretCode, employeeId, phoneNumber, masterSecretCode } = managerVerification;

      // Get enrollment session
      const sessionQuery = `
        SELECT es.*, u.role, u.first_name, u.last_name, u.manager_id
        FROM enrollment_sessions es
        JOIN users u ON es.user_id = u.id
        WHERE es.session_token = $1 AND es.status = 'pending' AND es.expires_at > NOW()
      `;

      const sessionResult = await db.query(sessionQuery, [sessionToken]);
      if (sessionResult.rows.length === 0) {
        return res.status(404).json({
          error: {
            code: 'INVALID_SESSION',
            message: 'Invalid or expired enrollment session'
          }
        });
      }

      const session = sessionResult.rows[0];
      let managerId = null;

      // Different authorization methods based on user role
      if (session.role === 'general_user') {
        // General users need manager face verification
        if (!faceImage) {
          return res.status(400).json({
            error: {
              code: 'MANAGER_FACE_REQUIRED',
              message: 'Manager face verification is required'
            }
          });
        }

        // Verify manager's face
        const managerVerifyResult = await this.verifyManagerFace(faceImage, session.manager_id);
        if (!managerVerifyResult.success) {
          return res.status(401).json({
            error: {
              code: 'MANAGER_VERIFICATION_FAILED',
              message: 'Manager face verification failed'
            }
          });
        }

        managerId = session.manager_id;

      } else if (session.role === 'manager') {
        // Managers can use secret code or face verification
        if (secretCode) {
          const secretCodeResult = await db.query(
            'SELECT assigned_to FROM secret_codes WHERE code = $1 AND assigned_to = $2 AND expires_at > NOW()',
            [secretCode, session.user_id]
          );

          if (secretCodeResult.rows.length === 0) {
            return res.status(401).json({
              error: {
                code: 'INVALID_SECRET_CODE',
                message: 'Invalid or expired secret code'
              }
            });
          }
        } else if (faceImage) {
          // Manager self-verification with existing face data
          const managerVerifyResult = await this.verifyManagerFace(faceImage, session.user_id);
          if (!managerVerifyResult.success) {
            return res.status(401).json({
              error: {
                code: 'FACE_VERIFICATION_FAILED',
                message: 'Face verification failed'
              }
            });
          }
        } else {
          return res.status(400).json({
            error: {
              code: 'VERIFICATION_REQUIRED',
              message: 'Either secret code or face verification is required'
            }
          });
        }

      } else if (session.role === 'system_administrator') {
        // System admin uses employee ID + phone + master secret code
        if (!employeeId || !phoneNumber || !masterSecretCode) {
          return res.status(400).json({
            error: {
              code: 'ADMIN_CREDENTIALS_REQUIRED',
              message: 'Employee ID, phone number, and master secret code are required'
            }
          });
        }

        if (masterSecretCode !== MASTER_SECRET_CODE) {
          return res.status(401).json({
            error: {
              code: 'INVALID_MASTER_SECRET',
              message: 'Invalid master secret code'
            }
          });
        }

        // Verify employee ID and phone match
        const adminCheck = await db.query(
          'SELECT id FROM users WHERE id = $1 AND employee_code = $2 AND phone = $3',
          [session.user_id, employeeId, phoneNumber]
        );

        if (adminCheck.rows.length === 0) {
          return res.status(401).json({
            error: {
              code: 'ADMIN_VERIFICATION_FAILED',
              message: 'Employee ID or phone number does not match'
            }
          });
        }
      }

      // Update enrollment session as authorized
      await db.query(
        'UPDATE enrollment_sessions SET status = $1, manager_id = $2 WHERE session_token = $3',
        ['authorized', managerId, sessionToken]
      );

      logger.info(`Enrollment authorized for user ${session.user_id} by ${managerId || 'self'}`);

      res.json({
        success: true,
        message: 'Enrollment authorized. You can now proceed with face capture.',
        data: {
          sessionToken,
          authorizedBy: managerId,
          expiresAt: session.expires_at
        }
      });

    } catch (error) {
      next(error);
    }
  }

  // Complete face enrollment
  completeEnrollment = async (req, res, next) => {
    try {
      const { sessionToken, faceImages } = req.body;

      if (!faceImages || faceImages.length === 0) {
        return res.status(400).json({
          error: {
            code: 'FACE_IMAGES_REQUIRED',
            message: 'At least one face image is required'
          }
        });
      }

      // Get authorized enrollment session
      const sessionResult = await db.query(
        'SELECT * FROM enrollment_sessions WHERE session_token = $1 AND status = $2 AND expires_at > NOW()',
        [sessionToken, 'authorized']
      );

      if (sessionResult.rows.length === 0) {
        return res.status(404).json({
          error: {
            code: 'INVALID_SESSION',
            message: 'Invalid, unauthorized, or expired enrollment session'
          }
        });
      }

      const session = sessionResult.rows[0];

      // Process face images with face service
      const enrollmentResult = await this.processFaceEnrollment(faceImages);
      if (!enrollmentResult.success) {
        return res.status(400).json({
          error: {
            code: 'FACE_PROCESSING_FAILED',
            message: enrollmentResult.message
          }
        });
      }

      // Update user with face embeddings
      await db.query(
        'UPDATE users SET face_embeddings = $1, face_enrolled = true WHERE id = $2',
        [JSON.stringify(enrollmentResult.embeddings), session.user_id]
      );

      // Complete enrollment session
      await db.query(
        'UPDATE enrollment_sessions SET status = $1, completed_at = NOW() WHERE session_token = $2',
        ['completed', sessionToken]
      );

      // Update user status to active if they were authorized
      await db.query(
        'UPDATE users SET status = $1 WHERE id = $2 AND status = $3',
        ['active', session.user_id, 'authorized']
      );

      logger.info(`Face enrollment completed for user ${session.user_id}`);

      res.json({
        success: true,
        message: 'Face enrollment completed successfully. You can now use the attendance system.',
        data: {
          embeddingsCount: enrollmentResult.embeddings.length,
          enrolledAt: new Date().toISOString()
        }
      });

    } catch (error) {
      next(error);
    }
  }

  // Get enrollment status
  getEnrollmentStatus = async (req, res, next) => {
    try {
      const userId = req.user.id;

      const userQuery = `
        SELECT 
          u.face_enrolled, 
          u.status, 
          u.role,
          u.first_name,
          u.last_name,
          es.session_token,
          es.status as session_status,
          es.expires_at as session_expires
        FROM users u
        LEFT JOIN enrollment_sessions es ON u.id = es.user_id AND es.status IN ('pending', 'authorized')
        WHERE u.id = $1
      `;

      const result = await db.query(userQuery, [userId]);
      const user = result.rows[0];

      if (!user) {
        return res.status(404).json({
          error: {
            code: 'USER_NOT_FOUND',
            message: 'User not found'
          }
        });
      }

      res.json({
        success: true,
        data: {
          faceEnrolled: user.face_enrolled,
          status: user.status,
          role: user.role,
          requiresEnrollment: !user.face_enrolled && user.status === 'authorized',
          activeSession: user.session_token ? {
            sessionToken: user.session_token,
            status: user.session_status,
            expiresAt: user.session_expires
          } : null,
          enrollmentInstructions: this.getEnrollmentInstructions(user.role, user.face_enrolled)
        }
      });

    } catch (error) {
      next(error);
    }
  }

  // Helper methods
  async verifyManagerFace(faceImage, managerId) {
    try {
      // Get manager's face embeddings
      const managerResult = await db.query(
        'SELECT face_embeddings FROM users WHERE id = $1 AND face_enrolled = true',
        [managerId]
      );

      if (managerResult.rows.length === 0) {
        return { success: false, message: 'Manager not found or not enrolled' };
      }

      const managerEmbeddings = managerResult.rows[0].face_embeddings;

      // Call face service for verification
      const formData = new FormData();
      formData.append('file', faceImage);
      formData.append('known_embeddings', JSON.stringify(managerEmbeddings));

      const response = await axios.post(`${FACE_SERVICE_URL}/face/verify`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });

      return {
        success: response.data.success && response.data.data.verification_result.match,
        confidence: response.data.data?.verification_result?.confidence || 0
      };

    } catch (error) {
      logger.error('Manager face verification error:', error);
      return { success: false, message: 'Face verification service error' };
    }
  }

  async processFaceEnrollment(faceImages) {
    try {
      const formData = new FormData();
      faceImages.forEach((image, index) => {
        formData.append('files', image);
      });

      const response = await axios.post(`${FACE_SERVICE_URL}/face/enroll`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });

      if (response.data.success) {
        return {
          success: true,
          embeddings: response.data.data.embeddings
        };
      } else {
        return {
          success: false,
          message: 'Face enrollment failed'
        };
      }

    } catch (error) {
      logger.error('Face enrollment processing error:', error);
      return {
        success: false,
        message: 'Face processing service error'
      };
    }
  }

  getEnrollmentInstructions(role, faceEnrolled) {
    if (faceEnrolled) {
      return 'Face enrollment completed. You can now use the attendance system.';
    }

    switch (role) {
      case 'general_user':
        return 'Face enrollment must be completed in the presence of your assigned Manager. Please ask your Manager to authorize your enrollment.';
      case 'manager':
        return 'You can complete face enrollment using your secret code or by having another manager verify your identity.';
      case 'super_user':
        return 'You can complete face enrollment independently without requiring authorization from another user.';
      case 'system_administrator':
        return 'You can complete face enrollment using your Employee ID, Phone Number, and the master secret code.';
      default:
        return 'Please contact your system administrator for enrollment instructions.';
    }
  }
}

module.exports = new EnrollmentController();