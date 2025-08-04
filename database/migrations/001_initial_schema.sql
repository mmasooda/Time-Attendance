-- Initial database schema for geo-attendance system
-- Migration 001: Create core tables with PostGIS support

-- Create roles enum type with proper hierarchy
CREATE TYPE user_role AS ENUM ('system_administrator', 'super_user', 'manager', 'general_user');
CREATE TYPE user_status AS ENUM ('unregistered', 'pending', 'authorized', 'active', 'terminated', 'suspended');
CREATE TYPE attachment_type AS ENUM ('office', 'project');
CREATE TYPE project_status AS ENUM ('active', 'completed', 'suspended');
CREATE TYPE attendance_status AS ENUM ('on_time', 'late', 'early_departure');
CREATE TYPE verification_method AS ENUM ('face_web', 'face_mobile', 'manager_assisted', 'fallback_pin');

-- Users table with proper hierarchy
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_code VARCHAR(50) UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    phone VARCHAR(20), -- Changed from NOT NULL to allow NULL
    status user_status DEFAULT 'active', -- Changed from 'unregistered' to 'active'
    role user_role DEFAULT 'general_user',
    attachment_type attachment_type,
    attachment_id UUID, -- References either office_id or project_id
    profile_picture_url TEXT,
    face_embeddings JSONB, -- Array of 128-D vectors
    face_enrolled BOOLEAN DEFAULT FALSE,
    manager_id UUID REFERENCES users(id),
    password_hash VARCHAR(255),
    secret_code VARCHAR(255), -- For managers and super users
    master_secret_used BOOLEAN DEFAULT FALSE, -- For system admin
    registration_token VARCHAR(255), -- For email verification
    authorized_by UUID REFERENCES users(id),
    authorized_at TIMESTAMP,
    last_login TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    face_images JSONB, -- Additional field for face images storage
    enrollment_date TIMESTAMP DEFAULT NOW(), -- Additional field for enrollment date
    latitude DOUBLE PRECISION, -- Additional field for user location
    longitude DOUBLE PRECISION -- Additional field for user location
);

-- Add constraints for users table
ALTER TABLE users ADD CONSTRAINT valid_email CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$');
ALTER TABLE users ADD CONSTRAINT valid_face_embeddings CHECK (face_embeddings IS NULL OR (jsonb_typeof(face_embeddings) = 'array' AND jsonb_array_length(face_embeddings) > 0));
ALTER TABLE users ADD CONSTRAINT valid_password_hash CHECK (password_hash IS NULL OR length(password_hash) >= 60);
ALTER TABLE users ADD CONSTRAINT users_email_key UNIQUE (email);
ALTER TABLE users ADD CONSTRAINT users_employee_code_key UNIQUE (employee_code);

-- Add foreign key constraints for users table
ALTER TABLE users ADD CONSTRAINT users_authorized_by_fkey FOREIGN KEY (authorized_by) REFERENCES users(id);
ALTER TABLE users ADD CONSTRAINT users_manager_id_fkey FOREIGN KEY (manager_id) REFERENCES users(id);

-- Projects table with geofence
CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_code VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    geofence GEOMETRY(POLYGON, 4326), -- PostGIS polygon
    status project_status DEFAULT 'active',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

-- Offices table with geofence
CREATE TABLE offices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(200) NOT NULL,
    address TEXT,
    geofence GEOMETRY(POINT, 4326), -- PostGIS point
    radius_meters INTEGER DEFAULT 100,
    status project_status DEFAULT 'active',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

-- User assignments (replaces employee assignments)
CREATE TABLE user_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    project_id UUID REFERENCES projects(id),
    office_id UUID REFERENCES offices(id),
    start_date DATE NOT NULL,
    end_date DATE,
    assigned_by UUID REFERENCES users(id),
    created_at TIMESTAMP DEFAULT NOW(),
    CONSTRAINT assignment_location CHECK (
        (project_id IS NOT NULL AND office_id IS NULL) OR
        (project_id IS NULL AND office_id IS NOT NULL)
    )
);

