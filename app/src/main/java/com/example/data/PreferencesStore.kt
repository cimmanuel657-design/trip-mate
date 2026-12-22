package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.tripMateDataStore: DataStore<Preferences> by preferencesDataStore(name = "trip_mate_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PREFERRED_CURRENCY = stringPreferencesKey("preferred_currency")
        val OFFLINE_ONLY_MAP = booleanPreferencesKey("offline_only_map")
        val VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
        val OFFLINE_MAP_PACKS = stringPreferencesKey("offline_map_packs")
    }

    val themeMode: Flow<ThemeMode> = context.tripMateDataStore.data.map { prefs ->
        ThemeMode.safeParse(prefs[Keys.THEME_MODE])
    }

    val preferredCurrency: Flow<CurrencyCode> = context.tripMateDataStore.data.map { prefs ->
        CurrencyCode.safeParse(prefs[Keys.PREFERRED_CURRENCY])
    }

    val offlineOnlyMap: Flow<Boolean> = context.tripMateDataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_ONLY_MAP] ?: false
    }

    val voiceAutoSpeak: Flow<Boolean> = context.tripMateDataStore.data.map { prefs ->
        prefs[Keys.VOICE_AUTO_SPEAK] ?: true
    }

    val offlineMapPacks: Flow<List<OfflineMapPack>> = context.tripMateDataStore.data.map { prefs ->
        decodeMapPacks(prefs[Keys.OFFLINE_MAP_PACKS].orEmpty())
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.tripMateDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPreferredCurrency(code: CurrencyCode) {
        context.tripMateDataStore.edit { it[Keys.PREFERRED_CURRENCY] = code.name }
    }

    suspend fun setOfflineOnlyMap(enabled: Boolean) {
        context.tripMateDataStore.edit { it[Keys.OFFLINE_ONLY_MAP] = enabled }
    }

    suspend fun setVoiceAutoSpeak(enabled: Boolean) {
        context.tripMateDataStore.edit { it[Keys.VOICE_AUTO_SPEAK] = enabled }
    }

    suspend fun saveMapPack(pack: OfflineMapPack) {
        context.tripMateDataStore.edit { prefs ->
            val current = decodeMapPacks(prefs[Keys.OFFLINE_MAP_PACKS].orEmpty())
                .filterNot { it.id == pack.id }
            prefs[Keys.OFFLINE_MAP_PACKS] = encodeMapPacks(listOf(pack) + current)
        }
    }

    suspend fun removeMapPack(packId: String) {
        context.tripMateDataStore.edit { prefs ->
            val updated = decodeMapPacks(prefs[Keys.OFFLINE_MAP_PACKS].orEmpty())
                .filterNot { it.id == packId }
            prefs[Keys.OFFLINE_MAP_PACKS] = encodeMapPacks(updated)
        }
    }

    suspend fun clearAllMapPacks() {
        context.tripMateDataStore.edit { prefs ->
            prefs[Keys.OFFLINE_MAP_PACKS] = "[]"
        }
    }

    private fun encodeMapPacks(packs: List<OfflineMapPack>): String {
        val arr = JSONArray()
        packs.forEach { pack ->
            arr.put(
                JSONObject().apply {
                    put("id", pack.id)
                    put("regionName", pack.regionName)
                    put("tripId", pack.tripId ?: JSONObject.NULL)
                    put("north", pack.north)
                    put("south", pack.south)
                    put("east", pack.east)
                    put("west", pack.west)
                    put("minZoom", pack.minZoom)
                    put("maxZoom", pack.maxZoom)
                    put("cachedTileCount", pack.cachedTileCount)
                    put("estimatedSizeMb", pack.estimatedSizeMb)
                    put("downloadedAtLabel", pack.downloadedAtLabel)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeMapPacks(raw: String): List<OfflineMapPack> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                OfflineMapPack(
                    id = obj.optString("id"),
                    regionName = obj.optString("regionName"),
                    tripId = obj.optString("tripId").takeIf { it.isNotBlank() && it != "null" },
                    north = obj.optDouble("north", 0.0),
                    south = obj.optDouble("south", 0.0),
                    east = obj.optDouble("east", 0.0),
                    west = obj.optDouble("west", 0.0),
                    minZoom = obj.optInt("minZoom", 11),
                    maxZoom = obj.optInt("maxZoom", 14),
                    cachedTileCount = obj.optInt("cachedTileCount", 0),
                    estimatedSizeMb = obj.optDouble("estimatedSizeMb", 0.0),
                    downloadedAtLabel = obj.optString("downloadedAtLabel")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
