-- Sample data for development and testing
-- Seed 001: Basic employees, projects, offices, and assignments

-- Insert sample employees with hierarchy
INSERT INTO employees (id, employee_code, first_name, last_name, email, role, password_hash, face_embeddings) VALUES
-- Administrator
('550e8400-e29b-41d4-a716-446655440001', 'EMP001', 'John', 'Admin', 'admin@company.com', 'administrator', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),

-- Managers
('550e8400-e29b-41d4-a716-446655440002', 'EMP002', 'Sarah', 'Manager', 'sarah.manager@company.com', 'manager', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),
('550e8400-e29b-41d4-a716-446655440003', 'EMP003', 'Mike', 'Johnson', 'mike.johnson@company.com', 'manager', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),

-- Foremen
('550e8400-e29b-41d4-a716-446655440004', 'EMP004', 'David', 'Foreman', 'david.foreman@company.com', 'foreman', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),
('550e8400-e29b-41d4-a716-446655440005', 'EMP005', 'Lisa', 'Smith', 'lisa.smith@company.com', 'foreman', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),

-- Regular employees
('550e8400-e29b-41d4-a716-446655440006', 'EMP006', 'Robert', 'Worker', 'robert.worker@company.com', 'employee', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),
('550e8400-e29b-41d4-a716-446655440007', 'EMP007', 'Maria', 'Garcia', 'maria.garcia@company.com', 'employee', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),
('550e8400-e29b-41d4-a716-446655440008', 'EMP008', 'James', 'Brown', 'james.brown@company.com', 'employee', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),
('550e8400-e29b-41d4-a716-446655440009', 'EMP009', 'Anna', 'Wilson', 'anna.wilson@company.com', 'employee', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]'),
('550e8400-e29b-41d4-a716-446655440010', 'EMP010', 'Carlos', 'Martinez', 'carlos.martinez@company.com', 'employee', '$2b$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj/VcSAg9S6O', '[]');

-- Update manager relationships
UPDATE employees SET manager_id = '550e8400-e29b-41d4-a716-446655440002' 
WHERE id IN ('550e8400-e29b-41d4-a716-446655440004', '550e8400-e29b-41d4-a716-446655440006', '550e8400-e29b-41d4-a716-446655440007');

UPDATE employees SET manager_id = '550e8400-e29b-41d4-a716-446655440003' 
WHERE id IN ('550e8400-e29b-41d4-a716-446655440005', '550e8400-e29b-41d4-a716-446655440008', '550e8400-e29b-41d4-a716-446655440009', '550e8400-e29b-41d4-a716-446655440010');

-- Insert sample projects with geofences
INSERT INTO projects (id, project_code, name, description, geofence) VALUES
-- Downtown Construction Site (rectangular boundary)
('660e8400-e29b-41d4-a716-446655440001', 'PROJ001', 'Downtown Office Complex', 'High-rise office building construction', 
 ST_GeomFromText('POLYGON((-74.0060 40.7128, -74.0050 40.7128, -74.0050 40.7138, -74.0060 40.7138, -74.0060 40.7128))', 4326)),

-- Bridge Construction (irregular polygon)
('660e8400-e29b-41d4-a716-446655440002', 'PROJ002', 'Harbor Bridge Project', 'Suspension bridge construction over harbor', 
 ST_GeomFromText('POLYGON((-74.0100 40.7200, -74.0080 40.7200, -74.0070 40.7210, -74.0090 40.7220, -74.0110 40.7210, -74.0100 40.7200))', 4326)),

-- Residential Development
('660e8400-e29b-41d4-a716-446655440003', 'PROJ003', 'Riverside Residential', 'Multi-family housing development', 
 ST_GeomFromText('POLYGON((-74.0200 40.7300, -74.0180 40.7300, -74.0180 40.7320, -74.0200 40.7320, -74.0200 40.7300))', 4326));

-- Insert sample offices with point geofences
INSERT INTO offices (id, name, address, geofence, radius_meters) VALUES
-- Main Office
('770e8400-e29b-41d4-a716-446655440001', 'Main Office', '123 Business Ave, New York, NY', 
 ST_GeomFromText('POINT(-74.0059 40.7127)', 4326), 50),

-- Site Office 1
('770e8400-e29b-41d4-a716-446655440002', 'Downtown Site Office', '456 Construction St, New York, NY', 
 ST_GeomFromText('POINT(-74.0055 40.7133)', 4326), 75),

-- Site Office 2
('770e8400-e29b-41d4-a716-446655440003', 'Harbor Site Office', '789 Harbor Rd, New York, NY', 
 ST_GeomFromText('POINT(-74.0090 40.7205)', 4326), 100);

-- Insert employee assignments
INSERT INTO assignments (employee_id, project_id, start_date, role) VALUES
-- Project 1 assignments
('550e8400-e29b-41d4-a716-446655440002', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', 'Project Manager'),
('550e8400-e29b-41d4-a716-446655440004', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', 'Site Foreman'),
('550e8400-e29b-41d4-a716-446655440006', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', 'Construction Worker'),
('550e8400-e29b-41d4-a716-446655440007', '660e8400-e29b-41d4-a716-446655440001', '2024-01-01', 'Construction Worker'),

-- Project 2 assignments
('550e8400-e29b-41d4-a716-446655440003', '660e8400-e29b-41d4-a716-446655440002', '2024-01-01', 'Project Manager'),
('550e8400-e29b-41d4-a716-446655440005', '660e8400-e29b-41d4-a716-446655440002', '2024-01-01', 'Site Foreman'),
('550e8400-e29b-41d4-a716-446655440008', '660e8400-e29b-41d4-a716-446655440002', '2024-01-01', 'Construction Worker'),
('550e8400-e29b-41d4-a716-446655440009', '660e8400-e29b-41d4-a716-446655440002', '2024-01-01', 'Construction Worker'),

-- Office assignments (using office_id instead of project_id)
INSERT INTO assignments (employee_id, office_id, start_date, role) VALUES
('550e8400-e29b-41d4-a716-446655440001', '770e8400-e29b-41d4-a716-446655440001', '2024-01-01', 'Administrator'),
('550e8400-e29b-41d4-a716-446655440010', '770e8400-e29b-41d4-a716-446655440001', '2024-01-01', 'Office Assistant');

-- Insert sample attendance records for testing
INSERT INTO attendance_records (employee_id, project_id, timestamp_in, location_in, verification_method, status, face_confidence) VALUES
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
WHERE employee_id = '550e8400-e29b-41d4-a716-446655440006';