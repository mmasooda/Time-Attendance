const express = require('express');
const { body } = require('express-validator');
const multer = require('multer');
const enhancedEnrollmentController = require('../controllers/enhancedEnrollmentController');
const { authenticateToken } = require('../middleware/auth');
const db = require('../utils/database');
const logger = require('../utils/logger');

// Configure multer for file uploads
const upload = multer({
  storage: multer.memoryStorage(),
  limits: {
    fileSize: 5 * 1024 * 1024, // 5MB per file
    files: 10 // Maximum 10 files
  },
  fileFilter: (req, file, cb) => {
    if (file.mimetype.startsWith('image/')) {
      cb(null, true);
    } else {
      cb(new Error('Only image files are allowed'), false);
    }
  }
});

const router = express.Router();

// Validation middleware for enhanced enrollment
const validateEnrollment = [
  body('first_name')
    .trim()
    .isLength({ min: 1, max: 100 })
    .withMessage('First name is required and must be between 1-100 characters'),

  body('last_name')
    .trim()
    .isLength({ min: 1, max: 100 })
    .withMessage('Last name is required and must be between 1-100 characters'),

  body('email')
    .isEmail()
    .normalizeEmail()
    .withMessage('Valid email address is required'),

  body('phone')
    .trim()
    .isLength({ min: 1 })
    .withMessage('Phone number is required'),

  body('employee_code')
    .optional()
    .trim()
    .isLength({ max: 50 })
    .withMessage('Employee code must be less than 50 characters'),

  body('status')
    .optional()
    .isIn(['', 'unregistered', 'active', 'inactive'])
    .withMessage('Status must be unregistered, active, or inactive'),

  body('role')
    .optional()
    .isIn(['', 'employee', 'general_user', 'manager', 'super_user'])
    .withMessage('Role must be employee, general_user, manager, or super_user'),

  body('attachment_type')
    .optional()
    .isIn(['', 'office', 'project'])
    .withMessage('Attachment type must be office or project'),

  body('attachment_id')
    .optional()
    .trim()
    .isLength({ max: 50 })
    .withMessage('Attachment ID must be less than 50 characters'),

  body('manager_id')
    .optional()
    .trim()
    .isLength({ max: 50 })
    .withMessage('Manager ID must be less than 50 characters'),

  body('face_images')
    .isArray({ min: 5, max: 5 })
    .withMessage('Exactly 5 face images are required'),

  body('face_images.*')
    .custom((value) => {
      // Allow both pure base64 and data URL format
      if (typeof value !== 'string') return false;
      
      // Check if it's a data URL
      if (value.startsWith('data:image/')) {
        const base64Part = value.split(',')[1];
        if (!base64Part) return false;
        // Validate the base64 part
        return /^[A-Za-z0-9+/]*={0,2}$/.test(base64Part);
      }
      
      // Check if it's pure base64
      return /^[A-Za-z0-9+/]*={0,2}$/.test(value);
    })
    .withMessage('Face images must be valid base64 encoded images or data URLs')
];

// Validation middleware for employee updates
const validateEmployeeUpdate = [
  body('first_name')
    .optional()
    .trim()
    .isLength({ min: 1, max: 100 })
    .withMessage('First name must be between 1-100 characters'),

  body('last_name')
    .optional()
    .trim()
    .isLength({ min: 1, max: 100 })
    .withMessage('Last name must be between 1-100 characters'),

  body('email')
    .optional()
    .isEmail()
    .normalizeEmail()
    .withMessage('Valid email address is required'),

  body('password')
    .optional()
    .isLength({ min: 8 })
    .withMessage('Password must be at least 8 characters long')
    .matches(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)/)
    .withMessage('Password must contain at least one lowercase letter, one uppercase letter, and one number')
];

// Validation middleware for face re-enrollment
const validateFaceReEnrollment = [
  body('face_images')
    .isArray({ min: 5, max: 5 })
    .withMessage('Exactly 5 face images are required'),

  body('face_images.*')
    .isBase64()
    .withMessage('Face images must be valid base64 encoded images')
];

