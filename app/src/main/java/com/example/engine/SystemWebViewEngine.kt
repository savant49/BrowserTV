package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.http.SslError
import android.os.Message
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.BrowserLoadError
import com.example.model.SourceId
import java.io.ByteArrayInputStream

/**
 * Single live Android System WebView behind [BrowserEngine].
 * Does not call WebSettings.getDefaultUserAgent() on startup, never spoofs User-Agent,
 * keeps file/content access disabled, never ignores TLS errors, and never logs URLs.
 */
class SystemWebViewEngine(context: Context) : BrowserEngine {

  private var callbacks: BrowserEngineCallbacks? = null
  private var activeSourceId: SourceId = SourceId.TOPCINEMA
  private var policy: NavigationPolicy =
    NavigationPolicy(
      sourceHomepageHost = "",
      currentPageHost = "",
      approvedHttpsHosts = emptySet(),
      adBlockEnabled = true,
      adBlockHosts = emptySet(),
    )

  private var pendingRestoreScrollY: Int = 0
  private var lastLoadedFailed = false
  private var customViewCallback: WebChromeClient.CustomViewCallback? = null
  private var activeCustomView: View? = null
  private val bypassRedirectHostsOnce = mutableSetOf<String>()

  private val webView: WebView = createConfiguredWebView(context)

  @SuppressLint("SetJavaScriptEnabled")
  private fun createConfiguredWebView(context: Context): WebView {
    return WebView(context).apply {
      setBackgroundColor(Color.parseColor("#0B0D12"))
      isFocusable = true
      isFocusableInTouchMode = true
      isScrollbarFadingEnabled = true
      isNestedScrollingEnabled = true
      overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

      CookieManager.getInstance().setAcceptCookie(true)
      CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        mediaPlaybackRequiresUserGesture = false
        loadsImagesAutomatically = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)

        // Hardened local access posture: strictly disable file and content URI access
        allowFileAccess = false
        allowContentAccess = false
        @Suppress("DEPRECATION")
        allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        allowUniversalAccessFromFileURLs = false

        // Reject automatic popups via onCreateWindow returning false
        setSupportMultipleWindows(true)
        javaScriptCanOpenWindowsAutomatically = false

        // Keep standard HTTPS security posture; never spoof User-Agent
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        cacheMode = WebSettings.LOAD_DEFAULT
      }

      webViewClient =
        object : WebViewClient() {

