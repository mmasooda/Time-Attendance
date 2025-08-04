const axios = require('axios');

async function testWebAdminLogin() {
  try {
    console.log('🔍 Testing web admin login and employees access...\n');
    
    // Step 1: Login to get a valid token
    console.log('📝 Logging in to web admin...');
    const loginResponse = await axios.post('http://localhost:3001/auth/login', {
      email: 'ta@gulfmarvel.com',
      password: 'password123'
    });
    
    if (!loginResponse.data.success) {
      console.error('❌ Login failed:', loginResponse.data);
      return;
    }
    
    const token = loginResponse.data.data.accessToken;
    console.log('✅ Login successful!');
    console.log('User role:', loginResponse.data.data.user.role);
    
    // Step 2: Test employees API with the token
    console.log('\n👥 Testing employees API...');
    const employeesResponse = await axios.get('http://localhost:3001/api/employees', {
      headers: { 
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
      }
    });
    
    if (employeesResponse.data.success) {
      console.log('✅ Employees API working!');
      console.log(`📊 Found ${employeesResponse.data.data.employees.length} employees`);
      
      // Show sample data
      const sampleEmployee = employeesResponse.data.data.employees[0];
      console.log('📋 Sample employee:');
      console.log(`   Name: ${sampleEmployee.first_name} ${sampleEmployee.last_name}`);
      console.log(`   Email: ${sampleEmployee.email}`);
      console.log(`   Role: ${sampleEmployee.role}`);
      console.log(`   Status: ${sampleEmployee.status}`);
      console.log(`   Face Enrolled: ${sampleEmployee.face_enrolled}`);
    }
    
    console.log('\n🎯 SOLUTION:');
    console.log('1. Open http://localhost:3000 in your browser');
    console.log('2. Login with:');
    console.log('   Email: ta@gulfmarvel.com');
    console.log('   Password: password123');
    console.log('   Role: Administrator Login');
    console.log('3. Navigate to Employees page');
    console.log('4. Data should now be visible!');
    
  } catch (error) {
    console.error('❌ Error:', error.response?.data || error.message);
  }
}

testWebAdminLogin(); 