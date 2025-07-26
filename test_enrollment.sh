#!/bin/bash

# Create a simple test image in base64 (1x1 pixel PNG)
SAMPLE_IMAGE="iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChAI9jU77mgAAAABJRU5ErkJggg=="

# Test enrollment endpoint
curl -X POST http://localhost:3001/api/employees/enroll \
  -H "Content-Type: application/json" \
  -d '{
    "first_name": "Test",
    "last_name": "Employee", 
    "email": "test.employee@example.com",
    "password": "TestPass123",
    "face_images": [
      "'$SAMPLE_IMAGE'",
      "'$SAMPLE_IMAGE'", 
      "'$SAMPLE_IMAGE'",
      "'$SAMPLE_IMAGE'",
      "'$SAMPLE_IMAGE'"
    ]
  }' | jq .