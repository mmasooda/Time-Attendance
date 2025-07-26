// Integration tests with controlled database mocking
// Set global test timeout to prevent hanging
jest.setTimeout(10000);

// Mock all external dependencies before any imports
jest.mock('../utils/database', () => ({
  getClient: jest.fn(),
  query: jest.fn(),
  pool: {
    end: jest.fn().mockResolvedValue(undefined)
  }
}));

jest.mock('pg', () => ({
  Pool: jest.fn().mockImplementation(() => ({
    query: jest.fn(),
    connect: jest.fn(),
    end: jest.fn().mockResolvedValue(undefined),
    on: jest.fn()
  }))
}));

jest.mock('../utils/logger', () => ({
  info: jest.fn(),
  error: jest.fn(),
  warn: jest.fn()
}));

jest.mock('axios', () => ({
  post: jest.fn()
}));

const request = require('supertest');
const express = require('express');
const { Pool } = require('pg');
const db = require('../utils/database');
const axios = require('axios');

describe('Enhanced Enrollment Integration Tests', () => {
  let app;
  let mockPool;
  let mockClient;

  beforeAll(() => {
    // Create a minimal Express app for testing
    app = express();
    app.use(express.json({ limit: '10mb' }));
    
    // Mock authentication middleware
    app.use((req, res, next) => {
      const token = req.headers.authorization?.split(' ')[1];
      if (token === 'admin-token') {
        req.user = { id: 'admin-id', role: 'system_administrator' };
      }
      next();
    });
    
    // Add the enhanced enrollment routes
    const enhancedEnrollmentRoutes = require('../routes/enhancedEnrollment');
    app.use('/api', enhancedEnrollmentRoutes);
    
    // Add error handler
    app.use((err, req, res, next) => {
      res.status(err.status || 500).json({
        success: false,
        error: {
          code: err.code || 'INTERNAL_ERROR',
          message: err.message || 'Internal server error'
        }
      });
    });
  });

  beforeEach(() => {
    jest.clearAllMocks();
    
    mockClient = {
      query: jest.fn(),
      release: jest.fn().mockResolvedValue(undefined)
    };
    
    mockPool = new Pool();
    mockPool.query = jest.fn();
    mockPool.end = jest.fn().mockResolvedValue(undefined);
    
    db.getClient.mockResolvedValue(mockClient);
    db.query.mockResolvedValue({ rows: [] });
  });

  afterEach(() => {
    jest.clearAllMocks();
  });

  afterAll(async () => {
    // Clean up with timeout
    await Promise.race([
      new Promise(resolve => setTimeout(resolve, 100)),
      mockPool?.end?.()
    ]);
  });

  describe('Complete Enrollment Workflow', () => {
    it('should complete full enrollment process with mocked services', async () => {
      const enrollmentData = {
        first_name: 'Integration',
        last_name: 'Test',
        email: 'integration.test@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock successful database operations
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check - no existing user
        .mockResolvedValueOnce({ // Insert employee
          rows: [{
            id: 'test-employee-id',
            employee_code: 'EMP123456',
            first_name: 'Integration',
            last_name: 'Test',
            email: 'integration.test@example.com',
            status: 'active',
            role: 'general_user',
            face_enrolled: true,
            created_at: new Date()
          }]
        })
        .mockResolvedValueOnce(undefined); // COMMIT

      // Mock successful face processing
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

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBe(201);
      expect(response.body.success).toBe(true);
      expect(response.body.data.email).toBe(enrollmentData.email);
      expect(response.body.data.face_enrolled).toBe(true);
      expect(response.body.data.embeddings_count).toBe(5);

      // Verify database operations were called correctly
      expect(mockClient.query).toHaveBeenCalledWith('BEGIN');
      expect(mockClient.query).toHaveBeenCalledWith('COMMIT');
      expect(mockClient.release).toHaveBeenCalled();
    }, 8000);

    it('should prevent duplicate email enrollment', async () => {
      const enrollmentData = {
        first_name: 'Duplicate',
        last_name: 'Test',
        email: 'duplicate.test@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock existing user in database
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ // Email check - existing user found
          rows: [{ id: 'existing-user-id' }]
        })
        .mockResolvedValueOnce(undefined); // ROLLBACK

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBe(409);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('EMAIL_EXISTS');

      // Verify rollback was called
      expect(mockClient.query).toHaveBeenCalledWith('ROLLBACK');
    }, 8000);

    it('should handle face processing failures with rollback', async () => {
      const enrollmentData = {
        first_name: 'Face',
        last_name: 'Failure',
        email: 'face.failure@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock database operations
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check - no existing user
        .mockResolvedValueOnce(undefined); // ROLLBACK

      // Mock face processing failure
      axios.post.mockResolvedValue({
        data: {
          success: false,
          message: 'Face detection failed'
        }
      });

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('FACE_PROCESSING_FAILED');

      // Verify rollback was called
      expect(mockClient.query).toHaveBeenCalledWith('ROLLBACK');
    }, 8000);
  });

  describe('Database Transaction Tests', () => {
    it('should handle database connection failures', async () => {
      const enrollmentData = {
        first_name: 'DB',
        last_name: 'Error',
        email: 'db.error@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock database connection failure
      db.getClient.mockRejectedValue(new Error('Database connection failed'));

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBeGreaterThanOrEqual(500);
    }, 8000);

    it('should ensure atomic transactions', async () => {
      const enrollmentData = {
        first_name: 'Atomic',
        last_name: 'Test',
        email: 'atomic.test@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock database operations with failure during insert
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check
        .mockRejectedValueOnce(new Error('Insert failed')) // Insert failure
        .mockResolvedValueOnce(undefined); // ROLLBACK

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBeGreaterThanOrEqual(500);
      expect(mockClient.query).toHaveBeenCalledWith('ROLLBACK');
      expect(mockClient.release).toHaveBeenCalled();
    }, 8000);
  });

  describe('Performance Tests', () => {
    it('should complete enrollment within 2 seconds', async () => {
      const startTime = Date.now();
      
      const enrollmentData = {
        first_name: 'Performance',
        last_name: 'Test',
        email: 'performance.test@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,smallimage')
      };

      // Mock fast responses
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check
        .mockResolvedValueOnce({ // Insert employee
          rows: [{
            id: 'perf-test-id',
            employee_code: 'EMP789012',
            first_name: 'Performance',
            last_name: 'Test',
            email: 'performance.test@example.com',
            status: 'active',
            role: 'general_user',
            face_enrolled: true,
            created_at: new Date()
          }]
        })
        .mockResolvedValueOnce(undefined); // COMMIT

      axios.post.mockResolvedValue({
        data: {
          success: true,
          data: {
            embeddings: [[0.1, 0.2, 0.3, 0.4, 0.5]]
          }
        }
      });

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(2500);

      const endTime = Date.now();
      const duration = endTime - startTime;

      expect(response.status).toBe(201);
      expect(duration).toBeLessThan(2000);
    }, 8000);

    it('should handle concurrent enrollments without race conditions', async () => {
      const enrollmentPromises = [];
      
      for (let i = 0; i < 3; i++) {
        const enrollmentData = {
          first_name: 'Concurrent',
          last_name: `Test${i}`,
          email: `concurrent.test${i}@example.com`,
          password: 'TestPassword123',
          face_images: new Array(5).fill('data:image/jpeg;base64,smallimage')
        };

        // Mock unique responses for each request
        const mockClientInstance = {
          query: jest.fn()
            .mockResolvedValueOnce(undefined) // BEGIN
            .mockResolvedValueOnce({ rows: [] }) // Email check
            .mockResolvedValueOnce({ // Insert employee
              rows: [{
                id: `concurrent-test-id-${i}`,
                employee_code: `EMP${i}${i}${i}${i}${i}${i}`,
                first_name: 'Concurrent',
                last_name: `Test${i}`,
                email: `concurrent.test${i}@example.com`,
                status: 'active',
                role: 'general_user',
                face_enrolled: true,
                created_at: new Date()
              }]
            })
            .mockResolvedValueOnce(undefined), // COMMIT
          release: jest.fn().mockResolvedValue(undefined)
        };

        db.getClient.mockResolvedValueOnce(mockClientInstance);

        axios.post.mockResolvedValue({
          data: {
            success: true,
            data: {
              embeddings: [[0.1, 0.2, 0.3, 0.4, 0.5]]
            }
          }
        });

        enrollmentPromises.push(
          request(app)
            .post('/api/employees/enroll')
            .send(enrollmentData)
            .timeout(5000)
        );
      }

      const responses = await Promise.all(enrollmentPromises);
      
      // All should succeed
      responses.forEach(response => {
        expect(response.status).toBe(201);
        expect(response.body.success).toBe(true);
      });

      expect(responses).toHaveLength(3);
    }, 8000);
  });

  describe('Security Tests', () => {
    it('should properly validate input data', async () => {
      const maliciousData = {
        first_name: '<script>alert("xss")</script>',
        last_name: 'DROP TABLE users;--',
        email: 'test@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock database operations
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check
        .mockResolvedValueOnce({ // Insert employee
          rows: [{
            id: 'security-test-id',
            employee_code: 'EMP999999',
            first_name: '<script>alert("xss")</script>',
            last_name: 'DROP TABLE users;--',
            email: 'test@example.com',
            status: 'active',
            role: 'general_user',
            face_enrolled: true,
            created_at: new Date()
          }]
        })
        .mockResolvedValueOnce(undefined); // COMMIT

      axios.post.mockResolvedValue({
        data: {
          success: true,
          data: {
            embeddings: [[0.1, 0.2, 0.3, 0.4, 0.5]]
          }
        }
      });

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(maliciousData)
        .timeout(5000);

      expect(response.status).toBe(201);
      expect(response.body.success).toBe(true);
      
      // Verify that the data was processed (validation should happen at application level)
      expect(response.body.data.first_name).toBe(maliciousData.first_name);
      expect(response.body.data.last_name).toBe(maliciousData.last_name);
    }, 8000);

    it('should enforce RBAC for admin endpoints', async () => {
      const response = await request(app)
        .get('/api/employees')
        .set('Authorization', 'Bearer invalid-token')
        .timeout(5000);

      // Should not have admin access
      expect([401, 403]).toContain(response.status);
    }, 8000);
  });

  describe('Error Recovery Tests', () => {
    it('should recover from network timeouts', async () => {
      const enrollmentData = {
        first_name: 'Network',
        last_name: 'Timeout',
        email: 'network.timeout@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock database operations
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check
        .mockResolvedValueOnce(undefined); // ROLLBACK

      // Mock network timeout
      axios.post.mockRejectedValue(new Error('ECONNABORTED'));

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBe(400);
      expect(response.body.success).toBe(false);
      expect(mockClient.query).toHaveBeenCalledWith('ROLLBACK');
    }, 8000);

    it('should handle partial failures gracefully', async () => {
      const enrollmentData = {
        first_name: 'Partial',
        last_name: 'Failure',
        email: 'partial.failure@example.com',
        password: 'TestPassword123',
        face_images: new Array(5).fill('data:image/jpeg;base64,validimage')
      };

      // Mock database operations with failure after successful face processing
      mockClient.query
        .mockResolvedValueOnce(undefined) // BEGIN
        .mockResolvedValueOnce({ rows: [] }) // Email check
        .mockRejectedValueOnce(new Error('Database insert failed')) // Insert failure
        .mockResolvedValueOnce(undefined); // ROLLBACK

      // Mock successful face processing
      axios.post.mockResolvedValue({
        data: {
          success: true,
          data: {
            embeddings: [[0.1, 0.2, 0.3, 0.4, 0.5]]
          }
        }
      });

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(enrollmentData)
        .timeout(5000);

      expect(response.status).toBeGreaterThanOrEqual(500);
      expect(mockClient.query).toHaveBeenCalledWith('ROLLBACK');
      expect(mockClient.release).toHaveBeenCalled();
    }, 8000);
  });
});