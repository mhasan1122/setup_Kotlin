# Learn Kotlin

A minimal Android app written in Kotlin for learning the basics. It shows a title, a click counter, and a "Tap Me" button, with the UI built in code in [MainActivity.kt](kotlin/app/src/main/java/com/example/learnkotlin/MainActivity.kt).

## Tech stack

| Tool | Version |
| --- | --- |
| Kotlin | 2.1.20 |
| Android Gradle Plugin | 8.7.2 |
| Gradle (wrapper) | 8.11.1 |
| Java (JDK) | 17 |
| compileSdk / targetSdk | 35 |
| minSdk | 24 (Android 7.0) |

## Prerequisites

1. **JDK 17**
   ```bash
   # macOS (Homebrew)
   brew install --cask temurin@17
   java -version   # should print 17.x
   ```
   Android Studio also ships a bundled JDK you can use instead.

2. **Android Studio** (recommended) – download from <https://developer.android.com/studio>.
   During first launch, install:
   - Android SDK Platform **35**
   - Android SDK Build-Tools
   - Android Emulator and at least one virtual device (AVD)

3. **Android SDK path** – set it in `kotlin/local.properties` (Android Studio creates this automatically):
   ```properties
   sdk.dir=/Users/<your-username>/Library/Android/sdk
   ```
   Or export it in your shell (`~/.zshrc`):
   ```bash
   export ANDROID_HOME="$HOME/Library/Android/sdk"
   export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator"
   ```

## Getting started

### Option A: Android Studio

1. Clone the repository:
   ```bash
   git clone <repo-url>
   ```
2. In Android Studio choose **File → Open** and select the `kotlin/` folder (the one with `settings.gradle.kts`).
3. Wait for Gradle sync to finish.
4. Start an emulator or connect a device with USB debugging on, then click **Run ▶**.

### Option B: Command line

```bash
cd kotlin

# Build a debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Install on a running emulator or connected device
./gradlew installDebug

# Launch the app
adb shell am start -n com.example.learnkotlin/.MainActivity
```

## Project structure

```
kotlin/
├── settings.gradle.kts        # Project name and modules
├── build.gradle.kts           # Plugin versions (AGP, Kotlin)
├── gradle.properties          # Gradle/AndroidX settings
├── gradle/wrapper/            # Gradle wrapper config
└── app/
    ├── build.gradle.kts       # App config: SDK levels, dependencies
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/example/learnkotlin/MainActivity.kt
        └── res/values/strings.xml
```

## Troubleshooting

- **`SDK location not found`** – create `kotlin/local.properties` with `sdk.dir=...` or set `ANDROID_HOME` (see above).
- **`Unsupported class file major version` / JDK errors** – make sure Gradle uses JDK 17: `java -version`, or in Android Studio go to **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**.
- **`adb: command not found`** – add `$ANDROID_HOME/platform-tools` to your `PATH`.
- **`./gradlew: Permission denied`** – run `chmod +x gradlew`.
