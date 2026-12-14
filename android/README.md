# JARVIS Android AI Assistant (Kotlin + Jetpack Compose)

Designed for **Android 9 (API 28)** and tuned specifically for **Realme C1 (2GB RAM, 16GB storage)**.

## Key Architecture & Safety Highlights
- **Zero API keys in Android source**: All Gemini AI requests go through your secure backend (`BuildConfig.BACKEND_BASE_URL` -> `/api/jarvis/chat`).
- **2GB RAM / 16GB Storage Optimization**: Uses `HttpURLConnection`, `org.json`, Compose Material 3 Core, `largeHeap="false"`, `arm64-v8a` + `armeabi-v7a` ABI filters, vector-only icons, and R8 code/resource shrinking.
- **Strict Call & SMS Confirmation**: JARVIS **never** dials a call or sends an SMS directly from voice/AI output. Every call or SMS opens a confirmation dialog showing the contact, number, and message before execution.
- **Hindi & Hinglish First**: Voice recognition (`hi-IN` / `en-IN`), Hindi Text-to-Speech (`Locale("hi", "IN")`), and both online Gemini AI + offline command parsing.

---

## Install on Your Phone Without a Laptop

### Method 1: GitHub Mobile + Cloud APK Build (Recommended, Zero Laptop)
1. Download the `jarvis-android-project.zip` file directly on your Realme C1.
2. Unzip it using your phone's Files app (or ZArchiver from Play Store).
3. Install **GitHub** from Google Play Store and create a new repository.
4. Upload the unzipped `JarvisAndroid` files (including `.github/workflows/build-apk.yml`).
5. Open the **Actions** tab in GitHub Mobile (or Chrome in Desktop site mode) -> run **Build JARVIS APK**.
6. Wait ~3 minutes, download `jarvis-realme-c1-debug-apk`, unzip, and tap `app-debug.apk` to install.
7. Enable **Install from Unknown Sources** for your browser/Files app when Android prompts.

### Method 2: On-Device Build via Termux (Advanced Phone-Only)
1. Install **Termux** (from F-Droid) on Android.
2. Run:
   ```bash
   pkg update && pkg install openjdk-17 gradle android-tools git
   ```
3. Navigate into `JarvisAndroid` and run `gradle assembleDebug --no-daemon`.
4. Install `app/build/outputs/apk/debug/app-debug.apk`.

---

## Required Permissions & Graceful Handling
- `RECORD_AUDIO`: Used only when tapping the JARVIS microphone button. If denied, text input works seamlessly.
- `CALL_PHONE`: Requested only after confirming a phone call; if denied, safely opens the Android Phone Dialer (`ACTION_DIAL`) pre-filled.
- `SEND_SMS`: Requested only after confirming an SMS; if denied, safely opens your default Messages app (`ACTION_SENDTO`) pre-filled.
- `POST_NOTIFICATIONS` (Android 13+): Requested when adding a reminder; reminders still save to your schedule list even if notifications are denied.
- Flashlight uses `CameraManager.setTorchMode` with `android:required="false"` so devices without flash hardware never crash.
