package com.example.data

import com.example.engine.DomainMatcher
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface PasteUploadResult {
  data class Success(val url: String) : PasteUploadResult
  data class Failure(val errorMessage: String) : PasteUploadResult
}

object PasteUploader {

  suspend fun uploadLog(logText: String): PasteUploadResult =
    withContext(Dispatchers.IO) {
      val trimmed = logText.trim()
      if (trimmed.isEmpty()) {
        return@withContext PasteUploadResult.Failure("السجل فارغ")
      }

      // Primary: dpaste.org API (returns plain-text HTTPS URL)
      val dpasteResult = tryUploadDpaste(trimmed)
      if (dpasteResult is PasteUploadResult.Success) {
        return@withContext dpasteResult
      }

      // Secondary fallback: paste.rs
      val pasteRsResult = tryUploadPasteRs(trimmed)
      if (pasteRsResult is PasteUploadResult.Success) {
        return@withContext pasteRsResult
      }

      dpasteResult
    }

  private fun tryUploadDpaste(content: String): PasteUploadResult {
    var conn: HttpURLConnection? = null
    return try {
      val url = URL("https://dpaste.org/api/")
      conn =
        (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 8000
          readTimeout = 8000
          doOutput = true
          setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
          setRequestProperty("User-Agent", "BrowserTV-Diagnostics/1.0")
        }
      val body =
        "format=url&expiry_days=7&content=" + URLEncoder.encode(content, "UTF-8")
      OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
        writer.write(body)
        writer.flush()
      }
      val code = conn.responseCode
      if (code in 200..299) {
        val responseUrl = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
        if (DomainMatcher.isValidHttpsUrl(responseUrl)) {
          val rawUrl =
            if (responseUrl.endsWith("/raw")) responseUrl else responseUrl.trimEnd('/') + "/raw"
          PasteUploadResult.Success(rawUrl)
        } else {
          PasteUploadResult.Failure("استجابة غير متوقعة من خدمة Paste (HTTP $code)")
        }
      } else {
        PasteUploadResult.Failure("تعذر الرفع إلى dpaste.org (HTTP $code)")
      }
    } catch (e: Exception) {
      PasteUploadResult.Failure("تعذر الاتصال بخدمة Paste: ${e.message ?: e::class.java.simpleName}")
    } finally {
      conn?.disconnect()
    }
  }

  private fun tryUploadPasteRs(content: String): PasteUploadResult {
    var conn: HttpURLConnection? = null
    return try {
      val url = URL("https://paste.rs/")
      conn =
        (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 8000
          readTimeout = 8000
          doOutput = true
          setRequestProperty("Content-Type", "text/plain; charset=UTF-8")
          setRequestProperty("User-Agent", "BrowserTV-Diagnostics/1.0")
        }
      OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
        writer.write(content)
        writer.flush()
      }
      val code = conn.responseCode
      if (code in 200..299) {
        val responseUrl = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
        if (DomainMatcher.isValidHttpsUrl(responseUrl)) {
          PasteUploadResult.Success(responseUrl)
        } else {
          PasteUploadResult.Failure("استجابة غير متوقعة من paste.rs (HTTP $code)")
        }
      } else {
        PasteUploadResult.Failure("تعذر الرفع إلى paste.rs (HTTP $code)")
      }
    } catch (e: Exception) {
      PasteUploadResult.Failure("تعذر الاتصال بـ paste.rs: ${e.message ?: e::class.java.simpleName}")
    } finally {
      conn?.disconnect()
    }
  }
}
