const axios = require('axios');
const fs = require('fs');
const FormData = require('form-data');

async function testFaceEnrollment() {
  try {
    console.log('🧪 Testing Face Enrollment System...\n');

    // Test 1: Check if face service is running
    console.log('1. Testing Face Service Health...');
    const faceHealth = await axios.get('http://localhost:3003/health');
    console.log('✅ Face Service:', faceHealth.data);

    // Test 2: Check if auth service is running
    console.log('\n2. Testing Auth Service Health...');
    const authHealth = await axios.get('http://localhost:3001/health');
    console.log('✅ Auth Service:', authHealth.data);

    // Test 3: Test face enrollment endpoint directly
    console.log('\n3. Testing Face Enrollment Endpoint...');
    
    // Create a simple test image (1x1 pixel)
    const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
    
    const formData = new FormData();
    for (let i = 0; i < 5; i++) {
      formData.append('files', testImageBuffer, {
        filename: `test_face_${i}.jpg`,
        contentType: 'image/jpeg'
      });
    }

    const enrollResponse = await axios.post('http://localhost:3003/face/enroll', formData, {
      headers: {
        ...formData.getHeaders(),
        'Content-Type': 'multipart/form-data'
      },
      timeout: 30000
    });

    console.log('✅ Face Enrollment Response:', {
      success: enrollResponse.data.success,
      hasData: !!enrollResponse.data.data,
      hasEmbeddings: !!(enrollResponse.data.data && enrollResponse.data.data.embeddings),
      embeddingCount: enrollResponse.data.data?.embeddings?.length || 0
    });

    // Test 4: Test complete enrollment flow
    console.log('\n4. Testing Complete Enrollment Flow...');
    
    const enrollmentData = {
      first_name: 'Test',
      last_name: 'Employee',
      email: 'test.employee@company.com',
      phone: '+1234567890',
      password: 'TestPass123',
      employee_code: 'TEST001',
      status: 'active',
      role: 'general_user',
      face_images: Array(5).fill('data:image/jpeg;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==')
    };

    const completeEnrollmentResponse = await axios.post('http://localhost:3001/api/employees/enroll', enrollmentData, {
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer test-token'
      },
      timeout: 60000
    });

    console.log('✅ Complete Enrollment Response:', {
      success: completeEnrollmentResponse.data.success,
      message: completeEnrollmentResponse.data.message
    });

    console.log('\n🎉 All tests completed successfully!');

  } catch (error) {
    console.error('\n❌ Test failed:', error.message);
    
    if (error.response) {
      console.error('Response data:', error.response.data);
      console.error('Response status:', error.response.status);
    }
    
    console.error('\n🔍 Debugging information:');
    console.error('- Face service URL: http://localhost:3003');
    console.error('- Auth service URL: http://localhost:3001');
    console.error('- Error details:', error.message);
  }
}

// Run the test
testFaceEnrollment(); 