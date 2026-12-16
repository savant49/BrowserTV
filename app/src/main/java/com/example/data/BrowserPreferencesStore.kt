package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.engine.DomainMatcher
import com.example.model.DefaultSources
import com.example.model.SavedPage
import com.example.model.SourceConfig
import com.example.model.SourceId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Strictly local, app-private persistence for BrowserTV.
 * Never logs URLs or search history and never shares data with any external app.
 */
class BrowserPreferencesStore(context: Context) {

  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadSources(): List<SourceConfig> {
    val defaults = DefaultSources.all()
    val raw = prefs.getString(KEY_SOURCES, null) ?: return defaults
    return try {
      val arr = JSONArray(raw)
      val byId = mutableMapOf<SourceId, SourceConfig>()
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = SourceId.fromId(obj.optString("id")) ?: continue
        val fallback = defaults.first { it.id == id }
        byId[id] =
          SourceConfig(
            id = id,
            displayNameAr = fallback.displayNameAr,
            homepageUrl = obj.optString("homepageUrl", fallback.homepageUrl),
            searchTemplateUrl = obj.optString("searchTemplateUrl", fallback.searchTemplateUrl),
            adBlockEnabled = obj.optBoolean("adBlockEnabled", true),
          )
      }
      defaults.map { byId[it.id] ?: it }
    } catch (_: Exception) {
      defaults
    }
  }

  fun saveSources(sources: List<SourceConfig>) {
    val arr = JSONArray()
    sources.take(4).forEach { src ->
      val obj =
        JSONObject()
          .put("id", src.id.stableId)
          .put("homepageUrl", src.homepageUrl.trim())
          .put("searchTemplateUrl", src.searchTemplateUrl.trim())
          .put("adBlockEnabled", src.adBlockEnabled)
      arr.put(obj)
    }
    prefs.edit().putString(KEY_SOURCES, arr.toString()).apply()
  }

  fun loadPinnedWatchPage(): SavedPage? {
    val raw = prefs.getString(KEY_PINNED_WATCH_PAGE, null) ?: return null
    return parseSavedPage(raw)
  }

  fun savePinnedWatchPage(page: SavedPage?) {
    if (page == null) {
      prefs.edit().remove(KEY_PINNED_WATCH_PAGE).apply()
    } else {
      prefs.edit().putString(KEY_PINNED_WATCH_PAGE, serializeSavedPage(page).toString()).apply()
    }
  }

  fun loadLastPagesBySource(): Map<SourceId, SavedPage> {
    val raw = prefs.getString(KEY_LAST_PAGES, null) ?: return emptyMap()
    return try {
      val obj = JSONObject(raw)
      val result = linkedMapOf<SourceId, SavedPage>()
      for (id in SourceId.entries) {
        val item = obj.optJSONObject(id.stableId) ?: continue
        val parsed = parseSavedPageObj(item) ?: continue
        result[id] = parsed
      }
      result
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun saveLastPageForSource(page: SavedPage) {
    val existing = loadLastPagesBySource().toMutableMap()
    existing[page.sourceId] = page
    val root = JSONObject()
    existing.forEach { (id, saved) -> root.put(id.stableId, serializeSavedPage(saved)) }
    prefs.edit().putString(KEY_LAST_PAGES, root.toString()).apply()
  }

  fun clearLastPages() {
    prefs.edit().remove(KEY_LAST_PAGES).apply()
  }

  fun loadAdBlockHosts(): Set<String> {
    val raw = prefs.getString(KEY_AD_BLOCK_HOSTS, null) ?: return DefaultSources.defaultAdBlockHosts
    return try {
      val arr = JSONArray(raw)
      val set = linkedSetOf<String>()
      for (i in 0 until arr.length()) {
        val host = DomainMatcher.normalizeHost(arr.optString(i))
        if (host.isNotEmpty()) set.add(host)
      }
      set
    } catch (_: Exception) {
      DefaultSources.defaultAdBlockHosts
    }
  }

  fun saveAdBlockHosts(hosts: Set<String>) {
    val arr = JSONArray()
    hosts.mapNotNull { DomainMatcher.normalizeHost(it).takeIf(String::isNotEmpty) }.distinct().forEach {
      arr.put(it)
    }
    prefs.edit().putString(KEY_AD_BLOCK_HOSTS, arr.toString()).apply()
  }

  fun loadApprovedHttpsHosts(): Set<String> {
    val raw = prefs.getString(KEY_APPROVED_HOSTS, null) ?: return emptySet()
    return try {
      val arr = JSONArray(raw)
      val set = linkedSetOf<String>()
      for (i in 0 until arr.length()) {
        val host = DomainMatcher.normalizeHost(arr.optString(i))
        if (host.isNotEmpty()) set.add(host)
      }
      set
    } catch (_: Exception) {
      emptySet()
    }
  }

  fun saveApprovedHttpsHosts(hosts: Set<String>) {
    val arr = JSONArray()
    hosts.mapNotNull { DomainMatcher.normalizeHost(it).takeIf(String::isNotEmpty) }.distinct().forEach {
      arr.put(it)
    }
    prefs.edit().putString(KEY_APPROVED_HOSTS, arr.toString()).apply()
  }

  private fun serializeSavedPage(page: SavedPage): JSONObject =
    JSONObject()
      .put("sourceId", page.sourceId.stableId)
      .put("url", page.url)
      .put("title", page.title)
      .put("scrollY", page.scrollY)
      .put("savedAtEpochMs", page.savedAtEpochMs)

  private fun parseSavedPage(raw: String): SavedPage? =
    try {
      parseSavedPageObj(JSONObject(raw))
    } catch (_: Exception) {
      null
    }

  private fun parseSavedPageObj(obj: JSONObject): SavedPage? {
    val id = SourceId.fromId(obj.optString("sourceId")) ?: return null
    val url = obj.optString("url")
    if (!DomainMatcher.isValidHttpOrHttpsUrl(url)) return null
    return SavedPage(
      sourceId = id,
      url = url,
      title = obj.optString("title", ""),
      scrollY = obj.optInt("scrollY", 0).coerceAtLeast(0),
      savedAtEpochMs = obj.optLong("savedAtEpochMs", 0L),
    )
  }

  companion object {
    private const val PREFS_NAME = "browsertv_local_store"
    private const val KEY_SOURCES = "sources_v1"
    private const val KEY_PINNED_WATCH_PAGE = "pinned_watch_page_v1"
    private const val KEY_LAST_PAGES = "last_pages_by_source_v1"
    private const val KEY_AD_BLOCK_HOSTS = "ad_block_hosts_v1"
    private const val KEY_APPROVED_HOSTS = "approved_https_hosts_v1"
  }
}
