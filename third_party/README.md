# llama.cpp runtime dependency

This source archive contains the XakaAI JNI bridge and CMake integration, but does not vendor the upstream llama.cpp source or a GGUF model.

To supply the native runtime, clone upstream into this exact path from the project root:

```bash
git clone --depth 1 https://github.com/ggml-org/llama.cpp.git third_party/llama.cpp
```

Then install Android Studio, Android SDK Platform 35, Android NDK, CMake 3.22.1, and use JDK 17 for Android Gradle Plugin 8.7.3. Build with `gradle :app:assembleDebug` or Android Studio.

The JNI bridge uses llama.cpp's C API. Upstream API changes can require a small compatibility update in `app/src/main/cpp/native-lib.cpp`. No model is bundled. Import a compatible GGUF model from inside the app; model files can be large and memory requirements vary significantly.

Native compilation and APK installation are not claimed as verified in this environment.
