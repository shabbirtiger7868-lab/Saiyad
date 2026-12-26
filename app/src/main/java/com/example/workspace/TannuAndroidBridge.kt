package com.example.workspace

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream

class TannuAndroidBridge(
  private val context: Context,
  private val onMessage: (String) -> Unit,
  private val onLogoutRequested: () -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())

  private val allowedExtensions =
    setOf("pdf", "csv", "xlsx", "xls", "json", "png", "jpg", "jpeg", "txt")

  @JavascriptInterface
  fun saveFile(fileName: String, mimeType: String, base64Data: String) {
    try {
      val safeName = sanitizeFileName(fileName)
      val safeMime = sanitizeMimeType(mimeType, safeName)
      val bytes = decodeBase64Payload(base64Data)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values =
          ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
            put(MediaStore.Downloads.MIME_TYPE, safeMime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
          }
        val resolver = context.contentResolver
        val uri =
          resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("MediaStore insert failed")
        resolver.openOutputStream(uri)?.use { stream -> stream.write(bytes) }
          ?: throw IllegalStateException("OutputStream unavailable")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
      } else {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        if (!dir.exists()) dir.mkdirs()
        val outFile = confineFile(dir, safeName)
        FileOutputStream(outFile).use { it.write(bytes) }
      }

      notifyMain(context.getString(R.string.msg_file_saved, safeName))
    } catch (_: Exception) {
      notifyMain(context.getString(R.string.msg_file_save_failed))
    }
  }

  @JavascriptInterface
  fun shareFile(fileName: String, mimeType: String, base64Data: String, text: String) {
    try {
      val safeName = sanitizeFileName(fileName)
      val safeMime = sanitizeMimeType(mimeType, safeName)
      val bytes = decodeBase64Payload(base64Data)

      val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
      val targetFile = confineFile(exportDir, safeName)
      FileOutputStream(targetFile).use { it.write(bytes) }

      val uri =
        FileProvider.getUriForFile(
          context,
          "${context.packageName}.fileprovider",
          targetFile,
        )
      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = safeMime
          putExtra(Intent.EXTRA_STREAM, uri)
          if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text.take(4000))
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      mainHandler.post {
        val chooser =
          Intent.createChooser(shareIntent, context.getString(R.string.share_chooser_title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        context.startActivity(chooser)
      }
    } catch (_: Exception) {
      notifyMain(context.getString(R.string.msg_file_share_failed))
    }
  }

  @JavascriptInterface
  fun shareText(text: String) {
    val safeText = text.take(8000)
    if (safeText.isBlank()) return
    mainHandler.post {
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, safeText)
        }
      val chooser =
        Intent.createChooser(intent, context.getString(R.string.share_chooser_title)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(chooser)
    }
  }

  @JavascriptInterface
  fun requestLogout() {
    mainHandler.post { onLogoutRequested() }
  }

  private fun sanitizeFileName(raw: String): String {
    val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
    val cleaned =
      base.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.').take(96).ifBlank { "export.pdf" }
    val ext = cleaned.substringAfterLast('.', "").lowercase()
    return if (ext in allowedExtensions) cleaned else "${cleaned.substringBeforeLast('.')}.pdf"
  }

  private fun sanitizeMimeType(raw: String, fileName: String): String {
    val clean = raw.trim().lowercase()
    if (clean.matches(Regex("^[a-z]+/[a-z0-9.+-]+$"))) return clean
    return when (fileName.substringAfterLast('.', "").lowercase()) {
      "pdf" -> "application/pdf"
      "csv" -> "text/csv"
      "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      "xls" -> "application/vnd.ms-excel"
      "json" -> "application/json"
      "png" -> "image/png"
      "jpg", "jpeg" -> "image/jpeg"
      else -> "text/plain"
    }
  }

  private fun decodeBase64Payload(raw: String): ByteArray {
    val payload = if (raw.contains(",")) raw.substringAfter(",") else raw
    val bytes = Base64.decode(payload, Base64.DEFAULT)
    require(bytes.size <= MAX_FILE_BYTES) { "File exceeds maximum size" }
    return bytes
  }

  private fun confineFile(baseDir: File, fileName: String): File {
    val baseCanonical = baseDir.canonicalPath
    val candidate = File(baseDir, fileName)
    val candidateCanonical = candidate.canonicalPath
    require(candidateCanonical.startsWith(baseCanonical + File.separator)) {
      "Resolved path escapes target directory"
    }
    return candidate
  }

  private fun notifyMain(message: String) {
    mainHandler.post { onMessage(message) }
  }

  companion object {
    private const val MAX_FILE_BYTES = 25 * 1024 * 1024 // 25 MB cap
  }
}
