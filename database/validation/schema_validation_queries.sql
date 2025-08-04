-- Schema Validation Queries
-- Run these queries to verify the database schema is compatible with enrollment endpoints

-- 1. Check if all required fields exist
SELECT 
  'password_hash' as field_name,
  CASE 
    WHEN EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'password_hash') 
    THEN '✅ EXISTS'
    ELSE '❌ MISSING'
  END as status
UNION ALL
SELECT 
  'face_images' as field_name,
  CASE 
    WHEN EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'face_images') 
    THEN '✅ EXISTS'
    ELSE '❌ MISSING'
  END as status
UNION ALL
SELECT 
  'enrollment_date' as field_name,
  CASE 
    WHEN EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'enrollment_date') 
    THEN '✅ EXISTS'
    ELSE '❌ MISSING'
  END as status;

-- 2. Check field constraints and defaults
SELECT 
  column_name,
  data_type,
  is_nullable,
  column_default,
  character_maximum_length
FROM information_schema.columns 
WHERE table_name = 'users' 
AND column_name IN ('password_hash', 'face_images', 'enrollment_date', 'phone', 'status', 'face_embeddings')
ORDER BY column_name;

-- 3. Check table constraints
SELECT 
  constraint_name,
  constraint_type,
  check_clause
FROM information_schema.table_constraints tc
JOIN information_schema.check_constraints cc ON tc.constraint_name = cc.constraint_name
WHERE tc.table_name = 'users' 
AND tc.constraint_type = 'CHECK'
ORDER BY constraint_name;

-- 4. Check indexes
SELECT 
  indexname,
  indexdef
FROM pg_indexes 
WHERE tablename = 'users'
AND indexname LIKE '%face%' OR indexname LIKE '%enrollment%' OR indexname LIKE '%status%'
ORDER BY indexname;

-- 5. Test face embeddings constraint (should succeed)
-- This is a dry-run test - remove the ROLLBACK to actually insert
BEGIN;
INSERT INTO users (
  employee_code, first_name, last_name, email, 
  face_embeddings, face_enrolled
) VALUES (
  'TEST001',
  'Test',
  'User',
  'test.validation@company.com',
  '[
    [0.1, 0.2, 0.3, 0.4, 0.5],
    [0.6, 0.7, 0.8, 0.9, 1.0],
    [1.1, 1.2, 1.3, 1.4, 1.5],
    [1.6, 1.7, 1.8, 1.9, 2.0],
    [2.1, 2.2, 2.3, 2.4, 2.5]
  ]'::jsonb,
  true
);
SELECT 'Face embeddings constraint test: ✅ PASSED' as result;
ROLLBACK;

-- 6. Test invalid face embeddings (should fail)
-- This should fail due to constraint violation
BEGIN;
INSERT INTO users (
  employee_code, first_name, last_name, email, 
  face_embeddings, face_enrolled
) VALUES (
  'TEST002',
  'Test',
  'User2',
  'test.validation2@company.com',
  '[
    [0.1, 0.2, 0.3],
    [0.4, 0.5, 0.6]
  ]'::jsonb,
  true
);
SELECT 'Invalid face embeddings test: ❌ SHOULD FAIL' as result;
ROLLBACK;

