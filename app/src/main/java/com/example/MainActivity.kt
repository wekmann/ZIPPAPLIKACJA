package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ui.AppDestination
import com.example.ui.ZippViewModel
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.CreateShipmentScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.TrackingScreen
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ZippTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      ZippTheme {
        ZippRoot()
      }
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW) {
      com.example.util.BarcodeBitmapCache.trim()
    }
  }
}

private data class NavEntry(
  val dest: AppDestination,
  val labelRes: Int,
  val icon: ImageVector,
  val tag: String,
)

private val NAV_ENTRIES = listOf(
  NavEntry(AppDestination.HOME, R.string.nav_home, Icons.Outlined.Home, "nav_home"),
  NavEntry(AppDestination.TRACK, R.string.nav_track, Icons.Outlined.Search, "nav_track"),
  NavEntry(AppDestination.CREATE, R.string.nav_send, Icons.Outlined.AddBox, "nav_create"),
  NavEntry(AppDestination.ACCOUNT, R.string.nav_account, Icons.Outlined.Person, "nav_account"),
)

@Composable
private fun ZippRoot() {
  val context = LocalContext.current
  val app = context.applicationContext as android.app.Application

  var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var verifiedEmail by remember { mutableStateOf<String?>(null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      firebaseUser = auth.currentUser
      if (auth.currentUser != null) verifiedEmail = null
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val sessionKey = when {
    firebaseUser != null -> "google_${firebaseUser!!.uid}"
    verifiedEmail != null -> "email_${verifiedEmail!!.lowercase()}"
    else -> "signed_out"
  }

  val reduced = LocalReducedMotion.current
  AnimatedContent(
    targetState = sessionKey,
    transitionSpec = {
      if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
      else fadeIn(tween(300)) togetherWith fadeOut(tween(200))
    },
    label = "authGateTransition",
  ) { keyVal ->
    if (keyVal == "signed_out") {
      OnboardingAuthScreen(
        onAuthSuccess = { signedInUser ->
          verifiedEmail = null
          firebaseUser = signedInUser
        },
        onEmailOtpVerified = { email ->
          verifiedEmail = email
        },
      )
    } else {
      val activeGoogle = firebaseUser
      val activeEmail = verifiedEmail
      key(keyVal) {
        val vm: ZippViewModel =
          viewModel(
            key = keyVal,
            factory = viewModelFactory {
              initializer { ZippViewModel(app, authUidKey = keyVal) }
            },
          )
        LaunchedEffect(keyVal) {
          when {
            activeGoogle != null -> vm.syncGoogleUser(activeGoogle)
            activeEmail != null -> vm.syncVerifiedEmailUser(activeEmail)
          }
        }
        ZippApp(
          vm = vm,
          onSignOut = {
            verifiedEmail = null
            vm.onSignedOut()
          },
        )
      }
    }
  }
}

@Composable
private fun ZippApp(
  vm: ZippViewModel,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val reduced = LocalReducedMotion.current
  val currentDest by vm.currentDest.collectAsStateWithLifecycle()
  val currentUser by vm.currentUser.collectAsStateWithLifecycle()
  val activeTracking by vm.activeTracking.collectAsStateWithLifecycle()
  val myShipments by vm.myShipments.collectAsStateWithLifecycle()
  val myNotifications by vm.myNotifications.collectAsStateWithLifecycle()
  val trackedShipment by vm.trackedShipment.collectAsStateWithLifecycle()
  val trackedHistory by vm.trackedHistory.collectAsStateWithLifecycle()
  val monoLogo by vm.monoLabelLogo.collectAsStateWithLifecycle()
  val lastCreated by vm.lastCreatedShipment.collectAsStateWithLifecycle()
  val toast by vm.toastMessage.collectAsStateWithLifecycle()
  val busy by vm.busy.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(toast) {
    toast?.let {
      snackbarHostState.showSnackbar(it)
      vm.clearToast()
    }
  }

  BackHandler(enabled = currentDest != AppDestination.HOME) {
    vm.navigate(AppDestination.HOME)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar {
            NAV_ENTRIES.forEach { item ->
              NavigationBarItem(
                selected = currentDest == item.dest,
                onClick = { vm.navigate(item.dest) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                modifier = Modifier.testTag(item.tag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail {
            NAV_ENTRIES.forEach { item ->
              NavigationRailItem(
                selected = currentDest == item.dest,
                onClick = { vm.navigate(item.dest) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                modifier = Modifier.testTag(item.tag),
              )
            }
          }
        }
        Box(modifier = Modifier.weight(1f)) {
          val unreadCount = myNotifications.count { !it.isRead }
          AnimatedContent(
            targetState = currentDest,
            transitionSpec = {
              if (reduced) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
              } else {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (fadeIn(tween(210)) + slideInHorizontally(tween(210)) { dir * it / 18 }) togetherWith
                  (fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -dir * it / 18 })
              }
            },
            label = "mainTabTransition",
          ) { dest ->
            when (dest) {
              AppDestination.HOME ->
                HomeScreen(
                  shipments = myShipments,
                  unreadNotifications = unreadCount,
                  onTrackSubmit = vm::openTracking,
                  onGoTrack = { vm.navigate(AppDestination.TRACK) },
                  onGoCreate = { vm.navigate(AppDestination.CREATE) },
                  onGoAccount = { vm.navigate(AppDestination.ACCOUNT) },
                )

              AppDestination.TRACK ->
                TrackingScreen(
                  activeTracking = activeTracking,
                  allShipments = myShipments,
                  shipment = trackedShipment,
                  history = trackedHistory,
                  monoLogo = monoLogo,
                  onToggleMonoLogo = vm::setMonoLabelLogo,
                  onSearch = vm::setTrackingQuery,
                  onOpenPdf = { s -> vm.exportAndOpenLabelPdf(context, s) },
                  onSharePdf = { s -> vm.exportAndShareLabelPdf(context, s) },
                )

              AppDestination.CREATE ->
                CreateShipmentScreen(
                  currentUser = currentUser,
                  busy = busy,
                  lastCreated = lastCreated,
                  monoLogo = monoLogo,
                  onSubmit = vm::createShipment,
                  onResetCreated = vm::clearLastCreated,
                  onOpenTracking = vm::openTracking,
                  onOpenPdf = { s -> vm.exportAndOpenLabelPdf(context, s) },
                  onSharePdf = { s -> vm.exportAndShareLabelPdf(context, s) },
                )

              AppDestination.ACCOUNT ->
                AccountScreen(
                  currentUser = currentUser,
                  shipments = myShipments,
                  notifications = myNotifications,
                  onSignOutComplete = onSignOut,
                  onMarkAllRead = vm::markAllNotificationsRead,
                  onOpenTracking = vm::openTracking,
                )
            }
          }
        }
      }
    }
  }
}
