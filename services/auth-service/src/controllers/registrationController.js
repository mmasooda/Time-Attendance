const bcrypt = require('bcryptjs');
const { validationResult } = require('express-validator');
const { v4: uuidv4 } = require('uuid');
const db = require('../utils/database');
const logger = require('../utils/logger');
const emailService = require('../utils/emailService');

class RegistrationController {
  // Step 1: New User Self-Registration
  register = async (req, res, next) => {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      const { firstName, lastName, email, phone, attachmentType, attachmentId } = req.body;

      // Check if user already exists
      const existingUser = await db.query(
        'SELECT id FROM users WHERE email = $1',
        [email]
      );

      if (existingUser.rows.length > 0) {
        return res.status(409).json({
          error: {
            code: 'USER_EXISTS',
            message: 'User with this email already exists'
          }
        });
      }

      // Check if registration request already exists
      const existingRequest = await db.query(
        'SELECT id FROM registration_requests WHERE email = $1 AND status = $2',
        [email, 'pending']
      );

      if (existingRequest.rows.length > 0) {
        return res.status(409).json({
          error: {
            code: 'REGISTRATION_PENDING',
            message: 'Registration request already submitted and pending approval'
          }
        });
      }

      // Validate attachment (office or project exists)
      let attachmentQuery;
      if (attachmentType === 'office') {
        attachmentQuery = 'SELECT id, name FROM offices WHERE id = $1 AND status = $2';
      } else {
        attachmentQuery = 'SELECT id, name FROM projects WHERE id = $1 AND status = $2';
      }

      const attachmentResult = await db.query(attachmentQuery, [attachmentId, 'active']);
      if (attachmentResult.rows.length === 0) {
        return res.status(400).json({
          error: {
            code: 'INVALID_ATTACHMENT',
            message: `Selected ${attachmentType} does not exist or is inactive`
          }
        });
      }

      // Generate registration token
      const registrationToken = uuidv4();

      // Insert registration request
      const insertQuery = `
        INSERT INTO registration_requests (first_name, last_name, email, phone, attachment_type, attachment_id, registration_token)
        VALUES ($1, $2, $3, $4, $5, $6, $7)
        RETURNING id, created_at
      `;

      const result = await db.query(insertQuery, [
        firstName, lastName, email, phone, attachmentType, attachmentId, registrationToken
      ]);

      // Send email to System Administrator
      await emailService.sendRegistrationNotification({
        requestId: result.rows[0].id,
        firstName,
        lastName,
        email,
        phone,
        attachmentType,
        attachmentName: attachmentResult.rows[0].name,
        registrationToken
      });

      logger.info(`New registration request submitted: ${email}`);

      res.status(201).json({
        success: true,
        message: 'Registration request submitted successfully. You will receive an email once your request is processed.',
        data: {
          requestId: result.rows[0].id,
          submittedAt: result.rows[0].created_at
        }
      });

    } catch (error) {
      next(error);
    }
  }

  // Step 2: System Administrator Authorization
  authorizeUser = async (req, res, next) => {
    try {
      const { requestId, action, role, rejectionReason } = req.body;
      const adminId = req.user.id;

      // Verify admin has system_administrator role
      if (req.user.role !== 'system_administrator') {
        return res.status(403).json({
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only System Administrators can authorize users'
          }
        });
      }

      // Get registration request
      const requestQuery = `
        SELECT rr.*, o.name as office_name, p.name as project_name
        FROM registration_requests rr
        LEFT JOIN offices o ON rr.attachment_type = 'office' AND rr.attachment_id = o.id
        LEFT JOIN projects p ON rr.attachment_type = 'project' AND rr.attachment_id = p.id
        WHERE rr.id = $1 AND rr.status = 'pending'
      `;

      const requestResult = await db.query(requestQuery, [requestId]);
      if (requestResult.rows.length === 0) {
        return res.status(404).json({
          error: {
            code: 'REQUEST_NOT_FOUND',
            message: 'Registration request not found or already processed'
          }
        });
      }

      const request = requestResult.rows[0];

      if (action === 'reject') {
        // Reject the request
        await db.query(
          'UPDATE registration_requests SET status = $1, rejection_reason = $2, processed_by = $3, processed_at = NOW() WHERE id = $4',
          ['rejected', rejectionReason, adminId, requestId]
        );

        // Send rejection email
        await emailService.sendRegistrationRejection({
          email: request.email,
          firstName: request.first_name,
          lastName: request.last_name,
          reason: rejectionReason
        });

        logger.info(`Registration request rejected: ${request.email} by ${req.user.email}`);

        return res.json({
          success: true,
          message: 'Registration request rejected successfully'
        });
      }

      if (action === 'authorize') {
        // Validate role
        const validRoles = ['general_user', 'manager', 'super_user'];
        if (!validRoles.includes(role)) {
          return res.status(400).json({
            error: {
              code: 'INVALID_ROLE',
              message: 'Invalid role specified'
            }
          });
        }

        // Generate temporary password
        const tempPassword = this.generateTempPassword();
        const passwordHash = await bcrypt.hash(tempPassword, 12);

        // Generate employee code
        const employeeCode = await this.generateEmployeeCode(role);

        // Create user account
        const userInsertQuery = `
          INSERT INTO users (
            employee_code, first_name, last_name, email, phone, 
            status, role, attachment_type, attachment_id, 
            password_hash, authorized_by, authorized_at
          ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, NOW())
          RETURNING id
        `;

        const userResult = await db.query(userInsertQuery, [
          employeeCode, request.first_name, request.last_name, request.email, request.phone,
          'authorized', role, request.attachment_type, request.attachment_id,
          passwordHash, adminId
        ]);

        const userId = userResult.rows[0].id;

        // Create user assignment
        const assignmentQuery = `
          INSERT INTO user_assignments (user_id, ${request.attachment_type}_id, start_date, assigned_by)
          VALUES ($1, $2, CURRENT_DATE, $3)
        `;
        await db.query(assignmentQuery, [userId, request.attachment_id, adminId]);

        // Generate secret code for managers
        if (role === 'manager') {
          const secretCode = this.generateSecretCode();
          await db.query(
            'INSERT INTO secret_codes (code, assigned_to, created_by, expires_at) VALUES ($1, $2, $3, NOW() + INTERVAL \'1 year\')',
            [secretCode, userId, adminId]
          );
        }

        // Update registration request
        await db.query(
          'UPDATE registration_requests SET status = $1, processed_by = $2, processed_at = NOW() WHERE id = $3',
          ['authorized', adminId, requestId]
        );

        // Send authorization email
        const attachmentName = request.office_name || request.project_name;
        await emailService.sendRegistrationApproval({
          email: request.email,
          firstName: request.first_name,
          lastName: request.last_name,
          role,
          employeeCode,
          tempPassword,
          attachmentType: request.attachment_type,
          attachmentName
        });

        logger.info(`User authorized: ${request.email} as ${role} by ${req.user.email}`);

        res.json({
          success: true,
          message: 'User authorized successfully',
          data: {
            userId,
            employeeCode,
            role
          }
        });
      }

    } catch (error) {
      next(error);
    }
  }

  // Get pending registration requests (for System Admin)
  getPendingRequests = async (req, res, next) => {
    try {
      // Verify admin has system_administrator role
      if (req.user.role !== 'system_administrator') {
        return res.status(403).json({
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only System Administrators can view registration requests'
          }
        });
      }

      const query = `
        SELECT 
          rr.*,
          o.name as office_name,
          p.name as project_name
        FROM registration_requests rr
        LEFT JOIN offices o ON rr.attachment_type = 'office' AND rr.attachment_id = o.id
        LEFT JOIN projects p ON rr.attachment_type = 'project' AND rr.attachment_id = p.id
        WHERE rr.status = 'pending'
        ORDER BY rr.created_at ASC
      `;

      const result = await db.query(query);

      res.json({
        success: true,
        data: result.rows.map(row => ({
          id: row.id,
          firstName: row.first_name,
          lastName: row.last_name,
          email: row.email,
          phone: row.phone,
          attachmentType: row.attachment_type,
          attachmentName: row.office_name || row.project_name,
          submittedAt: row.created_at
        }))
      });

    } catch (error) {
      next(error);
    }
  }

  // Helper methods
  generateTempPassword() {
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%';
    let password = '';
    for (let i = 0; i < 12; i++) {
      password += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return password;
  }

  async generateEmployeeCode(role) {
    const prefix = {
      'system_administrator': 'SYS',
      'super_user': 'SUP',
      'manager': 'MGR',
      'general_user': 'EMP'
    }[role];

    // Get next sequence number
    const result = await db.query(
      'SELECT COUNT(*) + 1 as next_num FROM users WHERE role = $1',
      [role]
    );

    const nextNum = result.rows[0].next_num.toString().padStart(3, '0');
    return `${prefix}${nextNum}`;
  }

  generateSecretCode() {
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
    let code = '';
    for (let i = 0; i < 12; i++) {
      code += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return code;
  }
}

module.exports = new RegistrationController();