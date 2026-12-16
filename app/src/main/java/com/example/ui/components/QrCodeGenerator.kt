package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeGenerator {

  fun generateQrBitmap(content: String, sizePx: Int = 360): ImageBitmap? {
    val safeContent = content.trim()
    if (safeContent.isEmpty() || sizePx <= 0) return null
    return try {
      val hints =
        mapOf(
          EncodeHintType.CHARACTER_SET to "UTF-8",
          EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
          EncodeHintType.MARGIN to 2,
        )
      val matrix = QRCodeWriter().encode(safeContent, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
      val width = matrix.width
      val height = matrix.height
      val pixels = IntArray(width * height)
      for (y in 0 until height) {
        val rowOffset = y * width
        for (x in 0 until width) {
          pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
        }
      }
      val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      bmp.setPixels(pixels, 0, width, 0, 0, width, height)
      bmp.asImageBitmap()
    } catch (_: Exception) {
      null
    }
  }
}
