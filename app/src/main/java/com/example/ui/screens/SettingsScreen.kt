package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SourceConfig
import com.example.model.SourceId
import com.example.ui.BrowserUiState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvBadge
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  uiState: BrowserUiState,
  onSaveSource: (SourceId, String, String, Boolean) -> Unit,
  onAddAdBlockHost: (String) -> Unit,
  onRemoveAdBlockHost: (String) -> Unit,
  onResetAdBlockHosts: () -> Unit,
  onRevokeApprovedHost: (String) -> Unit,
  onClearBrowsingData: (clearCookies: Boolean, clearCache: Boolean, clearResumeHistory: Boolean) -> Unit,
  onClearPinnedWatchPage: () -> Unit,
  onRefreshDiagnostics: () -> Unit,
  onOpenErrorLog: () -> Unit,
  onBackHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val backFocus = remember { FocusRequester() }
  LaunchedEffect(Unit) {
    runCatching { backFocus.requestFocus() }
  }

  var newBlockHost by remember { mutableStateOf("") }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBg)
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 36.dp, vertical = 28.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "الإعدادات والتشخيص",
            style = MaterialTheme.typography.headlineMedium,
            color = CinemaGold,
          )
          Text(
            text = "تعديل روابط المصادر الأربعة، قائمة الحجب، المضيفين المسموح بهم، وفحص WebView والذاكرة.",
            style = MaterialTheme.typography.bodyLarge,
            color = SlateSecondary,
          )
        }

        TvActionButton(
          label = "العودة للرئيسية",
          onClick = onBackHome,
          testTag = "settings_back_home_button",
          focusRequester = backFocus,
          leadingIcon = {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "العودة للرئيسية",
              tint = IvoryPrimary,
              modifier = Modifier.size(18.dp),
            )
          },
        )
      }

      // Section 1: Diagnostics (Real WebView + API + ABIs + RAM)
      DiagnosticsCard(
        uiState = uiState,
        onRefresh = onRefreshDiagnostics,
        onOpenErrorLog = onOpenErrorLog,
      )

      // Section 2: Editable URLs & Per-Source Ad-Block Switch
      Text(
        text = "المصادر الأربعة (قابلة للتعديل)",
        style = MaterialTheme.typography.titleLarge,
        color = IvoryPrimary,
      )
      uiState.sources.forEach { source ->
        SourceSettingsCard(
          source = source,
          isHighlighted = uiState.settingsTargetSourceId == source.id,
          onSave = onSaveSource,
        )
      }

      // Section 3: Editable Ad/Tracker Blocklist & Approved HTTPS Hosts
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CarbonSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "قائمة حجب نطاقات الإعلانات والتتبّع (${uiState.adBlockHosts.size})",
              style = MaterialTheme.typography.titleLarge,
              color = IvoryPrimary,
            )
            TvActionButton(
              label = "استعادة الافتراضي",
              onClick = onResetAdBlockHosts,
              testTag = "settings_reset_blocklist_button",
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = "استعادة القائمة الافتراضية",
                  tint = IvoryPrimary,
                  modifier = Modifier.size(16.dp),
                )
              },
            )
          }

          Text(
            text = "تُطابق القائمة النطاق الدقيق أو النطاقات الفرعية الحقيقية فقط (بدون مطابقة تشابهات النص).",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondary,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = newBlockHost,
              onValueChange = { newBlockHost = it },
              modifier = Modifier.weight(1f).testTag("settings_add_block_host_input"),
              singleLine = true,
              label = { Text("أضف نطاقاً للحجب") },
              placeholder = { Text("مثال: ads.example.com") },
              colors = settingsTextFieldColors(),
            )
            TvActionButton(
              label = "إضافة",
              onClick = {
                onAddAdBlockHost(newBlockHost)
                newBlockHost = ""
              },
              testTag = "settings_add_block_host_button",
              isPrimary = true,
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = "إضافة نطاق",
                  tint = ObsidianBg,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            uiState.adBlockHosts.sorted().forEach { host ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .background(CarbonElevated, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = host,
                  style = MaterialTheme.typography.bodyLarge,
                  color = IvoryPrimary,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                TvActionButton(
                  label = "حذف",
                  onClick = { onRemoveAdBlockHost(host) },
                  testTag = "remove_block_host_$host",
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Filled.Delete,
                      contentDescription = "حذف $host",
                      tint = CoralError,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                )
              }
            }
          }

          if (uiState.approvedHttpsHosts.isNotEmpty()) {
            Text(
              text = "مضيفو HTTPS المسموح بهم يدوياً (${uiState.approvedHttpsHosts.size})",
              style = MaterialTheme.typography.titleMedium,
              color = CinemaGold,
            )
            uiState.approvedHttpsHosts.sorted().forEach { host ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .background(CarbonElevated, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = host,
                  style = MaterialTheme.typography.bodyLarge,
                  color = EmeraldAccent,
                  modifier = Modifier.weight(1f),
                )
                TvActionButton(
                  label = "إلغاء السماح",
                  onClick = { onRevokeApprovedHost(host) },
                  testTag = "revoke_approved_host_$host",
                )
              }
            }
          }
        }
      }

      // Section 4: Data & Storage Controls
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CarbonSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "إدارة البيانات المحلية وملفات الارتباط",
            style = MaterialTheme.typography.titleLarge,
            color = IvoryPrimary,
          )
          Text(
            text = "جميع الصفحات المحفوظة وسجل المتابعة محلي داخل التطبيق فقط ولا يُسجَّل في السجلات (Logs).",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondary,
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            TvActionButton(
              label = "مسح ذاكرة التخزين المؤقت",
              onClick = { onClearBrowsingData(false, true, false) },
              testTag = "settings_clear_cache_button",
            )
            TvActionButton(
              label = "مسح الكوكيز والتخزين",
              onClick = { onClearBrowsingData(true, false, false) },
              testTag = "settings_clear_cookies_button",
            )
            TvActionButton(
              label = "مسح آخر الصفحات",
              onClick = { onClearBrowsingData(false, false, true) },
              testTag = "settings_clear_history_button",
            )
            if (uiState.pinnedWatchPage != null) {
              TvActionButton(
                label = "إزالة صفحة المتابعة المثبتة",
                onClick = onClearPinnedWatchPage,
                testTag = "settings_clear_pinned_button",
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticsCard(
  uiState: BrowserUiState,
  onRefresh: () -> Unit,
  onOpenErrorLog: () -> Unit,
) {
  val diag = uiState.diagnostics
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = CarbonSurface,
    border = BorderStroke(1.dp, HairlineBorder),
    modifier = Modifier.fillMaxWidth().testTag("settings_diagnostics_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = "التشخيص",
            tint = CinemaGold,
          )
          Text(
            text = "التشخيص الفعلي للمحرك والجهاز",
            style = MaterialTheme.typography.titleLarge,
            color = CinemaGold,
          )
        }
        TvActionButton(
          label = "تحديث القياس",
          onClick = onRefresh,
          testTag = "diagnostics_refresh_button",
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "تحديث القياس",
              tint = IvoryPrimary,
              modifier = Modifier.size(16.dp),
            )
          },
        )
        TvActionButton(
          label = "سجل الأعطال و QR",
          onClick = onOpenErrorLog,
          testTag = "settings_error_log_button",
          isPrimary = true,
        )
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        DiagMetricTile(
          label = "حزمة WebView",
          value = diag.webViewPackageName,
          subValue = "الإصدار: ${diag.webViewVersionName}",
          modifier = Modifier.weight(1f).widthIn(min = 160.dp),
        )
        DiagMetricTile(
          label = "نظام أندرويد",
          value = "Android ${diag.androidRelease}",
          subValue = "API ${diag.androidSdkInt}",
          modifier = Modifier.weight(1f).widthIn(min = 160.dp),
        )
        DiagMetricTile(
          label = "المعمارية (ABIs)",
          value = diag.supportedAbis.joinToString(", ").ifEmpty { "غير متاح" },
          subValue = "معمارية الجهاز الفعلية",
          modifier = Modifier.weight(1f).widthIn(min = 160.dp),
        )
        DiagMetricTile(
          label = "الذاكرة المتاحة (RAM)",
          value = "${diag.availableRamMb} MB متاح",
          subValue = "الإجمالي: ${diag.totalRamMb} MB" + if (diag.isLowMemory) " (ذاكرة منخفضة)" else "",
          modifier = Modifier.weight(1f).widthIn(min = 160.dp),
        )
      }

      Text(
        text =
          "ملاحظة الصدق التقني لـ API 25: يعتمد التطبيق على Android System WebView الوحيد دون تضمين محركات بديلة لأن كلاً من Chromium (منذ v120) وMozilla GeckoView (منذ v144) أنهيا الدعم الرسمي لنظام Android 7.1.2.",
        style = MaterialTheme.typography.bodyMedium,
        color = SlateSecondary,
      )
    }
  }
}

