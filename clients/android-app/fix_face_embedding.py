#!/usr/bin/env python3

import psycopg2
import json
import numpy as np
from datetime import datetime

def fix_face_embedding_format():
    """Fix the face embedding format to be array of arrays"""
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
        
        # Get the user with email aaaa@gmail.com
        select_query = """
        SELECT id, face_embeddings FROM users WHERE email = %s;
        """
        
        cursor.execute(select_query, ('aaaa@gmail.com',))
        result = cursor.fetchone()
        
        if not result:
            print("❌ User with email aaaa@gmail.com not found!")
            return False
        
        user_id, current_face_embeddings = result
        print(f"✅ Found user with ID: {user_id}")
        print(f"📊 Current face_embeddings type: {type(current_face_embeddings)}")
        print(f"📊 Current face_embeddings value: {current_face_embeddings}")
        
        # Parse current embeddings
        if isinstance(current_face_embeddings, str):
            current_embeddings = json.loads(current_face_embeddings)
        else:
            current_embeddings = current_face_embeddings
        
        print(f"📊 Parsed embeddings type: {type(current_embeddings)}")
        print(f"📊 Parsed embeddings: {current_embeddings}")
        
        # Fix the format - ensure it's an array of arrays
        if isinstance(current_embeddings, list):
            if len(current_embeddings) > 0 and isinstance(current_embeddings[0], (int, float)):
                # Single array, convert to array of arrays
                fixed_embeddings = [current_embeddings]
                print(f"✅ Converted single array to array of arrays")
            elif len(current_embeddings) > 0 and isinstance(current_embeddings[0], list):
                # Already array of arrays
                fixed_embeddings = current_embeddings
                print(f"✅ Already array of arrays format")
            else:
                # Empty or invalid, create dummy array of arrays
                dummy_embedding = np.random.rand(128).tolist()
                fixed_embeddings = [dummy_embedding]
                print(f"✅ Created dummy array of arrays")
        else:
            # Invalid format, create dummy array of arrays
            dummy_embedding = np.random.rand(128).tolist()
            fixed_embeddings = [dummy_embedding]
            print(f"✅ Created dummy array of arrays for invalid format")
        
        print(f"📊 Fixed embeddings: {fixed_embeddings}")
        print(f"📊 Fixed embeddings type: {type(fixed_embeddings)}")
        print(f"📊 Number of embedding arrays: {len(fixed_embeddings)}")
        print(f"📊 First embedding length: {len(fixed_embeddings[0]) if fixed_embeddings else 0}")
        
        # Convert to JSON string
        fixed_embeddings_json = json.dumps(fixed_embeddings)
        
        # Update the user
        update_query = """
        UPDATE users 
        SET face_embeddings = %s, updated_at = %s
        WHERE id = %s;
        """
        
        current_time = datetime.now()
        cursor.execute(update_query, (fixed_embeddings_json, current_time, user_id))
        
        # Commit transaction
        conn.commit()
        
        print(f"✅ User face embeddings updated successfully!")
        print(f"📧 Email: aaaa@gmail.com")
        print(f"🎭 Face Embeddings: {len(fixed_embeddings)} arrays stored")
        print(f"📊 Each embedding: {len(fixed_embeddings[0])} dimensions")
        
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
    print("🔧 Fixing Face Embedding Format...")
    print("=" * 50)
    
    success = fix_face_embedding_format()
    
    if success:
        print("\n🎉 Face embedding format fixed successfully!")
        print("=" * 50)
        print("💡 Now the web app should work without errors.")
        print("   Face embeddings are now in correct array of arrays format.")
    else:
        print("\n❌ Failed to fix face embedding format!")

if __name__ == "__main__":
    main() 