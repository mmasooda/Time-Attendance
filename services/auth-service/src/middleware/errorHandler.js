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

  // JWT errors
  if (err.name === 'JsonWebTokenError') {
    error = {
      code: 'INVALID_TOKEN',
      message: 'Invalid token provided',
      timestamp: new Date().toISOString()
    };
    return res.status(401).json({ error });
  }

  if (err.name === 'TokenExpiredError') {
    error = {
      code: 'TOKEN_EXPIRED',
      message: 'Token has expired',
      timestamp: new Date().toISOString()
    };
    return res.status(401).json({ error });
  }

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

  // Rate limiting
  if (err.status === 429) {
    error = {
      code: 'RATE_LIMIT_EXCEEDED',
      message: 'Too many requests, please try again later',
      timestamp: new Date().toISOString()
    };
    return res.status(429).json({ error });
  }

  // Authentication errors
  if (err.code === 'INVALID_CREDENTIALS') {
    error = {
      code: 'INVALID_CREDENTIALS',
      message: 'Invalid email or password',
      timestamp: new Date().toISOString()
    };
    return res.status(401).json({ error });
  }

  if (err.code === 'ACCOUNT_LOCKED') {
    error = {
      code: 'ACCOUNT_LOCKED',
      message: 'Account temporarily locked due to too many failed attempts',
      details: { lockoutDuration: err.lockoutDuration },
      timestamp: new Date().toISOString()
    };
    return res.status(423).json({ error });
  }

  // Default 500 error
  res.status(500).json({ error });
};

module.exports = { errorHandler };