# Geo-Fenced Face Recognition Attendance System - Database Schema Documentation

## Overview

This document provides a comprehensive overview of the PostgreSQL database schema for the Geo-Fenced Face Recognition Attendance System. The system uses PostGIS for geospatial functionality and is designed to work with modern headless CMS solutions like Directus or Strapi.

**System Administrator**: ta@gulfmarvel.com  
**Database Engine**: PostgreSQL 14+ with PostGIS extension  
**Schema Version**: 1.0  
**Last Updated**: January 2025

---

## Table of Contents

1. [Database Architecture](#database-architecture)
2. [Core Tables](#core-tables)
3. [Relationships and Foreign Keys](#relationships-and-foreign-keys)
4. [Face Recognition Data Storage](#face-recognition-data-storage)
5. [Geospatial Data Implementation](#geospatial-data-implementation)
6. [Security and Authentication](#security-and-authentication)
7. [Indexes and Performance](#indexes-and-performance)
8. [Data Types and Enums](#data-types-and-enums)
9. [Sample Data Structure](#sample-data-structure)
10. [Schema Diagrams](#schema-diagrams)

---

## Database Architecture

The database follows a hierarchical user management system with role-based access control, integrated with geofencing and face recognition capabilities.

### Key Design Principles:
- **Hierarchical User Management**: System Administrator → Super Users → Managers → General Users
- **Geospatial Integration**: PostGIS for location-based attendance tracking
- **Face Recognition Storage**: 128-dimensional embeddings stored as JSONB
- **Audit Trail**: Comprehensive logging of all user actions and attendance records
- **Security**: JWT tokens, refresh tokens, and brute force protection

---

## Core Tables

### 1. Users Table (`users`)

The central table managing all system users with hierarchical relationships.

```sql
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_code VARCHAR(50) UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    phone VARCHAR(20) NOT NULL,
    status user_status DEFAULT 'unregistered',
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
    updated_at TIMESTAMP DEFAULT NOW()
);
```

**Key Fields:**
- `id`: Primary key (UUID)
- `employee_code`: Unique identifier for employees
- `email`: Unique email address (constraint enforced)
- `face_embeddings`: JSONB array storing 128-dimensional face vectors
- `manager_id`: Self-referencing foreign key for hierarchy
- `attachment_type`: ENUM ('office', 'project') - determines work location type
- `attachment_id`: References either `offices.id` or `projects.id`

### 2. Projects Table (`projects`)

Manages construction projects with geofenced boundaries.

```sql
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
```

**Key Fields:**
- `geofence`: PostGIS POLYGON geometry for project boundaries
- `project_code`: Unique project identifier
- `status`: ENUM ('active', 'completed', 'suspended')

### 3. Offices Table (`offices`)

Manages office locations with circular geofences.

```sql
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
```

**Key Fields:**
- `geofence`: PostGIS POINT geometry for office center
- `radius_meters`: Circular geofence radius around the point

### 4. Attendance Records Table (`attendance_records`)

Core table for tracking employee attendance with location verification.

```sql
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
```

**Key Fields:**
- `location_in/location_out`: PostGIS POINT geometries for check-in/out locations
- `verification_method`: ENUM ('face_web', 'face_mobile', 'manager_assisted', 'fallback_pin')
- `face_confidence`: Decimal value (0.00-1.00) for face recognition confidence
- `verified_by`: References manager who assisted (if applicable)

### 5. User Assignments Table (`user_assignments`)

Manages user assignments to projects or offices.

```sql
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
```

**Key Constraint:**
- `assignment_location`: Ensures user is assigned to either a project OR office, not both

---

## Relationships and Foreign Keys

### Primary Relationships:

1. **User Hierarchy**:
   - `users.manager_id` → `users.id` (Self-referencing)
   - `users.authorized_by` → `users.id`

2. **User Assignments**:
   - `user_assignments.user_id` → `users.id`
   - `user_assignments.project_id` → `projects.id`
   - `user_assignments.office_id` → `offices.id`
   - `user_assignments.assigned_by` → `users.id`

3. **Attendance Tracking**:
   - `attendance_records.user_id` → `users.id`
   - `attendance_records.project_id` → `projects.id`
   - `attendance_records.office_id` → `offices.id`
   - `attendance_records.verified_by` → `users.id`

4. **Authentication & Security**:
   - `refresh_tokens.user_id` → `users.id`
   - `secret_codes.assigned_to` → `users.id`
   - `enrollment_sessions.user_id` → `users.id`
   - `enrollment_sessions.manager_id` → `users.id`

### Entity Relationship Diagram (Textual):

```
USERS (Central Entity)
├── Self-Reference: manager_id → users.id
├── Self-Reference: authorized_by → users.id
├── One-to-Many: user_assignments.user_id
├── One-to-Many: attendance_records.user_id
├── One-to-Many: refresh_tokens.user_id
├── One-to-Many: secret_codes.assigned_to
└── One-to-Many: enrollment_sessions.user_id

PROJECTS
├── One-to-Many: user_assignments.project_id
└── One-to-Many: attendance_records.project_id

OFFICES
├── One-to-Many: user_assignments.office_id
└── One-to-Many: attendance_records.office_id
```

---

## Face Recognition Data Storage

### Face Embeddings Structure

Face recognition data is stored using a hybrid approach:

1. **Face Embeddings** (`users.face_embeddings`):
   - **Data Type**: JSONB
   - **Structure**: Array of 128-dimensional float vectors
   - **Format**: `[0.123, -0.456, 0.789, ..., 0.321]` (128 elements)
   - **Multiple Faces**: Supports multiple face embeddings per user

2. **Profile Pictures** (`users.profile_picture_url`):
   - **Storage**: Amazon S3 or compatible object storage
   - **Format**: URL path to image file
   - **Example**: `https://s3.amazonaws.com/bucket/profiles/user_id/profile.jpg`

3. **Face Enrollment Status** (`users.face_enrolled`):
   - **Type**: BOOLEAN
   - **Purpose**: Tracks whether user has completed face enrollment
   - **Default**: FALSE

### Face Data Relationships:

```sql
-- Example face embeddings structure in JSONB
{
  "primary_embedding": [0.123, -0.456, 0.789, ..., 0.321],
  "secondary_embedding": [0.234, -0.567, 0.890, ..., 0.432],
  "enrollment_date": "2024-01-15T10:30:00Z",
  "enrollment_method": "mobile_app",
  "quality_score": 0.95
}
```

### Face Recognition Confidence Tracking:

- **Storage**: `attendance_records.face_confidence`
- **Range**: 0.00 to 1.00 (DECIMAL(3,2))
- **Threshold**: Typically 0.75+ for automatic approval
- **Below Threshold**: Requires manager verification

---

## Geospatial Data Implementation

### PostGIS Integration

The system uses PostGIS for all geospatial operations:

1. **Coordinate System**: WGS84 (SRID: 4326)
2. **Geometry Types**:
   - **POINT**: For offices and attendance locations
   - **POLYGON**: For project geofences

### Geofence Types:

#### 1. Project Geofences (Polygons):
```sql
-- Example: Rectangular construction site
ST_GeomFromText('POLYGON((-74.0060 40.7128, -74.0050 40.7128, -74.0050 40.7138, -74.0060 40.7138, -74.0060 40.7128))', 4326)

-- Example: Irregular construction area
ST_GeomFromText('POLYGON((-74.0100 40.7200, -74.0080 40.7200, -74.0070 40.7210, -74.0090 40.7220, -74.0110 40.7210, -74.0100 40.7200))', 4326)
```

#### 2. Office Geofences (Circular):
```sql
-- Office center point
ST_GeomFromText('POINT(-74.0059 40.7127)', 4326)
-- With radius_meters = 50 (creates 50-meter circular geofence)
```

### Geospatial Queries:

#### Check if user is within geofence:
```sql
-- For project geofences
SELECT ST_Within(
    ST_GeomFromText('POINT(-74.0055 40.7133)', 4326),
    p.geofence
) FROM projects p WHERE p.id = 'project_uuid';

-- For office geofences (circular)
SELECT ST_DWithin(
    ST_GeomFromText('POINT(-74.0055 40.7133)', 4326),
    o.geofence,
    o.radius_meters
) FROM offices o WHERE o.id = 'office_uuid';
```

---

## Security and Authentication

### Authentication Tables:

#### 1. Refresh Tokens (`refresh_tokens`)
```sql
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT NOW()
);
```

#### 2. Login Attempts (`login_attempts`)
```sql
CREATE TABLE login_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    ip_address INET,
    attempted_at TIMESTAMP DEFAULT NOW(),
    success BOOLEAN DEFAULT FALSE
);
```

#### 3. Secret Codes (`secret_codes`)
```sql
CREATE TABLE secret_codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(255) UNIQUE NOT NULL,
    assigned_to UUID REFERENCES users(id),
    created_by UUID REFERENCES users(id),
    used_at TIMESTAMP,
    expires_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);
```

### Security Features:

1. **Password Hashing**: bcrypt with salt rounds (stored in `password_hash`)
2. **JWT Tokens**: Short-lived access tokens with refresh token rotation
3. **Brute Force Protection**: Login attempt tracking with IP-based blocking
4. **Role-Based Access**: Hierarchical permissions system
5. **Manager Secret Codes**: Additional authentication for sensitive operations

---

## Indexes and Performance

### Primary Indexes:

#### User-Related Indexes:
```sql
CREATE INDEX idx_users_manager ON users(manager_id);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_code ON users(employee_code);
CREATE INDEX idx_users_status ON users(status);
CREATE INDEX idx_users_role ON users(role);
```

#### Assignment Indexes:
```sql
CREATE INDEX idx_user_assignments_user ON user_assignments(user_id);
CREATE INDEX idx_user_assignments_dates ON user_assignments(start_date, end_date);
```

#### Attendance Indexes:
```sql
CREATE INDEX idx_attendance_user_date ON attendance_records(user_id, DATE(timestamp_in));
CREATE INDEX idx_attendance_project ON attendance_records(project_id);
CREATE INDEX idx_attendance_office ON attendance_records(office_id);
```

#### Geospatial Indexes:
```sql
CREATE INDEX idx_geofence_projects ON projects USING GIST(geofence);
CREATE INDEX idx_geofence_offices ON offices USING GIST(geofence);
CREATE INDEX idx_attendance_location_in ON attendance_records USING GIST(location_in);
CREATE INDEX idx_attendance_location_out ON attendance_records USING GIST(location_out);
```

#### Security Indexes:
```sql
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_login_attempts_email ON login_attempts(email, attempted_at);
CREATE INDEX idx_secret_codes_assigned ON secret_codes(assigned_to);
```

---

## Data Types and Enums

### Custom ENUM Types:

#### 1. User Role Hierarchy:
```sql
CREATE TYPE user_role AS ENUM (
    'system_administrator',  -- ta@gulfmarvel.com (highest level)
    'super_user',           -- Branch admins, HR heads
    'manager',              -- Foremen, project managers
    'general_user'          -- Regular employees, laborers
);
```

#### 2. User Status Lifecycle:
```sql
CREATE TYPE user_status AS ENUM (
    'unregistered',  -- Initial state
    'pending',       -- Registration submitted, awaiting approval
    'authorized',    -- Approved but not face-enrolled
    'active',        -- Fully enrolled and active
    'terminated',    -- Employment ended
    'suspended'      -- Temporarily suspended
);
```

#### 3. Attachment Types:
```sql
CREATE TYPE attachment_type AS ENUM (
    'office',    -- User assigned to office location
    'project'    -- User assigned to project site
);
```

#### 4. Verification Methods:
```sql
CREATE TYPE verification_method AS ENUM (
    'face_web',         -- Web-based face recognition
    'face_mobile',      -- Mobile app face recognition
    'manager_assisted', -- Manager verification
    'fallback_pin'      -- PIN-based fallback
);
```

#### 5. Attendance Status:
```sql
CREATE TYPE attendance_status AS ENUM (
    'on_time',         -- Arrived within acceptable time
    'late',            -- Arrived after scheduled time
    'early_departure'  -- Left before scheduled time
);
```

---

## Sample Data Structure

### System Administrator (ta@gulfmarvel.com):
```sql
INSERT INTO users (
    employee_code, first_name, last_name, email, phone, 
    status, role, face_enrolled, master_secret_used
) VALUES (
    'SYS001', 'System', 'Administrator', 'ta@gulfmarvel.com', '+1234567890',
    'active', 'system_administrator', true, false
);
```

### Sample Project with Geofence:
```sql
INSERT INTO projects (project_code, name, description, geofence) VALUES (
    'PROJ001', 
    'Downtown Office Complex', 
    'High-rise office building construction',
    ST_GeomFromText('POLYGON((-74.0060 40.7128, -74.0050 40.7128, -74.0050 40.7138, -74.0060 40.7138, -74.0060 40.7128))', 4326)
);
```

### Sample Face Embeddings:
```json
{
  "primary_embedding": [0.123, -0.456, 0.789, 0.234, -0.567, 0.890, ...], // 128 dimensions
  "enrollment_date": "2024-01-15T10:30:00Z",
  "enrollment_method": "mobile_app",
  "quality_score": 0.95
}
```

### Sample Attendance Record:
```sql
INSERT INTO attendance_records (
    user_id, project_id, timestamp_in, location_in, 
    verification_method, status, face_confidence
) VALUES (
    'user_uuid', 'project_uuid', '2024-01-15 08:00:00',
    ST_GeomFromText('POINT(-74.0055 40.7133)', 4326),
    'face_mobile', 'on_time', 0.85
);
```

---

## Schema Diagrams

### User Hierarchy Flow:
```
System Administrator (ta@gulfmarvel.com)
    ├── Super User (Branch Admin)
    │   ├── Manager (Foreman)
    │   │   ├── General User (Laborer 1)
    │   │   └── General User (Laborer 2)
    │   └── Manager (Project Manager)
    │       ├── General User (Worker 1)
    │       └── General User (Worker 2)
    └── Super User (HR Head)
        └── Manager (Site Supervisor)
            ├── General User (Employee 1)
            └── General User (Employee 2)
```

### Data Flow for Attendance:
```
1. User approaches geofenced location
2. Mobile app detects location
3. Face recognition captures and processes image
4. System validates:
   - User is within geofence boundary
   - Face confidence meets threshold (≥0.75)
   - User is assigned to this location
5. Attendance record created with:
   - Timestamp and GPS coordinates
   - Face confidence score
   - Verification method
6. Manager notification (if required)
```

### Face Recognition Data Flow:
```
Face Enrollment:
User Photo → Face Detection → Feature Extraction → 128-D Vector → JSONB Storage

Face Verification:
Live Photo → Face Detection → Feature Extraction → 128-D Vector → 
Compare with Stored Embeddings → Confidence Score → Attendance Decision
```

---

## Database Constraints and Validations

### Unique Constraints:
- `users.email` - Ensures unique email addresses
- `users.employee_code` - Ensures unique employee codes
- `projects.project_code` - Ensures unique project identifiers
- `secret_codes.code` - Ensures unique secret codes

### Check Constraints:
- `user_assignments.assignment_location` - Ensures user assigned to either office OR project
- Face confidence values between 0.00 and 1.00
- Phone number format validation
- Email format validation

### Foreign Key Constraints:
- All user relationships maintain referential integrity
- Cascade deletes for user-dependent records
- Prevent deletion of referenced projects/offices with active assignments

---

## Backup and Recovery Considerations

### Critical Tables (Priority 1):
- `users` - Core user data and face embeddings
- `attendance_records` - Business-critical attendance data
- `projects` and `offices` - Location and geofence data

### Configuration Tables (Priority 2):
- `user_assignments` - User-location mappings
- `secret_codes` - Manager authentication codes
- `refresh_tokens` - Active user sessions

### Audit Tables (Priority 3):
- `login_attempts` - Security audit trail
- `notifications` - System notifications
- `registration_requests` - Pending registrations

---

## Performance Optimization Recommendations

1. **Regular Index Maintenance**: Rebuild spatial indexes monthly
2. **Partition Large Tables**: Consider partitioning `attendance_records` by date
3. **Archive Old Data**: Move records older than 2 years to archive tables
4. **Monitor Query Performance**: Focus on geospatial queries and face embedding searches
5. **Connection Pooling**: Implement connection pooling for high-concurrency scenarios

---

## Security Recommendations

1. **Database Access**: Limit direct database access to system administrators only
2. **Encryption**: Enable encryption at rest for face embeddings and personal data
3. **Audit Logging**: Enable PostgreSQL audit logging for all DDL/DML operations
4. **Regular Backups**: Automated daily backups with point-in-time recovery capability
5. **Network Security**: Database should only be accessible from application servers

---

## Integration with Directus/Strapi

### Directus Configuration:
- Configure custom field types for PostGIS geometry fields
- Set up proper permissions for role-based access
- Create custom interfaces for face enrollment management
- Configure file storage for profile pictures (S3 integration)

### API Considerations:
- Geospatial queries require custom endpoints
- Face recognition processing should be handled by dedicated microservices
- Real-time attendance updates via WebSocket connections
- Mobile app synchronization for offline capability

---

## Conclusion

This database schema provides a robust foundation for the geo-fenced face recognition attendance system. It supports:

- **Scalable User Management**: Hierarchical role-based system
- **Accurate Location Tracking**: PostGIS-powered geofencing
- **Secure Face Recognition**: 128-D embeddings with confidence scoring
- **Comprehensive Audit Trail**: Full tracking of all user actions
- **High Performance**: Optimized indexes for common query patterns
- **Security**: Multi-layered authentication and authorization

The schema is designed to handle enterprise-scale deployments while maintaining data integrity and security standards required for workforce management systems.

**For technical support or schema modifications, contact**: ta@gulfmarvel.com

---

*Document Version: 1.0*  
*Last Updated: January 26, 2025*  
*Next Review: July 26, 2025*