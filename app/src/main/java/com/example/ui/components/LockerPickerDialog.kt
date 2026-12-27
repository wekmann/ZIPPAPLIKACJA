package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.firebase.CloudLocker
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.RobotoMono
import com.example.ui.theme.ZippOrange
import com.google.android.gms.location.LocationServices
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun LockerPickerDialog(
  lockers: List<CloudLocker>,
  favoriteCodes: Set<String>,
  selectedCode: String,
  onToggleFavorite: (String) -> Unit,
  onSelect: (CloudLocker) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val palette = LocalZippColors.current
  var query by remember { mutableStateOf("") }
  var onlyFavorites by remember { mutableStateOf(false) }
  var userLoc by remember { mutableStateOf<Location?>(null) }
  var gpsNote by remember { mutableStateOf<String?>(null) }

  fun fetchLastLocation() {
    runCatching {
      LocationServices.getFusedLocationProviderClient(context)
        .lastLocation
        .addOnSuccessListener { loc ->
          if (loc != null) {
            userLoc = loc
            gpsNote = "Posortowano od najbliższego automatu"
          } else {
            gpsNote = "Brak ostatniej pozycji GPS — włącz lokalizację na urządzeniu."
          }
        }
        .addOnFailureListener {
          gpsNote = "Nie udało się pobrać przybliżonej lokalizacji."
        }
    }
  }

  val locLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) fetchLastLocation()
      else gpsNote = "Brak zgody na lokalizację — wyszukaj po mieście lub kodzie."
    }

  val filtered =
    remember(lockers, query, onlyFavorites, favoriteCodes, userLoc) {
      val q = query.trim().lowercase()
      val base =
        lockers.filter { lk ->
          val favOk = !onlyFavorites || lk.code in favoriteCodes
          val qOk =
            q.isBlank() ||
              lk.code.lowercase().contains(q) ||
              lk.name.lowercase().contains(q) ||
              lk.city.lowercase().contains(q) ||
              lk.zip.lowercase().contains(q) ||
              lk.street.lowercase().contains(q)
          favOk && qOk
        }
      val loc = userLoc
      if (loc != null) {
        base.sortedBy { lk ->
          val results = FloatArray(1)
          Location.distanceBetween(loc.latitude, loc.longitude, lk.lat, lk.lng, results)
          results[0]
        }
      } else {
        base.sortedWith(
          compareByDescending<CloudLocker> { it.code in favoriteCodes }
            .thenBy { it.city.lowercase() }
            .thenBy { it.code.lowercase() }
        )
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(28.dp),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Wybierz automat paczkowy Zipp", style = MaterialTheme.typography.titleLarge)
        Text(
          "Dostępne automaty: ${lockers.size}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Szukaj miasta, kodu (np. KRK-01), ulicy…") },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth().testTag("locker_picker_search"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = onlyFavorites,
            onClick = { onlyFavorites = !onlyFavorites },
            label = { Text("Ulubione (${favoriteCodes.size})", maxLines = 1) },
            leadingIcon = {
              Icon(
                if (onlyFavorites) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
          )
          OutlinedButton(
            onClick = {
              val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                  PackageManager.PERMISSION_GRANTED
              if (granted) fetchLastLocation()
              else locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            modifier = Modifier.height(36.dp).testTag("locker_picker_gps_button"),
          ) {
            Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Najbliższe", maxLines = 1)
          }
        }
        if (gpsNote != null) {
          Text(
            gpsNote.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.orangeFg,
          )
        }
        if (filtered.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              if (lockers.isEmpty()) {
                "Brak automatów w bazie. Administrator może je dodać w Panelu Zipp -> zakładka Automaty."
              } else {
                "Brak automatów pasujących do wyszukiwania."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(filtered, key = { it.code }) { lk ->
              val isSelected = lk.code.equals(selectedCode, ignoreCase = true)
              val isFav = lk.code in favoriteCodes
              val distanceLabel =
                userLoc?.let { loc ->
                  val res = FloatArray(1)
                  Location.distanceBetween(loc.latitude, loc.longitude, lk.lat, lk.lng, res)
                  val km = res[0] / 1000f
                  String.format(Locale.forLanguageTag("pl-PL"), "%.1f km", km)
                }
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) palette.orangeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border =
                  BorderStroke(
                    if (isSelected) 2.dp else 1.dp,
                    if (isSelected) ZippOrange else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .zippPressClickable { onSelect(lk) }
                    .testTag("locker_option_${lk.code}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        lk.code,
                        fontFamily = RobotoMono,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZippOrange,
                      )
                      if (distanceLabel != null) {
                        Text(
                          "· $distanceLabel",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    Text(
                      lk.name,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${lk.street}, ${lk.zip} ${lk.city}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  IconButton(
                    onClick = { onToggleFavorite(lk.code) },
                    modifier = Modifier.testTag("locker_fav_${lk.code}"),
                  ) {
                    Icon(
                      if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                      contentDescription = if (isFav) "Usuń z ulubionych" else "Dodaj do ulubionych",
                      tint = if (isFav) ZippOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Zamknij")
      }
    },
  )
}
