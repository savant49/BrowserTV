package com.example

import com.example.engine.BlockedReason
import com.example.engine.DomainMatcher
import com.example.engine.NavigationGuard
import com.example.engine.NavigationPolicy
import com.example.engine.SearchResolution
import com.example.engine.SearchUrlBuilder
import com.example.engine.TopLevelDecision
import com.example.model.DefaultSources
import com.example.model.SourceConfig
import com.example.model.SourceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationGuardFixtureTest {

  private val defaultPolicy =
    NavigationPolicy(
      sourceHomepageHost = "www.faselhd.cc",
      currentPageHost = "www.faselhd.cc",
      approvedHttpsHosts = setOf("player.trusted-cdn.example"),
      adBlockEnabled = true,
      adBlockHosts = DefaultSources.defaultAdBlockHosts,
    )

  @Test
  fun `matches exact domain and true subdomain only, rejecting suffix lookalikes`() {
    assertTrue(DomainMatcher.matchesHostOrSubdomain("akwam.ss", "akwam.ss"))
    assertTrue(DomainMatcher.matchesHostOrSubdomain("cdn.akwam.ss", "akwam.ss"))
    assertFalse(DomainMatcher.matchesHostOrSubdomain("evilakwam.ss", "akwam.ss"))
    assertFalse(DomainMatcher.matchesHostOrSubdomain("bad-doubleclick.net", "doubleclick.net"))
  }

  @Test
  fun `same site helper strips www cleanly while blocking lookalikes`() {
    assertTrue(DomainMatcher.isSameSiteHost("faselhd.cc", "www.faselhd.cc"))
    assertTrue(DomainMatcher.isSameSiteHost("m.faselhd.cc", "www.faselhd.cc"))
    assertFalse(DomainMatcher.isSameSiteHost("fakefaselhd.cc", "www.faselhd.cc"))
  }

  @Test
  fun `blocks unsafe schemes and automatic app launches`() {
    val unsafeUrls =
      listOf(
        "intent://scan/#Intent;scheme=zxing;end",
        "market://details?id=com.evil",
        "javascript:alert(1)",
        "file:///etc/hosts",
        "content://media/external/file/1",
        "data:text/html,<script>alert(1)</script>",
      )
    unsafeUrls.forEach { url ->
      val decision = NavigationGuard.evaluateTopLevelNavigation(url, defaultPolicy)
      assertTrue(
        "Expected RejectUnsafe for $url",
        decision is TopLevelDecision.RejectUnsafe && decision.reason == BlockedReason.UNSAFE_SCHEME,
      )
    }
  }

  @Test
  fun `prompts only for unapproved exact https host and rejects http cross-host redirects`() {
    val httpsDecision =
      NavigationGuard.evaluateTopLevelNavigation("https://auth.partner.example/login", defaultPolicy)
    assertEquals(
      TopLevelDecision.PromptHostApproval(
        host = "auth.partner.example",
        url = "https://auth.partner.example/login",
      ),
      httpsDecision,
    )

    val httpDecision =
      NavigationGuard.evaluateTopLevelNavigation("http://redirect.external.example/", defaultPolicy)
    assertTrue(
      httpDecision is TopLevelDecision.RejectUnsafe &&
        httpDecision.reason == BlockedReason.UNRELATED_REDIRECT
    )
  }

  @Test
  fun `allows exact approved https host but rejects its subdomain unless explicitly approved`() {
    assertEquals(
      TopLevelDecision.Allow,
      NavigationGuard.evaluateTopLevelNavigation(
        "https://player.trusted-cdn.example/embed/42",
        defaultPolicy,
      ),
    )
    val subDecision =
      NavigationGuard.evaluateTopLevelNavigation(
        "https://evil.player.trusted-cdn.example/",
        defaultPolicy,
      )
    assertTrue(subDecision is TopLevelDecision.PromptHostApproval)
  }

  @Test
  fun `subresource adblock honors per-source off switch and spares normal embeds`() {
    assertTrue(
      NavigationGuard.shouldBlockSubresource(
        "https://sub.doubleclick.net/pixel.js",
        adBlockEnabled = true,
        adBlockHosts = DefaultSources.defaultAdBlockHosts,
      )
    )
    assertFalse(
      NavigationGuard.shouldBlockSubresource(
        "https://sub.doubleclick.net/pixel.js",
        adBlockEnabled = false,
        adBlockHosts = DefaultSources.defaultAdBlockHosts,
      )
    )
    assertFalse(
      NavigationGuard.shouldBlockSubresource(
        "https://player.vimeo.com/video/12345",
        adBlockEnabled = true,
        adBlockHosts = DefaultSources.defaultAdBlockHosts,
      )
    )
  }

  @Test
  fun `search url builder encodes Arabic and spaces and falls back to homepage when blank`() {
    val withTemplate =
      SourceConfig(
        id = SourceId.TOPCINEMA,
        displayNameAr = "توب سينما",
        homepageUrl = "https://topcineema.com/",
        searchTemplateUrl = "https://topcineema.com/?s={query}",
      )
    val res1 = SearchUrlBuilder.resolveSearchTarget(withTemplate, "فيلم جديد")
    assertTrue(res1 is SearchResolution.SearchTemplateUrl)
    val url = (res1 as SearchResolution.SearchTemplateUrl).url
    assertTrue(url.startsWith("https://topcineema.com/?s="))
    assertFalse(url.contains(" "))
    assertTrue(url.contains("%20"))

    val noTemplate = DefaultSources.all().first { it.id == SourceId.AKWAM }
    val res2 = SearchUrlBuilder.resolveSearchTarget(noTemplate, "The Bear")
    assertEquals(
      SearchResolution.HomepageFallback("https://akwam.ss/", "The Bear"),
      res2,
    )
  }

  @Test
  fun `multi-source search HTML parser keeps same-site matches ordered and filters boilerplate`() {
    val htmlFixture =
      """
      <html><body>
        <a href="/login">Login</a>
        <a href="https://evil.example/odyssey">Offsite Ad</a>
        <a href="/movie/other-film">Other Film 2024</a>
        <a href="/movie/the-odyssey-2026">فيلم The Odyssey 2026 مترجم</a>
      </body></html>
      """.trimIndent()

    val results =
      com.example.engine.MultiSourceSearchFetcher.parseSearchLinks(
        sourceId = SourceId.TOPCINEMA,
        baseUrl = "https://topcineema.com/",
        html = htmlFixture,
        query = "Odyssey",
      )
    assertEquals(2, results.size)
    assertEquals("https://topcineema.com/movie/the-odyssey-2026", results[0].url)
    assertEquals("فيلم The Odyssey 2026 مترجم", results[0].title)
  }
}
