package com.example.engine

import android.view.View
import android.webkit.WebView
import com.example.model.BrowserLoadError
import com.example.model.SourceId

interface BrowserEngineCallbacks {
  fun onPageStarted(sourceId: SourceId, url: String)
  fun onPageFinished(sourceId: SourceId, url: String, title: String)
  fun onProgressChanged(progress: Int)
  fun onHistoryStateChanged(canGoBack: Boolean)
  fun onBlockedEvent(reason: BlockedReason, detail: String)
  fun onPendingHostApproval(sourceId: SourceId, host: String, url: String)
  fun onLoadError(error: BrowserLoadError)
  fun onEnterFullscreen(customView: View)
  fun onExitFullscreen()
}

interface BrowserEngine {
  fun attachCallbacks(callbacks: BrowserEngineCallbacks)
  fun updatePolicy(sourceId: SourceId, policy: NavigationPolicy)
  fun loadUrl(sourceId: SourceId, url: String, restoreScrollY: Int = 0)
  fun loadApprovedExternalUrl(url: String)
  fun reload()
  fun canGoBack(): Boolean
  fun goBack()
  fun isFullscreen(): Boolean
  fun exitFullscreen()
  fun stopMediaAndSilenceIfSwitching(nextSourceId: SourceId?)
  fun pauseAllMedia()
  fun scrollByPixels(dx: Int, dy: Int)
  fun canScrollVertically(direction: Int): Boolean
  fun dispatchPointerClick(viewX: Float, viewY: Float)
  fun dispatchDpadScrollKey(keyCode: Int): Boolean
  fun currentUrl(): String
  fun currentTitle(): String
  fun currentScrollY(): Int
  fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean)
  fun onHostPause()
  fun onHostResume()
  fun destroy()
  fun webViewOrNull(): WebView?
}
