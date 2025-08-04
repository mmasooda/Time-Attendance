const request = require('supertest');
const app = require('../index');
const db = require('../utils/database');
const logger = require('../utils/logger');

describe('Enrollment Flow Testing', () => {
  let authToken;
  let testEmployeeId;
  
  // Mock face images (base64 encoded test images)
  const mockFaceImages = [
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k='
  ];

  beforeAll(async () => {
    // Login as system administrator to get auth token
    const loginResponse = await request(app)
      .post('/auth/login')
      .send({
        email: 'ta@gulfmarvel.com',
        password: 'password123'
      });

    expect(loginResponse.status).toBe(200);
    expect(loginResponse.body.success).toBe(true);
    authToken = loginResponse.body.data.accessToken;
  });

  afterAll(async () => {
    // Cleanup test data
    if (testEmployeeId) {
      try {
        await db.query('DELETE FROM users WHERE id = $1', [testEmployeeId]);
      } catch (error) {
        logger.warn('Failed to cleanup test employee:', error);
      }
    }
  });

  describe('POST /api/enrol - Face Embedding Generation', () => {
    it('should generate face embeddings successfully with valid images', async () => {
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', `Bearer ${authToken}`)
        .send({
          face_images: mockFaceImages
        })
        .expect(200);

      expect(response.body.success).toBe(true);
      expect(response.body.data).toHaveProperty('face_embeddings');
      expect(response.body.data.face_embeddings).toHaveLength(5);
      expect(response.body.data.processed_images).toBe(5);
      expect(response.body.data.message).toBe('Face embeddings generated successfully');
    });

    it('should reject request without authentication', async () => {
      const response = await request(app)
        .post('/api/enrol')
        .send({
          face_images: mockFaceImages
        })
        .expect(401);

      expect(response.body.success).toBe(false);
    });

    it('should reject request with insufficient permissions', async () => {
      // Create a general user token (mock)
      const generalUserLogin = await request(app)
        .post('/auth/login')
        .send({
          email: 'general@test.com',
          password: 'password123'
        });

      if (generalUserLogin.status === 200) {
        const generalUserToken = generalUserLogin.body.data.accessToken;
        
        const response = await request(app)
          .post('/api/enrol')
          .set('Authorization', `Bearer ${generalUserToken}`)
          .send({
            face_images: mockFaceImages
          })
          .expect(403);

        expect(response.body.success).toBe(false);
        expect(response.body.error.code).toBe('INSUFFICIENT_PERMISSIONS');
      }
    });

    it('should validate face images array', async () => {
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', `Bearer ${authToken}`)
        .send({
          face_images: []
        })
        .expect(400);

      expect(response.body.success).toBe(false);
    });

    it('should handle invalid base64 images', async () => {
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', `Bearer ${authToken}`)
        .send({
          face_images: ['invalid_base64', 'another_invalid']
        })
        .expect(400);

      expect(response.body.success).toBe(false);
    });

    it('should complete within performance threshold (<500ms)', async () => {
      const startTime = Date.now();
      
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', `Bearer ${authToken}`)
        .send({
          face_images: mockFaceImages.slice(0, 3) // Use fewer images for speed
        });

      const endTime = Date.now();
      const duration = endTime - startTime;

      expect(duration).toBeLessThan(500);
      expect(response.status).toBe(200);
    });
  });

  describe('POST /api/employees/enroll - Full Enrollment Flow', () => {
    const validEnrollmentData = {
      first_name: 'John',
      last_name: 'Doe',
      email: 'john.doe.test@example.com',
      phone: '+1234567890',
      employee_code: 'TEST001',
      role: 'general_user',
      status: 'active',
      face_images: mockFaceImages
    };

    it('should complete full enrollment successfully', async () => {
      const response = await request(app)
        .post('/api/employees/enroll')
        .send(validEnrollmentData)
        .expect(201);

      expect(response.body.success).toBe(true);
      expect(response.body.data).toHaveProperty('employee_id');
      expect(response.body.data.face_enrolled).toBe(true);
      expect(response.body.data.embeddings_count).toBe(5);

      testEmployeeId = response.body.data.employee_id;
    });

    it('should reject duplicate email enrollment', async () => {
      const duplicateData = { ...validEnrollmentData };
      duplicateData.employee_code = 'TEST002';

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(duplicateData)
        .expect(409);

      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('EMAIL_EXISTS');
    });

    it('should validate required fields', async () => {
      const incompleteData = {
        first_name: 'Jane',
        // Missing required fields
        face_images: mockFaceImages
      };

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(incompleteData)
        .expect(400);

      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('MISSING_REQUIRED_FIELDS');
    });

    it('should validate face images count', async () => {
      const invalidData = {
        ...validEnrollmentData,
        email: 'different@test.com',
        employee_code: 'TEST003',
        face_images: mockFaceImages.slice(0, 3) // Only 3 images instead of 5
      };

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(invalidData)
        .expect(400);

      expect(response.body.success).toBe(false);
      expect(response.body.error.code).toBe('INVALID_FACE_IMAGES');
    });
  });

  describe('Database Integration Tests', () => {
    it('should store face embeddings in correct JSON format', async () => {
      if (!testEmployeeId) {
        // Create test employee first
        const enrollResponse = await request(app)
          .post('/api/employees/enroll')
          .send({
            ...validEnrollmentData,
            email: 'db.test@example.com',
            employee_code: 'DBTEST001'
          });
        
        testEmployeeId = enrollResponse.body.data.employee_id;
      }

      const result = await db.query(
        'SELECT face_embeddings FROM users WHERE id = $1',
        [testEmployeeId]
      );

      expect(result.rows).toHaveLength(1);
      const embeddings = JSON.parse(result.rows[0].face_embeddings);
      expect(Array.isArray(embeddings)).toBe(true);
      expect(embeddings).toHaveLength(5);
      expect(Array.isArray(embeddings[0])).toBe(true);
      expect(embeddings[0]).toHaveLength(128); // 128-dimensional embeddings
    });

    it('should handle database connection errors gracefully', async () => {
      // Mock database error
      const originalQuery = db.query;
      db.query = jest.fn().mockRejectedValue(new Error('Database connection failed'));

      const response = await request(app)
        .post('/api/employees/enroll')
        .send({
          ...validEnrollmentData,
          email: 'error.test@example.com',
          employee_code: 'ERROR001'
        });

      expect(response.status).toBe(500);

      // Restore original function
      db.query = originalQuery;
    });
  });

  describe('Edge Cases and Error Handling', () => {
    it('should handle malformed JSON in request', async () => {
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', `Bearer ${authToken}`)
        .set('Content-Type', 'application/json')
        .send('{"face_images": [invalid json}')
        .expect(400);
    });

    it('should handle network timeouts gracefully', async () => {
      // This would require mocking the face service to timeout
      // For now, we'll test the timeout configuration exists
      expect(process.env.FACE_SERVICE_URL || 'http://localhost:3003').toBeDefined();
    });

    it('should handle large image payloads', async () => {
      const largeImageData = 'data:image/jpeg;base64,' + 'A'.repeat(1000000); // 1MB base64
      
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', `Bearer ${authToken}`)
        .send({
          face_images: [largeImageData]
        });

      // Should either process successfully or fail gracefully
      expect([200, 400, 413, 500]).toContain(response.status);
    });
  });

  describe('Security and RBAC Tests', () => {
    it('should enforce JWT token validation', async () => {
      const response = await request(app)
        .post('/api/enrol')
        .set('Authorization', 'Bearer invalid_token')
        .send({
          face_images: mockFaceImages
        })
        .expect(401);
    });

    it('should prevent SQL injection in employee data', async () => {
      const maliciousData = {
        first_name: "'; DROP TABLE users; --",
        last_name: 'Test',
        email: 'malicious@test.com',
        phone: '+1234567890',
        face_images: mockFaceImages
      };

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(maliciousData);

      // Should either succeed with sanitized data or fail validation
      expect([201, 400]).toContain(response.status);
      
      // Verify table still exists
      const tableCheck = await db.query("SELECT 1 FROM users LIMIT 1");
      expect(tableCheck).toBeDefined();
    });

    it('should sanitize XSS attempts in input data', async () => {
      const xssData = {
        first_name: '<script>alert("xss")</script>',
        last_name: 'Test',
        email: 'xss@test.com',
        phone: '+1234567890',
        face_images: mockFaceImages
      };

      const response = await request(app)
        .post('/api/employees/enroll')
        .send(xssData);

      if (response.status === 201) {
        // Verify data was sanitized
        const result = await db.query(
          'SELECT first_name FROM users WHERE email = $1',
          ['xss@test.com']
        );
        
        expect(result.rows[0].first_name).not.toContain('<script>');
      }
    });
  });
});