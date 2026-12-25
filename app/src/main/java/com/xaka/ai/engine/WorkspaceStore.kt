package com.xaka.ai.engine

import android.content.Context
import java.io.File

class WorkspaceStore(context: Context) {
    private val root = File(context.filesDir, "xaka_projects").apply { mkdirs() }
    data class Entry(val name: String, val folder: Boolean)

    fun projects(): List<String> = root.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted() ?: emptyList()
    fun createProject(name: String): Boolean {
        val safe = clean(name) ?: return false
        return File(root, safe).mkdirs()
    }
    fun deleteProject(name: String): Boolean = resolve(name)?.takeIf { it.isDirectory }?.deleteRecursively() ?: false
    fun entries(project: String, folder: String = ""): List<Entry> {
        val dir = resolve(project, folder) ?: return emptyList()
        return dir.listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name })?.map { Entry(it.name, it.isDirectory) } ?: emptyList()
    }
    fun createEntry(project: String, folder: String, name: String, isFolder: Boolean): Boolean {
        val safe = clean(name) ?: return false
        val parent = resolve(project, folder) ?: return false
        val file = File(parent, safe)
        return if (isFolder) file.mkdir() else file.createNewFile()
    }
    fun read(project: String, path: String): String? = resolve(project, path)?.takeIf { it.isFile && it.length() <= 512 * 1024 }?.readText()
    fun write(project: String, path: String, text: String): Boolean {
        val file = resolve(project, path) ?: return false
        if (text.toByteArray().size > 512 * 1024) return false
        return try { file.parentFile?.mkdirs(); file.writeText(text); true } catch (_: Exception) { false }
    }
    fun delete(project: String, path: String): Boolean = resolve(project, path)?.deleteRecursively() ?: false

    private fun clean(value: String): String? = value.trim().takeIf { it.isNotEmpty() && it != "." && it != ".." && !it.contains('/') && !it.contains('\\') }
    private fun resolve(project: String, path: String = ""): File? {
        val p = clean(project) ?: return null
        val base = File(root, p).canonicalFile
        if (!base.path.startsWith(root.canonicalPath + File.separator)) return null
        if (path.isBlank()) return base
        val target = File(base, path).canonicalFile
        return target.takeIf { it.path.startsWith(base.path + File.separator) || it == base }
    }
}
