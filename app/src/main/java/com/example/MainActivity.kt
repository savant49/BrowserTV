package com.example

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BrowserPreferencesStore
import com.example.data.DiagnosticLogStore
import com.example.engine.BrowserEngine
import com.example.engine.DeviceDiagnostics
import com.example.engine.SystemWebViewEngine
import com.example.model.AppScreen
import com.example.model.NavigationMode
import com.example.ui.BrowserUiState
import com.example.ui.BrowserViewModel
import com.example.ui.screens.BrowserOverlayLayer
import com.example.ui.screens.ErrorLogDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BrowserTvTheme
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.IvoryPrimary
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

  private lateinit var engine: BrowserEngine
  private lateinit var viewModel: BrowserViewModel

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val store = BrowserPreferencesStore(applicationContext)
    val logStore = DiagnosticLogStore(applicationContext).apply { installUncaughtCrashRecorder() }
    engine = SystemWebViewEngine(this)
    viewModel =
      BrowserViewModel(
        store = store,
        engine = engine,
        diagnosticsProvider = { DeviceDiagnostics.collect(applicationContext) },
        diagnosticLogStore = logStore,
      )

    onBackPressedDispatcher.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          if (!viewModel.handleBackPressed()) {
            isEnabled = false
            onBackPressedDispatcher.onBackPressed()
            isEnabled = true
          }
        }
      },
    )

    setContent {
      BrowserTvTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        BrowserTvAppRoot(
          uiState = uiState,
          engine = engine,
          viewModel = viewModel,
        )
      }
    }
  }

  @SuppressLint("RestrictedApi")
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val state = viewModel.uiState.value
    if (
      state.activeScreen == AppScreen.BROWSER &&
        state.fullscreenView == null &&
        state.pendingHostApproval == null
    ) {
      val keyCode = event.keyCode
      if (
        keyCode == KeyEvent.KEYCODE_MENU ||
          keyCode == KeyEvent.KEYCODE_SETTINGS ||
          keyCode == KeyEvent.KEYCODE_INFO
      ) {
        if (event.action == KeyEvent.ACTION_DOWN) {
          viewModel.toggleToolbar()
        }
        return true
      }

      if (!state.isToolbarVisible && state.loadError == null) {
        if (state.navigationMode == NavigationMode.VIRTUAL_POINTER) {
          val wv = engine.webViewOrNull()
          val viewportH = (wv?.height ?: 1080).coerceAtLeast(1)
          val viewportW = (wv?.width ?: 1920).coerceAtLeast(1)
          val step = 0.022f + (event.repeatCount.coerceAtMost(8) * 0.008f)

          when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
              if (event.action == KeyEvent.ACTION_DOWN) {
                viewModel.movePointer(-step, 0f, viewportH)
              }
              return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
              if (event.action == KeyEvent.ACTION_DOWN) {
                viewModel.movePointer(step, 0f, viewportH)
              }
              return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
              if (event.action == KeyEvent.ACTION_DOWN) {
                viewModel.movePointer(0f, -step, viewportH)
              }
              return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
              if (event.action == KeyEvent.ACTION_DOWN) {
                viewModel.movePointer(0f, step, viewportH)
              }
              return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
              if (event.action == KeyEvent.ACTION_UP) {
                if (state.isPointerVisible) {
                  viewModel.clickAtPointer(viewportW, viewportH)
                } else {
                  return super.dispatchKeyEvent(event)
                }
              }
              return true
            }
          }
        } else {
          // Standard D-pad focus & scroll mode: allow WebView navigation, scroll fallback, and top toolbar
          if (keyCode == KeyEvent.KEYCODE_DPAD_UP && event.action == KeyEvent.ACTION_DOWN) {
            val handledByWebView = super.dispatchKeyEvent(event)
            if (!handledByWebView) {
              if (engine.canScrollVertically(-1)) {
                val step = ((engine.webViewOrNull()?.height ?: 720) * 0.16f).toInt().coerceAtLeast(110)
                engine.scrollByPixels(0, -step)
                return true
              }
              viewModel.setToolbarVisible(true)
              return true
            }
            return true
          }
          if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && event.action == KeyEvent.ACTION_DOWN) {
            val handledByWebView = super.dispatchKeyEvent(event)
            if (!handledByWebView && engine.canScrollVertically(1)) {
              val step = ((engine.webViewOrNull()?.height ?: 720) * 0.16f).toInt().coerceAtLeast(110)
              engine.scrollByPixels(0, step)
              return true
            }
            return handledByWebView
          }
        }
      }
    }
    return super.dispatchKeyEvent(event)
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (
      ev.actionMasked == MotionEvent.ACTION_DOWN ||
        ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN ||
        ev.actionMasked == MotionEvent.ACTION_MOVE
    ) {
      viewModel.onDirectTouchOrMouseInput()
    }
    return super.dispatchTouchEvent(ev)
  }

  override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
    if ((ev.source and InputDevice.SOURCE_CLASS_POINTER) != 0) {
      viewModel.onDirectTouchOrMouseInput()
    }
    return super.dispatchGenericMotionEvent(ev)
  }

  override fun onPause() {
    super.onPause()
    engine.onHostPause()
  }

  override fun onResume() {
    super.onResume()
    if (viewModel.uiState.value.activeScreen == AppScreen.BROWSER) {
      engine.onHostResume()
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    engine.destroy()
  }
}

