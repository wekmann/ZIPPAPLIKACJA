package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CloudUserProfile
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.AuditLogEntity
import com.example.data.local.HubEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.local.UserEntity
import com.example.data.local.ZippDatabase
import com.example.data.model.ShipmentStatus
import com.example.data.model.UserRole
import com.example.data.repository.StaffLoginOutcome
import com.example.data.repository.ZippRepository
import com.example.util.PdfLabelGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StaffPortalViewModel @JvmOverloads constructor(
  application: Application,
) : AndroidViewModel(application) {
  private val db = ZippDatabase.getInstance(application)
  private val prefs = SessionPreferences(application)
  private val repository = ZippRepository(application, db, prefs)
  private val cloudRepo = FirestoreSyncRepository(application)

  val portalAdminClaimed: StateFlow<Boolean> =
    prefs.portalAdminPasswordClaimed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val courierOfflineMode: StateFlow<Boolean> =
    prefs.courierOfflineMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val monoLogo: StateFlow<Boolean> =
    prefs.monoLabelLogo.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val allShipments: StateFlow<List<ShipmentEntity>> =
    repository.shipments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allUsers: StateFlow<List<UserEntity>> =
    repository.users.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeCouriers: StateFlow<List<UserEntity>> =
    repository.activeCouriers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val hubs: StateFlow<List<HubEntity>> =
    repository.hubs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val auditLogs: StateFlow<List<AuditLogEntity>> =
    repository.auditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val offlineQueue: StateFlow<List<OfflineQueueEntity>> =
    repository.offlineQueue.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _cloudUsers = MutableStateFlow<List<CloudUserProfile>>(emptyList())
  val cloudUsers: StateFlow<List<CloudUserProfile>> = _cloudUsers.asStateFlow()

  private val _staffUser = MutableStateFlow<UserEntity?>(null)
  val staffUser: StateFlow<UserEntity?> = _staffUser.asStateFlow()

  private val _pendingPasswordSetupUser = MutableStateFlow<UserEntity?>(null)
  val pendingPasswordSetupUser: StateFlow<UserEntity?> = _pendingPasswordSetupUser.asStateFlow()

  private val _selectedTracking = MutableStateFlow<String?>(null)
  val selectedTracking: StateFlow<String?> = _selectedTracking.asStateFlow()

  val selectedShipment: StateFlow<ShipmentEntity?> =
    _selectedTracking
      .flatMapLatest { t -> if (t.isNullOrBlank()) flowOf(null) else repository.observeShipment(t) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val selectedHistory: StateFlow<List<StatusHistoryEntity>> =
    selectedShipment
      .flatMapLatest { s -> if (s == null) flowOf(emptyList()) else repository.observeHistory(s.trackingNumber) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _message = MutableStateFlow<String?>(null)
  val message: StateFlow<String?> = _message.asStateFlow()

  private val _authError = MutableStateFlow<String?>(null)
  val authError: StateFlow<String?> = _authError.asStateFlow()

  private val _busy = MutableStateFlow(false)
  val busy: StateFlow<Boolean> = _busy.asStateFlow()

  private var cloudSyncJob: Job? = null

  init {
    viewModelScope.launch {
      _staffUser.value = repository.getActiveStaffUser()
      startCloudAdminSyncIfEligible()
    }
  }

  fun refreshCloudSync() {
    startCloudAdminSyncIfEligible()
  }

  private fun startCloudAdminSyncIfEligible() {
    cloudSyncJob?.cancel()
    val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
    val currentStaff = _staffUser.value
    val isBootstrapGoogleAdmin =
      fbUser.isEmailVerified && FirestoreSyncRepository.isBootstrapAdminEmail(fbUser.email)
    if (currentStaff == null && !isBootstrapGoogleAdmin) return
    cloudSyncJob =
      viewModelScope.launch {
        launch {
          val localStaff = currentStaff ?: repository.getActiveStaffUser()
          if (localStaff != null) {
            cloudRepo.observeAllShipmentsForStaff(
              uid = fbUser.uid,
              onError = { msg -> _message.value = msg },
            ).collect { snapshot ->
              repository.upsertCloudShipments(snapshot.items, localStaff, fbUser.uid)
              if (snapshot.isFromServer && !snapshot.hasError) {
                val cloudTrackings = snapshot.items.map { it.trackingNumber }.toSet()
                val pending = prefs.pendingUploadTrackings.first()
                val toDelete =
                  withContext(Dispatchers.IO) {
                    repository.shipments.first().filter { s ->
                      s.trackingNumber !in cloudTrackings && s.trackingNumber !in pending
                    }
                  }
                if (toDelete.isNotEmpty()) {
                  withContext(Dispatchers.IO) {
                    toDelete.forEach { gone ->
                      repository.deleteLocalShipmentByTracking(gone.trackingNumber)
                    }
                  }
                  if (_selectedTracking.value in toDelete.map { it.trackingNumber }) {
                    _selectedTracking.value = null
                  }
                }
              }
            }
          }
        }
        if (currentStaff?.hasAdminAccess == true || isBootstrapGoogleAdmin) {
          launch {
            cloudRepo.observeAllUsersForAdmin(fbUser.uid).collect { list ->
              _cloudUsers.value = list
            }
          }
        }
      }
  }

  fun clearMessage() {
    _message.value = null
  }

  fun clearAuthError() {
    _authError.value = null
  }

  fun openShipmentDetail(trackingNumber: String) {
    _selectedTracking.value = trackingNumber
  }

  fun closeShipmentDetail() {
    _selectedTracking.value = null
  }

  fun bootstrapAdminPassword(fullName: String, login: String, password: String, confirmPassword: String) {
    _authError.value = null
    if (password != confirmPassword) {
      _authError.value = "Hasła nie są identyczne."
      return
    }
    viewModelScope.launch {
      _busy.value = true
      repository.bootstrapPortalAdmin(fullName, login, password)
        .onSuccess { admin ->
          _staffUser.value = admin
          _pendingPasswordSetupUser.value = null
          _message.value = "Konto Administratora zostało aktywowane."
          startCloudAdminSyncIfEligible()
        }
        .onFailure { _authError.value = it.message ?: "Nie udało się ustawić hasła Administratora." }
      _busy.value = false
    }
  }

  fun staffSignIn(login: String, password: String) {
    _authError.value = null
    viewModelScope.launch {
      _busy.value = true
      repository.staffLogin(login, password)
        .onSuccess { outcome ->
          when (outcome) {
            is StaffLoginOutcome.Authenticated -> {
              _staffUser.value = outcome.user
              _pendingPasswordSetupUser.value = null
              startCloudAdminSyncIfEligible()
            }
            is StaffLoginOutcome.NeedsInitialPasswordSetup -> {
              _pendingPasswordSetupUser.value = outcome.user
            }
          }
        }
        .onFailure { _authError.value = it.message ?: "Błąd logowania pracownika." }
      _busy.value = false
    }
  }

  fun completeFirstStaffPassword(newPassword: String, confirmPassword: String) {
    val target = _pendingPasswordSetupUser.value ?: return
    _authError.value = null
    if (newPassword != confirmPassword) {
      _authError.value = "Hasła nie są identyczne."
      return
    }
    viewModelScope.launch {
      _busy.value = true
      repository.completeFirstStaffPasswordSetup(target.id, newPassword)
        .onSuccess { user ->
          _staffUser.value = user
          _pendingPasswordSetupUser.value = null
          _message.value = "Ustawiono hasło i zalogowano jako ${user.fullName}."
          startCloudAdminSyncIfEligible()
        }
        .onFailure { _authError.value = it.message ?: "Nie udało się ustawić hasła." }
      _busy.value = false
    }
  }

  fun cancelPendingPasswordSetup() {
    _pendingPasswordSetupUser.value = null
    _authError.value = null
  }

  fun logoutStaff() {
    cloudSyncJob?.cancel()
    cloudSyncJob = null
    _cloudUsers.value = emptyList()
    viewModelScope.launch {
      repository.staffLogout()
      _staffUser.value = null
      _selectedTracking.value = null
    }
  }

  fun createStaffMember(
    fullName: String,
    username: String,
    email: String,
    phone: String,
    initialPassword: String,
    canSort: Boolean,
    canDeliver: Boolean,
    makeAdmin: Boolean,
    hubId: Long?,
    onSuccess: () -> Unit,
  ) {
    val admin = _staffUser.value ?: return
    viewModelScope.launch {
      _busy.value = true
      repository.createStaffAccount(
        admin = admin,
        fullName = fullName,
        username = username,
        email = email,
        phone = phone,
        initialPassword = initialPassword,
        canSort = canSort,
        canDeliver = canDeliver,
        makeAdmin = makeAdmin,
        assignedHubId = hubId,
      )
        .onSuccess { created ->
          _message.value = "Utworzono konto: ${created.fullName} (@${created.username.ifBlank { created.email }})."
          onSuccess()
        }
        .onFailure { _message.value = it.message ?: "Nie udało się utworzyć konta." }
      _busy.value = false
    }
  }

  fun updateStaffRoles(
    targetUserId: Long,
    canSort: Boolean,
    canDeliver: Boolean,
    makeAdmin: Boolean,
    isActive: Boolean,
    hubId: Long?,
    resetPassword: Boolean = false,
  ) {
    val admin = _staffUser.value ?: return
    viewModelScope.launch {
      repository.updateStaffPermissions(
        admin = admin,
        targetUserId = targetUserId,
        canSort = canSort,
        canDeliver = canDeliver,
        makeAdmin = makeAdmin,
        isActive = isActive,
        hubId = hubId,
        resetPasswordForFirstLogin = resetPassword,
      )
        .onSuccess { updated ->
          if (_staffUser.value?.id == updated.id) _staffUser.value = updated
          _message.value = "Zaktualizowano uprawnienia dla ${updated.fullName}."
        }
        .onFailure { _message.value = it.message ?: "Błąd aktualizacji uprawnień." }
    }
  }

  fun updateCloudUserPermissions(
    targetUid: String,
    canSort: Boolean,
    canDeliver: Boolean,
    adminAccess: Boolean,
    accountActive: Boolean,
  ) {
    val admin = _staffUser.value ?: return
    if (!admin.hasAdminAccess) return
    viewModelScope.launch {
      cloudRepo.updateCloudUserPermissions(targetUid, canSort, canDeliver, adminAccess, accountActive)
        .onSuccess { _message.value = "Zaktualizowano uprawnienia konta w chmurze." }
        .onFailure { _message.value = "Błąd zapisu w chmurze: ${it.localizedMessage ?: "brak uprawnień Google"}" }
    }
  }

  fun updateShipmentStatus(
    trackingNumber: String,
    newStatus: ShipmentStatus,
    locationText: String,
    note: String,
    offlineMode: Boolean = false,
  ) {
    val actor = _staffUser.value ?: return
    viewModelScope.launch {
      repository.updateShipmentStatus(
        actor = actor,
        trackingOrId = trackingNumber,
        newStatus = newStatus,
        locationText = locationText,
        note = note,
        offlineMode = offlineMode,
      )
        .onSuccess { updated ->
          _message.value =
            if (offlineMode) "Zapisano w kolejce offline (${updated.trackingNumber})."
            else "Zmieniono status na: ${newStatus.labelPl}"
          if (!offlineMode && runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)) {
            launch(Dispatchers.IO) { cloudRepo.syncSharedShipment(updated, isStaffUpdate = true) }
          }
        }
        .onFailure { _message.value = it.message ?: "Błąd zmiany statusu." }
    }
  }

  fun assignCourier(trackingNumber: String, courier: UserEntity) {
    val actor = _staffUser.value ?: return
    viewModelScope.launch {
      repository.assignCourier(actor, trackingNumber, courier)
        .onSuccess {
          _message.value = "Przypisano kuriera: ${courier.fullName}."
          val updated = withContext(Dispatchers.IO) { db.shipmentDao().findByTracking(trackingNumber) }
          if (updated != null && runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)) {
            launch(Dispatchers.IO) { cloudRepo.syncSharedShipment(updated, isStaffUpdate = true) }
          }
        }
        .onFailure { _message.value = it.message ?: "Nie udało się przypisać kuriera." }
    }
  }

  fun markPhysicalLabelAttached(trackingOrCode: String) {
    val actor = _staffUser.value ?: return
    viewModelScope.launch {
      repository.markPhysicalLabelAttached(actor, trackingOrCode)
        .onSuccess { updated ->
          _message.value = "Potwierdzono etykietę fizyczną (${updated.trackingNumber})."
          if (runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)) {
            launch(Dispatchers.IO) { cloudRepo.syncSharedShipment(updated, isStaffUpdate = true) }
          }
        }
        .onFailure { _message.value = it.message ?: "Nie znaleziono paczki." }
    }
  }

  fun deleteShipment(trackingNumber: String) {
    val admin = _staffUser.value ?: return
    if (!admin.hasAdminAccess) {
      _message.value = "Tylko Administrator może usuwać przesyłki."
      return
    }
    viewModelScope.launch {
      _busy.value = true
      val hasFirebaseSession = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
      if (hasFirebaseSession) {
        val cloudResult = withContext(Dispatchers.IO) { cloudRepo.deleteShipment(trackingNumber) }
        if (cloudResult.isFailure) {
          val err = cloudResult.exceptionOrNull()
          _message.value =
            if (err != null) "Nie udało się usunąć z bazy chmurowej: ${FirestoreSyncRepository.formatFirestoreErrorPl(err)}"
            else "Nie udało się usunąć paczki z chmury."
          _busy.value = false
          return@launch
        }
      }
      prefs.removePendingUploadTracking(trackingNumber)
      repository.deleteShipment(admin, trackingNumber)
        .onSuccess {
          _selectedTracking.value = null
          _message.value =
            if (hasFirebaseSession) "Usunięto trwale paczkę $trackingNumber z bazy i chmury."
            else "Usunięto paczkę $trackingNumber z lokalnej bazy."
        }
        .onFailure { _message.value = it.message ?: "Nie udało się usunąć paczki." }
      _busy.value = false
    }
  }

  fun setCourierOfflineMode(enabled: Boolean) {
    viewModelScope.launch { prefs.setCourierOfflineMode(enabled) }
  }

  fun flushOfflineQueue() {
    val actor = _staffUser.value ?: return
    viewModelScope.launch {
      val synced = withContext(Dispatchers.IO) { repository.flushOfflineQueue(actor) }
      _message.value = "Zsynchronizowano zdarzeń offline: $synced."
    }
  }

  fun createHub(code: String, name: String, city: String, address: String, regionCode: String, onSuccess: () -> Unit) {
    val admin = _staffUser.value ?: return
    viewModelScope.launch {
      repository.createHub(admin, code, name, city, address, regionCode)
        .onSuccess {
          _message.value = "Dodano oddział ${it.code}."
          onSuccess()
        }
        .onFailure { _message.value = it.message ?: "Nie udało się dodać oddziału." }
    }
  }

  fun openLabelPdf(context: Context, shipment: ShipmentEntity) {
    viewModelScope.launch {
      runCatching {
        val file = withContext(Dispatchers.IO) {
          PdfLabelGenerator.generateLabelPdf(context, shipment, monoLogo.value)
        }
        if (!PdfLabelGenerator.openPdf(context, file)) {
          PdfLabelGenerator.sharePdf(context, file)
        }
      }.onFailure { _message.value = "Błąd PDF: ${it.message}" }
    }
  }

  fun shareLabelPdf(context: Context, shipment: ShipmentEntity) {
    viewModelScope.launch {
      runCatching {
        val file = withContext(Dispatchers.IO) {
          PdfLabelGenerator.generateLabelPdf(context, shipment, monoLogo.value)
        }
        PdfLabelGenerator.sharePdf(context, file)
      }.onFailure { _message.value = "Błąd udostępniania PDF: ${it.message}" }
    }
  }
}
