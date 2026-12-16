package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.engine.DomainMatcher
import com.example.model.DiagnosticsSnapshot
import com.example.model.SourceId
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticLogEntry(
  val timestampMs: Long,
  val category: String,
  val sourceId: SourceId?,
  val code: Int?,
  val hostOnly: String,
  val message: String,
)

/**
 * In-memory and crash-file diagnostic error log.
 * Sanitizes URLs down to scheme://host so browsing history and search queries never leak into logs.
 */
class DiagnosticLogStore(context: Context) {

  private val crashFile = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
  private val lock = Any()
  private val entries = ArrayDeque<DiagnosticLogEntry>(MAX_ENTRIES)
  private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

  fun installUncaughtCrashRecorder() {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      runCatching {
        val stack = throwable.stackTraceToString().take(1800)
        val report = "CRASH[${thread.name}]: ${throwable::class.java.simpleName}: ${throwable.message}\n$stack"
        crashFile.writeText(report)
      }
      previous?.uncaughtException(thread, throwable)
    }
  }

  fun record(
    category: String,
    message: String,
    sourceId: SourceId? = null,
    rawUrl: String? = null,
    code: Int? = null,
  ) {
    val safeHost = sanitizeUrlToHostOnly(rawUrl)
    val sanitizedMsg = message.replace(Regex("https?://[^\\s]+")) { m -> sanitizeUrlToHostOnly(m.value) }
    synchronized(lock) {
      if (entries.size >= MAX_ENTRIES) {
        entries.removeFirst()
      }
      entries.addLast(
        DiagnosticLogEntry(
          timestampMs = System.currentTimeMillis(),
          category = category,
          sourceId = sourceId,
          code = code,
          hostOnly = safeHost,
          message = sanitizedMsg.take(260),
        )
      )
    }
  }

  fun readLastCrash(): String? =
    runCatching {
      if (crashFile.exists()) crashFile.readText().takeIf { it.isNotBlank() } else null
    }.getOrNull()

  fun snapshotEntries(): List<DiagnosticLogEntry> = synchronized(lock) { entries.toList() }

  fun clear() {
    synchronized(lock) { entries.clear() }
    runCatching {
      if (crashFile.exists()) crashFile.delete()
    }
  }

  fun buildFullReport(diagnostics: DiagnosticsSnapshot): String {
    val sb = StringBuilder()
    sb.appendLine("=== BrowserTV Diagnostic Log ===")
    sb.appendLine("App: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    sb.appendLine("Android: ${diagnostics.androidRelease} (API ${diagnostics.androidSdkInt})")
    sb.appendLine("ABIs: ${diagnostics.supportedAbis.joinToString(", ").ifEmpty { "unknown" }}")
    sb.appendLine("WebView: ${diagnostics.webViewPackageName} v${diagnostics.webViewVersionName}")
    sb.appendLine("RAM: ${diagnostics.availableRamMb}MB free / ${diagnostics.totalRamMb}MB total (lowMem=${diagnostics.isLowMemory})")

    val crash = readLastCrash()
    if (!crash.isNullOrBlank()) {
      sb.appendLine()
      sb.appendLine("--- Last Uncaught Crash ---")
      sb.appendLine(crash)
    }

    val list = snapshotEntries()
    sb.appendLine()
    sb.appendLine("--- Events (${list.size}) ---")
    if (list.isEmpty()) {
      sb.appendLine("No errors recorded in this session.")
    } else {
      list.forEach { e ->
        val timeStr = synchronized(timeFormat) { timeFormat.format(Date(e.timestampMs)) }
        val src = e.sourceId?.stableId ?: "-"
        val codeStr = e.code?.let { " code=$it" } ?: ""
        val hostStr = if (e.hostOnly.isNotEmpty()) " host=${e.hostOnly}" else ""
        sb.appendLine("[$timeStr][$src][${e.category}$codeStr$hostStr] ${e.message}")
      }
    }
    return sb.toString()
  }

  fun buildCompactQrPayload(diagnostics: DiagnosticsSnapshot): String =
    buildQrTextChunks(diagnostics).firstOrNull().orEmpty()

  fun buildQrTextChunks(
    diagnostics: DiagnosticsSnapshot,
    maxChunkChars: Int = 1500,
  ): List<String> {
    val full = buildFullReport(diagnostics).trim()
    if (full.length <= maxChunkChars) return listOf(full)

    val lines = full.lines()
    val rawChunks = mutableListOf<String>()
    val current = StringBuilder()
    for (line in lines) {
      val safeLine = if (line.length > maxChunkChars - 40) line.take(maxChunkChars - 40) else line
      if (current.isNotEmpty() && current.length + safeLine.length + 1 > maxChunkChars - 24) {
        rawChunks.add(current.toString())
        current.clear()
      }
      if (current.isNotEmpty()) current.append('\n')
      current.append(safeLine)
    }
    if (current.isNotEmpty()) {
      rawChunks.add(current.toString())
    }
    val total = rawChunks.size
    if (total <= 1) return rawChunks
    return rawChunks.mapIndexed { idx, body -> "[${idx + 1}/$total]\n$body" }
  }

  companion object {
    private const val MAX_ENTRIES = 50
    private const val CRASH_FILE_NAME = "last_crash_log.txt"

    fun sanitizeUrlToHostOnly(rawUrl: String?): String {
      if (rawUrl.isNullOrBlank()) return ""
      val host = DomainMatcher.extractHost(rawUrl)
      if (host.isEmpty()) return ""
      val scheme = DomainMatcher.extractScheme(rawUrl)
      return if (scheme.isNotEmpty()) "$scheme://$host" else host
    }
  }
}
