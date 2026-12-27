package com.xaka.ai.engine

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class LocalAiEngine(private val context: Context) {
    private val modelFile = File(context.filesDir, "models/active-model.gguf")
    fun hasModel(): Boolean = modelFile.exists() && modelFile.length() > 0
    fun status(): String = when {
        !NativeLlama.isAvailable() -> "Нативный движок не собран. Нужен llama.cpp + Android NDK."
        !hasModel() -> "Скачай рекомендованную модель или импортируй GGUF"
        else -> NativeLlama.runtimeStatus()
    }

    /** Qwen2.5 1.5B Instruct, Q4_K_M: ~986 MB. Downloaded once and kept locally. */
    fun downloadRecommended(onProgress: (Long, Long) -> Unit): File {
        val dir = modelFile.parentFile ?: error("Не удалось создать каталог модели")
        dir.mkdirs()
        val temp = File(dir, "model.download")
        val url = URL("https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "XakaAI-Android/1.0")
        }
        try {
            connection.connect()
            require(connection.responseCode in 200..299) { "Сервер модели ответил: HTTP ${connection.responseCode}" }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    var done = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        done += count
                        onProgress(done, total)
                    }
                }
            }
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            connection.disconnect()
        }
        require(temp.length() > 900L * 1024 * 1024) { "Загрузка неполная: файл меньше ожидаемого размера" }
        val digest = MessageDigest.getInstance("SHA-256")
        temp.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        require(hash == "1adf0b11065d8ad2e8123ea110d1ec956dab4ab038eab665614adba04b6c3370") {
            "Проверка SHA-256 не прошла. Файл удалён."
        }
        if (modelFile.exists()) modelFile.delete()
        check(temp.renameTo(modelFile)) { "Не удалось сохранить модель" }
        return modelFile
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
        check(hasModel()) { "Сначала скачай или импортируй GGUF-модель" }
        return NativeLlama.load(modelFile.absolutePath, contextTokens, threads)
    }

    fun answer(contextText: String): String {
        val prompt = "<|im_start|>system\nТы XakaAI — универсальный ИИ-помощник. Отвечай на русском, если пользователь пишет по-русски. Будь точным, полезным и честно говори, если не знаешь ответа.\n<|im_end|>\n" +
            contextText.lineSequence().joinToString("\n") { line ->
                when {
                    line.startsWith("user: ") -> "<|im_start|>user\n${line.removePrefix("user: ")}\n<|im_end|>"
                    line.startsWith("assistant: ") -> "<|im_start|>assistant\n${line.removePrefix("assistant: ")}\n<|im_end|>"
                    else -> line
                }
            } + "\n<|im_start|>assistant\n"
        return NativeLlama.generate(prompt, 256)
    }

    fun unload() = NativeLlama.release()
    fun modelSizeMb(): Long = if (hasModel()) modelFile.length() / (1024 * 1024) else 0
}
