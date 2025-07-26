# Deployment Guide

## Development Environment

### Prerequisites
- Docker and Docker Compose
- Node.js 18+
- Python 3.9+
- PostgreSQL with PostGIS
- Redis

### Quick Start
```bash
# Clone repository
git clone <repository-url>
cd geo-attendance-system

# Copy environment variables
cp .env.example .env

# Start infrastructure services
docker compose up -d

# Wait for services to initialize (2-3 minutes)
# Check service health
curl http://localhost:8055/server/health  # Directus
curl http://localhost:3001/health         # Auth Service
curl http://localhost:3002/health         # Geofence Service
curl http://localhost:3003/health         # Face Service

# Access applications
# Directus Admin: http://localhost:8055 (admin@geoattendance.com / admin123)
# Web Admin: http://localhost:3000
# MinIO Console: http://localhost:9001 (minioadmin / minioadmin123)
```

### Service Architecture
```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Web Admin     │    │  Android App    │    │   API Gateway   │
│   (React)       │    │   (Kotlin)      │    │   (Optional)    │
│   Port: 3000    │    │                 │    │   Port: 8080    │
└─────────────────┘    └─────────────────┘    └─────────────────┘
         │                       │                       │
         └───────────────────────┼───────────────────────┘
                                 │
    ┌────────────────────────────┼────────────────────────────┐
    │                            │                            │
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│  Auth Service   │    │ Geofence Service│    │  Face Service   │
│  (Node.js)      │    │   (Node.js)     │    │   (Python)      │
│  Port: 3001     │    │   Port: 3002    │    │   Port: 3003    │
└─────────────────┘    └─────────────────┘    └─────────────────┘
         │                       │                       │
         └───────────────────────┼───────────────────────┘
                                 │
    ┌────────────────────────────┼────────────────────────────┐
    │                            │                            │
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   PostgreSQL    │    │     Redis       │    │     MinIO       │
│   + PostGIS     │    │   (Caching)     │    │ (File Storage)  │
│   Port: 5432    │    │   Port: 6379    │    │   Port: 9000    │
└─────────────────┘    └─────────────────┘    └─────────────────┘
```

## Production Deployment

### Kubernetes Deployment

1. **Prerequisites**
   ```bash
   # Install kubectl and helm
   curl -LO "https://dl.k8s.io/release/$(curl -L -s https://dl.k8s.io/release/stable.txt)/bin/linux/amd64/kubectl"
   curl https://get.helm.sh/helm-v3.12.0-linux-amd64.tar.gz | tar xz
   ```

2. **Deploy Database**
   ```bash
   kubectl apply -f infrastructure/kubernetes/database/
   ```

3. **Deploy Services**
   ```bash
   kubectl apply -f infrastructure/kubernetes/auth-service/
   kubectl apply -f infrastructure/kubernetes/geofence-service/
   kubectl apply -f infrastructure/kubernetes/face-service/
   kubectl apply -f infrastructure/kubernetes/web-admin/
   ```

4. **Configure Ingress**
   ```bash
   # Install NGINX Ingress Controller
   helm upgrade --install ingress-nginx ingress-nginx \
     --repo https://kubernetes.github.io/ingress-nginx \
     --namespace ingress-nginx --create-namespace
   
   # Apply ingress configuration
   kubectl apply -f infrastructure/kubernetes/ingress.yaml
   ```

### Docker Swarm Deployment

```bash
# Initialize swarm
docker swarm init

# Deploy stack
docker stack deploy -c docker-compose.prod.yml geo-attendance

# Scale services
docker service scale geo-attendance_auth-service=3
docker service scale geo-attendance_geofence-service=2
```

### Cloud Deployment (AWS)

1. **Infrastructure as Code**
   ```bash
   cd infrastructure/terraform
   terraform init
   terraform plan
   terraform apply
   ```

2. **EKS Cluster Setup**
   ```bash
   # Create EKS cluster
   eksctl create cluster --name geo-attendance --region us-west-2 --nodes 3

   # Configure kubectl
   aws eks update-kubeconfig --region us-west-2 --name geo-attendance
   ```

3. **RDS PostgreSQL with PostGIS**
   ```bash
   # Create RDS instance with PostGIS
   aws rds create-db-instance \
     --db-instance-identifier geo-attendance-db \
     --db-instance-class db.t3.micro \
     --engine postgres \
     --engine-version 15.4 \
     --allocated-storage 20 \
     --db-name geo_attendance \
     --master-username postgres \
     --master-user-password <secure-password>
   ```

## Environment Configuration

