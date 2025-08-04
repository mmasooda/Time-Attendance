const argon2 = require('argon2');
const bcrypt = require('bcryptjs'); // Keep for compatibility with existing passwords
const { validationResult } = require('express-validator');
const { v4: uuidv4 } = require('uuid');
const db = require('../utils/database');
const logger = require('../utils/logger');
const axios = require('axios');
const AWS = require('aws-sdk');

const FACE_SERVICE_URL = process.env.FACE_SERVICE_URL || 'http://localhost:3003';
const S3_BUCKET = process.env.S3_BUCKET || 'geo-attendance-faces';
const AWS_REGION = process.env.AWS_REGION || 'us-east-1';

class EnhancedEnrollmentController {
  /**
   * Enhanced enrollment endpoint for direct employee registration
   * POST /employees/enroll
   */
  async enrollEmployee(req, res, next) {
    const client = await db.getClient();
    
    try {
      await client.query('BEGIN');
      
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      const { 
        first_name, 
        last_name, 
        email, 
        phone,
        password,
        employee_code: provided_employee_code,
        status: provided_status,
        role: provided_role,
        attachment_type,
        attachment_id,
        manager_id,
        face_images,
        latitude,
        longitude
      } = req.body;

      // Validate required fields
      if (!first_name || !last_name || !email || !phone || !password) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'MISSING_REQUIRED_FIELDS',
            message: 'First name, last name, email, phone, and password are required'
          }
        });
      }

      // Validate password strength
      if (password.length < 6) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'WEAK_PASSWORD',
            message: 'Password must be at least 6 characters long'
          }
        });
      }

      // Validate face images
      if (!face_images || !Array.isArray(face_images) || face_images.length !== 5) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'INVALID_FACE_IMAGES',
            message: 'Exactly 5 face images are required for enrollment'
          }
        });
      }

      // Check if email already exists
      const existingUser = await client.query(
        'SELECT id FROM users WHERE email = $1',
        [email]
      );

      if (existingUser.rows.length > 0) {
        await client.query('ROLLBACK');
        return res.status(409).json({
          success: false,
          error: {
            code: 'EMAIL_EXISTS',
            message: 'An account with this email already exists'
          }
        });
      }

      // Generate unique employee code if not provided
      const employee_code = provided_employee_code && provided_employee_code.trim()
        ? provided_employee_code.trim() 
        : await this.generateEmployeeCode(client);

      // Determine status and role
      const status = provided_status && provided_status.trim() ? provided_status : 'active';
      const role = provided_role && provided_role.trim() ? provided_role : 'employee';

      // Hash password
      const passwordHash = await bcrypt.hash(password, 12);

      // Process face images and extract embeddings
      const faceProcessingResult = await this.processFaceImages(face_images);
      if (!faceProcessingResult.success) {
        logger.error('Face processing failed:', faceProcessingResult.message);
        
        // Try to provide more specific error messages
        let errorMessage = faceProcessingResult.message;
        if (errorMessage.includes('no embeddings returned')) {
          errorMessage = 'Face recognition failed. Please ensure: 1) Face is clearly visible, 2) Good lighting, 3) No glasses/hats, 4) Try different angles';
        } else if (errorMessage.includes('ECONNREFUSED')) {
          errorMessage = 'Face recognition service is not available. Please contact administrator.';
        }
        
        await client.query('ROLLBACK');
        return res.status(400).json({
          success: false,
          error: {
            code: 'FACE_PROCESSING_FAILED',
            message: errorMessage
          }
        });
      }

      // Upload original images to S3
      const imageUploadResult = await this.uploadFaceImages(face_images, employee_code);
      if (!imageUploadResult.success) {
        await client.query('ROLLBACK');
        return res.status(500).json({
          success: false,
          error: {
            code: 'IMAGE_UPLOAD_FAILED',
            message: 'Failed to upload face images to storage'
          }
        });
      }

      // Create employee record
      const insertQuery = `
        INSERT INTO users (
          employee_code, first_name, last_name, email, phone, password_hash,
          status, role, face_embeddings, face_enrolled, profile_picture_url,
          attachment_type, attachment_id, manager_id, latitude, longitude,
          created_at, updated_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, NOW(), NOW())
        RETURNING id, employee_code, first_name, last_name, email, phone, status, role, face_enrolled, created_at
      `;

      const insertResult = await client.query(insertQuery, [
        employee_code,
        first_name,
        last_name,
        email,
        phone,
        passwordHash,
        status,
        role,
        JSON.stringify(faceProcessingResult.embeddings),
        true, // Face enrolled
        imageUploadResult.profilePictureUrl, // Use first image as profile picture
        attachment_type && attachment_type.trim() ? attachment_type : null,
        attachment_id && attachment_id.trim() ? attachment_id : null,
        manager_id && manager_id.trim() ? manager_id : null,
        latitude || null,
        longitude || null
      ]);

      await client.query('COMMIT');

      const newEmployee = insertResult.rows[0];

      logger.info(`Enhanced enrollment completed for employee ${employee_code} (${email})`);

      res.status(201).json({
        success: true,
        message: 'Enrollment completed successfully!',
        data: {
          employee_id: newEmployee.id,
          employee_code: newEmployee.employee_code,
          first_name: newEmployee.first_name,
          last_name: newEmployee.last_name,
          email: newEmployee.email,
          status: newEmployee.status,
          face_enrolled: newEmployee.face_enrolled,
          embeddings_count: faceProcessingResult.embeddings.length,
          enrolled_at: newEmployee.created_at
        }
      });

    } catch (error) {
      await client.query('ROLLBACK');
      logger.error('Enhanced enrollment error:', error);
      next(error);
    } finally {
      client.release();
    }
  }

  /**
   * Face re-enrollment endpoint for Super Admin
   * POST /employees/{id}/re-enroll
   */
  async reEnrollEmployee(req, res, next) {
    const client = await db.getClient();
    
    try {
      await client.query('BEGIN');

      // Check if user has Super Admin role
      if (req.user.role !== 'system_administrator') {
        return res.status(403).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only Super Admins can re-enroll employee faces'
          }
        });
      }

      const { id: employee_id } = req.params;
      const { face_images } = req.body;

      // Validate face images
      if (!face_images || !Array.isArray(face_images) || face_images.length !== 5) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'INVALID_FACE_IMAGES',
            message: 'Exactly 5 face images are required for re-enrollment'
          }
        });
      }

      // Check if employee exists
      const employeeCheck = await client.query(
        'SELECT id, employee_code, first_name, last_name, email FROM users WHERE id = $1',
        [employee_id]
      );

      if (employeeCheck.rows.length === 0) {
        await client.query('ROLLBACK');
        return res.status(404).json({
          success: false,
          error: {
            code: 'EMPLOYEE_NOT_FOUND',
            message: 'Employee not found'
          }
        });
      }

      const employee = employeeCheck.rows[0];

      // Process new face images
      const faceProcessingResult = await this.processFaceImages(face_images);
      if (!faceProcessingResult.success) {
        await client.query('ROLLBACK');
        return res.status(400).json({
          success: false,
          error: {
            code: 'FACE_PROCESSING_FAILED',
            message: faceProcessingResult.message
          }
        });
      }

      // Upload new images to S3
      const imageUploadResult = await this.uploadFaceImages(face_images, employee.employee_code);
      if (!imageUploadResult.success) {
        await client.query('ROLLBACK');
        return res.status(500).json({
          success: false,
          error: {
            code: 'IMAGE_UPLOAD_FAILED',
            message: 'Failed to upload face images to storage'
          }
        });
      }

      // Update employee with new face embeddings
      const updateQuery = `
        UPDATE users 
        SET face_embeddings = $1, profile_picture_url = $2, updated_at = NOW()
        WHERE id = $3
        RETURNING id, employee_code, first_name, last_name, email, face_enrolled, updated_at
      `;

      const updateResult = await client.query(updateQuery, [
        JSON.stringify(faceProcessingResult.embeddings),
        imageUploadResult.profilePictureUrl,
        employee_id
      ]);

      await client.query('COMMIT');

      const updatedEmployee = updateResult.rows[0];

      // Log the re-enrollment action
      logger.info(`Face re-enrollment completed for employee ${employee.employee_code} by admin ${req.user.id}`);

      res.json({
        success: true,
        message: 'Face re-enrollment completed successfully',
        data: {
          employee_id: updatedEmployee.id,
          employee_code: updatedEmployee.employee_code,
          first_name: updatedEmployee.first_name,
          last_name: updatedEmployee.last_name,
          email: updatedEmployee.email,
          face_enrolled: updatedEmployee.face_enrolled,
          embeddings_count: faceProcessingResult.embeddings.length,
          re_enrolled_at: updatedEmployee.updated_at,
          re_enrolled_by: req.user.id
        }
      });

    } catch (error) {
      await client.query('ROLLBACK');
      logger.error('Face re-enrollment error:', error);
      next(error);
    } finally {
      client.release();
    }
  }

  /**
   * Get only enrolled employees (for mobile app display)
   * GET /employees/enrolled
   */
  async getEnrolledEmployees(req, res, next) {
    try {
      const query = `
        SELECT 
          id,
          employee_code,
          first_name,
          last_name,
          email,
          phone,
          status,
          role,
          face_enrolled,
          face_embeddings,
          profile_picture_url,
          latitude,
          longitude,
          created_at,
          updated_at
        FROM users 
        WHERE face_enrolled = true AND status = 'active'
        ORDER BY created_at DESC
      `;

      const employeesResult = await db.query(query);

      const employees = employeesResult.rows.map(employee => ({
        id: employee.id,
        employeeCode: employee.employee_code,
        firstName: employee.first_name,
        lastName: employee.last_name,
        email: employee.email,
        phone: employee.phone,
        status: employee.status,
        profilePicture: employee.profile_picture_url,
        faceEmbeddings: employee.face_embeddings || null,
        managerId: null, // Not needed for display
        latitude: employee.latitude,
        longitude: employee.longitude,
        createdAt: employee.created_at,
        updatedAt: employee.updated_at
      }));

      res.json({
        success: true,
        data: employees
      });

    } catch (error) {
      logger.error('Get enrolled employees error:', error);
      next(error);
    }
  }

  /**
   * Get all employees (for Super Admin)
   * GET /employees
   */
  async getAllEmployees(req, res, next) {
    try {
      // Check RBAC - only Super Admin can view all employees
      if (req.user.role !== 'system_administrator') {
        return res.status(403).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only Super Admins can view all employees'
          }
        });
      }

      const { page = 1, limit = 25, search = '' } = req.query;
      const offset = (page - 1) * limit;

      let whereClause = '';
      let queryParams = [limit, offset];
      
      if (search) {
        whereClause = `WHERE (first_name ILIKE $3 OR last_name ILIKE $3 OR email ILIKE $3 OR employee_code ILIKE $3)`;
        queryParams.push(`%${search}%`);
      }

      const query = `
        SELECT 
          id,
          employee_code,
          first_name,
          last_name,
          email,
          phone,
          status,
          role,
          face_enrolled,
          face_embeddings,
          profile_picture_url,
          latitude,
          longitude,
          created_at,
          updated_at
        FROM users 
        ${whereClause}
        ORDER BY created_at DESC
        LIMIT $1 OFFSET $2
      `;

      const countQuery = `
        SELECT COUNT(*) as total
        FROM users 
        ${whereClause}
      `;

      const [employeesResult, countResult] = await Promise.all([
        db.query(query, queryParams),
        db.query(countQuery, search ? [`%${search}%`] : [])
      ]);

      const employees = employeesResult.rows.map(employee => ({
        id: employee.id,
        employee_code: employee.employee_code,
        first_name: employee.first_name,
        last_name: employee.last_name,
        email: employee.email,
        phone: employee.phone,
        password_hash: '********', // Masked for security
        status: employee.status,
        role: employee.role,
        face_enrolled: employee.face_enrolled,
        face_embeddings: employee.face_embeddings ? 'Embeddings available' : null,
        profile_picture_url: employee.profile_picture_url,
        latitude: employee.latitude,
        longitude: employee.longitude,
        created_at: employee.created_at,
        updated_at: employee.updated_at
      }));

      const total = parseInt(countResult.rows[0].total);
      const totalPages = Math.ceil(total / limit);

      res.json({
        success: true,
        data: {
          employees,
          pagination: {
            page: parseInt(page),
            limit: parseInt(limit),
            total,
            totalPages,
            hasNext: page < totalPages,
            hasPrev: page > 1
          }
        }
      });

    } catch (error) {
      logger.error('Get all employees error:', error);
      next(error);
    }
  }

  /**
   * Update employee information (for Super Admin)
   * PATCH /employees/{id}
   */
  async updateEmployee(req, res, next) {
    const client = await db.getClient();
    
    try {
      await client.query('BEGIN');

      // Check RBAC - only Super Admin can update employees
      if (req.user.role !== 'system_administrator') {
        return res.status(403).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only Super Admins can update employee information'
          }
        });
      }

      const { id: employee_id } = req.params;
      const { 
        first_name, 
        last_name, 
        email, 
        phone,
        role,
        status,
        manager_id,
        password,
        latitude,
        longitude
      } = req.body;

      // Validate input
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      // Check if employee exists
      const employeeCheck = await client.query(
        'SELECT id, email FROM users WHERE id = $1',
        [employee_id]
      );

      if (employeeCheck.rows.length === 0) {
        await client.query('ROLLBACK');
        return res.status(404).json({
          success: false,
          error: {
            code: 'EMPLOYEE_NOT_FOUND',
            message: 'Employee not found'
          }
        });
      }

      const currentEmployee = employeeCheck.rows[0];

      // Check if email is being changed and if new email already exists
      if (email && email !== currentEmployee.email) {
        const emailCheck = await client.query(
          'SELECT id FROM users WHERE email = $1 AND id != $2',
          [email, employee_id]
        );

        if (emailCheck.rows.length > 0) {
          await client.query('ROLLBACK');
          return res.status(409).json({
            success: false,
            error: {
              code: 'EMAIL_EXISTS',
              message: 'Another employee with this email already exists'
            }
          });
        }
      }

      // Build update query dynamically
      const updateFields = [];
      const updateValues = [];
      let paramCount = 1;

      if (first_name) {
        updateFields.push(`first_name = $${paramCount}`);
        updateValues.push(first_name);
        paramCount++;
      }

      if (last_name) {
        updateFields.push(`last_name = $${paramCount}`);
        updateValues.push(last_name);
        paramCount++;
      }

      if (email) {
        updateFields.push(`email = $${paramCount}`);
        updateValues.push(email);
        paramCount++;
      }

      if (phone) {
        updateFields.push(`phone = $${paramCount}`);
        updateValues.push(phone);
        paramCount++;
      }

      if (role) {
        updateFields.push(`role = $${paramCount}`);
        updateValues.push(role);
        paramCount++;
      }

      if (status) {
        updateFields.push(`status = $${paramCount}`);
        updateValues.push(status);
        paramCount++;
      }

      if (manager_id !== undefined) {
        updateFields.push(`manager_id = $${paramCount}`);
        updateValues.push(manager_id);
        paramCount++;
      }

      if (password) {
        const password_hash = await argon2.hash(password, {
          type: argon2.argon2id,
          memoryCost: 2 ** 16,
          timeCost: 3,
          parallelism: 1,
        });
        updateFields.push(`password_hash = $${paramCount}`);
        updateValues.push(password_hash);
        paramCount++;
      }

      if (latitude !== undefined) {
        updateFields.push(`latitude = $${paramCount}`);
        updateValues.push(latitude);
        paramCount++;
      }

      if (longitude !== undefined) {
        updateFields.push(`longitude = $${paramCount}`);
        updateValues.push(longitude);
        paramCount++;
      }

      if (updateFields.length === 0) {
        await client.query('ROLLBACK');
        return res.status(400).json({
          success: false,
          error: {
            code: 'NO_UPDATES',
            message: 'No valid fields provided for update'
          }
        });
      }

      updateFields.push(`updated_at = NOW()`);
      updateValues.push(employee_id);

      const updateQuery = `
        UPDATE users 
        SET ${updateFields.join(', ')}
        WHERE id = $${paramCount}
        RETURNING id, employee_code, first_name, last_name, email, phone, status, role, face_enrolled, updated_at
      `;

      const updateResult = await client.query(updateQuery, updateValues);
      await client.query('COMMIT');

      const updatedEmployee = updateResult.rows[0];

      logger.info(`Employee ${employee_id} updated by admin ${req.user.id}`);

      res.json({
        success: true,
        message: 'Employee information updated successfully',
        data: {
          id: updatedEmployee.id,
          employee_code: updatedEmployee.employee_code,
          first_name: updatedEmployee.first_name,
          last_name: updatedEmployee.last_name,
          email: updatedEmployee.email,
          phone: updatedEmployee.phone,
          status: updatedEmployee.status,
          role: updatedEmployee.role,
          face_enrolled: updatedEmployee.face_enrolled,
          updated_at: updatedEmployee.updated_at,
          updated_by: req.user.id
        }
      });

    } catch (error) {
      await client.query('ROLLBACK');
      logger.error('Update employee error:', error);
      next(error);
    } finally {
      client.release();
    }
  }

  // Helper methods
  async generateEmployeeCode(client) {
    const prefix = 'EMP';
    let attempts = 0;
    const maxAttempts = 10;

    while (attempts < maxAttempts) {
      const randomNum = Math.floor(Math.random() * 900000) + 100000; // 6-digit number
      const employee_code = `${prefix}${randomNum}`;

      const existingCode = await client.query(
        'SELECT id FROM users WHERE employee_code = $1',
        [employee_code]
      );

      if (existingCode.rows.length === 0) {
        return employee_code;
      }

      attempts++;
    }

    throw new Error('Failed to generate unique employee code');
  }

  async processFaceImages(faceImages) {
    try {
      logger.info(`Processing ${faceImages.length} face images for enrollment`);
      
      // Convert base64 images to buffers for processing
      const imageBuffers = faceImages.map(imageData => {
        // Remove data URL prefix if present
        const base64Data = imageData.replace(/^data:image\/[a-z]+;base64,/, '');
        return Buffer.from(base64Data, 'base64');
      });

      // Call face service for embedding extraction
      const FormData = require('form-data');
      const formData = new FormData();
      
      imageBuffers.forEach((buffer, index) => {
        formData.append('files', buffer, {
          filename: `face_${index}.jpg`,
          contentType: 'image/jpeg'
        });
      });

      logger.info(`Sending ${imageBuffers.length} images to face service for processing`);
      
      const response = await axios.post(`${FACE_SERVICE_URL}/face/enroll`, formData, {
        headers: { 
          ...formData.getHeaders(),
          'Content-Type': 'multipart/form-data'
        },
        timeout: 30000 // 30 second timeout
      });

      logger.info('Face service response received:', response.data);

      if (response.data && response.data.data && response.data.data.embeddings) {
        logger.info(`Successfully extracted ${response.data.data.embeddings.length} face embeddings`);
        return {
          success: true,
          embeddings: response.data.data.embeddings
        };
      } else {
        logger.error('Face service returned invalid response structure:', {
          hasData: !!response.data,
          hasDataData: !!(response.data && response.data.data),
          hasEmbeddings: !!(response.data && response.data.data && response.data.data.embeddings),
          responseStructure: Object.keys(response.data || {}),
          dataStructure: response.data && response.data.data ? Object.keys(response.data.data) : 'no data.data'
        });
        return {
          success: false,
          message: response.data.message || 'Face processing failed - no embeddings returned'
        };
      }

    } catch (error) {
      logger.error('Face processing error:', error);
      
      if (error.response) {
        logger.error('Face service error response:', error.response.data);
        return {
          success: false,
          message: `Face processing failed: ${error.response.data.detail || error.response.data.message || 'Unknown error'}`
        };
      } else if (error.code === 'ECONNREFUSED') {
        return {
          success: false,
          message: 'Face recognition service is not available. Please ensure the face service is running.'
        };
      } else {
        return {
          success: false,
          message: `Face processing error: ${error.message}`
        };
      }
    }
  }

  async uploadFaceImages(faceImages, employeeCode) {
    try {
      // For now, we'll simulate S3 upload and return mock URLs
      // In production, this would use AWS SDK to upload to S3
      const imageUrls = faceImages.map((_, index) => 
        `https://${S3_BUCKET}.s3.${AWS_REGION}.amazonaws.com/faces/${employeeCode}/face_${index}.jpg`
      );

      return {
        success: true,
        imageUrls,
        profilePictureUrl: imageUrls[0] // Use first image as profile picture
      };

    } catch (error) {
      logger.error('Image upload error:', error);
      return {
        success: false,
        message: 'Failed to upload images to storage'
      };
    }
  }

  /**
   * Enroll face data for existing employee
   * POST /employees/:id/face-enroll
   */
  async enrollExistingEmployee(req, res, next) {
    const client = await db.getClient();
    
    try {
      await client.query('BEGIN');
      
      const { id: employeeId } = req.params;
      const { role: userRole } = req.user;
      
      // Check if user has permission (Manager or Administrator)
      if (!['manager', 'system_administrator'].includes(userRole)) {
        return res.status(403).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only managers and administrators can enroll employees'
          }
        });
      }

      // Check if employee exists
      const employeeQuery = 'SELECT id, employee_code, first_name, last_name, email, face_embeddings FROM users WHERE id = $1';
      const employeeResult = await client.query(employeeQuery, [employeeId]);
      
      if (employeeResult.rows.length === 0) {
        return res.status(404).json({
          success: false,
          error: {
            code: 'EMPLOYEE_NOT_FOUND',
            message: 'Employee not found'
          }
        });
      }

      const employee = employeeResult.rows[0];

      // Process uploaded face images
      const faceImages = [];
      if (req.files && req.files.length > 0) {
        for (const file of req.files) {
          const base64Image = file.buffer.toString('base64');
          faceImages.push(base64Image);
        }
      } else {
        return res.status(400).json({
          success: false,
          error: {
            code: 'NO_FACE_IMAGES',
            message: 'Face images are required for enrollment'
          }
        });
      }

      if (faceImages.length < 4) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_IMAGES',
            message: 'At least 4 face images are required for enrollment'
          }
        });
      }

      // Process face images with face service
      const faceProcessingResult = await this.processFaceImages(faceImages);
      
      if (!faceProcessingResult.success) {
        await client.query('ROLLBACK');
        return res.status(400).json({
          success: false,
          error: {
            code: 'FACE_PROCESSING_FAILED',
            message: faceProcessingResult.message || 'Face processing failed'
          }
        });
      }

      // Upload images to S3 (simulated for now)
      const uploadResult = await this.uploadFaceImages(faceImages, employee.employee_code);
      
      if (!uploadResult.success) {
        await client.query('ROLLBACK');
        return res.status(500).json({
          success: false,
          error: {
            code: 'IMAGE_UPLOAD_FAILED',
            message: uploadResult.message || 'Failed to upload face images'
          }
        });
      }

      // Update employee with face embeddings
      const updateQuery = `
        UPDATE users 
        SET face_embeddings = $1, 
            face_enrolled = true,
            profile_picture_url = $2, 
            updated_at = NOW()
        WHERE id = $3
        RETURNING id, employee_code, first_name, last_name, email
      `;
      
      const updateResult = await client.query(updateQuery, [
        JSON.stringify(faceProcessingResult.embeddings),
        uploadResult.profilePictureUrl,
        employeeId
      ]);

      await client.query('COMMIT');

      logger.info(`Face enrollment completed for employee ${employeeId} by user ${req.user.id}`);

      res.json({
        success: true,
        message: 'Face enrollment completed successfully',
        data: {
          employee: updateResult.rows[0],
          embeddingsCount: faceProcessingResult.embeddings.length,
          imagesUploaded: uploadResult.imageUrls.length
        }
      });

    } catch (error) {
      await client.query('ROLLBACK');
      logger.error('Face enrollment error:', error);
      
      res.status(500).json({
        success: false,
        error: {
          code: 'ENROLLMENT_FAILED',
          message: 'Face enrollment failed due to server error'
        }
      });
    } finally {
      client.release();
    }
  };

  truncateFaceEmbeddings(embeddingsJson) {
    try {
      // embeddingsJson is already a JSONB object from PostgreSQL, no need to parse
      const embeddings = embeddingsJson;
      if (Array.isArray(embeddings) && embeddings.length > 0 && Array.isArray(embeddings[0])) {
        const firstEmbedding = embeddings[0];
        const truncated = firstEmbedding.slice(0, 10).map(val => val.toFixed(3)).join(', ');
        return `[${truncated}...] (${embeddings.length} embeddings, ${firstEmbedding.length}D each)`;
      }
      return 'Invalid embedding format';
    } catch (error) {
      return 'Error parsing embeddings';
    }
  }

  /**
   * Delete employee (Super Admin only)
   * DELETE /employees/:id
   */
  deleteEmployee = async (req, res, next) => {
    console.log('deleteEmployee method called');
    try {
      const { id } = req.params;
      const user = req.user;

      console.log('Delete employee request:', { id, userRole: user.role, userEmail: user.email });

      // Check RBAC - only Super Admin can delete employees
      if (user.role !== 'system_administrator') {
        return res.status(403).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only Super Admins can delete employees'
          }
        });
      }

      // Check if user exists
      const userQuery = `
        SELECT id, first_name, last_name, email, role 
        FROM users 
        WHERE id = $1
      `;
      console.log('Checking user existence with ID:', id);
      const userResult = await db.query(userQuery, [id]);
      console.log('User query result:', userResult.rows);

      if (userResult.rows.length === 0) {
        console.log('User not found in database');
        return res.status(404).json({
          success: false,
          error: {
            code: 'USER_NOT_FOUND',
            message: 'User not found'
          }
        });
      }

      const userToDelete = userResult.rows[0];

      // Prevent deletion of system administrator
      if (userToDelete.role === 'system_administrator') {
        return res.status(400).json({
          success: false,
          error: {
            code: 'INVALID_OPERATION',
            message: 'Cannot delete system administrator accounts'
          }
        });
      }

      // Delete user from database
      const deleteQuery = `
        DELETE FROM users 
        WHERE id = $1 AND role != 'system_administrator'
      `;
      const deleteResult = await db.query(deleteQuery, [id]);

      if (deleteResult.rowCount === 0) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'DELETE_FAILED',
            message: 'Failed to delete user'
          }
        });
      }

      logger.info(`User deleted by Super Admin`, {
        deletedUserId: id,
        deletedUserName: `${userToDelete.first_name} ${userToDelete.last_name}`,
        deletedUserEmail: userToDelete.email,
        deletedBy: user.id,
        deletedByEmail: user.email
      });

      res.json({
        success: true,
        data: {
          message: `User ${userToDelete.first_name} ${userToDelete.last_name} has been permanently deleted`,
          deletedUser: {
            id: userToDelete.id,
            name: `${userToDelete.first_name} ${userToDelete.last_name}`,
            email: userToDelete.email,
            role: userToDelete.role
          }
        }
      });

    } catch (error) {
      logger.error('Delete employee error:', error);
      next(error);
    }
  }

  /**
   * Generate face embeddings from images
   * POST /enrol
   */
  async generateFaceEmbeddings(req, res, next) {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        const error = new Error('Validation failed');
        error.name = 'ValidationError';
        error.details = errors.array();
        return next(error);
      }

      const { face_images } = req.body;
      const user = req.user;

      // Check permissions - only managers and administrators can generate embeddings
      if (!user || !['manager', 'system_administrator', 'super_user'].includes(user.role)) {
        return res.status(403).json({
          success: false,
          error: {
            code: 'INSUFFICIENT_PERMISSIONS',
            message: 'Only managers and administrators can generate face embeddings'
          }
        });
      }

      logger.info(`Generating face embeddings for user ${user.id}`, {
        userId: user.id,
        imageCount: face_images.length
      });

      // Process face images and extract embeddings
      const faceProcessingResult = await this.processFaceImages(face_images);
      
      if (!faceProcessingResult.success) {
        return res.status(400).json({
          success: false,
          error: {
            code: 'FACE_PROCESSING_FAILED',
            message: faceProcessingResult.error || 'Failed to process face images'
          }
        });
      }

      // Return the generated embeddings
      return res.status(200).json({
        success: true,
        data: {
          face_embeddings: faceProcessingResult.embeddings,
          processed_images: faceProcessingResult.processedImages || face_images.length,
          confidence_scores: faceProcessingResult.confidenceScores || [],
          message: 'Face embeddings generated successfully'
        }
      });

    } catch (error) {
      logger.error('Error generating face embeddings:', error);
      return res.status(500).json({
        success: false,
        error: {
          code: 'INTERNAL_SERVER_ERROR',
          message: 'Failed to generate face embeddings'
        }
      });
    }
  }
}

module.exports = new EnhancedEnrollmentController();