-- Attendance records
CREATE TABLE attendance_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    project_id UUID REFERENCES projects(id),
    office_id UUID REFERENCES offices(id),
    timestamp_in TIMESTAMP NOT NULL,
    timestamp_out TIMESTAMP,
    location_in GEOMETRY(POINT, 4326),
    location_out GEOMETRY(POINT, 4326),
    verification_method verification_method NOT NULL,
    verified_by UUID REFERENCES users(id),
    status attendance_status,
    face_confidence DECIMAL(3,2),
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Refresh tokens for JWT
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Failed login attempts for brute force protection
CREATE TABLE login_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    ip_address INET,
    attempted_at TIMESTAMP DEFAULT NOW(),
    success BOOLEAN DEFAULT FALSE
);

-- Notifications
CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    type VARCHAR(50) NOT NULL,
    read_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Registration requests (for new user workflow)
CREATE TABLE registration_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    phone VARCHAR(20) NOT NULL,
    attachment_type attachment_type NOT NULL,
    attachment_id UUID NOT NULL,
    status user_status DEFAULT 'pending',
    registration_token VARCHAR(255) UNIQUE,
    rejection_reason TEXT,
    processed_by UUID REFERENCES users(id),
    processed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Secret codes for managers
CREATE TABLE secret_codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(255) UNIQUE NOT NULL,
    assigned_to UUID REFERENCES users(id),
    created_by UUID REFERENCES users(id),
    used_at TIMESTAMP,
    expires_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Enrollment sessions (for manager-assisted enrollment)
CREATE TABLE enrollment_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    manager_id UUID REFERENCES users(id),
    session_token VARCHAR(255) UNIQUE,
    status VARCHAR(50) DEFAULT 'pending', -- pending, authorized, completed, expired
    expires_at TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Create indexes for performance
CREATE INDEX idx_users_manager ON users(manager_id);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_code ON users(employee_code);
CREATE INDEX idx_users_status ON users(status);
CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_users_status_role ON users(status, role);
CREATE INDEX idx_users_face_enrolled ON users(face_enrolled);
CREATE INDEX idx_users_enrollment_date ON users(enrollment_date);
CREATE INDEX idx_users_face_embeddings ON users USING GIN(face_embeddings);
CREATE INDEX idx_user_assignments_user ON user_assignments(user_id);
CREATE INDEX idx_user_assignments_dates ON user_assignments(start_date, end_date);
CREATE INDEX idx_attendance_user_date ON attendance_records(user_id, DATE(timestamp_in));
CREATE INDEX idx_attendance_project ON attendance_records(project_id);
CREATE INDEX idx_attendance_office ON attendance_records(office_id);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_login_attempts_email ON login_attempts(email, attempted_at);
CREATE INDEX idx_registration_requests_email ON registration_requests(email);
CREATE INDEX idx_registration_requests_status ON registration_requests(status);
CREATE INDEX idx_secret_codes_assigned ON secret_codes(assigned_to);
CREATE INDEX idx_enrollment_sessions_user ON enrollment_sessions(user_id);
CREATE INDEX idx_enrollment_sessions_manager ON enrollment_sessions(manager_id);

-- Spatial indexes for geofences
CREATE INDEX idx_geofence_projects ON projects USING GIST(geofence);
CREATE INDEX idx_geofence_offices ON offices USING GIST(geofence);
CREATE INDEX idx_attendance_location_in ON attendance_records USING GIST(location_in);
CREATE INDEX idx_attendance_location_out ON attendance_records USING GIST(location_out);

-- Create updated_at trigger function
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Apply updated_at triggers
CREATE TRIGGER update_users_updated_at BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_projects_updated_at BEFORE UPDATE ON projects
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_offices_updated_at BEFORE UPDATE ON offices
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();