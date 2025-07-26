const express = require('express');
const { body } = require('express-validator');
const registrationController = require('../controllers/registrationController');
const { authenticateToken, requireRole } = require('../middleware/auth');

const router = express.Router();

// Validation middleware for registration
const registrationValidation = [
  body('firstName')
    .isLength({ min: 1, max: 100 })
    .withMessage('First name is required and must be less than 100 characters'),
  body('lastName')
    .isLength({ min: 1, max: 100 })
    .withMessage('Last name is required and must be less than 100 characters'),
  body('email')
    .isEmail()
    .normalizeEmail()
    .withMessage('Valid email is required'),
  body('phone')
    .isMobilePhone()
    .withMessage('Valid phone number is required'),
  body('attachmentType')
    .isIn(['office', 'project'])
    .withMessage('Attachment type must be either "office" or "project"'),
  body('attachmentId')
    .isUUID()
    .withMessage('Valid attachment ID is required')
];

// Validation middleware for authorization
const authorizationValidation = [
  body('requestId')
    .isUUID()
    .withMessage('Valid request ID is required'),
  body('action')
    .isIn(['authorize', 'reject'])
    .withMessage('Action must be either "authorize" or "reject"'),
  body('role')
    .optional()
    .isIn(['general_user', 'manager', 'super_user'])
    .withMessage('Role must be one of: general_user, manager, super_user'),
  body('rejectionReason')
    .optional()
    .isLength({ min: 1, max: 500 })
    .withMessage('Rejection reason must be less than 500 characters')
];

// Routes
router.post('/register', registrationValidation, registrationController.register);
router.post('/authorize', authenticateToken, requireRole(['system_administrator']), authorizationValidation, registrationController.authorizeUser);
router.get('/pending', authenticateToken, requireRole(['system_administrator']), registrationController.getPendingRequests);

module.exports = router;