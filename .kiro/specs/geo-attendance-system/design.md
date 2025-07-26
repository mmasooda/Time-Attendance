# Design Document

## Overview

The Geo-Fenced Face-Recognition Attendance System is designed as a cloud-native, microservices-based solution that combines geospatial technology with AI-powered face recognition. The system follows an API-first, headless architecture using Directus as the backend CMS with PostgreSQL + PostGIS for geospatial data storage. The design supports dual-platform face recognition (web browser and Android mobile) with offline capabilities and robust security controls.

## Architecture

### High-Level Architecture

```mermaid
graph TB
    subgraph "Client Layer"
        WEB[Web Admin Portal<br/>React + face-api.js]
        MOBILE[Android App<br/>Kotlin + TensorFlow Lite]
    end
    
    subgraph "API Gateway"
        GATEWAY[API Gateway<br/>Authentication & Routing]
    end
    
    subgraph "Microservices Layer"
        AUTH[Auth Service<br/>JWT + RBAC]
        USER[User Management<br/>Employee CRUD]
        GEO[Geofence Service<br/>PostGIS Spatial Queries]
        FACE[Face Recognition<br/>ArcFace/MobileFaceNet]
        ATTEND[Attendance Service<br/>Check-in/out Logic]
        NOTIFY[Notification Service<br/>Push/Email]
    end
    
    subgraph "Data Layer"
        CMS[Directus CMS<br/>Headless Backend]
        DB[(PostgreSQL + PostGIS<br/>Spatial Database)]
        STORAGE[Object Storage<br/>S3 Compatible]
    end
    
    WEB --> GATEWAY
    MOBILE --> GATEWAY
    GATEWAY --> AUTH
    GATEWAY --> USER
    GATEWAY --> GEO
    GATEWAY --> FACE
    GATEWAY --> ATTEND
    GATEWAY --> NOTIFY
    
    AUTH --> CMS
    USER --> CMS
    GEO --> CMS
    FACE --> CMS
    ATTEND --> CMS
    NOTIFY --> CMS
    
    CMS --> DB
    FACE --> STORAGE
    USER --> STORAGE
```

### Technology Stack

**Backend:**
- **Headless CMS:** Directus (with built-in RBAC, API generation, and map interface)
- **Database:** PostgreSQL 14+ with PostGIS 3.2+ extension
- **Object Storage:** AWS S3 or compatible (MinIO for development)
- **Container Orchestration:** Kubernetes or Docker Compose
- **API Gateway:** Kong or Traefik with rate limiting and authentication

**Face Recognition:**
- **Web:** face-api.js (TensorFlow.js) running in browser
- **Mobile:** TensorFlow Lite with MobileFaceNet or ArcFace models
- **Backend Processing:** Python FastAPI service with OpenCV and face_recognition library

**Mobile:**
- **Platform:** Android (Kotlin)
- **Local Database:** Room with SQLite
- **Geofencing:** Android Geofencing API
- **Camera:** CameraX API
- **Networking:** Retrofit with OkHttp

**Web:**
- **Framework:** React 18 with TypeScript
- **UI Library:** Material-UI (MUI)
- **State Management:** Redux Toolkit
- **Maps:** Leaflet with OpenStreetMap or Google Maps API
- **WebRTC:** getUserMedia() for camera access
- **Face Recognition:** face-api.js for browser-based face detection and re-enrollment

## Components and Interfaces

### 1. Authentication & RBAC Service

**Purpose:** Centralized authentication using JWT with role-based access control

**API Endpoints:**
```
POST /auth/login
POST /auth/refresh  
GET /auth/me
POST /auth/logout
```

**Implementation Details:**
- JWT tokens with 15-minute expiration, refresh tokens with 7-day expiration
- Password hashing using Argon2 with salt
- Brute force protection: 5 failed attempts = 15-minute lockout
- Role hierarchy: Administrator > Manager > Foreman > Employee
- Row-level security filters based on organizational relationships

### 2. User & Employee Management Service

**Purpose:** Manage employee profiles, organizational hierarchy, project assignments, and enhanced enrollment process

