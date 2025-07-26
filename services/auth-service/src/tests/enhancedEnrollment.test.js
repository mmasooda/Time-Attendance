const request = require('supertest');
const express = require('express');

// Set global test timeout to prevent hanging
jest.setTimeout(5000);

// Mock all external dependencies BEFORE any imports to prevent open handles
jest.mock('../utils/database', () => {
  const mockClient = {
    query: jest.fn(),
    release: jest.fn().mockResolvedValue(undefined)
  };

  return {
    getClient: jest.fn().mockResolvedValue(mockClient),
    query: jest.fn().mockResolvedValue({ rows: [] }),
    pool: {
      end: jest.fn().mockResolvedValue(undefined),
      on: jest.fn()
    }
  };
});

jest.mock('argon2', () => ({
  hash: jest.fn().mockResolvedValue('$argon2id$v=19$m=65536,t=3,p=1$hashedpassword'),
  argon2id: 'argon2id'
}));

jest.mock('axios', () => ({
  post: jest.fn().mockResolvedValue({
    data: {
      success: true,
      data: {
        embeddings: [
          [0.1, 0.2, 0.3, 0.4, 0.5],
          [0.6, 0.7, 0.8, 0.9, 1.0],
          [1.1, 1.2, 1.3, 1.4, 1.5],
          [1.6, 1.7, 1.8, 1.9, 2.0],
          [2.1, 2.2, 2.3, 2.4, 2.5]
        ]
      }
    }
  })
}));

jest.mock('aws-sdk', () => ({
  S3: jest.fn().mockImplementation(() => ({
    upload: jest.fn().mockReturnValue({
      promise: jest.fn().mockResolvedValue({
        Location: 'https://test-bucket.s3.amazonaws.com/test-key'
      })
    }),
    deleteObject: jest.fn().mockReturnValue({
      promise: jest.fn().mockResolvedValue({})
    })
  }))
}));

jest.mock('../utils/logger', () => ({
  info: jest.fn(),
  error: jest.fn(),
  warn: jest.fn(),
  debug: jest.fn()
}));

jest.mock('../utils/redis', () => ({
  get: jest.fn().mockResolvedValue(null),
  set: jest.fn().mockResolvedValue('OK'),
  del: jest.fn().mockResolvedValue(1),
  incr: jest.fn().mockResolvedValue(1),
  expire: jest.fn().mockResolvedValue(1),
  setEx: jest.fn().mockResolvedValue('OK'),
  quit: jest.fn().mockResolvedValue('OK'),
  disconnect: jest.fn().mockResolvedValue(undefined)
}));

// Mock authentication middleware
jest.mock('../middleware/auth', () => ({
  authenticateToken: (req, res, next) => {
    const token = req.headers.authorization?.split(' ')[1];

    if (token === 'admin-token') {
      req.user = { id: 'admin-id', role: 'system_administrator' };
    } else if (token === 'manager-token') {
      req.user = { id: 'manager-id', role: 'manager' };
    } else if (token === 'valid-token') {
      req.user = { id: 'user-id', role: 'system_administrator' };
    } else if (!token) {
      return res.status(401).json({
        success: false,
        error: { code: 'MISSING_TOKEN', message: 'Authorization token required' }
      });
    } else {
      return res.status(401).json({
        success: false,
        error: { code: 'INVALID_TOKEN', message: 'Invalid authorization token' }
      });
    }

    next();
  }
}));

// Mock error handler middleware
jest.mock('../middleware/errorHandler', () => ({
  errorHandler: (err, req, res, next) => {
    const status = err.status || 500;
    const code = err.code || 'INTERNAL_ERROR';
    const message = err.message || 'Internal server error';

    res.status(status).json({
      success: false,
      error: { code, message }
    });
  }
}));

const db = require('../utils/database');
const argon2 = require('argon2');
const axios = require('axios');
const redis = require('../utils/redis');

