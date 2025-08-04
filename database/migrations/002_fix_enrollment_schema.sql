-- Migration 002: Fix enrollment schema issues
-- Addresses critical issues identified in database schema review
-- Required for /employees/enroll endpoint to function properly

BEGIN;

-- Add missing fields for enrollment functionality
ALTER TABLE users ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS face_images JSONB;
ALTER TABLE users ADD COLUMN IF NOT EXISTS enrollment_date TIMESTAMP DEFAULT NOW();

-- Fix existing field constraints to match API requirements
ALTER TABLE users ALTER COLUMN phone DROP NOT NULL;
ALTER TABLE users ALTER COLUMN status SET DEFAULT 'active';

-- Add face embeddings validation constraints
DO $$ 
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'valid_face_embeddings') THEN
    ALTER TABLE users ADD CONSTRAINT valid_face_embeddings 
    CHECK (
      face_embeddings IS NULL OR 
      (jsonb_array_length(face_embeddings) = 5)
    );
  END IF;
END $$;

-- Add performance indexes for enrollment queries
CREATE INDEX IF NOT EXISTS idx_users_face_enrolled ON users(face_enrolled);
CREATE INDEX IF NOT EXISTS idx_users_status_role ON users(status, role);
CREATE INDEX IF NOT EXISTS idx_users_enrollment_date ON users(enrollment_date);

-- Add GIN index for face embeddings search (if needed for similarity searches)
CREATE INDEX IF NOT EXISTS idx_users_face_embeddings ON users USING GIN(face_embeddings);

-- Update existing records to have proper defaults
UPDATE users SET 
  enrollment_date = created_at 
WHERE enrollment_date IS NULL;

UPDATE users SET 
  status = 'active' 
WHERE status = 'unregistered' AND face_enrolled = true;

-- Add email validation constraint
DO $$ 
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'valid_email') THEN
    ALTER TABLE users ADD CONSTRAINT valid_email 
    CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$');
  END IF;
END $$;

-- Add password hash length validation (bcrypt/argon2 hashes are typically 60+ characters)
DO $$ 
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'valid_password_hash') THEN
    ALTER TABLE users ADD CONSTRAINT valid_password_hash 
    CHECK (password_hash IS NULL OR length(password_hash) >= 60);
  END IF;
END $$;

COMMIT;

-- Verification queries to run after migration
-- SELECT column_name, data_type, is_nullable, column_default
-- FROM information_schema.columns 
-- WHERE table_name = 'users' AND column_name IN ('password_hash', 'face_images', 'enrollment_date')
-- ORDER BY column_name;