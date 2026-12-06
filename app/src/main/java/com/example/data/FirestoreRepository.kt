package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

enum class FirestoreOpType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

data class CloudFavorite(
    val id: String,
    val gameName: String,
    val tagLine: String,
    val region: String,
    val createdAt: String
)

data class CloudSavedBuild(
    val id: String,
    val championName: String,
    val role: String,
    val notes: String,
    val createdAt: String
)

class FirestoreRepository(context: Context) {

    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    private fun requireUserId(): String {
        val uid = Firebase.auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Wymagane logowanie przez Google." }
        return uid
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
            .ifBlank { "id_${System.currentTimeMillis()}" }

    fun handleFirestoreError(
        exception: Throwable,
        operationType: FirestoreOpType,
        path: String?
    ): String {
        val causes = generateSequence(exception) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: exception

        val currentUser = FirebaseAuth.getInstance().currentUser
        val providerInfoList = currentUser?.providerData?.map { provider ->
            JSONObject().apply {
                put("providerId", provider.providerId)
                put("email", provider.email)
            }
        } ?: emptyList()

        val authInfoJson = JSONObject().apply {
            put("userId", currentUser?.uid)
            put("email", currentUser?.email)
            put("emailVerified", currentUser?.isEmailVerified)
            put("tenantId", currentUser?.tenantId)
            put("providerInfo", JSONArray(providerInfoList))
        }

        val errorInfoJson = JSONObject().apply {
            put("error", rootError.message ?: rootError.toString())
            put("operationType", operationType.value)
            put("path", path)
            put("authInfo", authInfoJson)
        }
        val jsonString = errorInfoJson.toString()
        Log.e("FirestoreError", "Firestore Error: $jsonString")
        return jsonString
    }

    suspend fun syncUserProfile(): Result<Unit> {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Brak zalogowanego użytkownika"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val now = Instant.now().toString()
            val payload = buildMap<String, Any> {
                put("userId", uid)
                user.email?.take(256)?.let { put("email", it) }
                user.displayName?.take(256)?.let { put("displayName", it) }
                user.photoUrl?.toString()?.take(2048)?.let { put("photoURL", it) }
                put("createdAt", now)
                put("lastLoginAt", now)
            }
            val docRef = db.document(path)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("userId", uid)
                    user.email?.take(256)?.let { put("email", it) }
                    user.displayName?.take(256)?.let { put("displayName", it) }
                    user.photoUrl?.toString()?.take(2048)?.let { put("photoURL", it) }
                    put("lastLoginAt", now)
                }
                docRef.update(updatePayload).await()
            } else {
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeFavorites(userId: String): Flow<Result<List<CloudFavorite>>> {
        if (userId.isBlank() || Firebase.auth.currentUser?.uid != userId) {
            return flowOf(Result.success(emptyList()))
        }
        val path = "users/$userId/favorites"
        return db.collection(path).snapshots().map { snapshot ->
            val items = snapshot.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                CloudFavorite(
                    id = doc.id,
                    gameName = data["gameName"] as? String ?: return@mapNotNull null,
                    tagLine = data["tagLine"] as? String ?: return@mapNotNull null,
                    region = data["region"] as? String ?: "EUW1",
                    createdAt = data["createdAt"] as? String ?: ""
                )
            }.sortedByDescending { it.createdAt }
            Result.success(items)
        }.catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            handleFirestoreError(err, FirestoreOpType.LIST, path)
            emit(Result.failure(err))
        }
    }

    suspend fun addFavorite(gameName: String, tagLine: String, region: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = gameName.trim().take(50)
        val cleanTag = tagLine.trim().removePrefix("#").take(10)
        val cleanRegion = region.trim().uppercase().take(10)
        if (cleanName.isEmpty() || cleanTag.isEmpty() || cleanRegion.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nieprawidłowy Riot ID"))
        }
        val favId = sanitizeId("${cleanRegion}_${cleanName}_${cleanTag}")
        val path = "users/$uid/favorites/$favId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "gameName" to cleanName,
                "tagLine" to cleanTag,
                "region" to cleanRegion,
                "createdAt" to Instant.now().toString().take(64)
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFavorite(favoriteId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/favorites/${sanitizeId(favoriteId)}"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeBuilds(userId: String): Flow<Result<List<CloudSavedBuild>>> {
        if (userId.isBlank() || Firebase.auth.currentUser?.uid != userId) {
            return flowOf(Result.success(emptyList()))
        }
        val path = "users/$userId/builds"
        return db.collection(path).snapshots().map { snapshot ->
            val items = snapshot.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                CloudSavedBuild(
                    id = doc.id,
                    championName = data["championName"] as? String ?: return@mapNotNull null,
                    role = data["role"] as? String ?: "AUTO",
                    notes = data["notes"] as? String ?: "",
                    createdAt = data["createdAt"] as? String ?: ""
                )
            }.sortedByDescending { it.createdAt }
            Result.success(items)
        }.catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            handleFirestoreError(err, FirestoreOpType.LIST, path)
            emit(Result.failure(err))
        }
    }

    suspend fun saveBuild(championName: String, role: String, notes: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanChamp = championName.trim().take(50)
        val cleanRole = role.trim().take(20).ifEmpty { "AUTO" }
        val cleanNotes = notes.trim().take(1000)
        if (cleanChamp.isEmpty()) {
            return Result.failure(IllegalArgumentException("Wybierz bohatera przed zapisaniem."))
        }
        val buildId = sanitizeId("build_${cleanChamp}_${System.currentTimeMillis()}")
        val path = "users/$uid/builds/$buildId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "championName" to cleanChamp,
                "role" to cleanRole,
                "notes" to cleanNotes,
                "createdAt" to Instant.now().toString().take(64)
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBuild(buildId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/builds/${sanitizeId(buildId)}"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, path)
            Result.failure(e)
        }
    }
}
