package com.example.engine

import com.example.model.SourceConfig
import java.net.URLEncoder

sealed interface SearchResolution {
  data class SearchTemplateUrl(val url: String) : SearchResolution
  data class HomepageFallback(val homepageUrl: String, val query: String) : SearchResolution
  data class UnconfiguredSource(val query: String) : SearchResolution
}

object SearchUrlBuilder {

  const val QUERY_PLACEHOLDER = "{query}"

  fun encodeQueryRfc3986(rawQuery: String): String {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return ""
    return URLEncoder.encode(trimmed, "UTF-8")
      .replace("+", "%20")
      .replace("*", "%2A")
      .replace("%7E", "~")
  }

  fun resolveSearchTarget(source: SourceConfig, rawQuery: String): SearchResolution {
    val cleanQuery = rawQuery.trim()
    val template = source.searchTemplateUrl.trim()
    if (
      cleanQuery.isNotEmpty() &&
        template.contains(QUERY_PLACEHOLDER) &&
        DomainMatcher.isValidHttpOrHttpsUrl(template.replace(QUERY_PLACEHOLDER, "test"))
    ) {
      val encoded = encodeQueryRfc3986(cleanQuery)
      return SearchResolution.SearchTemplateUrl(template.replace(QUERY_PLACEHOLDER, encoded))
    }

    val homepage = source.homepageUrl.trim()
    if (DomainMatcher.isValidHttpOrHttpsUrl(homepage)) {
      return SearchResolution.HomepageFallback(homepageUrl = homepage, query = cleanQuery)
    }

    return SearchResolution.UnconfiguredSource(query = cleanQuery)
  }
}
