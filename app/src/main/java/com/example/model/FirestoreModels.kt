package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val preferredRegion: String = "EUW1",
    val riotGameName: String = "",
    val riotTagLine: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("email", email)
        put("displayName", displayName)
        put("preferredRegion", preferredRegion)
        put("riotGameName", riotGameName)
        put("riotTagLine", riotTagLine)
        if (createdAt != null) put("createdAt", createdAt)
        if (updatedAt != null) put("updatedAt", updatedAt)
    }
}

@Keep
@IgnoreExtraProperties
data class FavoriteSummonerDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gameName: String = "",
    val tagLine: String = "",
    val region: String = "EUW1",
    val puuid: String = "",
    val tier: String = "UNRANKED",
    val rank: String = "",
    val createdAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("gameName", gameName)
        put("tagLine", tagLine)
        put("region", region)
        put("puuid", puuid)
        put("tier", tier)
        put("rank", rank)
        if (createdAt != null) put("createdAt", createdAt)
    }
}

@Keep
@IgnoreExtraProperties
data class SavedBuildDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val championId: String = "",
    val lane: String = "AUTO",
    val enemies: List<String> = emptyList(),
    val bootsName: String = "",
    val coreItemNames: List<String> = emptyList(),
    val keystoneName: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("championId", championId)
        put("lane", lane)
        put("enemies", enemies)
        put("bootsName", bootsName)
        put("coreItemNames", coreItemNames)
        put("keystoneName", keystoneName)
        put("notes", notes)
        if (createdAt != null) put("createdAt", createdAt)
    }
}

@Keep
@IgnoreExtraProperties
data class RecentSearchDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gameName: String = "",
    val tagLine: String = "",
    val region: String = "EUW1",
    val searchedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("gameName", gameName)
        put("tagLine", tagLine)
        put("region", region)
        if (searchedAt != null) put("searchedAt", searchedAt)
    }
}

@Keep
@IgnoreExtraProperties
data class TeamWorkspaceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Mój zespół",
    val rosterJson: String = "",
    val opponentsJson: String = "",
    val seriesJson: String = "",
    val fearlessMode: String = "HARD",
    val seriesFormat: Int = 3,
    val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("name", name)
        put("rosterJson", rosterJson)
        put("opponentsJson", opponentsJson)
        put("seriesJson", seriesJson)
        put("fearlessMode", fearlessMode)
        put("seriesFormat", seriesFormat)
        if (updatedAt != null) put("updatedAt", updatedAt)
    }
}
