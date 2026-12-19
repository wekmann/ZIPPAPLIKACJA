package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.StatusHistoryEntity
import com.example.data.model.ShipmentStatus
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippOrangeSoft
import com.example.util.ZippFormatters

fun statusColors(status: ShipmentStatus): Pair<Color, Color> =
  when (status) {
    ShipmentStatus.DELIVERED -> StatusSuccess to StatusSuccessBg
    ShipmentStatus.FAILED_DELIVERY,
    ShipmentStatus.RETURNED_TO_SENDER -> StatusDanger to StatusDangerBg
    ShipmentStatus.OUT_FOR_DELIVERY,
    ShipmentStatus.ASSIGNED_TO_COURIER -> ZippOrange to ZippOrangeSoft
    ShipmentStatus.RECEIVED_AT_SORTING,
    ShipmentStatus.SORTING,
    ShipmentStatus.DISPATCHED_TO_HUB,
    ShipmentStatus.RECEIVED_AT_HUB -> StatusInfo to StatusInfoBg
    else -> StatusWarning to StatusWarningBg
  }

fun statusIcon(status: ShipmentStatus): ImageVector =
  when (status) {
    ShipmentStatus.CREATED -> Icons.Outlined.QrCode2
    ShipmentStatus.AWAITING_DROPOFF -> Icons.Outlined.Schedule
    ShipmentStatus.ACCEPTED -> Icons.Outlined.Inventory2
    ShipmentStatus.RECEIVED_AT_SORTING,
    ShipmentStatus.SORTING,
    ShipmentStatus.DISPATCHED_TO_HUB,
    ShipmentStatus.RECEIVED_AT_HUB -> Icons.Outlined.Warehouse
    ShipmentStatus.ASSIGNED_TO_COURIER,
    ShipmentStatus.OUT_FOR_DELIVERY -> Icons.Outlined.LocalShipping
    ShipmentStatus.DELIVERED -> Icons.Outlined.CheckCircle
    ShipmentStatus.FAILED_DELIVERY -> Icons.Outlined.ErrorOutline
    ShipmentStatus.RETURNED_TO_SENDER -> Icons.Outlined.Undo
  }

@Composable
fun ShipmentStatusBadge(
  status: ShipmentStatus,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val (targetFg, targetBg) = statusColors(status)
  val fg by animateColorAsState(
    targetValue = targetFg,
    animationSpec = tween(if (reduced) 0 else 280),
    label = "statusFg",
  )
  val bg by animateColorAsState(
    targetValue = targetBg,
    animationSpec = tween(if (reduced) 0 else 280),
    label = "statusBg",
  )

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      val isLive =
        status == ShipmentStatus.OUT_FOR_DELIVERY ||
          status == ShipmentStatus.SORTING ||
          status == ShipmentStatus.DISPATCHED_TO_HUB ||
          status == ShipmentStatus.ASSIGNED_TO_COURIER
      if (isLive) {
        PulsingStatusDot(color = fg, size = 6.dp)
      } else {
        Icon(
          imageVector = statusIcon(status),
          contentDescription = null,
          tint = fg,
          modifier = Modifier.size(14.dp),
        )
      }
      Text(
        text = status.labelPl,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = fg,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun StatusTimeline(
  history: List<StatusHistoryEntity>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    history.forEachIndexed { idx, entry ->
      val status = runCatching { ShipmentStatus.valueOf(entry.status) }.getOrDefault(ShipmentStatus.CREATED)
      val (fg, bg) = statusColors(status)
      val isLatest = idx == 0
      val isLast = idx == history.lastIndex

      Row(modifier = Modifier.fillMaxWidth()) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.width(28.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(if (isLatest) 18.dp else 12.dp)
                .clip(CircleShape)
                .background(if (isLatest) fg else bg)
                .border(2.dp, fg, CircleShape),
          )
          if (!isLast) {
            Box(
              modifier =
                Modifier
                  .width(2.dp)
                  .height(48.dp)
                  .background(MaterialTheme.colorScheme.outline),
            )
          }
        }
        Spacer(Modifier.width(12.dp))
        Column(
          modifier = Modifier.weight(1f).padding(bottom = if (isLast) 0.dp else 14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = status.labelPl,
              style = MaterialTheme.typography.titleMedium,
              color = if (isLatest) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = ZippFormatters.formatDateTime(entry.createdAt),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(2.dp))
          Text(
            text = entry.locationText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = fg,
          )
          if (entry.note.isNotBlank()) {
            Text(
              text = entry.note,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
