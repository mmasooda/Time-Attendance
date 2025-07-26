-- Sample data for user hierarchy system
-- Seed 002: Users with proper hierarchy and roles

-- Insert System Administrator (ta@gulfmarvel.com)
INSERT INTO users (id, employee_code, first_name, last_name, email, phone, status, role, password_hash, face_enrolled, master_secret_used) VALUES
('550e8400-e29b-41d4-a716-446655440001', 'SYS001', 'System', 'Administrator', 'ta@gulfmarvel.com', '+1234567890', 'active', 'system_administrator', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, false);

-- Insert Super Users (Branch Admin, HR Head)
INSERT INTO users (id, employee_code, first_name, last_name, email, phone, status, role, password_hash, face_enrolled, authorized_by, authorized_at) VALUES
('550e8400-e29b-41d4-a716-446655440002', 'SUP001', 'Sarah', 'Branch Admin', 'sarah.admin@gulfmarvel.com', '+1234567891', 'active', 'super_user', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, '550e8400-e29b-41d4-a716-446655440001', NOW()),
('550e8400-e29b-41d4-a716-446655440003', 'SUP002', 'Mike', 'HR Head', 'mike.hr@gulfmarvel.com', '+1234567892', 'active', 'super_user', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, '550e8400-e29b-41d4-a716-446655440001', NOW());

-- Insert Managers (Foreman, Project Manager)
INSERT INTO users (id, employee_code, first_name, last_name, email, phone, status, role, password_hash, face_enrolled, authorized_by, authorized_at, secret_code) VALUES
('550e8400-e29b-41d4-a716-446655440004', 'MGR001', 'David', 'Foreman', 'david.foreman@gulfmarvel.com', '+1234567893', 'active', 'manager', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, '550e8400-e29b-41d4-a716-446655440002', NOW(), 'MGR001SECRET'),
('550e8400-e29b-41d4-a716-446655440005', 'MGR002', 'Lisa', 'Project Manager', 'lisa.pm@gulfmarvel.com', '+1234567894', 'active', 'manager', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, '550e8400-e29b-41d4-a716-446655440002', NOW(), 'MGR002SECRET');