**API Endpoints:**
```
GET /employees
POST /employees
PATCH /employees/{id}
DELETE /employees/{id}
GET /employees/{id}/assignments
POST /assignments
PATCH /assignments/{id}
POST /employees/enroll          // Enhanced enrollment endpoint
POST /employees/{id}/re-enroll  // Face re-enrollment for Super Admin
```

**Enhanced Enrollment Process:**
The enrollment endpoint handles atomic creation of employee records with the following workflow:
1. Validate input data (name, email format, password strength)
2. Hash password using Argon2 with salt
3. Generate unique employee_code
4. Process five face images to extract 128-D embeddings
5. Upload original images to S3 object storage
6. Create employee record with all data or rollback on failure

**Data Models:**
```typescript
interface Employee {
  id: string;
  employee_code: string;
  first_name: string;
  last_name: string;
  email: string; // Now required for enrollment
  phone?: string;
  password_hash: string; // Argon2 hashed password
  status: 'active' | 'terminated' | 'suspended';
  profile_picture?: string; // S3 URL
  face_embeddings: number[][]; // Array of 5x 128-D vectors
  face_images: string[]; // Array of S3 URLs for original images
  manager_id?: string;
  enrollment_date: Date;
  created_at: Date;
  updated_at: Date;
}

interface Assignment {
  id: string;
  employee_id: string;
  project_id?: string;
  office_id?: string;
  start_date: Date;
  end_date?: Date;
  role: string;
}

interface EnrollmentRequest {
  first_name: string;
  last_name: string;
  email: string;
  password: string;
  face_images: Blob[]; // 5 face images
}

interface EnrollmentResponse {
  success: boolean;
  employee_id?: string;
  message: string;
  errors?: string[];
}
```

### 3. Geofence Management Service

**Purpose:** Define and validate geospatial boundaries for attendance verification

**API Endpoints:**
```
GET /geofences
POST /geofences
PATCH /geofences/{id}
DELETE /geofences/{id}
POST /geofences/validate
```

**Geofence Types:**
- **Point + Radius:** For circular boundaries (offices, small sites)
- **Polygon:** For irregular boundaries (construction sites, campuses)

**PostGIS Queries:**
```sql
-- Point-in-polygon check
SELECT ST_Contains(geofence_polygon, ST_Point(longitude, latitude));

-- Distance-based check for radius geofences  
SELECT ST_DWithin(
  ST_Point(geofence_lon, geofence_lat)::geography,
  ST_Point(user_lon, user_lat)::geography,
  radius_meters
);
```

### 4. Face Recognition Service

**Purpose:** Detect, align, and verify faces for attendance authentication

**API Endpoints:**
```
POST /face/enroll
POST /face/verify
POST /face/detect
GET /face/embeddings/{employee_id}
```

**Dual-Technology Implementation:**

**Web (face-api.js):**
```javascript
// Face detection and embedding extraction
const detection = await faceapi
  .detectSingleFace(video, new faceapi.TinyFaceDetectorOptions())
  .withFaceLandmarks()
  .withFaceDescriptor();

const embedding = detection.descriptor; // 128-D vector
```

**Android (TensorFlow Lite):**
```kotlin
// Load TFLite model
private val interpreter = Interpreter(loadModelFile())

// Extract face embedding
fun extractEmbedding(bitmap: Bitmap): FloatArray {
    val input = preprocessImage(bitmap)
    val output = Array(1) { FloatArray(128) }
    interpreter.run(input, output)
    return output[0]
}
```

**Similarity Calculation:**
```python
def cosine_similarity(embedding1, embedding2):
    return np.dot(embedding1, embedding2) / (
        np.linalg.norm(embedding1) * np.linalg.norm(embedding2)
    )

# Verification threshold: 0.6 (adjustable based on testing)
is_match = cosine_similarity(captured_embedding, stored_embedding) > 0.6
```

### 5. Attendance Service

**Purpose:** Orchestrate geofence validation and face verification for attendance tracking

**API Endpoints:**
```
POST /attendance/checkin
POST /attendance/checkout  
GET /attendance/records
GET /attendance/summary
POST /attendance/manual
```

**Check-in Flow:**
1. Validate JWT token and extract employee_id
2. Check employee assignment to project/office
3. Validate GPS location against geofence boundary
4. Verify face recognition (if not manual mode)
5. Create attendance record with all metadata
6. Send confirmation notification

