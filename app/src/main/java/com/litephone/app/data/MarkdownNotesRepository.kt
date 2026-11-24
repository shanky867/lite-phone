package com.litephone.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class MarkdownNote(
    val fileName: String,
    val title: String,
    val content: String,
    val updatedAtEpochMs: Long,
)

/**
 * Stores quick Markdown (`.md`) notes directly under `filesDir/notes` with no database overhead.
 */
class MarkdownNotesRepository(context: Context) {

    private val notesDir = File(context.applicationContext.filesDir, "notes").apply { mkdirs() }

    private val _notes = MutableStateFlow<List<MarkdownNote>>(emptyList())
    val notes: StateFlow<List<MarkdownNote>> = _notes.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val loaded = notesDir.listFiles { file -> file.isFile && file.extension.equals("md", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val raw = runCatching { file.readText() }.getOrDefault("")
                val titleLine = raw.lineSequence()
                    .firstOrNull { it.isNotBlank() }
                    ?.removePrefix("#")
                    ?.trim()
                    ?.ifEmpty { file.nameWithoutExtension }
                    ?: file.nameWithoutExtension
                MarkdownNote(
                    fileName = file.name,
                    title = titleLine,
                    content = raw,
                    updatedAtEpochMs = file.lastModified(),
                )
            }
        _notes.value = loaded
    }

    suspend fun saveNote(fileName: String?, content: String) = withContext(Dispatchers.IO) {
        val cleaned = content.trimEnd()
        if (cleaned.isBlank()) return@withContext
        val targetName = if (!fileName.isNullOrBlank()) {
            val safe = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            if (safe.endsWith(".md")) safe else "$safe.md"
        } else {
            val firstWords = cleaned.lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.removePrefix("#")
                ?.trim()
                ?.lowercase()
                ?.replace(Regex("[^a-z0-9]+"), "_")
                ?.trim('_')
                ?.take(24)
                .orEmpty()
            val prefix = firstWords.ifEmpty { "note" }
            "${prefix}_${System.currentTimeMillis() / 1000L}.md"
        }
        val targetFile = File(notesDir, targetName)
        targetFile.writeText(cleaned)
        refresh()
    }

    suspend fun deleteNote(fileName: String) = withContext(Dispatchers.IO) {
        val targetFile = File(notesDir, fileName)
        runCatching { targetFile.delete() }
        refresh()
    }
}
