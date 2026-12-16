package com.example.engine

sealed interface TopLevelDecision {
  data object Allow : TopLevelDecision
  data class PromptHostApproval(val host: String, val url: String) : TopLevelDecision
  data class RejectUnsafe(val reason: BlockedReason, val scheme: String) : TopLevelDecision
}

enum class BlockedReason {
  UNSAFE_SCHEME,
  POPUP_WINDOW,
  UNRELATED_REDIRECT,
  AD_OR_TRACKER_HOST,
}

data class NavigationPolicy(
  val sourceHomepageHost: String,
  val currentPageHost: String,
  val approvedHttpsHosts: Set<String>,
  val adBlockEnabled: Boolean,
  val adBlockHosts: Set<String>,
)

object NavigationGuard {

  private val allowedTopLevelSchemes = setOf("http", "https")

  fun evaluateTopLevelNavigation(
    rawUrl: String?,
    policy: NavigationPolicy,
  ): TopLevelDecision {
    if (rawUrl.isNullOrBlank()) {
      return TopLevelDecision.RejectUnsafe(BlockedReason.UNSAFE_SCHEME, "")
    }
    val trimmed = rawUrl.trim()
    if (trimmed.equals("about:blank", ignoreCase = true)) {
      return TopLevelDecision.Allow
    }

    val scheme = DomainMatcher.extractScheme(trimmed)
    if (scheme !in allowedTopLevelSchemes) {
      return TopLevelDecision.RejectUnsafe(BlockedReason.UNSAFE_SCHEME, scheme)
    }

    val targetHost = DomainMatcher.extractHost(trimmed)
    if (targetHost.isEmpty()) {
      return TopLevelDecision.RejectUnsafe(BlockedReason.UNSAFE_SCHEME, scheme)
    }

    // Block top-level navigation directly into known ad/tracker domains when enabled for this source
    if (policy.adBlockEnabled && matchesAnyBlockedHost(targetHost, policy.adBlockHosts)) {
      return TopLevelDecision.RejectUnsafe(BlockedReason.AD_OR_TRACKER_HOST, scheme)
    }

    // Allow same-site navigation relative to configured source homepage or current loaded host
    if (
      DomainMatcher.isSameSiteHost(targetHost, policy.sourceHomepageHost) ||
        (policy.currentPageHost.isNotEmpty() &&
          DomainMatcher.isSameSiteHost(targetHost, policy.currentPageHost))
    ) {
      return TopLevelDecision.Allow
    }

    // Allow only exact HTTPS hosts explicitly approved by the user
    if (
      scheme == "https" &&
        policy.approvedHttpsHosts.any { DomainMatcher.normalizeHost(it) == targetHost }
    ) {
      return TopLevelDecision.Allow
    }

    // Reject cleartext HTTP cross-host redirects outright; prompt only for exact HTTPS hosts
    return if (scheme == "https") {
      TopLevelDecision.PromptHostApproval(host = targetHost, url = trimmed)
    } else {
      TopLevelDecision.RejectUnsafe(BlockedReason.UNRELATED_REDIRECT, scheme)
    }
  }

  fun shouldBlockSubresource(
    rawUrl: String?,
    adBlockEnabled: Boolean,
    adBlockHosts: Set<String>,
  ): Boolean {
    if (!adBlockEnabled || rawUrl.isNullOrBlank()) return false
    val scheme = DomainMatcher.extractScheme(rawUrl)
    if (scheme != "http" && scheme != "https") return false
    val host = DomainMatcher.extractHost(rawUrl)
    if (host.isEmpty()) return false
    return matchesAnyBlockedHost(host, adBlockHosts)
  }

  fun matchesAnyBlockedHost(candidateHost: String, blockedHosts: Set<String>): Boolean {
    val normalized = DomainMatcher.normalizeHost(candidateHost)
    if (normalized.isEmpty()) return false
    return blockedHosts.any { rule -> DomainMatcher.matchesHostOrSubdomain(normalized, rule) }
  }
}
