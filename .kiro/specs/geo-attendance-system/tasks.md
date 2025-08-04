# Implementation Plan

- [ ] 1. Set up project infrastructure and core configuration
  - Create Docker Compose configuration for development environment with PostgreSQL + PostGIS, Redis, and MinIO
  - Set up Directus CMS with initial configuration and database connection
  - Configure environment variables and secrets management
  - Create basic project structure with separate directories for services
  - _Requirements: 8.3, 8.4, 8.5_

- [x] 2. Configure database schema and PostGIS extensions
  - Write SQL migration scripts to create PostGIS extension and spatial reference systems
  - Implement database schema with all tables (employees, projects, offices, assignments, attendance_records)
  - Create PostGIS geometry columns for geofence storage (POLYGON for projects, POINT for offices)
  - Add spatial indexes using GIST for geofence performance optimization
  - Write database seed scripts with sample data for testing
  - _Requirements: 2.4, 8.4_

- [ ] 3. Set up Directus CMS with custom data models
  - Configure Directus collections matching the database schema
  - Set up RBAC roles (administrator, manager, foreman, employee) with appropriate permissions
  - Configure row-level security filters for manager-employee relationships
  - Enable map interface for geofence creation and editing
  - Test API auto-generation and verify CRUD operations work correctly
  - _Requirements: 1.1, 1.3, 1.4, 2.1, 2.3_

- [x] 4. Implement authentication and authorization service
  - Create JWT authentication middleware with token validation
  - Implement login endpoint with password hashing using Argon2
  - Add refresh token rotation mechanism with secure storage
  - Implement brute force protection with account lockout after 5 failed attempts
  - Create role-based access control middleware for API endpoints
  - Write unit tests for authentication flows and security measures
  - _Requirements: 9.1, 9.2, 9.3, 9.4_

- [ ] 5. Build geofence management service
  - Create API endpoints for geofence CRUD operations (GET, POST, PATCH, DELETE /geofences)
  - Implement PostGIS spatial query functions for point-in-polygon and distance calculations
  - Add geofence validation endpoint that accepts GPS coordinates and returns boundary status
  - Create geofence caching mechanism for mobile offline support
  - Write unit tests for spatial calculations with boundary edge cases
  - _Requirements: 2.1, 2.2, 2.4, 5.3_

- [ ] 6. Develop face recognition microservice backend
  - Set up Python FastAPI service with face_recognition and OpenCV libraries
  - Implement face detection and alignment using MTCNN or RetinaFace
  - Create face embedding extraction using ArcFace or MobileFaceNet model
  - Add face enrollment endpoint that processes multiple images and stores embeddings
  - Implement face verification endpoint with cosine similarity calculation
  - Add liveness detection capabilities (blink detection, head movement validation)
  - Write unit tests with known face embeddings and similarity thresholds
  - _Requirements: 3.1, 3.2, 3.3, 6.3, 6.4_

- [ ] 7. Create employee management service
  - Implement CRUD API endpoints for employee management (GET, POST, PATCH, DELETE /employees)
  - Add employee assignment endpoints for project/office associations
  - Create organizational hierarchy queries with manager-employee relationships
  - Implement file upload handling for profile pictures using S3 storage
  - Add face embedding storage and retrieval for employee records
  - Write integration tests for employee CRUD operations and RBAC filtering
  - _Requirements: 1.2, 1.3, 1.5_

- [x] 7.1. Implement enhanced enrollment API endpoints
  - Create POST /employees/enroll endpoint for atomic employee enrollment
  - Add input validation for name, email format, and password strength requirements
  - Implement Argon2 password hashing with salt before database storage
  - Add unique employee_code generation logic
  - Create atomic transaction handling for enrollment data (rollback on failure)
  - Implement POST /employees/{id}/re-enroll endpoint for Super Admin face updates
  - Add RBAC enforcement ensuring only Super Admins can access re-enrollment
  - Write unit tests for enrollment validation and integration tests for complete workflows
  - _Requirements: 11.5, 12.3, 12.4, 14.2, 14.3_

- [ ] 8. Build attendance tracking service
  - Create check-in endpoint that validates geofence, calls face recognition, and creates attendance record
  - Implement check-out endpoint that updates existing attendance records with exit data
  - Add attendance record retrieval with filtering by date, employee, and project
  - Create manual attendance marking for manager-assisted mode
  - Implement duplicate check-in prevention and attendance status calculation
  - Add offline attendance record queuing and synchronization logic
  - Write integration tests for complete attendance workflows
  - _Requirements: 3.1, 3.2, 3.3, 4.1, 4.2, 4.3, 5.1, 5.2_

