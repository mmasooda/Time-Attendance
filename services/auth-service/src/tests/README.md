# Enhanced Enrollment API Tests

## Overview

This test suite covers the enhanced enrollment functionality for the geo-fenced face-recognition attendance system. The tests ensure proper functionality, security, and performance while preventing hanging issues through comprehensive mocking and cleanup.

## Test Structure

### Files
- `enhancedEnrollment.test.js` - Main test suite for enhanced enrollment endpoints
- `enrollmentIntegration.test.js` - Integration tests with controlled mocking
- `setup.js` - Global test configuration and cleanup
- `README.md` - This documentation file

### Test Categories

#### 1. Unit Tests
- **POST /api/employees/enroll** - Employee enrollment with face recognition
- **GET /api/employees** - Employee listing for Super Admin
- **PATCH /api/employees/:id** - Employee information updates
- **POST /api/employees/:id/re-enroll** - Face re-enrollment for Super Admin

#### 2. Integration Tests
- Complete enrollment workflow testing
- Database transaction testing
- Error handling and rollback scenarios

#### 3. Performance Tests
- Response time validation (<2 seconds)
- Concurrent request handling
- Resource cleanup verification

#### 4. Security Tests
- Input validation and sanitization
- RBAC enforcement
- Authentication and authorization

## Preventing Hanging Issues

### Root Causes Addressed
1. **Database Connections** - All database operations are mocked
2. **HTTP Clients** - Axios is fully mocked with controlled responses
3. **Redis Connections** - Redis client is mocked with proper cleanup
4. **AWS S3 Connections** - AWS SDK is mocked to prevent network calls
5. **Timer Leaks** - All timers are cleared in cleanup hooks

### Mocking Strategy
```javascript
// Database mocking
jest.mock('../utils/database', () => ({
  getClient: jest.fn().mockResolvedValue(mockClient),
  query: jest.fn().mockResolvedValue({ rows: [] }),
  pool: {
    end: jest.fn().mockResolvedValue(undefined)
  }
}));

// HTTP client mocking
jest.mock('axios', () => ({
  post: jest.fn().mockResolvedValue({
    data: { success: true, data: { embeddings: [] } }
  })
}));

// Redis mocking
jest.mock('../utils/redis', () => ({
  get: jest.fn().mockResolvedValue(null),
  quit: jest.fn().mockResolvedValue('OK'),
  disconnect: jest.fn().mockResolvedValue(undefined)
}));
```

### Cleanup Mechanisms
1. **Global Timeout** - `jest.setTimeout(10000)` prevents infinite hanging
2. **Promise Racing** - All requests are raced against timeout promises
3. **Resource Cleanup** - Explicit cleanup in `afterEach` and `afterAll` hooks
4. **Force Exit** - Process exit after cleanup to prevent hanging

## Running Tests

### Individual Test File
```bash
npm test -- --testPathPattern=enhancedEnrollment.test.js --verbose --detectOpenHandles
```

### All Tests
```bash
npm test
```

### Coverage Report
```bash
npm test -- --coverage
```

### Debug Mode
```bash
npm test -- --testPathPattern=enhancedEnrollment.test.js --verbose --detectOpenHandles --runInBand
```

## Test Scenarios

### POST /api/employees/enroll

#### Success Cases
- ✅ Valid enrollment with 5 face images
- ✅ Proper password hashing with Argon2
- ✅ Unique employee code generation
- ✅ Face embedding storage
- ✅ Atomic transaction handling

#### Validation Cases
- ✅ Invalid email format rejection
- ✅ Weak password rejection
- ✅ Incorrect face image count rejection
- ✅ Missing required fields rejection

#### Error Cases
- ✅ Duplicate email handling
- ✅ Face processing failure with rollback
- ✅ Database connection errors
- ✅ Network timeout handling

### GET /api/employees

#### Success Cases
- ✅ Employee list retrieval for Super Admin
- ✅ Pagination support
- ✅ Search functionality
- ✅ Password masking in response

#### Security Cases
- ✅ RBAC enforcement (Super Admin only)
- ✅ Unauthorized access rejection
- ✅ Token validation

### PATCH /api/employees/:id

#### Success Cases
- ✅ Employee information updates
- ✅ Email uniqueness validation
- ✅ Partial updates support

#### Error Cases
- ✅ Non-existent employee handling
- ✅ Email conflict detection
- ✅ Permission validation

### POST /api/employees/:id/re-enroll

#### Success Cases
- ✅ Face re-enrollment for Super Admin
- ✅ New embedding generation
- ✅ Profile picture update

#### Validation Cases
- ✅ Face image count validation
- ✅ Permission enforcement

## Performance Requirements

### Response Times
- Enrollment: < 2 seconds
- Employee listing: < 1 second
- Updates: < 1 second
- Re-enrollment: < 2 seconds

### Concurrency
- Support for multiple simultaneous requests
- No race conditions in database operations
- Proper transaction isolation

### Resource Usage
- Memory usage < 100MB during tests
- No memory leaks
- Proper cleanup of all resources

## Coverage Goals

### Target Coverage: >90%
- **Lines**: >90%
- **Functions**: >90%
- **Branches**: >90%
- **Statements**: >90%

### Coverage Areas
- Controller methods
- Validation logic
- Error handling
- Database operations
- Authentication/authorization

## Android 8.0+ Compatibility

### API Compatibility
- RESTful API design
- JSON request/response format
- Standard HTTP status codes
- CORS support for web clients

### Security Features
- Argon2 password hashing
- JWT token authentication
- RBAC enforcement
- Input validation and sanitization

### Performance Optimization
- Efficient database queries
- Minimal payload sizes
- Proper error responses
- Connection pooling support

## CI/CD Integration

### GitHub Actions Configuration
```yaml
name: Enhanced Enrollment Tests
on: [push, pull_request]
jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v2
      - uses: actions/setup-node@v2
        with:
          node-version: '18'
      - run: npm install
      - run: npm test -- --coverage --detectOpenHandles
      - run: npm run test:integration
```

### ELK Stack Logging
- Test results logged to Elasticsearch
- Performance metrics tracked
- Error patterns analyzed
- Coverage reports stored

## Troubleshooting

### Common Issues

#### Test Hanging
1. Check for unmocked external services
2. Verify all async operations have timeouts
3. Ensure proper cleanup in hooks
4. Use `--detectOpenHandles` flag

#### Low Coverage
1. Add tests for error paths
2. Test edge cases and validations
3. Include integration scenarios
4. Mock all external dependencies

#### Flaky Tests
1. Use deterministic mocks
2. Avoid real network calls
3. Control timing with fake timers
4. Isolate test data

### Debug Commands
```bash
# Run with open handle detection
npm test -- --detectOpenHandles --verbose

# Run single test with debugging
npm test -- --testNamePattern="should successfully enroll" --verbose

# Run with coverage and open handles
npm test -- --coverage --detectOpenHandles --runInBand
```

## Best Practices

### Test Writing
1. Use descriptive test names
2. Follow AAA pattern (Arrange, Act, Assert)
3. Mock all external dependencies
4. Include both positive and negative test cases
5. Test error conditions and edge cases

### Performance
1. Keep tests fast (<10 seconds total)
2. Use minimal test data
3. Avoid real network calls
4. Clean up resources properly

### Maintainability
1. Keep tests simple and focused
2. Use helper functions for common operations
3. Document complex test scenarios
4. Regular test review and refactoring