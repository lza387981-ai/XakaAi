package com.xaka.ai.engine

/** JNI boundary for the on-device llama.cpp runtime. */
object NativeLlama {
    @Volatile private var loaded = false
    @Volatile private var libraryError: String? = null

    init {
        try { System.loadLibrary("xakaai") } catch (e: UnsatisfiedLinkError) {
            libraryError = e.message ?: "Библиотека xakaai не найдена"
        }
    }

    fun runtimeStatus(): String = libraryError ?: if (loaded) "Модель загружена" else "Движок готов, модель не загружена"
    fun isAvailable(): Boolean = libraryError == null && try { nativeRuntimeAvailable() } catch (_: UnsatisfiedLinkError) { false }
    fun isLoaded(): Boolean = loaded
    fun load(path: String, contextTokens: Int = 2048, threads: Int = 4): Boolean {
        if (!isAvailable()) return false
        loaded = nativeLoadModel(path, contextTokens, threads)
        return loaded
    }
    fun generate(prompt: String, maxTokens: Int = 256): String {
        check(loaded) { "Сначала выбери GGUF-модель" }
        return nativeGenerate(prompt, maxTokens)
    }
    fun release() { if (isAvailable() && loaded) nativeRelease(); loaded = false }

    private external fun nativeRuntimeAvailable(): Boolean
    private external fun nativeLoadModel(path: String, contextTokens: Int, threads: Int): Boolean
    private external fun nativeGenerate(prompt: String, maxTokens: Int): String
    private external fun nativeRelease()
}
