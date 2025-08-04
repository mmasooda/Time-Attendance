const axios = require('axios');

async function testLatLngData() {
  try {
    console.log('🔍 Testing latitude and longitude data in API response...\n');
    
    // Login to get token
    const loginResponse = await axios.post('http://localhost:3001/auth/login', {
      email: 'ta@gulfmarvel.com',
      password: 'password123'
    });
    
    const token = loginResponse.data.data.accessToken;
    
    // Get employees data
    const employeesResponse = await axios.get('http://localhost:3001/api/employees', {
      headers: { 
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
      }
    });
    
    if (employeesResponse.data.success) {
      console.log('✅ API Response - Latitude and Longitude data:');
      console.log('=' .repeat(80));
      
      employeesResponse.data.data.employees.forEach((emp, index) => {
        console.log(`\n👤 Employee ${index + 1}: ${emp.first_name} ${emp.last_name}`);
        console.log(`   Email: ${emp.email}`);
        console.log(`   Latitude: ${emp.latitude} (Type: ${typeof emp.latitude})`);
        console.log(`   Longitude: ${emp.longitude} (Type: ${typeof emp.longitude})`);
        
        if (emp.latitude === null || emp.longitude === null) {
          console.log(`   ⚠️  WARNING: Location data is NULL!`);
        } else if (emp.latitude === undefined || emp.longitude === undefined) {
          console.log(`   ⚠️  WARNING: Location data is UNDEFINED!`);
        } else {
          console.log(`   ✅ Location data is present`);
        }
      });
      
      console.log('\n' + '=' .repeat(80));
      console.log('📊 Summary:');
      console.log(`Total employees: ${employeesResponse.data.data.employees.length}`);
      
      const withLocation = employeesResponse.data.data.employees.filter(emp => 
        emp.latitude !== null && emp.longitude !== null && 
        emp.latitude !== undefined && emp.longitude !== undefined
      );
      
      console.log(`Employees with location data: ${withLocation.length}`);
      console.log(`Employees without location data: ${employeesResponse.data.data.employees.length - withLocation.length}`);
      
    }
    
  } catch (error) {
    console.error('❌ Error:', error.response?.data || error.message);
  }
}

testLatLngData(); 