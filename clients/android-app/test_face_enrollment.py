#!/usr/bin/env python3

import psycopg2
import json
import numpy as np
from datetime import datetime
import bcrypt

def create_dummy_face_embedding():
    """Create a dummy face embedding for testing"""
    # Create a 128-dimensional face embedding (similar to face_recognition output)
    dummy_embedding = np.random.rand(128).tolist()
    return dummy_embedding

def store_user_in_database(user_data, face_embedding):
    """Store user data and face embedding in PostgreSQL database"""
    try:
        # Database connection parameters
        db_params = {
            'host': 'localhost',
            'port': 5432,
            'database': 'geo_attendance',
            'user': 'postgres',
            'password': 'postgres'
        }
        
        # Connect to database
        conn = psycopg2.connect(**db_params)
        cursor = conn.cursor()
        
        # Convert face embedding to JSON string
        face_embedding_json = json.dumps(face_embedding)
        
        # Insert user data
        insert_query = """
        INSERT INTO users (
            first_name, last_name, email, phone, password_hash, employee_code, 
            role, attachment_type, face_embeddings, face_enrolled, created_at, updated_at
        ) VALUES (
            %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s
        ) RETURNING id;
        """
        
        current_time = datetime.now()
        
        # Hash the password
        password_hash = bcrypt.hashpw(user_data['password'].encode('utf-8'), bcrypt.gensalt()).decode('utf-8')
        
        cursor.execute(insert_query, (
            user_data['first_name'],
            user_data['last_name'], 
            user_data['email'],
            user_data['phone'],
            password_hash,  # Properly hashed password
            user_data['employee_code'],
            user_data['role'],
            user_data['attachment_type'],
            face_embedding_json,
            True,  # face_enrolled = true
            current_time,
            current_time
        ))
        
        user_id = cursor.fetchone()[0]
        
        # Commit transaction
        conn.commit()
        
        print(f"✅ User successfully stored in database with ID: {user_id}")
        print(f"📧 Email: {user_data['email']}")
        print(f"🔑 Password: {user_data['password']}")
        print(f"👤 Name: {user_data['first_name']} {user_data['last_name']}")
        print(f"📱 Phone: {user_data['phone']}")
        print(f"🏢 Employee Code: {user_data['employee_code']}")
        print(f"🎭 Face Embedding: {len(face_embedding)} dimensions stored")
        
        return user_id
        
    except Exception as e:
        print(f"❌ Database error: {e}")
        if 'conn' in locals() and conn:
            conn.rollback()
        return None
    finally:
        if 'cursor' in locals() and cursor:
            cursor.close()
        if 'conn' in locals() and conn:
            conn.close()

def main():
    print("🚀 Starting Test Face Enrollment Process...")
    print("=" * 50)
    
    # Generate unique employee code
    timestamp = datetime.now().strftime("%Y%m%d%H%M%S")
    
    # User data
    user_data = {
        'first_name': 'Aamir',
        'last_name': 'Khan', 
        'email': 'aaaa@gmail.com',
        'phone': '+92-300-1234567',
        'password': 'Aamir123',
        'employee_code': f'EMP{timestamp}',
        'role': 'general_user',
        'attachment_type': 'office'
    }
    
    # Create dummy face embedding
    print("🔍 Creating dummy face embedding...")
    face_embedding = create_dummy_face_embedding()
    print(f"✅ Created dummy face embedding with {len(face_embedding)} dimensions")
    
    # Store in database
    print("\n💾 Storing user data in database...")
    user_id = store_user_in_database(user_data, face_embedding)
    
    if user_id:
        print("\n🎉 Test face enrollment completed successfully!")
        print("=" * 50)
        print("📋 Login Details:")
        print(f"   Email: {user_data['email']}")
        print(f"   Password: {user_data['password']}")
        print("=" * 50)
        print("\n💡 Note: This is a test with dummy face embedding.")
        print("   For real face recognition, use the actual photo processing script.")
    else:
        print("\n❌ Test face enrollment failed!")

if __name__ == "__main__":
    main() 