-- 7. Test enrollment data insertion (mock enrollment)
BEGIN;
INSERT INTO users (
  employee_code, 
  first_name, 
  last_name, 
  email, 
  phone,
  password_hash,
  status,
  role,
  face_embeddings,
  face_enrolled,
  face_images,
  enrollment_date
) VALUES (
  'EMP999',
  'Mock',
  'Employee',
  'mock.employee@company.com',
  '+1234567890',
  '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', -- bcrypt hash of "password123"
  'active',
  'general_user',
  '[
    [0.123, -0.456, 0.789, 0.234, -0.567, 0.890, 0.345, -0.678, 0.901, 0.456, -0.789, 0.012, 0.567, -0.890, 0.123, 0.678, -0.234, 0.345, 0.789, -0.456, 0.567, 0.890, -0.123, 0.234, 0.678, -0.345, 0.456, 0.789, -0.567, 0.123, 0.890, -0.234, 0.345, 0.678, -0.456, 0.567, 0.789, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890],
    [0.234, -0.567, 0.890, 0.345, -0.678, 0.901, 0.456, -0.789, 0.012, 0.567, -0.890, 0.123, 0.678, -0.234, 0.345, 0.789, -0.456, 0.567, 0.890, -0.123, 0.234, 0.678, -0.345, 0.456, 0.789, -0.567, 0.123, 0.890, -0.234, 0.345, 0.678, -0.456, 0.567, 0.789, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678],
    [0.345, -0.678, 0.901, 0.456, -0.789, 0.012, 0.567, -0.890, 0.123, 0.678, -0.234, 0.345, 0.789, -0.456, 0.567, 0.890, -0.123, 0.234, 0.678, -0.345, 0.456, 0.789, -0.567, 0.123, 0.890, -0.234, 0.345, 0.678, -0.456, 0.567, 0.789, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890],
    [0.456, -0.789, 0.012, 0.567, -0.890, 0.123, 0.678, -0.234, 0.345, 0.789, -0.456, 0.567, 0.890, -0.123, 0.234, 0.678, -0.345, 0.456, 0.789, -0.567, 0.123, 0.890, -0.234, 0.345, 0.678, -0.456, 0.567, 0.789, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234],
    [0.567, -0.890, 0.123, 0.678, -0.234, 0.345, 0.789, -0.456, 0.567, 0.890, -0.123, 0.234, 0.678, -0.345, 0.456, 0.789, -0.567, 0.123, 0.890, -0.234, 0.345, 0.678, -0.456, 0.567, 0.789, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789, 0.567, 0.890, -0.123, 0.234, 0.345, -0.456, 0.678, 0.789, -0.567, 0.890, 0.123, -0.234, 0.345, 0.456, -0.678, 0.789, 0.567, -0.890, 0.123, 0.234, -0.345, 0.456, 0.678, -0.789]
  ]'::jsonb,
  true,
  '["https://s3.amazonaws.com/bucket/faces/EMP999/face_1.jpg", "https://s3.amazonaws.com/bucket/faces/EMP999/face_2.jpg", "https://s3.amazonaws.com/bucket/faces/EMP999/face_3.jpg", "https://s3.amazonaws.com/bucket/faces/EMP999/face_4.jpg", "https://s3.amazonaws.com/bucket/faces/EMP999/face_5.jpg"]'::jsonb,
  NOW()
);

SELECT 
  'Mock enrollment test: ✅ PASSED' as result,
  id,
  employee_code,
  first_name,
  last_name,
  email,
  face_enrolled,
  jsonb_array_length(face_embeddings) as embeddings_count,
  jsonb_array_length(face_images) as images_count
FROM users 
WHERE employee_code = 'EMP999';

ROLLBACK;

-- 8. Test geospatial functionality
SELECT 
  'Geospatial test: ' || 
  CASE 
    WHEN ST_Contains(
      ST_GeomFromText('POLYGON((-74.0060 40.7128, -74.0050 40.7128, -74.0050 40.7138, -74.0060 40.7138, -74.0060 40.7128))', 4326),
      ST_GeomFromText('POINT(-74.0055 40.7133)', 4326)
    ) THEN '✅ PASSED'
    ELSE '❌ FAILED'
  END as result;

-- 9. Performance test - check if indexes exist
SELECT 
  'Index check: ' ||
  CASE 
    WHEN COUNT(*) >= 3 THEN '✅ PASSED (' || COUNT(*) || ' indexes found)'
    ELSE '❌ FAILED (' || COUNT(*) || ' indexes found, expected at least 3)'
  END as result
FROM pg_indexes 
WHERE tablename = 'users'
AND (indexname LIKE '%face%' OR indexname LIKE '%enrollment%' OR indexname LIKE '%status%');

-- 10. Final summary
SELECT 
  '=== SCHEMA VALIDATION SUMMARY ===' as summary
UNION ALL
SELECT 
  'Run all queries above to verify schema compatibility'
UNION ALL  
SELECT 
  'Expected results:'
UNION ALL
SELECT 
  '- All required fields should exist (✅)'
UNION ALL
SELECT 
  '- Face embeddings constraint should work (✅)'
UNION ALL
SELECT 
  '- Mock enrollment should succeed (✅)'
UNION ALL
SELECT 
  '- Geospatial queries should work (✅)'
UNION ALL
SELECT 
  '- Performance indexes should exist (✅)';