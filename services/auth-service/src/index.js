const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const rateLimit = require('express-rate-limit');
require('dotenv').config();

const authRoutes = require('./routes/auth');
const registrationRoutes = require('./routes/registration');
const enrollmentRoutes = require('./routes/enrollment');
const enhancedEnrollmentRoutes = require('./routes/enhancedEnrollment');
const { errorHandler } = require('./middleware/errorHandler');
const logger = require('./utils/logger');

const app = express();
const PORT = process.env.PORT || 3001;

// Security middleware
app.use(helmet());
app.use(cors({
  origin: process.env.CORS_ORIGIN || '*',
  credentials: true
}));

// Rate limiting
const limiter = rateLimit({
  windowMs: parseInt(process.env.RATE_LIMIT_WINDOW_MS) || 15 * 60 * 1000, // 15 minutes
  max: parseInt(process.env.RATE_LIMIT_MAX_REQUESTS) || 100,
  message: 'Too many requests from this IP, please try again later.'
});
app.use(limiter);

// Body parsing
app.use(express.json({ limit: '10mb' }));
app.use(express.urlencoded({ extended: true }));

// Root route - API documentation
app.get('/', (req, res) => {
  res.json({
    service: 'Geo Attendance Auth Service',
    version: '1.0.0',
    status: 'running',
    timestamp: new Date().toISOString(),
    endpoints: {
      health: 'GET /health',
      authentication: {
        login: 'POST /auth/login',
        logout: 'POST /auth/logout',
        refresh: 'POST /auth/refresh',
        profile: 'GET /auth/profile'
      },
      registration: {
        request: 'POST /registration/request',
        pending: 'GET /registration/pending',
        authorize: 'POST /registration/authorize'
      },
      employees: {
        enroll: 'POST /api/employees/enroll',
        list: 'GET /api/employees',
        enrolled: 'GET /api/employees/enrolled',
        update: 'PATCH /api/employees/:id',
        reEnroll: 'POST /api/employees/:id/re-enroll',
        faceEnroll: 'POST /api/employees/:id/face-enroll'
      },
      face_processing: {
        enrol: 'POST /api/enrol'
      },
      enrollment: {
        start: 'POST /enrollment/start',
        authorize: 'POST /enrollment/authorize',
        complete: 'POST /enrollment/complete',
        status: 'GET /enrollment/status'
      }
    },
    documentation: 'Visit the endpoints above for API functionality'
  });
});

// Health check
app.get('/health', (req, res) => {
  res.json({ status: 'ok', service: 'auth-service', timestamp: new Date().toISOString() });
});

// Routes
app.use('/auth', authRoutes);
app.use('/registration', registrationRoutes);
app.use('/enrollment', enrollmentRoutes);
app.use('/api', enhancedEnrollmentRoutes); // Enhanced enrollment endpoints

// Error handling
app.use(errorHandler);

// 404 handler
app.use('*', (req, res) => {
  res.status(404).json({ error: 'Route not found' });
});

app.listen(PORT, () => {
  logger.info(`Auth service listening on port ${PORT}`);
});

module.exports = app;