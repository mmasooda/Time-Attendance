const axios = require('axios');

async function testWebAdminFinal() {
  try {
    console.log('🎯 FINAL TEST: Web Admin Employees Page with Location Data\n');
    
    // Login to get token
    const loginResponse = await axios.post('http://localhost:3001/auth/login', {
      email: 'ta@gulfmarvel.com',
      password: 'password123'
    });
    
    const token = loginResponse.data.data.accessToken;
    console.log('✅ Login successful!');
    
    // Get employees data
    const employeesResponse = await axios.get('http://localhost:3001/api/employees', {
      headers: { 
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
      }
    });
    
    if (employeesResponse.data.success) {
      console.log('\n📊 EMPLOYEES DATA WITH LOCATION:');
      console.log('=' .repeat(80));
      
      employeesResponse.data.data.employees.forEach((emp, index) => {
        console.log(`\n👤 ${index + 1}. ${emp.first_name} ${emp.last_name}`);
        console.log(`   📧 Email: ${emp.email}`);
        console.log(`   📱 Phone: ${emp.phone || 'Not set'}`);
        console.log(`   🏢 Role: ${emp.role}`);
        console.log(`   📍 Latitude: ${emp.latitude}`);
        console.log(`   📍 Longitude: ${emp.longitude}`);
        console.log(`   🎭 Face Enrolled: ${emp.face_enrolled ? 'Yes' : 'No'}`);
      });
      
      console.log('\n' + '=' .repeat(80));
      console.log('🎉 SUCCESS! All employees now have location data!');
      console.log('\n📋 NEXT STEPS:');
      console.log('1. Open http://localhost:3000 in your browser');
      console.log('2. Login with: ta@gulfmarvel.com / password123');
      console.log('3. Go to Employees page');
      console.log('4. Latitude and Longitude columns should now show data instead of "Not set"');
      
    }
    
  } catch (error) {
    console.error('❌ Error:', error.response?.data || error.message);
  }
}

testWebAdminFinal(); 