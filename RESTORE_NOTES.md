# XakaAI Alpha13 restoration notes

## Alpha13 changes
- Added a buildable native stub path when llama.cpp is not present. This allows producing a UI/demo APK once Android SDK, NDK, CMake and Gradle are available.
- Added an explicit JNI capability probe. The app no longer mistakes a successfully loaded stub library for a working inference engine.
- Kept the real llama.cpp backend behind `XAKAAI_WITH_LLAMA=ON`.
- Updated app version metadata and UI label to Alpha13.

## What works in this source tree
- Independent local chat sessions, with a bounded recent-message context from only the active chat.
- Local project/file workspace.
- GGUF file import and model status UI.
- UI/native boundary and a truthful no-runtime fallback.

## What is not verified / not included
- No APK has been built in this environment: Android SDK, NDK, CMake and Gradle are not installed.
- The real llama.cpp source is not included. The real backend has not been compiled against a pinned upstream revision.
- No GGUF model is bundled. Device inference has not been tested.
- With the default CMake option OFF, the app is a UI/demo shell and cannot generate AI answers.

## Build the UI/demo APK
Install Android Studio, JDK 17, Android SDK Platform 35, Android NDK and CMake 3.22.1. Open this folder in Android Studio and build `app` / `assembleDebug`.

## Enable real local inference later
Place a compatible llama.cpp checkout in `third_party/llama.cpp`, then change the CMake argument in `app/build.gradle.kts` to `-DXAKAAI_WITH_LLAMA=ON`. Verify the JNI bridge against that exact llama.cpp revision before distributing the APK. Import a compatible GGUF model from inside the app.
