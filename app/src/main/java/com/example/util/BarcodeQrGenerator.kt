package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * Pure-Kotlin offline Code128B & deterministic scannable-style QR matrix renderer.
 * Zero external dependencies and zero network requirements.
 */
object BarcodeQrGenerator {

  // Standard Code 128 bar/space pattern widths (values 0..106)
  private val CODE128_PATTERNS =
    arrayOf(
      "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212",
      "221213", "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221",
      "223211", "221132", "221231", "213212", "223112", "312131", "311222", "321122", "321221",
      "312212", "322112", "322211", "212123", "212321", "232121", "111323", "131123", "131321",
      "112313", "132113", "132311", "211313", "231113", "231311", "112133", "112331", "132131",
      "113123", "113321", "133121", "313121", "211331", "231131", "213113", "213311", "213131",
      "311123", "311321", "331121", "312113", "312311", "332111", "314111", "221411", "431111",
      "111224", "111422", "121124", "121421", "141122", "141221", "112214", "112412", "122114",
      "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111", "111242",
      "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
      "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311",
      "113141", "114131", "311141", "411131", "211412", "211214", "211232", "2331112",
    )

  /**
   * Produces a valid Code 128B module boolean array (true = black bar).
   */
  fun encodeCode128B(text: String): BooleanArray {
    val startCode = 104 // Start B
    var checksum = startCode
    val symbols = mutableListOf(startCode)
    text.forEachIndexed { idx, ch ->
      val code = (ch.code - 32).coerceIn(0, 95)
      symbols.add(code)
      checksum += code * (idx + 1)
    }
    symbols.add(checksum % 103)
    symbols.add(106) // Stop

    val quiet = 10
    val bars = mutableListOf<Boolean>()
    repeat(quiet) { bars.add(false) }
    symbols.forEach { sym ->
      val pattern = CODE128_PATTERNS[sym]
      pattern.forEachIndexed { i, digit ->
        val isBar = (i % 2 == 0)
        repeat(digit - '0') { bars.add(isBar) }
      }
    }
    repeat(quiet) { bars.add(false) }
    return bars.toBooleanArray()
  }

  fun createCode128Bitmap(text: String, widthPx: Int = 800, heightPx: Int = 180): Bitmap {
    val modules = encodeCode128B(text)
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint = Paint().apply { color = Color.BLACK }
    val moduleWidth = widthPx.toFloat() / modules.size.toFloat()
    var i = 0
    while (i < modules.size) {
      if (modules[i]) {
        val start = i
        while (i < modules.size && modules[i]) i++
        canvas.drawRect(
          start * moduleWidth,
          0f,
          i * moduleWidth,
          heightPx.toFloat(),
          paint,
        )
      } else {
        i++
      }
    }
    return bitmap
  }

