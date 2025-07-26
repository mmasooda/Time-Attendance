#!/bin/bash

echo "🚀 Building Android APK for Geo-Attendance System..."

# Create output directory
mkdir -p android-output

# Build APK using Docker with Android SDK
docker run --rm \
  -v $(pwd)/clients/android-app:/workspace \
  -v $(pwd)/android-output:/output \
  -w /workspace \
  openjdk:17-jdk bash -c "
    # Install Android SDK
    microdnf install -y wget unzip || (apt-get update && apt-get install -y wget unzip) || (yum install -y wget unzip)
    
    # Download and setup Android SDK
    export ANDROID_SDK_ROOT=/opt/android-sdk
    mkdir -p \$ANDROID_SDK_ROOT/cmdline-tools
    cd \$ANDROID_SDK_ROOT/cmdline-tools
    wget -q https://dl.google.com/android/repository/commandlinetools-linux-9477386_latest.zip
    unzip -q commandlinetools-linux-9477386_latest.zip
    mv cmdline-tools latest
    
    # Set PATH
    export PATH=\$PATH:\$ANDROID_SDK_ROOT/cmdline-tools/latest/bin:\$ANDROID_SDK_ROOT/platform-tools
    
    # Accept licenses and install required packages
    yes | sdkmanager --licenses > /dev/null 2>&1
    sdkmanager 'platform-tools' 'platforms;android-34' 'build-tools;34.0.0' > /dev/null 2>&1
    
    # Go back to workspace and build
    cd /workspace
    
    # Create local.properties
    echo \"sdk.dir=\$ANDROID_SDK_ROOT\" > local.properties
    
    # Make gradlew executable
    chmod +x ./gradlew
    
    # Build APK
    ./gradlew assembleDebug --no-daemon
    
    # Copy APK to output
    if [ -f app/build/outputs/apk/debug/app-debug.apk ]; then
        cp app/build/outputs/apk/debug/app-debug.apk /output/geo-attendance-app.apk
        echo '✅ APK built successfully!'
        echo '📱 APK location: android-output/geo-attendance-app.apk'
    else
        echo '❌ APK build failed!'
        exit 1
    fi
"

if [ -f android-output/geo-attendance-app.apk ]; then
    echo ""
    echo "🎉 Android APK Ready!"
    echo "📍 Location: $(pwd)/android-output/geo-attendance-app.apk"
    echo "📱 Install on device: adb install android-output/geo-attendance-app.apk"
    echo ""
    ls -lh android-output/geo-attendance-app.apk
else
    echo "❌ APK build failed. Check the logs above."
fi