**Data Model:**
```typescript
interface AttendanceRecord {
  id: string;
  employee_id: string;
  project_id?: string;
  office_id?: string;
  timestamp_in: Date;
  timestamp_out?: Date;
  location_in: {
    latitude: number;
    longitude: number;
    accuracy: number;
  };
  location_out?: {
    latitude: number;
    longitude: number;
    accuracy: number;
  };
  verification_method: 'face_web' | 'face_mobile' | 'manager_assisted' | 'fallback_pin';
  verified_by?: string; // Manager ID for assisted mode
  status: 'on_time' | 'late' | 'early_departure';
  face_confidence?: number;
}
```

### 6. Notification Service

**Purpose:** Send real-time notifications and manage communication

**API Endpoints:**
```
POST /notifications/send
GET /notifications/history
PATCH /notifications/preferences
```

**Implementation:**
- **Push Notifications:** Firebase Cloud Messaging (FCM) for Android
- **Web Push:** Service Workers for browser notifications  
- **Email:** SendGrid or AWS SES for summary reports
- **Real-time:** WebSocket connections for live updates

## Enhanced UI Components

### Android Face Enrollment Interface

**Purpose:** Provide a comprehensive enrollment experience with input validation, camera capture, and liveness detection

**Components:**
```kotlin
// Enhanced Enrollment Activity
class FaceEnrollmentActivity : AppCompatActivity() {
    private lateinit var binding: ActivityFaceEnrollmentBinding
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var faceRecognitionHelper: FaceRecognitionHelper
    private var capturedImages = mutableListOf<Bitmap>()
    
    // Input validation
    private fun validateInputs(): Boolean {
        val name = binding.nameInput.text.toString().trim()
        val email = binding.emailInput.text.toString().trim()
        val password = binding.passwordInput.text.toString()
        
        return when {
            name.isEmpty() -> {
                binding.nameInput.error = "Name is required"
                false
            }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                binding.emailInput.error = "Valid email is required"
                false
            }
            password.length < 8 -> {
                binding.passwordInput.error = "Password must be at least 8 characters"
                false
            }
            else -> true
        }
    }
    
    // Camera capture with guidance
    private fun startFaceCapture() {
        if (validateInputs()) {
            binding.captureProgress.text = "Capture 1 of 5"
            binding.guidanceText.text = "Look directly at the camera"
            startCamera()
        }
    }
}

// Liveness Detection Component
class LivenessDetector {
    fun detectBlink(landmarks: List<PointF>): Boolean {
        // Eye aspect ratio calculation for blink detection
        val leftEAR = calculateEAR(leftEyeLandmarks)
        val rightEAR = calculateEAR(rightEyeLandmarks)
        return (leftEAR + rightEAR) / 2.0 < BLINK_THRESHOLD
    }
    
    fun detectHeadMovement(currentPose: FloatArray, previousPose: FloatArray): Boolean {
        val yawDiff = abs(currentPose[0] - previousPose[0])
        val pitchDiff = abs(currentPose[1] - previousPose[1])
        return yawDiff > HEAD_MOVEMENT_THRESHOLD || pitchDiff > HEAD_MOVEMENT_THRESHOLD
    }
}
```

**UI Flow:**
1. **Input Form:** Name (TextInputLayout), Email (TextInputLayout with email validation), Password (TextInputLayout with visibility toggle)
2. **Validation:** Client-side validation with Material Design error states
3. **Camera Interface:** CameraX preview with overlay guidance (face outline, alignment indicators)
4. **Progress Tracking:** "Capture X of 5" with progress bar
5. **Liveness Prompts:** "Please blink" or "Turn your head slightly left/right"
6. **Completion:** Success message with "Done" button or error with "Retry" option

### Super Admin Employee Management Interface

**Purpose:** Provide comprehensive employee management with viewing, editing, and face re-enrollment capabilities

