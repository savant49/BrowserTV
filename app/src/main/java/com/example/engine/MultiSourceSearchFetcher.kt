package com.example.engine

import com.example.model.SearchResultItem
import com.example.model.SourceConfig
import com.example.model.SourceId
import com.example.model.SourceSearchGroup
import com.example.model.SourceSearchStatus
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sequential, low-memory HTML search fetcher for configured source search templates.
 * Never guesses search endpoints, never runs parallel WebViews, and never bypasses bot checks.
 */
object MultiSourceSearchFetcher {

  private const val MAX_HTML_BYTES = 256 * 1024
  private const val CONNECT_TIMEOUT_MS = 6500
  private const val READ_TIMEOUT_MS = 7500

  suspend fun fetchSingleSource(
    source: SourceConfig,
    rawQuery: String,
    onErrorLog: (sourceId: SourceId, url: String, code: Int?, message: String) -> Unit = { _, _, _, _ -> },
  ): SourceSearchGroup =
    withContext(Dispatchers.IO) {
      val cleanQuery = rawQuery.trim()
      if (cleanQuery.isEmpty()) {
        return@withContext SourceSearchGroup(
          source = source,
          status = SourceSearchStatus.IDLE,
        )
      }

      when (val resolution = SearchUrlBuilder.resolveSearchTarget(source, cleanQuery)) {
        is SearchResolution.HomepageFallback -> {
          SourceSearchGroup(
            source = source,
            status = SourceSearchStatus.NO_TEMPLATE,
            searchPageUrl = resolution.homepageUrl,
            statusDetail = "قالب البحث غير مهيأ — افتح الموقع للبحث يدوياً أو أضف القالب من الإعدادات",
          )
        }
        is SearchResolution.UnconfiguredSource -> {
          SourceSearchGroup(
            source = source,
            status = SourceSearchStatus.NO_TEMPLATE,
            searchPageUrl = null,
            statusDetail = "رابط الموقع غير مهيأ في الإعدادات",
          )
        }
        is SearchResolution.SearchTemplateUrl -> {
          fetchAndParse(source, resolution.url, cleanQuery, onErrorLog)
        }
      }
    }

  private fun fetchAndParse(
    source: SourceConfig,
    searchUrl: String,
    query: String,
    onErrorLog: (sourceId: SourceId, url: String, code: Int?, message: String) -> Unit,
  ): SourceSearchGroup {
    var conn: HttpURLConnection? = null
    return try {
      val url = URL(searchUrl)
      conn =
        (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          instanceFollowRedirects = true
          connectTimeout = CONNECT_TIMEOUT_MS
          readTimeout = READ_TIMEOUT_MS
          setRequestProperty("Accept", "text/html,application/xhtml+xml")
          setRequestProperty("Accept-Language", "ar,en;q=0.8")
        }

      val code = conn.responseCode
      if (code !in 200..299) {
        val msg =
          if (code == 403 || code == 503 || code == 429) {
            "الموقع يطلب تحققاً تفاعلياً داخل المتصفح (HTTP $code)"
          } else {
            "استجابة غير ناجحة من الموقع (HTTP $code)"
          }
        onErrorLog(source.id, searchUrl, code, msg)
        return SourceSearchGroup(
          source = source,
          status = SourceSearchStatus.ERROR_OR_CHALLENGE,
          searchPageUrl = searchUrl,
          statusDetail = msg,
        )
      }

      val finalUrl = conn.url?.toString().orEmpty().ifEmpty { searchUrl }
      val finalHost = DomainMatcher.extractHost(finalUrl)
      val configuredHost = DomainMatcher.extractHost(source.homepageUrl)
      if (
        finalHost.isNotEmpty() &&
          configuredHost.isNotEmpty() &&
          !DomainMatcher.isSameSiteHost(finalHost, configuredHost)
      ) {
        val msg = "تم توجيه البحث لمضيف مختلف ($finalHost) — افتحه يدوياً للمراجعة"
        onErrorLog(source.id, searchUrl, code, msg)
        return SourceSearchGroup(
          source = source,
          status = SourceSearchStatus.ERROR_OR_CHALLENGE,
          searchPageUrl = searchUrl,
          statusDetail = msg,
        )
      }

      val html = readBoundedText(conn)
      val items = parseSearchLinks(source.id, finalUrl, html, query)
      if (items.isEmpty()) {
        SourceSearchGroup(
          source = source,
          status = SourceSearchStatus.NO_RESULTS,
          searchPageUrl = searchUrl,
          statusDetail = "لم يتم العثور على روابط مطابقة في الصفحة الثابتة — جرب فتح صفحة البحث داخل المتصفح",
        )
      } else {
        SourceSearchGroup(
          source = source,
          status = SourceSearchStatus.RESULTS_FOUND,
          results = items,
          searchPageUrl = searchUrl,
          statusDetail = "تم العثور على ${items.size} نتيجة",
        )
      }
    } catch (e: Exception) {
      val msg = "تعذر الجلب: ${e.message ?: e::class.java.simpleName}"
      onErrorLog(source.id, searchUrl, null, msg)
      SourceSearchGroup(
        source = source,
        status = SourceSearchStatus.ERROR_OR_CHALLENGE,
        searchPageUrl = searchUrl,
        statusDetail = msg,
      )
    } finally {
      conn?.disconnect()
    }
  }

