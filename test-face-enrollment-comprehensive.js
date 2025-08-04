const axios = require('axios');
const fs = require('fs');

async function testFaceService() {
    console.log('🔍 Comprehensive Face Service Test...\n');

    try {
        // Test 1: Health Check
        console.log('1️⃣ Testing Health Check...');
        const healthResponse = await axios.get('http://localhost:3003/health');
        console.log('✅ Health Check:', healthResponse.data);

        // Test 2: Face Detection with a simple image
        console.log('\n2️⃣ Testing Face Detection...');
        try {
            // Create a simple test image
            const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
            
            const FormData = require('form-data');
            const formData = new FormData();
            formData.append('file', testImageBuffer, { 
                filename: 'test.jpg',
                contentType: 'image/jpeg'
            });
            
            const detectResponse = await axios.post('http://localhost:3003/face/detect', formData, {
                headers: {
                    ...formData.getHeaders(),
                    'Content-Type': 'multipart/form-data'
                }
            });
            
            console.log('✅ Face Detection Response:', {
                success: detectResponse.data.success,
                faces_detected: detectResponse.data.data.faces_detected
            });
        } catch (error) {
            console.log('⚠️ Face Detection (expected for test image):', error.response?.data?.detail || error.message);
        }

        // Test 3: Face Enrollment with multiple images
        console.log('\n3️⃣ Testing Face Enrollment...');
        try {
            const FormData = require('form-data');
            const formData = new FormData();
            
            // Add 5 test images
            for (let i = 0; i < 5; i++) {
                const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
                formData.append('files', testImageBuffer, { 
                    filename: `test${i}.jpg`,
                    contentType: 'image/jpeg'
                });
            }
            
            const enrollResponse = await axios.post('http://localhost:3003/face/enroll', formData, {
                headers: {
                    ...formData.getHeaders(),
                    'Content-Type': 'multipart/form-data'
                }
            });
            
            console.log('✅ Face Enrollment Response:', {
                success: enrollResponse.data.success,
                images_processed: enrollResponse.data.data.images_processed,
                best_image: enrollResponse.data.data.best_image,
                best_confidence: enrollResponse.data.data.best_confidence,
                embeddings_count: enrollResponse.data.data.embeddings.length
            });
            
            if (enrollResponse.data.data.embeddings.length === 1) {
                console.log('✅ SUCCESS: Only 1 embedding returned (best image selected)');
            } else {
                console.log('❌ FAILED: Multiple embeddings returned');
            }
        } catch (error) {
            console.log('⚠️ Face Enrollment (expected for test images):', error.response?.data?.detail || error.message);
        }

        // Test 4: Check face service logs
        console.log('\n4️⃣ Checking Face Service Logs...');
        const { exec } = require('child_process');
        exec('docker logs geo-attendance-face --tail=20', (error, stdout, stderr) => {
            if (error) {
                console.log('❌ Error checking logs:', error);
                return;
            }
            console.log('📋 Recent Face Service Logs:');
            console.log(stdout);
        });

    } catch (error) {
        console.log('❌ Test failed:', error.message);
    }
}

testFaceService(); 