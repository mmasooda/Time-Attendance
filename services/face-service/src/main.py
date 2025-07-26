from fastapi import FastAPI, File, UploadFile, HTTPException, Depends
from fastapi.middleware.cors import CORSMiddleware
import face_recognition
import numpy as np
import cv2
from PIL import Image
import io
import json
import os
from typing import List, Optional
import logging

# Configure logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = FastAPI(title="Face Recognition Service", version="1.0.0")

# CORS middleware
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Face recognition configuration
FACE_RECOGNITION_THRESHOLD = float(os.getenv('FACE_RECOGNITION_THRESHOLD', 0.6))
MAX_FACE_EMBEDDINGS_PER_USER = int(os.getenv('MAX_FACE_EMBEDDINGS_PER_USER', 5))

class FaceService:
    def __init__(self):
        self.threshold = FACE_RECOGNITION_THRESHOLD
    
    def preprocess_image(self, image_bytes: bytes) -> np.ndarray:
        """Preprocess image for face recognition"""
        try:
            # Convert bytes to PIL Image
            image = Image.open(io.BytesIO(image_bytes))
            
            # Convert to RGB if needed
            if image.mode != 'RGB':
                image = image.convert('RGB')
            
            # Convert to numpy array
            image_array = np.array(image)
            
            # Apply histogram equalization for better lighting
            lab = cv2.cvtColor(image_array, cv2.COLOR_RGB2LAB)
            lab[:,:,0] = cv2.equalizeHist(lab[:,:,0])
            image_array = cv2.cvtColor(lab, cv2.COLOR_LAB2RGB)
            
            return image_array
        except Exception as e:
            logger.error(f"Error preprocessing image: {str(e)}")
            raise HTTPException(status_code=400, detail="Invalid image format")
    
    def detect_faces(self, image_array: np.ndarray) -> List[dict]:
        """Detect faces in image and return locations"""
        try:
            face_locations = face_recognition.face_locations(image_array, model="hog")
            
            faces = []
            for i, (top, right, bottom, left) in enumerate(face_locations):
                faces.append({
                    "face_id": i,
                    "location": {
                        "top": int(top),
                        "right": int(right),
                        "bottom": int(bottom),
                        "left": int(left)
                    },
                    "confidence": 1.0  # HOG model doesn't provide confidence
                })
            
            return faces
        except Exception as e:
            logger.error(f"Error detecting faces: {str(e)}")
            raise HTTPException(status_code=500, detail="Face detection failed")
    
    def extract_embeddings(self, image_array: np.ndarray) -> List[List[float]]:
        """Extract face embeddings from image"""
        try:
            face_locations = face_recognition.face_locations(image_array, model="hog")
            
            if not face_locations:
                return []
            
            face_encodings = face_recognition.face_encodings(image_array, face_locations)
            
            # Convert numpy arrays to lists for JSON serialization
            embeddings = [encoding.tolist() for encoding in face_encodings]
            
            return embeddings
        except Exception as e:
            logger.error(f"Error extracting embeddings: {str(e)}")
            raise HTTPException(status_code=500, detail="Embedding extraction failed")
    
    def compare_faces(self, known_embeddings: List[List[float]], face_embedding: List[float]) -> dict:
        """Compare face embedding with known embeddings"""
        try:
            if not known_embeddings:
                return {"match": False, "confidence": 0.0, "distance": 1.0}
            
            # Convert lists back to numpy arrays
            known_encodings = [np.array(emb) for emb in known_embeddings]
            face_encoding = np.array(face_embedding)
            
            # Calculate distances
            distances = face_recognition.face_distance(known_encodings, face_encoding)
            
            # Find best match
            best_match_index = np.argmin(distances)
            best_distance = distances[best_match_index]
            
            # Convert distance to confidence (inverse relationship)
            confidence = max(0.0, 1.0 - best_distance)
            is_match = best_distance <= (1.0 - self.threshold)
            
            return {
                "match": bool(is_match),
                "confidence": float(confidence),
                "distance": float(best_distance),
                "best_match_index": int(best_match_index)
            }
        except Exception as e:
            logger.error(f"Error comparing faces: {str(e)}")
            raise HTTPException(status_code=500, detail="Face comparison failed")

