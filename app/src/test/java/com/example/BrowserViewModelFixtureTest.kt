package com.example

import android.content.Context
import android.view.View
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.example.data.BrowserPreferencesStore
import com.example.data.DiagnosticLogStore
import com.example.engine.BrowserEngine
import com.example.engine.BrowserEngineCallbacks
import com.example.engine.NavigationPolicy
import com.example.model.AppScreen
import com.example.model.DiagnosticsSnapshot
import com.example.model.SourceId
import com.example.ui.BrowserViewModel
import com.example.ui.components.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BrowserViewModelFixtureTest {

  private lateinit var context: Context
  private lateinit var store: BrowserPreferencesStore
  private lateinit var logStore: DiagnosticLogStore
  private lateinit var fakeEngine: FakeBrowserEngine
  private lateinit var viewModel: BrowserViewModel
  private val testDispatcher = StandardTestDispatcher()

  @OptIn(ExperimentalCoroutinesApi::class)
  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("browsertv_local_store", Context.MODE_PRIVATE).edit().clear().commit()
    store = BrowserPreferencesStore(context)
    logStore = DiagnosticLogStore(context).apply { clear() }
    fakeEngine = FakeBrowserEngine()
    viewModel =
      BrowserViewModel(
        store = store,
        engine = fakeEngine,
        diagnosticsProvider = {
          DiagnosticsSnapshot(
            webViewPackageName = "com.android.webview",
            webViewVersionName = "119.0.0",
            androidRelease = "7.1.2",
            androidSdkInt = 25,
            supportedAbis = listOf("armeabi-v7a"),
            availableRamMb = 420,
            totalRamMb = 960,
            isLowMemory = false,
          )
        },
        diagnosticLogStore = logStore,
      )
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @org.junit.After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `exactly four sources match confirmed homepages`() {
    val sources = viewModel.uiState.value.sources
    assertEquals(4, sources.size)
    assertEquals(
      listOf(SourceId.TOPCINEMA, SourceId.WATCHSERIES, SourceId.AKWAM, SourceId.FASELHD),
      sources.map { it.id },
    )
    assertEquals("https://topcineema.com/", sources[0].homepageUrl)
    assertEquals("https://watchseries.bar/home", sources[1].homepageUrl)
    assertEquals("https://akwam.ss/", sources[2].homepageUrl)
    assertEquals("https://www.faselhd.cc", sources[3].homepageUrl)
  }

  @Test
  fun `explicit save watch page is never overwritten by later browsing and reopens exact page`() {
    viewModel.openSourceHomepage(SourceId.TOPCINEMA)
    fakeEngine.simulateLoadFinished(
      SourceId.TOPCINEMA,
      "https://topcineema.com/watch/episode-5",
      "الحلقة 5",
      scrollY = 640,
    )
    viewModel.saveCurrentPageForContinue()
    val pinned = viewModel.uiState.value.pinnedWatchPage
    assertNotNull(pinned)
    assertEquals("https://topcineema.com/watch/episode-5", pinned?.url)
    assertEquals(640, pinned?.scrollY)

    // Browse another page and another source
    fakeEngine.simulateLoadFinished(
      SourceId.TOPCINEMA,
      "https://topcineema.com/category/movies",
      "أفلام",
      scrollY = 100,
    )
    viewModel.openSourceHomepage(SourceId.AKWAM)
    fakeEngine.simulateLoadFinished(SourceId.AKWAM, "https://akwam.ss/series/1", "مسلسل", scrollY = 250)

    // Pinned page must remain untouched
    assertEquals("https://topcineema.com/watch/episode-5", viewModel.uiState.value.pinnedWatchPage?.url)

    // Continue reopens exact pinned source, URL, and scrollY
    viewModel.navigateToHome()
    viewModel.openContinueModalOrDirectResume()
    assertEquals(SourceId.TOPCINEMA, fakeEngine.lastLoadedSource)
    assertEquals("https://topcineema.com/watch/episode-5", fakeEngine.lastLoadedUrl)
    assertEquals(640, fakeEngine.lastRestoreScrollY)
  }

  @Test
  fun `switching sources silences previous source media`() {
    viewModel.openSourceHomepage(SourceId.TOPCINEMA)
    assertEquals(0, fakeEngine.silenceCalls)
    viewModel.openSourceHomepage(SourceId.WATCHSERIES)
    assertEquals(1, fakeEngine.silenceCalls)
  }

  @Test
  fun `search loads only selected source and preserves query and focus`() {
    viewModel.openSearchScreen()
    viewModel.updateSearchQuery("Inception")
    viewModel.submitSearchForSource(SourceId.FASELHD)

    assertEquals(1, fakeEngine.loadUrlCallCount)
    assertEquals("https://www.faselhd.cc", fakeEngine.lastLoadedUrl)
    assertEquals("Inception", viewModel.uiState.value.manualSearchBannerQuery)

    viewModel.openSearchScreen()
    assertEquals("Inception", viewModel.uiState.value.searchQuery)
    assertEquals(SourceId.FASELHD, viewModel.uiState.value.searchFocusedSourceId)
  }

  @Test
  fun `back button obeys fullscreen, prompt, toolbar, history, then home priority`() {
    viewModel.openSourceHomepage(SourceId.AKWAM)
    fakeEngine.canGoBackFlag = true
    viewModel.setToolbarVisible(true)
    fakeEngine.simulateFullscreen(View(context))

    // 1. Exit fullscreen
    assertTrue(viewModel.handleBackPressed())
    assertNull(viewModel.uiState.value.fullscreenView)
    assertTrue(viewModel.uiState.value.isToolbarVisible)

    // 2. Hide toolbar
    assertTrue(viewModel.handleBackPressed())
    assertFalse(viewModel.uiState.value.isToolbarVisible)

    // 3. Go back in WebView history
    assertTrue(viewModel.handleBackPressed())
    assertEquals(1, fakeEngine.goBackCalls)
    assertEquals(AppScreen.BROWSER, viewModel.uiState.value.activeScreen)

    // 4. Return to Home when WebView can no longer go back
    fakeEngine.canGoBackFlag = false
    assertTrue(viewModel.handleBackPressed())
    assertEquals(AppScreen.HOME, viewModel.uiState.value.activeScreen)
  }

  @Test
  fun `virtual pointer starts hidden, shows on dpad move, and hides on touch or mouse`() {
    viewModel.openSourceHomepage(SourceId.TOPCINEMA)
    assertFalse(viewModel.uiState.value.isPointerVisible)

    viewModel.movePointer(0.05f, 0.0f, viewportHeightPx = 1080)
    assertTrue(viewModel.uiState.value.isPointerVisible)

    viewModel.onDirectTouchOrMouseInput()
    assertFalse(viewModel.uiState.value.isPointerVisible)

    viewModel.movePointer(0.0f, 0.05f, viewportHeightPx = 1080)
    assertTrue(viewModel.uiState.value.isPointerVisible)

    viewModel.hidePointerIdle()
    assertFalse(viewModel.uiState.value.isPointerVisible)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun `search all sources produces ordered groups for all four sources`() = runTest {
    viewModel.openSearchScreen()
    viewModel.updateSearchQuery("Odyssey")
    viewModel.searchAllSourcesOrdered()
    advanceUntilIdle()

    val groups = viewModel.uiState.value.searchGroups
    assertEquals(4, groups.size)
    assertEquals(
      listOf(SourceId.TOPCINEMA, SourceId.WATCHSERIES, SourceId.AKWAM, SourceId.FASELHD),
      groups.map { it.source.id },
    )
  }

  @Test
  fun `diagnostic log sanitizes url paths and generates valid qr bitmap`() {
    logStore.record(
      category = "WEBVIEW_ERROR",
      message = "Failed loading https://topcineema.com/secret-watch?s=private",
      sourceId = SourceId.TOPCINEMA,
      rawUrl = "https://topcineema.com/secret-watch?s=private",
      code = -2,
    )
    viewModel.openErrorLogDialog()
    val report = viewModel.uiState.value.errorLogText
    assertTrue(report.contains("https://topcineema.com"))
    assertFalse(report.contains("secret-watch"))
    assertFalse(report.contains("private"))

    val qr = QrCodeGenerator.generateQrBitmap("https://dpaste.org/TEST/raw", sizePx = 180)
    assertNotNull(qr)
    assertEquals(180, qr?.width)

    val chunks = logStore.buildQrTextChunks(viewModel.uiState.value.diagnostics, maxChunkChars = 160)
    assertTrue(chunks.size > 1)
    assertTrue(chunks.first().startsWith("[1/"))
  }

  private class FakeBrowserEngine : BrowserEngine {
    private var callbacks: BrowserEngineCallbacks? = null
    private var currentUrl = ""
    private var currentTitle = ""
    private var currentScroll = 0
    private var fullscreen = false

    var lastLoadedSource: SourceId? = null
    var lastLoadedUrl: String = ""
    var lastRestoreScrollY: Int = 0
    var loadUrlCallCount = 0
    var silenceCalls = 0
    var goBackCalls = 0
    var canGoBackFlag = false

    override fun attachCallbacks(callbacks: BrowserEngineCallbacks) {
      this.callbacks = callbacks
    }

    override fun updatePolicy(sourceId: SourceId, policy: NavigationPolicy) {}

    override fun loadUrl(sourceId: SourceId, url: String, restoreScrollY: Int) {
      loadUrlCallCount++
      lastLoadedSource = sourceId
      lastLoadedUrl = url
      lastRestoreScrollY = restoreScrollY
      currentUrl = url
    }

    override fun loadApprovedExternalUrl(url: String) {
      currentUrl = url
    }

    override fun reload() {}

    override fun canGoBack(): Boolean = canGoBackFlag

    override fun goBack() {
      goBackCalls++
    }

    override fun isFullscreen(): Boolean = fullscreen

    override fun exitFullscreen() {
      if (fullscreen) {
        fullscreen = false
        callbacks?.onExitFullscreen()
      }
    }

    override fun stopMediaAndSilenceIfSwitching(nextSourceId: SourceId?) {
      silenceCalls++
    }

    override fun pauseAllMedia() {}

    override fun scrollByPixels(dx: Int, dy: Int) {}

    override fun canScrollVertically(direction: Int): Boolean = false

    override fun dispatchPointerClick(viewX: Float, viewY: Float) {}

    override fun dispatchDpadScrollKey(keyCode: Int): Boolean = false

    override fun currentUrl(): String = currentUrl

    override fun currentTitle(): String = currentTitle

    override fun currentScrollY(): Int = currentScroll

    override fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean) {}

    override fun onHostPause() {}

    override fun onHostResume() {}

    override fun destroy() {}

    override fun webViewOrNull(): WebView? = null

    fun simulateLoadFinished(sourceId: SourceId, url: String, title: String, scrollY: Int) {
      currentUrl = url
      currentTitle = title
      currentScroll = scrollY
      callbacks?.onPageFinished(sourceId, url, title)
    }

    fun simulateFullscreen(view: View) {
      fullscreen = true
      callbacks?.onEnterFullscreen(view)
    }
  }
}
