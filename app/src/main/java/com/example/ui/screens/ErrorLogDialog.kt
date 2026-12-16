package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.BrowserUiState
import com.example.ui.components.QrCodeGenerator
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
fun ErrorLogDialog(
  uiState: BrowserUiState,
  onUploadPaste: () -> Unit,
  onClearLog: () -> Unit,
  onCopiedFeedback: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  var showInlineQr by remember { mutableStateOf(false) }
  var qrPageIndex by remember(uiState.errorLogQrChunks) { mutableIntStateOf(0) }

  val saveTxtLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
      if (uri != null) {
        val saved =
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(uiState.errorLogText.toByteArray(Charsets.UTF_8))
            }
          }.isSuccess
        onCopiedFeedback(
          if (saved) "تم حفظ ملف السجل (.txt)" else "تعذر حفظ الملف في المسار المحدد"
        )
      }
    }

  val pasteUrl = uiState.uploadedPasteUrl
  val chunks = uiState.errorLogQrChunks.ifEmpty { listOf(uiState.errorLogQrPayload) }
  val clampedIdx = qrPageIndex.coerceIn(0, (chunks.size - 1).coerceAtLeast(0))
  val qrTarget = pasteUrl ?: if (showInlineQr) chunks.getOrNull(clampedIdx) else null
  val qrBitmap =
    remember(qrTarget) {
      qrTarget?.let { QrCodeGenerator.generateQrBitmap(it, sizePx = 420) }
    }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = CarbonSurface,
      border = BorderStroke(2.dp, CinemaGold),
      modifier = Modifier.fillMaxWidth().testTag("error_log_dialog"),
    ) {
      Column(
        modifier =
          Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
            Icon(
              imageVector = Icons.Filled.Info,
              contentDescription = "سجل الأعطال",
              tint = CinemaGold,
            )
            Text(
              text = "سجل الأعطال والتشخيص",
              style = MaterialTheme.typography.titleLarge,
              color = CinemaGold,
            )
            TvBadge(
              text = "${uiState.errorLogEventCount}",
              containerColor = CarbonElevated,
              contentColor = IvoryPrimary,
            )
          }

          TvActionButton(
            label = "إغلاق",
            onClick = onDismiss,
            testTag = "error_log_close_button",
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

        Text(
          text = "السجل يخلو من مسارات التصفح وعبارات البحث الخاصة بك؛ يمكنك نسخه، حفظه كملف .txt، مسحه عبر QR نصي دون إنترنت، أو رفعه كرابط نصي خام (Paste /raw).",
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondary,
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TvActionButton(
            label = "نسخ السجل (Copy)",
            onClick = {
              clipboardManager.setText(AnnotatedString(uiState.errorLogText))
              onCopiedFeedback("تم نسخ سجل الأعطال للحافظة")
            },
            testTag = "error_log_copy_button",
            isPrimary = true,
          )

          TvActionButton(
            label = "حفظ ملف .txt",
            onClick = { saveTxtLauncher.launch("browsertv-log.txt") },
            testTag = "error_log_save_txt_button",
          )

          TvActionButton(
            label = if (showInlineQr && pasteUrl == null) "إخفاء QR" else "QR نص التقرير",
            onClick = { showInlineQr = !showInlineQr },
            testTag = "error_log_offline_qr_button",
          )

          TvActionButton(
            label = if (uiState.isUploadingPaste) "جاري الرفع..." else "رفع Paste + QR نصي",
            onClick = onUploadPaste,
            testTag = "error_log_upload_paste_button",
            isActive = pasteUrl != null,
          )

          TvActionButton(
            label = "مسح",
            onClick = onClearLog,
            testTag = "error_log_clear_button",
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "مسح السجل",
                tint = CoralError,
                modifier = Modifier.size(16.dp),
              )
            },
          )
        }

        if (uiState.isUploadingPaste) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = CinemaGold,
              strokeWidth = 2.dp,
            )
            Text(
              text = "جاري رفع السجل كملف نصي خام...",
              style = MaterialTheme.typography.bodyMedium,
              color = CinemaGold,
            )
          }
        }

        if (!uiState.pasteUploadError.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = CoralSurface,
            border = BorderStroke(1.dp, CoralError),
          ) {
            Text(
              text = uiState.pasteUploadError,
              style = MaterialTheme.typography.bodyMedium,
              color = IvoryPrimary,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (!pasteUrl.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldSurface,
            border = BorderStroke(1.dp, EmeraldAccent),
            modifier = Modifier.fillMaxWidth().testTag("error_log_paste_url_box"),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "رابط الملف النصي الخام (Paste Raw):",
                  style = MaterialTheme.typography.labelMedium,
                  color = EmeraldAccent,
                )
                Text(
                  text = pasteUrl,
                  style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                  color = IvoryPrimary,
                )
              }
              TvActionButton(
                label = "نسخ الرابط",
                onClick = {
                  clipboardManager.setText(AnnotatedString(pasteUrl))
                  onCopiedFeedback("تم نسخ رابط Paste")
                },
                testTag = "error_log_copy_paste_url_button",
              )
            }
          }
        }

        if (qrBitmap != null) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (pasteUrl == null && chunks.size > 1) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TvActionButton(
                  label = "السابق",
                  onClick = { if (clampedIdx > 0) qrPageIndex = clampedIdx - 1 },
                  testTag = "error_log_qr_prev",
                )
                TvBadge(
                  text = "صفحة ${clampedIdx + 1} من ${chunks.size}",
                  containerColor = CarbonElevated,
                  contentColor = CinemaGold,
                )
                TvActionButton(
                  label = "التالي",
                  onClick = { if (clampedIdx < chunks.lastIndex) qrPageIndex = clampedIdx + 1 },
                  testTag = "error_log_qr_next",
                )
              }
            }

            Box(
              modifier =
                Modifier
                  .background(Color.White, RoundedCornerShape(14.dp))
                  .padding(12.dp)
                  .testTag("error_log_qr_image")
            ) {
              Image(
                bitmap = qrBitmap,
                contentDescription = "رمز QR لسجل الأعطال",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(230.dp),
              )
            }
            Text(
              text =
                if (pasteUrl != null) {
                  "امسح رمز QR بكاميرا الهاتف لفتح الملف النصي مباشرة في المتصفح ثم حفظه أو نسخه"
                } else {
                  "امسح رمز QR بكاميرا الهاتف لعرض النص ونسخه مباشرة للمفكرة دون إنترنت"
                },
              style = MaterialTheme.typography.labelMedium,
              color = SlateSecondary,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ObsidianBg,
          border = BorderStroke(1.dp, HairlineBorder),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 120.dp, max = 230.dp),
        ) {
          SelectionContainer {
            Text(
              text = uiState.errorLogText,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 12.sp,
                  lineHeight = 17.sp,
                ),
              color = IvoryPrimary,
              modifier =
                Modifier
                  .padding(12.dp)
                  .verticalScroll(rememberScrollState())
                  .testTag("error_log_text_preview"),
            )
          }
        }
      }
    }
  }
}
