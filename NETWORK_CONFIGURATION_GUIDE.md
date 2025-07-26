# Network Configuration Guide for Geo-Attendance Android App

## Problem Solved ✅
The Android app was hardcoded to connect to `10.0.2.2:3001` (Android emulator localhost), but your phone needs to connect to your actual machine at `192.168.100.82`.

## Solutions Implemented

### 1. Immediate Fix ⚡
- **Updated default IP**: Changed from `10.0.2.2` to `192.168.100.82`
- **Your machine's IP**: Based on your `ip addr` output showing `192.168.100.82`
- **Ready to use**: The APK now connects to your machine by default

### 2. Long-term Solution 🔧
- **Settings Screen**: Added a new Settings activity in the app
- **Dynamic Configuration**: Users can now change server IP at runtime
- **Persistent Storage**: Settings are saved and remembered
- **User-Friendly**: Easy-to-use interface with validation

## How to Use the New Settings Feature

### Step 1: Access Settings
1. Open the Geo-Attendance app
2. Login to your account
3. In the main attendance screen, tap the **Settings icon** (⚙️) in the top-right corner

### Step 2: Configure Server
1. In the Settings screen, you'll see:
   - **Server IP Address** field
   - **Server Port** field (default: 3001)
   - Current server URL display
   - Network information and tips

### Step 3: Enter Your Server Details
- **Server IP**: Enter your machine's IP address (e.g., `192.168.100.82`)
- **Server Port**: Usually `3001` for the auth service
- **Save**: Tap "Save Server Settings" button

### Step 4: Verify Connection
- The app will update the connection immediately
- Try logging in or performing attendance actions to test

## Network Setup Requirements

### Your Machine (Server)
- **IP Address**: `192.168.100.82` (from your `ip addr` output)
- **Services Running**: 
  - Auth Service: Port 3001
  - Geofence Service: Port 3002  
  - Face Service: Port 3003

### Your Phone
- **IP Address**: `192.168.100.13` (as mentioned)
- **Network**: Must be on the same network as your machine
- **Connectivity**: Both devices should be able to ping each other

### Docker Services
If you're running services in Docker, make sure they're accessible from the network:
```bash
# Check if services are running
docker ps

# Make sure ports are exposed to the host network
# Services should be accessible at 192.168.100.82:3001, etc.
```

## Troubleshooting

### Connection Issues
1. **Check Network**: Ensure both devices are on the same WiFi network
2. **Test Connectivity**: Try pinging from phone to server IP
3. **Firewall**: Check if firewall is blocking the ports
4. **Docker Network**: Verify Docker services are bound to host network

### App Settings
1. **Reset Settings**: Clear app data if needed
2. **Check URL Format**: Should be `http://IP:PORT` (no trailing slash needed)
3. **Port Numbers**: Verify correct service ports

### Server Status
```bash
# Check if services are listening on the correct ports
netstat -tlnp | grep :3001
netstat -tlnp | grep :3002
netstat -tlnp | grep :3003

# Or using ss command
ss -tlnp | grep :3001
```

## Default Configuration
- **Default Server IP**: `192.168.100.82` (your machine)
- **Default Port**: `3001` (auth service)
- **Full URL**: `http://192.168.100.82:3001/`

## Features Added
✅ **Dynamic Server Configuration**  
✅ **Settings Screen with User-Friendly Interface**  
✅ **Real-time URL Updates**  
✅ **Input Validation**  
✅ **Current Server Display**  
✅ **Network Information and Tips**  
✅ **Persistent Settings Storage**  

## Installation
```bash
# Install the updated APK on your Android device
adb install android-output/geo-attendance-app.apk

# Or transfer the APK file to your phone and install manually
```

The app is now ready to connect to your server at `192.168.100.82` and includes a user-friendly settings screen for future network changes! 🚀