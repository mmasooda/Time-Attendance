#!/usr/bin/env python3

import cv2
import numpy as np
import face_recognition
import psycopg2
import json
import os
from datetime import datetime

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
        print(f"📊 First 10 values: {face_embedding[:10].tolist()}")
        return face_embedding.tolist()
        
    except Exception as e:
        print(f"❌ Error extracting face embedding: {e}")
        return None

def update_user_with_new_face_embedding(email, face_embedding):
    """Update existing user with new face embedding"""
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
        
        # Update user data
        update_query = """
        UPDATE users 
        SET face_embeddings = %s, face_enrolled = %s, updated_at = %s
        WHERE email = %s
        RETURNING id, first_name, last_name, employee_code;
        """
        
        current_time = datetime.now()
        
        cursor.execute(update_query, (
            face_embedding_json,
            True,  # face_enrolled = true
            current_time,
            email
        ))
        
        result = cursor.fetchone()
        
        if not result:
            print(f"❌ User with email {email} not found!")
            return False
        
        user_id, first_name, last_name, employee_code = result
        
        # Commit transaction
        conn.commit()
        
        print(f"✅ User face embedding updated successfully!")
        print(f"🆔 User ID: {user_id}")
        print(f"👤 Name: {first_name} {last_name}")
        print(f"📧 Email: {email}")
        print(f"🏢 Employee Code: {employee_code}")
        print(f"🎭 Face Embeddings: {len(face_embedding_array)} arrays stored")
        print(f"📊 Each embedding: {len(face_embedding)} dimensions")
        print(f"📊 First 10 values: {face_embedding[:10]}")
        
        return True
        
    except Exception as e:
        print(f"❌ Database error: {e}")
        if 'conn' in locals() and conn:
            conn.rollback()
        return False
    finally:
        if 'cursor' in locals() and cursor:
            cursor.close()
        if 'conn' in locals() and conn:
            conn.close()

def main():
    print("🚀 Processing New Image for Face Embedding...")
    print("=" * 50)
    
    # Image path
    image_path = "user_face.jpg"
    
    print(f"📸 Processing new image: {image_path}")
    
    # Check if image exists
    if not os.path.exists(image_path):
        print(f"❌ Image file not found: {image_path}")
        return
    
    # Extract face embedding
    print("\n🔍 Extracting face embedding from new image...")
    face_embedding = extract_face_embedding(image_path)
    
    if face_embedding is None:
        print("❌ Failed to extract face embedding from new image.")
        return
    
    # Update user in database
    print("\n💾 Updating user with new face embedding...")
    success = update_user_with_new_face_embedding('aaaa@gmail.com', face_embedding)
    
    if success:
        print("\n🎉 New face embedding updated successfully!")
        print("=" * 50)
        print("💡 Your new face data is now stored in the database.")
        print("   Face verification will use this updated face data!")
        print("=" * 50)
    else:
        print("\n❌ Failed to update face embedding!")

if __name__ == "__main__":
    main() 