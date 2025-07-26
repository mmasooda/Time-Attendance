const express = require('express');
const { body, query } = require('express-validator');
const geofenceController = require('../controllers/geofenceController');

const router = express.Router();

// Validation middleware
const validateLocationValidation = [
  body('latitude')
    .isFloat({ min: -90, max: 90 })
    .withMessage('Latitude must be between -90 and 90'),
  body('longitude')
    .isFloat({ min: -180, max: 180 })
    .withMessage('Longitude must be between -180 and 180'),
  body('employeeId')
    .isUUID()
    .withMessage('Valid employee ID is required'),
  body('accuracy')
    .optional()
    .isFloat({ min: 0 })
    .withMessage('Accuracy must be a positive number')
];

const validateGeofenceCreation = [
  body('type')
    .isIn(['project', 'office'])
    .withMessage('Type must be either "project" or "office"'),
  body('name')
    .isLength({ min: 1, max: 200 })
    .withMessage('Name is required and must be less than 200 characters'),
  body('geofence')
    .isObject()
    .withMessage('Valid GeoJSON geofence is required')
];

// Routes
router.post('/validate', validateLocationValidation, geofenceController.validateLocation);
router.get('/', geofenceController.getGeofences);
router.post('/', validateGeofenceCreation, geofenceController.createGeofence);
router.put('/:id', validateGeofenceCreation, geofenceController.updateGeofence);
router.delete('/:id', geofenceController.deleteGeofence);

module.exports = router;