face_service = FaceService()

@app.get("/health")
async def health_check():
    return {"status": "ok", "service": "face-service"}

@app.post("/face/detect")
async def detect_faces(file: UploadFile = File(...)):
    """Detect faces in uploaded image"""
    try:
        # Read image bytes
        image_bytes = await file.read()
        
        # Preprocess image
        image_array = face_service.preprocess_image(image_bytes)
        
        # Detect faces
        faces = face_service.detect_faces(image_array)
        
        return {
            "success": True,
            "data": {
                "faces_detected": len(faces),
                "faces": faces
            }
        }
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Unexpected error in detect_faces: {str(e)}")
        raise HTTPException(status_code=500, detail="Internal server error")

@app.post("/face/extract")
async def extract_embeddings(file: UploadFile = File(...)):
    """Extract face embeddings from uploaded image"""
    try:
        # Read image bytes
        image_bytes = await file.read()
        
        # Preprocess image
        image_array = face_service.preprocess_image(image_bytes)
        
        # Extract embeddings
        embeddings = face_service.extract_embeddings(image_array)
        
        if not embeddings:
            raise HTTPException(status_code=400, detail="No faces detected in image")
        
        return {
            "success": True,
            "data": {
                "embeddings_count": len(embeddings),
                "embeddings": embeddings
            }
        }
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Unexpected error in extract_embeddings: {str(e)}")
        raise HTTPException(status_code=500, detail="Internal server error")

@app.post("/face/verify")
async def verify_face(
    file: UploadFile = File(...),
    known_embeddings: str = None
):
    """Verify face against known embeddings"""
    try:
        if not known_embeddings:
            raise HTTPException(status_code=400, detail="Known embeddings are required")
        
        # Parse known embeddings
        try:
            known_emb_list = json.loads(known_embeddings)
        except json.JSONDecodeError:
            raise HTTPException(status_code=400, detail="Invalid known embeddings format")
        
        # Read and process image
        image_bytes = await file.read()
        image_array = face_service.preprocess_image(image_bytes)
        
        # Extract embeddings from uploaded image
        current_embeddings = face_service.extract_embeddings(image_array)
        
        if not current_embeddings:
            raise HTTPException(status_code=400, detail="No faces detected in uploaded image")
        
        # Use the first detected face for verification
        current_embedding = current_embeddings[0]
        
        # Compare with known embeddings
        comparison_result = face_service.compare_faces(known_emb_list, current_embedding)
        
        return {
            "success": True,
            "data": {
                "verification_result": comparison_result,
                "threshold": face_service.threshold,
                "timestamp": "2025-01-21T10:30:00Z"
            }
        }
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Unexpected error in verify_face: {str(e)}")
        raise HTTPException(status_code=500, detail="Internal server error")

@app.post("/face/enroll")
async def enroll_face(files: List[UploadFile] = File(...)):
    """Enroll multiple face images and return combined embeddings"""
    try:
        if len(files) > MAX_FACE_EMBEDDINGS_PER_USER:
            raise HTTPException(
                status_code=400, 
                detail=f"Maximum {MAX_FACE_EMBEDDINGS_PER_USER} images allowed"
            )
        
        all_embeddings = []
        processed_images = 0
        
        for file in files:
            try:
                # Read and process image
                image_bytes = await file.read()
                image_array = face_service.preprocess_image(image_bytes)
                
                # Extract embeddings
                embeddings = face_service.extract_embeddings(image_array)
                
                if embeddings:
                    all_embeddings.extend(embeddings)
                    processed_images += 1
                else:
                    logger.warning(f"No faces detected in {file.filename}")
            except Exception as e:
                logger.error(f"Error processing {file.filename}: {str(e)}")
                continue
        
        if not all_embeddings:
            raise HTTPException(status_code=400, detail="No faces detected in any uploaded images")
        
        return {
            "success": True,
            "data": {
                "images_processed": processed_images,
                "embeddings_extracted": len(all_embeddings),
                "embeddings": all_embeddings
            }
        }
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Unexpected error in enroll_face: {str(e)}")
        raise HTTPException(status_code=500, detail="Internal server error")

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=3003)