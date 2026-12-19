package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.ParcelSize
import java.io.File
import java.io.FileOutputStream

object PdfLabelGenerator {
  // 1 mm = 72 / 25.4 pt
  private const val MM_TO_PT = 72f / 25.4f

  fun generateLabelPdf(
    context: Context,
    shipment: ShipmentEntity,
    monoLogo: Boolean = false,
  ): File {
    val doc = PdfDocument()
    // A4 portrait: 210 × 297 mm -> 595 × 842 pt
    val pageW = (210f * MM_TO_PT).toInt()
    val pageH = (297f * MM_TO_PT).toInt()
    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
    val page = doc.startPage(pageInfo)
    val c = page.canvas

    c.drawColor(Color.WHITE)

    val spaceFont =
      ResourcesCompat.getFont(context, R.font.space_grotesk) ?: Typeface.SANS_SERIF
    val barlowFont =
      ResourcesCompat.getFont(context, R.font.barlow_condensed) ?: Typeface.SANS_SERIF
    val monoFont =
      ResourcesCompat.getFont(context, R.font.roboto_mono) ?: Typeface.MONOSPACE

    val marginPt = 12f * MM_TO_PT
    val labelW = 100f * MM_TO_PT
    val labelH = 150f * MM_TO_PT
    val labelLeft = marginPt
    val labelTop = marginPt + 8f * MM_TO_PT

    val captionPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4A5565")
        textSize = 7.5f
        typeface = monoFont
      }
    c.drawText(
      "ETYKIETA ZIPP 100×150 mm  |  A4 DO DRUKU",
      labelLeft,
      labelTop - 4f * MM_TO_PT,
      captionPaint,
    )

