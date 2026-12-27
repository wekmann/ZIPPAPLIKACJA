package com.example.background

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.ZippDatabase
import com.example.data.model.ShipmentStatus
import com.example.util.ZippFormatters
import com.example.util.ZippNotificationHelper
import com.example.widget.ZippParcelWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ZippParcelSyncJobService : JobService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

  override fun onStartJob(params: JobParameters?): Boolean {
    activeJob?.cancel()
    activeJob =
      serviceScope.launch {
        try {
          val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull()
          if (fbUser != null) {
            val cloudRepo = FirestoreSyncRepository(applicationContext)
            val result =
              cloudRepo.fetchMyShipmentsOnce(
                uid = fbUser.uid,
                email = fbUser.email.orEmpty(),
                isEmailVerified = fbUser.isEmailVerified,
              )
            val items = result.getOrNull()
            if (items != null) {
              val statusPrefs =
                applicationContext.getSharedPreferences(BG_STATUS_PREFS, Context.MODE_PRIVATE)
              val hasBaseline = statusPrefs.getBoolean(KEY_HAS_BASELINE, false)
              val editor = statusPrefs.edit()

              items.forEach { cloud ->
                val tr = cloud.trackingNumber.trim()
                if (tr.isBlank()) return@forEach
                val prevStatus = statusPrefs.getString("st_$tr", null)
                if (hasBaseline && prevStatus != cloud.status) {
                  val statusEnum =
                    enumValues<ShipmentStatus>().firstOrNull { it.name == cloud.status }
                      ?: ShipmentStatus.AWAITING_DROPOFF
                  val isLocker =
                    statusEnum == ShipmentStatus.DELIVERED &&
                      ZippFormatters.isLockerMethod(cloud.deliveryMethod)
                  val title =
                    when {
                      prevStatus == null -> "Nowa paczka w Zipp"
                      isLocker -> "Paczka czeka w automacie (72h)"
                      else -> "Status: ${statusEnum.labelPl}"
                    }
                  val body =
                    "${ZippFormatters.groupTracking(tr)} · ${cloud.currentLocationText.ifBlank { cloud.recipientCity }}"
                  val notifId = ((tr.hashCode() xor statusEnum.ordinal) and 0x7FFFFFFF).coerceAtLeast(2000)
                  ZippNotificationHelper.showShipmentAlert(
                    context = applicationContext,
                    title = title,
                    body = body,
                    notificationId = notifId,
                    trackingNumber = tr,
                  )
                }
                editor.putString("st_$tr", cloud.status)
              }
              editor.putBoolean(KEY_HAS_BASELINE, true).apply()

              // Refresh home screen widget from latest local database + cloud count if local DB exists
              val localShipments = ZippDatabase.getInstance(applicationContext).shipmentDao().observeAll().first()
              if (localShipments.isNotEmpty()) {
                ZippParcelWidgetProvider.updateFromShipments(applicationContext, localShipments)
              }
            }
          }
        } finally {
          jobFinished(params, false)
        }
      }
    return true
  }

  override fun onStopJob(params: JobParameters?): Boolean {
    activeJob?.cancel()
    return true
  }

  override fun onDestroy() {
    super.onDestroy()
    serviceScope.cancel()
  }

  companion object {
    private const val JOB_ID = 94021
    private const val BG_STATUS_PREFS = "zipp_bg_status_cache"
    private const val KEY_HAS_BASELINE = "has_baseline"

    fun schedulePeriodicSync(context: Context) {
      val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
      if (scheduler.getPendingJob(JOB_ID) != null) return
      val component = ComponentName(context, ZippParcelSyncJobService::class.java)
      val info =
        JobInfo.Builder(JOB_ID, component)
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
          .setPeriodic(15 * 60 * 1000L)
          .setPersisted(true)
          .build()
      runCatching { scheduler.schedule(info) }
    }
  }
}