**React Components:**
```typescript
// Main Employee Management Component
const EnrolledEmployeesTable: React.FC = () => {
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [loading, setLoading] = useState(true);
  const [editingEmployee, setEditingEmployee] = useState<Employee | null>(null);
  
  const columns: GridColDef[] = [
    { field: 'first_name', headerName: 'First Name', width: 150 },
    { field: 'last_name', headerName: 'Last Name', width: 150 },
    { field: 'email', headerName: 'Email', width: 200 },
    { 
      field: 'password_hash', 
      headerName: 'Password', 
      width: 120,
      renderCell: () => <Typography>********</Typography>
    },
    {
      field: 'face_embeddings',
      headerName: 'Face Embeddings',
      width: 200,
      renderCell: (params) => (
        <Tooltip title={`${params.value?.length || 0} embeddings stored`}>
          <Typography variant="body2" sx={{ fontFamily: 'monospace' }}>
            {params.value?.[0]?.slice(0, 10).join(', ')}...
          </Typography>
        </Tooltip>
      )
    },
    {
      field: 'actions',
      headerName: 'Actions',
      width: 120,
      renderCell: (params) => (
        <Button
          variant="outlined"
          size="small"
          onClick={() => handleEdit(params.row)}
        >
          Edit
        </Button>
      )
    }
  ];
  
  return (
    <Box sx={{ height: 600, width: '100%' }}>
      <DataGrid
        rows={employees}
        columns={columns}
        pageSize={25}
        checkboxSelection={false}
        loading={loading}
      />
      {editingEmployee && (
        <EmployeeEditDialog
          employee={editingEmployee}
          open={true}
          onClose={() => setEditingEmployee(null)}
          onSave={handleSaveEmployee}
        />
      )}
    </Box>
  );
};

// Employee Edit Dialog Component
const EmployeeEditDialog: React.FC<{
  employee: Employee;
  open: boolean;
  onClose: () => void;
  onSave: (employee: Employee) => void;
}> = ({ employee, open, onClose, onSave }) => {
  const [formData, setFormData] = useState(employee);
  const [isReenrolling, setIsReenrolling] = useState(false);
  
  const handleFaceReenrollment = async () => {
    setIsReenrolling(true);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: true });
      const capturedImages = await captureFiveImages(stream);
      const embeddings = await extractEmbeddings(capturedImages);
      
      setFormData(prev => ({
        ...prev,
        face_embeddings: embeddings,
        face_images: capturedImages.map(img => uploadToS3(img))
      }));
    } catch (error) {
      console.error('Face re-enrollment failed:', error);
    } finally {
      setIsReenrolling(false);
    }
  };
  
  return (
    <Dialog open={open} onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>Edit Employee</DialogTitle>
      <DialogContent>
        <Grid container spacing={2}>
          <Grid item xs={6}>
            <TextField
              fullWidth
              label="First Name"
              value={formData.first_name}
              onChange={(e) => setFormData(prev => ({
                ...prev,
                first_name: e.target.value
              }))}
            />
          </Grid>
          <Grid item xs={6}>
            <TextField
              fullWidth
              label="Last Name"
              value={formData.last_name}
              onChange={(e) => setFormData(prev => ({
                ...prev,
                last_name: e.target.value
              }))}
            />
          </Grid>
          <Grid item xs={12}>
            <TextField
              fullWidth
              label="Email"
              type="email"
              value={formData.email}
              onChange={(e) => setFormData(prev => ({
                ...prev,
                email: e.target.value
              }))}
            />
          </Grid>
          <Grid item xs={12}>
            <TextField
              fullWidth
              label="New Password"
              type="password"
              placeholder="Leave blank to keep current password"
              onChange={(e) => setFormData(prev => ({
                ...prev,
                password: e.target.value
              }))}
            />
          </Grid>
          <Grid item xs={12}>
            <Box sx={{ display: 'flex', alignItems: 'center', gap: 2 }}>
              <Typography variant="body2">
                Face Embeddings: {formData.face_embeddings?.length || 0} stored
              </Typography>
              <Button
                variant="outlined"
                onClick={handleFaceReenrollment}
                disabled={isReenrolling}
                startIcon={isReenrolling ? <CircularProgress size={16} /> : <CameraAltIcon />}
              >
                {isReenrolling ? 'Re-enrolling...' : 'Re-enroll Face'}
              </Button>
            </Box>
          </Grid>
        </Grid>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button onClick={() => onSave(formData)} variant="contained">
          Save Changes
        </Button>
      </DialogActions>
    </Dialog>
  );
};

// Face Re-enrollment Component using WebRTC
const FaceReenrollmentCapture: React.FC = () => {
  const videoRef = useRef<HTMLVideoElement>(null);
  const [captureCount, setCaptureCount] = useState(0);
  const [isCapturing, setIsCapturing] = useState(false);
  
  const captureFiveImages = async (stream: MediaStream): Promise<Blob[]> => {
    const images: Blob[] = [];
    const video = videoRef.current!;
    video.srcObject = stream;
    
    for (let i = 0; i < 5; i++) {
      await new Promise(resolve => setTimeout(resolve, 1000)); // 1 second between captures
      
      const canvas = document.createElement('canvas');
      canvas.width = video.videoWidth;
      canvas.height = video.videoHeight;
      const ctx = canvas.getContext('2d')!;
      ctx.drawImage(video, 0, 0);
      
      const blob = await new Promise<Blob>((resolve) => {
        canvas.toBlob(resolve!, 'image/jpeg', 0.8);
      });
      
      images.push(blob!);
      setCaptureCount(i + 1);
    }
    
    stream.getTracks().forEach(track => track.stop());
    return images;
  };
  
  return (
    <Box sx={{ textAlign: 'center' }}>
      <video
        ref={videoRef}
        autoPlay
        muted
        style={{ width: '100%', maxWidth: 400, borderRadius: 8 }}
      />
      <Typography variant="body2" sx={{ mt: 1 }}>
        Captured {captureCount} of 5 images
      </Typography>
    </Box>
  );
};
```

