package com.example.data.system

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class FileAnalysisReport(
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val lineCount: Int,
  val wordCount: Int,
  val charCount: Int,
  val detectedFormat: String,
  val previewExcerpt: String,
  val isTruncated: Boolean,
)

class LocalFileAnalyzer(private val context: Context) {
  suspend fun analyze(uri: Uri): Result<FileAnalysisReport> = withContext(Dispatchers.IO) {
    runCatching {
      val cr = context.contentResolver
      var name = "selected_file"
      var size = 0L
      cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
          if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
        }
      }

      val mime = cr.getType(uri) ?: "application/octet-stream"
      val maxReadChars = 120_000
      val builder = StringBuilder()
      var truncated = false

      cr.openInputStream(uri)?.use { stream ->
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
          val buffer = CharArray(4096)
          while (true) {
            val read = reader.read(buffer)
            if (read <= 0) break
            val remaining = maxReadChars - builder.length
            if (read > remaining) {
              builder.append(buffer, 0, remaining)
              truncated = true
              break
            } else {
              builder.append(buffer, 0, read)
            }
          }
        }
      } ?: error("Unable to open selected file stream.")

      val text = builder.toString()
      val lines = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1
      val words = text.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+"))?.size ?: 0
      val format = detectFormat(name, mime)
      val preview = text.take(1200)

      FileAnalysisReport(
        fileName = name,
        mimeType = mime,
        sizeBytes = if (size > 0) size else text.toByteArray(Charsets.UTF_8).size.toLong(),
        lineCount = lines,
        wordCount = words,
        charCount = text.length,
        detectedFormat = format,
        previewExcerpt = preview,
        isTruncated = truncated,
      )
    }
  }

  private fun detectFormat(fileName: String, mime: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when (ext) {
      "kt", "kts" -> "Kotlin Source"
      "java" -> "Java Source"
      "py" -> "Python Source"
      "ts", "tsx" -> "TypeScript Source"
      "js", "jsx" -> "JavaScript Source"
      "json" -> "JSON Data"
      "xml" -> "XML Document"
      "md" -> "Markdown"
      "csv" -> "CSV Spreadsheet"
      "sql" -> "SQL Script"
      "txt", "log" -> "Plain Text"
      "yaml", "yml" -> "YAML Config"
      else -> when {
        mime.startsWith("text/") -> "Text Document"
        mime.contains("json") -> "JSON Data"
        mime.contains("pdf") -> "PDF (Cloud parser needed for full extraction)"
        else -> mime.substringAfter('/').uppercase().ifBlank { "Document" }
      }
    }
  }
}
