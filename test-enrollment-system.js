#!/usr/bin/env node

const axios = require('axios');
const fs = require('fs');
const path = require('path');

// Test configuration
const CONFIG = {
  AUTH_SERVICE_URL: 'http://localhost:3001',
  FACE_SERVICE_URL: 'http://localhost:3003',
  WEB_ADMIN_URL: 'http://localhost:3000',
  TEST_CREDENTIALS: {
    email: 'ta@gulfmarvel.com',
    password: 'password123'
  },
  MOCK_FACE_IMAGES: [
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k=',
    'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAv/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAAAAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCdABmX/9k='
  ]
};

class EnrollmentSystemTester {
  constructor() {
    this.authToken = null;
    this.testResults = {
      timestamp: new Date().toISOString(),
      tests: [],
      summary: {
        total: 0,
        passed: 0,
        failed: 0,
        errors: []
      }
    };
  }

  log(message, type = 'info') {
    const timestamp = new Date().toISOString();
    const prefix = type === 'error' ? '❌' : type === 'success' ? '✅' : 'ℹ️';
    console.log(`${prefix} [${timestamp}] ${message}`);
  }

  async runTest(testName, testFunction) {
    this.log(`Running test: ${testName}`);
    this.testResults.summary.total++;
    
    const startTime = Date.now();
    try {
      await testFunction();
      const duration = Date.now() - startTime;
      
      this.testResults.tests.push({
        name: testName,
        status: 'PASSED',
        duration,
        timestamp: new Date().toISOString()
      });
      
      this.testResults.summary.passed++;
      this.log(`✅ ${testName} - PASSED (${duration}ms)`, 'success');
    } catch (error) {
      const duration = Date.now() - startTime;
      
      this.testResults.tests.push({
        name: testName,
        status: 'FAILED',
        duration,
        error: error.message,
        timestamp: new Date().toISOString()
      });
      
      this.testResults.summary.failed++;
      this.testResults.summary.errors.push({
        test: testName,
        error: error.message,
        stack: error.stack
      });
      
      this.log(`❌ ${testName} - FAILED: ${error.message}`, 'error');
    }
  }

  async authenticate() {
    try {
      const response = await axios.post(`${CONFIG.AUTH_SERVICE_URL}/auth/login`, {
        email: CONFIG.TEST_CREDENTIALS.email,
        password: CONFIG.TEST_CREDENTIALS.password
      });

      if (response.data.success) {
        this.authToken = response.data.data.accessToken;
        this.log('Authentication successful');
        return true;
      } else {
        throw new Error('Authentication failed: ' + response.data.error?.message);
      }
    } catch (error) {
      throw new Error(`Authentication error: ${error.message}`);
    }
  }

  async testServiceHealth() {
    // Test Auth Service
    const authHealth = await axios.get(`${CONFIG.AUTH_SERVICE_URL}/health`);
    if (authHealth.status !== 200) {
      throw new Error('Auth service health check failed');
    }

    // Test Face Service
    try {
      const faceHealth = await axios.get(`${CONFIG.FACE_SERVICE_URL}/health`);
      if (faceHealth.status !== 200) {
        throw new Error('Face service health check failed');
      }
    } catch (error) {
      this.log('Face service health check failed - service may be down', 'error');
    }

    // Test Web Admin (basic connectivity)
    try {
      await axios.get(CONFIG.WEB_ADMIN_URL, { timeout: 5000 });
    } catch (error) {
      this.log('Web admin connectivity check failed', 'error');
    }
  }

  async testEnrolEndpoint() {
    if (!this.authToken) {
      throw new Error('No authentication token available');
    }

    const response = await axios.post(
      `${CONFIG.AUTH_SERVICE_URL}/api/enrol`,
      {
        face_images: CONFIG.MOCK_FACE_IMAGES
      },
      {
        headers: {
          'Authorization': `Bearer ${this.authToken}`,
          'Content-Type': 'application/json'
        },
        timeout: 10000
      }
    );

    if (response.status !== 200) {
      throw new Error(`Expected status 200, got ${response.status}`);
    }

    if (!response.data.success) {
      throw new Error(`API returned success: false - ${response.data.error?.message}`);
    }

    const { face_embeddings, processed_images } = response.data.data;
    
    if (!face_embeddings || !Array.isArray(face_embeddings)) {
      throw new Error('Face embeddings not returned or invalid format');
    }

    if (face_embeddings.length !== 5) {
      throw new Error(`Expected 5 embeddings, got ${face_embeddings.length}`);
    }

    if (processed_images !== 5) {
      throw new Error(`Expected 5 processed images, got ${processed_images}`);
    }

    // Validate embedding structure
    face_embeddings.forEach((embedding, index) => {
      if (!Array.isArray(embedding)) {
        throw new Error(`Embedding ${index} is not an array`);
      }
      if (embedding.length !== 128) {
        throw new Error(`Embedding ${index} should be 128-dimensional, got ${embedding.length}`);
      }
    });
  }

