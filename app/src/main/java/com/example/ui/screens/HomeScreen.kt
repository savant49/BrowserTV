package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.engine.DomainMatcher
import com.example.model.SavedPage
import com.example.model.SourceConfig
import com.example.model.SourceId
import com.example.ui.BrowserUiState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvBadge
import com.example.ui.components.TvFocusCard
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGoldGlow
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.IvoryPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  uiState: BrowserUiState,
  onOpenSource: (SourceId) -> Unit,
  onOpenSearch: () -> Unit,
  onContinueClick: () -> Unit,
  onOpenContinuePicker: () -> Unit,
  onDismissContinuePicker: () -> Unit,
  onSelectSavedPage: (SavedPage) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenErrorLog: () -> Unit,
  onReturnToActivePage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val firstTileFocus = remember { FocusRequester() }
  LaunchedEffect(Unit) {
    runCatching { firstTileFocus.requestFocus() }
  }

  val scrollState = rememberScrollState()

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(CinemaGoldGlow.copy(alpha = 0.16f), ObsidianBg),
            radius = 1200f,
          )
        )
  ) {
    val isCompactWidth = maxWidth < 620.dp
    val horizontalPad = if (isCompactWidth) 16.dp else 36.dp
    val verticalPad = if (isCompactWidth) 16.dp else 28.dp

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(scrollState)
          .padding(horizontal = horizontalPad, vertical = verticalPad),
      verticalArrangement = Arrangement.spacedBy(if (isCompactWidth) 16.dp else 22.dp),
    ) {
      // Top Header Bar (wraps cleanly on mobile portrait)
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "BrowserTV",
            style = MaterialTheme.typography.displaySmall,
            color = CinemaGold,
          )
          Text(
            text = "متصفح التلفاز والهاتف • اختر مصدراً أو ابحث مباشرة",
            style = MaterialTheme.typography.bodyLarge,
            color = SlateSecondary,
          )
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (uiState.currentUrl.isNotBlank()) {
            TvActionButton(
              label = "الصفحة المفتوحة",
              onClick = onReturnToActivePage,
              testTag = "home_return_browser_button",
              isActive = true,
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = "العودة للصفحة المفتوحة",
                  tint = CinemaGold,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
          }

          TvActionButton(
            label = "بحث",
            onClick = onOpenSearch,
            testTag = "home_search_button",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "بحث",
                tint = IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )

          TvActionButton(
            label = "كمّل مشاهدة",
            onClick = onContinueClick,
            testTag = "home_continue_button",
            isPrimary = uiState.pinnedWatchPage != null,
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "كمّل مشاهدة",
                tint = if (uiState.pinnedWatchPage != null) ObsidianBg else IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )

          TvActionButton(
            label = "الإعدادات",
            onClick = onOpenSettings,
            testTag = "home_settings_button",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "الإعدادات",
                tint = IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )

          TvActionButton(
            label = "سجل الأعطال",
            onClick = onOpenErrorLog,
            testTag = "home_error_log_button",
            isActive = uiState.errorLogEventCount > 0,
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "سجل الأعطال",
                tint = if (uiState.errorLogEventCount > 0) CinemaGold else IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )
        }
      }

      // Pinned or Recent Continue Card
      val pinned = uiState.pinnedWatchPage
      val latestRecent = uiState.lastPageBySource.values.maxByOrNull { it.savedAtEpochMs }
      val highlightPage = pinned ?: latestRecent
      if (highlightPage != null) {
        ContinueHighlightBanner(
          page = highlightPage,
          isPinned = pinned != null,
          hasMultiplePages = uiState.lastPageBySource.size > 1 || (pinned != null && uiState.lastPageBySource.isNotEmpty()),
          onResume = { onSelectSavedPage(highlightPage) },
          onOpenPicker = onOpenContinuePicker,
        )
      }

      // Section Title
      Text(
        text = "المصادر المتاحة (4)",
        style = MaterialTheme.typography.titleLarge,
        color = IvoryPrimary,
      )

      // Exactly 4 Large Focusable Source Tiles: 1-col on compact phone, 2x2 on TV/tablet
      val columns = if (isCompactWidth) 1 else 2
      val rows = uiState.sources.chunked(columns)
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        rows.forEachIndexed { rowIndex, rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            rowItems.forEachIndexed { colIndex, source ->
              val lastPage = uiState.lastPageBySource[source.id]
              SourceTileCard(
                source = source,
                lastPage = lastPage,
                accentColor = sourceAccentColor(source.id),
                focusRequester = if (rowIndex == 0 && colIndex == 0) firstTileFocus else null,
                onClick = { onOpenSource(source.id) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Multi-input hint
      Text(
        text = "تلميح: اضغط زر القائمة بالريموت أو زر «القائمة» أعلى المتصفح لإظهار شريط التحكم، واستخدم اللمس أو الماوس أو أسهم الريموت بسلاسة.",
        style = MaterialTheme.typography.bodyMedium,
        color = SlateSecondary,
      )
    }

    if (uiState.showContinueSheet) {
      ContinuePickerDialog(
        pinnedWatchPage = uiState.pinnedWatchPage,
        lastPages = uiState.lastPageBySource.values.sortedByDescending { it.savedAtEpochMs },
        onSelectPage = onSelectSavedPage,
        onDismiss = onDismissContinuePicker,
      )
    }
  }
}

@Composable
private fun ContinueHighlightBanner(
  page: SavedPage,
  isPinned: Boolean,
  hasMultiplePages: Boolean,
  onResume: () -> Unit,
  onOpenPicker: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = CarbonSurface,
    border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TvBadge(
            text = if (isPinned) "صفحة مشاهدة محفوظة" else "آخر صفحة مفتوحة",
            containerColor = if (isPinned) EmeraldSurface else CarbonElevated,
            contentColor = if (isPinned) EmeraldAccent else CinemaGold,
          )
          TvBadge(
            text = page.sourceId.displayNameAr,
            containerColor = CarbonElevated,
            contentColor = IvoryPrimary,
          )
        }
        Text(
          text = page.title.ifBlank { DomainMatcher.extractHost(page.url) },
          style = MaterialTheme.typography.titleMedium,
          color = IvoryPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "يتم فتح الصفحة وموضع التمرير المحفوظ؛ موضع التشغيل الزمني للفيديو يُدار من الموقع نفسه.",
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.width(16.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TvActionButton(
          label = "متابعة الآن",
          onClick = onResume,
          testTag = "continue_resume_now_button",
          isPrimary = true,
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = "متابعة الآن",
              tint = ObsidianBg,
              modifier = Modifier.size(18.dp),
            )
          },
        )
        if (hasMultiplePages) {
          TvActionButton(
            label = "كل الصفحات",
            onClick = onOpenPicker,
            testTag = "continue_picker_button",
          )
        }
      }
    }
  }
}

