package com.example.data.firebase

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
  val providerInfoList =
    currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

  val authInfoJson =
    JSONObject().apply {
      put("userId", currentUser?.uid)
      put("email", currentUser?.email)
      put("emailVerified", currentUser?.isEmailVerified)
      put("tenantId", currentUser?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

  val errorInfoJson =
    JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val fullName: String = "",
  val email: String = "",
  val phone: String = "",
  val role: String = UserRole.CUSTOMER.name,
  val canSort: Boolean = false,
  val canDeliver: Boolean = false,
  val adminAccess: Boolean = false,
  val accountActive: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudSharedShipment(
  @DocumentId val id: String = "",
  val trackingNumber: String = "",
  val senderUid: String = "",
  val senderAccountEmail: String = "",
  val senderName: String = "",
  val senderStreet: String = "",
  val senderZip: String = "",
  val senderCity: String = "",
  val senderPhone: String = "",
  val senderEmail: String = "",
  val recipientName: String = "",
  val recipientStreet: String = "",
  val recipientZip: String = "",
  val recipientCity: String = "",
  val recipientPhone: String = "",
  val recipientEmail: String = "",
  val shipmentType: String = "PARCEL",
  val deliveryMethod: String = "COURIER_STANDARD",
  val parcelSize: String = "B",
  val weightKg: Double = 1.0,
  val fragile: Boolean = false,
  val codAmountPln: Double = 0.0,
  val pricePln: Double = 0.0,
  val labelFormat: String = "PRINTABLE_PDF",
  val digitalCode: String = "",
  val physicalLabelAttached: Boolean = false,
  val status: String = "AWAITING_DROPOFF",
  val currentLocationText: String = "",
  val destinationCode: String = "",
  val regionCode: String = "",
  val assignedCourierName: String = "",
  val notes: String = "",
  val referenceNumber: String = "",
  val maskRecipientPhone: Boolean = true,
  val pickupDeadlineAtMs: Long? = null,
  val lockerOpenedAtMs: Long? = null,
  val pickupExtended: Boolean = false,
  val redirectCount: Int = 0,
  val sourcePartner: String = "",
  val externalOrderId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudLocker(
  @DocumentId val id: String = "",
  val code: String = "",
  val name: String = "",
  val city: String = "",
  val zip: String = "",
  val street: String = "",
  val lat: Double = 50.0619,
  val lng: Double = 19.9369,
  val active: Boolean = true,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudAddressEntry(
  @DocumentId val id: String = "",
  val entryId: String = "",
  val entryType: String = "RECIPIENT", // SENDER, RECIPIENT, FAVORITE_LOCKER
  val label: String = "",
  val name: String = "",
  val street: String = "",
  val zip: String = "",
  val city: String = "",
  val phone: String = "",
  val email: String = "",
  val lockerCode: String = "",
  val isDefault: Boolean = false,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class SharedShipmentsSnapshot(
  val items: List<CloudSharedShipment>,
  val isFromServer: Boolean,
  val hasError: Boolean = false,
)

class FirestoreSyncRepository(private val db: FirebaseFirestore) {
  companion object {
    val BOOTSTRAP_ADMIN_EMAILS =
      setOf(
        "polsatsejmwojtaszko1@gmail.com",
        "wekman613@gmail.com",
      )

    fun isBootstrapAdminEmail(email: String?): Boolean =
      email?.trim()?.lowercase() in BOOTSTRAP_ADMIN_EMAILS

    fun formatFirestoreErrorPl(error: Throwable): String {
      val fsEx =
        generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
      return when (fsEx?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
          "Brak uprawnień do bazy Zipp (PERMISSION_DENIED). Wyloguj się i zaloguj ponownie przez Google."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
          "Brak połączenia z bazą Zipp (UNAVAILABLE). Sprawdź internet i spróbuj ponownie."
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
          "Przekroczono czas odpowiedzi bazy Zipp (DEADLINE_EXCEEDED). Spróbuj ponownie."
        FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
          "Baza Zipp wymaga indeksu lub aktualizacji konfiguracji (FAILED_PRECONDITION)."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
          "Sesja logowania wygasła (UNAUTHENTICATED). Zaloguj się ponownie."
        else -> {
          val codeTag = fsEx?.code?.name ?: "BLAD_SIECI"
          val msg = (fsEx?.message ?: error.localizedMessage ?: "nieznany błąd").take(140)
          "Błąd połączenia z bazą ($codeTag): $msg"
        }
      }
    }
  }

  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUser(): FirebaseUser =
    Firebase.auth.currentUser
      ?: throw IllegalStateException("Użytkownik musi być zalogowany przez Google.")

  suspend fun ensureUserProfile(user: FirebaseUser): Result<CloudUserProfile> {
    val uid = user.uid
    val path = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val isBootstrap = user.isEmailVerified && isBootstrapAdminEmail(user.email)
      val snap = docRef.get().await()
      if (snap.exists()) {
        val existing =
          snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: CloudUserProfile(userId = uid, fullName = user.displayName.orEmpty(), email = user.email.orEmpty())
        if (
          isBootstrap &&
            (existing.role != UserRole.ADMIN.name ||
              !existing.adminAccess ||
              !existing.canSort ||
              !existing.canDeliver ||
              !existing.accountActive)
        ) {
          docRef.update(
            mapOf(
              "role" to UserRole.ADMIN.name,
              "canSort" to true,
              "canDeliver" to true,
              "adminAccess" to true,
              "accountActive" to true,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
          Result.success(
            existing.copy(
              role = UserRole.ADMIN.name,
              canSort = true,
              canDeliver = true,
              adminAccess = true,
              accountActive = true,
            )
          )
        } else {
          Result.success(existing)
        }
      } else {
        val role = if (isBootstrap) UserRole.ADMIN.name else UserRole.CUSTOMER.name
        val payload =
          mapOf(
            "userId" to uid,
            "fullName" to (user.displayName?.take(120)?.ifBlank { "Użytkownik Zipp" } ?: "Użytkownik Zipp"),
            "email" to (user.email?.trim()?.lowercase()?.take(180) ?: ""),
            "role" to role,
            "canSort" to isBootstrap,
            "canDeliver" to isBootstrap,
            "adminAccess" to isBootstrap,
            "accountActive" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(payload).await()
        Result.success(
          CloudUserProfile(
            userId = uid,
            fullName = payload["fullName"] as String,
            email = payload["email"] as String,
            role = role,
            canSort = isBootstrap,
            canDeliver = isBootstrap,
            adminAccess = isBootstrap,
            accountActive = true,
          )
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeMyProfile(
    uid: String,
    onError: ((String) -> Unit)? = null,
  ): Flow<CloudUserProfile?> = flow {
    if (uid.isBlank()) {
      emit(null)
      return@flow
    }
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snap ->
          if (!snap.exists()) null
          else snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val ex = firestoreError ?: (error as? Exception)
          if (ex != null && Firebase.auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.GET, "users/$uid")
            onError?.invoke(formatFirestoreErrorPl(ex))
          }
        }
    )
  }

  private fun observeQuery(
    query: Query,
    path: String,
    uid: String,
    onError: ((String) -> Unit)? = null,
  ): Flow<SharedShipmentsSnapshot> = flow {
    emitAll(
      query
        .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
        .map { snap ->
          SharedShipmentsSnapshot(
            items = snap.toObjects(CloudSharedShipment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            isFromServer = !snap.metadata.isFromCache,
            hasError = false,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val ex = firestoreError ?: (error as? Exception)
          if (ex != null && Firebase.auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.LIST, path)
            onError?.invoke(formatFirestoreErrorPl(ex))
          }
          emit(SharedShipmentsSnapshot(items = emptyList(), isFromServer = false, hasError = true))
        }
    )
  }

  /**
   * Observes shipments created by the signed-in UID, created via Partner API on their
   * verified email (`senderAccountEmail`), AND incoming shipments addressed to `recipientEmail`.
   */
  fun observeMySharedShipments(
    uid: String,
    email: String,
    isEmailVerified: Boolean,
    onError: ((String) -> Unit)? = null,
  ): Flow<SharedShipmentsSnapshot> {
    if (uid.isBlank()) {
      return flowOf(SharedShipmentsSnapshot(items = emptyList(), isFromServer = false))
    }
    val sentByUidFlow =
      observeQuery(
        query = db.collection("shipments").whereEqualTo("senderUid", uid),
        path = "shipments?senderUid=$uid",
        uid = uid,
        onError = onError,
      )
    val cleanEmail = email.trim().lowercase()
    val sentByEmailFlow =
      if (cleanEmail.isNotBlank() && isEmailVerified) {
        observeQuery(
          query = db.collection("shipments").whereEqualTo("senderAccountEmail", cleanEmail),
          path = "shipments?senderAccountEmail=$cleanEmail",
          uid = uid,
          onError = onError,
        )
      } else {
        flowOf(SharedShipmentsSnapshot(items = emptyList(), isFromServer = true))
      }
    val incomingFlow =
      if (cleanEmail.isNotBlank() && isEmailVerified) {
        observeQuery(
          query = db.collection("shipments").whereEqualTo("recipientEmail", cleanEmail),
          path = "shipments?recipientEmail=$cleanEmail",
          uid = uid,
          onError = onError,
        )
      } else {
        flowOf(SharedShipmentsSnapshot(items = emptyList(), isFromServer = true))
      }

    return combine(sentByUidFlow, sentByEmailFlow, incomingFlow) { sentUid, sentEmail, incoming ->
      val merged = LinkedHashMap<String, CloudSharedShipment>()
      sentUid.items.forEach { if (it.trackingNumber.isNotBlank()) merged[it.trackingNumber] = it }
      sentEmail.items.forEach { if (it.trackingNumber.isNotBlank()) merged[it.trackingNumber] = it }
      incoming.items.forEach { if (it.trackingNumber.isNotBlank()) merged[it.trackingNumber] = it }
      SharedShipmentsSnapshot(
        items = merged.values.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L },
        isFromServer = sentUid.isFromServer && sentEmail.isFromServer && incoming.isFromServer,
        hasError = sentUid.hasError || sentEmail.hasError || incoming.hasError,
      )
    }
  }

  suspend fun fetchMyShipmentsOnce(
    uid: String,
    email: String,
    isEmailVerified: Boolean,
  ): Result<List<CloudSharedShipment>> {
    if (uid.isBlank()) return Result.success(emptyList())
    return try {
      val merged = LinkedHashMap<String, CloudSharedShipment>()
      val byUid = db.collection("shipments").whereEqualTo("senderUid", uid).get().await()
      byUid.toObjects(CloudSharedShipment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .forEach { if (it.trackingNumber.isNotBlank()) merged[it.trackingNumber] = it }
      val cleanEmail = email.trim().lowercase()
      if (cleanEmail.isNotBlank() && isEmailVerified) {
        val bySenderEmail = db.collection("shipments").whereEqualTo("senderAccountEmail", cleanEmail).get().await()
        bySenderEmail.toObjects(CloudSharedShipment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .forEach { if (it.trackingNumber.isNotBlank()) merged[it.trackingNumber] = it }
        val byRecipient = db.collection("shipments").whereEqualTo("recipientEmail", cleanEmail).get().await()
        byRecipient.toObjects(CloudSharedShipment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .forEach { if (it.trackingNumber.isNotBlank()) merged[it.trackingNumber] = it }
      }
      Result.success(merged.values.toList())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun observeActiveLockers(): Flow<List<CloudLocker>> = flow {
    emitAll(
      db.collection("lockers")
        .whereEqualTo("active", true)
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudLocker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareBy<CloudLocker> { it.city.lowercase() }.thenBy { it.code.lowercase() })
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          emit(emptyList())
        }
    )
  }

  fun observeAddressBook(uid: String): Flow<List<CloudAddressEntry>> = flow {
    if (uid.isBlank()) {
      emit(emptyList())
      return@flow
    }
    emitAll(
      db.collection("users").document(uid).collection("address_book")
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudAddressEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareByDescending<CloudAddressEntry> { it.isDefault }.thenBy { it.label.lowercase() })
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          emit(emptyList())
        }
    )
  }

  suspend fun saveAddressBookEntry(uid: String, entry: CloudAddressEntry): Result<Unit> {
    val cleanId =
      entry.entryId
        .ifBlank { "addr_${System.currentTimeMillis()}" }
        .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .take(64)
    val path = "users/$uid/address_book/$cleanId"
    return try {
      requireUser()
      val payload =
        mapOf(
          "entryId" to cleanId,
          "entryType" to entry.entryType.take(24),
          "label" to entry.label.trim().ifBlank { entry.name.ifBlank { "Adres Zipp" } }.take(100),
          "name" to entry.name.trim().take(120),
          "street" to entry.street.trim().take(180),
          "zip" to entry.zip.trim().take(20),
          "city" to entry.city.trim().take(80),
          "phone" to entry.phone.trim().take(40),
          "email" to entry.email.trim().lowercase().take(180),
          "lockerCode" to entry.lockerCode.trim().uppercase().take(32),
          "isDefault" to entry.isDefault,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("users").document(uid).collection("address_book").document(cleanId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteAddressBookEntry(uid: String, entryId: String): Result<Unit> {
    val path = "users/$uid/address_book/$entryId"
    return try {
      requireUser()
      db.collection("users").document(uid).collection("address_book").document(entryId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  fun observeAllShipmentsForStaff(
    uid: String,
    onError: ((String) -> Unit)? = null,
  ): Flow<SharedShipmentsSnapshot> {
    if (uid.isBlank()) {
      return flowOf(SharedShipmentsSnapshot(items = emptyList(), isFromServer = false))
    }
    return observeQuery(
      query = db.collection("shipments"),
      path = "shipments",
      uid = uid,
      onError = onError,
    )
  }

  fun observeAllUsersForAdmin(uid: String): Flow<List<CloudUserProfile>> = flow {
    if (uid.isBlank()) {
      emit(emptyList())
      return@flow
    }
    emitAll(
      db.collection("users")
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val ex = firestoreError ?: (error as? Exception)
          if (ex != null && Firebase.auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.LIST, "users")
          }
          emit(emptyList())
        }
    )
  }

  suspend fun updateCloudUserPermissions(
    targetUid: String,
    canSort: Boolean,
    canDeliver: Boolean,
    adminAccess: Boolean,
    accountActive: Boolean,
  ): Result<Unit> {
    val path = "users/$targetUid"
    return try {
      requireUser()
      val effectiveRole =
        when {
          adminAccess -> UserRole.ADMIN.name
          canSort -> UserRole.SORTING_WORKER.name
          canDeliver -> UserRole.COURIER.name
          else -> UserRole.CUSTOMER.name
        }
      db.collection("users").document(targetUid).update(
        mapOf(
          "role" to effectiveRole,
          "canSort" to canSort,
          "canDeliver" to canDeliver,
          "adminAccess" to adminAccess,
          "accountActive" to accountActive,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun syncSharedShipment(
    shipment: ShipmentEntity,
    isStaffUpdate: Boolean = false,
  ): Result<Unit> {
    var docPath = "shipments/${shipment.trackingNumber}"
    return try {
      val user = requireUser()
      val uid = user.uid
      val accountEmail = user.email?.trim()?.lowercase().orEmpty().take(180)
      val docRef = db.collection("shipments").document(shipment.trackingNumber)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        val currentCloudStatus = existing.getString("status").orEmpty()
        val senderAllowedStatuses = setOf("CREATED", "AWAITING_DROPOFF", "ACCEPTED")
        if (!isStaffUpdate && currentCloudStatus !in senderAllowedStatuses) {
          // Staff already progressed this shipment; never regress or trigger permission errors.
          return Result.success(Unit)
        }
        val updateMap =
          buildMap<String, Any> {
            put(
              "status",
              if (!isStaffUpdate && shipment.status !in senderAllowedStatuses) currentCloudStatus.ifBlank { "AWAITING_DROPOFF" }
              else shipment.status,
            )
            put("currentLocationText", shipment.currentLocationText.ifBlank { shipment.senderCity }.take(180))
            put("physicalLabelAttached", shipment.physicalLabelAttached)
            if (isStaffUpdate) {
              shipment.assignedCourierName?.take(120)?.let { put("assignedCourierName", it) }
              shipment.pickupDeadlineAt?.takeIf { it > 0L }?.let { put("pickupDeadlineAtMs", it) }
            }
            put("updatedAt", FieldValue.serverTimestamp())
          }
        docRef.update(updateMap).await()
      } else {
        val payload =
          mapOf<String, Any?>(
            "trackingNumber" to shipment.trackingNumber,
            "senderUid" to uid,
            "senderAccountEmail" to accountEmail,
            "senderName" to shipment.senderName.ifBlank { user.displayName ?: "Nadawca Zipp" }.take(120),
            "senderStreet" to shipment.senderStreet.take(180),
            "senderZip" to shipment.senderZip.take(20),
            "senderCity" to shipment.senderCity.ifBlank { "Polska" }.take(80),
            "senderPhone" to shipment.senderPhone.take(40),
            "senderEmail" to shipment.senderEmail.trim().lowercase().ifBlank { accountEmail }.take(180),
            "recipientName" to shipment.recipientName.ifBlank { "Odbiorca Zipp" }.take(120),
            "recipientStreet" to shipment.recipientStreet.take(180),
            "recipientZip" to shipment.recipientZip.take(20),
            "recipientCity" to shipment.recipientCity.ifBlank { "Polska" }.take(80),
            "recipientPhone" to shipment.recipientPhone.take(40),
            "recipientEmail" to shipment.recipientEmail.trim().lowercase().take(180),
            "shipmentType" to shipment.shipmentType,
            "deliveryMethod" to shipment.deliveryMethod,
            "parcelSize" to shipment.parcelSize,
            "weightKg" to shipment.weightKg.coerceIn(0.1, 1000.0),
            "fragile" to shipment.fragile,
            "codAmountPln" to shipment.codAmountPln.coerceIn(0.0, 100000.0),
            "pricePln" to shipment.pricePln.coerceIn(0.0, 100000.0),
            "labelFormat" to shipment.labelFormat,
            "digitalCode" to shipment.digitalCode.take(16),
            "physicalLabelAttached" to shipment.physicalLabelAttached,
            "status" to shipment.status,
            "currentLocationText" to shipment.currentLocationText.ifBlank { shipment.senderCity }.take(180),
            "destinationCode" to shipment.destinationCode.take(32),
            "regionCode" to shipment.regionCode.take(16),
            "assignedCourierName" to shipment.assignedCourierName?.take(120),
            "notes" to shipment.notes.take(300),
            "referenceNumber" to shipment.referenceNumber.take(80),
            "maskRecipientPhone" to shipment.maskRecipientPhone,
            "pickupDeadlineAtMs" to shipment.pickupDeadlineAt?.takeIf { it > 0L },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun openLockerRemotely(trackingNumber: String, openedAtMs: Long): Result<Unit> {
    val docPath = "shipments/$trackingNumber"
    return try {
      requireUser()
      db.collection("shipments").document(trackingNumber).update(
        mapOf(
          "lockerOpenedAtMs" to openedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun extendLockerPickupDeadline(trackingNumber: String, newDeadlineAtMs: Long): Result<Unit> {
    val docPath = "shipments/$trackingNumber"
    return try {
      requireUser()
      db.collection("shipments").document(trackingNumber).update(
        mapOf(
          "pickupDeadlineAtMs" to newDeadlineAtMs,
          "pickupExtended" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun redirectShipment(
    trackingNumber: String,
    deliveryMethod: String,
    destinationCode: String,
    regionCode: String,
    recipientStreet: String,
    recipientZip: String,
    recipientCity: String,
    notes: String,
    nextRedirectCount: Int,
  ): Result<Unit> {
    val docPath = "shipments/$trackingNumber"
    return try {
      requireUser()
      db.collection("shipments").document(trackingNumber).update(
        mapOf(
          "deliveryMethod" to deliveryMethod,
          "destinationCode" to destinationCode.take(32),
          "regionCode" to regionCode.take(16),
          "recipientStreet" to recipientStreet.take(180),
          "recipientZip" to recipientZip.take(20),
          "recipientCity" to recipientCity.take(80),
          "notes" to notes.take(300),
          "redirectCount" to nextRedirectCount.coerceIn(1, 3),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteShipment(trackingNumber: String): Result<Unit> {
    var docPath = "shipments/$trackingNumber"
    return try {
      requireUser()
      val docRef = db.collection("shipments").document(trackingNumber)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
