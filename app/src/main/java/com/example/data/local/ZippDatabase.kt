package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      UserEntity::class,
      HubEntity::class,
      ShipmentEntity::class,
      StatusHistoryEntity::class,
      AuditLogEntity::class,
      NotificationEntity::class,
      PaymentEntity::class,
      OfflineQueueEntity::class,
    ],
  version = 7,
  exportSchema = false,
)
abstract class ZippDatabase : RoomDatabase() {
  abstract fun userDao(): UserDao

  abstract fun hubDao(): HubDao

  abstract fun shipmentDao(): ShipmentDao

  abstract fun statusHistoryDao(): StatusHistoryDao

  abstract fun auditLogDao(): AuditLogDao

  abstract fun notificationDao(): NotificationDao

  abstract fun paymentDao(): PaymentDao

  abstract fun offlineQueueDao(): OfflineQueueDao

  companion object {
    @Volatile private var INSTANCE: ZippDatabase? = null

    private const val LEGACY_FAKE_TRACKINGS =
      "'2612194829103741','2612197351208492','2612191104839205','2612198842091736','2612185510394827'"

    private const val LEGACY_FAKE_EMAILS =
      "'wysylka@kawapalarnia.pl','marek.z@example.pl','biuro@forma.pl','sekretariat@kancelarialex.pl','sklep@modamiejska.pl','anna.kowalska@example.pl','piotr.nowak@example.pl','k.wisniewska@example.pl','t.lewandowski@example.pl','ewa.kaminska@example.pl'"

    private const val LEGACY_FAKE_HUB_CODES =
      "'WAW-01','KRK-01','GDN-01','WRO-01','POZ-01'"

    fun purgeLegacyRows(db: SupportSQLiteDatabase) {
      db.execSQL("DELETE FROM payments WHERE trackingNumber IN ($LEGACY_FAKE_TRACKINGS)")
      db.execSQL("DELETE FROM notifications WHERE trackingNumber IN ($LEGACY_FAKE_TRACKINGS)")
      db.execSQL("DELETE FROM status_history WHERE trackingNumber IN ($LEGACY_FAKE_TRACKINGS)")
      db.execSQL("DELETE FROM offline_queue WHERE trackingNumber IN ($LEGACY_FAKE_TRACKINGS)")
      db.execSQL(
        "DELETE FROM shipments WHERE trackingNumber IN ($LEGACY_FAKE_TRACKINGS) " +
          "OR LOWER(senderEmail) IN ($LEGACY_FAKE_EMAILS) " +
          "OR LOWER(recipientEmail) IN ($LEGACY_FAKE_EMAILS)"
      )
      db.execSQL("DELETE FROM notifications WHERE trackingNumber NOT IN (SELECT trackingNumber FROM shipments)")
      db.execSQL("DELETE FROM audit_logs WHERE action = 'INICJALIZACJA_BAZY'")
      db.execSQL(
        "UPDATE shipments SET currentHubId = NULL WHERE currentHubId IN " +
          "(SELECT id FROM hubs WHERE code IN ($LEGACY_FAKE_HUB_CODES))"
      )
      db.execSQL("DELETE FROM hubs WHERE code IN ($LEGACY_FAKE_HUB_CODES)")
    }

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE shipments ADD COLUMN digitalCode TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE shipments ADD COLUMN physicalLabelAttached INTEGER NOT NULL DEFAULT 0")
          purgeLegacyRows(db)
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          purgeLegacyRows(db)
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE shipments ADD COLUMN pickupDeadlineAt INTEGER")
          db.execSQL("ALTER TABLE users ADD COLUMN username TEXT NOT NULL DEFAULT ''")
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE users ADD COLUMN canSort INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE users ADD COLUMN canDeliver INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE users ADD COLUMN isAdmin INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE users ADD COLUMN mustSetPassword INTEGER NOT NULL DEFAULT 0")
          db.execSQL("UPDATE users SET isAdmin = 1, canSort = 1, canDeliver = 1 WHERE role = 'ADMIN'")
          db.execSQL("UPDATE users SET canSort = 1 WHERE role = 'SORTING_WORKER'")
          db.execSQL("UPDATE users SET canDeliver = 1 WHERE role = 'COURIER'")
        }
      }

    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("DELETE FROM audit_logs")
          db.execSQL("DELETE FROM offline_queue")
          db.execSQL("DELETE FROM users")
          db.execSQL("UPDATE shipments SET ownerUserId = NULL")
        }
      }

    val MIGRATION_6_7 =
      object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE shipments ADD COLUMN lockerOpenedAtMs INTEGER")
          db.execSQL("ALTER TABLE shipments ADD COLUMN pickupExtended INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE shipments ADD COLUMN redirectCount INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE shipments ADD COLUMN sourcePartner TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE shipments ADD COLUMN externalOrderId TEXT NOT NULL DEFAULT ''")
        }
      }

    fun getInstance(context: Context): ZippDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                ZippDatabase::class.java,
                "zipp_logistics.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
