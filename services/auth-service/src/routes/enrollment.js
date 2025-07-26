const express = require('express');
const { body } = require('express-validator');
const multer = require('multer');
const enrollmentController = require('../controllers/enrollmentController');
const { authenticateToken } = require('../middleware/auth');

const router = express.Router();

// Configure multer for file uploads
const upload = multer({
  storage: multer.memoryStorage(),
  limits: {
    fileSize: 10 * 1024 * 1024, // 10MB limit
    files: 5 // Maximum 5 files
  },
  fileFilter: (req, file, cb) => {
    if (file.mimetype.startsWith('image/')) {
      cb(null, true);
    } else {
      cb(new Error('Only image files are allowed'), false);
    }
  }
});

// Validation middleware for enrollment authorization
const enrollmentAuthValidation = [
  body('sessionToken')
    .isUUID()
    .withMessage('Valid session token is required'),
  body('managerVerification')
    .isObject()
    .withMessage('Manager verification data is required'),
  body('managerVerification.secretCode')
    .optional()
    .isLength({ min: 1 })
    .withMessage('Secret code cannot be empty'),
  body('managerVerification.employeeId')
    .optional()
    .isLength({ min: 1 })
    .withMessage('Employee ID cannot be empty'),
  body('managerVerification.phoneNumber')
    .optional()
    .isMobilePhone()
    .withMessage('Valid phone number is required'),
  body('managerVerification.masterSecretCode')
    .optional()
    .isLength({ min: 1 })
    .withMessage('Master secret code cannot be empty')
];

// Validation middleware for enrollment completion
const enrollmentCompletionValidation = [
  body('sessionToken')
    .isUUID()
    .withMessage('Valid session token is required')
];

// Routes
router.post('/start', authenticateToken, enrollmentController.startEnrollmentSession);
router.post('/authorize', enrollmentAuthValidation, enrollmentController.authorizeEnrollment);
router.post('/complete', upload.array('faceImages', 5), enrollmentCompletionValidation, enrollmentController.completeEnrollment);
router.get('/status', authenticateToken, enrollmentController.getEnrollmentStatus);

module.exports = router;