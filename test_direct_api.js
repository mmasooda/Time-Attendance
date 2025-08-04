const axios = require('axios');

async function testDirectAPI() {
  const token = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpZCI6ImI4MTk3NTUxLTQ2OWEtNGMxZS1hZGY3LTg5NmJiNDViZWE2NSIsImVtYWlsIjoidGFAZ3VsZm1hcnZlbC5jb20iLCJyb2xlIjoic3lzdGVtX2FkbWluaXN0cmF0b3IiLCJzdGF0dXMiOiJhY3RpdmUiLCJmYWNlRW5yb2xsZWQiOmZhbHNlLCJpYXQiOjE3NTQyMjE5NTAsImV4cCI6MTc1NDIyMjg1MH0.0ZkLuBNcrvd_-Wkt-3S7if39a2ghCDrmiVYOkDLZXmM';
  
  console.log('🔍 Testing API directly with token...\n');
  
  try {
    // Test the employees API
    console.log('👥 Testing /api/employees...');
    const response = await axios.get('http://localhost:3001/api/employees', {
      headers: { 
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
      }
    });
    
    console.log('✅ Success!');
    console.log('Status:', response.status);
    console.log('Data:', JSON.stringify(response.data, null, 2));
    
  } catch (error) {
    console.error('❌ Error:', error.response?.status, error.response?.data || error.message);
    
    if (error.response?.status === 401) {
      console.log('🔐 401 Unauthorized - Token issue');
    } else if (error.response?.status === 403) {
      console.log('🚫 403 Forbidden - Permission issue');
    } else if (error.response?.status === 404) {
      console.log('🔍 404 Not Found - Route issue');
    }
  }
}

testDirectAPI(); 