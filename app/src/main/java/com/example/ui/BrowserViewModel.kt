package com.example.ui

import android.view.View
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BrowserPreferencesStore
import com.example.data.DiagnosticLogStore
import com.example.data.PasteUploadResult
import com.example.data.PasteUploader
import com.example.engine.BlockedReason
import com.example.engine.BrowserEngine
import com.example.engine.BrowserEngineCallbacks
import com.example.engine.DomainMatcher
import com.example.engine.MultiSourceSearchFetcher
import com.example.engine.NavigationPolicy
import com.example.engine.SearchResolution
import com.example.engine.SearchUrlBuilder
import com.example.model.AppScreen
import com.example.model.BrowserLoadError
import com.example.model.DefaultSources
import com.example.model.DiagnosticsSnapshot
import com.example.model.NavigationMode
import com.example.model.PendingHostApproval
import com.example.model.SavedPage
import com.example.model.SearchResultItem
import com.example.model.SourceConfig
import com.example.model.SourceId
import com.example.model.SourceSearchGroup
import com.example.model.SourceSearchStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
  private val store: BrowserPreferencesStore,
  private val engine: BrowserEngine,
  private val diagnosticsProvider: () -> DiagnosticsSnapshot,
  private val diagnosticLogStore: DiagnosticLogStore? = null,
) : ViewModel(), BrowserEngineCallbacks {

  private val _uiState =
    MutableStateFlow(
      BrowserUiState(
        sources = store.loadSources(),
        pinnedWatchPage = store.loadPinnedWatchPage(),
        lastPageBySource = store.loadLastPagesBySource(),
        adBlockHosts = store.loadAdBlockHosts(),
        approvedHttpsHosts = store.loadApprovedHttpsHosts(),
        diagnostics = diagnosticsProvider(),
      )
    )
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  private var lastOpenedSourceInWebView: SourceId? = null
  private var searchJob: Job? = null

  init {
    engine.attachCallbacks(this)
    syncPolicyToEngine(_uiState.value.activeSourceId)
    refreshErrorLogSnapshot()
  }

  fun refreshDiagnostics() {
    _uiState.update { it.copy(diagnostics = diagnosticsProvider()) }
    refreshErrorLogSnapshot()
  }

  fun navigateToHome() {
    snapshotCurrentScrollIfLoaded()
    engine.pauseAllMedia()
    _uiState.update {
      it.copy(
        activeScreen = AppScreen.HOME,
        isToolbarVisible = false,
        pendingHostApproval = null,
        showContinueSheet = false,
        settingsTargetSourceId = null,
      )
    }
  }

  fun openSearchScreen() {
    snapshotCurrentScrollIfLoaded()
    engine.pauseAllMedia()
    _uiState.update {
      it.copy(
        activeScreen = AppScreen.SEARCH,
        isToolbarVisible = false,
        showContinueSheet = false,
      )
    }
  }

  fun openSettingsScreen(targetSourceId: SourceId? = null) {
    snapshotCurrentScrollIfLoaded()
    engine.pauseAllMedia()
    refreshDiagnostics()
    _uiState.update {
      it.copy(
        activeScreen = AppScreen.SETTINGS,
        isToolbarVisible = false,
        showContinueSheet = false,
        settingsTargetSourceId = targetSourceId,
      )
    }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun updateSearchFocusedSource(sourceId: SourceId) {
    _uiState.update { it.copy(searchFocusedSourceId = sourceId) }
  }

  /**
   * Searches all 4 sources sequentially (never running 4 WebViews or parallel scraping)
   * and populates ordered SourceSearchGroup sections on SearchScreen.
   */
  fun searchAllSourcesOrdered() {
    val query = _uiState.value.searchQuery.trim()
    if (query.isEmpty()) {
      _uiState.update { it.copy(statusMessage = "اكتب اسم الفيلم أو المسلسل للبحث في جميع المصادر") }
      return
    }
    searchJob?.cancel()
    val currentSources = _uiState.value.sources
    val initialGroups =
      currentSources.map { src ->
        SourceSearchGroup(
          source = src,
          status = SourceSearchStatus.LOADING,
          statusDetail = "جاري البحث...",
        )
      }
    _uiState.update {
      it.copy(
        isSearchingAllSources = true,
        searchGroups = initialGroups,
      )
    }

    searchJob =
      viewModelScope.launch {
        val updatedGroups = initialGroups.toMutableList()
        for ((index, src) in currentSources.withIndex()) {
          val group =
            MultiSourceSearchFetcher.fetchSingleSource(src, query) { sid, url, code, msg ->
              diagnosticLogStore?.record(
                category = "SEARCH_FETCH",
                message = msg,
                sourceId = sid,
                rawUrl = url,
                code = code,
              )
              refreshErrorLogSnapshot()
            }
          updatedGroups[index] = group
          _uiState.update { it.copy(searchGroups = updatedGroups.toList()) }
        }
        _uiState.update { it.copy(isSearchingAllSources = false) }
      }
  }

  fun openSearchResult(item: SearchResultItem) {
    _uiState.update { it.copy(searchFocusedSourceId = item.sourceId) }
    loadInBrowser(
      sourceId = item.sourceId,
      url = item.url,
      restoreScrollY = 0,
      manualQueryBanner = null,
    )
  }

  fun openSourceHomepage(sourceId: SourceId) {
    val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
    val homepage = source.homepageUrl.trim()
    if (!DomainMatcher.isValidHttpOrHttpsUrl(homepage)) {
      _uiState.update {
        it.copy(
          statusMessage = "رابط الصفحة الرئيسية لـ ${source.displayNameAr} غير مهيأ — يمكنك ضبطه من الإعدادات"
        )
      }
      openSettingsScreen(sourceId)
      return
    }
    loadInBrowser(
      sourceId = sourceId,
      url = homepage,
      restoreScrollY = 0,
      manualQueryBanner = null,
    )
  }

  fun submitSearchForSource(sourceId: SourceId) {
    val state = _uiState.value
    val source = state.sources.firstOrNull { it.id == sourceId } ?: return
    _uiState.update { it.copy(searchFocusedSourceId = sourceId) }

    when (val resolution = SearchUrlBuilder.resolveSearchTarget(source, state.searchQuery)) {
      is SearchResolution.SearchTemplateUrl -> {
        loadInBrowser(
          sourceId = sourceId,
          url = resolution.url,
          restoreScrollY = 0,
          manualQueryBanner = null,
        )
      }
      is SearchResolution.HomepageFallback -> {
        loadInBrowser(
          sourceId = sourceId,
          url = resolution.homepageUrl,
          restoreScrollY = 0,
          manualQueryBanner = resolution.query.takeIf { it.isNotEmpty() },
        )
      }
      is SearchResolution.UnconfiguredSource -> {
        _uiState.update {
          it.copy(statusMessage = "أضف رابط ${source.displayNameAr} في الإعدادات أولاً")
        }
        openSettingsScreen(sourceId)
      }
    }
  }

  fun openContinueModalOrDirectResume() {
    val state = _uiState.value
    val pinned = state.pinnedWatchPage
    if (pinned != null) {
      reopenSavedPage(pinned)
      return
    }
    if (state.lastPageBySource.size == 1) {
      reopenSavedPage(state.lastPageBySource.values.first())
      return
    }
    if (state.lastPageBySource.isNotEmpty()) {
      _uiState.update { it.copy(showContinueSheet = true) }
    } else {
      _uiState.update { it.copy(statusMessage = "لا توجد صفحة محفوظة للمتابعة بعد") }
    }
  }

  fun openContinuePicker() {
    val state = _uiState.value
    if (state.pinnedWatchPage == null && state.lastPageBySource.isEmpty()) {
      _uiState.update { it.copy(statusMessage = "لا توجد صفحات محفوظة للمتابعة بعد") }
    } else {
      _uiState.update { it.copy(showContinueSheet = true) }
    }
  }

  fun dismissContinuePicker() {
    _uiState.update { it.copy(showContinueSheet = false) }
  }

  fun reopenSavedPage(saved: SavedPage) {
    _uiState.update { it.copy(showContinueSheet = false) }
    loadInBrowser(
      sourceId = saved.sourceId,
      url = saved.url,
      restoreScrollY = saved.scrollY,
      manualQueryBanner = null,
    )
  }

  fun saveCurrentPageForContinue() {
    val state = _uiState.value
    val url = engine.currentUrl().ifBlank { state.currentUrl }
    if (!DomainMatcher.isValidHttpOrHttpsUrl(url)) {
      _uiState.update { it.copy(statusMessage = "افتح صفحة صالحة أولاً لحفظها للمتابعة") }
      return
    }
    val title = engine.currentTitle().ifBlank { state.currentTitle }.ifBlank { DomainMatcher.extractHost(url) }
    val scrollY = engine.currentScrollY()
    val saved =
      SavedPage(
        sourceId = state.activeSourceId,
        url = url,
        title = title,
        scrollY = scrollY,
        savedAtEpochMs = System.currentTimeMillis(),
      )
    store.savePinnedWatchPage(saved)
    _uiState.update {
      it.copy(
        pinnedWatchPage = saved,
        statusMessage = "تم حفظ الصفحة للمتابعة (${saved.title})",
      )
    }
  }

  fun clearPinnedWatchPage() {
    store.savePinnedWatchPage(null)
    _uiState.update {
      it.copy(
        pinnedWatchPage = null,
        statusMessage = "تمت إزالة صفحة المشاهدة المثبتة",
      )
    }
  }

  fun returnToActiveBrowserIfLoaded() {
    if (_uiState.value.currentUrl.isNotBlank()) {
      _uiState.update { it.copy(activeScreen = AppScreen.BROWSER) }
      engine.onHostResume()
    }
  }

  private fun loadInBrowser(
    sourceId: SourceId,
    url: String,
    restoreScrollY: Int,
    manualQueryBanner: String?,
  ) {
    if (lastOpenedSourceInWebView != null && lastOpenedSourceInWebView != sourceId) {
      snapshotCurrentScrollIfLoaded()
      engine.stopMediaAndSilenceIfSwitching(sourceId)
    }
    lastOpenedSourceInWebView = sourceId
    syncPolicyToEngine(sourceId)
    _uiState.update {
      it.copy(
        activeScreen = AppScreen.BROWSER,
        activeSourceId = sourceId,
        manualSearchBannerQuery = manualQueryBanner,
        loadError = null,
        pendingHostApproval = null,
        isToolbarVisible = false,
        isLoading = true,
        loadProgress = 10,
        currentUrl = url,
      )
    }
    engine.loadUrl(sourceId = sourceId, url = url, restoreScrollY = restoreScrollY)
  }

  fun dismissManualSearchBanner() {
    _uiState.update { it.copy(manualSearchBannerQuery = null) }
  }

  fun reloadCurrentPage() {
    _uiState.update { it.copy(loadError = null, isLoading = true) }
    engine.reload()
  }

  fun toggleNavigationMode() {
    _uiState.update { state ->
      val next =
        if (state.navigationMode == NavigationMode.VIRTUAL_POINTER) {
          NavigationMode.DPAD_FOCUS
        } else {
          NavigationMode.VIRTUAL_POINTER
        }
      val label =
        if (next == NavigationMode.VIRTUAL_POINTER) {
          "تم تفعيل مؤشر الريموت (يظهر عند تحريك الأسهم)"
        } else {
          "تم تفعيل وضع تنقل الريموت المباشر"
        }
      state.copy(
        navigationMode = next,
        isPointerVisible = next == NavigationMode.VIRTUAL_POINTER,
        lastPointerActivityToken = System.currentTimeMillis(),
        statusMessage = label,
      )
    }
  }

  fun onDirectTouchOrMouseInput() {
    if (_uiState.value.isPointerVisible) {
      _uiState.update { it.copy(isPointerVisible = false) }
    }
  }

  fun hidePointerIdle() {
    if (_uiState.value.isPointerVisible) {
      _uiState.update { it.copy(isPointerVisible = false) }
    }
  }

  fun setToolbarVisible(visible: Boolean) {
    _uiState.update { it.copy(isToolbarVisible = visible) }
  }

  fun toggleToolbar() {
    _uiState.update { it.copy(isToolbarVisible = !it.isToolbarVisible) }
  }

  fun movePointer(
    dxNorm: Float,
    dyNorm: Float,
    viewportHeightPx: Int,
  ) {
    val state = _uiState.value
    if (state.activeScreen != AppScreen.BROWSER || state.fullscreenView != null) return

    val nextX = (state.pointerX + dxNorm).coerceIn(0.03f, 0.97f)
    var nextY = state.pointerY + dyNorm
    val now = System.currentTimeMillis()

    if (dyNorm < 0f && nextY <= 0.08f) {
      if (engine.canScrollVertically(-1)) {
        val scrollStep = (viewportHeightPx * 0.14f).toInt().coerceAtLeast(96)
        engine.scrollByPixels(0, -scrollStep)
        nextY = 0.08f
      } else if (nextY <= 0.02f) {
        _uiState.update {
          it.copy(
            pointerX = nextX,
            pointerY = 0.05f,
            isPointerVisible = false,
            isToolbarVisible = true,
          )
        }
        return
      }
    } else if (dyNorm > 0f && nextY >= 0.92f) {
      if (engine.canScrollVertically(1)) {
        val scrollStep = (viewportHeightPx * 0.14f).toInt().coerceAtLeast(96)
        engine.scrollByPixels(0, scrollStep)
        nextY = 0.92f
      }
    }

    _uiState.update {
      it.copy(
        pointerX = nextX,
        pointerY = nextY.coerceIn(0.03f, 0.97f),
        isPointerVisible = true,
        lastPointerActivityToken = now,
      )
    }
  }

  fun clickAtPointer(viewportWidthPx: Int, viewportHeightPx: Int) {
    val state = _uiState.value
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return
    val xPx = state.pointerX * viewportWidthPx
    val yPx = state.pointerY * viewportHeightPx
    _uiState.update {
      it.copy(
        isPointerVisible = true,
        lastPointerActivityToken = System.currentTimeMillis(),
      )
    }
    engine.dispatchPointerClick(xPx, yPx)
  }

  fun approvePendingHost() {
    val pending = _uiState.value.pendingHostApproval ?: return
    val normalized = DomainMatcher.normalizeHost(pending.host)
    if (normalized.isEmpty()) {
      _uiState.update { it.copy(pendingHostApproval = null) }
      return
    }
    val updatedHosts = _uiState.value.approvedHttpsHosts + normalized
    store.saveApprovedHttpsHosts(updatedHosts)
    _uiState.update {
      it.copy(
        approvedHttpsHosts = updatedHosts,
        pendingHostApproval = null,
        statusMessage = "تم السماح بالمضيف $normalized",
      )
    }
    syncPolicyToEngine(pending.sourceId)
    engine.loadApprovedExternalUrl(pending.fullUrl)
  }

  fun rejectPendingHost() {
    _uiState.update {
      it.copy(
        pendingHostApproval = null,
        blockedNotice = "تم رفض التحويل الخارجي والإبقاء على الصفحة الحالية",
      )
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(blockedNotice = null, statusMessage = null) }
  }

  // --- Error Log, Copy & Paste QR ---

  fun openErrorLogDialog() {
    refreshDiagnostics()
    _uiState.update {
      it.copy(
        showErrorLogDialog = true,
        pasteUploadError = null,
      )
    }
  }

  fun dismissErrorLogDialog() {
    _uiState.update { it.copy(showErrorLogDialog = false) }
  }

  fun clearErrorLog() {
    diagnosticLogStore?.clear()
    _uiState.update {
      it.copy(
        uploadedPasteUrl = null,
        pasteUploadError = null,
        statusMessage = "تم مسح سجل الأعطال",
      )
    }
    refreshErrorLogSnapshot()
  }

  fun showCopiedFeedback(label: String) {
    _uiState.update { it.copy(statusMessage = label) }
  }

  fun uploadErrorLogToPaste() {
    val logText = _uiState.value.errorLogText
    if (logText.isBlank() || _uiState.value.isUploadingPaste) return
    _uiState.update {
      it.copy(
        isUploadingPaste = true,
        pasteUploadError = null,
      )
    }
    viewModelScope.launch {
      when (val result = PasteUploader.uploadLog(logText)) {
        is PasteUploadResult.Success -> {
          _uiState.update {
            it.copy(
              isUploadingPaste = false,
              uploadedPasteUrl = result.url,
              pasteUploadError = null,
              statusMessage = "تم رفع السجل وتوليد رابط QR",
            )
          }
        }
        is PasteUploadResult.Failure -> {
          _uiState.update {
            it.copy(
              isUploadingPaste = false,
              pasteUploadError = result.errorMessage,
            )
          }
        }
      }
    }
  }

  private fun refreshErrorLogSnapshot() {
    val storeRef = diagnosticLogStore ?: return
    val diag = _uiState.value.diagnostics
    val chunks = storeRef.buildQrTextChunks(diag)
    _uiState.update {
      it.copy(
        errorLogText = storeRef.buildFullReport(diag),
        errorLogQrPayload = chunks.firstOrNull().orEmpty(),
        errorLogQrChunks = chunks,
        errorLogEventCount = storeRef.snapshotEntries().size + if (storeRef.readLastCrash() != null) 1 else 0,
      )
    }
  }

  // --- Settings ---

  fun saveSourceSettings(
    sourceId: SourceId,
    homepageUrl: String,
    searchTemplateUrl: String,
    adBlockEnabled: Boolean,
  ) {
    val updated =
      _uiState.value.sources.map { src ->
        if (src.id == sourceId) {
          src.copy(
            homepageUrl = homepageUrl.trim(),
            searchTemplateUrl = searchTemplateUrl.trim(),
            adBlockEnabled = adBlockEnabled,
          )
        } else {
          src
        }
      }
    store.saveSources(updated)
    _uiState.update {
      it.copy(
        sources = updated,
        statusMessage = "تم حفظ إعدادات المصدر",
      )
    }
    if (_uiState.value.activeSourceId == sourceId) {
      syncPolicyToEngine(sourceId)
    }
  }

  fun addAdBlockHost(rawHost: String) {
    val host = DomainMatcher.normalizeHost(rawHost)
    if (host.isEmpty() || !host.contains('.')) {
      _uiState.update { it.copy(statusMessage = "أدخل نطاقاً صحيحاً مثل ads.example.com") }
      return
    }
    val updated = _uiState.value.adBlockHosts + host
    store.saveAdBlockHosts(updated)
    _uiState.update {
      it.copy(
        adBlockHosts = updated,
        statusMessage = "تمت إضافة $host لقائمة الحجب",
      )
    }
    syncPolicyToEngine(_uiState.value.activeSourceId)
  }

  fun removeAdBlockHost(host: String) {
    val updated = _uiState.value.adBlockHosts - host
    store.saveAdBlockHosts(updated)
    _uiState.update { it.copy(adBlockHosts = updated) }
    syncPolicyToEngine(_uiState.value.activeSourceId)
  }

  fun resetAdBlockHosts() {
    val defaults = DefaultSources.defaultAdBlockHosts
    store.saveAdBlockHosts(defaults)
    _uiState.update {
      it.copy(
        adBlockHosts = defaults,
        statusMessage = "تمت استعادة قائمة الحجب الافتراضية",
      )
    }
    syncPolicyToEngine(_uiState.value.activeSourceId)
  }

  fun revokeApprovedHost(host: String) {
    val updated = _uiState.value.approvedHttpsHosts - host
    store.saveApprovedHttpsHosts(updated)
    _uiState.update { it.copy(approvedHttpsHosts = updated) }
    syncPolicyToEngine(_uiState.value.activeSourceId)
  }

  fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean, clearResumeHistory: Boolean) {
    engine.clearBrowsingData(clearCookies = clearCookies, clearCache = clearCache)
    if (clearResumeHistory) {
      store.clearLastPages()
      _uiState.update { it.copy(lastPageBySource = emptyMap()) }
    }
    _uiState.update { it.copy(statusMessage = "تم مسح البيانات المحددة") }
  }

  fun handleBackPressed(): Boolean {
    val state = _uiState.value
    if (state.fullscreenView != null || engine.isFullscreen()) {
      engine.exitFullscreen()
      return true
    }
    if (state.showErrorLogDialog) {
      dismissErrorLogDialog()
      return true
    }
    if (state.pendingHostApproval != null) {
      rejectPendingHost()
      return true
    }
    if (state.showContinueSheet) {
      dismissContinuePicker()
      return true
    }
    when (state.activeScreen) {
      AppScreen.BROWSER -> {
        if (state.isToolbarVisible) {
          setToolbarVisible(false)
          return true
        }
        if (engine.canGoBack()) {
          _uiState.update { it.copy(loadError = null) }
          engine.goBack()
          return true
        }
        navigateToHome()
        return true
      }
      AppScreen.SEARCH,
      AppScreen.SETTINGS -> {
        navigateToHome()
        return true
      }
      AppScreen.HOME -> return false
    }
  }

  private fun syncPolicyToEngine(sourceId: SourceId) {
    val state = _uiState.value
    val src = state.sources.firstOrNull { it.id == sourceId } ?: return
    engine.updatePolicy(
      sourceId = sourceId,
      policy =
        NavigationPolicy(
          sourceHomepageHost = DomainMatcher.extractHost(src.homepageUrl),
          currentPageHost = DomainMatcher.extractHost(state.currentUrl),
          approvedHttpsHosts = state.approvedHttpsHosts,
          adBlockEnabled = src.adBlockEnabled,
          adBlockHosts = state.adBlockHosts,
        ),
    )
  }

  private fun snapshotCurrentScrollIfLoaded() {
    val state = _uiState.value
    if (state.activeScreen != AppScreen.BROWSER || state.loadError != null) return
    val url = engine.currentUrl()
    if (!DomainMatcher.isValidHttpOrHttpsUrl(url)) return
    val title = engine.currentTitle().ifBlank { state.currentTitle }.ifBlank { DomainMatcher.extractHost(url) }
    val scrollY = engine.currentScrollY()
    val page =
      SavedPage(
        sourceId = state.activeSourceId,
        url = url,
        title = title,
        scrollY = scrollY,
        savedAtEpochMs = System.currentTimeMillis(),
      )
    store.saveLastPageForSource(page)
    _uiState.update { current ->
      current.copy(lastPageBySource = current.lastPageBySource + (page.sourceId to page))
    }
  }

  // --- BrowserEngineCallbacks ---

  override fun onPageStarted(sourceId: SourceId, url: String) {
    _uiState.update {
      it.copy(
        activeSourceId = sourceId,
        isLoading = true,
        loadProgress = 15,
        currentUrl = url,
        loadError = null,
      )
    }
  }

  override fun onPageFinished(sourceId: SourceId, url: String, title: String) {
    val scrollY = engine.currentScrollY()
    val saved =
      SavedPage(
        sourceId = sourceId,
        url = url,
        title = title,
        scrollY = scrollY,
        savedAtEpochMs = System.currentTimeMillis(),
      )
    store.saveLastPageForSource(saved)
    _uiState.update {
      it.copy(
        activeSourceId = sourceId,
        isLoading = false,
        loadProgress = 100,
        currentUrl = url,
        currentTitle = title,
        lastPageBySource = it.lastPageBySource + (sourceId to saved),
      )
    }
  }

  override fun onProgressChanged(progress: Int) {
    _uiState.update {
      it.copy(
        loadProgress = progress,
        isLoading = progress in 1..99,
      )
    }
  }

  override fun onHistoryStateChanged(canGoBack: Boolean) {
    _uiState.update { it.copy(canGoBack = canGoBack) }
  }

  override fun onBlockedEvent(reason: BlockedReason, detail: String) {
    val msg =
      when (reason) {
        BlockedReason.POPUP_WINDOW -> "تم حجب نافذة منبثقة مع إبقاء الصفحة الحالية"
        BlockedReason.UNSAFE_SCHEME -> "تم منع فتح رابط أو تطبيق خارجي غير آمن (${detail.ifBlank { "scheme" }})"
        BlockedReason.UNRELATED_REDIRECT -> "تم حجب تحويل غير آمن خارج نطاق المصدر"
        BlockedReason.AD_OR_TRACKER_HOST -> "تم حجب نطاق إعلاني أو تتبّع"
      }
    diagnosticLogStore?.record(
      category = "BLOCKED_${reason.name}",
      message = msg,
      sourceId = _uiState.value.activeSourceId,
    )
    refreshErrorLogSnapshot()
    _uiState.update { it.copy(blockedNotice = msg) }
  }

  override fun onPendingHostApproval(sourceId: SourceId, host: String, url: String) {
    _uiState.update {
      it.copy(
        pendingHostApproval = PendingHostApproval(host = host, fullUrl = url, sourceId = sourceId)
      )
    }
  }

  override fun onLoadError(error: BrowserLoadError) {
    diagnosticLogStore?.record(
      category = if (error.isSslError) "SSL_ERROR" else "WEBVIEW_ERROR",
      message = error.description.ifBlank { "Load failed" },
      sourceId = error.sourceId,
      rawUrl = error.url,
      code = error.errorCode,
    )
    refreshErrorLogSnapshot()
    _uiState.update {
      it.copy(
        isLoading = false,
        loadError = error,
      )
    }
  }

  override fun onEnterFullscreen(customView: View) {
    _uiState.update {
      it.copy(
        fullscreenView = customView,
        isToolbarVisible = false,
      )
    }
  }

  override fun onExitFullscreen() {
    _uiState.update { it.copy(fullscreenView = null) }
  }
}
