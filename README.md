# Android Studio Mobile

**Presented By RVK EDITION**

A fully functional mobile-based multi-platform IDE application that brings the power of Android Studio to your mobile device. Optimized for 9:16 screen ratio responsive layout.

## Features

### Code Editor
- Real-time syntax highlighting (Kotlin, Java, Python, C++, Dart, JavaScript, XML, JSON)
- Android Studio Darcula color scheme
- Real-time error detection with red underlines
- Auto-complete suggestions
- Line numbers, word wrap, dark/light mode
- Multi-tab editing with file modification indicators

### Terminal
- Fully working shell terminal with chmod support
- Gradle build command support (`sh gradlew assembleDebug`)
- Color-coded output (errors, warnings, success)
- Process management (start/stop)

### Multi-Platform Project Creation
- **Native Android** (Kotlin/Java) with Jetpack Compose
- **Python** with project structure
- **React Native** with package.json
- **C++** with CMakeLists.txt
- **Flutter** (Dart) with pubspec.yaml

### Dual-Backend Architecture

#### C++ (Core Execution & JNI Bridge)
- Direct shell command execution via JNI
- Process spawning and lifecycle management
- Memory management and monitoring
- APK compilation engine triggers and file permission management (chmod)

#### Python (Local Server & Live Sync Manager)
- Background WebSocket server for real-time communication
- Live Gradle sync and dependency resolution
- Build log parsing and streaming to UI

### Build Engine
- Real APK compilation on device
- Dynamic JAVA_HOME configuration
- Bypass execute restrictions using `sh gradlew`
- chmod 755 for gradlew before build
- Live WebSocket log streaming to terminal UI

### Auto-Download Initialization Engine
Downloads and configures: SDK Tools, JDK 17/21, NDK, Gradle 8.14.4/9.3.0/9.4.0, Flutter, Node.js, Python — all to internal storage to avoid FAT32 execute restrictions.

## Building

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

## License

Proprietary - RVK EDITION
