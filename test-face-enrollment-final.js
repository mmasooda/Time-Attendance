const axios = require('axios');
const fs = require('fs');

async function testFaceEnrollment() {
    console.log('🔍 Testing Face Enrollment - Final Check...\n');

    try {
        // Create a simple test image (1x1 pixel)
        const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
        
        const FormData = require('form-data');
        const formData = new FormData();
        
        // Add 5 test images
        for (let i = 0; i < 5; i++) {
            formData.append('files', testImageBuffer, { 
                filename: `test${i}.jpg`,
                contentType: 'image/jpeg'
            });
        }
        
        console.log('📤 Sending 5 test images to face service...');
        
        const response = await axios.post('http://localhost:3003/face/enroll', formData, {
            headers: {
                ...formData.getHeaders(),
                'Content-Type': 'multipart/form-data'
            }
        });
        
        console.log('✅ Face service response:');
        console.log('Status:', response.status);
        console.log('Success:', response.data.success);
        console.log('Images processed:', response.data.data.images_processed);
        console.log('Best image:', response.data.data.best_image);
        console.log('Best confidence:', response.data.data.best_confidence);
        console.log('Embeddings count:', response.data.data.embeddings.length);
        
        if (response.data.data.embeddings.length === 1) {
            console.log('✅ SUCCESS: Only 1 embedding returned (best image selected)');
        } else {
            console.log('❌ FAILED: Multiple embeddings returned');
        }
        
    } catch (error) {
        console.log('❌ Error:', error.response?.data || error.message);
    }
}

testFaceEnrollment(); 