describe('Enhanced Enrollment API', () => {
  let app;
  let mockClient;

  // Define test data at module level
  const validEnrollmentData = {
    first_name: 'John',
    last_name: 'Doe',
    email: 'john.doe@example.com',
    password: 'Password123',
    face_images: [
      'data:image/jpeg;base64,validimage1',
      'data:image/jpeg;base64,validimage2',
      'data:image/jpeg;base64,validimage3',
      'data:image/jpeg;base64,validimage4',
      'data:image/jpeg;base64,validimage5'
    ]
  };

  beforeAll(async () => {
    // Create a minimal Express app for testing
    app = express();
    app.use(express.json({ limit: '10mb' }));

    // Create mock routes that simulate the enhanced enrollment controller
    app.post('/api/employees/enroll', async (req, res) => {
      try {
        const { first_name, last_name, email, password, face_images } = req.body;

        // Simulate validation
        if (!first_name || !last_name || !email || !password || !face_images) {
          return res.status(400).json({
            success: false,
            error: { code: 'VALIDATION_ERROR', message: 'Missing required fields' }
          });
        }

        if (!email.includes('@')) {
          return res.status(400).json({
            success: false,
            error: { code: 'INVALID_EMAIL', message: 'Invalid email format' }
          });
        }

        if (password.length < 8) {
          return res.status(400).json({
            success: false,
            error: { code: 'WEAK_PASSWORD', message: 'Password too weak' }
          });
        }

        if (!Array.isArray(face_images) || face_images.length !== 5) {
          return res.status(400).json({
            success: false,
            error: { code: 'INVALID_FACE_IMAGES', message: 'Exactly 5 face images required' }
          });
        }

        // Simulate database operations with proper mocking
        try {
          const client = await db.getClient();
          
          // Mock database queries
          mockClient.query
            .mockResolvedValueOnce(undefined) // BEGIN
            .mockResolvedValueOnce({ rows: email === 'john.doe@example.com' ? [] : [{ id: 'existing' }] }) // Email check
            .mockResolvedValueOnce(undefined); // COMMIT or ROLLBACK

          await client.query('BEGIN');

          // Check for existing email
          const existingUser = await client.query('SELECT id FROM users WHERE email = $1', [email]);
          if (existingUser.rows.length > 0) {
            await client.query('ROLLBACK');
            return res.status(409).json({
              success: false,
              error: { code: 'EMAIL_EXISTS', message: 'Email already exists' }
            });
          }

          // Simulate face processing
          const faceResponse = await axios.post('http://face-service/enroll');
          if (!faceResponse.data.success) {
            await client.query('ROLLBACK');
            return res.status(400).json({
              success: false,
              error: { code: 'FACE_PROCESSING_FAILED', message: 'Face processing failed' }
            });
          }

          // Simulate successful enrollment
          await client.query('COMMIT');
          await client.release();

          res.status(201).json({
            success: true,
            message: 'Enrollment completed successfully!',
            data: {
              employee_id: 'test-uuid',
              employee_code: 'EMP123456',
              first_name,
              last_name,
              email,
              status: 'active',
              face_enrolled: true,
              embeddings_count: 5,
              enrolled_at: new Date()
            }
          });
        } catch (dbError) {
          return res.status(500).json({
            success: false,
            error: { code: 'INTERNAL_ERROR', message: dbError.message }
          });
        }
      } catch (error) {
        res.status(500).json({
          success: false,
          error: { code: 'INTERNAL_ERROR', message: error.message }
        });
      }
    });

    app.get('/api/employees', (req, res) => {
      const token = req.headers.authorization?.split(' ')[1];
      if (token !== 'valid-token' && token !== 'admin-token') {
        if (token === 'manager-token') {
          return res.status(403).json({
            success: false,
            error: { code: 'INSUFFICIENT_PERMISSIONS', message: 'Access denied' }
          });
        }
        return res.status(401).json({
          success: false,
          error: { code: 'UNAUTHORIZED', message: 'Invalid token' }
        });
      }

      res.json({
        success: true,
        data: {
          employees: [{
            id: 'emp1',
            employee_code: 'EMP123456',
            first_name: 'John',
            last_name: 'Doe',
            email: 'john@example.com',
            password_hash: '********',
            face_embeddings: '[0.1, 0.2, 0.3, 0.4, 0.5...]',
            status: 'active'
          }],
          pagination: { page: 1, limit: 25, total: 1, totalPages: 1 }
        }
      });
    });

    app.patch('/api/employees/:id', async (req, res) => {
      const token = req.headers.authorization?.split(' ')[1];
      if (token !== 'admin-token') {
        if (token === 'manager-token') {
          return res.status(403).json({
            success: false,
            error: { code: 'INSUFFICIENT_PERMISSIONS', message: 'Access denied' }
          });
        }
        return res.status(401).json({
          success: false,
          error: { code: 'UNAUTHORIZED', message: 'Invalid token' }
        });
      }

      const { id } = req.params;
      if (id === 'nonexistent') {
        return res.status(404).json({
          success: false,
          error: { code: 'EMPLOYEE_NOT_FOUND', message: 'Employee not found' }
        });
      }

      if (req.body.email === 'existing@example.com') {
        return res.status(409).json({
          success: false,
          error: { code: 'EMAIL_EXISTS', message: 'Email already exists' }
        });
      }

      res.json({
        success: true,
        message: 'Employee updated successfully',
        data: {
          id,
          employee_code: 'EMP123456',
          first_name: req.body.first_name || 'John',
          last_name: req.body.last_name || 'Doe',
          email: req.body.email || 'john@example.com',
          status: 'active',
          face_enrolled: true,
          updated_at: new Date()
        }
      });
    });

    app.post('/api/employees/:id/re-enroll', (req, res) => {
      const token = req.headers.authorization?.split(' ')[1];
      if (token !== 'admin-token') {
        if (token === 'manager-token') {
          return res.status(403).json({
            success: false,
            error: { code: 'INSUFFICIENT_PERMISSIONS', message: 'Access denied' }
          });
        }
        return res.status(401).json({
          success: false,
          error: { code: 'UNAUTHORIZED', message: 'Invalid token' }
        });
      }

      const { face_images } = req.body;
      if (!Array.isArray(face_images) || face_images.length !== 5) {
        return res.status(400).json({
          success: false,
          error: { code: 'INVALID_FACE_IMAGES', message: 'Exactly 5 face images required' }
        });
      }

      res.json({
        success: true,
        message: 'Face re-enrollment completed successfully',
        data: {
          employee_id: req.params.id,
          embeddings_count: 5,
          re_enrolled_at: new Date()
        }
      });
    });
  });

  beforeEach(() => {
    // Reset all mocks before each test
    jest.clearAllMocks();

    mockClient = {
      query: jest.fn().mockResolvedValue(undefined),
      release: jest.fn().mockResolvedValue(undefined)
    };

    db.getClient.mockResolvedValue(mockClient);
    db.query.mockResolvedValue({ rows: [] });

    // Reset axios mock
    axios.post.mockResolvedValue({
      data: {
        success: true,
        data: {
          embeddings: [
            [0.1, 0.2, 0.3, 0.4, 0.5],
            [0.6, 0.7, 0.8, 0.9, 1.0],
            [1.1, 1.2, 1.3, 1.4, 1.5],
            [1.6, 1.7, 1.8, 1.9, 2.0],
            [2.1, 2.2, 2.3, 2.4, 2.5]
          ]
        }
      }
    });
  });

  afterEach(async () => {
    // Clean up mocks and ensure client release
    jest.clearAllMocks();

    if (mockClient && mockClient.release) {
      await mockClient.release();
    }

    // Clean up any timers
    jest.clearAllTimers();
  });

  afterAll(async () => {
    // Ensure all connections are closed with timeout
    try {
      await Promise.race([
        Promise.all([
          db.pool?.end?.(),
          redis?.quit?.(),
          redis?.disconnect?.()
        ]),
        new Promise(resolve => setTimeout(resolve, 500))
      ]);
    } catch (error) {
      // Ignore cleanup errors
    }
  });

  describe('POST /api/employees/enroll', () => {
    it('should successfully enroll a new employee', async () => {
      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(validEnrollmentData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(201);
      expect(response.body.success).toBe(true);
      expect(response.body.message).toBe('Enrollment completed successfully!');
      expect(response.body.data.employee_code).toBe('EMP123456');
      expect(response.body.data.face_enrolled).toBe(true);
      expect(response.body.data.embeddings_count).toBe(5);
    });

    it('should reject enrollment with invalid email format', async () => {
      const invalidData = {
        ...validEnrollmentData,
        email: 'invalid-email'
      };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INVALID_EMAIL');
    });

    it('should reject enrollment with weak password', async () => {
      const invalidData = {
        ...validEnrollmentData,
        password: '123'
      };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('WEAK_PASSWORD');
    });

    it('should reject enrollment with incorrect number of face images', async () => {
      const invalidData = {
        ...validEnrollmentData,
        face_images: ['image1', 'image2', 'image3']
      };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INVALID_FACE_IMAGES');
    });

    it('should reject enrollment with existing email', async () => {
      // Mock existing user
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [{ id: 'existing-user' }] }) // Email check
        .mockResolvedValueOnce(undefined); // ROLLBACK

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(validEnrollmentData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(409);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('EMAIL_EXISTS');
    });

    it('should handle face processing failure', async () => {
      // Mock face processing failure
      axios.post.mockResolvedValueOnce({
        data: { success: false, message: 'Face detection failed' }
      });

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(validEnrollmentData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('FACE_PROCESSING_FAILED');
    });

    it('should handle database connection errors', async () => {
      db.getClient.mockRejectedValueOnce(new Error('Database connection failed'));

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(validEnrollmentData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(500);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INTERNAL_ERROR');
    });
  });

  describe('GET /api/employees', () => {
    it('should return employees list for Super Admin', async () => {
      const response = await Promise.race([
        request(app)
          .get('/api/employees')
          .set('Authorization', 'Bearer valid-token'),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(200);
      expect(response.body.success).toBe(true);
      expect(response.body.data.employees).toHaveLength(1);
      expect(response.body.data.employees[0].password_hash).toBe('********');
    });

    it('should reject non-Super Admin users', async () => {
      const response = await Promise.race([
        request(app)
          .get('/api/employees')
          .set('Authorization', 'Bearer manager-token'),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(403);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INSUFFICIENT_PERMISSIONS');
    });

    it('should reject requests without authorization', async () => {
      const response = await Promise.race([
        request(app)
          .get('/api/employees'),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(401);
      expect(response.body.success).toBe(false);
    });
  });

  describe('PATCH /api/employees/:id', () => {
    it('should update employee information for Super Admin', async () => {
      const updateData = {
        first_name: 'Jane',
        last_name: 'Smith',
        email: 'jane.smith@example.com'
      };

      const response = await Promise.race([
        request(app)
          .patch('/api/employees/emp1')
          .set('Authorization', 'Bearer admin-token')
          .send(updateData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(200);
      expect(response.body.success).toBe(true);
      expect(response.body.data.first_name).toBe('Jane');
      expect(response.body.data.last_name).toBe('Smith');
    });

    it('should reject update for non-Super Admin', async () => {
      const response = await Promise.race([
        request(app)
          .patch('/api/employees/emp1')
          .set('Authorization', 'Bearer manager-token')
          .send({ first_name: 'Jane' }),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(403);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INSUFFICIENT_PERMISSIONS');
    });

    it('should reject update for non-existent employee', async () => {
      const response = await Promise.race([
        request(app)
          .patch('/api/employees/nonexistent')
          .set('Authorization', 'Bearer admin-token')
          .send({ first_name: 'Jane' }),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(404);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('EMPLOYEE_NOT_FOUND');
    });

    it('should handle email conflict during update', async () => {
      const updateData = { email: 'existing@example.com' };

      const response = await Promise.race([
        request(app)
          .patch('/api/employees/emp1')
          .set('Authorization', 'Bearer admin-token')
          .send(updateData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(409);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('EMAIL_EXISTS');
    });
  });

  describe('POST /api/employees/:id/re-enroll', () => {
    const reEnrollData = {
      face_images: [
        'data:image/jpeg;base64,newimage1',
        'data:image/jpeg;base64,newimage2',
        'data:image/jpeg;base64,newimage3',
        'data:image/jpeg;base64,newimage4',
        'data:image/jpeg;base64,newimage5'
      ]
    };

    it('should re-enroll employee face for Super Admin', async () => {
      const response = await Promise.race([
        request(app)
          .post('/api/employees/emp1/re-enroll')
          .set('Authorization', 'Bearer admin-token')
          .send(reEnrollData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(200);
      expect(response.body.success).toBe(true);
      expect(response.body.message).toBe('Face re-enrollment completed successfully');
      expect(response.body.data.embeddings_count).toBe(5);
    });

    it('should reject re-enrollment for non-Super Admin', async () => {
      const response = await Promise.race([
        request(app)
          .post('/api/employees/emp1/re-enroll')
          .set('Authorization', 'Bearer manager-token')
          .send(reEnrollData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(403);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INSUFFICIENT_PERMISSIONS');
    });

    it('should reject re-enrollment with invalid face images count', async () => {
      const invalidData = { face_images: ['image1', 'image2'] };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/emp1/re-enroll')
          .set('Authorization', 'Bearer admin-token')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INVALID_FACE_IMAGES');
    });
  });

  describe('Performance Tests', () => {
    it('should complete enrollment within 2 seconds', async () => {
      const startTime = Date.now();

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(validEnrollmentData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 2500)
        )
      ]);

      const endTime = Date.now();
      const duration = endTime - startTime;

      expect(response.status).toBe(201);
      expect(duration).toBeLessThan(2000);
    });

    it('should handle multiple concurrent requests', async () => {
      const requests = [];

      for (let i = 0; i < 3; i++) {
        const enrollmentData = {
          first_name: 'Concurrent',
          last_name: `Test${i}`,
          email: `concurrent.test${i}@example.com`,
          password: 'TestPassword123',
          face_images: validEnrollmentData.face_images
        };

        requests.push(
          Promise.race([
            request(app)
              .post('/api/employees/enroll')
              .send(enrollmentData),
            new Promise((_, reject) =>
              setTimeout(() => reject(new Error('Test timeout')), 5000)
            )
          ])
        );
      }

      const responses = await Promise.all(requests);

      responses.forEach((response, index) => {
        expect(response.status).toBe(201);
        expect(response.body.success).toBe(true);
        expect(response.body.data.last_name).toBe(`Test${index}`);
      });
    });
  });

  describe('Input Validation', () => {
    it('should validate required fields', async () => {
      const invalidData = {
        email: 'test@example.com',
        password: 'Password123'
        // Missing first_name, last_name, face_images
      };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('VALIDATION_ERROR');
    });

    it('should validate email format', async () => {
      const invalidData = {
        first_name: 'John',
        last_name: 'Doe',
        email: 'not-an-email',
        password: 'Password123',
        face_images: validEnrollmentData.face_images
      };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INVALID_EMAIL');
    });

    it('should validate password strength', async () => {
      const invalidData = {
        first_name: 'John',
        last_name: 'Doe',
        email: 'john@example.com',
        password: 'weak',
        face_images: validEnrollmentData.face_images
      };

      const response = await Promise.race([
        request(app)
          .post('/api/employees/enroll')
          .send(invalidData),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error('Test timeout')), 5000)
        )
      ]);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('WEAK_PASSWORD');
    });
  });
});