**Security Features:**
- RBAC enforcement: Only Super Admin role can access employee management
- Input sanitization: All form inputs sanitized to prevent XSS
- HTTPS enforcement: All API calls use secure connections
- CSRF protection: Anti-CSRF tokens for state-changing operations
- Audit logging: All employee modifications logged with admin user ID

## Data Models

### Enhanced Database Schema (PostgreSQL + PostGIS)

```sql
-- Users table (Directus system table)
CREATE TABLE directus_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) UNIQUE,
    password VARCHAR(255),
    role UUID REFERENCES directus_roles(id),
    status VARCHAR(16) DEFAULT 'active'
);

-- Enhanced Employees table with enrollment fields
CREATE TABLE employees (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_code VARCHAR(50) UNIQUE NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL, -- Now required for enrollment
    phone VARCHAR(20),
    password_hash VARCHAR(255) NOT NULL, -- Argon2 hashed password
    status VARCHAR(20) DEFAULT 'active',
    profile_picture UUID REFERENCES directus_files(id),
    face_embeddings JSONB NOT NULL, -- Array of 5x 128-D vectors
    face_images JSONB, -- Array of S3 URLs for original images
    manager_id UUID REFERENCES employees(id),
    user_id UUID REFERENCES directus_users(id),
    enrollment_date TIMESTAMP DEFAULT NOW(),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    
    -- Constraints
    CONSTRAINT valid_email CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$'),
    CONSTRAINT valid_face_embeddings CHECK (jsonb_array_length(face_embeddings) = 5),
    CONSTRAINT valid_password_hash CHECK (length(password_hash) >= 60) -- Argon2 minimum length
);

-- Projects table with geofence
CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_code VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    geofence GEOMETRY(POLYGON, 4326), -- PostGIS geometry
    status VARCHAR(20) DEFAULT 'active',
    created_at TIMESTAMP DEFAULT NOW()
);

-- Offices table with geofence
CREATE TABLE offices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(200) NOT NULL,
    address TEXT,
    geofence GEOMETRY(POINT, 4326), -- PostGIS point
    radius_meters INTEGER DEFAULT 100,
    status VARCHAR(20) DEFAULT 'active',
    created_at TIMESTAMP DEFAULT NOW()
);

-- Employee assignments
CREATE TABLE assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID REFERENCES employees(id) ON DELETE CASCADE,
    project_id UUID REFERENCES projects(id),
    office_id UUID REFERENCES offices(id),
    start_date DATE NOT NULL,
    end_date DATE,
    role VARCHAR(50),
    CONSTRAINT assignment_location CHECK (
        (project_id IS NOT NULL AND office_id IS NULL) OR
        (project_id IS NULL AND office_id IS NOT NULL)
    )
);

-- Attendance records
CREATE TABLE attendance_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID REFERENCES employees(id) ON DELETE CASCADE,
    project_id UUID REFERENCES projects(id),
    office_id UUID REFERENCES offices(id),
    timestamp_in TIMESTAMP NOT NULL,
    timestamp_out TIMESTAMP,
    location_in GEOMETRY(POINT, 4326),
    location_out GEOMETRY(POINT, 4326),
    verification_method VARCHAR(20) NOT NULL,
    verified_by UUID REFERENCES employees(id),
    status VARCHAR(20),
    face_confidence DECIMAL(3,2),
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Indexes for performance
CREATE INDEX idx_employees_manager ON employees(manager_id);
CREATE INDEX idx_assignments_employee ON assignments(employee_id);
CREATE INDEX idx_assignments_dates ON assignments(start_date, end_date);
CREATE INDEX idx_attendance_employee_date ON attendance_records(employee_id, DATE(timestamp_in));
CREATE INDEX idx_geofence_projects ON projects USING GIST(geofence);
CREATE INDEX idx_geofence_offices ON offices USING GIST(geofence);
```

