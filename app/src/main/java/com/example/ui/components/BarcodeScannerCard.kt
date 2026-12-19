package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.ZippOrange

@Composable
fun BarcodeScannerCard(
  title: String,
  subtitle: String,
  availableTrackings: List<String>,
  onCodeResolved: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var cameraActive by remember { mutableStateOf(false) }
  var manualCode by remember { mutableStateOf("") }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      cameraActive = granted
    }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
          Icons.Outlined.QrCodeScanner,
          contentDescription = null,
          tint = ZippOrange,
          modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleMedium)
          Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      if (cameraActive && hasCameraPermission) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(210.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color.Black),
        ) {
          val previewView = remember { PreviewView(context) }
          DisposableEffect(lifecycleOwner) {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)
            providerFuture.addListener(
              {
                runCatching {
                  val provider = providerFuture.get()
                  val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                  }
                  provider.unbindAll()
                  provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
                }
              },
              executor,
            )
            onDispose {
              runCatching { providerFuture.get().unbindAll() }
            }
          }
          AndroidView(factory = { previewView }, modifier = Modifier.matchParentSize())
          // Viewfinder reticle
          Box(
            modifier =
              Modifier
                .align(Alignment.Center)
                .size(width = 210.dp, height = 100.dp)
                .border(2.dp, ZippOrange, RoundedCornerShape(10.dp)),
          )
          Text(
            "Skieruj aparat na kod QR lub Code128",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier =
              Modifier
                .align(Alignment.BottomCenter)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
          onClick = {
            if (hasCameraPermission) {
              cameraActive = !cameraActive
            } else {
              permissionLauncher.launch(Manifest.permission.CAMERA)
            }
          },
          modifier = Modifier.testTag("toggle_camera_scanner_button"),
        ) {
          Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (cameraActive) "Wyłącz aparat" else "Otwórz skaner")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = manualCode,
          onValueChange = { manualCode = it },
          label = { Text("Numer przesyłki") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("scanner_manual_input"),
        )
        Button(
          onClick = {
            val clean = manualCode.removePrefix("ZIPP:").filter { it.isDigit() }.ifEmpty { manualCode.trim() }
            if (clean.isNotBlank()) onCodeResolved(clean)
          },
          modifier = Modifier.height(52.dp).testTag("scanner_apply_button"),
        ) {
          Text("Znajdź")
        }
      }

      if (availableTrackings.isNotEmpty()) {
        Text(
          "Szybki wybór z bazy:",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          availableTrackings.take(2).forEach { trk ->
            Surface(
              onClick = {
                manualCode = trk
                onCodeResolved(trk)
              },
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.weight(1f).testTag("scanner_quick_pick_$trk"),
            ) {
              Text(
                trk,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}
