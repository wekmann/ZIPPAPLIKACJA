package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
  @Query("SELECT * FROM users ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
  suspend fun findByEmail(email: String): UserEntity?

  @Query("SELECT * FROM users WHERE username != '' AND LOWER(username) = LOWER(:username) LIMIT 1")
  suspend fun findByUsername(username: String): UserEntity?

  @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:login) OR (username != '' AND LOWER(username) = LOWER(:login)) LIMIT 1")
  suspend fun findByUsernameOrEmail(login: String): UserEntity?

  @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
  suspend fun findById(id: Long): UserEntity?

  @Query("SELECT COUNT(*) FROM users WHERE (role = 'ADMIN' OR isAdmin = 1) AND isActive = 1")
  suspend fun countAdmins(): Int

  @Query("SELECT COUNT(*) FROM users WHERE (role = 'ADMIN' OR isAdmin = 1) AND isActive = 1")
  fun observeAdminCount(): Flow<Int>

  @Query("SELECT * FROM users WHERE (role = 'COURIER' OR canDeliver = 1 OR isAdmin = 1) AND isActive = 1 ORDER BY fullName ASC")
  fun observeActiveCouriers(): Flow<List<UserEntity>>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(user: UserEntity): Long

  @Update
  suspend fun update(user: UserEntity)
}

@Dao
interface HubDao {
  @Query("SELECT * FROM hubs ORDER BY city ASC")
  fun observeAll(): Flow<List<HubEntity>>

  @Query("SELECT COUNT(*) FROM hubs")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAll(hubs: List<HubEntity>)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(hub: HubEntity): Long

  @Update
  suspend fun update(hub: HubEntity)
}

@Dao
interface ShipmentDao {
  @Query("SELECT * FROM shipments ORDER BY updatedAt DESC")
  fun observeAll(): Flow<List<ShipmentEntity>>

  @Query("SELECT * FROM shipments WHERE trackingNumber = :tracking OR (digitalCode != '' AND digitalCode = :tracking) LIMIT 1")
  fun observeByTracking(tracking: String): Flow<ShipmentEntity?>

  @Query("SELECT * FROM shipments WHERE trackingNumber = :tracking OR (digitalCode != '' AND digitalCode = :tracking) LIMIT 1")
  suspend fun findByTracking(tracking: String): ShipmentEntity?

  @Query("SELECT * FROM shipments WHERE id = :id LIMIT 1")
  suspend fun findById(id: Long): ShipmentEntity?

  @Query("SELECT COUNT(*) FROM shipments")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(shipment: ShipmentEntity): Long

  @Update
  suspend fun update(shipment: ShipmentEntity)

  @Query("DELETE FROM shipments WHERE trackingNumber = :tracking")
  suspend fun deleteByTracking(tracking: String)
}

@Dao
interface StatusHistoryDao {
  @Query("SELECT * FROM status_history WHERE trackingNumber = :tracking ORDER BY createdAt DESC")
  fun observeByTracking(tracking: String): Flow<List<StatusHistoryEntity>>

  @Query("SELECT * FROM status_history ORDER BY createdAt DESC LIMIT 100")
  fun observeRecent(): Flow<List<StatusHistoryEntity>>

  @Insert
  suspend fun insert(entry: StatusHistoryEntity): Long

  @Query("DELETE FROM status_history WHERE trackingNumber = :tracking")
  suspend fun deleteByTracking(tracking: String)
}

@Dao
interface AuditLogDao {
  @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 200")
  fun observeAll(): Flow<List<AuditLogEntity>>

  @Insert
  suspend fun insert(log: AuditLogEntity): Long
}

@Dao
interface NotificationDao {
  @Query("SELECT * FROM notifications ORDER BY createdAt DESC LIMIT 100")
  fun observeAll(): Flow<List<NotificationEntity>>

  @Query("UPDATE notifications SET isRead = 1")
  suspend fun markAllRead()

  @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
  suspend fun markRead(id: Long)

  @Insert
  suspend fun insert(notification: NotificationEntity): Long

  @Query("DELETE FROM notifications WHERE trackingNumber = :tracking")
  suspend fun deleteByTracking(tracking: String)
}

@Dao
interface PaymentDao {
  @Query("SELECT * FROM payments WHERE trackingNumber = :tracking ORDER BY createdAt DESC LIMIT 1")
  fun observeLatestForTracking(tracking: String): Flow<PaymentEntity?>

  @Query("SELECT * FROM payments ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<PaymentEntity>>

  @Insert
  suspend fun insert(payment: PaymentEntity): Long

  @Query("DELETE FROM payments WHERE trackingNumber = :tracking")
  suspend fun deleteByTracking(tracking: String)
}

@Dao
interface OfflineQueueDao {
  @Query("SELECT * FROM offline_queue ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<OfflineQueueEntity>>

  @Query("SELECT * FROM offline_queue WHERE isSynced = 0 ORDER BY createdAt ASC")
  suspend fun getPending(): List<OfflineQueueEntity>

  @Query("UPDATE offline_queue SET isSynced = 1 WHERE id = :id")
  suspend fun markSynced(id: Long)

  @Insert
  suspend fun insert(item: OfflineQueueEntity): Long

  @Query("DELETE FROM offline_queue WHERE trackingNumber = :tracking")
  suspend fun deleteByTracking(tracking: String)
}
