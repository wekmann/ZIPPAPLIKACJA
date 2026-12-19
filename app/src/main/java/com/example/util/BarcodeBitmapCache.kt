package com.example.util

import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-bounded cache + background thread renderer so Code128 & QR bitmaps
 * never block the Compose UI thread during scrolling or tab switches.
 */
object BarcodeBitmapCache {
  private val barcodeCache = LruCache<String, ImageBitmap>(48)
  private val qrCache = LruCache<String, ImageBitmap>(48)

  suspend fun getCode128(tracking: String, widthPx: Int = 520, heightPx: Int = 110): ImageBitmap {
    val key = "$tracking:$widthPx:$heightPx"
    barcodeCache.get(key)?.let { return it }
    return withContext(Dispatchers.Default) {
      barcodeCache.get(key)
        ?: BarcodeQrGenerator.createCode128Bitmap(tracking, widthPx, heightPx)
          .asImageBitmap()
          .also { barcodeCache.put(key, it) }
    }
  }

  suspend fun getQr(payload: String, sizePx: Int = 280): ImageBitmap {
    val key = "$payload:$sizePx"
    qrCache.get(key)?.let { return it }
    return withContext(Dispatchers.Default) {
      qrCache.get(key)
        ?: BarcodeQrGenerator.createQrBitmap(payload, sizePx)
          .asImageBitmap()
          .also { qrCache.put(key, it) }
    }
  }
}