  async testFullEnrollmentFlow() {
    if (!this.authToken) {
      throw new Error('No authentication token available');
    }

    const enrollmentData = {
      first_name: 'Test',
      last_name: 'Employee',
      email: `test.employee.${Date.now()}@test.com`,
      phone: '+1234567890',
      employee_code: `TEST${Date.now()}`,
      role: 'general_user',
      status: 'active',
      face_images: CONFIG.MOCK_FACE_IMAGES
    };

    const response = await axios.post(
      `${CONFIG.AUTH_SERVICE_URL}/api/employees/enroll`,
      enrollmentData,
      {
        headers: {
          'Content-Type': 'application/json'
        },
        timeout: 15000
      }
    );

    if (response.status !== 201 && response.status !== 200) {
      throw new Error(`Expected status 200/201, got ${response.status}`);
    }

    if (!response.data.success) {
      throw new Error(`Enrollment failed: ${response.data.error?.message}`);
    }

    const { employee_id, face_enrolled, embeddings_count } = response.data.data;

    if (!employee_id) {
      throw new Error('Employee ID not returned');
    }

    if (!face_enrolled) {
      throw new Error('Face enrollment not completed');
    }

    if (embeddings_count !== 5) {
      throw new Error(`Expected 5 embeddings, got ${embeddings_count}`);
    }

    return employee_id;
  }

  async testRBACPermissions() {
    // Test with invalid token
    try {
      await axios.post(
        `${CONFIG.AUTH_SERVICE_URL}/api/enrol`,
        { face_images: CONFIG.MOCK_FACE_IMAGES },
        {
          headers: {
            'Authorization': 'Bearer invalid_token',
            'Content-Type': 'application/json'
          }
        }
      );
      throw new Error('Should have failed with invalid token');
    } catch (error) {
      if (error.response?.status !== 401) {
        throw new Error(`Expected 401 for invalid token, got ${error.response?.status}`);
      }
    }

    // Test without token
    try {
      await axios.post(
        `${CONFIG.AUTH_SERVICE_URL}/api/enrol`,
        { face_images: CONFIG.MOCK_FACE_IMAGES },
        {
          headers: {
            'Content-Type': 'application/json'
          }
        }
      );
      throw new Error('Should have failed without token');
    } catch (error) {
      if (error.response?.status !== 401) {
        throw new Error(`Expected 401 for missing token, got ${error.response?.status}`);
      }
    }
  }

  async testErrorHandling() {
    if (!this.authToken) {
      throw new Error('No authentication token available');
    }

    // Test with invalid face images
    try {
      await axios.post(
        `${CONFIG.AUTH_SERVICE_URL}/api/enrol`,
        { face_images: ['invalid_base64', 'another_invalid'] },
        {
          headers: {
            'Authorization': `Bearer ${this.authToken}`,
            'Content-Type': 'application/json'
          }
        }
      );
      throw new Error('Should have failed with invalid images');
    } catch (error) {
      if (error.response?.status !== 400) {
        throw new Error(`Expected 400 for invalid images, got ${error.response?.status}`);
      }
    }

    // Test with empty face images array
    try {
      await axios.post(
        `${CONFIG.AUTH_SERVICE_URL}/api/enrol`,
        { face_images: [] },
        {
          headers: {
            'Authorization': `Bearer ${this.authToken}`,
            'Content-Type': 'application/json'
          }
        }
      );
      throw new Error('Should have failed with empty images array');
    } catch (error) {
      if (error.response?.status !== 400) {
        throw new Error(`Expected 400 for empty images, got ${error.response?.status}`);
      }
    }
  }

  async testPerformance() {
    if (!this.authToken) {
      throw new Error('No authentication token available');
    }

    const startTime = Date.now();
    
    await axios.post(
      `${CONFIG.AUTH_SERVICE_URL}/api/enrol`,
      { face_images: CONFIG.MOCK_FACE_IMAGES.slice(0, 3) }, // Use fewer images for speed test
      {
        headers: {
          'Authorization': `Bearer ${this.authToken}`,
          'Content-Type': 'application/json'
        },
        timeout: 500 // 500ms timeout for performance test
      }
    );

    const duration = Date.now() - startTime;
    
    if (duration >= 500) {
      throw new Error(`Performance test failed: took ${duration}ms, expected <500ms`);
    }
  }

