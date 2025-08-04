const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const rateLimit = require('express-rate-limit');

const app = express();
const PORT = process.env.PORT || 8055;

// Middleware
app.use(helmet());
app.use(cors());
app.use(express.json({ limit: '50mb' }));
app.use(express.urlencoded({ limit: '50mb', extended: true }));

// Rate limiting
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000, // 15 minutes
  max: 100 // limit each IP to 100 requests per windowMs
});
app.use(limiter);

// Health check endpoint
app.get('/health', (req, res) => {
  res.json({
    status: 'ok',
    service: 'attendance-service',
    timestamp: new Date().toISOString()
  });
});

// Users endpoint
app.get('/items/users', (req, res) => {
  res.json({
    success: true,
    data: [],
    message: 'Users endpoint working'
  });
});

// POST endpoint for user data
app.post('/items/users', (req, res) => {
  try {
    console.log('Received POST request to /items/users');
    console.log('Request body:', JSON.stringify(req.body, null, 2));
    
    res.json({
      success: true,
      data: req.body,
      message: 'User data received successfully'
    });
  } catch (error) {
    console.error('Error processing POST request:', error);
    res.status(500).json({
      success: false,
      error: error.message,
      message: 'Error processing request'
    });
  }
});

// Start server
app.listen(PORT, () => {
  console.log(`Attendance service running on port ${PORT}`);
}); 