### Production Environment Variables
```bash
# Database
DB_HOST=your-postgres-host
DB_PORT=5432
DB_NAME=geo_attendance
DB_USER=postgres
DB_PASSWORD=<secure-password>

# Redis
REDIS_HOST=your-redis-host
REDIS_PORT=6379
REDIS_PASSWORD=<secure-password>

# S3 Storage
S3_ENDPOINT=https://s3.amazonaws.com
S3_ACCESS_KEY=<aws-access-key>
S3_SECRET_KEY=<aws-secret-key>
S3_BUCKET=geo-attendance-files
S3_REGION=us-west-2

# JWT Security
JWT_SECRET=<generate-secure-random-key>
JWT_EXPIRES_IN=15m
JWT_REFRESH_EXPIRES_IN=7d

# Face Recognition
FACE_RECOGNITION_THRESHOLD=0.6
MAX_FACE_EMBEDDINGS_PER_USER=5

# Geofencing
DEFAULT_GEOFENCE_RADIUS=100
GPS_ACCURACY_THRESHOLD=50

# Notifications
FCM_SERVER_KEY=<firebase-server-key>
SENDGRID_API_KEY=<sendgrid-api-key>
EMAIL_FROM=noreply@yourcompany.com

# Security
BCRYPT_ROUNDS=12
RATE_LIMIT_WINDOW_MS=900000
RATE_LIMIT_MAX_REQUESTS=100
BRUTE_FORCE_MAX_ATTEMPTS=5
BRUTE_FORCE_LOCKOUT_DURATION=900000
```

## Monitoring and Logging

### Prometheus + Grafana
```bash
# Install monitoring stack
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm install monitoring prometheus-community/kube-prometheus-stack
```

### ELK Stack for Logs
```bash
# Install Elasticsearch, Logstash, Kibana
helm repo add elastic https://helm.elastic.co
helm install elasticsearch elastic/elasticsearch
helm install kibana elastic/kibana
helm install logstash elastic/logstash
```

## Security Considerations

1. **SSL/TLS Certificates**
   ```bash
   # Install cert-manager
   helm install cert-manager jetstack/cert-manager --set installCRDs=true
   
   # Configure Let's Encrypt
   kubectl apply -f infrastructure/kubernetes/cert-manager/
   ```

2. **Network Policies**
   ```bash
   kubectl apply -f infrastructure/kubernetes/network-policies/
   ```

3. **RBAC Configuration**
   ```bash
   kubectl apply -f infrastructure/kubernetes/rbac/
   ```

## Backup and Recovery

### Database Backup
```bash
# Automated backup script
#!/bin/bash
BACKUP_DIR="/backups/postgres"
DATE=$(date +%Y%m%d_%H%M%S)
pg_dump -h $DB_HOST -U $DB_USER -d $DB_NAME > $BACKUP_DIR/backup_$DATE.sql
aws s3 cp $BACKUP_DIR/backup_$DATE.sql s3://geo-attendance-backups/
```

### Disaster Recovery
```bash
# Restore from backup
psql -h $DB_HOST -U $DB_USER -d $DB_NAME < backup_20240121_120000.sql
```

## Performance Optimization

### Database Optimization
```sql
-- Create additional indexes for performance
CREATE INDEX CONCURRENTLY idx_attendance_employee_timestamp 
ON attendance_records(employee_id, timestamp_in DESC);

CREATE INDEX CONCURRENTLY idx_geofence_spatial 
ON projects USING GIST(geofence);

-- Analyze query performance
EXPLAIN ANALYZE SELECT * FROM attendance_records 
WHERE employee_id = 'uuid' AND timestamp_in >= '2024-01-01';
```

### Caching Strategy
```bash
# Redis configuration for production
redis-cli CONFIG SET maxmemory 2gb
redis-cli CONFIG SET maxmemory-policy allkeys-lru
```

## Troubleshooting

### Common Issues

1. **PostGIS Extension Not Found**
   ```sql
   -- Manually enable PostGIS
   CREATE EXTENSION IF NOT EXISTS postgis;
   CREATE EXTENSION IF NOT EXISTS postgis_topology;
   ```

2. **Face Recognition Service Memory Issues**
   ```bash
   # Increase memory limits in Kubernetes
   kubectl patch deployment face-service -p '{"spec":{"template":{"spec":{"containers":[{"name":"face-service","resources":{"limits":{"memory":"1Gi"}}}]}}}}'
   ```

3. **Geofence Validation Errors**
   ```bash
   # Check PostGIS functions
   docker exec -it postgres-container psql -U postgres -d geo_attendance -c "SELECT PostGIS_Version();"
   ```

### Health Checks
```bash
# Service health endpoints
curl http://localhost:3001/health  # Auth Service
curl http://localhost:3002/health  # Geofence Service  
curl http://localhost:3003/health  # Face Service
curl http://localhost:8055/server/health  # Directus
```

### Log Analysis
```bash
# View service logs
docker logs geo-attendance-auth
docker logs geo-attendance-geofence
docker logs geo-attendance-face
kubectl logs -f deployment/auth-service
```