  async testDatabaseIntegration() {
    // This would require database access
    // For now, we'll test that the enrollment creates a record
    const employeeId = await this.testFullEnrollmentFlow();
    
    // Verify employee exists by trying to get employee list
    const response = await axios.get(
      `${CONFIG.AUTH_SERVICE_URL}/api/employees`,
      {
        headers: {
          'Authorization': `Bearer ${this.authToken}`
        }
      }
    );

    if (response.status !== 200) {
      throw new Error('Failed to retrieve employees list');
    }

    const employees = response.data.data.employees || [];
    const createdEmployee = employees.find(emp => emp.id === employeeId);

    if (!createdEmployee) {
      throw new Error('Created employee not found in database');
    }

    if (!createdEmployee.face_enrolled) {
      throw new Error('Employee face_enrolled flag not set');
    }
  }

  async generateReport() {
    const report = {
      ...this.testResults,
      summary: {
        ...this.testResults.summary,
        successRate: `${((this.testResults.summary.passed / this.testResults.summary.total) * 100).toFixed(2)}%`
      },
      recommendations: [],
      fixes: []
    };

    // Generate recommendations based on failures
    if (this.testResults.summary.failed > 0) {
      report.recommendations.push(
        'Review failed tests and implement fixes',
        'Check service logs for detailed error information',
        'Verify all services are running and accessible',
        'Ensure database connections are stable'
      );
    }

    // Add fixes for common issues
    report.fixes = [
      {
        issue: 'Authentication failures',
        fix: 'Verify JWT token generation and validation',
        code: 'Check auth middleware and token expiration'
      },
      {
        issue: 'Face processing errors',
        fix: 'Ensure face service is running and accessible',
        code: 'docker compose up face-service'
      },
      {
        issue: 'Database connection errors',
        fix: 'Check PostgreSQL service and connection string',
        code: 'docker compose up postgres'
      },
      {
        issue: 'Performance issues',
        fix: 'Optimize face processing pipeline and add caching',
        code: 'Implement Redis caching for embeddings'
      }
    ];

    // Save report to file
    const reportPath = path.join(__dirname, 'enrollment-test-report.json');
    fs.writeFileSync(reportPath, JSON.stringify(report, null, 2));
    
    this.log(`Test report saved to: ${reportPath}`);
    
    return report;
  }

  async runAllTests() {
    this.log('🚀 Starting Enrollment System Testing');
    
    try {
      // Authentication
      await this.runTest('Authentication', () => this.authenticate());
      
      // Service Health
      await this.runTest('Service Health Check', () => this.testServiceHealth());
      
      // Core Functionality
      await this.runTest('/api/enrol Endpoint', () => this.testEnrolEndpoint());
      await this.runTest('Full Enrollment Flow', () => this.testFullEnrollmentFlow());
      
      // Security & RBAC
      await this.runTest('RBAC Permissions', () => this.testRBACPermissions());
      
      // Error Handling
      await this.runTest('Error Handling', () => this.testErrorHandling());
      
      // Performance
      await this.runTest('Performance (<500ms)', () => this.testPerformance());
      
      // Database Integration
      await this.runTest('Database Integration', () => this.testDatabaseIntegration());
      
    } catch (error) {
      this.log(`Critical error during testing: ${error.message}`, 'error');
    }

    // Generate and display report
    const report = await this.generateReport();
    
    this.log('\n📊 TEST SUMMARY');
    this.log(`Total Tests: ${report.summary.total}`);
    this.log(`Passed: ${report.summary.passed}`, 'success');
    this.log(`Failed: ${report.summary.failed}`, report.summary.failed > 0 ? 'error' : 'info');
    this.log(`Success Rate: ${report.summary.successRate}`);
    
    if (report.summary.errors.length > 0) {
      this.log('\n🔍 ERRORS:');
      report.summary.errors.forEach(error => {
        this.log(`${error.test}: ${error.error}`, 'error');
      });
    }
    
    if (report.recommendations.length > 0) {
      this.log('\n💡 RECOMMENDATIONS:');
      report.recommendations.forEach(rec => {
        this.log(`• ${rec}`);
      });
    }

    return report;
  }
}

// Run tests if called directly
if (require.main === module) {
  const tester = new EnrollmentSystemTester();
  tester.runAllTests()
    .then(report => {
      process.exit(report.summary.failed > 0 ? 1 : 0);
    })
    .catch(error => {
      console.error('Fatal error:', error);
      process.exit(1);
    });
}

module.exports = EnrollmentSystemTester;