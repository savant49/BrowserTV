package com.example.ui

import android.view.View
import com.example.model.AppScreen
import com.example.model.BrowserLoadError
import com.example.model.DefaultSources
import com.example.model.DiagnosticsSnapshot
import com.example.model.NavigationMode
import com.example.model.PendingHostApproval
import com.example.model.SavedPage
import com.example.model.SourceConfig
import com.example.model.SourceId
import com.example.model.SourceSearchGroup

data class BrowserUiState(
  val activeScreen: AppScreen = AppScreen.HOME,
  val sources: List<SourceConfig> = DefaultSources.all(),
  val activeSourceId: SourceId = SourceId.TOPCINEMA,
  val searchQuery: String = "",
  val searchFocusedSourceId: SourceId = SourceId.TOPCINEMA,
  val isSearchingAllSources: Boolean = false,
  val searchGroups: List<SourceSearchGroup> = emptyList(),
  val manualSearchBannerQuery: String? = null,
  val pinnedWatchPage: SavedPage? = null,
  val lastPageBySource: Map<SourceId, SavedPage> = emptyMap(),
  val navigationMode: NavigationMode = NavigationMode.VIRTUAL_POINTER,
  val isPointerVisible: Boolean = false,
  val lastPointerActivityToken: Long = 0L,
  val pointerX: Float = 0.5f,
  val pointerY: Float = 0.5f,
  val isToolbarVisible: Boolean = false,
  val isLoading: Boolean = false,
  val loadProgress: Int = 0,
  val currentUrl: String = "",
  val currentTitle: String = "",
  val canGoBack: Boolean = false,
  val loadError: BrowserLoadError? = null,
  val pendingHostApproval: PendingHostApproval? = null,
  val blockedNotice: String? = null,
  val statusMessage: String? = null,
  val fullscreenView: View? = null,
  val adBlockHosts: Set<String> = DefaultSources.defaultAdBlockHosts,
  val approvedHttpsHosts: Set<String> = emptySet(),
  val diagnostics: DiagnosticsSnapshot,
  val showContinueSheet: Boolean = false,
  val settingsTargetSourceId: SourceId? = null,
  val showErrorLogDialog: Boolean = false,
  val errorLogText: String = "",
  val errorLogQrPayload: String = "",
  val errorLogQrChunks: List<String> = emptyList(),
  val errorLogEventCount: Int = 0,
  val isUploadingPaste: Boolean = false,
  val uploadedPasteUrl: String? = null,
  val pasteUploadError: String? = null,
)
