#!/usr/bin/env node

const axios = require('axios');

async function testEnrollment() {
  try {
    console.log('🧪 Testing employee enrollment...');
    
    // Create test enrollment data
    const enrollmentData = {
      first_name: "Test",
      last_name: "Employee",
      email: `test.employee.${Date.now()}@gulfmarvel.com`,
      password: "TestPassword123",
      face_images: [
        // Mock base64 image data (small 1x1 pixel images)
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChAI9jU77zgAAAABJRU5ErkJggg==",
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChAI9jU77zgAAAABJRU5ErkJggg==",
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChAI9jU77zgAAAABJRU5ErkJggg==",
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChAI9jU77zgAAAABJRU5ErkJggg==",
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChAI9jU77zgAAAABJRU5ErkJggg=="
      ]
    };
    
    console.log(`📧 Enrolling: ${enrollmentData.email}`);
    
    // Test enrollment
    const enrollResponse = await axios.post('http://192.168.100.82:3001/api/employees/enroll', enrollmentData, {
      headers: { 'Content-Type': 'application/json' },
      timeout: 10000
    });
    
    if (enrollResponse.data.success) {
      console.log('✅ Enrollment successful!');
      console.log('📋 Employee Details:');
      console.log(`   ID: ${enrollResponse.data.data.employee_id}`);
      console.log(`   Code: ${enrollResponse.data.data.employee_code}`);
      console.log(`   Name: ${enrollResponse.data.data.first_name} ${enrollResponse.data.data.last_name}`);
      console.log(`   Email: ${enrollResponse.data.data.email}`);
      console.log(`   Face Enrolled: ${enrollResponse.data.data.face_enrolled}`);
      console.log(`   Embeddings Count: ${enrollResponse.data.data.embeddings_count}`);
      
      // Wait a moment for database to update
      await new Promise(resolve => setTimeout(resolve, 1000));
      
      // Test login with new credentials
      console.log('\n🔐 Testing login with new credentials...');
      const loginResponse = await axios.post('http://192.168.100.82:3001/auth/login', {
        email: enrollmentData.email,
        password: enrollmentData.password
      });
      
      if (loginResponse.data.success) {
        console.log('✅ Login successful!');
        const token = loginResponse.data.data.accessToken;
        
        // Test fetching enrolled employees to see if new employee appears
        console.log('\n👥 Fetching enrolled employees...');
        const employeesResponse = await axios.get('http://192.168.100.82:3001/api/employees/enrolled', {
          headers: { 'Authorization': `Bearer ${token}` }
        });
        
        if (employeesResponse.data.success) {
          const employees = employeesResponse.data.data;
          console.log(`✅ Found ${employees.length} enrolled employees`);
          
          // Check if our new employee is in the list
          const newEmployee = employees.find(emp => emp.email === enrollmentData.email);
          if (newEmployee) {
            console.log('🎉 New employee found in enrolled employees list!');
            console.log(`   Name: ${newEmployee.firstName} ${newEmployee.lastName}`);
            console.log(`   Email: ${newEmployee.email}`);
            console.log(`   Employee Code: ${newEmployee.employeeCode}`);
            console.log(`   Face Embeddings: ${newEmployee.faceEmbeddings ? 'Present' : 'Missing'}`);
          } else {
            console.log('❌ New employee not found in enrolled employees list');
          }
        } else {
          console.log('❌ Failed to fetch enrolled employees');
        }
      } else {
        console.log('❌ Login failed:', loginResponse.data.message);
      }
    } else {
      console.log('❌ Enrollment failed:', enrollResponse.data.message);
    }
    
  } catch (error) {
    console.error('❌ Test failed:', error.message);
    if (error.response) {
      console.error('Response data:', error.response.data);
    }
  }
}

testEnrollment();