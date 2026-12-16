package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.example.engine.DomainMatcher
import com.example.model.BrowserLoadError
import com.example.model.NavigationMode
import com.example.model.PendingHostApproval
import com.example.ui.BrowserUiState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvBadge
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralSurface
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserOverlayLayer(
  uiState: BrowserUiState,
  onHome: () -> Unit,
  onBackInSite: () -> Unit,
  onReload: () -> Unit,
  onSearch: () -> Unit,
  onSaveWatchPage: () -> Unit,
  onTogglePointerMode: () -> Unit,
  onOpenToolbar: () -> Unit,
  onCloseToolbar: () -> Unit,
  onDismissManualQueryBanner: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenErrorLog: () -> Unit,
  onApproveHost: () -> Unit,
  onRejectHost: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val toolbarHomeFocus = remember { FocusRequester() }
  val errorRetryFocus = remember { FocusRequester() }
  val approvalCancelFocus = remember { FocusRequester() }

  LaunchedEffect(uiState.isToolbarVisible) {
    if (uiState.isToolbarVisible) {
      runCatching { toolbarHomeFocus.requestFocus() }
    }
  }

  LaunchedEffect(uiState.loadError) {
    if (uiState.loadError != null) {
      runCatching { errorRetryFocus.requestFocus() }
    }
  }

  LaunchedEffect(uiState.pendingHostApproval) {
    if (uiState.pendingHostApproval != null) {
      runCatching { approvalCancelFocus.requestFocus() }
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // 1. Thin loading bar at very top
    if (uiState.isLoading) {
      LinearProgressIndicator(
        progress = { (uiState.loadProgress.coerceIn(5, 100)) / 100f },
        modifier =
          Modifier
            .fillMaxWidth()
            .height(3.dp)
            .align(Alignment.TopCenter),
        color = CinemaGold,
        trackColor = CarbonSurface,
      )
    }

    // 2. Manual search query banner when source lacks verified search template
    val manualQuery = uiState.manualSearchBannerQuery
    if (!manualQuery.isNullOrBlank() && !uiState.isToolbarVisible && uiState.fullscreenView == null) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CarbonSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, CinemaGold),
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .padding(top = 14.dp, start = 24.dp, end = 24.dp)
            .testTag("manual_search_banner"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = "استعلام البحث",
            tint = CinemaGold,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "كلمة البحث المحفوظة للكتابة اليدوية: «$manualQuery»",
            style = MaterialTheme.typography.bodyLarge,
            color = IvoryPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          TvActionButton(
            label = "إخفاء",
            onClick = onDismissManualQueryBanner,
            testTag = "dismiss_manual_search_banner",
          )
        }
      }
    }

    // 3. Auto-hiding top control bar toggled via Menu or Up
    AnimatedVisibility(
      visible = uiState.isToolbarVisible && uiState.fullscreenView == null,
      enter = slideInVertically { -it } + fadeIn(),
      exit = slideOutVertically { -it } + fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter),
    ) {
      Surface(
        color = ObsidianBg.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth().testTag("browser_top_bar"),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TvBadge(
                text = uiState.activeSourceId.displayNameAr,
                containerColor = CarbonElevated,
                contentColor = CinemaGold,
              )
              TvBadge(
                text = DomainMatcher.extractHost(uiState.currentUrl).ifEmpty { "—" },
                containerColor = CarbonSurface,
                contentColor = SlateSecondary,
              )
              TvBadge(
                text =
                  if (uiState.navigationMode == NavigationMode.VIRTUAL_POINTER) {
                    "وضع المؤشر"
                  } else {
                    "وضع الأزرار"
                  },
                containerColor = EmeraldSurface,
                contentColor = EmeraldAccent,
              )
            }
            Text(
              text = uiState.currentTitle.ifBlank { uiState.currentUrl },
              style = MaterialTheme.typography.bodyMedium,
              color = SlateSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(start = 12.dp).weight(1f, fill = false),
            )
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            TvActionButton(
              label = "الرئيسية",
              onClick = onHome,
              testTag = "toolbar_home_button",
              focusRequester = toolbarHomeFocus,
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Home,
                  contentDescription = "الرئيسية",
                  tint = IvoryPrimary,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
            TvActionButton(
              label = "رجوع",
              onClick = onBackInSite,
              testTag = "toolbar_back_button",
              leadingIcon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "رجوع",
                  tint = IvoryPrimary,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
            TvActionButton(
              label = "تحديث",
              onClick = onReload,
              testTag = "toolbar_reload_button",
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = "تحديث",
                  tint = IvoryPrimary,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
            TvActionButton(
              label = "بحث",
              onClick = onSearch,
              testTag = "toolbar_search_button",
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
              label = "احفظ الصفحة للمتابعة",
              onClick = onSaveWatchPage,
              testTag = "toolbar_save_page_button",
              isPrimary = true,
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Star,
                  contentDescription = "احفظ الصفحة للمتابعة",
                  tint = ObsidianBg,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
            TvActionButton(
              label =
                if (uiState.navigationMode == NavigationMode.VIRTUAL_POINTER) {
                  "مؤشر الريموت"
                } else {
                  "تنقل مباشر"
                },
              onClick = onTogglePointerMode,
              testTag = "toolbar_pointer_toggle_button",
              isActive = uiState.navigationMode == NavigationMode.VIRTUAL_POINTER,
            )
            TvActionButton(
              label = "سجل الأعطال",
              onClick = onOpenErrorLog,
              testTag = "toolbar_error_log_button",
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Info,
                  contentDescription = "سجل الأعطال",
                  tint = CinemaGold,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
            TvActionButton(
              label = "إخفاء",
              onClick = onCloseToolbar,
              testTag = "toolbar_close_button",
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "إخفاء الشريط",
                  tint = IvoryPrimary,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
          }
        }
      }
    }

    // 3b. Subtle touch & Bluetooth-mouse trigger pill when top bar is hidden
    if (
      !uiState.isToolbarVisible &&
        uiState.fullscreenView == null &&
        uiState.loadError == null &&
        uiState.pendingHostApproval == null
    ) {
      Surface(
        onClick = onOpenToolbar,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.85f)),
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(10.dp)
            .minimumInteractiveComponentSize()
            .focusProperties { canFocus = false }
            .testTag("browser_menu_pill"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Menu,
            contentDescription = "فتح شريط التحكم",
            tint = CinemaGold,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "القائمة",
            style = MaterialTheme.typography.labelMedium,
            color = IvoryPrimary,
          )
        }
      }
    }

    // 4. Virtual Pointer Overlay: ONLY visible when actively moved by D-pad remote
    AnimatedVisibility(
      visible =
        uiState.navigationMode == NavigationMode.VIRTUAL_POINTER &&
          uiState.isPointerVisible &&
          !uiState.isToolbarVisible &&
          uiState.fullscreenView == null &&
          uiState.loadError == null &&
          uiState.pendingHostApproval == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      VirtualPointerCanvas(
        normX = uiState.pointerX,
        normY = uiState.pointerY,
        modifier = Modifier.fillMaxSize().testTag("virtual_pointer_overlay"),
      )
    }

    // 5. Honest Load / TLS Error Surface
    val loadError = uiState.loadError
    if (loadError != null && uiState.fullscreenView == null) {
      BrowserErrorOverlay(
        error = loadError,
        retryFocus = errorRetryFocus,
        onRetry = onReload,
        onGoHome = onHome,
        onOpenSettings = onOpenSettings,
      )
    }

    // 6. Fullscreen HTML5 Player CustomView Host
    val fsView = uiState.fullscreenView
    if (fsView != null) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("fullscreen_video_container")
      ) {
        AndroidView(
          factory = { fsView },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    // 7. Explicit HTTPS External Host Approval Dialog
    val pending = uiState.pendingHostApproval
    if (pending != null) {
      PendingHostApprovalDialog(
        pending = pending,
        cancelFocus = approvalCancelFocus,
        onApprove = onApproveHost,
        onReject = onRejectHost,
      )
    }
  }
}

