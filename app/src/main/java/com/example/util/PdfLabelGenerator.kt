package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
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
        typeface = Typeface.create(monoFont, Typeface.NORMAL)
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

    drawLabel(c, labelLeft, labelTop, labelW, labelH, shipment, spaceFont, barlowFont, monoLogo)

    doc.finishPage(page)

    val outDir = File(context.cacheDir, "labels").apply { mkdirs() }
    val outFile = File(outDir, "zipp_etykieta_${shipment.trackingNumber}.pdf")
    FileOutputStream(outFile).use { doc.writeTo(it) }
    doc.close()
    return outFile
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

    // Row heights (mm converted to pt)
    val r1H = 20f * MM_TO_PT
    val r2H = 11f * MM_TO_PT
    val r3bH = 10f * MM_TO_PT
    val r4H = 42f * MM_TO_PT
    val r5H = 13f * MM_TO_PT
    val r3H = lh - (r1H + r2H + r3bH + r4H + r5H)

    var cy = ly

    // --- Row 1: Region | Zipp Logo + service chip | Destination ---
    val c1W = lw * 0.24f
    val c3W = lw * 0.30f
    val c2W = lw - c1W - c3W
    c.drawLine(lx, cy + r1H, lx + lw, cy + r1H, stroke)
    c.drawLine(lx + c1W, cy, lx + c1W, cy + r1H, thinLine)
    c.drawLine(lx + c1W + c2W, cy, lx + c1W + c2W, cy + r1H, thinLine)

    val labelSmall =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#333333")
        textSize = 6.2f
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    val bigBold =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 18f
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }

    c.drawText("REJON", lx + 3f, cy + 8.5f, labelSmall)
    c.drawText(s.regionCode, lx + 3f, cy + 28f, bigBold)

    // Zipp Logo mark (mini)
    val logoSize = 18f
    val logoX = lx + c1W + 14f
    val logoY = cy + 6f
    val logoBg =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (monoLogo) Color.parseColor("#111111") else Color.parseColor("#FF5B1F")
      }
    c.drawRoundRect(RectF(logoX, logoY, logoX + logoSize, logoY + logoSize), 4.5f, 4.5f, logoBg)
    val zPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.1f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }
    val path =
      android.graphics.Path().apply {
        moveTo(logoX + logoSize * 0.29f, logoY + logoSize * 0.32f)
        lineTo(logoX + logoSize * 0.71f, logoY + logoSize * 0.32f)
        lineTo(logoX + logoSize * 0.29f, logoY + logoSize * 0.68f)
        lineTo(logoX + logoSize * 0.71f, logoY + logoSize * 0.68f)
      }
    c.drawPath(path, zPaint)
    val tickPaint = Paint(zPaint).apply { strokeWidth = 1.25f }
    c.drawLine(logoX + 2.4f, logoY + logoSize * 0.32f, logoX + 3.4f, logoY + logoSize * 0.32f, tickPaint)
    c.drawLine(logoX + 2.4f, logoY + logoSize * 0.68f, logoX + 3.4f, logoY + logoSize * 0.68f, tickPaint)

    val wordPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 18f
        letterSpacing = -0.04f
        typeface = Typeface.create(spaceFont, Typeface.BOLD)
      }
    c.drawText("Zipp", logoX + logoSize + 5f, logoY + logoSize - 3f, wordPaint)

    // Service chip
    val chipRect = RectF(lx + c1W + 14f, cy + 31f, lx + c1W + c2W - 14f, cy + 45f)
    if (method.isExpress) {
      c.drawRoundRect(chipRect, 2.5f, 2.5f, fillBlack)
    } else {
      c.drawRoundRect(chipRect, 2.5f, 2.5f, thinLine)
    }
    val chipPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (method.isExpress) Color.WHITE else Color.BLACK
        textSize = 7.8f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    c.drawText(method.chipPl.uppercase(), chipRect.centerX(), chipRect.centerY() + 2.8f, chipPaint)

    c.drawText("DESTYNACJA", lx + c1W + c2W + 4f, cy + 8.5f, labelSmall)
    val destPaint = Paint(bigBold).apply { textSize = 16.5f }
    c.drawText(s.destinationCode, lx + c1W + c2W + 4f, cy + 28f, destPaint)
    cy += r1H

    // --- Row 2: Pobranie | Gabaryt | Waga ---
    val r2c1 = lw * 0.44f
    val r2c2 = lw * 0.24f
    c.drawLine(lx, cy + r2H, lx + lw, cy + r2H, stroke)
    c.drawLine(lx + r2c1, cy, lx + r2c1, cy + r2H, thinLine)
    c.drawLine(lx + r2c1 + r2c2, cy, lx + r2c1 + r2c2, cy + r2H, thinLine)

    val valBold =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 11.5f
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    c.drawText("POBRANIE", lx + 3f, cy + 8.5f, labelSmall)
    val codText = if (s.codAmountPln > 0.0) ZippFormatters.formatPln(s.codAmountPln) else "brak"
    c.drawText(codText, lx + 3f, cy + 22f, valBold)

    c.drawText("GABARYT", lx + r2c1 + 4f, cy + 8.5f, labelSmall)
    val gabBox = RectF(lx + r2c1 + 42f, cy + 4f, lx + r2c1 + r2c2 - 6f, cy + r2H - 4f)
    c.drawRect(gabBox, fillBlack)
    val gabTxt =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 13f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    c.drawText(size.code, gabBox.centerX(), gabBox.centerY() + 4.8f, gabTxt)

    c.drawText("WAGA", lx + r2c1 + r2c2 + 4f, cy + 8.5f, labelSmall)
    c.drawText(ZippFormatters.formatKg(s.weightKg), lx + r2c1 + r2c2 + 4f, cy + 22f, valBold)
    cy += r2H

    // --- Row 3: Odbiorca ---
    c.drawLine(lx, cy + r3H, lx + lw, cy + r3H, stroke)
    c.drawText("ODBIORCA", lx + 4f, cy + 10f, labelSmall)

    if (s.fragile) {
      val badgeRect = RectF(lx + lw - 48f, cy + 4f, lx + lw - 4f, cy + 19f)
      c.drawRect(badgeRect, fillBlack)
      val frTxt =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          textSize = 8.5f
          textAlign = Paint.Align.CENTER
          typeface = Typeface.create(barlowFont, Typeface.BOLD)
        }
      c.drawText("KRUCHE", badgeRect.centerX(), badgeRect.centerY() + 3f, frTxt)
    }

    val namePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 19f
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    val streetPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 13.5f
        typeface = Typeface.create(barlowFont, Typeface.NORMAL)
      }
    val cityPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 18.5f
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    val telPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#222222")
        textSize = 9.5f
        typeface = Typeface.create(barlowFont, Typeface.NORMAL)
      }

    c.drawText(s.recipientName.take(28), lx + 4f, cy + 31f, namePaint)
    c.drawText(s.recipientStreet.take(36), lx + 4f, cy + 50f, streetPaint)
    c.drawText("${s.recipientZip} ${s.recipientCity}".take(28), lx + 4f, cy + 74f, cityPaint)
    val tel = if (s.maskRecipientPhone) ZippFormatters.maskPhone(s.recipientPhone) else s.recipientPhone
    c.drawText("tel. $tel", lx + 4f, cy + 92f, telPaint)
    cy += r3H

    // --- Row 3b: Nadawca compact ---
    c.drawLine(lx, cy + r3bH, lx + lw, cy + r3bH, stroke)
    val senderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 7.6f
        typeface = Typeface.create(barlowFont, Typeface.NORMAL)
      }
    c.drawText("NADAWCA", lx + 4f, cy + 9f, labelSmall)
    c.drawText(
      "${s.senderName} · ${s.senderStreet}, ${s.senderZip} ${s.senderCity}".take(62),
      lx + 4f,
      cy + 20f,
      senderPaint,
    )
    cy += r3bH

    // --- Row 4: Code128 barcode + QR ---
    c.drawLine(lx, cy + r4H, lx + lw, cy + r4H, stroke)
    val qrSize = 31f * MM_TO_PT
    val bcW = lw - qrSize - 14f
    val bcBmp = BarcodeQrGenerator.createCode128Bitmap(s.trackingNumber, 720, 180)
    val bcDst = RectF(lx + 4f, cy + 6f, lx + 4f + bcW, cy + 6f + 22f * MM_TO_PT)
    c.drawBitmap(bcBmp, null, bcDst, null)
    bcBmp.recycle()

    val trkPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 11.5f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(barlowFont, Typeface.BOLD)
      }
    c.drawText(
      ZippFormatters.groupTracking(s.trackingNumber),
      bcDst.centerX(),
      bcDst.bottom + 14f,
      trkPaint,
    )

    val qrBmp = BarcodeQrGenerator.createQrBitmap("ZIPP:${s.trackingNumber}", 360)
    val qrDst = RectF(lx + lw - qrSize - 4f, cy + 6f, lx + lw - 4f, cy + 6f + qrSize)
    c.drawBitmap(qrBmp, null, qrDst, null)
    qrBmp.recycle()
    cy += r4H

    // --- Row 5: Uwagi | Nr ref | Data ---
    val r5c1 = lw * 0.56f
    val r5c2 = lw * 0.24f
    c.drawLine(lx + r5c1, cy, lx + r5c1, cy + r5H, thinLine)
    c.drawLine(lx + r5c1 + r5c2, cy, lx + r5c1 + r5c2, cy + r5H, thinLine)

    val smallVal =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 7.4f
        typeface = Typeface.create(barlowFont, Typeface.NORMAL)
      }
    c.drawText("UWAGI", lx + 3f, cy + 8.5f, labelSmall)
    c.drawText((s.notes.ifBlank { "brak" }).take(42), lx + 3f, cy + 20f, smallVal)

    c.drawText("NR REF", lx + r5c1 + 3f, cy + 8.5f, labelSmall)
    val refOrCode =
      if (s.digitalCode.isNotBlank()) "KOD ${ZippFormatters.groupDigitalCode(s.digitalCode)}"
      else s.referenceNumber.ifBlank { "—" }
    c.drawText(refOrCode.take(16), lx + r5c1 + 3f, cy + 20f, smallVal)

    c.drawText("DATA", lx + r5c1 + r5c2 + 3f, cy + 8.5f, labelSmall)
    c.drawText(ZippFormatters.formatDate(s.createdAt), lx + r5c1 + r5c2 + 3f, cy + 20f, smallVal)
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
