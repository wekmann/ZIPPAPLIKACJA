package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zippDataStore by preferencesDataStore(name = "zipp_session_prefs")

class SessionPreferences(private val context: Context) {
  private val keyCurrentUserId = longPreferencesKey("current_user_id")
  private val keyCourierOfflineMode = booleanPreferencesKey("courier_offline_mode")
  private val keyMonoLabelLogo = booleanPreferencesKey("mono_label_logo")

  val currentUserId: Flow<Long?> =
    context.zippDataStore.data.map { prefs -> prefs[keyCurrentUserId] }

  val courierOfflineMode: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyCourierOfflineMode] ?: false }

  val monoLabelLogo: Flow<Boolean> =
    context.zippDataStore.data.map { prefs -> prefs[keyMonoLabelLogo] ?: false }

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
}
