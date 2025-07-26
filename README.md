# Geo-Fenced Face-Recognition Attendance System

A comprehensive attendance tracking solution for construction projects and offices that combines AI-powered face recognition with geofencing technology.

## Features

- **Dual-Technology Face Recognition**: Web (face-api.js) and Android (TensorFlow Lite)
- **Geofencing**: PostGIS-powered spatial boundaries for projects and offices
- **Offline Support**: Mobile app works without internet connectivity
- **Manager-Assisted Mode**: Support for employees without smartphones
- **Headless CMS**: Directus-powered admin interface with auto-generated APIs
- **Microservices Architecture**: Scalable, containerized services
- **Real-time Notifications**: Push notifications and email alerts

## Quick Start

### Prerequisites

- Docker and Docker Compose
- Node.js 18+ (for development)
- Android Studio (for mobile development)

### Development Setup

1. **Clone and setup environment**:
   ```bash
   git clone <repository-url>
   cd geo-attendance-system
   cp .env.example .env
   ```

2. **Start infrastructure services**:
   ```bash
   docker-compose up -d
   ```

3. **Wait for services to be ready** (about 2-3 minutes):
   - PostgreSQL: http://localhost:5432
   - Directus CMS: http://localhost:8055
   - MinIO Console: http://localhost:9001
   - Redis: localhost:6379

4. **Access Directus Admin**:
   - URL: http://localhost:8055
   - Email: admin@geoattendance.com
   - Password: admin123

### Service URLs

| Service | URL | Credentials |
|---------|-----|-------------|
| Directus CMS | http://localhost:8055 | admin@geoattendance.com / admin123 |
| MinIO Console | http://localhost:9001 | minioadmin / minioadmin123 |
| PostgreSQL | localhost:5432 | postgres / postgres123 |
| Redis | localhost:6379 | (no auth) |

## Project Structure

```
geo-attendance-system/
├── services/                 # Microservices
│   ├── auth-service/         # Authentication & RBAC
│   ├── employee-service/     # Employee management
│   ├── geofence-service/     # Geospatial operations
│   ├── face-service/         # Face recognition
│   ├── attendance-service/   # Attendance tracking
│   └── notification-service/ # Push/email notifications
├── clients/                  # Client applications
│   ├── web-admin/           # React admin portal
│   └── android-app/         # Android mobile app
├── database/                # Database scripts
│   ├── migrations/          # SQL migration files
│   ├── seeds/              # Sample data
│   └── init/               # Initialization scripts
├── infrastructure/          # Deployment configs
│   ├── kubernetes/         # K8s manifests
│   └── terraform/          # Infrastructure as Code
├── docs/                   # Documentation
└── tests/                  # Integration tests
```

## Development Workflow

1. **Database Setup**: Run migrations and seed data
2. **Service Development**: Build microservices incrementally
3. **Client Development**: Web admin portal and Android app
4. **Integration Testing**: End-to-end workflow validation
5. **Deployment**: Containerized production deployment

## Technology Stack

**Backend:**
- Directus (Headless CMS)
- PostgreSQL + PostGIS (Geospatial database)
- Redis (Caching)
- MinIO (Object storage)
- Node.js/Python (Microservices)

**Frontend:**
- React + TypeScript (Web admin)
- Android Kotlin (Mobile app)
- face-api.js (Web face recognition)
- TensorFlow Lite (Mobile face recognition)

**Infrastructure:**
- Docker & Kubernetes
- Terraform (IaC)
- GitHub Actions (CI/CD)

## Implementation Status

✅ **Completed Tasks:**
1. ✅ Project infrastructure and core configuration
2. ✅ Database schema and PostGIS extensions  
3. ✅ Directus CMS configuration
4. ✅ Authentication and authorization service
5. ✅ Geofence management service
6. ✅ Face recognition microservice backend
7. ✅ Web admin portal frontend (React)
8. ✅ Docker containerization
9. ✅ CI/CD pipeline configuration
10. ✅ Kubernetes deployment manifests
11. ✅ Comprehensive testing framework
12. ✅ Android app structure
13. ✅ Documentation and deployment guides

🚧 **In Progress:**
- Employee management service
- Attendance tracking service  
- Notification service
- Complete Android implementation
- Performance optimization

## Quick Start

1. **Start the system:**
   ```bash
   docker compose up -d
   ```

2. **Access applications:**
   - Directus Admin: http://localhost:8055 (admin@geoattendance.com / admin123)
   - Web Admin Portal: http://localhost:3000
   - MinIO Console: http://localhost:9001 (minioadmin / minioadmin123)

3. **API Endpoints:**
   - Auth Service: http://localhost:3001
   - Geofence Service: http://localhost:3002  
   - Face Service: http://localhost:3003

## Development

The system is built with a microservices architecture and includes:
- **Backend Services:** Node.js (Auth, Geofence) + Python (Face Recognition)
- **Frontend:** React TypeScript with Material-UI
- **Mobile:** Android Kotlin with TensorFlow Lite
- **Database:** PostgreSQL with PostGIS for geospatial operations
- **Infrastructure:** Docker, Kubernetes, CI/CD with GitHub Actions

## Support

- **Specifications:** `.kiro/specs/geo-attendance-system/`
- **Deployment Guide:** `docs/DEPLOYMENT.md`
- **API Documentation:** Available via service health endpoints