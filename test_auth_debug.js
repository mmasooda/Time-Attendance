#!/usr/bin/env node

const axios = require('axios');

async function testAuthAndEmployees() {
  try {
    console.log('🔍 Testing authentication and employees API...');
    
    // First, let's try to login with the correct password
    console.log('📝 Attempting login...');
    const loginResponse = await axios.post('http://localhost:3001/auth/login', {
      email: 'ta@gulfmarvel.com',
      password: 'password123'
    });
    
    console.log('✅ Login successful:', loginResponse.data);
    const token = loginResponse.data.accessToken;
    
    // Now test the employees API
    console.log('👥 Testing employees API...');
    const employeesResponse = await axios.get('http://localhost:3001/api/employees', {
      headers: { Authorization: `Bearer ${token}` }
    });
    
    console.log('✅ Employees API response:', JSON.stringify(employeesResponse.data, null, 2));
    
    // Check if data is properly formatted
    if (employeesResponse.data.success && employeesResponse.data.data.employees) {
      console.log(`📊 Found ${employeesResponse.data.data.employees.length} employees`);
      console.log('📋 Sample employee data:');
      console.log(JSON.stringify(employeesResponse.data.data.employees[0], null, 2));
    }
    
  } catch (error) {
    console.error('❌ Error:', error.response?.data || error.message);
    
    if (error.response?.status === 401) {
      console.log('🔐 Authentication failed');
    } else if (error.response?.status === 403) {
      console.log('🚫 Permission denied - user role issue');
    }
  }
}

testAuthAndEmployees();