          override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
          ): WebResourceResponse? {
            val reqUrl = request?.url?.toString() ?: return null
            if (request.isForMainFrame) return null
            val currentPolicy = policy
            if (
              NavigationGuard.shouldBlockSubresource(
                rawUrl = reqUrl,
                adBlockEnabled = currentPolicy.adBlockEnabled,
                adBlockHosts = currentPolicy.adBlockHosts,
              )
            ) {
              return emptyResponse()
            }
            return null
          }

          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val url = request?.url?.toString() ?: return true
            val isMainFrame = request.isForMainFrame
            if (!isMainFrame) {
              val scheme = DomainMatcher.extractScheme(url)
              if (scheme != "http" && scheme != "https" && !url.equals("about:blank", true)) {
                callbacks?.onBlockedEvent(BlockedReason.UNSAFE_SCHEME, scheme)
                return true
              }
              return false
            }
            return handleTopLevelNavigation(url)
          }

          @Suppress("DEPRECATION")
          override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            return handleTopLevelNavigation(url)
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            val safeUrl = url.orEmpty()
            if (safeUrl == "about:blank") return
            lastLoadedFailed = false
            val host = DomainMatcher.extractHost(safeUrl)
            if (host.isNotEmpty()) {
              policy = policy.copy(currentPageHost = host)
            }
            callbacks?.onPageStarted(activeSourceId, safeUrl)
            callbacks?.onHistoryStateChanged(view?.canGoBack() == true)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            val safeUrl = url.orEmpty()
            if (safeUrl == "about:blank") return
            callbacks?.onHistoryStateChanged(view?.canGoBack() == true)
            if (!lastLoadedFailed && DomainMatcher.isValidHttpOrHttpsUrl(safeUrl)) {
              val title = view?.title?.trim().orEmpty().ifEmpty { DomainMatcher.extractHost(safeUrl) }
              callbacks?.onPageFinished(activeSourceId, safeUrl, title)
              val restoreY = pendingRestoreScrollY
              if (restoreY > 0 && view != null) {
                pendingRestoreScrollY = 0
                view.postDelayed({ view.scrollTo(0, restoreY) }, 350L)
              }
            } else {
              pendingRestoreScrollY = 0
            }
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame != true) return
            val failingUrl = request.url?.toString().orEmpty()
            if (failingUrl == "about:blank") return
            lastLoadedFailed = true
            pendingRestoreScrollY = 0
            callbacks?.onLoadError(
              BrowserLoadError(
                sourceId = activeSourceId,
                url = failingUrl,
                errorCode = error?.errorCode ?: -1,
                description = error?.description?.toString().orEmpty(),
                isSslError = false,
              )
            )
          }

          @Suppress("DEPRECATION")
          override fun onReceivedError(
            view: WebView?,
            errorCode: Int,
            description: String?,
            failingUrl: String?,
          ) {
            super.onReceivedError(view, errorCode, description, failingUrl)
            val safeUrl = failingUrl.orEmpty()
            if (safeUrl == "about:blank") return
            lastLoadedFailed = true
            pendingRestoreScrollY = 0
            callbacks?.onLoadError(
              BrowserLoadError(
                sourceId = activeSourceId,
                url = safeUrl,
                errorCode = errorCode,
                description = description.orEmpty(),
                isSslError = false,
              )
            )
          }

          override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?,
          ) {
            // Never ignore TLS errors
            handler?.cancel()
            lastLoadedFailed = true
            pendingRestoreScrollY = 0
            callbacks?.onLoadError(
              BrowserLoadError(
                sourceId = activeSourceId,
                url = error?.url.orEmpty(),
                errorCode = error?.primaryError ?: -1,
                description = "خطأ في شهادة الأمان (TLS/SSL)",
                isSslError = true,
              )
            )
          }
        }

      webChromeClient =
        object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            callbacks?.onProgressChanged(newProgress)
          }

          override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
          ): Boolean {
            // Reject popups and new windows while keeping current page visible
            callbacks?.onBlockedEvent(BlockedReason.POPUP_WINDOW, "")
            return false
          }

          override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view == null) {
              callback?.onCustomViewHidden()
              return
            }
            if (activeCustomView != null) {
              callback?.onCustomViewHidden()
              return
            }
            activeCustomView = view
            customViewCallback = callback
            callbacks?.onEnterFullscreen(view)
          }

          override fun onHideCustomView() {
            if (activeCustomView == null) return
            activeCustomView = null
            val cb = customViewCallback
            customViewCallback = null
            cb?.onCustomViewHidden()
            callbacks?.onExitFullscreen()
          }
        }
    }
  }

  private fun handleTopLevelNavigation(rawUrl: String?): Boolean {
    val safeUrl = rawUrl?.trim().orEmpty()
    val host = DomainMatcher.extractHost(safeUrl)
    if (host.isNotEmpty() && bypassRedirectHostsOnce.remove(host)) {
      return false
    }

    return when (val decision = NavigationGuard.evaluateTopLevelNavigation(safeUrl, policy)) {
      TopLevelDecision.Allow -> false
      is TopLevelDecision.PromptHostApproval -> {
        callbacks?.onPendingHostApproval(activeSourceId, decision.host, decision.url)
        true
      }
      is TopLevelDecision.RejectUnsafe -> {
        callbacks?.onBlockedEvent(decision.reason, decision.scheme)
        true
      }
    }
  }

  private fun emptyResponse(): WebResourceResponse =
    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

  override fun attachCallbacks(callbacks: BrowserEngineCallbacks) {
    this.callbacks = callbacks
  }

  override fun updatePolicy(sourceId: SourceId, policy: NavigationPolicy) {
    this.activeSourceId = sourceId
    this.policy = policy
  }

  override fun loadUrl(sourceId: SourceId, url: String, restoreScrollY: Int) {
    val cleanUrl = url.trim()
    if (!DomainMatcher.isValidHttpOrHttpsUrl(cleanUrl)) return
    val switchingSource = activeSourceId != sourceId
    if (switchingSource) {
      stopMediaAndSilenceIfSwitching(sourceId)
    }
    activeSourceId = sourceId
    pendingRestoreScrollY = restoreScrollY.coerceAtLeast(0)
    lastLoadedFailed = false
    val host = DomainMatcher.extractHost(cleanUrl)
    policy = policy.copy(currentPageHost = host)
    webView.onResume()
    webView.resumeTimers()
    webView.loadUrl(cleanUrl)
  }

  override fun loadApprovedExternalUrl(url: String) {
    val cleanUrl = url.trim()
    if (!DomainMatcher.isValidHttpsUrl(cleanUrl)) return
    val host = DomainMatcher.extractHost(cleanUrl)
    if (host.isNotEmpty()) {
      bypassRedirectHostsOnce.add(host)
      policy = policy.copy(currentPageHost = host)
    }
    webView.loadUrl(cleanUrl)
  }

  override fun reload() {
    lastLoadedFailed = false
    webView.reload()
  }

  override fun canGoBack(): Boolean = webView.canGoBack()

  override fun goBack() {
    if (webView.canGoBack()) {
      webView.goBack()
    }
  }

  override fun isFullscreen(): Boolean = activeCustomView != null

  override fun exitFullscreen() {
    if (activeCustomView != null) {
      activeCustomView = null
      val cb = customViewCallback
      customViewCallback = null
      cb?.onCustomViewHidden()
      callbacks?.onExitFullscreen()
    }
  }

  override fun stopMediaAndSilenceIfSwitching(nextSourceId: SourceId?) {
    if (nextSourceId == null || nextSourceId != activeSourceId) {
      pauseAllMedia()
      if (isFullscreen()) {
        exitFullscreen()
      }
      webView.stopLoading()
      webView.loadUrl("about:blank")
    }
  }

  override fun pauseAllMedia() {
    webView.evaluateJavascript(
      "(function(){try{document.querySelectorAll('video,audio').forEach(function(m){m.pause();});}catch(e){}})();",
      null,
    )
  }

  override fun scrollByPixels(dx: Int, dy: Int) {
    webView.scrollBy(dx, dy)
  }

  override fun canScrollVertically(direction: Int): Boolean =
    webView.canScrollVertically(direction)

  override fun dispatchPointerClick(viewX: Float, viewY: Float) {
    if (webView.width <= 0 || webView.height <= 0) return
    val clampedX = viewX.coerceIn(1f, (webView.width - 1).toFloat())
    val clampedY = viewY.coerceIn(1f, (webView.height - 1).toFloat())
    val downTime = SystemClock.uptimeMillis()
    val downEvent =
      MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, clampedX, clampedY, 0).apply {
        source = InputDevice.SOURCE_TOUCHSCREEN
      }
    val upEvent =
      MotionEvent.obtain(
          downTime,
          downTime + 40L,
          MotionEvent.ACTION_UP,
          clampedX,
          clampedY,
          0,
        )
        .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
    webView.dispatchTouchEvent(downEvent)
    webView.dispatchTouchEvent(upEvent)
    downEvent.recycle()
    upEvent.recycle()
  }

  override fun dispatchDpadScrollKey(keyCode: Int): Boolean {
    val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
    val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
    val handledDown = webView.dispatchKeyEvent(down)
    val handledUp = webView.dispatchKeyEvent(up)
    return handledDown || handledUp
  }

  override fun currentUrl(): String = webView.url?.takeUnless { it == "about:blank" }.orEmpty()

  override fun currentTitle(): String = webView.title.orEmpty()

  override fun currentScrollY(): Int = webView.scrollY.coerceAtLeast(0)

  override fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean) {
    if (clearCookies) {
      CookieManager.getInstance().removeAllCookies(null)
      CookieManager.getInstance().flush()
      WebStorage.getInstance().deleteAllData()
    }
    if (clearCache) {
      webView.clearCache(true)
      webView.clearHistory()
    }
  }

  override fun onHostPause() {
    pauseAllMedia()
    webView.onPause()
  }

  override fun onHostResume() {
    webView.onResume()
    webView.resumeTimers()
  }

  override fun destroy() {
    exitFullscreen()
    webView.stopLoading()
    webView.destroy()
  }

  override fun webViewOrNull(): WebView = webView
}
