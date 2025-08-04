const bcrypt = require('bcryptjs');

async function testPassword() {
  const storedHash = '$2a$10$FXgbqJGMHnU/GqNA6ERNl.5diX9KrI7fPXN94WtZfIyy6KvSsAYlO';
  
  const testPasswords = [
    'admin123',
    'password123',
    'admin',
    'password',
    '123456',
    'admin@123',
    'Admin123',
    'ADMIN123',
    'gulfmarvel',
    'GulfMarvel',
    'ta123',
    'TA123',
    'system',
    'System',
    'administrator',
    'Administrator'
  ];
  
  console.log('🔍 Testing passwords against stored hash...');
  console.log('Hash:', storedHash);
  console.log('');
  
  for (const password of testPasswords) {
    try {
      const isValid = await bcrypt.compare(password, storedHash);
      console.log(`Password: "${password}" -> ${isValid ? '✅ MATCH!' : '❌ No match'}`);
      if (isValid) {
        console.log(`🎉 CORRECT PASSWORD FOUND: "${password}"`);
        return password;
      }
    } catch (error) {
      console.log(`Password: "${password}" -> ❌ Error: ${error.message}`);
    }
  }
  
  console.log('❌ No matching password found');
  return null;
}

testPassword(); 