@Composable
fun BrowserTvAppRoot(
  uiState: BrowserUiState,
  engine: BrowserEngine,
  viewModel: BrowserViewModel,
) {
  val activeToast = uiState.statusMessage ?: uiState.blockedNotice
  LaunchedEffect(activeToast) {
    if (activeToast != null) {
      delay(3400L)
      viewModel.clearMessages()
    }
  }

  LaunchedEffect(uiState.isPointerVisible, uiState.lastPointerActivityToken) {
    if (uiState.isPointerVisible) {
      delay(3500L)
      viewModel.hidePointerIdle()
    }
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(ObsidianBg)
        .safeDrawingPadding()
  ) {
    // Keep ONE WebView alive across screens; keep touch & Bluetooth mouse focusable when active
    val webView = engine.webViewOrNull()
    if (webView != null) {
      AndroidView(
        factory = {
          (webView.parent as? ViewGroup)?.removeView(webView)
          webView
        },
        update = { wv ->
          val browserActive = uiState.activeScreen == AppScreen.BROWSER
          wv.visibility = if (browserActive) View.VISIBLE else View.INVISIBLE
          val allowWvFocus =
            browserActive &&
              !uiState.isToolbarVisible &&
              uiState.loadError == null &&
              uiState.pendingHostApproval == null
          wv.isFocusable = allowWvFocus
          wv.isFocusableInTouchMode = allowWvFocus
        },
        modifier = Modifier.fillMaxSize().testTag("single_webview_host"),
      )
    }

    when (uiState.activeScreen) {
      AppScreen.BROWSER -> {
        BrowserOverlayLayer(
          uiState = uiState,
          onHome = { viewModel.navigateToHome() },
          onBackInSite = {
            if (engine.canGoBack()) engine.goBack() else viewModel.navigateToHome()
          },
          onReload = { viewModel.reloadCurrentPage() },
          onSearch = { viewModel.openSearchScreen() },
          onSaveWatchPage = { viewModel.saveCurrentPageForContinue() },
          onTogglePointerMode = { viewModel.toggleNavigationMode() },
          onOpenToolbar = { viewModel.setToolbarVisible(true) },
          onCloseToolbar = { viewModel.setToolbarVisible(false) },
          onDismissManualQueryBanner = { viewModel.dismissManualSearchBanner() },
          onOpenSettings = { viewModel.openSettingsScreen(uiState.activeSourceId) },
          onOpenErrorLog = { viewModel.openErrorLogDialog() },
          onApproveHost = { viewModel.approvePendingHost() },
          onRejectHost = { viewModel.rejectPendingHost() },
        )
      }
      AppScreen.HOME -> {
        HomeScreen(
          uiState = uiState,
          onOpenSource = { viewModel.openSourceHomepage(it) },
          onOpenSearch = { viewModel.openSearchScreen() },
          onContinueClick = { viewModel.openContinueModalOrDirectResume() },
          onOpenContinuePicker = { viewModel.openContinuePicker() },
          onDismissContinuePicker = { viewModel.dismissContinuePicker() },
          onSelectSavedPage = { viewModel.reopenSavedPage(it) },
          onOpenSettings = { viewModel.openSettingsScreen() },
          onOpenErrorLog = { viewModel.openErrorLogDialog() },
          onReturnToActivePage = { viewModel.returnToActiveBrowserIfLoaded() },
        )
      }
      AppScreen.SEARCH -> {
        SearchScreen(
          uiState = uiState,
          onQueryChange = { viewModel.updateSearchQuery(it) },
          onSearchAllSources = { viewModel.searchAllSourcesOrdered() },
          onSelectSourceSearch = { viewModel.submitSearchForSource(it) },
          onOpenResultItem = { viewModel.openSearchResult(it) },
          onConfigureSource = { viewModel.openSettingsScreen(it) },
          onBackHome = { viewModel.navigateToHome() },
        )
      }
      AppScreen.SETTINGS -> {
        SettingsScreen(
          uiState = uiState,
          onSaveSource = { id, homepage, template, adBlock ->
            viewModel.saveSourceSettings(id, homepage, template, adBlock)
          },
          onAddAdBlockHost = { viewModel.addAdBlockHost(it) },
          onRemoveAdBlockHost = { viewModel.removeAdBlockHost(it) },
          onResetAdBlockHosts = { viewModel.resetAdBlockHosts() },
          onRevokeApprovedHost = { viewModel.revokeApprovedHost(it) },
          onClearBrowsingData = { cookies, cache, history ->
            viewModel.clearBrowsingData(cookies, cache, history)
          },
          onClearPinnedWatchPage = { viewModel.clearPinnedWatchPage() },
          onRefreshDiagnostics = { viewModel.refreshDiagnostics() },
          onOpenErrorLog = { viewModel.openErrorLogDialog() },
          onBackHome = { viewModel.navigateToHome() },
        )
      }
    }

    if (uiState.showErrorLogDialog) {
      ErrorLogDialog(
        uiState = uiState,
        onUploadPaste = { viewModel.uploadErrorLogToPaste() },
        onClearLog = { viewModel.clearErrorLog() },
        onCopiedFeedback = { viewModel.showCopiedFeedback(it) },
        onDismiss = { viewModel.dismissErrorLogDialog() },
      )
    }

    // Floating status / blocked nuisance toast
    AnimatedVisibility(
      visible = activeToast != null && uiState.fullscreenView == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = CarbonSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, CinemaGold),
        modifier = Modifier.testTag("tv_status_toast"),
      ) {
        Text(
          text = activeToast.orEmpty(),
          style = MaterialTheme.typography.bodyLarge,
          color = IvoryPrimary,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
      }
    }
  }
}