## Error Handling

### Error Response Format
```json
{
  "error": {
    "code": "GEOFENCE_VIOLATION",
    "message": "Location is outside the designated work area",
    "details": {
      "distance_from_boundary": 150.5,
      "required_accuracy": 100
    },
    "timestamp": "2025-01-21T10:30:00Z"
  }
}
```

### Error Categories

**Authentication Errors (401):**
- `INVALID_TOKEN`: JWT token expired or malformed
- `INSUFFICIENT_PERMISSIONS`: User lacks required role/permissions

**Validation Errors (400):**
- `GEOFENCE_VIOLATION`: Location outside designated boundary
- `FACE_RECOGNITION_FAILED`: Face verification below threshold
- `DUPLICATE_CHECKIN`: Attempt to check in without checking out
- `INVALID_ASSIGNMENT`: Employee not assigned to project/office

**System Errors (500):**
- `FACE_SERVICE_UNAVAILABLE`: Face recognition service down
- `DATABASE_ERROR`: PostgreSQL connection or query failure
- `STORAGE_ERROR`: S3 upload/download failure

### Retry Logic
- **Face Recognition:** 3 attempts with exponential backoff
- **Geofence Validation:** Immediate retry with fresh GPS reading
- **Network Requests:** Exponential backoff with jitter (mobile app)

## Testing Strategy

### Unit Testing
- **Backend Services:** Jest/Vitest with 90%+ code coverage
- **Face Recognition:** Dedicated test dataset with known embeddings
- **Geospatial Logic:** PostGIS function testing with boundary cases
- **Android:** JUnit + Mockito for business logic
- **Web:** React Testing Library + Jest

### Integration Testing
- **API Testing:** Postman/Newman for endpoint validation
- **Database Testing:** Testcontainers with PostgreSQL + PostGIS
- **Face Recognition Pipeline:** End-to-end embedding extraction and comparison
- **Geofence Validation:** Simulated GPS coordinates with known boundaries

### End-to-End Testing
- **Web:** Cypress for complete user workflows
- **Android:** Espresso + UI Automator for attendance flows
- **Cross-platform:** Verify embedding compatibility between web and mobile

### Performance Testing
- **Load Testing:** k6 for concurrent user scenarios
- **Face Recognition:** Benchmark inference time (<500ms target)
- **Geospatial Queries:** PostGIS performance with large datasets
- **Mobile Battery:** Android profiler for geofence monitoring impact

### Security Testing
- **Authentication:** JWT tampering, token replay attacks
- **Authorization:** Role escalation attempts, data access violations
- **Input Validation:** SQL injection, XSS, file upload vulnerabilities
- **Face Spoofing:** Photo/video replay attack detection

The design provides a robust, scalable foundation for the geo-fenced attendance system with clear separation of concerns, comprehensive error handling, and thorough testing strategies.