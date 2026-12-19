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
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudShipment(
  @DocumentId val id: String = "",
  val userId: String = "",
  val trackingNumber: String = "",
  val status: String = "",
  val senderCity: String = "",
  val recipientName: String = "",
  val recipientCity: String = "",
  val pricePln: Double = 0.0,
  val labelFormat: String = "PRINTABLE_PDF",
  val digitalCode: String = "",
  val physicalLabelAttached: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

class FirestoreSyncRepository(private val db: FirebaseFirestore) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    Firebase.auth.currentUser?.uid
      ?: throw IllegalStateException("Użytkownik musi być zalogowany przez Google.")

  suspend fun ensureUserProfile(user: FirebaseUser): Result<CloudUserProfile> {
    val uid = user.uid
    val path = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val snap = docRef.get().await()
      if (snap.exists()) {
        val existing =
          snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: CloudUserProfile(userId = uid, fullName = user.displayName.orEmpty(), email = user.email.orEmpty())
        Result.success(existing)
      } else {
        val role =
          if (user.isEmailVerified && user.email.equals("polsatsejmwojtaszko1@gmail.com", ignoreCase = true)) {
            UserRole.ADMIN.name
          } else {
            UserRole.CUSTOMER.name
          }
        val payload =
          mapOf(
            "userId" to uid,
            "fullName" to (user.displayName?.take(120)?.ifBlank { "Użytkownik Zipp" } ?: "Użytkownik Zipp"),
            "email" to (user.email?.take(180) ?: ""),
            "role" to role,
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

  fun observeUserShipments(uid: String): Flow<List<CloudShipment>> = flow {
    if (uid.isBlank()) return@flow
    val path = "users/$uid/shipments"
    emitAll(
      db.collection("users").document(uid).collection("shipments")
        .snapshots()
        .map { snap -> snap.toObjects(CloudShipment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val ex = firestoreError ?: (error as? Exception)
          if (ex != null && Firebase.auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun syncShipment(shipment: ShipmentEntity): Result<Unit> {
    var docPath = "users/unauthenticated/shipments/${shipment.trackingNumber}"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("shipments").document(shipment.trackingNumber)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(
          mapOf(
            "status" to shipment.status,
            "physicalLabelAttached" to shipment.physicalLabelAttached,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        val payload =
          mapOf(
            "userId" to uid,
            "trackingNumber" to shipment.trackingNumber,
            "status" to shipment.status,
            "senderCity" to shipment.senderCity.take(80),
            "recipientName" to shipment.recipientName.take(120),
            "recipientCity" to shipment.recipientCity.take(80),
            "pricePln" to shipment.pricePln,
            "labelFormat" to shipment.labelFormat,
            "digitalCode" to shipment.digitalCode.take(16),
            "physicalLabelAttached" to shipment.physicalLabelAttached,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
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

  suspend fun deleteShipment(trackingNumber: String): Result<Unit> {
    var docPath = "users/unauthenticated/shipments/$trackingNumber"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("shipments").document(trackingNumber)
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