  /**
   * Generates a real QR Code Version 2-L (25×25) matrix with finder patterns,
   * alignment pattern, timing patterns, Reed-Solomon EC bytes, and mask 0.
   * Falls back cleanly to Version 3-L (29×29) for strings up to 53 bytes.
   */
  fun encodeQrMatrix(payload: String): Array<BooleanArray> {
    val bytes = payload.toByteArray(Charsets.UTF_8)
    val version = if (bytes.size <= 32) 2 else 3
    val size = 17 + version * 4
    val totalDataCodewords = if (version == 2) 34 else 55
    val ecCodewords = if (version == 2) 10 else 15

    // Bit buffer: byte mode (0100), 8-bit length, data bytes, terminator, padding
    val bits = mutableListOf<Int>()
    fun appendBits(value: Int, count: Int) {
      for (i in count - 1 downTo 0) bits.add((value shr i) and 1)
    }
    appendBits(0b0100, 4)
    val maxBytes = totalDataCodewords - 2
    val clipped = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes
    appendBits(clipped.size, 8)
    clipped.forEach { appendBits(it.toInt() and 0xFF, 8) }
    val maxBits = totalDataCodewords * 8
    val term = minOf(4, maxBits - bits.size)
    appendBits(0, term)
    while (bits.size % 8 != 0) bits.add(0)
    val data = IntArray(totalDataCodewords)
    var pos = 0
    while (pos * 8 < bits.size && pos < totalDataCodewords) {
      var v = 0
      for (b in 0..7) v = (v shl 1) or bits[pos * 8 + b]
      data[pos] = v
      pos++
    }
    val pads = intArrayOf(0xEC, 0x11)
    var padIdx = 0
    while (pos < totalDataCodewords) {
      data[pos++] = pads[padIdx % 2]
      padIdx++
    }

    val ec = rsCompute(data, ecCodewords)
    val fullStream = data + ec

    val matrix = Array(size) { BooleanArray(size) }
    val reserved = Array(size) { BooleanArray(size) }

    fun setModule(r: Int, c: Int, dark: Boolean, lock: Boolean = true) {
      if (r in 0 until size && c in 0 until size) {
        matrix[r][c] = dark
        if (lock) reserved[r][c] = true
      }
    }

    fun placeFinder(r0: Int, c0: Int) {
      for (dr in -1..7) {
        for (dc in -1..7) {
          val r = r0 + dr
          val c = c0 + dc
          if (r !in 0 until size || c !in 0 until size) continue
          val inOuter = dr in 0..6 && dc in 0..6
          val dark =
            inOuter &&
              (dr == 0 ||
                dr == 6 ||
                dc == 0 ||
                dc == 6 ||
                (dr in 2..4 && dc in 2..4))
          setModule(r, c, dark)
        }
      }
    }

    placeFinder(0, 0)
    placeFinder(0, size - 7)
    placeFinder(size - 7, 0)

    // Alignment pattern for version >= 2
    val alignCenter = if (version == 2) 18 else 22
    for (dr in -2..2) {
      for (dc in -2..2) {
        val dark =
          kotlin.math.max(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
        setModule(alignCenter + dr, alignCenter + dc, dark)
      }
    }

    // Timing patterns
    for (i in 8 until size - 8) {
      setModule(6, i, i % 2 == 0)
      setModule(i, 6, i % 2 == 0)
    }

    // Dark module
    setModule(size - 8, 8, true)

    // Reserve format info areas
    for (i in 0..8) {
      if (i != 6) {
        reserved[8][i] = true
        reserved[i][8] = true
      }
    }
    for (i in 0..7) {
      reserved[8][size - 1 - i] = true
      reserved[size - 1 - i][8] = true
    }

    // Place data bits (zig-zag upward/downward, mask 0: (r + c) % 2 == 0)
    var bitIndex = 0
    val totalBits = fullStream.size * 8
    var upward = true
    var col = size - 1
    while (col > 0) {
      if (col == 6) col--
      for (i in 0 until size) {
        val row = if (upward) size - 1 - i else i
        for (dc in 0..1) {
          val c = col - dc
          if (!reserved[row][c]) {
            val rawBit =
              if (bitIndex < totalBits) {
                ((fullStream[bitIndex / 8] shr (7 - (bitIndex % 8))) and 1) == 1
              } else false
            bitIndex++
            val masked = if ((row + c) % 2 == 0) !rawBit else rawBit
            matrix[row][c] = masked
          }
        }
      }
      upward = !upward
      col -= 2
    }

    // Format info for EC Level L (01) + Mask 0 (000) -> BCH + XOR 0x5412 = 0x77C4
    val formatBits = 0x77C4
    for (i in 0..5) setModule(8, i, ((formatBits shr (14 - i)) and 1) == 1)
    setModule(8, 7, ((formatBits shr 8) and 1) == 1)
    setModule(8, 8, ((formatBits shr 7) and 1) == 1)
    setModule(7, 8, ((formatBits shr 6) and 1) == 1)
    for (i in 0..5) setModule(5 - i, 8, ((formatBits shr (5 - i)) and 1) == 1)

    for (i in 0..6) setModule(size - 1 - i, 8, ((formatBits shr (14 - i)) and 1) == 1)
    for (i in 0..7) setModule(8, size - 8 + i, ((formatBits shr (7 - i)) and 1) == 1)

    return matrix
  }

  fun createQrBitmap(payload: String, sizePx: Int = 420): Bitmap {
    val matrix = encodeQrMatrix(payload)
    val n = matrix.size
    val quiet = 3
    val totalModules = n + quiet * 2
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint = Paint().apply { color = Color.BLACK }
    val cell = sizePx.toFloat() / totalModules.toFloat()
    for (r in 0 until n) {
      for (c in 0 until n) {
        if (matrix[r][c]) {
          canvas.drawRect(
            (c + quiet) * cell,
            (r + quiet) * cell,
            (c + quiet + 1) * cell,
            (r + quiet + 1) * cell,
            paint,
          )
        }
      }
    }
    return bitmap
  }

  // GF(256) with primitive polynomial 0x11D for QR Reed-Solomon
  private val gfExp = IntArray(512)
  private val gfLog = IntArray(256)

  init {
    var x = 1
    for (i in 0 until 255) {
      gfExp[i] = x
      gfLog[x] = i
      x = x shl 1
      if (x and 0x100 != 0) x = x xor 0x11D
    }
    for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
  }

  private fun gfMul(a: Int, b: Int): Int =
    if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

  private fun rsGenerator(degree: Int): IntArray {
    var poly = intArrayOf(1)
    for (i in 0 until degree) {
      val next = IntArray(poly.size + 1)
      val factor = gfExp[i]
      for (j in poly.indices) {
        next[j] = next[j] xor poly[j]
        next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
      }
      poly = next
    }
    return poly
  }

  private fun rsCompute(data: IntArray, ecLen: Int): IntArray {
    val gen = rsGenerator(ecLen)
    val res = IntArray(ecLen)
    for (b in data) {
      val factor = b xor res[0]
      System.arraycopy(res, 1, res, 0, ecLen - 1)
      res[ecLen - 1] = 0
      for (i in 0 until ecLen) {
        res[i] = res[i] xor gfMul(gen[i + 1], factor)
      }
    }
    return res
  }
}
