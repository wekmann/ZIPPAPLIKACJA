package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.ParcelSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalPrintshop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.example.ui.theme.BarlowCondensed
import com.example.ui.theme.RobotoMono
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.ZippInk
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippOrangeSoft
import com.example.util.BarcodeBitmapCache
import com.example.util.ZippFormatters

/**
 * Live Compose preview mirroring the supplied 100×150 mm Zipp label layout.
 */
@Composable
fun ZippLabelPreviewCard(
  shipment: ShipmentEntity,
  monoLogo: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val method = remember(shipment.deliveryMethod) {
    runCatching { DeliveryMethod.valueOf(shipment.deliveryMethod) }.getOrDefault(DeliveryMethod.COURIER_STANDARD)
  }
  val size = remember(shipment.parcelSize) {
    runCatching { ParcelSize.valueOf(shipment.parcelSize) }.getOrDefault(ParcelSize.A)
  }
  val barcodeBmp by produceState<ImageBitmap?>(initialValue = null, key1 = shipment.trackingNumber) {
    value = BarcodeBitmapCache.getCode128(shipment.trackingNumber, 520, 110)
  }
  val qrBmp by produceState<ImageBitmap?>(initialValue = null, key1 = shipment.trackingNumber) {
    value = BarcodeBitmapCache.getQr("ZIPP:${shipment.trackingNumber}", 260)
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = Color.White,
    shape = RoundedCornerShape(6.dp),
    shadowElevation = 2.dp,
  ) {
    Box(
      modifier = Modifier.padding(8.dp).border(1.5.dp, Color.Black),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Row 1: Rejon | Logo + chip | Destynacja
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(0.26f).padding(end = 4.dp)) {
            Text(
              "REJON",
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 9.sp,
              color = Color.DarkGray,
              maxLines = 1,
            )
            Text(
              shipment.regionCode,
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 21.sp,
              color = Color.Black,
              lineHeight = 23.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Column(
            modifier = Modifier.weight(0.44f),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            ZippWordmark(
              markSize = 20.dp,
              textSize = 18.sp,
              variant = if (monoLogo) ZippLogoVariant.MONO else ZippLogoVariant.PRIMARY,
              wordColor = Color.Black,
            )
            Spacer(Modifier.height(3.dp))
            Box(
              modifier =
                Modifier
                  .background(if (method.isExpress) Color.Black else Color.Transparent, RoundedCornerShape(3.dp))
                  .border(1.dp, Color.Black, RoundedCornerShape(3.dp))
                  .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
              Text(
                method.chipPl.uppercase(),
                fontFamily = BarlowCondensed,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (method.isExpress) Color.White else Color.Black,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
          Column(
            modifier = Modifier.weight(0.30f).padding(start = 4.dp),
            horizontalAlignment = Alignment.End,
          ) {
            Text(
              "DESTYNACJA",
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 9.sp,
              color = Color.DarkGray,
              maxLines = 1,
            )
            Text(
              shipment.destinationCode,
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 19.sp,
              color = Color.Black,
              lineHeight = 22.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        HorizontalDivider(thickness = 1.2.dp, color = Color.Black)

        // Row 2: Pobranie | Gabaryt | Waga
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(0.44f)) {
            Text("POBRANIE", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.DarkGray)
            Text(
              if (shipment.codAmountPln > 0.0) ZippFormatters.formatPln(shipment.codAmountPln) else "brak",
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = Color.Black,
            )
          }
          Row(
            modifier = Modifier.weight(0.28f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text("GAB.", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.DarkGray)
            Box(
              modifier = Modifier.size(22.dp).background(Color.Black),
              contentAlignment = Alignment.Center,
            ) {
              Text(size.code, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
            }
          }
          Column(modifier = Modifier.weight(0.28f), horizontalAlignment = Alignment.End) {
            Text("WAGA", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.DarkGray)
            Text(
              ZippFormatters.formatKg(shipment.weightKg),
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = Color.Black,
            )
          }
        }
        HorizontalDivider(thickness = 1.2.dp, color = Color.Black)

        // Row 3: Odbiorca + KRUCHE
        Box(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
          if (shipment.fragile) {
            Box(
              modifier =
                Modifier
                  .align(Alignment.TopEnd)
                  .background(Color.Black)
                  .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text("KRUCHE", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
            }
          }
          Column(modifier = Modifier.fillMaxWidth().padding(end = if (shipment.fragile) 64.dp else 0.dp)) {
            Text("ODBIORCA", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.DarkGray)
            Text(
              shipment.recipientName,
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 24.sp,
              lineHeight = 26.sp,
              color = Color.Black,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              shipment.recipientStreet,
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Normal,
              fontSize = 16.sp,
              lineHeight = 19.sp,
              color = Color.Black,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              "${shipment.recipientZip} ${shipment.recipientCity}",
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
              lineHeight = 23.sp,
              color = Color.Black,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            val phone = if (shipment.maskRecipientPhone) ZippFormatters.maskPhone(shipment.recipientPhone) else shipment.recipientPhone
            Text(
              "tel. $phone",
              fontFamily = BarlowCondensed,
              fontSize = 12.sp,
              color = Color.DarkGray,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        HorizontalDivider(thickness = 1.dp, color = Color.Black)

        // Row 3b: Nadawca
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
          Text("NADAWCA", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.DarkGray)
          Text(
            "${shipment.senderName} · ${shipment.senderStreet}, ${shipment.senderZip} ${shipment.senderCity}",
            fontFamily = BarlowCondensed,
            fontSize = 11.sp,
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        HorizontalDivider(thickness = 1.2.dp, color = Color.Black)

        // Row 4: Barcode + QR
        Row(
          modifier = Modifier.fillMaxWidth().padding(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val bc = barcodeBmp
            if (bc != null) {
              Image(
                bitmap = bc,
                contentDescription = stringResource(R.string.cd_barcode),
                modifier = Modifier.fillMaxWidth().height(54.dp),
                contentScale = ContentScale.FillBounds,
              )
            } else {
              Box(modifier = Modifier.fillMaxWidth().height(54.dp).background(Color(0xFFF2F2F2)))
            }
            Spacer(Modifier.height(2.dp))
            Text(
              ZippFormatters.groupTracking(shipment.trackingNumber),
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = Color.Black,
              textAlign = TextAlign.Center,
            )
          }
          val qr = qrBmp
          if (qr != null) {
            Image(
              bitmap = qr,
              contentDescription = stringResource(R.string.cd_qr_code),
              modifier = Modifier.size(72.dp).aspectRatio(1f),
              contentScale = ContentScale.Fit,
            )
          } else {
            Box(modifier = Modifier.size(72.dp).background(Color(0xFFF2F2F2)))
          }
        }
        HorizontalDivider(thickness = 1.dp, color = Color.Black)

        // Row 5: Uwagi | Nr ref | Data
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Column(modifier = Modifier.weight(0.50f)) {
            Text("UWAGI", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.DarkGray, maxLines = 1)
            Text(
              shipment.notes.ifBlank { "brak" },
              fontFamily = BarlowCondensed,
              fontSize = 11.sp,
              lineHeight = 13.sp,
              color = Color.Black,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Column(modifier = Modifier.weight(0.28f)) {
            Text("NR REF", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.DarkGray, maxLines = 1)
            val refOrCode =
              if (shipment.digitalCode.isNotBlank()) "KOD ${ZippFormatters.groupDigitalCode(shipment.digitalCode)}"
              else shipment.referenceNumber.ifBlank { "—" }
            Text(
              refOrCode,
              fontFamily = BarlowCondensed,
              fontSize = 11.sp,
              lineHeight = 13.sp,
              color = Color.Black,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Column(modifier = Modifier.weight(0.22f), horizontalAlignment = Alignment.End) {
            Text("DATA", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.DarkGray, maxLines = 1)
            Text(
              ZippFormatters.formatDate(shipment.createdAt),
              fontFamily = BarlowCondensed,
              fontSize = 11.sp,
              color = Color.Black,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
    }
  }
}

@Composable
fun DigitalCodeBadgeCard(
  trackingNumber: String,
  digitalCode: String,
  physicalLabelAttached: Boolean,
  onCopied: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  val displayCode =
    if (digitalCode.isNotBlank()) ZippFormatters.groupDigitalCode(digitalCode)
    else ZippFormatters.groupDigitalCode(trackingNumber.takeLast(9))
  val copyValue = displayCode.filter { it.isDigit() }
  val qrBmp by produceState<ImageBitmap?>(initialValue = null, key1 = trackingNumber) {
    value = BarcodeBitmapCache.getQr("ZIPP:$trackingNumber", 180)
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = Color.White,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.5.dp, ZippOrange.copy(alpha = 0.4f)),
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ZippWordmark(markSize = 26.dp, textSize = 20.sp, wordColor = Color.Black)

      Text(
        "Etykieta cyfrowa — napisz kod na paczce",
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        color = ZippInk,
        textAlign = TextAlign.Center,
      )

      // Prominent numeric code box for writing on the parcel with a marker
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ZippInk,
      ) {
        Column(
          modifier = Modifier.padding(vertical = 18.dp, horizontal = 14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              Icons.Outlined.Edit,
              contentDescription = null,
              tint = ZippOrange,
              modifier = Modifier.size(16.dp),
            )
            Text(
              "NAPISZ MARKEREM NA PACZCE",
              fontFamily = BarlowCondensed,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = ZippOrange,
              letterSpacing = 1.sp,
            )
          }
          Text(
            text = displayCode,
            fontFamily = RobotoMono,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            color = Color.White,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
          )
        }
      }

      // Live physical label status pill
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (physicalLabelAttached) StatusSuccessBg else StatusWarningBg,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            if (physicalLabelAttached) Icons.Outlined.CheckCircle else Icons.Outlined.LocalPrintshop,
            contentDescription = null,
            tint = if (physicalLabelAttached) StatusSuccess else StatusWarning,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text =
              if (physicalLabelAttached) "Etykieta fizyczna naklejona przez Zipp"
              else "Zipp wydrukuje i naklei etykietę fizyczną",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (physicalLabelAttached) StatusSuccess else StatusWarning,
          )
        }
      }

      // Clear 3-step marker instructions
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ZippOrangeSoft.copy(alpha = 0.6f),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          InstructionLine("1", "Napisz wyraźnie cyfry $displayCode grubym markerem na górze paczki.")
          InstructionLine("2", "Nie musisz nic drukować — przekaż paczkę kurierowi lub oddaj w punkcie Zipp.")
          InstructionLine("3", "Pracownik lub kurier Zipp odczyta kod i naklei etykietę fizyczną 100×150 mm.")
        }
      }

      Button(
        onClick = {
          clipboard.setText(AnnotatedString(copyValue))
          onCopied()
        },
        colors = ButtonDefaults.buttonColors(containerColor = ZippOrange),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Kopiuj kod ($displayCode)")
      }

      HorizontalDivider(color = Color(0xFFE4E7EC))

      // Secondary compact tracking number & helper QR for fast warehouse scan
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val qr = qrBmp
        if (qr != null) {
          Image(
            bitmap = qr,
            contentDescription = stringResource(R.string.cd_qr_code),
            modifier = Modifier.size(58.dp),
          )
        } else {
          Box(modifier = Modifier.size(58.dp).background(Color(0xFFF2F2F2), RoundedCornerShape(6.dp)))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("Numer przesyłki (do śledzenia):", fontFamily = SpaceGrotesk, fontSize = 11.sp, color = Color.Gray)
          Text(
            ZippFormatters.groupTracking(trackingNumber),
            fontFamily = RobotoMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = ZippInk,
          )
          Text(
            "Kod QR służy dodatkowo do szybkiego skanu na sortowni.",
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            color = Color.Gray,
          )
        }
      }
    }
  }
}

@Composable
private fun InstructionLine(step: String, text: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier = Modifier.size(20.dp).background(ZippOrange, RoundedCornerShape(999.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Text(step, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
    Text(text, fontFamily = SpaceGrotesk, fontSize = 12.sp, color = ZippInk, modifier = Modifier.weight(1f))
  }
}