  private fun readBoundedText(conn: HttpURLConnection): String {
    val stream = conn.inputStream ?: return ""
    val buffer = ByteArray(4096)
    val out = java.io.ByteArrayOutputStream()
    stream.use { input ->
      var total = 0
      while (total < MAX_HTML_BYTES) {
        val read = input.read(buffer)
        if (read <= 0) break
        val toWrite = minOf(read, MAX_HTML_BYTES - total)
        out.write(buffer, 0, toWrite)
        total += toWrite
      }
    }
    return out.toString(Charsets.UTF_8.name())
  }

  /**
   * Parses same-site <a href="...">title</a> candidates from HTML fixture/response cleanly.
   */
  fun parseSearchLinks(
    sourceId: SourceId,
    baseUrl: String,
    html: String,
    query: String,
    maxResults: Int = 8,
  ): List<SearchResultItem> {
    if (html.isBlank()) return emptyList()
    val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
    val baseHost = DomainMatcher.extractHost(baseUrl)
    val tokens =
      query
        .trim()
        .lowercase(Locale.ROOT)
        .split(Regex("\\s+"))
        .filter { it.length >= 2 }

    val anchorRegex =
      Regex(
        "<a\\b[^>]*\\bhref\\s*=\\s*[\"']([^\"'#]+)[\"'][^>]*>(.*?)</a>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
      )
    val tagStripRegex = Regex("<[^>]+>")

    val seenUrls = linkedSetOf<String>()
    val scored = mutableListOf<Pair<Int, SearchResultItem>>()

    for (match in anchorRegex.findAll(html)) {
      val rawHref = match.groupValues[1].trim()
      if (rawHref.isEmpty() || rawHref.startsWith("javascript:", true) || rawHref.startsWith("mailto:", true)) {
        continue
      }
      val resolved =
        runCatching { baseUri.resolve(rawHref).toString() }.getOrNull() ?: continue
      if (!DomainMatcher.isValidHttpOrHttpsUrl(resolved)) continue
      val resolvedHost = DomainMatcher.extractHost(resolved)
      if (!DomainMatcher.isSameSiteHost(resolvedHost, baseHost)) continue
      if (resolved.trimEnd('/') == baseUrl.trimEnd('/')) continue

      val lowerPath = (runCatching { URI(resolved).path }.getOrNull() ?: "").lowercase(Locale.ROOT)
      if (isBoilerplatePath(lowerPath)) continue

      val rawTitle = match.groupValues[2].replace(tagStripRegex, " ")
      val cleanTitle = decodeBasicEntities(rawTitle).replace(Regex("\\s+"), " ").trim()
      if (cleanTitle.length < 3 || isBoilerplateTitle(cleanTitle)) continue

      if (!seenUrls.add(resolved)) continue

      val lowerTitle = cleanTitle.lowercase(Locale.ROOT)
      val tokenHits = tokens.count { lowerTitle.contains(it) || lowerPath.contains(it) }
      val score = tokenHits * 10 + if (cleanTitle.length in 6..90) 2 else 0
      scored.add(score to SearchResultItem(sourceId = sourceId, title = cleanTitle, url = resolved))
    }

    return scored
      .sortedByDescending { it.first }
      .take(maxResults)
      .map { it.second }
  }

  private fun isBoilerplatePath(path: String): Boolean {
    if (path.isEmpty() || path == "/") return true
    val ignored =
      listOf("/login", "/register", "/contact", "/privacy", "/terms", "/dmca", "/wp-login", "/feed")
    return ignored.any { path.startsWith(it) }
  }

  private fun isBoilerplateTitle(title: String): Boolean {
    val t = title.trim().lowercase(Locale.ROOT)
    return t in setOf("الرئيسية", "home", "تسجيل الدخول", "login", "contact", "اتصل بنا", "الأقسام")
  }

  private fun decodeBasicEntities(text: String): String =
    text
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&nbsp;", " ")
}