-- Insert General Users (Laborers, Employees) - Some enrolled, some pending enrollment
INSERT INTO users (id, employee_code, first_name, last_name, email, phone, status, role, password_hash, face_enrolled, manager_id, authorized_by, authorized_at, attachment_type, attachment_id) VALUES
-- Enrolled users
('550e8400-e29b-41d4-a716-446655440006', 'EMP001', 'Robert', 'Worker', 'robert.worker@gulfmarvel.com', '+1234567895', 'active', 'general_user', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, '550e8400-e29b-41d4-a716-446655440004', '550e8400-e29b-41d4-a716-446655440002', NOW(), 'project', '660e8400-e29b-41d4-a716-446655440001'),
('550e8400-e29b-41d4-a716-446655440007', 'EMP002', 'Maria', 'Garcia', 'maria.garcia@gulfmarvel.com', '+1234567896', 'active', 'general_user', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', true, '550e8400-e29b-41d4-a716-446655440004', '550e8400-e29b-41d4-a716-446655440002', NOW(), 'project', '660e8400-e29b-41d4-a716-446655440001'),

-- Authorized but not enrolled users
('550e8400-e29b-41d4-a716-446655440008', 'EMP003', 'James', 'Brown', 'james.brown@gulfmarvel.com', '+1234567897', 'authorized', 'general_user', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', false, '550e8400-e29b-41d4-a716-446655440005', '550e8400-e29b-41d4-a716-446655440002', NOW(), 'project', '660e8400-e29b-41d4-a716-446655440002'),
('550e8400-e29b-41d4-a716-446655440009', 'EMP004', 'Anna', 'Wilson', 'anna.wilson@gulfmarvel.com', '+1234567898', 'authorized', 'general_user', '$2a$12$GzpP5QwdLm4XMgNGtEVD4ecYyASzHksBnkftn1org.V78g5gLKErq', false, '550e8400-e29b-41d4-a716-446655440005', '550e8400-e29b-41d4-a716-446655440002', NOW(), 'office', '770e8400-e29b-41d4-a716-446655440001');

-- Insert sample projects with branch IDs
INSERT INTO projects (id, project_code, name, description, geofence) VALUES
-- Downtown Construction Site (rectangular boundary)
('660e8400-e29b-41d4-a716-446655440001', 'PROJ001', 'Downtown Office Complex', 'High-rise office building construction - Branch A', 
 ST_GeomFromText('POLYGON((-74.0060 40.7128, -74.0050 40.7128, -74.0050 40.7138, -74.0060 40.7138, -74.0060 40.7128))', 4326)),

-- Bridge Construction (irregular polygon)
('660e8400-e29b-41d4-a716-446655440002', 'PROJ002', 'Harbor Bridge Project', 'Suspension bridge construction over harbor - Branch B', 
 ST_GeomFromText('POLYGON((-74.0100 40.7200, -74.0080 40.7200, -74.0070 40.7210, -74.0090 40.7220, -74.0110 40.7210, -74.0100 40.7200))', 4326)),

-- Residential Development
('660e8400-e29b-41d4-a716-446655440003', 'PROJ003', 'Riverside Residential', 'Multi-family housing development - Branch C', 
 ST_GeomFromText('POLYGON((-74.0200 40.7300, -74.0180 40.7300, -74.0180 40.7320, -74.0200 40.7320, -74.0200 40.7300))', 4326));

-- Insert sample offices with branch IDs
INSERT INTO offices (id, name, address, geofence, radius_meters) VALUES
-- Main Office
('770e8400-e29b-41d4-a716-446655440001', 'Main Office - Branch A', '123 Business Ave, New York, NY', 
 ST_GeomFromText('POINT(-74.0059 40.7127)', 4326), 50),

-- Site Office 1
('770e8400-e29b-41d4-a716-446655440002', 'Downtown Site Office - Branch A', '456 Construction St, New York, NY', 
 ST_GeomFromText('POINT(-74.0055 40.7133)', 4326), 75),

-- Site Office 2
('770e8400-e29b-41d4-a716-446655440003', 'Harbor Site Office - Branch B', '789 Harbor Rd, New York, NY', 
 ST_GeomFromText('POINT(-74.0090 40.7205)', 4326), 100);

-- Insert user assignments
INSERT INTO user_assignments (user_id, project_id, start_date, assigned_by) VALUES
-- Project 1 assignments
('550e8400-e29b-41d4-a716-446655440004', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', '550e8400-e29b-41d4-a716-446655440002'),
('550e8400-e29b-41d4-a716-446655440006', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', '550e8400-e29b-41d4-a716-446655440002'),
('550e8400-e29b-41d4-a716-446655440007', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', '550e8400-e29b-41d4-a716-446655440002'),

-- Project 2 assignments
('550e8400-e29b-41d4-a716-446655440005', '660e8400-e29b-41d4-a716-446655440002', '2024-01-01', '550e8400-e29b-41d4-a716-446655440002'),
('550e8400-e29b-41d4-a716-446655440008', '660e8400-e29b-41d4-a716-446655440002', '2024-01-01', '550e8400-e29b-41d4-a716-446655440002'),

-- Office assignments
('550e8400-e29b-41d4-a716-446655440002', '770e8400-e29b-41d4-a716-446655440001', '2024-01-01', '550e8400-e29b-41d4-a716-446655440001'),
('550e8400-e29b-41d4-a716-446655440009', '770e8400-e29b-41d4-a716-446655440001', '2024-01-01', '550e8400-e29b-41d4-a716-446655440002');

-- Insert secret codes for managers
INSERT INTO secret_codes (code, assigned_to, created_by, expires_at) VALUES
('MGR001SECRET', '550e8400-e29b-41d4-a716-446655440004', '550e8400-e29b-41d4-a716-446655440002', NOW() + INTERVAL '1 year'),
('MGR002SECRET', '550e8400-e29b-41d4-a716-446655440005', '550e8400-e29b-41d4-a716-446655440002', NOW() + INTERVAL '1 year');

-- Insert sample registration requests (pending approval)
INSERT INTO registration_requests (first_name, last_name, email, phone, attachment_type, attachment_id, registration_token) VALUES
('Carlos', 'Martinez', 'carlos.martinez@gulfmarvel.com', '+1234567899', 'project', '660e8400-e29b-41d4-a716-446655440001', 'reg_token_001'),
('Jennifer', 'Davis', 'jennifer.davis@gulfmarvel.com', '+1234567800', 'office', '770e8400-e29b-41d4-a716-446655440001', 'reg_token_002'),
('Ahmed', 'Hassan', 'ahmed.hassan@gulfmarvel.com', '+1234567801', 'project', '660e8400-e29b-41d4-a716-446655440002', 'reg_token_003');

-- Insert sample attendance records for testing
INSERT INTO attendance_records (user_id, project_id, timestamp_in, location_in, verification_method, status, face_confidence) VALUES
('550e8400-e29b-41d4-a716-446655440006', '660e8400-e29b-41d4-a716-446655440001', 
 '2024-01-15 08:00:00', ST_GeomFromText('POINT(-74.0055 40.7133)', 4326), 'face_mobile', 'on_time', 0.85),

('550e8400-e29b-41d4-a716-446655440007', '660e8400-e29b-41d4-a716-446655440001', 
 '2024-01-15 08:15:00', ST_GeomFromText('POINT(-74.0056 40.7134)', 4326), 'face_mobile', 'late', 0.78),

('550e8400-e29b-41d4-a716-446655440008', '660e8400-e29b-41d4-a716-446655440002', 
 '2024-01-15 07:45:00', ST_GeomFromText('POINT(-74.0085 40.7205)', 4326), 'manager_assisted', 'on_time', NULL);

-- Update some attendance records with checkout times
UPDATE attendance_records 
SET timestamp_out = timestamp_in + INTERVAL '8 hours', 
    location_out = ST_GeomFromText('POINT(-74.0057 40.7135)', 4326)
WHERE user_id = '550e8400-e29b-41d4-a716-446655440006';