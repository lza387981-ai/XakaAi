# XakaAI — Android local AI assistant

XakaAI is an offline-first Android assistant powered by llama.cpp and GGUF models.

## First launch

1. Install the APK and open XakaAI.
2. Tap **Скачать ИИ** to download the recommended Qwen2.5 1.5B Instruct Q4_K_M model (about 986 MB).
3. Keep the app open while it downloads and loads the model. The app verifies the downloaded file with SHA-256.
4. After the model is loaded, chats can generate answers locally without an internet connection.

You can also import another compatible GGUF model with **Импорт GGUF**. The downloaded model is stored in the app's private files and is not downloaded again on each launch.

## Model and device requirements

- Recommended model: Qwen2.5 1.5B Instruct, Q4_K_M, about 986 MB.
- The model contains knowledge learned during training; it is not omniscient and does not know current events after its training cutoff.
- The app currently builds for ARM64 Android devices (arm64-v8a).
- Inference speed and whether the model fits in memory depend on the phone. Close other apps if loading fails; a smaller GGUF model can be imported instead.
- The model is downloaded from Hugging Face over HTTPS. Once downloaded, ordinary text generation is offline.

## Features

- llama.cpp native inference
- GGUF import and recommended model download
- Separate chats; each chat keeps its own history
- Context is limited to the last 10 messages in the active chat
- Local project workspace

## Build

GitHub Actions builds a debug APK on pushes and manual runs. Open Actions → Android debug build → Artifacts to download `XakaAI-debug-apk`.

## Requirements

- JDK 17
- Android SDK Platform 35
- Android NDK 27.2.12479018
- CMake 3.22.1
- Gradle 8.9
