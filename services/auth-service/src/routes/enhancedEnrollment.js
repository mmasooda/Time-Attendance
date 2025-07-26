const express = require('express');
const { body } = require('express-validator');
const enhancedEnrollmentController = require('../controllers/enhancedEnrollmentController');
const { authenticateToken } = require('../middleware/auth');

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
    .isBase64()
    .withMessage('Face images must be valid base64 encoded images')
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
 * @route POST /employees/enroll
 * @desc Enhanced employee enrollment with name, email, password, and 5 face images
 * @access Public
 */
router.post('/employees/enroll', validateEnrollment, enhancedEnrollmentController.enrollEmployee);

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

module.exports = router;