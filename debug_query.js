const { Pool } = require('pg');

async function debugQuery() {
  const pool = new Pool({
    host: 'localhost',
    port: 5432,
    database: 'geo_attendance',
    user: 'postgres',
    password: 'postgres123',
  });

  try {
    console.log('🔍 Debugging the exact query from the API...\n');
    
    // The exact query from the API
    const query = `
      SELECT 
        id,
        employee_code,
        first_name,
        last_name,
        email,
        phone,
        status,
        role,
        face_enrolled,
        face_embeddings,
        profile_picture_url,
        latitude,
        longitude,
        created_at,
        updated_at
      FROM users 
      ORDER BY created_at DESC
      LIMIT 5 OFFSET 0
    `;

    console.log('📝 Executing query:');
    console.log(query);
    console.log('\n' + '='.repeat(80));

    const result = await pool.query(query);
    
    console.log('✅ Query result:');
    console.log(`Total rows: ${result.rows.length}`);
    
    result.rows.forEach((row, index) => {
      console.log(`\n👤 Row ${index + 1}:`);
      console.log(`   ID: ${row.id}`);
      console.log(`   Name: ${row.first_name} ${row.last_name}`);
      console.log(`   Email: ${row.email}`);
      console.log(`   Latitude: ${row.latitude} (Type: ${typeof row.latitude})`);
      console.log(`   Longitude: ${row.longitude} (Type: ${typeof row.longitude})`);
      
      // Check if fields exist in the row
      console.log(`   Has latitude property: ${'latitude' in row}`);
      console.log(`   Has longitude property: ${'longitude' in row}`);
      
      // Show all properties
      console.log(`   All properties: ${Object.keys(row).join(', ')}`);
    });

  } catch (error) {
    console.error('❌ Error:', error.message);
  } finally {
    await pool.end();
  }
}

debugQuery(); 