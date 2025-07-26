import pytest
import io
from PIL import Image
import numpy as np
from fastapi.testclient import TestClient
from main import app

client = TestClient(app)

def create_test_image():
    """Create a simple test image"""
    # Create a simple RGB image
    img = Image.new('RGB', (200, 200), color='white')
    img_bytes = io.BytesIO()
    img.save(img_bytes, format='JPEG')
    img_bytes.seek(0)
    return img_bytes

def test_health_check():
    """Test health check endpoint"""
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"
    assert response.json()["service"] == "face-service"

def test_detect_faces():
    """Test face detection endpoint"""
    test_image = create_test_image()
    
    response = client.post(
        "/face/detect",
        files={"file": ("test.jpg", test_image, "image/jpeg")}
    )
    
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert "faces_detected" in data["data"]
    assert "faces" in data["data"]

def test_extract_embeddings():
    """Test embedding extraction endpoint"""
    test_image = create_test_image()
    
    response = client.post(
        "/face/extract",
        files={"file": ("test.jpg", test_image, "image/jpeg")}
    )
    
    # This will likely return 400 since our test image has no faces
    # but we're testing the endpoint structure
    assert response.status_code in [200, 400]

def test_verify_face_missing_embeddings():
    """Test face verification without known embeddings"""
    test_image = create_test_image()
    
    response = client.post(
        "/face/verify",
        files={"file": ("test.jpg", test_image, "image/jpeg")}
    )
    
    assert response.status_code == 400
    assert "Known embeddings are required" in response.json()["detail"]

def test_enroll_face():
    """Test face enrollment endpoint"""
    test_image = create_test_image()
    
    response = client.post(
        "/face/enroll",
        files=[("files", ("test.jpg", test_image, "image/jpeg"))]
    )
    
    # This will likely return 400 since our test image has no faces
    # but we're testing the endpoint structure
    assert response.status_code in [200, 400]

if __name__ == "__main__":
    pytest.main([__file__])