package com.calcx.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.calcx.app.calc.CalcHistoryEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.historyDataStore by preferencesDataStore(name = "calcx_history")

/**
 * Persistent calculation history backed by DataStore (serialized JSON).
 * Replaces Room for storage; same API shape as the old DAO.
 */
@Singleton
class HistoryStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val key = stringPreferencesKey("calc_history")

    val entries: Flow<List<CalcHistoryEntity>> = context.historyDataStore.data.map { raw ->
        val text = raw[key] ?: return@map emptyList()
        runCatching { json.decodeFromString(ListSerializer(CalcHistoryEntity.serializer()), text) }
            .getOrElse { emptyList() }
    }

    suspend fun getAll(): List<CalcHistoryEntity> = entries.first()

    suspend fun insert(entry: CalcHistoryEntity) {
        val current = getAll().toMutableList()
        current.add(0, entry)
        val capped = current.take(200)
        context.historyDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(ListSerializer(CalcHistoryEntity.serializer()), capped)
        }
    }

    suspend fun delete(id: Long) {
        val current = getAll().filterNot { it.id == id }
        context.historyDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(ListSerializer(CalcHistoryEntity.serializer()), current)
        }
    }

    suspend fun clear() {
        context.historyDataStore.edit { it.remove(key) }
    }
}
