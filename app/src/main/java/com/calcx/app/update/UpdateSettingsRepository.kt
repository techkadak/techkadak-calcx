package com.calcx.app.update

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.updateDataStore by preferencesDataStore(name = "update_settings")

/**
 * Persistent update preferences via DataStore.
 * Thread-safe and flow-based.
 */
@Singleton
class UpdateSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val AUTO_CHECK = booleanPreferencesKey("auto_check")
        val NOTIFY = booleanPreferencesKey("notify")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val MOBILE_DATA = booleanPreferencesKey("mobile_data")
        val CHANNEL = stringPreferencesKey("channel")
        val CHECK_FREQ_MINUTES = intPreferencesKey("check_freq")
        val LAST_CHECK = longPreferencesKey("last_check")
        val SEEN_RELEASE_NOTES = stringPreferencesKey("seen_release_notes")
        val SHOWN_WHATSNEW_FOR = intPreferencesKey("shown_whatsnew_for")
        val LAST_MANIFEST = stringPreferencesKey("last_manifest_json")
    }

    val autoCheck: Flow<Boolean> = context.updateDataStore.data.map { it[Keys.AUTO_CHECK] ?: true }
    val notifyEnabled: Flow<Boolean> = context.updateDataStore.data.map { it[Keys.NOTIFY] ?: true }
    val wifiOnly: Flow<Boolean> = context.updateDataStore.data.map { it[Keys.WIFI_ONLY] ?: true }
    val mobileDataAllowed: Flow<Boolean> = context.updateDataStore.data.map { it[Keys.MOBILE_DATA] ?: false }

    val channel: Flow<UpdateChannel> =
        context.updateDataStore.data.map { UpdateChannel.fromId(it[Keys.CHANNEL]) }

    val checkFrequencyMinutes: Flow<Int> =
        context.updateDataStore.data.map { it[Keys.CHECK_FREQ_MINUTES] ?: 240 }

    val lastCheck: Flow<Long> = context.updateDataStore.data.map { it[Keys.LAST_CHECK] ?: 0L }

    suspend fun setAutoCheck(value: Boolean) {
        context.updateDataStore.edit { it[Keys.AUTO_CHECK] = value }
    }

    suspend fun setNotifyEnabled(value: Boolean) {
        context.updateDataStore.edit { it[Keys.NOTIFY] = value }
    }

    suspend fun setWifiOnly(value: Boolean) {
        context.updateDataStore.edit { it[Keys.WIFI_ONLY] = value }
    }

    suspend fun setMobileDataAllowed(value: Boolean) {
        context.updateDataStore.edit { it[Keys.MOBILE_DATA] = value }
    }

    suspend fun setChannel(channel: UpdateChannel) {
        context.updateDataStore.edit { it[Keys.CHANNEL] = channel.id }
    }

    suspend fun setCheckFrequencyMinutes(minutes: Int) {
        context.updateDataStore.edit { it[Keys.CHECK_FREQ_MINUTES] = minutes }
    }

    suspend fun setLastCheck(time: Long = System.currentTimeMillis()) {
        context.updateDataStore.edit { it[Keys.LAST_CHECK] = time }
    }

    val seenReleaseNotes: Flow<Set<String>> =
        context.updateDataStore.data.map { raw ->
            (raw[Keys.SEEN_RELEASE_NOTES] ?: "")
                .split(",").filter { it.isNotBlank() }.toSet()
        }

    suspend fun markReleaseNotesSeen(versionName: String) {
        context.updateDataStore.edit { prefs ->
            val current = (prefs[Keys.SEEN_RELEASE_NOTES] ?: "").split(",").filter { it.isNotBlank() }.toMutableSet()
            current.add(versionName)
            prefs[Keys.SEEN_RELEASE_NOTES] = current.joinToString(",")
        }
    }

    val shownWhatsNewFor: Flow<Int> =
        context.updateDataStore.data.map { it[Keys.SHOWN_WHATSNEW_FOR] ?: -1 }

    val lastManifestJson: Flow<String?> =
        context.updateDataStore.data.map { it[Keys.LAST_MANIFEST] }

    suspend fun setLastManifestJson(json: String) {
        context.updateDataStore.edit { it[Keys.LAST_MANIFEST] = json }
    }

    suspend fun setShownWhatsNewFor(versionCode: Int) {
        context.updateDataStore.edit { it[Keys.SHOWN_WHATSNEW_FOR] = versionCode }
    }
}
