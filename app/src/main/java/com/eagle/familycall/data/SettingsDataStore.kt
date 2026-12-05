package com.eagle.familycall.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eagleSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "eagle_family_settings")

data class AppSettings(
    val defaultSpeakerForAudio: Boolean = false,
    val hdVideoEnabled: Boolean = true,
    val lowDataAudioMode: Boolean = false,
    val incomingCallNotifications: Boolean = true,
    val callVibration: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val glassSurfaceIntensity: String = "Balanced" // Subtle, Balanced, Rich
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_SPEAKER_AUDIO = booleanPreferencesKey("default_speaker_audio")
        val HD_VIDEO_ENABLED = booleanPreferencesKey("hd_video_enabled")
        val LOW_DATA_AUDIO = booleanPreferencesKey("low_data_audio")
        val INCOMING_NOTIFICATIONS = booleanPreferencesKey("incoming_notifications")
        val CALL_VIBRATION = booleanPreferencesKey("call_vibration")
        val SHOW_ONLINE_STATUS = booleanPreferencesKey("show_online_status")
        val GLASS_INTENSITY = stringPreferencesKey("glass_intensity")
    }

    val settingsFlow: Flow<AppSettings> = context.eagleSettingsDataStore.data.map { prefs ->
        AppSettings(
            defaultSpeakerForAudio = prefs[Keys.DEFAULT_SPEAKER_AUDIO] ?: false,
            hdVideoEnabled = prefs[Keys.HD_VIDEO_ENABLED] ?: true,
            lowDataAudioMode = prefs[Keys.LOW_DATA_AUDIO] ?: false,
            incomingCallNotifications = prefs[Keys.INCOMING_NOTIFICATIONS] ?: true,
            callVibration = prefs[Keys.CALL_VIBRATION] ?: true,
            showOnlineStatus = prefs[Keys.SHOW_ONLINE_STATUS] ?: true,
            glassSurfaceIntensity = prefs[Keys.GLASS_INTENSITY] ?: "Balanced"
        )
    }

    suspend fun setDefaultSpeakerForAudio(enabled: Boolean) {
        context.eagleSettingsDataStore.edit { it[Keys.DEFAULT_SPEAKER_AUDIO] = enabled }
    }

    suspend fun setHdVideoEnabled(enabled: Boolean) {
        context.eagleSettingsDataStore.edit { it[Keys.HD_VIDEO_ENABLED] = enabled }
    }

    suspend fun setLowDataAudioMode(enabled: Boolean) {
        context.eagleSettingsDataStore.edit { it[Keys.LOW_DATA_AUDIO] = enabled }
    }

    suspend fun setIncomingCallNotifications(enabled: Boolean) {
        context.eagleSettingsDataStore.edit { it[Keys.INCOMING_NOTIFICATIONS] = enabled }
    }

    suspend fun setCallVibration(enabled: Boolean) {
        context.eagleSettingsDataStore.edit { it[Keys.CALL_VIBRATION] = enabled }
    }

    suspend fun setShowOnlineStatus(enabled: Boolean) {
        context.eagleSettingsDataStore.edit { it[Keys.SHOW_ONLINE_STATUS] = enabled }
    }

    suspend fun setGlassIntensity(value: String) {
        context.eagleSettingsDataStore.edit { it[Keys.GLASS_INTENSITY] = value }
    }
}
