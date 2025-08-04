#!/usr/bin/env python3

import cv2
import numpy as np
import face_recognition
import psycopg2
import base64
import os
from datetime import datetime
import json
import bcrypt

def extract_face_embedding(image_path):
    """Extract face embedding from image using face_recognition library"""
    try:
        # Load image
        image = face_recognition.load_image_file(image_path)
        
        # Find face locations
        face_locations = face_recognition.face_locations(image)
        
        if not face_locations:
            print("❌ No face detected in the image!")
            return None
        
        print(f"✅ Found {len(face_locations)} face(s) in the image")
        
        # Extract face encodings
        face_encodings = face_recognition.face_encodings(image, face_locations)
        
        if not face_encodings:
            print("❌ Could not extract face encoding!")
            return None
        
        # Get the first (most prominent) face encoding
        face_embedding = face_encodings[0]
        
        print(f"✅ Successfully extracted face embedding with {len(face_embedding)} dimensions")
        return face_embedding.tolist()
        
    except Exception as e:
        print(f"❌ Error extracting face embedding: {e}")
        return None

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
        
        # Convert face embedding to array of arrays format for web app compatibility
        face_embedding_array = [face_embedding]  # Wrap in array for array of arrays format
        face_embedding_json = json.dumps(face_embedding_array)
        
        # Hash the password
        password_hash = bcrypt.hashpw(user_data['password'].encode('utf-8'), bcrypt.gensalt()).decode('utf-8')
        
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
        
        cursor.execute(insert_query, (
            user_data['first_name'],
            user_data['last_name'], 
            user_data['email'],
            user_data['phone'],
            password_hash,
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
        if conn:
            conn.rollback()
        return None
    finally:
        if cursor:
            cursor.close()
        if conn:
            conn.close()

def main():
    print("🚀 Starting Face Enrollment Process...")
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
    
    # Image path - assuming the image is in the current directory
    image_path = "user_face.jpg"  # You'll need to save your image with this name
    
    print(f"📸 Processing image: {image_path}")
    
    # Check if image exists
    if not os.path.exists(image_path):
        print(f"❌ Image file not found: {image_path}")
        print("💡 Please save your image as 'user_face.jpg' in the current directory")
        return
    
    # Extract face embedding
    print("\n🔍 Extracting face embedding...")
    face_embedding = extract_face_embedding(image_path)
    
    if face_embedding is None:
        print("❌ Failed to extract face embedding. Please try with a different image.")
        return
    
    # Store in database
    print("\n💾 Storing user data in database...")
    user_id = store_user_in_database(user_data, face_embedding)
    
    if user_id:
        print("\n🎉 Face enrollment completed successfully!")
        print("=" * 50)
        print("📋 Login Details:")
        print(f"   Email: {user_data['email']}")
        print(f"   Password: {user_data['password']}")
        print("=" * 50)
    else:
        print("\n❌ Face enrollment failed!")

if __name__ == "__main__":
    main() 