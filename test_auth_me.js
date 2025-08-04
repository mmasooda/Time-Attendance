const axios = require('axios');

async function testAuthMe() {
  try {
    console.log('🔍 Testing /auth/me endpoint for location data...\n');
    
    // First login to get token
    console.log('📝 Logging in...');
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
    
    // Now call /auth/me endpoint
    console.log('\n👤 Calling /auth/me endpoint...');
    const meResponse = await axios.get('http://localhost:3001/auth/me', {
      headers: { 
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
      }
    });
    
    if (meResponse.data.success) {
      console.log('✅ /auth/me Response:');
      console.log('=' .repeat(80));
      
      const userData = meResponse.data.data;
      console.log(`👤 User: ${userData.firstName} ${userData.lastName}`);
      console.log(`📧 Email: ${userData.email}`);
      console.log(`🏢 Role: ${userData.role}`);
      console.log(`📍 Latitude: ${userData.latitude} (Type: ${typeof userData.latitude})`);
      console.log(`📍 Longitude: ${userData.longitude} (Type: ${typeof userData.longitude})`);
      console.log(`🎭 Face Enrolled: ${userData.faceEnrolled}`);
      
      if (userData.latitude === null || userData.longitude === null) {
        console.log('\n⚠️  WARNING: Location data is NULL!');
      } else if (userData.latitude === undefined || userData.longitude === undefined) {
        console.log('\n⚠️  WARNING: Location data is UNDEFINED!');
      } else {
        console.log('\n✅ Location data is present!');
      }
      
      console.log('\n📋 Full Response:');
      console.log(JSON.stringify(meResponse.data, null, 2));
      
    } else {
      console.error('❌ /auth/me failed:', meResponse.data);
    }
    
  } catch (error) {
    console.error('❌ Error:', error.response?.data || error.message);
  }
}

testAuthMe(); 