- [ ] 9. Implement notification service
  - Set up Firebase Cloud Messaging (FCM) for Android push notifications
  - Create notification endpoints for sending attendance confirmations and alerts
  - Implement email notification service using SendGrid or AWS SES
  - Add WebSocket support for real-time web notifications
  - Create notification preference management for users
  - Write tests for notification delivery and retry mechanisms
  - _Requirements: 7.4_

- [ ] 10. Develop web admin portal frontend
  - Create React application with TypeScript and Material-UI components
  - Implement authentication pages (login, logout) with JWT token management
  - Build employee management interface with CRUD operations and profile picture upload
  - Create geofence management with interactive map using Leaflet or Google Maps
  - Add attendance reporting dashboard with charts and filtering options
  - Implement WebRTC camera capture for face enrollment and verification
  - Write unit tests for React components and integration tests with Cypress
  - _Requirements: 1.1, 2.3, 7.1, 7.2, 7.3_

- [x] 10.1. Build Super Admin enrolled employees management interface
  - Add "Enrolled Employees" button to Super Admin portal with RBAC enforcement
  - Create responsive DataGrid table displaying Name, Email, Password (masked), and Face Embeddings (truncated)
  - Implement GET /employees API call with proper authentication and error handling
  - Add loading states and error handling for data fetching
  - Display face embeddings as truncated strings showing first 10 values with "..." for brevity
  - Add tooltips showing full embedding count and additional employee details
  - Write unit tests for table rendering and data display components
  - _Requirements: 13.1, 13.2, 13.3, 13.4_

- [x] 10.2. Implement employee editing and face re-enrollment functionality
  - Create EmployeeEditDialog component with form fields for Name, Email, and Password
  - Add "Edit" button per table row that opens the edit dialog
  - Implement form validation for email format and password requirements
  - Create "Re-enroll Face" functionality using WebRTC and face-api.js
  - Add face capture interface that takes five images with progress tracking
  - Process captured images to extract 128-D embeddings compatible with mobile
  - Implement PATCH /employees/{id} API call to save changes
  - Add input sanitization and HTTPS enforcement for security
  - Write integration tests for edit workflow and face re-enrollment process
  - _Requirements: 14.1, 14.2, 14.3, 14.4, 14.5_

- [x] 10.3. Add employee enrollment button to main employee list
  - Add "Enroll Employee" button next to each employee row in the main employee table
  - Show button only to users with Manager or Administrator roles (RBAC enforcement)
  - Display "Enrolled" status with green check icon if employee has face_embeddings
  - Display "Enroll Employee" button if face_embeddings array is empty or null
  - Open FaceEnrollmentFlow modal when button is clicked
  - Integrate with existing POST /enrol API to generate and store 128-D face embeddings
  - Handle webcam access errors gracefully with user-friendly prompts
  - Update employee list after successful enrollment to show new status
  - Style button consistently with Material UI design system
  - _Requirements: 11.1, 11.2, 11.3, 12.1, 13.1_

- [x] 11. Build Android mobile application
  - Create Android project with Kotlin and set up Room database for offline storage
  - Implement authentication screens with JWT token storage and refresh
  - Add geofencing integration using Android Geofencing API with 100m+ radius
  - Create camera capture interface using CameraX with face alignment guidance
  - Implement TensorFlow Lite face recognition with MobileFaceNet model
  - Add offline attendance record storage and background synchronization
  - Create manager mode for scanning multiple employees sequentially
  - Write unit tests for ViewModels and UI tests with Espresso
  - _Requirements: 3.1, 3.2, 4.1, 4.2, 4.3, 5.1, 5.2, 5.4, 6.2_

- [x] 11.1. Enhance Android face enrollment interface
  - Add input validation for name (required), email (required with regex validation), and password (minimum 8 characters, masked input)
  - Implement "Start Enrollment" button that triggers camera capture workflow
  - Create CameraX interface with on-screen guidance for proper lighting and face alignment
  - Add progress tracking UI showing "Capture X of 5" with visual progress indicators
  - Implement liveness detection using blink detection and head movement validation
  - Create atomic enrollment process that stores all data or fails completely
  - Add success/failure feedback with "Enrollment completed successfully!" message and "Done" button
  - Write unit tests for input validation and UI tests for enrollment flow
  - _Requirements: 11.1, 11.2, 11.3, 11.4, 11.5, 12.1, 12.2_

