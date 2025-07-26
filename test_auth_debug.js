#!/usr/bin/env node

const bcrypt = require('bcryptjs');
const { Pool } = require('pg');

// Database connection
const pool = new Pool({
  host: process.env.DB_HOST || 'localhost',
  port: process.env.DB_PORT || 5432,
  database: process.env.DB_NAME || 'geo_attendance',
  user: process.env.DB_USER || 'postgres',
  password: process.env.DB_PASSWORD || 'postgres123',
});

async function testAuth() {
  try {
    console.log('🔍 Testing authentication debug...');
    
    // Test database connection
    console.log('\n1. Testing database connection...');
    const result = await pool.query('SELECT NOW()');
    console.log('✅ Database connected:', result.rows[0].now);
    
    // Check if users table exists and has data
    console.log('\n2. Checking users table...');
    const usersCheck = await pool.query(`
      SELECT COUNT(*) as count FROM information_schema.tables 
      WHERE table_name = 'users'
    `);
    
    if (usersCheck.rows[0].count === '0') {
      console.log('❌ Users table does not exist!');
      return;
    }
    
    console.log('✅ Users table exists');
    
    // Get all users
    const users = await pool.query(`
      SELECT id, email, password_hash, role, status, face_enrolled 
      FROM users 
      ORDER BY email
    `);
    
    console.log(`\n3. Found ${users.rows.length} users:`);
    users.rows.forEach((user, index) => {
      console.log(`   ${index + 1}. ${user.email} (${user.role}, ${user.status}, face_enrolled: ${user.face_enrolled})`);
    });
    
    // Test password verification for known users
    console.log('\n4. Testing password verification...');
    
    const testPasswords = ['password123', 'admin123', 'test123'];
    const testEmails = ['ta@gulfmarvel.com', 'admin@geoattendance.com', 'sarah.admin@gulfmarvel.com'];
    
    for (const email of testEmails) {
      const userResult = await pool.query(
        'SELECT email, password_hash FROM users WHERE email = $1',
        [email]
      );
      
      if (userResult.rows.length > 0) {
        const user = userResult.rows[0];
        console.log(`\n   Testing ${email}:`);
        
        for (const password of testPasswords) {
          try {
            const isValid = await bcrypt.compare(password, user.password_hash);
            console.log(`     Password "${password}": ${isValid ? '✅ VALID' : '❌ Invalid'}`);
            if (isValid) {
              console.log(`     🎉 WORKING CREDENTIALS: ${email} / ${password}`);
            }
          } catch (error) {
            console.log(`     Password "${password}": ❌ Error - ${error.message}`);
          }
        }
      } else {
        console.log(`   ❌ User ${email} not found`);
      }
    }
    
    // Test creating a new password hash
    console.log('\n5. Creating test password hash...');
    const testPassword = 'password123';
    const newHash = await bcrypt.hash(testPassword, 12);
    console.log(`   New hash for "${testPassword}": ${newHash}`);
    
    const verifyNew = await bcrypt.compare(testPassword, newHash);
    console.log(`   Verification: ${verifyNew ? '✅ Valid' : '❌ Invalid'}`);
    
  } catch (error) {
    console.error('❌ Error:', error.message);
    console.error('Stack:', error.stack);
  } finally {
    await pool.end();
  }
}

testAuth();