package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.NotificationEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.local.UserEntity
import com.example.data.local.ZippDatabase
import com.example.data.model.ShipmentStatus
import com.example.data.model.UserRole
import com.example.data.repository.CreateShipmentInput
import com.example.data.repository.ZippRepository
import com.example.util.AppUpdateChecker
import com.example.util.BarcodeBitmapCache
import com.example.util.PdfLabelGenerator
import com.example.util.RemoteAppUpdate
import com.example.util.UpdateCheckState
import com.example.util.ZippFormatters
import com.example.util.ZippNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class AppDestination(val route: String) {
  HOME("home"),
  TRACK("track"),
  CREATE("create"),
  ACCOUNT("account"),
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ZippViewModel @JvmOverloads constructor(
  application: Application,
  private val authUidKey: String = "",
) : AndroidViewModel(application) {
  private val db = ZippDatabase.getInstance(application)
  private val prefs = SessionPreferences(application)
  val repository = ZippRepository(application, db, prefs)
  private val cloudRepo = FirestoreSyncRepository(application)

  private val _currentUser = MutableStateFlow<UserEntity?>(null)
  val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

  private val _isCloudSynced = MutableStateFlow(false)
  val isCloudSynced: StateFlow<Boolean> = _isCloudSynced.asStateFlow()

  private val _isInitialSyncPending = MutableStateFlow(true)
  val isInitialSyncPending: StateFlow<Boolean> = _isInitialSyncPending.asStateFlow()

  private val _cloudSyncError = MutableStateFlow<String?>(null)
  val cloudSyncError: StateFlow<String?> = _cloudSyncError.asStateFlow()

  private var lastFirebaseUser: FirebaseUser? = null
  private val attemptedAutoUploads: MutableSet<String> =
    java.util.Collections.synchronizedSet(mutableSetOf())

  private var ensureProfileJob: Job? = null
  private var cloudSyncJob: Job? = null
  private var profileSyncJob: Job? = null

  private val _currentDest = MutableStateFlow(AppDestination.HOME)
  val currentDest: StateFlow<AppDestination> = _currentDest.asStateFlow()

  private val _activeTracking = MutableStateFlow("")
  val activeTracking: StateFlow<String> = _activeTracking.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  private val _busy = MutableStateFlow(false)
  val busy: StateFlow<Boolean> = _busy.asStateFlow()

  private val _lastCreatedShipment = MutableStateFlow<ShipmentEntity?>(null)
  val lastCreatedShipment: StateFlow<ShipmentEntity?> = _lastCreatedShipment.asStateFlow()

  private val shipments: StateFlow<List<ShipmentEntity>> =
    repository.shipments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val notifications: StateFlow<List<NotificationEntity>> =
    repository.notifications.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  /** Shipments strictly belonging to the signed-in customer account/email. */
  val myShipments: StateFlow<List<ShipmentEntity>> =
    combine(shipments, _currentUser) { all, user ->
      if (user == null) {
        emptyList()
      } else {
        all.filter { s ->
          s.ownerUserId == user.id ||
            (user.email.isNotBlank() &&
              (s.senderEmail.equals(user.email, ignoreCase = true) ||
                s.recipientEmail.equals(user.email, ignoreCase = true)))
        }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  /** Notifications strictly belonging to the signed-in customer account or their shipments. */
  val myNotifications: StateFlow<List<NotificationEntity>> =
    combine(notifications, myShipments, _currentUser) { allNotifs, userShipments, user ->
      if (user == null) {
        emptyList()
      } else {
        val myTrackings = userShipments.map { it.trackingNumber }.toSet()
        allNotifs.filter { n ->
          n.userId == user.id || n.trackingNumber in myTrackings
        }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val monoLabelLogo: StateFlow<Boolean> =
    prefs.monoLabelLogo.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val customGithubRepo: StateFlow<String> =
    prefs.githubRepo.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val themeMode: StateFlow<Int> =
    prefs.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  private val _resendTemplate = MutableStateFlow<ShipmentEntity?>(null)
  val resendTemplate: StateFlow<ShipmentEntity?> = _resendTemplate.asStateFlow()

  private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
  val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

  private val _pendingUpdateDialog = MutableStateFlow<RemoteAppUpdate?>(null)
  val pendingUpdateDialog: StateFlow<RemoteAppUpdate?> = _pendingUpdateDialog.asStateFlow()

  val trackedShipment: StateFlow<ShipmentEntity?> =
    _activeTracking
      .flatMapLatest { t -> if (t.isBlank()) flowOf(null) else repository.observeShipment(t) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val trackedHistory: StateFlow<List<StatusHistoryEntity>> =
    trackedShipment
      .flatMapLatest { s -> if (s == null) flowOf(emptyList()) else repository.observeHistory(s.trackingNumber) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    ZippNotificationHelper.ensureChannel(application)
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        repository.purgeLegacyDemoData()
      }
      _currentUser.value = repository.getCurrentUser()
    }
    viewModelScope.launch {
      myShipments.collect { list ->
        if (list.isNotEmpty()) {
          withContext(Dispatchers.Default) {
            list.take(3).forEach { s ->
              runCatching { BarcodeBitmapCache.getCode128(s.trackingNumber) }
              runCatching { BarcodeBitmapCache.getQr(s.trackingNumber) }
            }
          }
        }
      }
    }
    viewModelScope.launch {
      checkForUpdates(manual = false)
    }
  }

  fun retryCloudSync() {
    val user = lastFirebaseUser ?: runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
    attemptedAutoUploads.clear()
    _cloudSyncError.value = null
    syncGoogleUser(user)
  }

  fun syncGoogleUser(firebaseUser: FirebaseUser) {
    lastFirebaseUser = firebaseUser
    ensureProfileJob?.cancel()
    ensureProfileJob =
      viewModelScope.launch {
        _cloudSyncError.value = null
        // Guarantee email & verification claims are hydrated for both Google and e-mail/password accounts.
        val resolvedUser =
          if (firebaseUser.email.isNullOrBlank() || !firebaseUser.isEmailVerified) {
            runCatching {
              firebaseUser.reload().await()
              firebaseUser.getIdToken(true).await()
              Firebase.auth.currentUser ?: firebaseUser
            }.getOrDefault(firebaseUser)
          } else {
            firebaseUser
          }
        lastFirebaseUser = resolvedUser

        val retryDelays = listOf(0L, 1000L, 2200L)
        var cloudProfile: com.example.data.firebase.CloudUserProfile? = null
        var lastError: Throwable? = null

        for (waitMs in retryDelays) {
          if (waitMs > 0L) delay(waitMs)
          val result = cloudRepo.ensureUserProfile(resolvedUser)
          if (result.isSuccess) {
            cloudProfile = result.getOrNull()
            lastError = null
            break
          } else {
            lastError = result.exceptionOrNull()
          }
        }

        _isCloudSynced.value = cloudProfile != null
        _isInitialSyncPending.value = false
        _cloudSyncError.value =
          if (cloudProfile != null) null
          else lastError?.let { FirestoreSyncRepository.formatFirestoreErrorPl(it) }
            ?: "Nie udało się połączyć z bazą Zipp."

        val isBootstrapAdmin =
          resolvedUser.isEmailVerified && FirestoreSyncRepository.isBootstrapAdminEmail(resolvedUser.email)
        val parsedRole =
          cloudProfile?.role?.let { raw -> enumValues<UserRole>().firstOrNull { it.name == raw } }
            ?: if (isBootstrapAdmin) UserRole.ADMIN else UserRole.CUSTOMER
        val local =
          repository.upsertGoogleUser(
            fullName = cloudProfile?.fullName?.ifBlank { resolvedUser.displayName.orEmpty() }
              ?: resolvedUser.displayName.orEmpty(),
            email = resolvedUser.email.orEmpty(),
            cloudRole = parsedRole,
            canSort = cloudProfile?.canSort ?: isBootstrapAdmin,
            canDeliver = cloudProfile?.canDeliver ?: isBootstrapAdmin,
            isAdminFlag = cloudProfile?.adminAccess ?: isBootstrapAdmin,
            accountActive = cloudProfile?.accountActive ?: true,
          )
        _currentUser.value = local

        profileSyncJob?.cancel()
        profileSyncJob =
          viewModelScope.launch {
            cloudRepo.observeMyProfile(
              uid = resolvedUser.uid,
              onError = { msg -> _cloudSyncError.value = msg },
            ).collect { liveProfile ->
              if (liveProfile != null) {
                _isCloudSynced.value = true
                _cloudSyncError.value = null
                val liveRole =
                  enumValues<UserRole>().firstOrNull { it.name == liveProfile.role } ?: UserRole.CUSTOMER
                val syncedLocal =
                  repository.upsertGoogleUser(
                    fullName = liveProfile.fullName.ifBlank { resolvedUser.displayName.orEmpty() },
                    email = resolvedUser.email.orEmpty(),
                    cloudRole = liveRole,
                    canSort = liveProfile.canSort,
                    canDeliver = liveProfile.canDeliver,
                    isAdminFlag = liveProfile.adminAccess,
                    accountActive = liveProfile.accountActive,
                  )
                _currentUser.value = syncedLocal
              }
            }
          }

        cloudSyncJob?.cancel()
        cloudSyncJob =
          viewModelScope.launch {
            cloudRepo.observeMySharedShipments(
              uid = resolvedUser.uid,
              email = resolvedUser.email.orEmpty(),
              isEmailVerified = resolvedUser.isEmailVerified,
              onError = { msg -> _cloudSyncError.value = msg },
            ).collect { snapshot ->
              val cloudList = snapshot.items
              val activeLocal = _currentUser.value ?: local
              repository.upsertCloudShipments(
                cloudList = cloudList,
                localUser = activeLocal,
                firebaseUid = resolvedUser.uid,
              )

              val cloudTrackings = cloudList.map { it.trackingNumber }.toSet()
              val pendingUploads = prefs.pendingUploadTrackings.first()

              // Any tracking that is already confirmed in Firestore leaves the pending upload queue.
              pendingUploads.filter { it in cloudTrackings }.forEach { synced ->
                prefs.removePendingUploadTracking(synced)
              }

              // Retry ONLY parcels explicitly created locally while offline / failed to upload.
              val myEmail = resolvedUser.email.orEmpty().trim()
              val remainingPending = pendingUploads - cloudTrackings
              if (remainingPending.isNotEmpty()) {
                val unsyncedLocal =
                  withContext(Dispatchers.IO) {
                    repository.shipments.first().filter { s ->
                      s.trackingNumber in remainingPending &&
                        s.trackingNumber !in attemptedAutoUploads &&
                        (s.ownerUserId == activeLocal.id ||
                          (myEmail.isNotBlank() && s.senderEmail.equals(myEmail, ignoreCase = true)))
                    }
                  }
                if (unsyncedLocal.isNotEmpty()) {
                  launch(Dispatchers.IO) {
                    unsyncedLocal.forEach { pending ->
                      attemptedAutoUploads.add(pending.trackingNumber)
                      cloudRepo.syncSharedShipment(pending, isStaffUpdate = false)
                        .onSuccess {
                          prefs.removePendingUploadTracking(pending.trackingNumber)
                        }
                        .onFailure { err ->
                          attemptedAutoUploads.remove(pending.trackingNumber)
                          _cloudSyncError.value = FirestoreSyncRepository.formatFirestoreErrorPl(err)
                        }
                    }
                  }
                }
              }

              // Authoritative server snapshot: permanently prune local parcels deleted in Firestore!
              if (snapshot.isFromServer && !snapshot.hasError) {
                val deletedLocals =
                  withContext(Dispatchers.IO) {
                    repository.shipments.first().filter { s ->
                      val belongsToMe =
                        s.ownerUserId == activeLocal.id ||
                          (myEmail.isNotBlank() &&
                            (s.senderEmail.equals(myEmail, ignoreCase = true) ||
                              s.recipientEmail.equals(myEmail, ignoreCase = true)))
                      belongsToMe &&
                        s.trackingNumber !in cloudTrackings &&
                        s.trackingNumber !in remainingPending
                    }
                  }
                if (deletedLocals.isNotEmpty()) {
                  val deletedIds = deletedLocals.map { it.trackingNumber }.toSet()
                  withContext(Dispatchers.IO) {
                    deletedIds.forEach { tracking ->
                      repository.deleteLocalShipmentByTracking(tracking)
                    }
                  }
                  if (_activeTracking.value in deletedIds) {
                    _activeTracking.value = ""
                  }
                  if (_lastCreatedShipment.value?.trackingNumber in deletedIds) {
                    _lastCreatedShipment.value = null
                  }
                }
              }
            }
          }
      }
  }

  fun navigate(dest: AppDestination) {
    _currentDest.value = dest
  }

  fun openTracking(trackingNumber: String) {
    _activeTracking.value = trackingNumber.filter { it.isDigit() }.ifEmpty { trackingNumber.trim() }
    _currentDest.value = AppDestination.TRACK
  }

  fun setTrackingQuery(trackingNumber: String) {
    _activeTracking.value = trackingNumber.filter { it.isDigit() }.ifEmpty { trackingNumber.trim() }
  }

  fun showToast(message: String) {
    _toastMessage.value = message
  }

  fun clearToast() {
    _toastMessage.value = null
  }

  fun clearLastCreated() {
    _lastCreatedShipment.value = null
  }

  fun onSignedOut() {
    ensureProfileJob?.cancel()
    ensureProfileJob = null
    profileSyncJob?.cancel()
    profileSyncJob = null
    cloudSyncJob?.cancel()
    cloudSyncJob = null
    lastFirebaseUser = null
    attemptedAutoUploads.clear()
    _isCloudSynced.value = false
    _isInitialSyncPending.value = true
    _cloudSyncError.value = null
    viewModelScope.launch {
      repository.logout()
      _currentUser.value = null
      _currentDest.value = AppDestination.HOME
    }
  }

  fun createShipment(input: CreateShipmentInput) {
    viewModelScope.launch {
      _busy.value = true
      withContext(Dispatchers.IO) {
        repository.createShipment(input, _currentUser.value)
      }
        .onSuccess { saved ->
          _lastCreatedShipment.value = saved
          _activeTracking.value = saved.trackingNumber
          _toastMessage.value = "Utworzono przesyłkę ${saved.trackingNumber}."
          val hasFirebaseSession = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
          if (hasFirebaseSession) {
            prefs.addPendingUploadTracking(saved.trackingNumber)
            launch(Dispatchers.IO) {
              cloudRepo.syncSharedShipment(saved, isStaffUpdate = false)
                .onSuccess {
                  prefs.removePendingUploadTracking(saved.trackingNumber)
                }
                .onFailure { err ->
                  val formatted = FirestoreSyncRepository.formatFirestoreErrorPl(err)
                  _cloudSyncError.value = formatted
                  _toastMessage.value = "Zapisano lokalnie, ale brak synchronizacji: $formatted"
                }
            }
          }
        }
        .onFailure { _toastMessage.value = it.message ?: "Nie udało się utworzyć przesyłki." }
      _busy.value = false
    }
  }

  fun setMonoLabelLogo(mono: Boolean) {
    viewModelScope.launch { prefs.setMonoLabelLogo(mono) }
  }

  fun setThemeMode(mode: Int) {
    viewModelScope.launch { prefs.setThemeMode(mode) }
  }

  fun startResend(shipment: ShipmentEntity) {
    _lastCreatedShipment.value = null
    _resendTemplate.value = shipment
    _currentDest.value = AppDestination.CREATE
  }

  fun consumeResendTemplate() {
    _resendTemplate.value = null
  }

  fun copyText(context: Context, label: String, value: String, toast: String) {
    ZippFormatters.copyToClipboard(context, label, value)
    _toastMessage.value = toast
  }

  fun shareShipmentSummary(context: Context, shipment: ShipmentEntity) {
    val st = runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
    val summary = ZippFormatters.buildTrackingShareText(shipment, st)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Przesyłka Zipp ${shipment.trackingNumber}")
        putExtra(Intent.EXTRA_TEXT, summary)
      }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Udostępnij status przesyłki"))
    }.onFailure {
      _toastMessage.value = "Brak aplikacji do udostępniania tekstu."
    }
  }

  fun markAllNotificationsRead() {
    viewModelScope.launch { withContext(Dispatchers.IO) { repository.markAllNotificationsRead() } }
  }

  fun markNotificationRead(id: Long) {
    viewModelScope.launch { withContext(Dispatchers.IO) { repository.markNotificationRead(id) } }
  }

  fun sendCheckNotification(context: Context) {
    val ok = ZippNotificationHelper.sendCheckNotification(context)
    _toastMessage.value =
      if (ok) "Wysłano testowe powiadomienie systemowe."
      else "Najpierw włącz powiadomienia systemowe Android."
  }

  fun activeGithubRepo(storedCustom: String): String =
    storedCustom.ifBlank { BuildConfig.GITHUB_REPO }

  fun saveGithubRepo(rawInput: String) {
    val normalized = AppUpdateChecker.normalizeRepoSlug(rawInput)
    if (rawInput.isNotBlank() && normalized.isBlank()) {
      _toastMessage.value = "Podaj repozytorium w formacie: login/nazwa-repo"
      return
    }
    viewModelScope.launch {
      prefs.setGithubRepo(normalized)
      _toastMessage.value =
        if (normalized.isNotBlank()) "Zapisano źródło aktualizacji: $normalized"
        else "Przywrócono domyślne źródło aktualizacji."
      checkForUpdates(manual = true)
    }
  }

  fun checkForUpdates(manual: Boolean) {
    viewModelScope.launch {
      val stored = prefs.githubRepo.first()
      val slug = activeGithubRepo(stored)
      if (slug.isBlank()) {
        _updateState.value = UpdateCheckState.NotConfigured
        if (manual) {
          _toastMessage.value = "Wpisz najpierw swoje repozytorium GitHub (login/repo)."
        }
        return@launch
      }
      _updateState.value = UpdateCheckState.Checking
      val result =
        AppUpdateChecker.check(
          rawRepoSlug = slug,
          currentVersionCode = BuildConfig.VERSION_CODE,
          currentVersionName = BuildConfig.VERSION_NAME,
        )
      _updateState.value = result
      when (result) {
        is UpdateCheckState.UpdateAvailable -> {
          val dismissed = prefs.dismissedUpdateCode.first()
          if (manual || result.update.versionCode > dismissed) {
            _pendingUpdateDialog.value = result.update
          }
        }
        is UpdateCheckState.UpToDate -> {
          if (manual) _toastMessage.value = "Masz najnowszą wersję Zipp (${result.versionName})."
        }
        is UpdateCheckState.Error -> {
          if (manual) _toastMessage.value = result.messagePl
        }
        else -> Unit
      }
    }
  }

  fun dismissUpdateDialog(versionCode: Int) {
    _pendingUpdateDialog.value = null
    viewModelScope.launch { prefs.setDismissedUpdateCode(versionCode) }
  }

  fun openUpdateDownload(context: Context, update: RemoteAppUpdate) {
    _pendingUpdateDialog.value = null
    val opened = AppUpdateChecker.openDownload(context, update.apkUrl)
    if (!opened) {
      _toastMessage.value = "Nie udało się otworzyć pobierania aktualizacji."
    }
  }

  fun openDownloadWebsite(context: Context) {
    val slug = activeGithubRepo(customGithubRepo.value)
    val url = AppUpdateChecker.buildDownloadPageUrl(slug)
    if (url.isBlank() || !AppUpdateChecker.openDownload(context, url)) {
      _toastMessage.value = "Najpierw ustaw repozytorium GitHub w sekcji Aktualizacje."
    }
  }

  fun exportAndShareLabelPdf(context: Context, shipment: ShipmentEntity) {
    viewModelScope.launch {
      runCatching {
        val file =
          withContext(Dispatchers.IO) {
            PdfLabelGenerator.generateLabelPdf(
              context = context,
              shipment = shipment,
              monoLogo = monoLabelLogo.value,
            )
          }
        PdfLabelGenerator.sharePdf(context, file)
      }.onFailure {
        _toastMessage.value = "Nie udało się wygenerować PDF: ${it.message}"
      }
    }
  }

  fun exportAndOpenLabelPdf(context: Context, shipment: ShipmentEntity) {
    viewModelScope.launch {
      runCatching {
        val file =
          withContext(Dispatchers.IO) {
            PdfLabelGenerator.generateLabelPdf(
              context = context,
              shipment = shipment,
              monoLogo = monoLabelLogo.value,
            )
          }
        val opened = PdfLabelGenerator.openPdf(context, file)
        if (!opened) PdfLabelGenerator.sharePdf(context, file)
      }.onFailure {
        _toastMessage.value = "Błąd zapisu pliku PDF: ${it.message}"
      }
    }
  }
}
