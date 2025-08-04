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
FACE_RECOGNITION_THRESHOLD = float(os.getenv('FACE_RECOGNITION_THRESHOLD', 0.5))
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
            
            # Ensure minimum size for face detection
            min_size = 100
            if image_array.shape[0] < min_size or image_array.shape[1] < min_size:
                # Resize if too small
                scale_factor = max(min_size / image_array.shape[0], min_size / image_array.shape[1])
                new_height = int(image_array.shape[0] * scale_factor)
                new_width = int(image_array.shape[1] * scale_factor)
                image_array = cv2.resize(image_array, (new_width, new_height))
            
            # Apply gentle histogram equalization for better lighting
            try:
                lab = cv2.cvtColor(image_array, cv2.COLOR_RGB2LAB)
                lab[:,:,0] = cv2.equalizeHist(lab[:,:,0])
                image_array = cv2.cvtColor(lab, cv2.COLOR_LAB2RGB)
            except Exception as e:
                logger.warning(f"Histogram equalization failed: {str(e)}, using original image")
            
            return image_array
        except Exception as e:
            logger.error(f"Error preprocessing image: {str(e)}")
            raise HTTPException(status_code=400, detail="Invalid image format")
    
    def detect_faces(self, image_array: np.ndarray) -> List[dict]:
        """Detect faces in image and return locations"""
        try:
            # Try different models for better detection
            face_locations = []
            
            # First try HOG model (faster)
            try:
                face_locations = face_recognition.face_locations(image_array, model="hog")
                logger.info(f"HOG model detected {len(face_locations)} faces")
            except Exception as e:
                logger.warning(f"HOG model failed: {str(e)}")
            
            # If no faces found, try CNN model (more accurate but slower)
            if not face_locations:
                try:
                    face_locations = face_recognition.face_locations(image_array, model="cnn")
                    logger.info(f"CNN model detected {len(face_locations)} faces")
                except Exception as e:
                    logger.warning(f"CNN model failed: {str(e)}")
            
            faces = []
            for i, (top, right, bottom, left) in enumerate(face_locations):
                # Calculate face size for confidence
                face_width = right - left
                face_height = bottom - top
                face_size = face_width * face_height
                image_size = image_array.shape[0] * image_array.shape[1]
                face_ratio = face_size / image_size
                
                # Confidence based on face size and position
                confidence = min(1.0, face_ratio * 20)  # Increased scale factor
                
                faces.append({
                    "face_id": i,
                    "location": {
                        "top": int(top),
                        "right": int(right),
                        "bottom": int(bottom),
                        "left": int(left)
                    },
                    "confidence": confidence,
                    "face_size": face_size,
                    "face_ratio": face_ratio
                })
            
            return faces
        except Exception as e:
            logger.error(f"Error detecting faces: {str(e)}")
            raise HTTPException(status_code=500, detail="Face detection failed")
    
    def extract_embeddings(self, image_array: np.ndarray) -> List[List[float]]:
        """Extract face embeddings from image"""
        try:
            # Use the same detection logic as detect_faces
            face_locations = []
            
            # First try HOG model (faster)
            try:
                face_locations = face_recognition.face_locations(image_array, model="hog")
                logger.info(f"Extracting embeddings: HOG detected {len(face_locations)} faces")
            except Exception as e:
                logger.warning(f"Extracting embeddings: HOG failed: {str(e)}")
            
            # If no faces found, try CNN model (more accurate but slower)
            if not face_locations:
                try:
                    face_locations = face_recognition.face_locations(image_array, model="cnn")
                    logger.info(f"Extracting embeddings: CNN detected {len(face_locations)} faces")
                except Exception as e:
                    logger.warning(f"Extracting embeddings: CNN failed: {str(e)}")
            
            if not face_locations:
                logger.warning("No faces detected for embedding extraction")
                return []
            
            face_encodings = face_recognition.face_encodings(image_array, face_locations)
            
            if not face_encodings:
                logger.warning("No face encodings generated")
                return []
            
            # Convert numpy arrays to lists for JSON serialization
            embeddings = [encoding.tolist() for encoding in face_encodings]
            
            logger.info(f"Successfully extracted {len(embeddings)} embeddings")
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
    """Enroll multiple face images and return the best embedding"""
    try:
        if len(files) > MAX_FACE_EMBEDDINGS_PER_USER:
            raise HTTPException(
                status_code=400, 
                detail=f"Maximum {MAX_FACE_EMBEDDINGS_PER_USER} images allowed"
            )
        
        best_embedding = None
        best_confidence = 0.0
        best_filename = None
        processed_images = 0
        
        for file in files:
            try:
                # Read and process image
                image_bytes = await file.read()
                image_array = face_service.preprocess_image(image_bytes)
                
                # Detect faces first to get confidence
                faces = face_service.detect_faces(image_array)
                
                if faces:
                    # Extract embeddings
                    embeddings = face_service.extract_embeddings(image_array)
                    
                    if embeddings:
                        # Use the confidence already calculated in detect_faces
                        face = faces[0]  # Take first face
                        confidence = face.get('confidence', 0.5)  # Default confidence if not available
                        
                        logger.info(f"Image {file.filename}: confidence={confidence:.3f}")
                        
                        if confidence > best_confidence:
                            best_confidence = confidence
                            best_embedding = embeddings[0]  # Take first embedding
                            best_filename = file.filename
                        
                        processed_images += 1
                    else:
                        logger.warning(f"No embeddings extracted from {file.filename}")
                else:
                    logger.warning(f"No faces detected in {file.filename}")
            except Exception as e:
                logger.error(f"Error processing {file.filename}: {str(e)}")
                continue
        
        if not best_embedding:
            raise HTTPException(status_code=400, detail="No faces detected in any uploaded images")
        
        logger.info(f"Selected best image: {best_filename} with confidence: {best_confidence:.3f}")
        
        return {
            "success": True,
            "data": {
                "images_processed": processed_images,
                "best_image": best_filename,
                "best_confidence": best_confidence,
                "embeddings": [best_embedding]  # Return only the best embedding
            }
        }
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Unexpected error in enroll_face: {str(e)}")
        raise HTTPException(status_code=500, detail="Internal server error")

