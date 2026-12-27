package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zippDataStore by preferencesDataStore(name = "zipp_session_prefs")

class SessionPreferences(private val context: Context) {
  private val keyCurrentUserId = longPreferencesKey("current_user_id")
  private val keyCourierOfflineMode = booleanPreferencesKey("courier_offline_mode")
  private val keyMonoLabelLogo = booleanPreferencesKey("mono_label_logo")
  private val keyGithubRepo = stringPreferencesKey("zipp_github_repo")
  private val keyDismissedUpdateCode = intPreferencesKey("dismissed_update_version_code")
  private val keyThemeMode = intPreferencesKey("zipp_theme_mode") // 0 = System, 1 = Light, 2 = Dark
  private val keyPortalAdminClaimed = booleanPreferencesKey("portal_admin_password_claimed")
  private val keyActiveStaffUserId = longPreferencesKey("active_staff_user_id")
  private val keyAccountsPurgedV6 = booleanPreferencesKey("accounts_purged_v6")
  private val keyPendingUploadTrackings = stringSetPreferencesKey("pending_upload_trackings")
  private val keyBiometricLockEnabled = booleanPreferencesKey("biometric_lock_enabled")
  private val keyFavoriteLockerCodes = stringSetPreferencesKey("favorite_locker_codes")

  val currentUserId: Flow<Long?> =
    context.zippDataStore.data.map { prefs -> prefs[keyCurrentUserId] }

  val courierOfflineMode: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyCourierOfflineMode] ?: false }

  val monoLabelLogo: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyMonoLabelLogo] ?: false }

  val githubRepo: Flow<String> =
    context.zippDataStore.data.map { prefs -> prefs[keyGithubRepo].orEmpty() }

  val dismissedUpdateCode: Flow<Int> =
    context.zippDataStore.data.map { prefs -> prefs[keyDismissedUpdateCode] ?: 0 }

  val themeMode: Flow<Int> =
    context.zippDataStore.data.map { prefs -> prefs[keyThemeMode] ?: 0 }

  val portalAdminPasswordClaimed: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyPortalAdminClaimed] ?: false }

  val activeStaffUserId: Flow<Long?> =
    context.zippDataStore.data.map { prefs -> prefs[keyActiveStaffUserId] }

  val accountsPurgedV6: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyAccountsPurgedV6] ?: false }

  val pendingUploadTrackings: Flow<Set<String>> =
    context.zippDataStore.data.map { prefs -> prefs[keyPendingUploadTrackings].orEmpty() }

  val biometricLockEnabled: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyBiometricLockEnabled] ?: false }

  val favoriteLockerCodes: Flow<Set<String>> =
    context.zippDataStore.data.map { prefs -> prefs[keyFavoriteLockerCodes].orEmpty() }

  suspend fun setCurrentUserId(userId: Long?) {
    context.zippDataStore.edit { prefs ->
      if (userId == null) prefs.remove(keyCurrentUserId) else prefs[keyCurrentUserId] = userId
    }
  }

  suspend fun setCourierOfflineMode(enabled: Boolean) {
    context.zippDataStore.edit { prefs -> prefs[keyCourierOfflineMode] = enabled }
  }

  suspend fun setMonoLabelLogo(mono: Boolean) {
    context.zippDataStore.edit { prefs -> prefs[keyMonoLabelLogo] = mono }
  }

  suspend fun setGithubRepo(repo: String) {
    context.zippDataStore.edit { prefs -> prefs[keyGithubRepo] = repo }
  }

  suspend fun setDismissedUpdateCode(versionCode: Int) {
    context.zippDataStore.edit { prefs -> prefs[keyDismissedUpdateCode] = versionCode }
  }

  suspend fun setThemeMode(mode: Int) {
    context.zippDataStore.edit { prefs -> prefs[keyThemeMode] = mode.coerceIn(0, 2) }
  }

  suspend fun setPortalAdminPasswordClaimed(claimed: Boolean) {
    context.zippDataStore.edit { prefs -> prefs[keyPortalAdminClaimed] = claimed }
  }

  suspend fun setActiveStaffUserId(userId: Long?) {
    context.zippDataStore.edit { prefs ->
      if (userId == null) prefs.remove(keyActiveStaffUserId) else prefs[keyActiveStaffUserId] = userId
    }
  }

  suspend fun setAccountsPurgedV6(purged: Boolean) {
    context.zippDataStore.edit { prefs -> prefs[keyAccountsPurgedV6] = purged }
  }

  suspend fun addPendingUploadTracking(tracking: String) {
    val clean = tracking.trim()
    if (clean.isBlank()) return
    context.zippDataStore.edit { prefs ->
      prefs[keyPendingUploadTrackings] = prefs[keyPendingUploadTrackings].orEmpty() + clean
    }
  }

  suspend fun removePendingUploadTracking(tracking: String) {
    val clean = tracking.trim()
    context.zippDataStore.edit { prefs ->
      val current = prefs[keyPendingUploadTrackings].orEmpty()
      if (clean in current) {
        prefs[keyPendingUploadTrackings] = current - clean
      }
    }
  }

  suspend fun setBiometricLockEnabled(enabled: Boolean) {
    context.zippDataStore.edit { prefs -> prefs[keyBiometricLockEnabled] = enabled }
  }

  suspend fun toggleFavoriteLockerCode(code: String) {
    val clean = code.trim().uppercase()
    if (clean.isBlank()) return
    context.zippDataStore.edit { prefs ->
      val current = prefs[keyFavoriteLockerCodes].orEmpty()
      prefs[keyFavoriteLockerCodes] = if (clean in current) current - clean else current + clean
    }
  }
}
