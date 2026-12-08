package com.calcx.app.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import com.calcx.app.update.UpdateHistoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.updateHistoryDataStore by preferencesDataStore(name = "calcx_update_history")

/**
 * Persistent update history backed by DataStore (serialized JSON).
 * Only stores version data — never personal or sensitive information.
 */
@Singleton
class UpdateHistoryStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val key = stringPreferencesKey("update_history")

    val entries: Flow<List<UpdateHistoryEntity>> = context.updateHistoryDataStore.data.map { raw ->
        val text = raw[key] ?: return@map emptyList()
        runCatching { json.decodeFromString(ListSerializer(UpdateHistoryEntity.serializer()), text) }
            .getOrElse { emptyList() }
    }

    suspend fun getAll(): List<UpdateHistoryEntity> = entries.first()

    suspend fun insert(entry: UpdateHistoryEntity) {
        val current = getAll().toMutableList()
        current.add(0, entry)
        val capped = current.take(200)
        context.updateHistoryDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(ListSerializer(UpdateHistoryEntity.serializer()), capped)
        }
    }

    suspend fun delete(id: Long) {
        val current = getAll().filterNot { it.id == id }
        context.updateHistoryDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(ListSerializer(UpdateHistoryEntity.serializer()), current)
        }
    }

    suspend fun clear() {
        context.updateHistoryDataStore.edit { it.remove(key) }
    }
}
