#include <jni.h>

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeRuntimeAvailable(JNIEnv *, jobject) {
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeLoadModel(JNIEnv *, jobject, jstring, jint, jint) {
    return JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeGenerate(JNIEnv *env, jobject, jstring, jint) {
    return env->NewStringUTF("Локальный движок llama.cpp пока не подключён.");
}

extern "C" JNIEXPORT void JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeRelease(JNIEnv *, jobject) {}
