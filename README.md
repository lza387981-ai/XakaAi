# XakaAI — Android local AI assistant

Android-first, offline-first assistant shell. The current Alpha13 source includes independent chat sessions, bounded active-chat context (last 10 messages), local project workspace, GGUF import UI, and a JNI boundary.

**Important:** the default build is a demo shell using a native stub. It does not generate AI answers until the real llama.cpp backend is added, compiled and tested with a compatible GGUF model. No model is bundled.

## Build
GitHub Actions builds a debug APK on pushes and manual runs. Open Actions → Android debug build → Artifacts to download `XakaAI-debug-apk`.

## Requirements
- JDK 17
- Android SDK Platform 35
- Android NDK and CMake 3.22.1
- Gradle 8.9

See `RESTORE_NOTES.md` and `third_party/README.md` for current limitations and next steps.