@Composable
private fun VirtualPointerCanvas(
  normX: Float,
  normY: Float,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val cx = (normX.coerceIn(0.02f, 0.98f)) * size.width
    val cy = (normY.coerceIn(0.02f, 0.98f)) * size.height

    // Outer dark contrast halo
    drawCircle(
      color = Color.Black.copy(alpha = 0.65f),
      radius = 15.dp.toPx(),
      center = Offset(cx, cy),
      style = Stroke(width = 4.dp.toPx()),
    )
    // Gold TV pointer ring
    drawCircle(
      color = CinemaGold,
      radius = 12.dp.toPx(),
      center = Offset(cx, cy),
      style = Stroke(width = 3.dp.toPx()),
    )
    // Crisp pointer tip arrow inside/at center
    val arrow =
      Path().apply {
        moveTo(cx, cy)
        lineTo(cx + 12.dp.toPx(), cy + 6.dp.toPx())
        lineTo(cx + 5.dp.toPx(), cy + 8.dp.toPx())
        lineTo(cx + 3.dp.toPx(), cy + 14.dp.toPx())
        close()
      }
    drawPath(path = arrow, color = IvoryPrimary, style = Fill)
    drawPath(path = arrow, color = ObsidianBg, style = Stroke(width = 1.dp.toPx()))
  }
}