/**
 * @route POST /enrol
 * @desc Generate face embeddings from images (for testing enrollment flow)
 * @access Private (Manager/Administrator)
 */
router.post('/enrol', authenticateToken, [
  body('face_images')
    .isArray({ min: 1, max: 10 })
    .withMessage('Face images array is required (1-10 images)'),
  body('face_images.*')
    .custom((value) => {
      // Allow both pure base64 and data URL format
      if (typeof value !== 'string') return false;
      
      // Check if it's a data URL
      if (value.startsWith('data:image/')) {
        const base64Part = value.split(',')[1];
        if (!base64Part) return false;
        // Validate the base64 part
        return /^[A-Za-z0-9+/]*={0,2}$/.test(base64Part);
      }
      
      // Check if it's pure base64
      return /^[A-Za-z0-9+/]*={0,2}$/.test(value);
    })
    .withMessage('Face images must be valid base64 encoded images or data URLs')
], enhancedEnrollmentController.generateFaceEmbeddings);

/**
 * @route POST /employees/enroll
 * @desc Enhanced employee enrollment with name, email, password, and 5 face images
 * @access Private (Manager/Administrator)
 */
router.post('/employees/enroll', authenticateToken, validateEnrollment, enhancedEnrollmentController.enrollEmployee.bind(enhancedEnrollmentController));

/**
 * @route GET /employees
 * @desc Get all employees (Super Admin only)
 * @access Private (Super Admin)
 */
router.get('/employees', authenticateToken, enhancedEnrollmentController.getAllEmployees);

/**
 * @route GET /employees/enrolled
 * @desc Get only enrolled employees (for mobile app display)
 * @access Private (Authenticated users)
 */
router.get('/employees/enrolled', authenticateToken, enhancedEnrollmentController.getEnrolledEmployees);

/**
 * @route PATCH /employees/:id
 * @desc Update employee information (Super Admin only)
 * @access Private (Super Admin)
 */
router.patch('/employees/:id', authenticateToken, validateEmployeeUpdate, enhancedEnrollmentController.updateEmployee);

/**
 * @route POST /employees/:id/re-enroll
 * @desc Re-enroll employee face data (Super Admin only)
 * @access Private (Super Admin)
 */
router.post('/employees/:id/re-enroll', authenticateToken, validateFaceReEnrollment, enhancedEnrollmentController.reEnrollEmployee);

/**
 * @route POST /employees/:id/face-enroll
 * @desc Enroll face data for existing employee (Manager/Administrator only)
 * @access Private (Manager/Administrator)
 */
router.post('/employees/:id/face-enroll', authenticateToken, upload.array('face_images', 10), enhancedEnrollmentController.enrollExistingEmployee);

/**
 * @route DELETE /employees/:id
 * @desc Delete employee (Super Admin only)
 * @access Private (Super Admin)
 */
router.delete('/employees/:id', authenticateToken, enhancedEnrollmentController.deleteEmployee);

/**
 * @route GET /users/:userId/face-embeddings
 * @desc Get user's face embeddings for verification
 * @access Private (User can access their own data, Admin can access any)
 */
router.get('/users/:userId/face-embeddings', authenticateToken, async (req, res) => {
  try {
    const { userId } = req.params;
    
    // Check if user is requesting their own data or is admin
    if (req.user.id !== userId && req.user.role !== 'system_administrator') {
      return res.status(403).json({
        success: false,
        error: 'Access denied'
      });
    }

    const client = await db.getClient();
    
    const result = await client.query(
      'SELECT face_embeddings FROM users WHERE id = $1 AND face_enrolled = true',
      [userId]
    );

    if (result.rows.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'User not found or not enrolled'
      });
    }

    res.json({
      success: true,
      data: {
        face_embeddings: result.rows[0].face_embeddings
      }
    });

  } catch (error) {
    logger.error('Error getting face embeddings:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error'
    });
  }
});

module.exports = router;