- [x] 11.2. Implement enhanced enrollment data processing
  - Create EnrollmentRepository to handle atomic data storage operations
  - Implement password hashing using Argon2 with salt before storage
  - Generate unique employee_code for each enrollment
  - Process five face images to extract 128-D embeddings using TensorFlow Lite
  - Upload original face images to S3 object storage and store URLs
  - Create employee record with all enrollment data in single transaction
  - Add rollback mechanism for failed enrollments to prevent partial data
  - Write integration tests for complete enrollment workflow
  - _Requirements: 11.5, 12.3, 12.4_

- [ ] 10.3. Add employee enrollment button to main employee list
  - Add "Enroll Employee" button next to each employee row in the main employee table
  - Show button only to users with Manager or Administrator roles (RBAC enforcement)
  - Display "Enrolled" status with green check icon if employee has face_embeddings
  - Display "Enroll Employee" button if face_embeddings array is empty or null
  - Open FaceEnrollmentFlow modal when button is clicked
  - Integrate with existing POST /enrol API to generate and store 128-D face embeddings
  - Handle webcam access errors gracefully with user-friendly prompts
  - Update employee list after successful enrollment to show new status
  - Style button consistently with Material UI design system
  - _Requirements: 11.1, 11.2, 11.3, 12.1, 13.1_

- [ ] 12. Implement face recognition web client
  - Integrate face-api.js library for browser-based face detection and recognition
  - Create face enrollment interface with webcam capture and multiple angle guidance
  - Implement face verification during web-based attendance marking
  - Add face embedding extraction that produces 128-D vectors compatible with mobile
  - Create liveness detection using blink detection and head movement prompts
  - Write unit tests for face recognition accuracy and browser compatibility
  - _Requirements: 6.1, 6.3, 6.4_

- [ ] 13. Set up API Gateway and service orchestration
  - Configure Kong or Traefik API Gateway with rate limiting and authentication
  - Set up service discovery and load balancing for microservices
  - Implement request routing and response aggregation
  - Add API monitoring and logging with request/response tracking
  - Create health check endpoints for all services
  - Write integration tests for complete API workflows through the gateway
  - _Requirements: 8.1, 8.2_

- [ ] 14. Implement comprehensive testing suite
  - Create unit test suite for all backend services with 90%+ code coverage
  - Build integration test suite using Testcontainers for database testing
  - Implement end-to-end tests for complete attendance workflows
  - Add performance tests using k6 for concurrent user scenarios
  - Create security tests for authentication, authorization, and input validation
  - Set up face recognition accuracy testing with dedicated test dataset
  - Write geospatial query performance tests with large boundary datasets
  - _Requirements: 10.1, 10.2, 10.3, 10.4_

- [x] 14.1. Create enhanced enrollment and Super Admin testing suite
  - Write unit tests for Android enrollment input validation (name, email format, password strength)
  - Create integration tests for complete enrollment workflow from Android app to database
  - Add unit tests for face capture and liveness detection functionality
  - Implement UI tests using Espresso for enrollment flow with success/failure scenarios
  - Write unit tests for Super Admin employee table rendering and data display
  - Create integration tests for employee editing and face re-enrollment workflows
  - Add security tests for RBAC enforcement on Super Admin endpoints
  - Write performance tests for face embedding extraction and storage (<2 seconds target)
  - Test atomic enrollment transactions with rollback scenarios
  - _Requirements: 11.1, 11.2, 11.3, 11.4, 11.5, 12.1, 12.2, 13.1, 13.2, 14.1, 14.2_

- [ ] 15. Configure CI/CD pipeline and deployment
  - Set up GitHub Actions or GitLab CI for automated testing and deployment
  - Create Docker images for all microservices with multi-stage builds
  - Configure Kubernetes manifests or Docker Compose for production deployment
  - Set up database migration automation and rollback procedures
  - Implement blue-green or canary deployment strategies
  - Add monitoring and alerting with Prometheus, Grafana, and ELK stack
  - Create automated backup procedures for database and object storage
  - _Requirements: 8.5, 10.5_

