# DG AI Assistant - Android Studio Project

DG AI Assistant is a high-performance, modular Android AI Assistant app built using Kotlin, Jetpack Compose, and Material Design 3.

## 🚀 Features & Architecture
- **Dual Voice Synthesis Modes**: Natural AI Voice and My Voice Profile.
- **Always Active Assistant Core**: Master ON/OFF toggle, auto-retry on speech timeouts, and clean recognition lifecycle.
- **Hindi, English & Hinglish Speech Recognition**: Built-in multi-lingual intent understanding.
- **Universal App Controller**: Control YouTube, WhatsApp, Camera, Dialer, SMS, Google Maps, Calculator, and Clock.
- **AI Studios Integration**: Central controller for Voice and Video generators.
- **Phone Guard & Sandbox Security**: Malicious intent filter, private sandbox isolation, and suspicious activity defense.
- **Security Audit Logger**: Complete event log with categories, severities, and verified evidence markers.
- **DGI Verification Matrix**: Integrated 15-point automated verification test suite.

---

## 🛠️ How to Open and Build in Android Studio

### Prerequisites
- **Android Studio**: Android Studio Hedgehog (2023.1.1) or Ladybug (2024.2.1+) recommended.
- **JDK**: Java 17 or Java 21 configured in Android Studio (Settings -> Build, Execution, Deployment -> Build Tools -> Gradle -> Gradle JDK).
- **Android SDK**: Android 14 / 15 SDK (compileSdk 36, minSdk 24).

### Step 1: Open the Project
1. Unzip the project folder to your preferred workspace directory.
2. Launch **Android Studio**.
3. Select **File > Open...** and navigate to the extracted project root directory (the folder containing `settings.gradle.kts`).
4. Click **OK** to open.

### Step 2: Gradle Sync
- Android Studio will automatically invoke Gradle sync using the included `gradlew` wrapper.
- Wait for Gradle sync to complete successfully.

### Step 3: Configure Gemini API Key (Optional)
- Copy `.env.example` to `.env` in the project root if you want to provide your Gemini API key:
  ```properties
  GEMINI_API_KEY=your_actual_gemini_api_key_here
  ```
- Alternatively, you can enter the Gemini API Key directly inside the app under **Settings > Configure Gemini API Key**.

### Step 4: Build APK
- To build a Debug APK:
  - From Menu: **Build > Build Bundle(s) / APK(s) > Build APK(s)**
  - Or via Terminal:
    ```bash
    ./gradlew assembleDebug
    ```
- The generated APK will be located at:
  `app/build/outputs/apk/debug/app-debug.apk`

---

## 🔒 Security & Privacy Notice
- This codebase contains **NO** hardcoded passwords, private API keys, or credentials.
- All Android permissions are requested following least-privilege principles (`RECORD_AUDIO`, `CALL_PHONE`, etc.).
