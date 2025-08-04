const axios = require('axios');

async function testFaceVerification() {
  try {
    console.log('🔍 Testing Face Verification API...\n');
    
    // First login to get token
    console.log('📝 Logging in...');
    const loginResponse = await axios.post('http://localhost:3001/auth/login', {
      email: 'ali@gmail.com',
      password: 'password123'
    });
    
    if (!loginResponse.data.success) {
      console.error('❌ Login failed:', loginResponse.data);
      return;
    }
    
    const token = loginResponse.data.data.accessToken;
    console.log('✅ Login successful!');
    
    // Get current user data to check face embeddings
    console.log('\n👤 Getting user face data...');
    const meResponse = await axios.get('http://localhost:3001/auth/me', {
      headers: { 
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
      }
    });
    
    if (meResponse.data.success) {
      const userData = meResponse.data.data;
      console.log('✅ User data retrieved:');
      console.log(`👤 User: ${userData.firstName} ${userData.lastName}`);
      console.log(`📧 Email: ${userData.email}`);
      console.log(`🎭 Face Enrolled: ${userData.faceEnrolled}`);
      console.log(`📊 Face Embeddings: ${userData.faceEmbeddings ? userData.faceEmbeddings.length : 0} dimensions`);
      
      if (userData.faceEmbeddings && userData.faceEmbeddings.length > 0) {
        console.log('\n✅ Face embeddings found! User can use face verification.');
        console.log(`📈 First 5 embedding values: ${userData.faceEmbeddings.slice(0, 5).map(v => v.toFixed(4)).join(', ')}`);
        
        // Test face service health
        console.log('\n🔍 Testing face service health...');
        try {
          const healthResponse = await axios.get('http://localhost:3003/health');
          console.log('✅ Face service health:', healthResponse.data);
        } catch (healthError) {
          console.log('⚠️  Face service health check failed:', healthError.message);
        }
        
        // Test face verification endpoint on face service
        console.log('\n🔍 Testing face verification endpoint...');
        try {
          // Create a dummy face embedding for testing
          const dummyEmbedding = new Array(128).fill(0.1); // 128-dimensional dummy embedding
          
          const verifyResponse = await axios.post('http://localhost:3003/face/verify', {
            known_embeddings: userData.faceEmbeddings,
            captured_embedding: dummyEmbedding
          }, {
            headers: { 
              'Content-Type': 'application/json'
            }
          });
          
          console.log('✅ Face verification API response:', verifyResponse.data);
          
        } catch (verifyError) {
          console.log('⚠️  Face verification endpoint test:', verifyError.response?.data || verifyError.message);
        }
        
      } else {
        console.log('\n⚠️  No face embeddings found. User needs to enroll face first.');
      }
      
    } else {
      console.error('❌ Failed to get user data:', meResponse.data);
    }
    
  } catch (error) {
    console.error('❌ Error:', error.response?.data || error.message);
  }
}

testFaceVerification(); 