- [ ] 16. Implement security hardening and compliance
  - Add input validation and sanitization for all API endpoints
  - Implement Content Security Policy (CSP) for web applications
  - Set up SSL/TLS certificates and enforce HTTPS everywhere
  - Add API rate limiting and DDoS protection
  - Implement audit logging for all sensitive operations
  - Create data encryption at rest and in transit
  - Write security penetration tests and vulnerability assessments
  - _Requirements: 9.4, 9.5_

- [ ] 17. Create data migration and backup systems
  - Implement automated database backup with point-in-time recovery
  - Create object storage lifecycle policies and backup procedures
  - Build data export/import tools for employee and attendance data
  - Add disaster recovery procedures with tested restore processes
  - Implement data retention policies and GDPR compliance features
  - Write tests for backup and restore procedures
  - _Requirements: 10.5_

- [ ] 18. Optimize performance and scalability
  - Implement database query optimization and connection pooling
  - Add Redis caching for frequently accessed data (geofences, employee embeddings)
  - Optimize face recognition inference time to meet <500ms target
  - Implement horizontal scaling for stateless microservices
  - Add CDN integration for static assets and profile pictures
  - Create performance monitoring and alerting for response times
  - Write load tests to validate system performance under concurrent usage
  - _Requirements: 8.2, 10.3_

- [ ] 19. Finalize documentation and deployment guides
  - Create API documentation using OpenAPI/Swagger specifications
  - Write deployment guides for different environments (development, staging, production)
  - Create user manuals for web admin portal and Android application
  - Document troubleshooting guides and common issues
  - Add system architecture diagrams and component interaction flows
  - Create database schema documentation and migration guides
  - _Requirements: 8.5_

- [ ] 20. Conduct final integration testing and user acceptance
  - Perform end-to-end testing of complete attendance workflows
  - Test cross-platform face recognition compatibility between web and mobile
  - Validate geofence accuracy with real GPS coordinates and boundary testing
  - Conduct user acceptance testing with sample construction site scenarios
  - Test offline functionality and data synchronization edge cases
  - Verify system performance under realistic load conditions
  - Create final deployment checklist and go-live procedures
  - _Requirements: 10.1, 10.2, 10.3, 10.4_

- [x] 21. Enhance Android app with role-based login and administrator features
  - Replace direct main screen access with login page showing role selection dropdown
  - Add "Employee Login" and "Administrator Login" options with appropriate authentication
  - Implement System Administrator login for ta@gulfmarvel.com with full access privileges
  - Add functional logout button in top right corner with proper session management
  - Create enrolled employees table below "Recent Attendance" showing name, email, and status
  - Remove geofencing restrictions for System Administrator allowing check-ins from any location
  - Ensure all UI buttons (settings, profile, etc.) are functional for both roles
  - Build new APK for Android 8.0+ with all integrations (Directus/Strapi, PostgreSQL, S3, TensorFlow Lite)
  - _Requirements: 1.4, 3.1, 9.1, 9.2, 13.1, 13.2_

- [x] 22. Fix login role separation and implement real database integration
  - Fix "Employee Login" to only allow enrolled employee authentication, not admin access
  - Restrict "Administrator Login" to only ta@gulfmarvel.com system administrator
  - Implement proper RBAC with Directus/Strapi backend authentication
  - Replace dummy enrolled employees data with real PostgreSQL database queries
  - Fetch actual employee data from employees table (name, email, status, face_embeddings)
  - Display only employees who completed face enrollment process (5-image capture, liveness detection)
  - Integrate with S3 storage for profile images and face data verification
  - Add proper error handling for database connection and authentication failures
  - Build new APK with corrected authentication and real data integration
  - _Requirements: 1.1, 1.2, 9.1, 9.2, 11.5, 12.3, 13.1, 13.2_

- [ ] 23. Fix enrolled employees authentication error and implement real-time face verification
  - Fix "No authentication token available" error in enrolled employees table
  - Display real enrolled employee data with name, email, password (masked), and face embeddings
  - Implement secure face data storage with 128-D embeddings from 5-image capture process
  - Add real-time face verification during check-in using TensorFlow Lite matching
  - Create camera interface that opens on "Check In" and matches current face with enrolled data
  - Display "Successfully checked in!" message when face verification passes
  - Integrate with S3 storage for secure face data retrieval and verification
  - Add HOG/face recognition pattern matching for enhanced security
  - Build new APK with working enrolled employees table and real-time face verification
  - _Requirements: 3.2, 3.3, 6.2, 6.3, 11.5, 12.1, 13.1, 13.2_