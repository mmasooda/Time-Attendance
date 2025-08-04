const axios = require('axios');
const fs = require('fs');

async function testFaceEnrollment() {
    console.log('🔍 Testing Face Enrollment System...\n');

    try {
        // Step 1: Test face service health
        console.log('1️⃣ Testing Face Service Health...');
        const faceHealth = await axios.get('http://localhost:3003/health');
        console.log('✅ Face Service:', faceHealth.data);
        
        // Step 2: Test auth service health
        console.log('\n2️⃣ Testing Auth Service Health...');
        const authHealth = await axios.get('http://localhost:3001/health');
        console.log('✅ Auth Service:', authHealth.data);

        // Step 3: Test face detection endpoint
        console.log('\n3️⃣ Testing Face Detection Endpoint...');
        try {
            // Create a simple test image (1x1 pixel)
            const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
            
            const formData = new FormData();
            formData.append('file', testImageBuffer, { filename: 'test.jpg' });
            
            const detectionResponse = await axios.post('http://localhost:3003/face/detect', formData, {
                headers: { 'Content-Type': 'multipart/form-data' }
            });
            console.log('✅ Face Detection Response:', detectionResponse.data);
        } catch (error) {
            console.log('❌ Face Detection Error:', error.response?.data || error.message);
        }

        // Step 4: Test face extraction endpoint
        console.log('\n4️⃣ Testing Face Extraction Endpoint...');
        try {
            const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
            
            const formData = new FormData();
            formData.append('file', testImageBuffer, { filename: 'test.jpg' });
            
            const extractionResponse = await axios.post('http://localhost:3003/face/extract', formData, {
                headers: { 'Content-Type': 'multipart/form-data' }
            });
            console.log('✅ Face Extraction Response:', extractionResponse.data);
        } catch (error) {
            console.log('❌ Face Extraction Error:', error.response?.data || error.message);
        }

        // Step 5: Test face enrollment endpoint
        console.log('\n5️⃣ Testing Face Enrollment Endpoint...');
        try {
            const testImageBuffer = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');
            
            const formData = new FormData();
            formData.append('files', testImageBuffer, { filename: 'test1.jpg' });
            formData.append('files', testImageBuffer, { filename: 'test2.jpg' });
            
            const enrollmentResponse = await axios.post('http://localhost:3003/face/enroll', formData, {
                headers: { 'Content-Type': 'multipart/form-data' }
            });
            console.log('✅ Face Enrollment Response:', enrollmentResponse.data);
        } catch (error) {
            console.log('❌ Face Enrollment Error:', error.response?.data || error.message);
        }

        // Step 6: Check face service logs
        console.log('\n6️⃣ Checking Face Service Logs...');
        const { exec } = require('child_process');
        exec('docker logs geo-attendance-face --tail=20', (error, stdout, stderr) => {
            if (error) {
                console.log('❌ Error getting logs:', error);
                return;
            }
            console.log('📋 Face Service Logs:');
            console.log(stdout);
        });

    } catch (error) {
        console.error('❌ Test failed:', error.message);
    }
}

testFaceEnrollment(); 