@Composable
private fun BrowserErrorOverlay(
  error: BrowserLoadError,
  retryFocus: FocusRequester,
  onRetry: () -> Unit,
  onGoHome: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(ObsidianBg.copy(alpha = 0.94f))
        .padding(36.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = CarbonSurface,
      border = BorderStroke(2.dp, CoralError),
      modifier = Modifier.fillMaxWidth(0.76f).testTag("browser_error_panel"),
    ) {
      Column(
        modifier = Modifier.padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = if (error.isSslError) Icons.Filled.Lock else Icons.Filled.Warning,
            contentDescription = "خطأ في التحميل",
            tint = CoralError,
            modifier = Modifier.size(28.dp),
          )
          Text(
            text =
              if (error.isSslError) {
                "تعذر التحقق من أمان الاتصال (TLS/SSL)"
              } else {
                "تعذر تحميل الصفحة على محرك WebView الحالي"
              },
            style = MaterialTheme.typography.headlineMedium,
            color = IvoryPrimary,
          )
        }

        TvBadge(
          text = "${error.sourceId.displayNameAr} • ${DomainMatcher.extractHost(error.url).ifEmpty { error.url }}",
          containerColor = CoralSurface,
          contentColor = CoralError,
        )

        Text(
          text =
            "التفاصيل التقنية: كود ${error.errorCode}" +
              if (error.description.isNotBlank()) " — ${error.description}" else "",
          style = MaterialTheme.typography.bodyLarge,
          color = SlateSecondary,
        )

        Text(
          text =
            if (error.isSslError) {
              "لا يتجاوز المتصفح أخطاء الشهادات الأمنية لحماية الجهاز. تأكد من ضبط التاريخ والوقت على الجهاز أو من الرابط في الإعدادات."
            } else {
              "إذا كان الموقع يتطلب محرك متصفح أحدث من WebView المثبت على Android 7.1.2 (مثل بعض صفحات فاصل HD)، سيبقى المصدر متاحاً دون تزييف أو تجاوز."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondary,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          TvActionButton(
            label = "إعادة المحاولة",
            onClick = onRetry,
            testTag = "error_retry_button",
            focusRequester = retryFocus,
            isPrimary = true,
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "إعادة المحاولة",
                tint = ObsidianBg,
                modifier = Modifier.size(18.dp),
              )
            },
          )
          TvActionButton(
            label = "الرئيسية",
            onClick = onGoHome,
            testTag = "error_home_button",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = "الرئيسية",
                tint = IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )
          TvActionButton(
            label = "الإعدادات والتشخيص",
            onClick = onOpenSettings,
            testTag = "error_settings_button",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "الإعدادات والتشخيص",
                tint = IvoryPrimary,
                modifier = Modifier.size(18.dp),
              )
            },
          )
        }
      }
    }
  }
}

@Composable
private fun PendingHostApprovalDialog(
  pending: PendingHostApproval,
  cancelFocus: FocusRequester,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  Dialog(onDismissRequest = onReject) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = CarbonSurface,
      border = BorderStroke(2.dp, CinemaGold),
      modifier = Modifier.fillMaxWidth().testTag("host_approval_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "تحويل خارج نطاق المصدر",
          style = MaterialTheme.typography.titleLarge,
          color = CinemaGold,
        )
        Text(
          text = "تحاول الصفحة الانتقال إلى مضيف HTTPS خارجي. هل تريد السماح صراحةً لهذا المضيف؟",
          style = MaterialTheme.typography.bodyLarge,
          color = IvoryPrimary,
        )
        TvBadge(
          text = pending.host,
          containerColor = CarbonElevated,
          contentColor = CinemaGold,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TvActionButton(
            label = "إلغاء والبقاء هنا",
            onClick = onReject,
            testTag = "host_approval_reject_button",
            focusRequester = cancelFocus,
          )
          TvActionButton(
            label = "السماح لهذا المضيف",
            onClick = onApprove,
            testTag = "host_approval_approve_button",
            isPrimary = true,
          )
        }
      }
    }
  }
}
