const fs = require('fs');
const FormData = require('form-data');
const axios = require('axios');

async function testFaceAnalysis() {
    try {
        console.log('🧪 Testing Face Analysis Endpoint');
        console.log('=====================================\n');
        
        // Test with a sample image (you can replace this with any image file)
        const imagePath = './test-image.jpg';
        
        // Check if test image exists
        if (!fs.existsSync(imagePath)) {
            console.log('❌ Test image not found. Creating a simple test...');
            console.log('📝 You can test this endpoint with any image file by:');
            console.log('   1. Place an image file in the project root');
            console.log('   2. Update the imagePath variable in this script');
            console.log('   3. Run: node test-face-analysis.js\n');
            return;
        }
        
        console.log('📸 Using test image:', imagePath);
        
        // Create form data
        const formData = new FormData();
        formData.append('file', fs.createReadStream(imagePath));
        
        console.log('🔄 Sending request to face analysis endpoint...\n');
        
        // Make request to the new analyze endpoint
        const response = await axios.post('http://localhost:3003/face/analyze', formData, {
            headers: {
                ...formData.getHeaders(),
            },
            timeout: 30000 // 30 seconds timeout
        });
        
        console.log('✅ Face Analysis Results:');
        console.log('========================\n');
        
        const result = response.data;
        
        if (result.success) {
            const data = result.data;
            
            console.log('📊 Analysis Summary:');
            console.log(`   • Faces Detected: ${data.faces_detected}`);
            console.log(`   • Embeddings Extracted: ${data.embeddings_count}`);
            console.log(`   • Detection Success: ${data.analysis_summary.face_detection_success ? '✅ Yes' : '❌ No'}`);
            console.log(`   • Extraction Success: ${data.analysis_summary.embedding_extraction_success ? '✅ Yes' : '❌ No'}\n`);
            
            // Show face detection details
            if (data.faces && data.faces.length > 0) {
                console.log('👤 Detected Faces:');
                data.faces.forEach((face, index) => {
                    console.log(`   Face ${index + 1}:`);
                    console.log(`     • Confidence: ${(face.confidence * 100).toFixed(1)}%`);
                    console.log(`     • Face Size: ${face.face_size} pixels`);
                    console.log(`     • Face Ratio: ${(face.face_ratio * 100).toFixed(1)}%`);
                    console.log(`     • Location: T:${face.location.top}, R:${face.location.right}, B:${face.location.bottom}, L:${face.location.left}`);
                });
                console.log('');
            }
            
            // Show embedding data
            if (data.embedding_preview) {
                const preview = data.embedding_preview;
                console.log('🔢 Embedding Data:');
                console.log(`   • Total Values: ${preview.total_values}`);
                console.log(`   • Min Value: ${preview.embedding_stats.min_value.toFixed(4)}`);
                console.log(`   • Max Value: ${preview.embedding_stats.max_value.toFixed(4)}`);
                console.log(`   • Mean Value: ${preview.embedding_stats.mean_value.toFixed(4)}\n`);
                
                console.log('📈 First 10 Embedding Values:');
                preview.first_10_values.forEach((value, index) => {
                    console.log(`   [${index}]: ${value.toFixed(4)}`);
                });
                console.log('');
            }
            
            console.log('🎯 This is exactly what the mobile app will display!');
            console.log('📱 The Android app shows this data in a beautiful UI with:');
            console.log('   • Face detection confidence and location');
            console.log('   • Embedding statistics (min, max, mean)');
            console.log('   • First 10 embedding values in chips');
            console.log('   • Real-time analysis results\n');
            
        } else {
            console.log('❌ Analysis failed:', result.message || 'Unknown error');
        }
        
    } catch (error) {
        console.error('❌ Error testing face analysis:', error.message);
        
        if (error.response) {
            console.error('Response status:', error.response.status);
            console.error('Response data:', error.response.data);
        }
    }
}

// Run the test
testFaceAnalysis(); 