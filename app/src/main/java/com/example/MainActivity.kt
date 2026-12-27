package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.HttpEmailOtpClient
import com.example.data.firebase.GoogleAuthHelper
import com.example.data.local.SessionPreferences
import com.example.data.local.ZippDatabase
import com.example.ui.AppDestination
import com.example.ui.ZippViewModel
import com.example.ui.components.BiometricPromptHelper
import com.example.ui.components.ZippLaunchSplash
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.CreateShipmentScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.TrackingScreen
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippTheme
import com.example.util.BarcodeBitmapCache
import com.example.util.ZippNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {
  private val pendingTrackingFromNotification = MutableStateFlow<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ZippNotificationHelper.ensureChannel(this)
    consumeNotificationIntent(intent)
    enableEdgeToEdge()
    val sessionPrefs = SessionPreferences(applicationContext)
    setContent {
      val themeMode by sessionPrefs.themeMode.collectAsStateWithLifecycle(initialValue = 0)
      val darkTheme =
        when (themeMode) {
          1 -> false
          2 -> true
          else -> isSystemInDarkTheme()
        }
      ZippTheme(darkTheme = darkTheme) {
        val pendingTracking by pendingTrackingFromNotification.collectAsStateWithLifecycle()
        ZippRoot(
          pendingNotificationTracking = pendingTracking,
          onConsumedNotificationTracking = { pendingTrackingFromNotification.value = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeNotificationIntent(intent)
  }

  private fun consumeNotificationIntent(intent: Intent?) {
    val tracking = intent?.getStringExtra(ZippNotificationHelper.EXTRA_TRACKING_NUMBER)
    if (!tracking.isNullOrBlank()) {
      pendingTrackingFromNotification.value = tracking
      intent.removeExtra(ZippNotificationHelper.EXTRA_TRACKING_NUMBER)
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW) {
      BarcodeBitmapCache.trim()
    }
  }
}

private data class NavEntry(
  val dest: AppDestination,
  val labelRes: Int,
  val icon: ImageVector,
  val activeIcon: ImageVector,
  val tag: String,
)

private val NAV_ENTRIES = listOf(
  NavEntry(AppDestination.HOME, R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home, "nav_home"),
  NavEntry(AppDestination.TRACK, R.string.nav_track, Icons.Outlined.Search, Icons.Filled.Search, "nav_track"),
  NavEntry(AppDestination.CREATE, R.string.nav_send, Icons.Outlined.AddBox, Icons.Filled.AddBox, "nav_create"),
  NavEntry(AppDestination.ACCOUNT, R.string.nav_account, Icons.Outlined.Person, Icons.Filled.Person, "nav_account"),
)

@Composable
private fun ZippRoot(
  pendingNotificationTracking: String?,
  onConsumedNotificationTracking: () -> Unit,
) {
  val context = LocalContext.current
  val app = context.applicationContext as android.app.Application

  var firebaseUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
  var purgeReady by remember { mutableStateOf(false) }
  var initialBiometricLocked by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    val bio =
      withContext(Dispatchers.IO) {
        val prefs = SessionPreferences(app)
        if (!prefs.accountsPurgedV6.first()) {
          val db = ZippDatabase.getInstance(app)
          val sql = db.openHelper.writableDatabase
          sql.execSQL("DELETE FROM audit_logs")
          sql.execSQL("DELETE FROM offline_queue")
          sql.execSQL("DELETE FROM users")
          sql.execSQL("UPDATE shipments SET ownerUserId = NULL")
          prefs.setCurrentUserId(null)
          prefs.setActiveStaffUserId(null)
          prefs.setPortalAdminPasswordClaimed(false)
          prefs.setAccountsPurgedV6(true)
          runCatching { Firebase.auth.signOut() }
        }
        prefs.biometricLockEnabled.first()
      }
    initialBiometricLocked = bio
    firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    kotlinx.coroutines.delay(380L)
    purgeReady = true
  }

  DisposableEffect(Unit) {
    val authInstance = runCatching { Firebase.auth }.getOrNull()
    val listener = FirebaseAuth.AuthStateListener { auth ->
      if (purgeReady) {
        firebaseUser = auth.currentUser
      }
    }
    authInstance?.addAuthStateListener(listener)
    onDispose { authInstance?.removeAuthStateListener(listener) }
  }

  val activeUser = firebaseUser
  val sessionKey = when {
    !purgeReady -> "loading"
    activeUser != null -> "auth_${activeUser.uid}"
    else -> "signed_out"
  }

  val reduced = LocalReducedMotion.current
  AnimatedContent(
    targetState = sessionKey,
    transitionSpec = {
      if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
      else (fadeIn(tween(300)) + scaleIn(initialScale = 0.96f, animationSpec = tween(300))) togetherWith
        (fadeOut(tween(200)) + scaleOut(targetScale = 1.02f, animationSpec = tween(200)))
    },
    label = "authGateTransition",
  ) { keyVal ->
    if (keyVal == "loading") {
      ZippLaunchSplash()
    } else if (keyVal == "signed_out") {
      val emailOtpClient = remember { HttpEmailOtpClient() }
      OnboardingAuthScreen(
        emailOtpClient = emailOtpClient,
        onAuthSuccess = { signedInUser ->
          firebaseUser = signedInUser
        },
      )
    } else {
      val activeGoogle = firebaseUser
      key(keyVal) {
        val vm: ZippViewModel =
          viewModel(
            key = keyVal,
            factory = viewModelFactory {
              initializer { ZippViewModel(app, authUidKey = keyVal) }
            },
          )
        LaunchedEffect(keyVal) {
          if (activeGoogle != null) {
            vm.syncGoogleUser(activeGoogle)
          }
        }
        LaunchedEffect(pendingNotificationTracking) {
          if (!pendingNotificationTracking.isNullOrBlank()) {
            vm.openTracking(pendingNotificationTracking)
            onConsumedNotificationTracking()
          }
        }
        ZippApp(
          vm = vm,
          initialBiometricLocked = initialBiometricLocked,
          onSignOut = {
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
  initialBiometricLocked: Boolean,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val palette = LocalZippColors.current
  val reduced = LocalReducedMotion.current
  val currentDest by vm.currentDest.collectAsStateWithLifecycle()
  val currentUser by vm.currentUser.collectAsStateWithLifecycle()
  val isCloudSynced by vm.isCloudSynced.collectAsStateWithLifecycle()
  val isInitialSyncPending by vm.isInitialSyncPending.collectAsStateWithLifecycle()
  val cloudSyncError by vm.cloudSyncError.collectAsStateWithLifecycle()
  val activeTracking by vm.activeTracking.collectAsStateWithLifecycle()
  val myShipments by vm.myShipments.collectAsStateWithLifecycle()
  val myNotifications by vm.myNotifications.collectAsStateWithLifecycle()
  val trackedShipment by vm.trackedShipment.collectAsStateWithLifecycle()
  val trackedHistory by vm.trackedHistory.collectAsStateWithLifecycle()
  val activeLockers by vm.activeLockers.collectAsStateWithLifecycle()
  val addressBook by vm.addressBook.collectAsStateWithLifecycle()
  val favoriteLockerCodes by vm.favoriteLockerCodes.collectAsStateWithLifecycle()
  val biometricLockEnabled by vm.biometricLockEnabled.collectAsStateWithLifecycle()
  val monoLogo by vm.monoLabelLogo.collectAsStateWithLifecycle()
  val themeMode by vm.themeMode.collectAsStateWithLifecycle()
  val resendTemplate by vm.resendTemplate.collectAsStateWithLifecycle()
  val customGithubRepo by vm.customGithubRepo.collectAsStateWithLifecycle()
  val updateState by vm.updateState.collectAsStateWithLifecycle()
  val pendingUpdate by vm.pendingUpdateDialog.collectAsStateWithLifecycle()
  val lastCreated by vm.lastCreatedShipment.collectAsStateWithLifecycle()
  val toast by vm.toastMessage.collectAsStateWithLifecycle()
  val busy by vm.busy.collectAsStateWithLifecycle()

  var sessionBiometricUnlocked by remember { mutableStateOf(!initialBiometricLocked) }
  var biometricError by remember { mutableStateOf<String?>(null) }
  val biometricLocked = biometricLockEnabled && !sessionBiometricUnlocked

  LaunchedEffect(biometricLocked) {
    if (biometricLocked && BiometricPromptHelper.isDeviceAuthAvailable(context)) {
      biometricError = null
      BiometricPromptHelper.authenticate(
        context = context,
        onSuccess = {
          sessionBiometricUnlocked = true
          biometricError = null
        },
        onError = { msg -> biometricError = msg },
      )
    }
  }

  // Persistent LazyListStates across bottom tab switches so scroll position never resets
  val homeListState = rememberLazyListState()
  val trackListState = rememberLazyListState()
  val createListState = rememberLazyListState()
  val accountListState = rememberLazyListState()

  pendingUpdate?.let { remoteUpdate ->
    AlertDialog(
      onDismissRequest = { vm.dismissUpdateDialog(remoteUpdate.versionCode) },
      shape = RoundedCornerShape(28.dp),
      icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = ZippOrange) },
      title = { Text("Dostępna nowa wersja Zipp (${remoteUpdate.versionName})") },
      text = { Text(remoteUpdate.notes) },
      confirmButton = {
        Button(
          onClick = { vm.openUpdateDownload(context, remoteUpdate) },
          shape = RoundedCornerShape(999.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
          modifier = Modifier.testTag("update_dialog_confirm"),
        ) {
          Text("Aktualizuj")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { vm.dismissUpdateDialog(remoteUpdate.versionCode) },
          modifier = Modifier.testTag("update_dialog_later"),
        ) {
          Text("Później")
        }
      },
    )
  }

  var askedNotifOnce by remember { mutableStateOf(false) }
  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { /* handled cleanly */ }
  LaunchedEffect(Unit) {
    if (!askedNotifOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      askedNotifOnce = true
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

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

  val unreadCount = remember(myNotifications) { myNotifications.count { !it.isRead } }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = {
        SnackbarHost(snackbarHostState) { data ->
          Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
      },
      bottomBar = {
        if (!useRail) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
          ) {
            Column {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
              NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
              ) {
            NAV_ENTRIES.forEach { item ->
              val selected = currentDest == item.dest
              val iconScale by animateFloatAsState(
                targetValue = if (selected && !reduced) 1.12f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "navIconScale",
              )
              NavigationBarItem(
                selected = selected,
                onClick = { vm.navigate(item.dest) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = ZippOrange,
                    selectedTextColor = palette.orangeFg,
                    indicatorColor = palette.orangeBg,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                icon = {
                  val showBadge = item.dest == AppDestination.ACCOUNT && unreadCount > 0
                  BadgedBox(
                    modifier = Modifier.graphicsLayer {
                      scaleX = iconScale
                      scaleY = iconScale
                    },
                    badge = {
                      if (showBadge) {
                        Badge(containerColor = ZippOrange, contentColor = Color.White) {
                          Text(if (unreadCount > 9) "9+" else "$unreadCount")
                        }
                      }
                    }
                  ) {
                    Icon(if (selected) item.activeIcon else item.icon, contentDescription = null)
                  }
                },
                label = {
                  Text(
                    stringResource(item.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(item.tag),
              )
            }
          }
          }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            NAV_ENTRIES.forEach { item ->
              val selected = currentDest == item.dest
              val iconScale by animateFloatAsState(
                targetValue = if (selected && !reduced) 1.12f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "railIconScale",
              )
              NavigationRailItem(
                selected = selected,
                onClick = { vm.navigate(item.dest) },
                icon = {
                  val showBadge = item.dest == AppDestination.ACCOUNT && unreadCount > 0
                  BadgedBox(
                    modifier = Modifier.graphicsLayer {
                      scaleX = iconScale
                      scaleY = iconScale
                    },
                    badge = {
                      if (showBadge) {
                        Badge(containerColor = ZippOrange, contentColor = Color.White) {
                          Text(if (unreadCount > 9) "9+" else "$unreadCount")
                        }
                      }
                    }
                  ) {
                    Icon(if (selected) item.activeIcon else item.icon, contentDescription = null)
                  }
                },
                label = {
                  Text(
                    stringResource(item.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(item.tag),
              )
            }
          }
        }
        Box(modifier = Modifier.weight(1f)) {
          AnimatedContent(
            targetState = currentDest,
            transitionSpec = {
              if (reduced) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
              } else {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (fadeIn(tween(220)) +
                  slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { dir * it / 10 } +
                  scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                  (fadeOut(tween(140)) +
                    slideOutHorizontally(tween(160)) { -dir * it / 12 } +
                    scaleOut(targetScale = 0.985f, animationSpec = tween(140)))
              }
            },
            label = "mainTabTransition",
          ) { dest ->
            when (dest) {
              AppDestination.HOME ->
                HomeScreen(
                  shipments = myShipments,
                  unreadNotifications = unreadCount,
                  currentUserEmail = currentUser?.email,
                  isLoading = isInitialSyncPending,
                  isCloudSynced = isCloudSynced,
                  onTrackSubmit = vm::openTracking,
                  onCopyCode = { code -> vm.copyText(context, "Kod Zipp", code, "Skopiowano kod $code") },
                  onGoTrack = { vm.navigate(AppDestination.TRACK) },
                  onGoCreate = { vm.navigate(AppDestination.CREATE) },
                  onGoAccount = { vm.navigate(AppDestination.ACCOUNT) },
                  listState = homeListState,
                )

              AppDestination.TRACK ->
                TrackingScreen(
                  activeTracking = activeTracking,
                  allShipments = myShipments,
                  shipment = trackedShipment,
                  history = trackedHistory,
                  monoLogo = monoLogo,
                  currentUserEmail = currentUser?.email,
                  activeLockers = activeLockers,
                  favoriteLockerCodes = favoriteLockerCodes,
                  onToggleFavoriteLocker = vm::toggleFavoriteLocker,
                  onToggleMonoLogo = vm::setMonoLabelLogo,
                  onSearch = vm::setTrackingQuery,
                  onOpenPdf = { s -> vm.exportAndOpenLabelPdf(context, s) },
                  onSharePdf = { s -> vm.exportAndShareLabelPdf(context, s) },
                  onShareStatus = { s -> vm.shareShipmentSummary(context, s) },
                  onResend = vm::startResend,
                  onOpenLockerRemotely = vm::openLockerRemotely,
                  onExtendPickupDeadline = vm::extendLockerPickupDeadline,
                  onRedirectShipment = vm::redirectShipment,
                  onCopied = vm::showToast,
                  listState = trackListState,
                )

              AppDestination.CREATE ->
                CreateShipmentScreen(
                  currentUser = currentUser,
                  savedShipments = myShipments,
                  addressBook = addressBook,
                  activeLockers = activeLockers,
                  favoriteLockerCodes = favoriteLockerCodes,
                  onToggleFavoriteLocker = vm::toggleFavoriteLocker,
                  resendTemplate = resendTemplate,
                  onConsumeResendTemplate = vm::consumeResendTemplate,
                  busy = busy,
                  lastCreated = lastCreated,
                  monoLogo = monoLogo,
                  onSubmit = vm::createShipment,
                  onResetCreated = vm::clearLastCreated,
                  onOpenTracking = vm::openTracking,
                  onOpenPdf = { s -> vm.exportAndOpenLabelPdf(context, s) },
                  onSharePdf = { s -> vm.exportAndShareLabelPdf(context, s) },
                  listState = createListState,
                )

              AppDestination.ACCOUNT ->
                AccountScreen(
                  currentUser = currentUser,
                  shipments = myShipments,
                  notifications = myNotifications,
                  addressBook = addressBook,
                  onSaveAddressBookEntry = vm::saveAddressBookEntry,
                  onDeleteAddressBookEntry = vm::deleteAddressBookEntry,
                  biometricLockEnabled = biometricLockEnabled,
                  onSetBiometricLockEnabled = { enabled ->
                    sessionBiometricUnlocked = true
                    vm.setBiometricLockEnabled(enabled)
                  },
                  onBiometricMessage = vm::showToast,
                  monoLogo = monoLogo,
                  onToggleMonoLogo = vm::setMonoLabelLogo,
                  themeMode = themeMode,
                  onSetThemeMode = vm::setThemeMode,
                  isCloudSynced = isCloudSynced,
                  cloudSyncError = cloudSyncError,
                  onRetryCloudSync = vm::retryCloudSync,
                  activeGithubRepo = vm.activeGithubRepo(customGithubRepo),
                  updateState = updateState,
                  onSaveGithubRepo = vm::saveGithubRepo,
                  onCheckUpdates = { vm.checkForUpdates(manual = true) },
                  onDownloadUpdate = { update -> vm.openUpdateDownload(context, update) },
                  onOpenDownloadSite = { vm.openDownloadWebsite(context) },
                  onSignOutComplete = onSignOut,
                  onMarkAllRead = vm::markAllNotificationsRead,
                  onMarkNotificationRead = vm::markNotificationRead,
                  onSendCheckNotification = { vm.sendCheckNotification(context) },
                  onOpenTracking = vm::openTracking,
                  listState = accountListState,
                )
            }
          }
        }
      }
    }

    if (biometricLocked) {
      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
      ) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = palette.orangeBg,
              modifier = Modifier.size(72.dp),
            ) {
              Icon(
                Icons.Outlined.Fingerprint,
                contentDescription = null,
                tint = ZippOrange,
                modifier = Modifier.padding(16.dp),
              )
            }
            Text(
              "Aplikacja Zipp zablokowana",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
            )
            Text(
              "Potwierdź tożsamość odciskiem palca, twarzą lub kodem PIN, aby uzyskać dostęp do paczek i kodów odbioru.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            if (biometricError != null) {
              Text(
                biometricError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = palette.dangerFg,
                textAlign = TextAlign.Center,
              )
            }
            Spacer(Modifier.height(4.dp))
            Button(
              onClick = {
                biometricError = null
                BiometricPromptHelper.authenticate(
                  context = context,
                  onSuccess = {
                    sessionBiometricUnlocked = true
                    biometricError = null
                  },
                  onError = { msg -> biometricError = msg },
                )
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("biometric_unlock_button"),
            ) {
              Text("Odblokuj Zipp")
            }
            OutlinedButton(
              onClick = { GoogleAuthHelper.signOut(credentialManager, scope, onSignOut) },
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("biometric_sign_out_button"),
            ) {
              Text("Wyloguj się")
            }
          }
        }
      }
    }
  }
}
