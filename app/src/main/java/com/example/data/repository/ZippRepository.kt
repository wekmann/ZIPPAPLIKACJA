package com.example.data.repository

import android.content.Context
import com.example.data.firebase.CloudSharedShipment
import com.example.data.local.AuditLogEntity
import com.example.data.local.HubEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.local.PasswordHasher
import com.example.data.local.PaymentEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.local.UserEntity
import com.example.data.local.ZippDatabase
import com.example.data.model.DeliveryMethod
import com.example.data.model.LabelFormat
import com.example.data.model.ParcelSize
import com.example.data.model.PaymentMethod
import com.example.data.model.ShipmentStatus
import com.example.data.model.ShipmentType
import com.example.data.model.UserRole
import com.example.util.PaymentGatewayAdapter
import com.example.util.PaymentRequest
import com.example.util.ZippFormatters
import com.example.util.ZippNotificationHelper
import com.example.util.ZippSandboxPaymentAdapter
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

sealed class StaffLoginOutcome {
  data class Authenticated(val user: UserEntity) : StaffLoginOutcome()
  data class NeedsInitialPasswordSetup(val user: UserEntity) : StaffLoginOutcome()
}

data class CreateShipmentInput(
  val shipmentType: ShipmentType,
  val deliveryMethod: DeliveryMethod,
  val parcelSize: ParcelSize,
  val weightKg: Double,
  val fragile: Boolean,
  val codAmountPln: Double,
  val senderName: String,
  val senderStreet: String,
  val senderZip: String,
  val senderCity: String,
  val senderPhone: String,
  val senderEmail: String,
  val recipientName: String,
  val recipientStreet: String,
  val recipientZip: String,
  val recipientCity: String,
  val recipientPhone: String,
  val recipientEmail: String,
  val maskRecipientPhone: Boolean,
  val notes: String,
  val referenceNumber: String,
  val labelFormat: LabelFormat,
  val paymentMethod: PaymentMethod,
  val blikCode: String,
  val cardLastFour: String,
  val pscPin: String,
  val lockerCode: String = "",
)