    // Dashed cut guide around label
    val cutPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#888888")
        style = Paint.Style.STROKE
        strokeWidth = 0.6f
        pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
      }
    c.drawRect(
      labelLeft - 1.5f * MM_TO_PT,
      labelTop - 1.5f * MM_TO_PT,
      labelLeft + labelW + 1.5f * MM_TO_PT,
      labelTop + labelH + 1.5f * MM_TO_PT,
      cutPaint,
    )

    drawLabel(c, labelLeft, labelTop, labelW, labelH, shipment, spaceFont, barlowFont, monoFont, monoLogo)

    doc.finishPage(page)

    val outDir = File(context.cacheDir, "labels").apply { mkdirs() }
    val outFile = File(outDir, "zipp_etykieta_${shipment.trackingNumber}.pdf")
    FileOutputStream(outFile).use { doc.writeTo(it) }
    doc.close()
    return outFile
  }

  private fun makeTextPaint(
    font: Typeface,
    sizePt: Float,
    colorInt: Int = Color.BLACK,
    bold: Boolean = false,
  ): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = colorInt
      textSize = sizePt
      typeface = font
      isFakeBoldText = bold
    }

  private fun drawFittedSingleLine(
    c: android.graphics.Canvas,
    rawText: String,
    left: Float,
    baselineY: Float,
    maxWidth: Float,
    basePaint: TextPaint,
    minSizePt: Float = 6.2f,
    align: Paint.Align = Paint.Align.LEFT,
  ) {
    if (maxWidth <= 2f || rawText.isBlank()) return
    val paint = TextPaint(basePaint).apply { textAlign = Paint.Align.LEFT }
    while (paint.textSize > minSizePt && paint.measureText(rawText) > maxWidth) {
      paint.textSize = (paint.textSize - 0.5f).coerceAtLeast(minSizePt)
    }
    val clipped = TextUtils.ellipsize(rawText, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    val w = paint.measureText(clipped)
    val drawX =
      when (align) {
        Paint.Align.CENTER -> left + (maxWidth - w) / 2f
        Paint.Align.RIGHT -> left + maxWidth - w
        Paint.Align.LEFT -> left
      }
    c.drawText(clipped, drawX, baselineY, paint)
  }

  private fun drawWrappedLayout(
    c: android.graphics.Canvas,
    rawText: String,
    x: Float,
    y: Float,
    maxWidth: Float,
    maxHeight: Float,
    basePaint: TextPaint,
    maxLines: Int,
    minSizePt: Float = 6.5f,
  ): Float {
    if (maxWidth <= 4f || maxHeight <= 4f || rawText.isBlank()) return 0f
    val paint = TextPaint(basePaint)
    val clean = rawText.trim().replace("\n", " ")
    var layout: StaticLayout
    while (true) {
      layout =
        StaticLayout.Builder.obtain(clean, 0, clean.length, paint, maxWidth.toInt().coerceAtLeast(1))
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setLineSpacing(0f, 1.04f)
          .setIncludePad(false)
          .setMaxLines(maxLines)
          .setEllipsize(TextUtils.TruncateAt.END)
          .build()
      if (layout.height <= maxHeight || paint.textSize <= minSizePt) break
      paint.textSize = (paint.textSize - 0.5f).coerceAtLeast(minSizePt)
    }
    c.save()
    c.clipRect(x, y, x + maxWidth, y + maxHeight)
    c.translate(x, y)
    layout.draw(c)
    c.restore()
    return layout.height.toFloat().coerceAtMost(maxHeight)
  }

  private fun drawLabel(
    c: android.graphics.Canvas,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    s: ShipmentEntity,
    spaceFont: Typeface,
    barlowFont: Typeface,
    monoFont: Typeface,
    monoLogo: Boolean,
  ) {
    val pad = 2.5f * MM_TO_PT
    val lx = x + pad
    val ly = y + pad
    val lw = w - pad * 2
    val lh = h - pad * 2

    val stroke =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 0.55f * MM_TO_PT
      }
    val thinLine =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 0.35f * MM_TO_PT
      }
    val fillBlack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    val fillWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    // Outer white box & border
    c.drawRect(x, y, x + w, y + h, fillWhite)
    c.drawRect(lx, ly, lx + lw, ly + lh, stroke)

    val method = runCatching { DeliveryMethod.valueOf(s.deliveryMethod) }.getOrNull()
      ?: DeliveryMethod.COURIER_STANDARD
    val size = runCatching { ParcelSize.valueOf(s.parcelSize) }.getOrNull() ?: ParcelSize.A

    // Balanced row heights with generous breathing room
    val r1H = 21f * MM_TO_PT
    val r2H = 13f * MM_TO_PT
    val r3bH = 13f * MM_TO_PT
    val r4H = 41f * MM_TO_PT
    val r5H = 15f * MM_TO_PT
    val r3H = lh - (r1H + r2H + r3bH + r4H + r5H)

    val cellPad = 3.5f
    var cy = ly

    val labelSmall = makeTextPaint(barlowFont, 6.2f, Color.parseColor("#344054"), bold = true)
    val bigBold = makeTextPaint(barlowFont, 17.5f, Color.BLACK, bold = true)

    // --- Row 1: Rejon | Zipp Logo + service chip | Destynacja ---
    val c1W = lw * 0.24f
    val c3W = lw * 0.30f
    val c2W = lw - c1W - c3W
    c.drawLine(lx, cy + r1H, lx + lw, cy + r1H, stroke)
    c.drawLine(lx + c1W, cy, lx + c1W, cy + r1H, thinLine)
    c.drawLine(lx + c1W + c2W, cy, lx + c1W + c2W, cy + r1H, thinLine)

    // Col 1: REJON
    c.save()
    c.clipRect(lx, cy, lx + c1W, cy + r1H)
    c.drawText("REJON", lx + cellPad, cy + 9f, labelSmall)
    drawFittedSingleLine(
      c = c,
      rawText = s.regionCode.ifBlank { "R00" },
      left = lx + cellPad,
      baselineY = cy + 31f,
      maxWidth = c1W - cellPad * 2,
      basePaint = bigBold,
      minSizePt = 10f,
    )
    c.restore()

    // Col 2: Centered Zipp logo + service chip
    c.save()
    c.clipRect(lx + c1W, cy, lx + c1W + c2W, cy + r1H)
    val logoSize = 17f
    val wordPaint = makeTextPaint(spaceFont, 17f, Color.BLACK, bold = true).apply {
      letterSpacing = -0.04f
    }
    val wordW = wordPaint.measureText("Zipp")
    val totalLogoW = logoSize + 5f + wordW
    val logoX = lx + c1W + (c2W - totalLogoW) / 2f
    val logoY = cy + 6f
    val logoBg =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (monoLogo) Color.parseColor("#111111") else Color.parseColor("#FF5B1F")
      }
    c.drawRoundRect(RectF(logoX, logoY, logoX + logoSize, logoY + logoSize), 4.2f, 4.2f, logoBg)
    val zPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.0f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }
    val zPath =
      android.graphics.Path().apply {
        moveTo(logoX + logoSize * 0.29f, logoY + logoSize * 0.32f)
        lineTo(logoX + logoSize * 0.71f, logoY + logoSize * 0.32f)
        lineTo(logoX + logoSize * 0.29f, logoY + logoSize * 0.68f)
        lineTo(logoX + logoSize * 0.71f, logoY + logoSize * 0.68f)
      }
    c.drawPath(zPath, zPaint)
    val tickPaint = Paint(zPaint).apply { strokeWidth = 1.2f }
    c.drawLine(logoX + 2.2f, logoY + logoSize * 0.32f, logoX + 3.2f, logoY + logoSize * 0.32f, tickPaint)
    c.drawLine(logoX + 2.2f, logoY + logoSize * 0.68f, logoX + 3.2f, logoY + logoSize * 0.68f, tickPaint)
    c.drawText("Zipp", logoX + logoSize + 5f, logoY + logoSize - 3f, wordPaint)

    val chipRect = RectF(lx + c1W + 10f, cy + 31f, lx + c1W + c2W - 10f, cy + 46f)
    if (method.isExpress) {
      c.drawRoundRect(chipRect, 2.5f, 2.5f, fillBlack)
    } else {
      c.drawRoundRect(chipRect, 2.5f, 2.5f, thinLine)
    }
    val chipPaint = makeTextPaint(
      barlowFont,
      7.8f,
      if (method.isExpress) Color.WHITE else Color.BLACK,
      bold = true,
    )
    drawFittedSingleLine(
      c = c,
      rawText = method.chipPl.uppercase(),
      left = chipRect.left + 3f,
      baselineY = chipRect.centerY() + 2.7f,
      maxWidth = chipRect.width() - 6f,
      basePaint = chipPaint,
      minSizePt = 5.5f,
      align = Paint.Align.CENTER,
    )
    c.restore()

    // Col 3: DESTYNACJA
    c.save()
    c.clipRect(lx + c1W + c2W, cy, lx + lw, cy + r1H)
    c.drawText("DESTYNACJA", lx + c1W + c2W + cellPad, cy + 9f, labelSmall)
    drawFittedSingleLine(
      c = c,
      rawText = s.destinationCode.ifBlank { "PL" },
      left = lx + c1W + c2W + cellPad,
      baselineY = cy + 31f,
      maxWidth = c3W - cellPad * 2,
      basePaint = makeTextPaint(barlowFont, 16f, Color.BLACK, bold = true),
      minSizePt = 9f,
    )
    c.restore()
    cy += r1H

    // --- Row 2: Pobranie | Gabaryt | Waga ---
    val r2c1 = lw * 0.42f
    val r2c2 = lw * 0.28f
    val r2c3 = lw - r2c1 - r2c2
    c.drawLine(lx, cy + r2H, lx + lw, cy + r2H, stroke)
    c.drawLine(lx + r2c1, cy, lx + r2c1, cy + r2H, thinLine)
    c.drawLine(lx + r2c1 + r2c2, cy, lx + r2c1 + r2c2, cy + r2H, thinLine)

    val valBold = makeTextPaint(barlowFont, 11.5f, Color.BLACK, bold = true)

    c.save()
    c.clipRect(lx, cy, lx + r2c1, cy + r2H)
    c.drawText("POBRANIE", lx + cellPad, cy + 9f, labelSmall)
    val codText = if (s.codAmountPln > 0.0) ZippFormatters.formatPln(s.codAmountPln) else "brak"
    drawFittedSingleLine(
      c = c,
      rawText = codText,
      left = lx + cellPad,
      baselineY = cy + 25f,
      maxWidth = r2c1 - cellPad * 2,
      basePaint = valBold,
      minSizePt = 7.5f,
    )
    c.restore()

    c.save()
    c.clipRect(lx + r2c1, cy, lx + r2c1 + r2c2, cy + r2H)
    c.drawText("GAB.", lx + r2c1 + cellPad, cy + 9f, labelSmall)
    val boxSide = (r2H - 8f).coerceAtMost(22f)
    val gabBox = RectF(
      lx + r2c1 + r2c2 - cellPad - boxSide,
      cy + (r2H - boxSide) / 2f,
      lx + r2c1 + r2c2 - cellPad,
      cy + (r2H + boxSide) / 2f,
    )
    c.drawRect(gabBox, fillBlack)
    val gabTxt = makeTextPaint(barlowFont, 13f, Color.WHITE, bold = true)
    drawFittedSingleLine(
      c = c,
      rawText = size.code,
      left = gabBox.left + 1f,
      baselineY = gabBox.centerY() + 4.5f,
      maxWidth = gabBox.width() - 2f,
      basePaint = gabTxt,
      align = Paint.Align.CENTER,
    )
    c.restore()

    c.save()
    c.clipRect(lx + r2c1 + r2c2, cy, lx + lw, cy + r2H)
    c.drawText("WAGA", lx + r2c1 + r2c2 + cellPad, cy + 9f, labelSmall)
    drawFittedSingleLine(
      c = c,
      rawText = ZippFormatters.formatKg(s.weightKg),
      left = lx + r2c1 + r2c2 + cellPad,
      baselineY = cy + 25f,
      maxWidth = r2c3 - cellPad * 2,
      basePaint = valBold,
      minSizePt = 8f,
    )
    c.restore()
    cy += r2H

    // --- Row 3: Odbiorca (dynamic non-overlapping layout) ---
    c.drawLine(lx, cy + r3H, lx + lw, cy + r3H, stroke)
    c.save()
    c.clipRect(lx, cy, lx + lw, cy + r3H)
    c.drawText("ODBIORCA", lx + cellPad, cy + 10f, labelSmall)

    var badgeReserve = 0f
    if (s.fragile) {
      val badgeW = 46f
      badgeReserve = badgeW + 6f
      val badgeRect = RectF(lx + lw - cellPad - badgeW, cy + 4f, lx + lw - cellPad, cy + 19f)
      c.drawRect(badgeRect, fillBlack)
      drawFittedSingleLine(
        c = c,
        rawText = "KRUCHE",
        left = badgeRect.left + 2f,
        baselineY = badgeRect.centerY() + 3f,
        maxWidth = badgeRect.width() - 4f,
        basePaint = makeTextPaint(barlowFont, 8.2f, Color.WHITE, bold = true),
        align = Paint.Align.CENTER,
      )
    }

    val namePaint = makeTextPaint(spaceFont, 15.5f, Color.BLACK, bold = true)
    val streetPaint = makeTextPaint(spaceFont, 11.5f, Color.BLACK, bold = false)
    val cityPaint = makeTextPaint(spaceFont, 14.5f, Color.BLACK, bold = true)
    val telPaint = makeTextPaint(spaceFont, 9.2f, Color.parseColor("#344054"), bold = false)

    val boxBottom = cy + r3H - 4f
    var textY = cy + 15f
    val fullTextW = lw - cellPad * 2

    val nameH = drawWrappedLayout(
      c = c,
      rawText = s.recipientName,
      x = lx + cellPad,
      y = textY,
      maxWidth = (fullTextW - badgeReserve).coerceAtLeast(40f),
      maxHeight = (boxBottom - textY).coerceAtMost(38f),
      basePaint = namePaint,
      maxLines = 2,
      minSizePt = 10f,
    )
    textY += nameH + 4f

    val streetH = drawWrappedLayout(
      c = c,
      rawText = s.recipientStreet,
      x = lx + cellPad,
      y = textY,
      maxWidth = fullTextW,
      maxHeight = (boxBottom - textY).coerceAtMost(28f),
      basePaint = streetPaint,
      maxLines = 2,
      minSizePt = 8.5f,
    )
    textY += streetH + 4f

    val cityH = drawWrappedLayout(
      c = c,
      rawText = "${s.recipientZip} ${s.recipientCity}".trim(),
      x = lx + cellPad,
      y = textY,
      maxWidth = fullTextW,
      maxHeight = (boxBottom - textY).coerceAtMost(34f),
      basePaint = cityPaint,
      maxLines = 2,
      minSizePt = 9.5f,
    )
    textY += cityH + 5f

    if (textY + 11f <= boxBottom) {
      val tel = if (s.maskRecipientPhone) ZippFormatters.maskPhone(s.recipientPhone) else s.recipientPhone
      drawFittedSingleLine(
        c = c,
        rawText = "tel. $tel",
        left = lx + cellPad,
        baselineY = textY + 9f,
        maxWidth = fullTextW,
        basePaint = telPaint,
      )
    }
    c.restore()
    cy += r3H

    // --- Row 3b: Nadawca (2-line wrapped, clipped) ---
    c.drawLine(lx, cy + r3bH, lx + lw, cy + r3bH, stroke)
    c.save()
    c.clipRect(lx, cy, lx + lw, cy + r3bH)
    c.drawText("NADAWCA", lx + cellPad, cy + 9f, labelSmall)
    val senderPaint = makeTextPaint(spaceFont, 7.6f, Color.BLACK, bold = false)
    val senderSummary =
      listOf(
        s.senderName.trim(),
        listOf(s.senderStreet.trim(), "${s.senderZip} ${s.senderCity}".trim())
          .filter { it.isNotBlank() }
          .joinToString(", "),
      ).filter { it.isNotBlank() }.joinToString(" · ")
    drawWrappedLayout(
      c = c,
      rawText = senderSummary,
      x = lx + cellPad,
      y = cy + 12.5f,
      maxWidth = lw - cellPad * 2,
      maxHeight = r3bH - 14.5f,
      basePaint = senderPaint,
      maxLines = 2,
      minSizePt = 6.2f,
    )
    c.restore()
    cy += r3bH

    // --- Row 4: Code128 barcode + QR ---
    c.drawLine(lx, cy + r4H, lx + lw, cy + r4H, stroke)
    c.save()
    c.clipRect(lx, cy, lx + lw, cy + r4H)
    val qrSize = 30f * MM_TO_PT
    val bcW = (lw - qrSize - 14f).coerceAtLeast(60f)
    val bcBmp = BarcodeQrGenerator.createCode128Bitmap(s.trackingNumber, 720, 180)
    val bcDst = RectF(lx + 4f, cy + 6f, lx + 4f + bcW, cy + 6f + 22f * MM_TO_PT)
    c.drawBitmap(bcBmp, null, bcDst, null)
    bcBmp.recycle()

    val trkPaint = makeTextPaint(monoFont, 10.5f, Color.BLACK, bold = true)
    drawFittedSingleLine(
      c = c,
      rawText = ZippFormatters.groupTracking(s.trackingNumber),
      left = bcDst.left,
      baselineY = bcDst.bottom + 14f,
      maxWidth = bcDst.width(),
      basePaint = trkPaint,
      minSizePt = 7f,
      align = Paint.Align.CENTER,
    )

    val qrBmp = BarcodeQrGenerator.createQrBitmap("ZIPP:${s.trackingNumber}", 360)
    val qrDst = RectF(lx + lw - qrSize - 4f, cy + 6f, lx + lw - 4f, cy + 6f + qrSize)
    c.drawBitmap(qrBmp, null, qrDst, null)
    qrBmp.recycle()
    c.restore()
    cy += r4H

    // --- Row 5: Uwagi | Nr ref | Data (strictly clipped per column!) ---
    val r5c1 = lw * 0.50f
    val r5c2 = lw * 0.28f
    val r5c3 = lw - r5c1 - r5c2
    c.drawLine(lx + r5c1, cy, lx + r5c1, cy + r5H, thinLine)
    c.drawLine(lx + r5c1 + r5c2, cy, lx + r5c1 + r5c2, cy + r5H, thinLine)

    val smallVal = makeTextPaint(spaceFont, 7.2f, Color.BLACK, bold = false)
    val smallValBold = makeTextPaint(monoFont, 7.0f, Color.BLACK, bold = true)

    c.save()
    c.clipRect(lx, cy, lx + r5c1, cy + r5H)
    c.drawText("UWAGI", lx + cellPad, cy + 9f, labelSmall)
    drawWrappedLayout(
      c = c,
      rawText = s.notes.ifBlank { "brak" },
      x = lx + cellPad,
      y = cy + 12.5f,
      maxWidth = r5c1 - cellPad * 2,
      maxHeight = r5H - 14.5f,
      basePaint = smallVal,
      maxLines = 2,
      minSizePt = 5.8f,
    )
    c.restore()

    c.save()
    c.clipRect(lx + r5c1, cy, lx + r5c1 + r5c2, cy + r5H)
    c.drawText("NR REF", lx + r5c1 + cellPad, cy + 9f, labelSmall)
    val refOrCode =
      if (s.digitalCode.isNotBlank()) "KOD ${ZippFormatters.groupDigitalCode(s.digitalCode)}"
      else s.referenceNumber.ifBlank { "—" }
    drawWrappedLayout(
      c = c,
      rawText = refOrCode,
      x = lx + r5c1 + cellPad,
      y = cy + 12.5f,
      maxWidth = r5c2 - cellPad * 2,
      maxHeight = r5H - 14.5f,
      basePaint = smallValBold,
      maxLines = 2,
      minSizePt = 5.6f,
    )
    c.restore()

    c.save()
    c.clipRect(lx + r5c1 + r5c2, cy, lx + lw, cy + r5H)
    c.drawText("DATA", lx + r5c1 + r5c2 + cellPad, cy + 9f, labelSmall)
    drawFittedSingleLine(
      c = c,
      rawText = ZippFormatters.formatDate(s.createdAt),
      left = lx + r5c1 + r5c2 + cellPad,
      baselineY = cy + 23f,
      maxWidth = r5c3 - cellPad * 2,
      basePaint = smallValBold,
      minSizePt = 5.8f,
    )
    c.restore()
  }

  fun sharePdf(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, "Udostępnij etykietę Zipp (PDF)"))
  }

  fun openPdf(context: Context, file: File): Boolean {
    return try {
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(uri, "application/pdf")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }
}