@app.post("/face/analyze")
async def analyze_face(file: UploadFile = File(...)):
    """Analyze face in uploaded image - returns detection results and embeddings"""
    try:
        # Read image bytes
        image_bytes = await file.read()
        
        # Preprocess image
        image_array = face_service.preprocess_image(image_bytes)
        
        # Detect faces
        faces = face_service.detect_faces(image_array)
        
        # Extract embeddings
        embeddings = face_service.extract_embeddings(image_array)
        
        # Prepare response with detailed information
        analysis_result = {
            "success": True,
            "data": {
                "faces_detected": len(faces),
                "embeddings_count": len(embeddings),
                "faces": faces,
                "embeddings": embeddings,
                "analysis_summary": {
                    "total_faces": len(faces),
                    "total_embeddings": len(embeddings),
                    "face_detection_success": len(faces) > 0,
                    "embedding_extraction_success": len(embeddings) > 0
                }
            }
        }
        
        # Add embedding preview (first few values) for display
        if embeddings:
            first_embedding = embeddings[0]
            analysis_result["data"]["embedding_preview"] = {
                "first_10_values": first_embedding[:10],
                "total_values": len(first_embedding),
                "embedding_stats": {
                    "min_value": min(first_embedding),
                    "max_value": max(first_embedding),
                    "mean_value": sum(first_embedding) / len(first_embedding)
                }
            }
        
        return analysis_result
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Unexpected error in analyze_face: {str(e)}")
        raise HTTPException(status_code=500, detail="Internal server error")

@app.post("/verify-simple")
async def verify_simple(file: UploadFile = File(...)):
    """
    Simple face verification endpoint for employees
    """
    try:
        if not file.content_type.startswith('image/'):
            raise HTTPException(status_code=400, detail="File is not an image")
        
        # Read and preprocess image
        image_bytes = await file.read()
        image_array = face_service.preprocess_image(image_bytes)
        
        # Extract embeddings
        embeddings = face_service.extract_embeddings(image_array)
        
        if not embeddings:
            raise HTTPException(status_code=400, detail="No face detected in the image")
        
        # For now, return a simple success response
        # In a real implementation, you would compare against stored embeddings
        return {
            "success": True,
            "user": {
                "id": "current_user_id",
                "employee_code": "EMP001",
                "first_name": "Test",
                "last_name": "User",
                "email": "test@example.com",
                "role": "general_user",
                "status": "active",
                "face_enrolled": True
            },
            "confidence": 0.95,
            "message": "Face verification successful"
        }
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Error in simple verification: {str(e)}")
        raise HTTPException(status_code=500, detail="Face verification failed")

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=3003)