@Composable
private fun SourceTileCard(
  source: SourceConfig,
  lastPage: SavedPage?,
  accentColor: Color,
  focusRequester: FocusRequester?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val host = DomainMatcher.extractHost(source.homepageUrl)
  val hasSearchTemplate =
    source.searchTemplateUrl.contains("{query}") &&
      DomainMatcher.isValidHttpOrHttpsUrl(source.searchTemplateUrl.replace("{query}", "test"))

  TvFocusCard(
    onClick = onClick,
    modifier = modifier.height(166.dp),
    testTag = "source_tile_${source.id.stableId}",
    focusRequester = focusRequester,
    contentPadding = PaddingValues(20.dp),
  ) { isFocused ->
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween,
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
          Box(
            modifier =
              Modifier
                .size(12.dp)
                .background(accentColor, RoundedCornerShape(4.dp))
          )
          Text(
            text = source.displayNameAr,
            style = MaterialTheme.typography.headlineMedium,
            color = if (isFocused) CinemaGold else IvoryPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        TvBadge(
          text = if (host.isNotEmpty()) host else "غير مهيأ",
          containerColor = CarbonElevated,
          contentColor = if (host.isNotEmpty()) SlateSecondary else CinemaGold,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (lastPage != null) {
          Text(
            text = "آخر تصفح: ${lastPage.title.ifBlank { host }}",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          Text(
            text = "فتح الصفحة الرئيسية داخل المتصفح",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TvBadge(
            text = if (source.adBlockEnabled) "حماية النطاقات مفعلة" else "الحماية متوقفة",
            containerColor = if (source.adBlockEnabled) EmeraldSurface else CarbonElevated,
            contentColor = if (source.adBlockEnabled) EmeraldAccent else SlateSecondary,
          )
          if (hasSearchTemplate) {
            TvBadge(
              text = "بحث مباشر",
              containerColor = CarbonElevated,
              contentColor = InfoCyan,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ContinuePickerDialog(
  pinnedWatchPage: SavedPage?,
  lastPages: List<SavedPage>,
  onSelectPage: (SavedPage) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = CarbonSurface,
      border = androidx.compose.foundation.BorderStroke(2.dp, CinemaGold),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "كمّل مشاهدة — الصفحات المحفوظة",
            style = MaterialTheme.typography.titleLarge,
            color = CinemaGold,
          )
          TvActionButton(
            label = "إغلاق",
            onClick = onDismiss,
            testTag = "continue_dialog_close",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "إغلاق",
                tint = IvoryPrimary,
                modifier = Modifier.size(16.dp),
              )
            },
          )
        }

        LazyColumn(
          modifier = Modifier.height(280.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (pinnedWatchPage != null) {
            item(key = "pinned_watch") {
              SavedPagePickerRow(
                page = pinnedWatchPage,
                badgeText = "محفوظة للمتابعة",
                isPinned = true,
                onClick = { onSelectPage(pinnedWatchPage) },
              )
            }
          }
          items(lastPages, key = { "last_${it.sourceId.stableId}" }) { page ->
            SavedPagePickerRow(
              page = page,
              badgeText = "آخر صفحة",
              isPinned = false,
              onClick = { onSelectPage(page) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SavedPagePickerRow(
  page: SavedPage,
  badgeText: String,
  isPinned: Boolean,
  onClick: () -> Unit,
) {
  TvFocusCard(
    onClick = onClick,
    testTag = if (isPinned) "picker_pinned_row" else "picker_last_${page.sourceId.stableId}",
    contentPadding = PaddingValues(14.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TvBadge(
            text = badgeText,
            containerColor = if (isPinned) EmeraldSurface else CarbonElevated,
            contentColor = if (isPinned) EmeraldAccent else CinemaGold,
          )
          TvBadge(
            text = page.sourceId.displayNameAr,
            containerColor = CarbonElevated,
            contentColor = IvoryPrimary,
          )
        }
        Text(
          text = page.title.ifBlank { DomainMatcher.extractHost(page.url) },
          style = MaterialTheme.typography.titleMedium,
          color = IvoryPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        imageVector = if (isPinned) Icons.Filled.Star else Icons.Filled.PlayArrow,
        contentDescription = badgeText,
        tint = if (isPinned) EmeraldAccent else CinemaGold,
      )
    }
  }
}

private fun sourceAccentColor(id: SourceId): Color =
  when (id) {
    SourceId.TOPCINEMA -> Color(0xFFF5B942)
    SourceId.WATCHSERIES -> Color(0xFF60A5FA)
    SourceId.AKWAM -> Color(0xFF34D399)
    SourceId.FASELHD -> Color(0xFFF472B6)
  }
