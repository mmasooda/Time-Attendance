const { Pool } = require('pg');

const pool = new Pool({
  host: 'localhost',
  port: 5432,
  database: 'geo_attendance',
  user: 'postgres',
  password: 'postgres'
});

async function getAliFaceData() {
  try {
    const client = await pool.connect();
    
    // Get Ali user's face embeddings
    const result = await client.query(
      'SELECT id, first_name, last_name, email, face_embeddings, jsonb_array_length(face_embeddings) as embedding_count FROM users WHERE email = $1',
      ['ali1@gmail.com']
    );
    
    if (result.rows.length === 0) {
      console.log('❌ Ali user not found!');
      return;
    }
    
    const user = result.rows[0];
    console.log('🎯 Ali User Face Embeddings Data:');
    console.log('=====================================');
    console.log(`👤 User ID: ${user.id}`);
    console.log(`📝 Name: ${user.first_name} ${user.last_name}`);
    console.log(`📧 Email: ${user.email}`);
    console.log(`🎭 Embedding Count: ${user.embedding_count}`);
    console.log('');
    
    if (user.face_embeddings && user.face_embeddings.length > 0) {
      const embedding = user.face_embeddings[0]; // First embedding
      console.log('📊 Face Embedding Details:');
      console.log(`🔢 Dimensions: ${embedding.length} values`);
      console.log(`📈 Data Type: ${typeof embedding[0]}`);
      console.log('');
      
      console.log('🔍 Complete 128-Dimensional Face Embedding:');
      console.log('=====================================');
      console.log('[');
      for (let i = 0; i < embedding.length; i++) {
        const value = embedding[i].toFixed(6);
        if (i === embedding.length - 1) {
          console.log(`  ${value}`);
        } else {
          console.log(`  ${value},`);
        }
      }
      console.log(']');
      
      console.log('');
      console.log('📊 Embedding Statistics:');
      console.log('=====================================');
      const min = Math.min(...embedding);
      const max = Math.max(...embedding);
      const avg = embedding.reduce((a, b) => a + b, 0) / embedding.length;
      const variance = embedding.reduce((acc, val) => acc + Math.pow(val - avg, 2), 0) / embedding.length;
      const stdDev = Math.sqrt(variance);
      
      console.log(`📉 Min Value: ${min.toFixed(6)}`);
      console.log(`📈 Max Value: ${max.toFixed(6)}`);
      console.log(`📊 Average: ${avg.toFixed(6)}`);
      console.log(`📏 Range: ${(max - min).toFixed(6)}`);
      console.log(`📐 Standard Deviation: ${stdDev.toFixed(6)}`);
      console.log(`📊 Variance: ${variance.toFixed(6)}`);
      
      // Check if embedding is normalized (L2 norm should be close to 1)
      const l2Norm = Math.sqrt(embedding.reduce((acc, val) => acc + val * val, 0));
      console.log(`📏 L2 Norm: ${l2Norm.toFixed(6)} (should be ~1.0 for normalized embeddings)`);
      
    } else {
      console.log('❌ No face embeddings found!');
    }
    
    client.release();
    
  } catch (error) {
    console.error('❌ Error:', error.message);
  } finally {
    await pool.end();
  }
}

getAliFaceData(); 