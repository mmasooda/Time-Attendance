#!/usr/bin/env python3

import cv2
import numpy as np
import face_recognition
import psycopg2
import json
import os
from datetime import datetime
from PIL import Image, ImageEnhance

def enhance_image(image_path):
    """Enhance image for better face detection"""
    try:
        # Load image with PIL for enhancement
        pil_image = Image.open(image_path)
        
        # Convert to RGB if needed
        if pil_image.mode != 'RGB':
            pil_image = pil_image.convert('RGB')
        
        # Enhance brightness and contrast
        enhancer = ImageEnhance.Brightness(pil_image)
        pil_image = enhancer.enhance(1.2)  # Increase brightness by 20%
        
        enhancer = ImageEnhance.Contrast(pil_image)
        pil_image = enhancer.enhance(1.3)  # Increase contrast by 30%
        
        enhancer = ImageEnhance.Sharpness(pil_image)
        pil_image = enhancer.enhance(1.5)  # Increase sharpness by 50%
        
        # Convert back to numpy array
        enhanced_image = np.array(pil_image)
        
        print("✅ Image enhanced for better face detection")
        return enhanced_image
        
    except Exception as e:
        print(f"❌ Error enhancing image: {e}")
        return None

def extract_best_face_embedding(image_path):
    """Extract the best face embedding using multiple methods"""
    try:
        print("🔍 Loading and enhancing image...")
        
        # Method 1: Enhanced image with face_recognition
        enhanced_image = enhance_image(image_path)
        if enhanced_image is not None:
            print("📊 Method 1: Using enhanced image with face_recognition...")
            
            # Try HOG model first (faster)
            face_locations_hog = face_recognition.face_locations(enhanced_image, model="hog")
            print(f"   HOG detected: {len(face_locations_hog)} faces")
            
            if face_locations_hog:
                face_encodings_hog = face_recognition.face_encodings(enhanced_image, face_locations_hog)
                if face_encodings_hog:
                    print(f"   ✅ HOG encoding successful: {len(face_encodings_hog[0])} dimensions")
                    return face_encodings_hog[0].tolist()
            
            # Try CNN model (more accurate)
            face_locations_cnn = face_recognition.face_locations(enhanced_image, model="cnn")
            print(f"   CNN detected: {len(face_locations_cnn)} faces")
            
            if face_locations_cnn:
                face_encodings_cnn = face_recognition.face_encodings(enhanced_image, face_locations_cnn)
                if face_encodings_cnn:
                    print(f"   ✅ CNN encoding successful: {len(face_encodings_cnn[0])} dimensions")
                    return face_encodings_cnn[0].tolist()
        
        # Method 2: Original image with face_recognition
        print("📊 Method 2: Using original image with face_recognition...")
        original_image = face_recognition.load_image_file(image_path)
        
        # Try HOG model
        face_locations_hog = face_recognition.face_locations(original_image, model="hog")
        print(f"   HOG detected: {len(face_locations_hog)} faces")
        
        if face_locations_hog:
            face_encodings_hog = face_recognition.face_encodings(original_image, face_locations_hog)
            if face_encodings_hog:
                print(f"   ✅ HOG encoding successful: {len(face_encodings_hog[0])} dimensions")
                return face_encodings_hog[0].tolist()
        
        # Try CNN model
        face_locations_cnn = face_recognition.face_locations(original_image, model="cnn")
        print(f"   CNN detected: {len(face_locations_cnn)} faces")
        
        if face_locations_cnn:
            face_encodings_cnn = face_recognition.face_encodings(original_image, face_locations_cnn)
            if face_encodings_cnn:
                print(f"   ✅ CNN encoding successful: {len(face_encodings_cnn[0])} dimensions")
                return face_encodings_cnn[0].tolist()
        
        # Method 3: OpenCV face detection + face_recognition
        print("📊 Method 3: Using OpenCV + face_recognition...")
        opencv_image = cv2.imread(image_path)
        if opencv_image is not None:
            # Convert BGR to RGB
            opencv_image_rgb = cv2.cvtColor(opencv_image, cv2.COLOR_BGR2RGB)
            
            # Load OpenCV face cascade
            face_cascade = cv2.CascadeClassifier(cv2.data.haarcascades + 'haarcascade_frontalface_default.xml')
            
            # Detect faces with OpenCV
            gray = cv2.cvtColor(opencv_image, cv2.COLOR_BGR2GRAY)
            opencv_faces = face_cascade.detectMultiScale(gray, 1.1, 4)
            
            print(f"   OpenCV detected: {len(opencv_faces)} faces")
            
            if len(opencv_faces) > 0:
                # Use face_recognition on OpenCV detected region
                face_locations = face_recognition.face_locations(opencv_image_rgb)
                if face_locations:
                    face_encodings = face_recognition.face_encodings(opencv_image_rgb, face_locations)
                    if face_encodings:
                        print(f"   ✅ OpenCV + face_recognition successful: {len(face_encodings[0])} dimensions")
                        return face_encodings[0].tolist()
        
        print("❌ No face embedding could be extracted with any method")
        return None
        
    except Exception as e:
        print(f"❌ Error extracting face embedding: {e}")
        return None

def update_user_with_enhanced_face_embedding(email, face_embedding):
    """Update existing user with enhanced face embedding"""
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
    print("🚀 Enhanced Face Detection and Embedding Extraction...")
    print("=" * 60)
    
    # Image path
    image_path = "user_face.jpg"
    
    print(f"📸 Processing image: {image_path}")
    
    # Check if image exists
    if not os.path.exists(image_path):
        print(f"❌ Image file not found: {image_path}")
        return
    
    # Extract best face embedding using multiple methods
    print("\n🔍 Extracting face embedding with enhanced methods...")
    face_embedding = extract_best_face_embedding(image_path)
    
    if face_embedding is None:
        print("❌ Failed to extract face embedding with all methods.")
        print("💡 Try with a different image or better lighting conditions.")
        return
    
    # Update user in database
    print("\n💾 Updating user in database...")
    success = update_user_with_enhanced_face_embedding('aaaa@gmail.com', face_embedding)
    
    if success:
        print("\n🎉 Enhanced face embedding updated successfully!")
        print("=" * 60)
        print("💡 Your face data is now optimized for better recognition.")
        print("   Face verification should work with higher accuracy!")
        print("=" * 60)
    else:
        print("\n❌ Failed to update face embedding!")

if __name__ == "__main__":
    main() 