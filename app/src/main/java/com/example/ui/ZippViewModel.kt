package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.AuditLogEntity
import com.example.data.local.HubEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.local.UserEntity
import com.example.data.local.ZippDatabase
import com.example.data.model.ShipmentStatus
import com.example.data.model.UserRole
import com.example.data.repository.CreateShipmentInput
import com.example.data.repository.ZippRepository
import com.example.util.PdfLabelGenerator
import com.example.util.ZippFormatters
import com.example.util.ZippNotificationHelper
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppDestination(val route: String) {
  HOME("home"),
  TRACK("track"),
  CREATE("create"),
  PORTAL("portal"),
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

  val shipments: StateFlow<List<ShipmentEntity>> =
    repository.shipments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val hubs: StateFlow<List<HubEntity>> =
    repository.hubs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val users: StateFlow<List<UserEntity>> =
    repository.users.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeCouriers: StateFlow<List<UserEntity>> =
    repository.activeCouriers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val auditLogs: StateFlow<List<AuditLogEntity>> =
    repository.auditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val notifications: StateFlow<List<NotificationEntity>> =
    repository.notifications.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  /** Shipments strictly belonging to the signed-in user's account/email (sent, received, or owned). */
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

  /** Notifications strictly belonging to the signed-in user's account or their shipments. */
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

  val offlineQueue: StateFlow<List<OfflineQueueEntity>> =
    repository.offlineQueue.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val payments: StateFlow<List<PaymentEntity>> =
    repository.payments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val adminCount: StateFlow<Int> =
    repository.adminCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val courierOfflineMode: StateFlow<Boolean> =
    prefs.courierOfflineMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val monoLabelLogo: StateFlow<Boolean> =
    prefs.monoLabelLogo.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  private val _isLocalStaffSession = MutableStateFlow(false)
  val isLocalStaffSession: StateFlow<Boolean> = _isLocalStaffSession.asStateFlow()

  val trackedShipment: StateFlow<ShipmentEntity?> =
    _activeTracking
      .flatMapLatest { t -> if (t.isBlank()) flowOf(null) else repository.observeShipment(t) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val trackedHistory: StateFlow<List<StatusHistoryEntity>> =
    trackedShipment
      .flatMapLatest { s -> if (s == null) flowOf(emptyList()) else repository.observeHistory(s.trackingNumber) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val trackedPayment: StateFlow<PaymentEntity?> =
    trackedShipment
      .flatMapLatest { s -> if (s == null) flowOf(null) else repository.observePayment(s.trackingNumber) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  init {
    ZippNotificationHelper.ensureChannel(application)
    viewModelScope.launch {
      repository.purgeLegacyDemoData()
      _currentUser.value = repository.getCurrentUser()
    }
  }

  fun syncGoogleUser(firebaseUser: FirebaseUser) {
    viewModelScope.launch {
      val cloudProfile = cloudRepo.ensureUserProfile(firebaseUser).getOrNull()
      val role =
        cloudProfile?.role?.let { raw -> UserRole.entries.firstOrNull { it.name == raw } }
          ?: if (firebaseUser.isEmailVerified && firebaseUser.email.equals("polsatsejmwojtaszko1@gmail.com", true)) {
            UserRole.ADMIN
          } else {
            UserRole.CUSTOMER
          }
      val local =
        repository.upsertGoogleUser(
          fullName = cloudProfile?.fullName?.ifBlank { firebaseUser.displayName.orEmpty() }
            ?: firebaseUser.displayName.orEmpty(),
          email = firebaseUser.email.orEmpty(),
          cloudRole = role,
        )
      _isLocalStaffSession.value = false
      _currentUser.value = local
    }
  }

  fun attachLocalStaffUser(user: UserEntity) {
    _isLocalStaffSession.value = true
    _currentUser.value = user
    _currentDest.value = AppDestination.PORTAL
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

  fun clearToast() {
    _toastMessage.value = null
  }

  fun clearLastCreated() {
    _lastCreatedShipment.value = null
  }

  fun registerEmployee(
    fullName: String,
    username: String,
    email: String,
    phone: String,
    password: String,
    requestedRole: UserRole,
    assignedHubId: Long? = null,
  ) {
    val creator = _currentUser.value ?: return
    viewModelScope.launch {
      _busy.value = true
      withContext(Dispatchers.IO) {
        repository.registerUser(
          fullName = fullName,
          email = email,
          phone = phone,
          password = password,
          requestedRole = requestedRole,
          creator = creator,
          assignedHubId = assignedHubId,
          username = username,
        )
      }
        .onSuccess {
          val loginHint = if (it.username.isNotBlank()) "login: ${it.username}" else it.email
          _toastMessage.value = "Utworzono konto: $loginHint"
        }
        .onFailure { _toastMessage.value = it.message ?: "Nie udało się utworzyć konta." }
      _busy.value = false
    }
  }

  fun onSignedOut() {
    viewModelScope.launch {
      repository.logout()
      _isLocalStaffSession.value = false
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
          launch(Dispatchers.IO) { cloudRepo.syncShipment(saved) }
        }
        .onFailure { _toastMessage.value = it.message ?: "Nie udało się utworzyć przesyłki." }
      _busy.value = false
    }
  }

  fun updateShipmentStatus(
    trackingNumber: String,
    newStatus: ShipmentStatus,
    locationText: String,
    note: String,
    hubId: Long? = null,
    useOfflineQueue: Boolean = false,
  ) {
    val actor = _currentUser.value ?: run {
      _toastMessage.value = "Zaloguj się jako pracownik Zipp."
      return
    }
    viewModelScope.launch {
      _busy.value = true
      withContext(Dispatchers.IO) {
        repository.updateShipmentStatus(
          actor = actor,
          trackingOrId = trackingNumber,
          newStatus = newStatus,
          locationText = locationText,
          note = note,
          hubId = hubId,
          offlineMode = useOfflineQueue,
        )
      }
        .onSuccess { updated ->
          _toastMessage.value =
            if (useOfflineQueue) "Zapisano w kolejce offline."
            else "Status zmieniony na: ${newStatus.labelPl}."
          if (!useOfflineQueue) launch(Dispatchers.IO) { cloudRepo.syncShipment(updated) }
        }
        .onFailure { _toastMessage.value = it.message ?: "Błąd zmiany statusu." }
      _busy.value = false
    }
  }

  fun assignCourier(trackingNumber: String, courier: UserEntity) {
    val actor = _currentUser.value ?: return
    viewModelScope.launch {
      withContext(Dispatchers.IO) { repository.assignCourier(actor, trackingNumber, courier) }
        .onSuccess { _toastMessage.value = "Przypisano kuriera: ${courier.fullName}." }
        .onFailure { _toastMessage.value = it.message ?: "Błąd przypisywania kuriera." }
    }
  }

  fun attachPhysicalLabel(context: Context, shipment: ShipmentEntity) {
    val actor = _currentUser.value ?: run {
      _toastMessage.value = "Zaloguj się jako pracownik Zipp."
      return
    }
    viewModelScope.launch {
      _busy.value = true
      withContext(Dispatchers.IO) { repository.markPhysicalLabelAttached(actor, shipment.trackingNumber) }
        .onSuccess { updated ->
          _toastMessage.value = "Oznaczono etykietę fizyczną jako naklejoną."
          launch(Dispatchers.IO) { cloudRepo.syncShipment(updated) }
          exportAndOpenLabelPdf(context, updated)
        }
        .onFailure { _toastMessage.value = it.message ?: "Nie udało się oznaczyć etykiety." }
      _busy.value = false
    }
  }

  fun updateUserPermissions(targetId: Long, role: UserRole, isActive: Boolean, hubId: Long?) {
    val admin = _currentUser.value ?: return
    viewModelScope.launch {
      withContext(Dispatchers.IO) { repository.updateUserRoleAndStatus(admin, targetId, role, isActive, hubId) }
        .onSuccess { _toastMessage.value = "Zaktualizowano uprawnienia." }
        .onFailure { _toastMessage.value = it.message ?: "Błąd zapisu uprawnień." }
    }
  }

  fun deleteShipment(trackingNumber: String) {
    val admin = _currentUser.value ?: return
    viewModelScope.launch {
      _busy.value = true
      withContext(Dispatchers.IO) { repository.deleteShipment(admin, trackingNumber) }
        .onSuccess {
          if (_activeTracking.value == trackingNumber) _activeTracking.value = ""
          if (_lastCreatedShipment.value?.trackingNumber == trackingNumber) _lastCreatedShipment.value = null
          _toastMessage.value = "Usunięto przesyłkę ${ZippFormatters.groupTracking(trackingNumber)}."
          launch(Dispatchers.IO) { cloudRepo.deleteShipment(trackingNumber) }
        }
        .onFailure { _toastMessage.value = it.message ?: "Nie udało się usunąć przesyłki." }
      _busy.value = false
    }
  }

  fun createHub(code: String, name: String, city: String, address: String, region: String) {
    val admin = _currentUser.value ?: return
    viewModelScope.launch {
      withContext(Dispatchers.IO) { repository.createHub(admin, code, name, city, address, region) }
        .onSuccess { _toastMessage.value = "Dodano oddział ${it.code}." }
        .onFailure { _toastMessage.value = it.message ?: "Nie udało się dodać oddziału." }
    }
  }

  fun setCourierOfflineMode(enabled: Boolean) {
    viewModelScope.launch {
      prefs.setCourierOfflineMode(enabled)
      _toastMessage.value = if (enabled) "Tryb offline aktywny." else "Tryb online aktywny."
    }
  }

  fun syncOfflineQueue() {
    val actor = _currentUser.value ?: return
    viewModelScope.launch {
      _busy.value = true
      val synced = withContext(Dispatchers.IO) { repository.flushOfflineQueue(actor) }
      _toastMessage.value =
        if (synced > 0) "Zsynchronizowano $synced zmian z kolejki."
        else "Kolejka offline jest pusta."
      _busy.value = false
    }
  }

  fun setMonoLabelLogo(mono: Boolean) {
    viewModelScope.launch { prefs.setMonoLabelLogo(mono) }
  }

  fun markAllNotificationsRead() {
    viewModelScope.launch { withContext(Dispatchers.IO) { repository.markAllNotificationsRead() } }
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
