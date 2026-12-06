package com.example.data

import android.content.Context
import com.example.model.RosterSlot
import com.example.model.TeamPlayerRef
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class LocalRecentSearch(
    val gameName: String,
    val tagLine: String,
    val region: String,
    val timestamp: Long = System.currentTimeMillis()
)

class LocalPrefsStore(context: Context) {

    private val prefs = context.getSharedPreferences("nexus_draft_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun getPreferredRegion(): String = prefs.getString("preferred_region", "EUW1") ?: "EUW1"

    fun setPreferredRegion(region: String) {
        prefs.edit().putString("preferred_region", region).apply()
    }

    fun getRecentSearches(): List<LocalRecentSearch> {
        val raw = prefs.getString("recent_searches", null) ?: return emptyList()
        return try {
            json.decodeFromString<List<LocalRecentSearch>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addRecentSearch(gameName: String, tagLine: String, region: String): List<LocalRecentSearch> {
        val current = getRecentSearches().filterNot {
            it.gameName.equals(gameName, ignoreCase = true) &&
                it.tagLine.equals(tagLine, ignoreCase = true) &&
                it.region.equals(region, ignoreCase = true)
        }
        val updated = (listOf(LocalRecentSearch(gameName, tagLine, region)) + current).take(8)
        prefs.edit().putString("recent_searches", json.encodeToString(updated)).apply()
        return updated
    }

    fun getRosterSlots(key: String = "team_opponents"): List<RosterSlot> {
        val defaultSlots = listOf("T", "J", "M", "A", "S").map { RosterSlot(role = it, player = null) }
        val raw = prefs.getString(key, null) ?: return defaultSlots
        return try {
            val decoded = json.decodeFromString<List<RosterSlot>>(raw)
            if (decoded.size == 5) decoded else defaultSlots
        } catch (_: Exception) {
            defaultSlots
        }
    }

    fun saveRosterSlots(key: String = "team_opponents", slots: List<RosterSlot>) {
        prefs.edit().putString(key, json.encodeToString(slots)).apply()
    }
}
