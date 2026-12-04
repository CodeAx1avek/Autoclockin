# Auto Clock In - Android App

An Android application that automates clock-in/out in the Keka attendance app based on geo-fencing and scheduled times.

## Features

- 🕐 **Scheduled Automation**: Auto clock-in at configurable times on selected days
- 📍 **Geo-fencing**: Only triggers when you're at your workplace location
- 🤖 **UI Automation**: Uses AccessibilityService to click the clock-in button in Keka
- 🔔 **Notifications**: Shows status notifications for each clock-in attempt
- 📊 **Activity Logs**: View history of all clock-in attempts
- ⚙️ **Settings**: Configure workplace location, schedule, and enabled days

## Requirements

- Android 7.0 (API 24) or higher
- Keka app installed (`com.keka.attendance`)
- Location permissions
- Accessibility service enabled

## Setup Instructions

### 1. Build and Install
```bash
# Open in Android Studio and build, or use Gradle
./gradlew assembleDebug
# Install on device
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 2. Grant Permissions
When you first open the app, grant:
- **Location permission** (required for geo-fencing)
- **Notification permission** (Android 13+)

### 3. Enable Accessibility Service
1. Go to **Settings > Accessibility**
2. Find **"Auto Clock In Service"** in the list
3. Toggle it **ON**
4. Confirm the permission dialog

### 4. Disable Battery Optimization
For reliable background scheduling:
1. Go to **Settings > Apps > Auto Clock In > Battery**
2. Select **"Unrestricted"** or **"Allow background activity"**

### 5. Configure Workplace
1. Open the app > **Settings**
2. Enter your workplace **Latitude** and **Longitude** (get from Google Maps: right-click > "What's here?")
3. Set **Geofence Radius** (default 100m)
4. Set **Clock-in Time** and **Clock-out Time**
5. Select **Enabled Days** (default Mon-Fri)
6. Tap **Save**

### 6. Enable Auto Clock-In
1. Return to main screen
2. Tap **"Enable Auto Clock-In"**
3. The app will now automatically clock you in when you're at work at the scheduled time

## How It Works

```
WorkManager (daily schedule)
    ↓
Check if today is enabled day
    ↓
Check if within time window (±30 min)
    ↓
Get current GPS location
    ↓
Verify within geofence radius
    ↓
Ensure GPS is enabled
    ↓
Launch Keka app
    ↓
AccessibilityService clicks "Clock In" button
    ↓
Log result
```

## Project Structure

```
app/
├── src/main/
│   ├── java/com/example/autoclockin/
│   │   ├── AutoClockInApplication.kt    # Application class with WorkManager config
│   │   ├── MainActivity.kt              # Main UI with status and logs
│   │   ├── SettingsActivity.kt          # Configuration screen
│   │   ├── ClockInWorker.kt             # Background worker for automation
│   │   ├── ClockInAccessibilityService.kt # Accessibility service for UI clicks
│   │   ├── BootReceiver.kt              # Reschedules work after reboot
│   │   ├── Prefs.kt                     # SharedPreferences wrapper
│   │   ├── LogEntry.kt                  # Log data model
│   │   └── LogAdapter.kt                # RecyclerView adapter for logs
│   ├── res/
│   │   ├── layout/                      # XML layouts
│   │   ├── xml/accessibility_config.xml # Accessibility service config
│   │   └── values/                      # Strings, colors, themes
│   └── AndroidManifest.xml
└── build.gradle.kts
```

## Important Notes

### ⚠️ Policy Warning
**Automating attendance systems may violate:**
- Your employer's attendance policy
- Keka's Terms of Service
- Could be considered time fraud

**Use at your own risk.** Consider the reminder-only alternative if concerned.

### Detection Risks
- Consistent exact timing patterns
- Missing manual interaction signatures
- Accessibility service detection by MDM solutions

### Troubleshooting

| Issue | Solution |
|-------|----------|
| Not triggering | Check: Auto enabled, today is enabled day, within time window |
| Location not working | Grant location permission, disable battery optimization |
| Accessibility not clicking | Re-enable accessibility service, check Keka package name |
| WorkManager not running | Disable battery optimization, check Doze mode settings |

## Customization

### Change Keka Package Name
If your Keka app has a different package name, update in:
- `AndroidManifest.xml` (accessibility_config packageNames)
- `ClockInWorker.kt` (launchKekaApp method)
- `ClockInAccessibilityService.kt` (package check)

### Adjust Click Strategies
The accessibility service tries multiple strategies to find the clock-in button:
1. Text match: "Clock In", "Check In"
2. Resource IDs: clock_in_button, btn_clock_in, etc.
3. Heuristic: buttons containing "clock"+"in" or "check"+"in"

Add more IDs/text in `ClockInAccessibilityService.kt` if needed.

## Building from Source

### Prerequisites
- Android Studio Koala or later
- JDK 17+
- Android SDK 34

### Build
```bash
# Debug build
./gradlew assembleDebug

# Release build (requires signing config)
./gradlew assembleRelease
```

## License

This project is for educational/personal use only. Use responsibly and in compliance with applicable policies and laws.

---

**Disclaimer**: This app is provided as-is for educational purposes. The author is not responsible for any consequences of using this app, including but not limited to disciplinary action, termination, or legal issues. Always comply with your employer's policies and the terms of service of any third-party applications.