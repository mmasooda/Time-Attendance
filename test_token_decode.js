const jwt = require('jsonwebtoken');

function decodeToken(token) {
  try {
    // Decode without verification to see the payload
    const decoded = jwt.decode(token);
    console.log('🔍 Token payload (decoded without verification):');
    console.log(JSON.stringify(decoded, null, 2));
    return decoded;
  } catch (error) {
    console.error('❌ Error decoding token:', error.message);
    return null;
  }
}

function verifyToken(token, secret) {
  try {
    const verified = jwt.verify(token, secret);
    console.log('✅ Token verified successfully with secret:', secret);
    return verified;
  } catch (error) {
    console.log('❌ Token verification failed with secret:', secret);
    console.log('   Error:', error.message);
    return null;
  }
}

async function testToken() {
  // This is the token from the last successful login
  const token = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpZCI6ImI4MTk3NTUxLTQ2OWEtNGMxZS1hZGY3LTg5NmJiNDViZWE2NSIsImVtYWlsIjoidGFAZ3VsZm1hcnZlbC5jb20iLCJyb2xlIjoic3lzdGVtX2FkbWluaXN0cmF0b3IiLCJzdGF0dXMiOiJhY3RpdmUiLCJmYWNlRW5yb2xsZWQiOmZhbHNlLCJpYXQiOjE3NTQyMjE5NTAsImV4cCI6MTc1NDIyMjg1MH0.0ZkLuBNcrvd_-Wkt-3S7if39a2ghCDrmiVYOkDLZXmM';
  
  console.log('🔍 Testing JWT token...\n');
  
  // Decode the token
  const decoded = decodeToken(token);
  
  if (decoded) {
    console.log('\n🔐 Testing token verification with different secrets:');
    
    // Test with the environment secret
    verifyToken(token, 'your-super-secret-jwt-key-change-in-production');
    
    // Test with the default secret
    verifyToken(token, 'your-secret-key');
    
    // Test with other possible secrets
    verifyToken(token, 'secret');
    verifyToken(token, 'jwt-secret');
  }
}

testToken(); 