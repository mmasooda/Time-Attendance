-- Test user for mobile app testing
-- Password: password123 (hashed with bcrypt)

INSERT INTO users (
    id, 
    employee_code, 
    first_name, 
    last_name, 
    email, 
    phone, 
    status, 
    role, 
    attachment_type, 
    attachment_id, 
    password_hash,
    face_enrolled
) VALUES (
    '550e8400-e29b-41d4-a716-446655440099',
    'TA001',
    'Test',
    'User',
    'ta@gulfmarvel.com',
    '+1234567890',
    'active',
    'general_user',
    'office',
    '770e8400-e29b-41d4-a716-446655440001', -- Main Office
    '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', -- password123
    false
);

-- Create an office for testing if it doesn't exist
INSERT INTO offices (id, name, address, geofence, radius_meters) VALUES
('770e8400-e29b-41d4-a716-446655440001', 'Main Office', '123 Business Ave, New York, NY', 
 ST_GeomFromText('POINT(-74.0059 40.7127)', 4326), 50)
ON CONFLICT (id) DO NOTHING;

-- Create a project for testing
INSERT INTO projects (id, project_code, name, description, geofence) VALUES
('660e8400-e29b-41d4-a716-446655440001', 'PROJ001', 'Test Project', 'Test project for mobile app', 
 ST_GeomFromText('POLYGON((-74.0060 40.7128, -74.0050 40.7128, -74.0050 40.7138, -74.0060 40.7138, -74.0060 40.7128))', 4326))
ON CONFLICT (id) DO NOTHING;

-- Assign user to office
INSERT INTO user_assignments (user_id, office_id, start_date) VALUES
('550e8400-e29b-41d4-a716-446655440099', '770e8400-e29b-41d4-a716-446655440001', '2024-01-01')
ON CONFLICT DO NOTHING;