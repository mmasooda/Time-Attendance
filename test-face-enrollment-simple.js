const axios = require('axios');
const fs = require('fs');

async function testFaceEnrollment() {
    console.log('🔍 Testing Face Enrollment - Single Embedding...\n');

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
            },
            timeout: 30000
        });
        
        console.log('✅ Face Service Response:');
        console.log('Status:', response.status);
        console.log('Success:', response.data.success);
        console.log('Images Processed:', response.data.data.images_processed);
        console.log('Best Image:', response.data.data.best_image);
        console.log('Best Confidence:', response.data.data.best_confidence);
        console.log('Embeddings Count:', response.data.data.embeddings.length);
        console.log('Embeddings:', response.data.data.embeddings.length === 1 ? '✅ Single embedding returned' : '❌ Multiple embeddings returned');
        
        if (response.data.data.embeddings.length === 1) {
            console.log('\n🎉 SUCCESS: Face service is correctly returning only 1 best embedding!');
        } else {
            console.log('\n❌ ISSUE: Face service is still returning multiple embeddings');
        }
        
    } catch (error) {
        console.error('❌ Test failed:', error.response?.data || error.message);
    }
}

testFaceEnrollment(); 