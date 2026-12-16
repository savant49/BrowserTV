package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.WebView
import com.example.model.DiagnosticsSnapshot

object DeviceDiagnostics {

  private val candidateWebViewPackages =
    listOf(
      "com.google.android.webview",
      "com.android.webview",
      "com.android.chrome",
      "com.chrome.beta",
      "com.chrome.dev",
    )

  /**
   * Collects actual runtime WebView package/version, Android API level, supported ABIs,
   * and available RAM without calling WebSettings.getDefaultUserAgent() on startup.
   */
  fun collect(context: Context): DiagnosticsSnapshot {
    val (pkgName, versionName) = resolveWebViewPackageInfo(context)
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    if (activityManager != null) {
      activityManager.getMemoryInfo(memInfo)
    }

    val availMb = memInfo.availMem / (1024L * 1024L)
    val totalMb = memInfo.totalMem / (1024L * 1024L)

    return DiagnosticsSnapshot(
      webViewPackageName = pkgName,
      webViewVersionName = versionName,
      androidRelease = Build.VERSION.RELEASE ?: "?",
      androidSdkInt = Build.VERSION.SDK_INT,
      supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
      availableRamMb = availMb,
      totalRamMb = totalMb,
      isLowMemory = memInfo.lowMemory,
    )
  }

  private fun resolveWebViewPackageInfo(context: Context): Pair<String, String> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      try {
        val pkg = WebView.getCurrentWebViewPackage()
        if (pkg != null) {
          return (pkg.packageName ?: "غير معروف") to (pkg.versionName ?: "غير معروف")
        }
      } catch (_: Throwable) {
        // Fallback to PackageManager lookup below
      }
    }

    val pm = context.packageManager
    for (candidate in candidateWebViewPackages) {
      try {
        @Suppress("DEPRECATION")
        val info = pm.getPackageInfo(candidate, 0)
        if (info != null) {
          return candidate to (info.versionName ?: "غير معروف")
        }
      } catch (_: PackageManager.NameNotFoundException) {
        // Try next candidate
      } catch (_: Throwable) {
        // Ignore security/binder failures on exotic TV ROMs
      }
    }

    return "WebView النظام" to "غير متاح عبر مدير الحزم"
  }
}
