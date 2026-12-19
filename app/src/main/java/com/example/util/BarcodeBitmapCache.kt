package com.example.util

import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-bounded byte-size LruCache + background renderer so Code128 & QR bitmaps
 * never spike RAM or block the Compose UI thread during scrolling or tab switches.
 */
object BarcodeBitmapCache {
  private const val MAX_CACHE_KB = 2 * 1024 // 2 MB cap per cache (4 MB total max)

  private val barcodeCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
    override fun sizeOf(key: String, value: ImageBitmap): Int =
      ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
  }

  private val qrCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
    override fun sizeOf(key: String, value: ImageBitmap): Int =
      ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
  }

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

  fun trim() {
    barcodeCache.evictAll()
    qrCache.evictAll()
  }
}