@Composable
private fun DiagMetricTile(
  label: String,
  value: String,
  subValue: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .background(CarbonElevated, RoundedCornerShape(12.dp))
        .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = IvoryPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subValue,
      style = MaterialTheme.typography.bodyMedium,
      color = CinemaGold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SourceSettingsCard(
  source: SourceConfig,
  isHighlighted: Boolean,
  onSave: (SourceId, String, String, Boolean) -> Unit,
) {
  var homepage by remember(source.id, source.homepageUrl) { mutableStateOf(source.homepageUrl) }
  var searchTemplate by remember(source.id, source.searchTemplateUrl) { mutableStateOf(source.searchTemplateUrl) }
  var adBlock by remember(source.id, source.adBlockEnabled) { mutableStateOf(source.adBlockEnabled) }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = CarbonSurface,
    border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, if (isHighlighted) CinemaGold else HairlineBorder),
    modifier = Modifier.fillMaxWidth().testTag("source_settings_card_${source.id.stableId}"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = source.displayNameAr,
            style = MaterialTheme.typography.titleLarge,
            color = CinemaGold,
          )
          TvBadge(
            text = source.id.stableId,
            containerColor = CarbonElevated,
            contentColor = SlateSecondary,
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "حجب النطاقات الإعلانية لهذا المصدر",
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryPrimary,
          )
          Switch(
            checked = adBlock,
            onCheckedChange = { adBlock = it },
            modifier = Modifier.testTag("source_adblock_switch_${source.id.stableId}"),
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = EmeraldAccent,
                uncheckedThumbColor = SlateSecondary,
                uncheckedTrackColor = CarbonElevated,
              ),
          )
        }
      }

      OutlinedTextField(
        value = homepage,
        onValueChange = { homepage = it },
        modifier = Modifier.fillMaxWidth().testTag("source_homepage_input_${source.id.stableId}"),
        singleLine = true,
        label = { Text("رابط الصفحة الرئيسية") },
        placeholder = { Text("https://...") },
        colors = settingsTextFieldColors(),
      )

      OutlinedTextField(
        value = searchTemplate,
        onValueChange = { searchTemplate = it },
        modifier = Modifier.fillMaxWidth().testTag("source_search_template_input_${source.id.stableId}"),
        singleLine = true,
        label = { Text("قالب رابط البحث الاختياري (استخدم {query})") },
        placeholder = { Text("مثال: https://example.com/?s={query}") },
        colors = settingsTextFieldColors(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TvBadge(
          text =
            if (searchTemplate.contains("{query}")) {
              "قالب البحث مفعّل"
            } else {
              "بدون قالب بحث — سيفتح الرئيسية عند البحث"
            },
          containerColor = if (searchTemplate.contains("{query}")) EmeraldSurface else CarbonElevated,
          contentColor = if (searchTemplate.contains("{query}")) EmeraldAccent else SlateSecondary,
        )

        TvActionButton(
          label = "حفظ إعدادات ${source.displayNameAr}",
          onClick = { onSave(source.id, homepage, searchTemplate, adBlock) },
          testTag = "source_save_button_${source.id.stableId}",
          isPrimary = true,
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = "حفظ",
              tint = ObsidianBg,
              modifier = Modifier.size(18.dp),
            )
          },
        )
      }
    }
  }
}

@Composable
private fun settingsTextFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedContainerColor = CarbonElevated,
    unfocusedContainerColor = CarbonElevated,
    focusedBorderColor = CinemaGold,
    unfocusedBorderColor = HairlineBorder,
    focusedTextColor = IvoryPrimary,
    unfocusedTextColor = IvoryPrimary,
    cursorColor = CinemaGold,
    focusedLabelColor = CinemaGold,
    unfocusedLabelColor = SlateSecondary,
  )
