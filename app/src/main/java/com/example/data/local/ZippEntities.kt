package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users", indices = [Index(value = ["email"], unique = true)])
data class UserEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fullName: String,
  val username: String = "",
  val email: String,
  val phone: String,
  val role: String,
  val assignedHubId: Long? = null,
  val passwordHash: String,
  val passwordSalt: String,
  val isActive: Boolean = true,
  val canSort: Boolean = false,
  val canDeliver: Boolean = false,
  val isAdmin: Boolean = false,
  val mustSetPassword: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
) {
  val hasAdminAccess: Boolean
    get() = isAdmin || role == "ADMIN"

  val hasSortingAccess: Boolean
    get() = hasAdminAccess || canSort || role == "SORTING_WORKER"

  val hasCourierAccess: Boolean
    get() = hasAdminAccess || canDeliver || role == "COURIER"

  val hasStaffPortalAccess: Boolean
    get() = hasAdminAccess || hasSortingAccess || hasCourierAccess
}

@Entity(tableName = "hubs", indices = [Index(value = ["code"], unique = true)])
data class HubEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val code: String,
  val name: String,
  val city: String,
  val address: String,
  val regionCode: String,
  val latitude: Double,
  val longitude: Double,
  val isActive: Boolean = true,
)

@Entity(tableName = "shipments", indices = [Index(value = ["trackingNumber"], unique = true)])
data class ShipmentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val trackingNumber: String,
  val ownerUserId: Long? = null,
  val shipmentType: String,
  val deliveryMethod: String,
  val parcelSize: String,
  val weightKg: Double,
  val fragile: Boolean = false,
  val codAmountPln: Double = 0.0,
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
  val recipientLat: Double,
  val recipientLng: Double,
  val maskRecipientPhone: Boolean = true,
  val notes: String = "",
  val referenceNumber: String = "",
  val labelFormat: String,
  val digitalCode: String = "",
  val physicalLabelAttached: Boolean = false,
  val status: String,
  val currentHubId: Long? = null,
  val currentLocationText: String,
  val destinationCode: String,
  val regionCode: String,
  val assignedCourierId: Long? = null,
  val assignedCourierName: String? = null,
  val pricePln: Double,
  val paymentMethod: String,
  val paymentStatus: String,
  val pickupDeadlineAt: Long? = null,
  val lockerOpenedAtMs: Long? = null,
  val pickupExtended: Boolean = false,
  val redirectCount: Int = 0,
  val sourcePartner: String = "",
  val externalOrderId: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "status_history",
  foreignKeys =
    [
      ForeignKey(
        entity = ShipmentEntity::class,
        parentColumns = ["id"],
        childColumns = ["shipmentId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("shipmentId")],
)
data class StatusHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val shipmentId: Long,
  val trackingNumber: String,
  val status: String,
  val locationText: String,
  val note: String,
  val actorName: String,
  val actorRole: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val actorUserId: Long? = null,
  val actorName: String,
  val actorRole: String,
  val action: String,
  val targetRef: String,
  val details: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notifications")
data class NotificationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long? = null,
  val trackingNumber: String,
  val title: String,
  val body: String,
  val isRead: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "payments")
data class PaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val shipmentId: Long,
  val trackingNumber: String,
  val receiptNumber: String,
  val method: String,
  val status: String,
  val amountPln: Double,
  val paidAmountPln: Double,
  val changePln: Double,
  val providerRef: String,
  val isSandbox: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "offline_queue")
data class OfflineQueueEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val shipmentId: Long,
  val trackingNumber: String,
  val newStatus: String,
  val note: String,
  val locationText: String,
  val actorUserId: Long?,
  val actorName: String,
  val actorRole: String,
  val isSynced: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)
