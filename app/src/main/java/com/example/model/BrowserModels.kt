package com.example.model

enum class SourceId(val stableId: String, val displayNameAr: String) {
  TOPCINEMA("topcinema", "توب سينما"),
  WATCHSERIES("watchseries", "ووتش سيريس"),
  AKWAM("akwam", "أكوام"),
  FASELHD("faselhd", "فاصل HD إعلاني");

  companion object {
    fun fromId(id: String?): SourceId? = entries.firstOrNull { it.stableId == id }
  }
}

data class SourceConfig(
  val id: SourceId,
  val displayNameAr: String,
  val homepageUrl: String,
  val searchTemplateUrl: String,
  val adBlockEnabled: Boolean = true,
)

data class SavedPage(
  val sourceId: SourceId,
  val url: String,
  val title: String,
  val scrollY: Int,
  val savedAtEpochMs: Long,
)

data class PendingHostApproval(
  val host: String,
  val fullUrl: String,
  val sourceId: SourceId,
)

data class BrowserLoadError(
  val sourceId: SourceId,
  val url: String,
  val errorCode: Int,
  val description: String,
  val isSslError: Boolean = false,
)

data class DiagnosticsSnapshot(
  val webViewPackageName: String,
  val webViewVersionName: String,
  val androidRelease: String,
  val androidSdkInt: Int,
  val supportedAbis: List<String>,
  val availableRamMb: Long,
  val totalRamMb: Long,
  val isLowMemory: Boolean,
)

enum class AppScreen {
  HOME,
  SEARCH,
  BROWSER,
  SETTINGS,
}

enum class NavigationMode {
  VIRTUAL_POINTER,
  DPAD_FOCUS,
}

data class SearchResultItem(
  val sourceId: SourceId,
  val title: String,
  val url: String,
)

enum class SourceSearchStatus {
  IDLE,
  LOADING,
  RESULTS_FOUND,
  NO_RESULTS,
  NO_TEMPLATE,
  ERROR_OR_CHALLENGE,
}

data class SourceSearchGroup(
  val source: SourceConfig,
  val status: SourceSearchStatus = SourceSearchStatus.IDLE,
  val results: List<SearchResultItem> = emptyList(),
  val searchPageUrl: String? = null,
  val statusDetail: String = "",
)

object DefaultSources {
  fun all(): List<SourceConfig> =
    listOf(
      SourceConfig(
        id = SourceId.TOPCINEMA,
        displayNameAr = SourceId.TOPCINEMA.displayNameAr,
        homepageUrl = "https://topcineema.com/",
        searchTemplateUrl = "",
        adBlockEnabled = true,
      ),
      SourceConfig(
        id = SourceId.WATCHSERIES,
        displayNameAr = SourceId.WATCHSERIES.displayNameAr,
        homepageUrl = "https://watchseries.bar/home",
        searchTemplateUrl = "",
        adBlockEnabled = true,
      ),
      SourceConfig(
        id = SourceId.AKWAM,
        displayNameAr = SourceId.AKWAM.displayNameAr,
        homepageUrl = "https://akwam.ss/",
        searchTemplateUrl = "",
        adBlockEnabled = true,
      ),
      SourceConfig(
        id = SourceId.FASELHD,
        displayNameAr = SourceId.FASELHD.displayNameAr,
        homepageUrl = "https://www.faselhd.cc",
        searchTemplateUrl = "",
        adBlockEnabled = true,
      ),
    )

  val defaultAdBlockHosts: Set<String> =
    linkedSetOf(
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "adservice.google.com",
      "pagead2.googlesyndication.com",
      "popads.net",
      "popcash.net",
      "propellerads.com",
      "exoclick.com",
      "juicyads.com",
      "adsterra.com",
      "histats.com",
      "taboola.com",
      "outbrain.com",
      "mgid.com",
      "onclickalgo.com",
      "acscdn.com",
    )
}
