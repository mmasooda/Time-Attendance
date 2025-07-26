const logger = require('../utils/logger');

const errorHandler = (err, req, res, next) => {
  logger.error('Error occurred:', {
    error: err.message,
    stack: err.stack,
    url: req.url,
    method: req.method,
    ip: req.ip
  });

  // Default error
  let error = {
    code: 'INTERNAL_SERVER_ERROR',
    message: 'An unexpected error occurred',
    timestamp: new Date().toISOString()
  };

  // Validation errors
  if (err.name === 'ValidationError') {
    error = {
      code: 'VALIDATION_ERROR',
      message: err.message,
      details: err.details || {},
      timestamp: new Date().toISOString()
    };
    return res.status(400).json({ error });
  }

  // Database errors
  if (err.code === '23505') { // Unique constraint violation
    error = {
      code: 'DUPLICATE_ENTRY',
      message: 'Resource already exists',
      timestamp: new Date().toISOString()
    };
    return res.status(409).json({ error });
  }

  // Geofence specific errors
  if (err.code === 'GEOFENCE_VIOLATION') {
    error = {
      code: 'GEOFENCE_VIOLATION',
      message: 'Location is outside the designated work area',
      details: err.details || {},
      timestamp: new Date().toISOString()
    };
    return res.status(400).json({ error });
  }

  // Default 500 error
  res.status(500).json({ error });
};

module.exports = { errorHandler };