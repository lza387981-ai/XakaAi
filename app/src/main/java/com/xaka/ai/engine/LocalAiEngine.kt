package com.xaka.ai.engine

import android.content.Context
import android.net.Uri
import java.io.File

class LocalAiEngine(private val context: Context) {
    private val modelFile = File(context.filesDir, "models/active-model.gguf")
    fun hasModel(): Boolean = modelFile.exists() && modelFile.length() > 0
    fun status(): String = when {
        !NativeLlama.isAvailable() -> "Нативный движок не собран. Нужен llama.cpp + Android NDK."
        !hasModel() -> "Импортируй GGUF-модель"
        else -> NativeLlama.runtimeStatus()
    }

    fun importModel(uri: Uri): File {
        val dir = modelFile.parentFile ?: error("Не удалось создать каталог модели")
        dir.mkdirs()
        val temp = File(dir, "model.importing")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Не удалось открыть выбранный файл" }
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        require(temp.length() > 1024 * 1024) { "Файл слишком маленький для GGUF-модели" }
        val header = ByteArray(4)
        temp.inputStream().use { require(it.read(header) == 4 && String(header) == "GGUF") { "Это не GGUF-файл" } }
        if (modelFile.exists()) modelFile.delete()
        check(temp.renameTo(modelFile)) { "Не удалось сохранить модель" }
        return modelFile
    }

    fun load(contextTokens: Int = 2048, threads: Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)): Boolean {
        check(hasModel()) { "Сначала импортируй GGUF-модель" }
        return NativeLlama.load(modelFile.absolutePath, contextTokens, threads)
    }
    fun answer(contextText: String): String = NativeLlama.generate(contextText, 256)
    fun unload() = NativeLlama.release()
    fun modelSizeMb(): Long = if (hasModel()) modelFile.length() / (1024 * 1024) else 0
}