class ZippRepository(
  private val context: Context,
  private val db: ZippDatabase,
  val sessionPrefs: SessionPreferences,
  private val paymentAdapter: PaymentGatewayAdapter = ZippSandboxPaymentAdapter(),
) {
  private val notifCounter = AtomicInteger(1000)

  val shipments: Flow<List<ShipmentEntity>> = db.shipmentDao().observeAll()
  val hubs: Flow<List<HubEntity>> = db.hubDao().observeAll()
  val users: Flow<List<UserEntity>> = db.userDao().observeAll()
  val activeCouriers: Flow<List<UserEntity>> = db.userDao().observeActiveCouriers()
  val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().observeAll()
  val notifications: Flow<List<NotificationEntity>> = db.notificationDao().observeAll()
  val offlineQueue: Flow<List<OfflineQueueEntity>> = db.offlineQueueDao().observeAll()
  val payments: Flow<List<PaymentEntity>> = db.paymentDao().observeAll()
  val adminCount: Flow<Int> = db.userDao().observeAdminCount()

  fun observeShipment(tracking: String): Flow<ShipmentEntity?> =
    db.shipmentDao().observeByTracking(tracking.filter { it.isDigit() }.ifEmpty { tracking.trim() })

  fun observeHistory(tracking: String): Flow<List<StatusHistoryEntity>> =
    db.statusHistoryDao().observeByTracking(tracking.filter { it.isDigit() }.ifEmpty { tracking.trim() })

  fun observePayment(tracking: String): Flow<PaymentEntity?> =
    db.paymentDao().observeLatestForTracking(tracking)

  suspend fun purgeLegacyDemoData() = withContext(Dispatchers.IO) {
    ZippDatabase.purgeLegacyRows(db.openHelper.writableDatabase)
  }

  suspend fun purgeAllLocalAccounts() = withContext(Dispatchers.IO) {
    val sql = db.openHelper.writableDatabase
    sql.execSQL("DELETE FROM audit_logs")
    sql.execSQL("DELETE FROM offline_queue")
    sql.execSQL("DELETE FROM users")
    sql.execSQL("UPDATE shipments SET ownerUserId = NULL")
    sessionPrefs.setCurrentUserId(null)
    sessionPrefs.setActiveStaffUserId(null)
    sessionPrefs.setPortalAdminPasswordClaimed(false)
  }

  suspend fun getCurrentUser(): UserEntity? = withContext(Dispatchers.IO) {
    val id = sessionPrefs.currentUserId.first() ?: return@withContext null
    val user = db.userDao().findById(id)
    if (user == null || !user.isActive) {
      sessionPrefs.setCurrentUserId(null)
      return@withContext null
    }
    user
  }

  suspend fun getActiveStaffUser(): UserEntity? = withContext(Dispatchers.IO) {
    val id = sessionPrefs.activeStaffUserId.first() ?: return@withContext null
    val user = db.userDao().findById(id)
    if (user == null || !user.isActive || !user.hasStaffPortalAccess) {
      sessionPrefs.setActiveStaffUserId(null)
      return@withContext null
    }
    user
  }

  suspend fun staffLogout() = withContext(Dispatchers.IO) {
    val user = getActiveStaffUser()
    if (user != null) {
      logAudit(user, "WYLOGOWANIE_PANELU", user.username.ifBlank { user.email }, "Wylogowano z panelu pracownika")
    }
    sessionPrefs.setActiveStaffUserId(null)
  }

  suspend fun upsertGoogleUser(
    fullName: String,
    email: String,
    cloudRole: UserRole,
    canSort: Boolean = false,
    canDeliver: Boolean = false,
    isAdminFlag: Boolean = false,
    accountActive: Boolean = true,
  ): UserEntity = withContext(Dispatchers.IO) {
    val cleanEmail = email.trim().lowercase()
    val effectiveAdmin = isAdminFlag || cloudRole == UserRole.ADMIN
    val effectiveSort = canSort || effectiveAdmin || cloudRole == UserRole.SORTING_WORKER
    val effectiveDeliver = canDeliver || effectiveAdmin || cloudRole == UserRole.COURIER
    val effectiveRole =
      when {
        effectiveAdmin -> UserRole.ADMIN
        effectiveSort -> UserRole.SORTING_WORKER
        effectiveDeliver -> UserRole.COURIER
        else -> UserRole.CUSTOMER
      }
    val existing = db.userDao().findByEmail(cleanEmail)
    if (existing != null) {
      val updated =
        existing.copy(
          fullName = fullName.ifBlank { existing.fullName },
          role = effectiveRole.name,
          canSort = effectiveSort,
          canDeliver = effectiveDeliver,
          isAdmin = effectiveAdmin,
          isActive = accountActive,
        )
      db.userDao().update(updated)
      sessionPrefs.setCurrentUserId(updated.id)
      return@withContext updated
    }
    val salt = PasswordHasher.generateSalt()
    val randomPlaceholder = java.util.UUID.randomUUID().toString().toCharArray()
    val hash = PasswordHasher.hash(randomPlaceholder, salt)
    val entity =
      UserEntity(
        fullName = fullName.ifBlank { "Użytkownik Zipp" },
        email = cleanEmail,
        phone = "",
        role = effectiveRole.name,
        assignedHubId = null,
        passwordHash = hash,
        passwordSalt = salt,
        isActive = accountActive,
        canSort = effectiveSort,
        canDeliver = effectiveDeliver,
        isAdmin = effectiveAdmin,
      )
    val id = db.userDao().insert(entity)
    val saved = entity.copy(id = id)
    sessionPrefs.setCurrentUserId(id)
    logAudit(
      actor = saved,
      action = "LOGOWANIE_GOOGLE",
      targetRef = cleanEmail,
      details = "Utworzono/powiązano konto przez Google (${cloudRole.labelPl})",
    )
    saved
  }

  suspend fun registerUser(
    fullName: String,
    email: String,
    phone: String,
    password: String,
    requestedRole: UserRole = UserRole.CUSTOMER,
    creator: UserEntity? = null,
    assignedHubId: Long? = null,
    username: String = "",
  ): Result<UserEntity> = withContext(Dispatchers.IO) {
    val cleanName = fullName.trim()
    val cleanUsername = username.trim()
    val cleanEmail = email.trim().lowercase().ifBlank {
      if (cleanUsername.isNotBlank()) "${cleanUsername.lowercase()}@pracownik.zipp.local" else ""
    }
    if (cleanName.length < 2) return@withContext Result.failure(IllegalArgumentException("Podaj imię i nazwisko."))
    if (cleanEmail.isBlank() || !ZippFormatters.isValidEmail(cleanEmail)) {
      return@withContext Result.failure(IllegalArgumentException("Podaj poprawny adres e-mail."))
    }
    if (password.length < 8) {
      return@withContext Result.failure(IllegalArgumentException("Hasło musi mieć co najmniej 8 znaków."))
    }
    if (db.userDao().findByEmail(cleanEmail) != null) {
      return@withContext Result.failure(IllegalArgumentException("Konto z tym adresem e-mail już istnieje. Przełącz na Zaloguj się."))
    }
    if (cleanUsername.isNotBlank() && db.userDao().findByUsername(cleanUsername) != null) {
      return@withContext Result.failure(IllegalArgumentException("Konto z tą nazwą użytkownika już istnieje."))
    }

    val existingAdmins = db.userDao().countAdmins()
    val effectiveRole =
      when {
        // First-run bootstrap: allow claiming initial Admin when no Admin exists
        existingAdmins == 0 && requestedRole == UserRole.ADMIN -> UserRole.ADMIN
        // Authenticated Admin can assign any role
        creator?.role == UserRole.ADMIN.name -> requestedRole
        // Public self-registration is strictly CUSTOMER
        else -> UserRole.CUSTOMER
      }

    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hash(password.toCharArray(), salt)
    val entity =
      UserEntity(
        fullName = cleanName,
        username = cleanUsername,
        email = cleanEmail,
        phone = phone.trim(),
        role = effectiveRole.name,
        assignedHubId = assignedHubId,
        passwordHash = hash,
        passwordSalt = salt,
        isActive = true,
      )
    val id = db.userDao().insert(entity)
    val saved = entity.copy(id = id)

    logAudit(
      actor = creator ?: saved,
      action = "UTWORZENIE_KONTA",
      targetRef = cleanUsername.ifBlank { cleanEmail },
      details = "Utworzono konto z rolą ${effectiveRole.labelPl}",
    )

    if (creator == null) {
      sessionPrefs.setCurrentUserId(id)
    }
    Result.success(saved)
  }

  suspend fun loginWithEmailPassword(emailInput: String, password: String): Result<UserEntity> =
    withContext(Dispatchers.IO) {
      val cleanEmail = emailInput.trim().lowercase()
      if (!ZippFormatters.isValidEmail(cleanEmail)) {
        return@withContext Result.failure(IllegalArgumentException("Podaj poprawny adres e-mail."))
      }
      if (password.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Wprowadź hasło."))
      }
      val user =
        db.userDao().findByEmail(cleanEmail)
          ?: return@withContext Result.failure(
            IllegalArgumentException("Nie znaleziono konta dla $cleanEmail. Wybierz „Załóż konto”, aby się zarejestrować.")
          )
      if (!user.isActive) {
        return@withContext Result.failure(IllegalStateException("To konto zostało dezaktywowane."))
      }
      val ok = PasswordHasher.verify(password.toCharArray(), user.passwordSalt, user.passwordHash)
      if (!ok) {
        return@withContext Result.failure(IllegalArgumentException("Nieprawidłowe hasło."))
      }
      sessionPrefs.setCurrentUserId(user.id)
      logAudit(user, "LOGOWANIE_EMAIL", cleanEmail, "Zalogowano kontem e-mail")
      Result.success(user)
    }

  suspend fun login(loginInput: String, password: String): Result<UserEntity> {
    val cleanLogin = loginInput.trim()
    if (cleanLogin.isBlank() || password.isBlank()) {
      return Result.failure(IllegalArgumentException("Wprowadź nazwę użytkownika (lub e-mail) oraz hasło."))
    }
    val user =
      db.userDao().findByUsernameOrEmail(cleanLogin)
        ?: return Result.failure(IllegalArgumentException("Nieprawidłowa nazwa użytkownika lub hasło."))
    if (!user.isActive) {
      return Result.failure(IllegalStateException("To konto zostało dezaktywowane przez administratora."))
    }
    val ok = PasswordHasher.verify(password.toCharArray(), user.passwordSalt, user.passwordHash)
    if (!ok) {
      return Result.failure(IllegalArgumentException("Nieprawidłowa nazwa użytkownika lub hasło."))
    }
    val role = runCatching { UserRole.valueOf(user.role) }.getOrDefault(UserRole.CUSTOMER)
    if (!role.isEmployee) {
      return Result.failure(SecurityException("Logowanie hasłem jest przeznaczone wyłącznie dla pracowników i administratorów."))
    }
    sessionPrefs.setCurrentUserId(user.id)
    logAudit(user, "LOGOWANIE_HASLEM", user.username.ifBlank { user.email }, "Zalogowano do panelu (${role.labelPl})")
    return Result.success(user)
  }

  suspend fun bootstrapPortalAdmin(
    fullName: String,
    loginInput: String,
    password: String,
  ): Result<UserEntity> = withContext(Dispatchers.IO) {
    if (sessionPrefs.portalAdminPasswordClaimed.first()) {
      return@withContext Result.failure(SecurityException("Hasło Administratora zostało już ustawione. Zaloguj się hasłem."))
    }
    val cleanPassword = password
    if (cleanPassword.length < 8) {
      return@withContext Result.failure(IllegalArgumentException("Hasło Administratora musi mieć co najmniej 8 znaków."))
    }
    val cleanName = fullName.trim().ifBlank { "Administrator Zipp" }
    val rawLogin = loginInput.trim().ifBlank { "admin" }.lowercase()
    val cleanUsername = if (rawLogin.contains('@')) rawLogin.substringBefore('@') else rawLogin
    val cleanEmail = if (rawLogin.contains('@')) rawLogin else "$cleanUsername@admin.zipp.local"

    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hash(cleanPassword.toCharArray(), salt)
    val existing = db.userDao().findByUsernameOrEmail(rawLogin) ?: db.userDao().findByUsername("admin")
    val saved =
      if (existing != null) {
        val updated =
          existing.copy(
            fullName = cleanName,
            username = cleanUsername,
            role = UserRole.ADMIN.name,
            canSort = true,
            canDeliver = true,
            isAdmin = true,
            mustSetPassword = false,
            isActive = true,
            passwordHash = hash,
            passwordSalt = salt,
          )
        db.userDao().update(updated)
        updated
      } else {
        val entity =
          UserEntity(
            fullName = cleanName,
            username = cleanUsername,
            email = cleanEmail,
            phone = "",
            role = UserRole.ADMIN.name,
            passwordHash = hash,
            passwordSalt = salt,
            isActive = true,
            canSort = true,
            canDeliver = true,
            isAdmin = true,
            mustSetPassword = false,
          )
        val id = db.userDao().insert(entity)
        entity.copy(id = id)
      }
    sessionPrefs.setPortalAdminPasswordClaimed(true)
    sessionPrefs.setActiveStaffUserId(saved.id)
    logAudit(saved, "AKTYWACJA_ADMINA", saved.username.ifBlank { saved.email }, "Ustawiono pierwsze hasło Administratora")
    Result.success(saved)
  }

  suspend fun staffLogin(loginInput: String, password: String): Result<StaffLoginOutcome> = withContext(Dispatchers.IO) {
    val cleanLogin = loginInput.trim()
    if (cleanLogin.isBlank()) {
      return@withContext Result.failure(IllegalArgumentException("Wprowadź login lub adres e-mail."))
    }
    val user =
      db.userDao().findByUsernameOrEmail(cleanLogin)
        ?: return@withContext Result.failure(IllegalArgumentException("Nie znaleziono konta pracownika lub administratora."))
    if (!user.isActive) {
      return@withContext Result.failure(IllegalStateException("To konto zostało dezaktywowane przez administratora."))
    }
    if (!user.hasStaffPortalAccess) {
      return@withContext Result.failure(SecurityException("To konto klienta nie ma dostępu do panelu pracownika."))
    }
    if (user.mustSetPassword) {
      return@withContext Result.success(StaffLoginOutcome.NeedsInitialPasswordSetup(user))
    }
    if (password.isBlank()) {
      return@withContext Result.failure(IllegalArgumentException("Wprowadź hasło."))
    }
    val ok = PasswordHasher.verify(password.toCharArray(), user.passwordSalt, user.passwordHash)
    if (!ok) {
      return@withContext Result.failure(IllegalArgumentException("Nieprawidłowe hasło."))
    }
    sessionPrefs.setActiveStaffUserId(user.id)
    logAudit(user, "LOGOWANIE_PANELU", user.username.ifBlank { user.email }, "Zalogowano do Strefy Pracownika")
    Result.success(StaffLoginOutcome.Authenticated(user))
  }

  suspend fun completeFirstStaffPasswordSetup(userId: Long, newPassword: String): Result<UserEntity> =
    withContext(Dispatchers.IO) {
      if (newPassword.length < 8) {
        return@withContext Result.failure(IllegalArgumentException("Nowe hasło musi mieć co najmniej 8 znaków."))
      }
      val user =
        db.userDao().findById(userId)
          ?: return@withContext Result.failure(IllegalArgumentException("Nie znaleziono konta."))
      if (!user.isActive || !user.hasStaffPortalAccess) {
        return@withContext Result.failure(SecurityException("Konto nie ma uprawnień do panelu pracownika."))
      }
      val salt = PasswordHasher.generateSalt()
      val hash = PasswordHasher.hash(newPassword.toCharArray(), salt)
      val updated = user.copy(passwordHash = hash, passwordSalt = salt, mustSetPassword = false)
      db.userDao().update(updated)
      sessionPrefs.setActiveStaffUserId(updated.id)
      logAudit(updated, "USTAWIENIE_HASLA", updated.username.ifBlank { updated.email }, "Ustawiono hasło przy pierwszym logowaniu")
      Result.success(updated)
    }

  suspend fun createStaffAccount(
    admin: UserEntity,
    fullName: String,
    username: String,
    email: String,
    phone: String,
    initialPassword: String,
    canSort: Boolean,
    canDeliver: Boolean,
    makeAdmin: Boolean,
    assignedHubId: Long? = null,
  ): Result<UserEntity> = withContext(Dispatchers.IO) {
    if (!admin.hasAdminAccess) {
      return@withContext Result.failure(SecurityException("Tylko Administrator może tworzyć konta pracowników."))
    }
    val cleanName = fullName.trim()
    val cleanUsername = username.trim().lowercase()
    val cleanEmail =
      email.trim().lowercase().ifBlank {
        if (cleanUsername.isNotBlank()) "$cleanUsername@pracownik.zipp.local" else ""
      }
    if (cleanName.length < 2) {
      return@withContext Result.failure(IllegalArgumentException("Podaj imię i nazwisko pracownika."))
    }
    if (cleanUsername.isBlank() && cleanEmail.isBlank()) {
      return@withContext Result.failure(IllegalArgumentException("Podaj login (np. jan.kurier) lub adres e-mail."))
    }
    if (cleanEmail.isBlank() || !ZippFormatters.isValidEmail(cleanEmail)) {
      return@withContext Result.failure(IllegalArgumentException("Podaj poprawny login (bez spacji) lub e-mail."))
    }
    if (!canSort && !canDeliver && !makeAdmin) {
      return@withContext Result.failure(IllegalArgumentException("Wybierz co najmniej jedną rolę: Sortownia, Kurier lub Administrator."))
    }
    if (initialPassword.isNotBlank() && initialPassword.length < 8) {
      return@withContext Result.failure(IllegalArgumentException("Hasło początkowe musi mieć min. 8 znaków (albo zostaw puste na 1. logowanie)."))
    }
    if (db.userDao().findByEmail(cleanEmail) != null) {
      return@withContext Result.failure(IllegalArgumentException("Konto z tym adresem e-mail już istnieje."))
    }
    if (cleanUsername.isNotBlank() && db.userDao().findByUsername(cleanUsername) != null) {
      return@withContext Result.failure(IllegalArgumentException("Konto z tym loginem już istnieje."))
    }

    val effectiveSort = canSort || makeAdmin
    val effectiveDeliver = canDeliver || makeAdmin
    val primaryRole =
      when {
        makeAdmin -> UserRole.ADMIN
        effectiveSort -> UserRole.SORTING_WORKER
        else -> UserRole.COURIER
      }
    val emptyInitialPass = initialPassword.isBlank()
    val salt = PasswordHasher.generateSalt()
    val rawSecret = if (emptyInitialPass) java.util.UUID.randomUUID().toString() else initialPassword
    val hash = PasswordHasher.hash(rawSecret.toCharArray(), salt)

    val entity =
      UserEntity(
        fullName = cleanName,
        username = cleanUsername,
        email = cleanEmail,
        phone = phone.trim(),
        role = primaryRole.name,
        assignedHubId = assignedHubId,
        passwordHash = hash,
        passwordSalt = salt,
        isActive = true,
        canSort = effectiveSort,
        canDeliver = effectiveDeliver,
        isAdmin = makeAdmin,
        mustSetPassword = emptyInitialPass,
      )
    val id = db.userDao().insert(entity)
    val saved = entity.copy(id = id)
    val rolesSummary = buildList {
      if (effectiveSort) add("Sortownia")
      if (effectiveDeliver) add("Kurier")
      if (makeAdmin) add("Administrator")
    }.joinToString(" + ")
    logAudit(
      actor = admin,
      action = "UTWORZENIE_PRACOWNIKA",
      targetRef = cleanUsername.ifBlank { cleanEmail },
      details = "Role: $rolesSummary${if (emptyInitialPass) " (ustawi hasło przy 1. logowaniu)" else ""}",
    )
    Result.success(saved)
  }

  suspend fun updateStaffPermissions(
    admin: UserEntity,
    targetUserId: Long,
    canSort: Boolean,
    canDeliver: Boolean,
    makeAdmin: Boolean,
    isActive: Boolean,
    hubId: Long?,
    resetPasswordForFirstLogin: Boolean = false,
  ): Result<UserEntity> = withContext(Dispatchers.IO) {
    if (!admin.hasAdminAccess) {
      return@withContext Result.failure(SecurityException("Brak uprawnień administratora."))
    }
    val target =
      db.userDao().findById(targetUserId)
        ?: return@withContext Result.failure(IllegalArgumentException("Nie znaleziono użytkownika."))
    val removingLastAdmin =
      target.hasAdminAccess && (!makeAdmin || !isActive) && db.userDao().countAdmins() <= 1
    if (removingLastAdmin) {
      return@withContext Result.failure(IllegalStateException("Nie można odebrać uprawnień jedynemu aktywnemu Administratorowi."))
    }
    val effectiveSort = canSort || makeAdmin
    val effectiveDeliver = canDeliver || makeAdmin
    val newPrimaryRole =
      when {
        makeAdmin -> UserRole.ADMIN
        effectiveSort -> UserRole.SORTING_WORKER
        effectiveDeliver -> UserRole.COURIER
        else -> UserRole.CUSTOMER
      }
    val updated =
      target.copy(
        role = newPrimaryRole.name,
        canSort = effectiveSort,
        canDeliver = effectiveDeliver,
        isAdmin = makeAdmin,
        isActive = isActive,
        assignedHubId = hubId,
        mustSetPassword = if (resetPasswordForFirstLogin) true else target.mustSetPassword,
      )
    db.userDao().update(updated)
    val summary = buildList {
      if (effectiveSort) add("Sortownia")
      if (effectiveDeliver) add("Kurier")
      if (makeAdmin) add("Admin")
      if (!effectiveSort && !effectiveDeliver && !makeAdmin) add("Klient")
    }.joinToString(" + ")
    logAudit(
      actor = admin,
      action = if (makeAdmin && !target.hasAdminAccess) "NADANIE_ADMINA" else "ZMIANA_UPRAWNIEN",
      targetRef = target.username.ifBlank { target.email },
      details = "Uprawnienia: $summary, aktywne: ${if (isActive) "tak" else "nie"}${if (resetPasswordForFirstLogin) ", reset hasła" else ""}",
    )
    Result.success(updated)
  }

  suspend fun logout() {
    val user = getCurrentUser()
    if (user != null) {
      logAudit(user, "WYLOGOWANIE", user.email, "Wylogowano z aplikacji Zipp")
    }
    sessionPrefs.setCurrentUserId(null)
  }

  suspend fun updateUserRoleAndStatus(
    admin: UserEntity,
    targetUserId: Long,
    newRole: UserRole,
    isActive: Boolean,
    hubId: Long?,
  ): Result<Unit> {
    return updateStaffPermissions(
      admin = admin,
      targetUserId = targetUserId,
      canSort = newRole == UserRole.SORTING_WORKER || newRole == UserRole.ADMIN,
      canDeliver = newRole == UserRole.COURIER || newRole == UserRole.ADMIN,
      makeAdmin = newRole == UserRole.ADMIN,
      isActive = isActive,
      hubId = hubId,
    ).map { }
  }

  suspend fun createHub(
    admin: UserEntity,
    code: String,
    name: String,
    city: String,
    address: String,
    regionCode: String,
  ): Result<HubEntity> {
    if (!admin.hasAdminAccess) {
      return Result.failure(SecurityException("Brak uprawnień administratora."))
    }
    if (code.isBlank() || name.isBlank() || city.isBlank()) {
      return Result.failure(IllegalArgumentException("Uzupełnij kod, nazwę i miasto oddziału."))
    }
    val (lat, lng) = ZippFormatters.cityCoordinates(city)
    val hub =
      HubEntity(
        code = code.trim().uppercase(),
        name = name.trim(),
        city = city.trim(),
        address = address.trim(),
        regionCode = regionCode.trim().uppercase().ifBlank { "R00" },
        latitude = lat,
        longitude = lng,
      )
    return try {
      val id = db.hubDao().insert(hub)
      logAudit(admin, "DODANIE_ODDZIALU", hub.code, "Dodano oddział ${hub.name}")
      Result.success(hub.copy(id = id))
    } catch (e: Exception) {
      Result.failure(IllegalArgumentException("Oddział o tym kodzie już istnieje."))
    }
  }

  suspend fun createShipment(input: CreateShipmentInput, actor: UserEntity?): Result<ShipmentEntity> {
    val tracking = ZippFormatters.generateTrackingNumber()
    val price =
      ZippFormatters.calculatePrice(
        type = input.shipmentType,
        method = input.deliveryMethod,
        size = input.parcelSize,
        weightKg = input.weightKg,
        fragile = input.fragile,
        codAmountPln = input.codAmountPln,
      )

    val payResult =
      paymentAdapter.processPayment(
        PaymentRequest(
          amountPln = price,
          method = input.paymentMethod,
          blikCode = input.blikCode,
          cardLastFour = input.cardLastFour,
          pscPin = input.pscPin,
          trackingNumber = tracking,
        )
      )
    if (!payResult.success) {
      return Result.failure(IllegalStateException(payResult.messagePl))
    }

    val (rLat, rLng) = ZippFormatters.cityCoordinates(input.recipientCity)
    val jitter = ((tracking.takeLast(3).toIntOrNull() ?: 123) % 40 - 20) * 0.0012
    val now = System.currentTimeMillis()
    val reg = ZippFormatters.regionCode(input.recipientZip)
    val dest =
      input.lockerCode.trim().uppercase().takeIf { it.isNotBlank() }
        ?: ZippFormatters.destinationCode(input.recipientCity, input.recipientZip)

    val digitalCode =
      if (input.labelFormat == LabelFormat.DIGITAL_QR) ZippFormatters.generateDigitalCode() else ""
    val physicalAttached = input.labelFormat == LabelFormat.PRINTABLE_PDF

    val entity =
      ShipmentEntity(
        trackingNumber = tracking,
        ownerUserId = actor?.id,
        shipmentType = input.shipmentType.name,
        deliveryMethod = input.deliveryMethod.name,
        parcelSize = input.parcelSize.name,
        weightKg = input.weightKg,
        fragile = input.fragile,
        codAmountPln = input.codAmountPln,
        senderName = input.senderName.trim(),
        senderStreet = input.senderStreet.trim(),
        senderZip = input.senderZip.trim(),
        senderCity = input.senderCity.trim(),
        senderPhone = input.senderPhone.trim(),
        senderEmail = input.senderEmail.trim(),
        recipientName = input.recipientName.trim(),
        recipientStreet = input.recipientStreet.trim(),
        recipientZip = input.recipientZip.trim(),
        recipientCity = input.recipientCity.trim(),
        recipientPhone = input.recipientPhone.trim(),
        recipientEmail = input.recipientEmail.trim(),
        recipientLat = rLat + jitter,
        recipientLng = rLng + jitter,
        maskRecipientPhone = input.maskRecipientPhone,
        notes = input.notes.trim(),
        referenceNumber = input.referenceNumber.trim(),
        labelFormat = input.labelFormat.name,
        digitalCode = digitalCode,
        physicalLabelAttached = physicalAttached,
        status = ShipmentStatus.AWAITING_DROPOFF.name,
        currentHubId = null,
        currentLocationText = "Oczekuje na nadanie (${input.senderCity.trim()})",
        destinationCode = dest,
        regionCode = reg,
        pricePln = price,
        paymentMethod = input.paymentMethod.name,
        paymentStatus = payResult.status.name,
        createdAt = now,
        updatedAt = now,
      )

    val id = db.shipmentDao().insert(entity)
    val saved = entity.copy(id = id)

    db.statusHistoryDao()
      .insert(
        StatusHistoryEntity(
          shipmentId = id,
          trackingNumber = tracking,
          status = ShipmentStatus.CREATED.name,
          locationText = "Kreator nadania Zipp",
          note =
            if (digitalCode.isNotBlank()) {
              "Etykieta cyfrowa — napisz kod ${ZippFormatters.groupDigitalCode(digitalCode)} na paczce"
            } else {
              "Utworzono przesyłkę (${input.labelFormat.labelPl})"
            },
          actorName = actor?.fullName ?: input.senderName.trim(),
          actorRole = actor?.let { runCatching { UserRole.valueOf(it.role).labelPl }.getOrNull() } ?: UserRole.CUSTOMER.labelPl,
          createdAt = now,
        )
      )
    db.statusHistoryDao()
      .insert(
        StatusHistoryEntity(
          shipmentId = id,
          trackingNumber = tracking,
          status = ShipmentStatus.AWAITING_DROPOFF.name,
          locationText = input.senderCity.trim(),
          note =
            if (digitalCode.isNotBlank()) {
              "Oczekuje na nadanie i naklejenie etykiety fizycznej przez Zipp — ${payResult.status.labelPl}"
            } else {
              "Etykieta PDF gotowa do druku — ${payResult.status.labelPl}"
            },
          actorName = "System Zipp",
          actorRole = "System",
          createdAt = now + 1000L,
        )
      )

    db.paymentDao()
      .insert(
        PaymentEntity(
          shipmentId = id,
          trackingNumber = tracking,
          receiptNumber = "ZIP/${2026}/${(1000 + id)}",
          method = input.paymentMethod.name,
          status = payResult.status.name,
          amountPln = price,
          paidAmountPln = if (input.paymentMethod == PaymentMethod.CASH_COD) 0.0 else price,
          changePln = 0.0,
          providerRef = payResult.providerRef,
          isSandbox = payResult.isSandbox,
          createdAt = now,
        )
      )

    emitNotification(
      userId = actor?.id,
      trackingNumber = tracking,
      title = "Nowa przesyłka utworzona",
      body = "Numer ${ZippFormatters.groupTracking(tracking)} — ${input.deliveryMethod.labelPl}.",
    )
    logAudit(
      actor = actor,
      action = "UTWORZENIE_PRZESYLKI",
      targetRef = tracking,
      details = "Nadawca: ${input.senderCity} → Odbiorca: ${input.recipientCity}, ${ZippFormatters.formatPln(price)}",
    )
    return Result.success(saved)
  }

  suspend fun updateShipmentStatus(
    actor: UserEntity,
    trackingOrId: String,
    newStatus: ShipmentStatus,
    locationText: String,
    note: String,
    hubId: Long? = null,
    assignCourierId: Long? = null,
    assignCourierName: String? = null,
    offlineMode: Boolean = false,
  ): Result<ShipmentEntity> {
    val role = runCatching { UserRole.valueOf(actor.role) }.getOrDefault(UserRole.CUSTOMER)
    if (!actor.hasStaffPortalAccess) {
      return Result.failure(SecurityException("Tylko pracownicy Zipp mogą zmieniać statusy przesyłek."))
    }
    if (!actor.hasAdminAccess) {
      val allowedForWorker = buildSet {
        if (actor.hasSortingAccess) addAll(ShipmentStatus.sortingAllowed)
        if (actor.hasCourierAccess) addAll(ShipmentStatus.courierAllowed)
      }
      if (newStatus !in allowedForWorker) {
        return Result.failure(SecurityException("Brak uprawnień do ustawienia statusu: ${newStatus.labelPl}."))
      }
    }

    val clean = trackingOrId.filter { it.isDigit() }.ifEmpty { trackingOrId.trim() }
    val existing =
      db.shipmentDao().findByTracking(clean)
        ?: return Result.failure(IllegalArgumentException("Nie znaleziono przesyłki: $clean"))

    if (offlineMode) {
      db.offlineQueueDao()
        .insert(
          OfflineQueueEntity(
            shipmentId = existing.id,
            trackingNumber = existing.trackingNumber,
            newStatus = newStatus.name,
            note = note.trim().ifBlank { "Zapisano w trybie offline kuriera" },
            locationText = locationText.trim().ifBlank { existing.currentLocationText },
            actorUserId = actor.id,
            actorName = actor.fullName,
            actorRole = role.labelPl,
          )
        )
      return Result.success(existing)
    }

    val updated = applyStatusUpdate(existing, newStatus, locationText, note, actor, role, hubId, assignCourierId, assignCourierName)
    return Result.success(updated)
  }

  private suspend fun applyStatusUpdate(
    existing: ShipmentEntity,
    newStatus: ShipmentStatus,
    locationText: String,
    note: String,
    actor: UserEntity,
    role: UserRole,
    hubId: Long?,
    assignCourierId: Long?,
    assignCourierName: String?,
  ): ShipmentEntity {
    val now = System.currentTimeMillis()
    val loc = locationText.trim().ifBlank { existing.currentLocationText }
    val isLockerDelivery =
      newStatus == ShipmentStatus.DELIVERED && ZippFormatters.isLockerMethod(existing.deliveryMethod)
    val deadline =
      if (isLockerDelivery) existing.pickupDeadlineAt ?: (now + ZippFormatters.LOCKER_PICKUP_WINDOW_MS)
      else existing.pickupDeadlineAt
    val updated =
      existing.copy(
        status = newStatus.name,
        currentHubId = hubId ?: existing.currentHubId,
        currentLocationText = loc,
        assignedCourierId = assignCourierId ?: existing.assignedCourierId,
        assignedCourierName = assignCourierName ?: existing.assignedCourierName,
        pickupDeadlineAt = deadline,
        updatedAt = now,
      )
    db.shipmentDao().update(updated)
    val baseNote = note.trim().ifBlank { "Aktualizacja statusu: ${newStatus.labelPl}" }
    val finalNote =
      if (isLockerDelivery && deadline != null) {
        "$baseNote — czas na odbiór z automatu: 72 godz. (do ${ZippFormatters.formatDateTime(deadline)})."
      } else {
        baseNote
      }
    db.statusHistoryDao()
      .insert(
        StatusHistoryEntity(
          shipmentId = existing.id,
          trackingNumber = existing.trackingNumber,
          status = newStatus.name,
          locationText = loc,
          note = finalNote,
          actorName = actor.fullName,
          actorRole = role.labelPl,
          createdAt = now,
        )
      )
    emitNotification(
      userId = existing.ownerUserId,
      trackingNumber = existing.trackingNumber,
      title = if (isLockerDelivery) "Paczka w automacie (72 godz. na odbiór)" else "Status: ${newStatus.labelPl}",
      body =
        if (isLockerDelivery && deadline != null) {
          "Przesyłka ${ZippFormatters.groupTracking(existing.trackingNumber)} czeka w automacie do ${ZippFormatters.formatDateTime(deadline)}."
        } else {
          "Przesyłka ${ZippFormatters.groupTracking(existing.trackingNumber)} · $loc"
        },
    )
    logAudit(
      actor = actor,
      action = "ZMIANA_STATUSU",
      targetRef = existing.trackingNumber,
      details = "${newStatus.labelPl} w: $loc${if (note.isNotBlank()) " ($note)" else ""}",
    )
    return updated
  }

  suspend fun flushOfflineQueue(actor: UserEntity): Int {
    val pending = db.offlineQueueDao().getPending()
    var count = 0
    for (item in pending) {
      val existing = db.shipmentDao().findById(item.shipmentId) ?: continue
      val status = runCatching { ShipmentStatus.valueOf(item.newStatus) }.getOrNull() ?: continue
      val role = runCatching { UserRole.valueOf(actor.role) }.getOrDefault(UserRole.COURIER)
      applyStatusUpdate(
        existing = existing,
        newStatus = status,
        locationText = item.locationText,
        note = "${item.note} [zsynchronizowano]",
        actor = actor,
        role = role,
        hubId = null,
        assignCourierId = null,
        assignCourierName = null,
      )
      db.offlineQueueDao().markSynced(item.id)
      count++
    }
    return count
  }

  suspend fun assignCourier(
    adminOrSorter: UserEntity,
    trackingNumber: String,
    courier: UserEntity,
  ): Result<Unit> {
    val role = runCatching { UserRole.valueOf(adminOrSorter.role) }.getOrDefault(UserRole.CUSTOMER)
    if (!adminOrSorter.hasSortingAccess) {
      return Result.failure(SecurityException("Brak uprawnień do przypisywania kuriera."))
    }
    val existing = db.shipmentDao().findByTracking(trackingNumber)
      ?: return Result.failure(IllegalArgumentException("Nie znaleziono przesyłki."))
    applyStatusUpdate(
      existing = existing,
      newStatus = ShipmentStatus.ASSIGNED_TO_COURIER,
      locationText = existing.currentLocationText,
      note = "Przypisano do kuriera: ${courier.fullName}",
      actor = adminOrSorter,
      role = role,
      hubId = null,
      assignCourierId = courier.id,
      assignCourierName = courier.fullName,
    )
    return Result.success(Unit)
  }

  suspend fun markPhysicalLabelAttached(
    actor: UserEntity,
    trackingOrCode: String,
  ): Result<ShipmentEntity> {
    val role = runCatching { UserRole.valueOf(actor.role) }.getOrDefault(UserRole.CUSTOMER)
    if (!actor.hasStaffPortalAccess) {
      return Result.failure(SecurityException("Tylko pracownik Zipp może potwierdzić naklejenie etykiety fizycznej."))
    }
    val clean = trackingOrCode.filter { it.isDigit() }.ifEmpty { trackingOrCode.trim() }
    val existing =
      db.shipmentDao().findByTracking(clean)
        ?: return Result.failure(IllegalArgumentException("Nie znaleziono przesyłki: $clean"))
    if (existing.physicalLabelAttached) {
      return Result.success(existing)
    }
    val now = System.currentTimeMillis()
    val promotedStatus =
      if (existing.status == ShipmentStatus.CREATED.name || existing.status == ShipmentStatus.AWAITING_DROPOFF.name) {
        ShipmentStatus.ACCEPTED.name
      } else {
        existing.status
      }
    val updated = existing.copy(status = promotedStatus, physicalLabelAttached = true, updatedAt = now)
    db.shipmentDao().update(updated)
    db.statusHistoryDao()
      .insert(
        StatusHistoryEntity(
          shipmentId = existing.id,
          trackingNumber = existing.trackingNumber,
          status = promotedStatus,
          locationText = existing.currentLocationText,
          note =
            if (existing.digitalCode.isNotBlank()) {
              "Odczytano kod ${ZippFormatters.groupDigitalCode(existing.digitalCode)} — wydrukowano i naklejono etykietę fizyczną 100×150 mm."
            } else {
              "Wydrukowano i naklejono etykietę fizyczną 100×150 mm."
            },
          actorName = actor.fullName,
          actorRole = role.labelPl,
          createdAt = now,
        )
      )
    emitNotification(
      userId = existing.ownerUserId,
      trackingNumber = existing.trackingNumber,
      title = "Etykieta fizyczna naklejona",
      body = "Przesyłka ${ZippFormatters.groupTracking(existing.trackingNumber)} ma już etykietę fizyczną Zipp.",
    )
    logAudit(
      actor = actor,
      action = "NAKLEJENIE_ETYKIETY",
      targetRef = existing.trackingNumber,
      details = "Potwierdzono wydruk i naklejenie etykiety fizycznej.",
    )
    return Result.success(updated)
  }

  suspend fun deleteLocalShipmentByTracking(trackingNumber: String) {
    val clean = trackingNumber.filter { it.isDigit() }.ifEmpty { trackingNumber.trim() }
    if (clean.isBlank()) return
    db.statusHistoryDao().deleteByTracking(clean)
    db.notificationDao().deleteByTracking(clean)
    db.paymentDao().deleteByTracking(clean)
    db.offlineQueueDao().deleteByTracking(clean)
    db.shipmentDao().deleteByTracking(clean)
  }

  suspend fun deleteShipment(admin: UserEntity, trackingNumber: String): Result<Unit> {
    if (!admin.hasAdminAccess) {
      return Result.failure(SecurityException("Tylko Administrator może usuwać przesyłki."))
    }
    val clean = trackingNumber.filter { it.isDigit() }.ifEmpty { trackingNumber.trim() }
    val existing = db.shipmentDao().findByTracking(clean)
    deleteLocalShipmentByTracking(existing?.trackingNumber ?: clean)
    if (existing != null) {
      logAudit(
        actor = admin,
        action = "USUNIECIE_PRZESYLKI",
        targetRef = existing.trackingNumber,
        details = "Usunięto przesyłkę (${existing.senderCity} → ${existing.recipientCity}) wraz z historią i powiązanymi wpisami.",
      )
    }
    return Result.success(Unit)
  }

  suspend fun markAllNotificationsRead() {
    db.notificationDao().markAllRead()
  }

  suspend fun markNotificationRead(id: Long) {
    db.notificationDao().markRead(id)
  }

  private suspend fun emitNotification(
    userId: Long?,
    trackingNumber: String,
    title: String,
    body: String,
  ) {
    db.notificationDao()
      .insert(
        NotificationEntity(
          userId = userId,
          trackingNumber = trackingNumber,
          title = title,
          body = body,
        )
      )
    val notifId =
      ((System.currentTimeMillis() xor trackingNumber.hashCode().toLong()) and 0x7FFFFFFF).toInt()
    ZippNotificationHelper.showShipmentAlert(
      context = context,
      title = title,
      body = body,
      notificationId = if (notifId == 0) notifCounter.incrementAndGet() else notifId,
      trackingNumber = trackingNumber,
    )
  }

  suspend fun upsertCloudShipments(
    cloudList: List<CloudSharedShipment>,
    localUser: UserEntity,
    firebaseUid: String,
  ) = withContext(Dispatchers.IO) {
    for (cloud in cloudList) {
      val tracking = cloud.trackingNumber.trim()
      if (tracking.isBlank()) continue
      val existing = db.shipmentDao().findByTracking(tracking)
      val createdAtMs = cloud.createdAt?.toDate()?.time ?: System.currentTimeMillis()
      val updatedAtMs = cloud.updatedAt?.toDate()?.time ?: createdAtMs
      val statusEnum = enumValues<ShipmentStatus>().firstOrNull { it.name == cloud.status } ?: ShipmentStatus.AWAITING_DROPOFF
      val isLockerDelivery =
        statusEnum == ShipmentStatus.DELIVERED && ZippFormatters.isLockerMethod(cloud.deliveryMethod)
      val deadlineMs = cloud.pickupDeadlineAtMs ?: existing?.pickupDeadlineAt

      if (existing == null) {
        val (rLat, rLng) = ZippFormatters.cityCoordinates(cloud.recipientCity)
        val jitter = ((tracking.takeLast(3).toIntOrNull() ?: 123) % 40 - 20) * 0.0012
        val isSenderMatch =
          cloud.senderUid == firebaseUid ||
            (localUser.email.isNotBlank() && cloud.senderAccountEmail.equals(localUser.email, ignoreCase = true))
        val entity =
          ShipmentEntity(
            trackingNumber = tracking,
            ownerUserId = if (isSenderMatch) localUser.id else null,
            shipmentType = cloud.shipmentType,
            deliveryMethod = cloud.deliveryMethod,
            parcelSize = cloud.parcelSize,
            weightKg = cloud.weightKg,
            fragile = cloud.fragile,
            codAmountPln = cloud.codAmountPln,
            senderName = cloud.senderName,
            senderStreet = cloud.senderStreet,
            senderZip = cloud.senderZip,
            senderCity = cloud.senderCity,
            senderPhone = cloud.senderPhone,
            senderEmail = cloud.senderEmail.ifBlank { cloud.senderAccountEmail },
            recipientName = cloud.recipientName,
            recipientStreet = cloud.recipientStreet,
            recipientZip = cloud.recipientZip,
            recipientCity = cloud.recipientCity,
            recipientPhone = cloud.recipientPhone,
            recipientEmail = cloud.recipientEmail,
            recipientLat = rLat + jitter,
            recipientLng = rLng + jitter,
            maskRecipientPhone = cloud.maskRecipientPhone,
            notes = cloud.notes,
            referenceNumber = cloud.referenceNumber,
            labelFormat = cloud.labelFormat,
            digitalCode = cloud.digitalCode,
            physicalLabelAttached = cloud.physicalLabelAttached,
            status = statusEnum.name,
            currentHubId = null,
            currentLocationText = cloud.currentLocationText.ifBlank { cloud.senderCity },
            destinationCode = cloud.destinationCode.ifBlank { ZippFormatters.destinationCode(cloud.recipientCity, cloud.recipientZip) },
            regionCode = cloud.regionCode.ifBlank { ZippFormatters.regionCode(cloud.recipientZip) },
            assignedCourierName = cloud.assignedCourierName.ifBlank { null },
            pricePln = cloud.pricePln,
            paymentMethod = "EXTERNAL",
            paymentStatus = "UNKNOWN",
            pickupDeadlineAt = deadlineMs,
            lockerOpenedAtMs = cloud.lockerOpenedAtMs,
            pickupExtended = cloud.pickupExtended,
            redirectCount = cloud.redirectCount,
            sourcePartner = cloud.sourcePartner,
            externalOrderId = cloud.externalOrderId,
            createdAt = createdAtMs,
            updatedAt = updatedAtMs,
          )
        val insertedId = runCatching { db.shipmentDao().insert(entity) }.getOrNull() ?: continue
        db.statusHistoryDao()
          .insert(
            StatusHistoryEntity(
              shipmentId = insertedId,
              trackingNumber = tracking,
              status = ShipmentStatus.CREATED.name,
              locationText = "Kreator nadania Zipp",
              note = "Nadawca ${cloud.senderName} (${cloud.senderCity}) utworzył(a) przesyłkę.",
              actorName = cloud.senderName,
              actorRole = "Nadawca",
              createdAt = createdAtMs,
            )
          )
        if (statusEnum != ShipmentStatus.CREATED) {
          db.statusHistoryDao()
            .insert(
              StatusHistoryEntity(
                shipmentId = insertedId,
                trackingNumber = tracking,
                status = statusEnum.name,
                locationText = entity.currentLocationText,
                note = "Aktualny status przesyłki: ${statusEnum.labelPl}.",
                actorName = "System Zipp",
                actorRole = "System",
                createdAt = updatedAtMs.coerceAtLeast(createdAtMs + 1000L),
              )
            )
        }
        val isIncomingForMe =
          cloud.senderUid != firebaseUid &&
            cloud.recipientEmail.equals(localUser.email, ignoreCase = true)
        if (isIncomingForMe) {
          emitNotification(
            userId = localUser.id,
            trackingNumber = tracking,
            title = if (isLockerDelivery) "Paczka w automacie (72 godz. na odbiór)" else "Nowa paczka do Ciebie",
            body =
              if (isLockerDelivery && deadlineMs != null) {
                "Przesyłka od ${cloud.senderName} (${ZippFormatters.groupTracking(tracking)}) czeka w automacie do ${ZippFormatters.formatDateTime(deadlineMs)}."
              } else {
                "${cloud.senderName} (${cloud.senderCity}) nadał(a) przesyłkę ${ZippFormatters.groupTracking(tracking)} · ${statusEnum.labelPl}."
              },
          )
        }
      } else {
        val cloudCourier = cloud.assignedCourierName.ifBlank { null }
        val statusChanged = statusEnum.name != existing.status
        val isSenderMatch =
          cloud.senderUid == firebaseUid ||
            (localUser.email.isNotBlank() && cloud.senderAccountEmail.equals(localUser.email, ignoreCase = true))
        val needsOwnerBackfill = existing.ownerUserId == null && isSenderMatch
        val changed =
          statusChanged ||
            needsOwnerBackfill ||
            cloud.physicalLabelAttached != existing.physicalLabelAttached ||
            cloudCourier != existing.assignedCourierName ||
            cloud.notes != existing.notes ||
            cloud.deliveryMethod != existing.deliveryMethod ||
            (cloud.destinationCode.isNotBlank() && cloud.destinationCode != existing.destinationCode) ||
            cloud.recipientStreet != existing.recipientStreet ||
            cloud.recipientCity != existing.recipientCity ||
            cloud.lockerOpenedAtMs != existing.lockerOpenedAtMs ||
            cloud.pickupExtended != existing.pickupExtended ||
            cloud.redirectCount != existing.redirectCount ||
            (cloud.currentLocationText.isNotBlank() && cloud.currentLocationText != existing.currentLocationText) ||
            (deadlineMs != null && deadlineMs != existing.pickupDeadlineAt)
        if (changed) {
          val updated =
            existing.copy(
              ownerUserId = if (needsOwnerBackfill) localUser.id else existing.ownerUserId,
              status = statusEnum.name,
              deliveryMethod = cloud.deliveryMethod.ifBlank { existing.deliveryMethod },
              destinationCode = cloud.destinationCode.ifBlank { existing.destinationCode },
              regionCode = cloud.regionCode.ifBlank { existing.regionCode },
              recipientStreet = cloud.recipientStreet.ifBlank { existing.recipientStreet },
              recipientZip = cloud.recipientZip.ifBlank { existing.recipientZip },
              recipientCity = cloud.recipientCity.ifBlank { existing.recipientCity },
              currentLocationText = cloud.currentLocationText.ifBlank { existing.currentLocationText },
              physicalLabelAttached = cloud.physicalLabelAttached,
              assignedCourierName = cloudCourier,
              notes = cloud.notes,
              pickupDeadlineAt = deadlineMs,
              lockerOpenedAtMs = cloud.lockerOpenedAtMs ?: existing.lockerOpenedAtMs,
              pickupExtended = cloud.pickupExtended || existing.pickupExtended,
              redirectCount = maxOf(cloud.redirectCount, existing.redirectCount),
              sourcePartner = cloud.sourcePartner.ifBlank { existing.sourcePartner },
              externalOrderId = cloud.externalOrderId.ifBlank { existing.externalOrderId },
              updatedAt = updatedAtMs,
            )
          db.shipmentDao().update(updated)
          if (statusChanged) {
            db.statusHistoryDao()
              .insert(
                StatusHistoryEntity(
                  shipmentId = existing.id,
                  trackingNumber = tracking,
                  status = statusEnum.name,
                  locationText = updated.currentLocationText,
                  note = "Aktualizacja z chmury Zipp: ${statusEnum.labelPl}.",
                  actorName = "System Zipp",
                  actorRole = "System",
                  createdAt = updatedAtMs,
                )
              )
            emitNotification(
              userId = localUser.id,
              trackingNumber = tracking,
              title = if (isLockerDelivery) "Paczka w automacie (72 godz. na odbiór)" else "Status: ${statusEnum.labelPl}",
              body =
                if (isLockerDelivery && deadlineMs != null) {
                  "Przesyłka ${ZippFormatters.groupTracking(tracking)} czeka w automacie do ${ZippFormatters.formatDateTime(deadlineMs)}."
                } else {
                  "Przesyłka ${ZippFormatters.groupTracking(tracking)} · ${updated.currentLocationText}"
                },
            )
          }
        }
      }
    }
  }

  suspend fun recordLockerOpenLocal(trackingNumber: String, openedAtMs: Long, actor: UserEntity?) =
    withContext(Dispatchers.IO) {
      val existing = db.shipmentDao().findByTracking(trackingNumber) ?: return@withContext
      val updated = existing.copy(lockerOpenedAtMs = openedAtMs, updatedAt = openedAtMs)
      db.shipmentDao().update(updated)
      db.statusHistoryDao().insert(
        StatusHistoryEntity(
          shipmentId = existing.id,
          trackingNumber = existing.trackingNumber,
          status = existing.status,
          locationText = existing.currentLocationText,
          note = "Otwarto skrytkę zdalnie z aplikacji Zipp (${ZippFormatters.formatDateTime(openedAtMs)}).",
          actorName = actor?.fullName ?: "Odbiorca",
          actorRole = "Odbiorca",
          createdAt = openedAtMs,
        )
      )
    }

  suspend fun extendLockerDeadlineLocal(trackingNumber: String, newDeadlineAtMs: Long, actor: UserEntity?) =
    withContext(Dispatchers.IO) {
      val existing = db.shipmentDao().findByTracking(trackingNumber) ?: return@withContext
      val now = System.currentTimeMillis()
      val updated = existing.copy(pickupDeadlineAt = newDeadlineAtMs, pickupExtended = true, updatedAt = now)
      db.shipmentDao().update(updated)
      db.statusHistoryDao().insert(
        StatusHistoryEntity(
          shipmentId = existing.id,
          trackingNumber = existing.trackingNumber,
          status = existing.status,
          locationText = existing.currentLocationText,
          note = "Przedłużono czas odbioru w automacie o +24 godz. (do ${ZippFormatters.formatDateTime(newDeadlineAtMs)}).",
          actorName = actor?.fullName ?: "Odbiorca",
          actorRole = "Odbiorca",
          createdAt = now,
        )
      )
    }

  suspend fun redirectShipmentLocal(
    trackingNumber: String,
    deliveryMethod: String,
    destinationCode: String,
    regionCode: String,
    recipientStreet: String,
    recipientZip: String,
    recipientCity: String,
    notes: String,
    nextRedirectCount: Int,
    actor: UserEntity?,
  ) = withContext(Dispatchers.IO) {
    val existing = db.shipmentDao().findByTracking(trackingNumber) ?: return@withContext
    val now = System.currentTimeMillis()
    val updated =
      existing.copy(
        deliveryMethod = deliveryMethod,
        destinationCode = destinationCode,
        regionCode = regionCode,
        recipientStreet = recipientStreet,
        recipientZip = recipientZip,
        recipientCity = recipientCity,
        notes = notes,
        redirectCount = nextRedirectCount,
        updatedAt = now,
      )
    db.shipmentDao().update(updated)
    db.statusHistoryDao().insert(
      StatusHistoryEntity(
        shipmentId = existing.id,
        trackingNumber = existing.trackingNumber,
        status = existing.status,
        locationText = existing.currentLocationText,
        note = "Przekierowano paczkę na: $recipientStreet, $recipientZip $recipientCity ($destinationCode).",
        actorName = actor?.fullName ?: "Użytkownik",
        actorRole = "Użytkownik",
        createdAt = now,
      )
    )
  }

  private suspend fun logAudit(
    actor: UserEntity?,
    action: String,
    targetRef: String,
    details: String,
  ) {
    db.auditLogDao()
      .insert(
        AuditLogEntity(
          actorUserId = actor?.id,
          actorName = actor?.fullName ?: "Klient niezalogowany",
          actorRole = actor?.let { runCatching { UserRole.valueOf(it.role).labelPl }.getOrNull() } ?: "Klient",
          action = action,
          targetRef = targetRef,
          details = details,
        )
      )
  }
}
