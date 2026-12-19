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
import androidx.compose.material.icons.outlined.Badge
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.local.SessionPreferences
import com.example.data.local.UserEntity
import com.example.data.local.ZippDatabase
import com.example.data.model.UserRole
import com.example.data.repository.ZippRepository
import com.example.ui.AppDestination
import com.example.ui.ZippViewModel
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.CreateShipmentScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.PortalScreen
import com.example.ui.screens.TrackingScreen
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ZippTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
  NavEntry(AppDestination.PORTAL, R.string.nav_portal, Icons.Outlined.Badge, "nav_portal"),
  NavEntry(AppDestination.ACCOUNT, R.string.nav_account, Icons.Outlined.Person, "nav_account"),
)

@Composable
private fun ZippRoot() {
  val context = LocalContext.current
  val app = context.applicationContext as android.app.Application
  val scope = rememberCoroutineScope()
  val authRepo = remember(app) {
    ZippRepository(app, ZippDatabase.getInstance(app), SessionPreferences(app))
  }

  var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var localStaffUser by remember { mutableStateOf<UserEntity?>(null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      firebaseUser = auth.currentUser
      if (auth.currentUser != null) {
        localStaffUser = null
      }
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  // Restore local employee/admin session on app relaunch when no Google user is active
  LaunchedEffect(Unit) {
    if (Firebase.auth.currentUser == null) {
      val saved = withContext(Dispatchers.IO) { authRepo.getCurrentUser() }
      val savedRole = saved?.let { runCatching { UserRole.valueOf(it.role) }.getOrNull() }
      if (saved != null && savedRole?.isEmployee == true) {
        localStaffUser = saved
      }
    }
  }

  val sessionKey = when {
    firebaseUser != null -> "google_${firebaseUser!!.uid}"
    localStaffUser != null -> "staff_${localStaffUser!!.id}"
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
          localStaffUser = null
          firebaseUser = signedInUser
        },
        onStaffLogin = { login, password, onDone ->
          scope.launch {
            val result = withContext(Dispatchers.IO) { authRepo.login(login, password) }
            result
              .onSuccess { staff ->
                localStaffUser = staff
                onDone(null)
              }
              .onFailure { err ->
                onDone(err.message ?: "Nieprawidłowa nazwa użytkownika lub hasło.")
              }
          }
        },
      )
    } else {
      val activeGoogle = firebaseUser
      val activeStaff = localStaffUser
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
            activeStaff != null -> vm.attachLocalStaffUser(activeStaff)
          }
        }
        ZippApp(
          vm = vm,
          onSignOut = {
            scope.launch {
              if (activeStaff != null && activeGoogle == null) {
                withContext(Dispatchers.IO) { authRepo.logout() }
                localStaffUser = null
              } else {
                vm.onSignedOut()
              }
            }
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
  val shipments by vm.shipments.collectAsStateWithLifecycle()
  val myShipments by vm.myShipments.collectAsStateWithLifecycle()
  val hubs by vm.hubs.collectAsStateWithLifecycle()
  val users by vm.users.collectAsStateWithLifecycle()
  val couriers by vm.activeCouriers.collectAsStateWithLifecycle()
  val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
  val myNotifications by vm.myNotifications.collectAsStateWithLifecycle()
  val offlineQueue by vm.offlineQueue.collectAsStateWithLifecycle()
  val offlineMode by vm.courierOfflineMode.collectAsStateWithLifecycle()
  val trackedShipment by vm.trackedShipment.collectAsStateWithLifecycle()
  val trackedHistory by vm.trackedHistory.collectAsStateWithLifecycle()
  val monoLogo by vm.monoLabelLogo.collectAsStateWithLifecycle()
  val isLocalStaff by vm.isLocalStaffSession.collectAsStateWithLifecycle()
  val lastCreated by vm.lastCreatedShipment.collectAsStateWithLifecycle()
  val toast by vm.toastMessage.collectAsStateWithLifecycle()
  val busy by vm.busy.collectAsStateWithLifecycle()

  val role = currentUser?.let { runCatching { UserRole.valueOf(it.role) }.getOrDefault(UserRole.CUSTOMER) } ?: UserRole.CUSTOMER
  val isEmployee = role.isEmployee

  val visibleNavEntries = remember(isEmployee, isLocalStaff) {
    when {
      isLocalStaff -> NAV_ENTRIES.filter { it.dest == AppDestination.PORTAL || it.dest == AppDestination.ACCOUNT }
      isEmployee -> NAV_ENTRIES
      else -> NAV_ENTRIES.filter { it.dest != AppDestination.PORTAL }
    }
  }

  LaunchedEffect(isEmployee, isLocalStaff, currentDest) {
    if (isLocalStaff && (currentDest == AppDestination.HOME || currentDest == AppDestination.CREATE)) {
      vm.navigate(AppDestination.PORTAL)
    } else if (!isEmployee && currentDest == AppDestination.PORTAL) {
      vm.navigate(AppDestination.HOME)
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(toast) {
    toast?.let {
      snackbarHostState.showSnackbar(it)
      vm.clearToast()
    }
  }

  val defaultDest = if (isLocalStaff) AppDestination.PORTAL else AppDestination.HOME
  BackHandler(enabled = currentDest != defaultDest) {
    vm.navigate(defaultDest)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar {
            visibleNavEntries.forEach { item ->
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
            visibleNavEntries.forEach { item ->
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
                  hubsCount = hubs.size,
                  unreadNotifications = unreadCount,
                  showPortal = isEmployee,
                  onTrackSubmit = vm::openTracking,
                  onGoTrack = { vm.navigate(AppDestination.TRACK) },
                  onGoCreate = { vm.navigate(AppDestination.CREATE) },
                  onGoPortal = { vm.navigate(AppDestination.PORTAL) },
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

              AppDestination.PORTAL ->
                PortalScreen(
                  currentUser = currentUser,
                  shipments = shipments,
                  hubs = hubs,
                  users = users,
                  couriers = couriers,
                  auditLogs = auditLogs,
                  offlineMode = offlineMode,
                  offlineQueue = offlineQueue,
                  onCreateEmployee = vm::registerEmployee,
                  onUpdateUserPermissions = vm::updateUserPermissions,
                  onCreateHub = vm::createHub,
                  onUpdateStatus = { trk, st, loc, note, hubId, offline ->
                    vm.updateShipmentStatus(trk, st, loc, note, hubId, offline)
                  },
                  onAssignCourier = vm::assignCourier,
                  onToggleOfflineMode = vm::setCourierOfflineMode,
                  onSyncOfflineQueue = vm::syncOfflineQueue,
                  onAttachPhysicalLabel = { shipment ->
                    vm.attachPhysicalLabel(
                      context = context,
                      shipment = shipment,
                    )
                  },
                  onDeleteShipment = vm::deleteShipment,
                  onOpenTracking = vm::openTracking,
                )

              AppDestination.ACCOUNT ->
                AccountScreen(
                  currentUser = currentUser,
                  shipments = myShipments,
                  notifications = myNotifications,
                  isLocalStaff = isLocalStaff,
                  onSignOutComplete = onSignOut,
                  onMarkAllRead = vm::markAllNotificationsRead,
                  onOpenTracking = vm::openTracking,
                  onGoPortal = { vm.navigate(AppDestination.PORTAL) },
                )
            }
          }
        }
      }
    }
  }
}
