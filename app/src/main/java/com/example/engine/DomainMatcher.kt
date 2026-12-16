package com.example.engine

import java.net.URI
import java.util.Locale

object DomainMatcher {

  fun normalizeHost(rawHost: String?): String {
    if (rawHost.isNullOrBlank()) return ""
    var host = rawHost.trim().lowercase(Locale.ROOT)
    while (host.endsWith(".")) {
      host = host.dropLast(1)
    }
    if (host.startsWith("[") && host.endsWith("]")) {
      host = host.substring(1, host.length - 1)
    }
    return host
  }

  fun extractHost(rawUrl: String?): String {
    if (rawUrl.isNullOrBlank()) return ""
    return try {
      val uri = URI(rawUrl.trim())
      normalizeHost(uri.host)
    } catch (_: Exception) {
      ""
    }
  }

  fun extractScheme(rawUrl: String?): String {
    if (rawUrl.isNullOrBlank()) return ""
    return try {
      URI(rawUrl.trim()).scheme?.trim()?.lowercase(Locale.ROOT) ?: ""
    } catch (_: Exception) {
      val idx = rawUrl.indexOf(':')
      if (idx > 0) rawUrl.substring(0, idx).trim().lowercase(Locale.ROOT) else ""
    }
  }

  /**
   * Matches only the exact domain or a true subdomain separated by '.'.
   * Never matches suffix lookalikes such as "evilakwam.ss" against "akwam.ss".
   */
  fun matchesHostOrSubdomain(candidateHost: String?, ruleHost: String?): Boolean {
    val candidate = normalizeHost(candidateHost)
    val rule = normalizeHost(ruleHost)
    if (candidate.isEmpty() || rule.isEmpty()) return false
    if (candidate == rule) return true
    return candidate.endsWith(".$rule")
  }

  /**
   * Strips leading "www." only to compare same-site root host (e.g. www.faselhd.cc <-> faselhd.cc)
   * while still enforcing strict subdomain boundary matching.
   */
  fun isSameSiteHost(candidateHost: String?, sourceHomepageHost: String?): Boolean {
    val candidate = normalizeHost(candidateHost)
    val source = normalizeHost(sourceHomepageHost)
    if (candidate.isEmpty() || source.isEmpty()) return false
    val bareSource = source.removePrefix("www.")
    if (bareSource.isEmpty()) return false
    return matchesHostOrSubdomain(candidate, bareSource)
  }

  fun isValidHttpOrHttpsUrl(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    return try {
      val uri = URI(rawUrl.trim())
      val scheme = uri.scheme?.lowercase(Locale.ROOT)
      (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
      false
    }
  }

  fun isValidHttpsUrl(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    return try {
      val uri = URI(rawUrl.trim())
      uri.scheme?.lowercase(Locale.ROOT) == "https" && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
      false
    }
  }
}
