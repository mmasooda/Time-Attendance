-- Add general user employee for testing
-- Seed 004: General user with specified credentials

-- Insert general user employee
INSERT INTO users (
    id, 
    employee_code, 
    first_name, 
    last_name, 
    email, 
    phone, 
    status, 
    role, 
    password_hash, 
    face_enrolled,
    created_at, 
    updated_at
) VALUES (
    gen_random_uuid(),
    'EMP011',
    'Test',
    'Employee',
    'abc@gmail.com',
    '+1234567890',
    'active',
    'general_user',
    '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', -- Abcd1234
    FALSE,
    NOW(),
    NOW()
);

-- Assign to main office for testing
INSERT INTO user_assignments (
    user_id,
    office_id,
    start_date,
    assigned_by
) 
SELECT 
    u.id,
    o.id,
    CURRENT_DATE,
    (SELECT id FROM users WHERE email = 'admin@company.com' LIMIT 1)
FROM users u, offices o 
WHERE u.email = 'abc@gmail.com' 
AND o.name = 'Main Office'; 