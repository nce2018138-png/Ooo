package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class StreamRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
        }
        return uid
    }

    fun observeChannels(expectedUid: String): Flow<List<StreamChannel>> = flow {
        if (expectedUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$expectedUid/channels"
        emitAll(
            db.collection("users")
                .document(expectedUid)
                .collection("channels")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StreamChannel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<StreamChannel> { it.favorite }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHistory(expectedUid: String): Flow<List<WatchHistoryItem>> = flow {
        if (expectedUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$expectedUid/history"
        emitAll(
            db.collection("users")
                .document(expectedUid)
                .collection("history")
                .orderBy("lastPlayedAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchHistoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addChannel(
        title: String,
        url: String,
        category: StreamCategory,
        userAgent: String = "",
        referer: String = "",
        origin: String = "",
        logoUrl: String = "",
        notes: String = "",
        favorite: Boolean = false
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/channels"
        return try {
            val uid = requireUserId()
            val cleanTitle = validateTitle(title)
            val cleanUrl = validateUrl(url)
            val docRef = db.collection("users").document(uid).collection("channels").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "url" to cleanUrl,
                "category" to category.name,
                "favorite" to favorite,
                "userAgent" to userAgent.trim().take(300),
                "referer" to referer.trim().take(500),
                "origin" to origin.trim().take(300),
                "logoUrl" to logoUrl.trim().take(500),
                "notes" to notes.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateChannel(
        channelId: String,
        title: String,
        url: String,
        category: StreamCategory,
        userAgent: String,
        referer: String,
        origin: String,
        logoUrl: String,
        notes: String,
        favorite: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/channels/$channelId"
        return try {
            val uid = requireUserId()
            require(channelId.isNotBlank()) { "معرّف القناة غير صالح" }
            val cleanTitle = validateTitle(title)
            val cleanUrl = validateUrl(url)
            val docRef = db.collection("users").document(uid)
                .collection("channels").document(channelId)
            docPath = docRef.path

            val payload = mapOf(
                "title" to cleanTitle,
                "url" to cleanUrl,
                "category" to category.name,
                "favorite" to favorite,
                "userAgent" to userAgent.trim().take(300),
                "referer" to referer.trim().take(500),
                "origin" to origin.trim().take(300),
                "logoUrl" to logoUrl.trim().take(500),
                "notes" to notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(channelId: String, newFavorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/channels/$channelId"
        return try {
            val uid = requireUserId()
            require(channelId.isNotBlank()) { "معرّف القناة غير صالح" }
            val docRef = db.collection("users").document(uid)
                .collection("channels").document(channelId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favorite" to newFavorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChannel(channelId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/channels/$channelId"
        return try {
            val uid = requireUserId()
            require(channelId.isNotBlank()) { "معرّف القناة غير صالح" }
            val docRef = db.collection("users").document(uid)
                .collection("channels").document(channelId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importChannelsBatch(entries: List<ParsedM3uEntry>): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/channels"
        return try {
            val uid = requireUserId()
            val selected = entries.filter { it.selected && isValidHttpUrl(it.url) }
            if (selected.isEmpty()) {
                return Result.failure(IllegalArgumentException("لم يتم تحديد روابط صالحة للاستيراد"))
            }
            var count = 0
            selected.chunked(400).forEach { chunk ->
                val batch = db.batch()
                val col = db.collection("users").document(uid).collection("channels")
                path = col.path
                chunk.forEach { entry ->
                    val docRef = col.document()
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to entry.title.trim().ifBlank { "قناة رياضية" }.take(120),
                        "url" to entry.url.trim().take(1000),
                        "category" to entry.category.name,
                        "favorite" to false,
                        "userAgent" to entry.userAgent.trim().take(300),
                        "referer" to entry.referer.trim().take(500),
                        "origin" to entry.origin.trim().take(300),
                        "logoUrl" to entry.logoUrl.trim().take(500),
                        "notes" to entry.groupTitle.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(docRef, payload)
                    count++
                }
                batch.commit().await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordHistory(request: ActiveStreamRequest): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/history"
        return try {
            val uid = requireUserId()
            val cleanUrl = validateUrl(request.url)
            val cleanTitle = validateTitle(request.title)
            val docId = stableHashId(cleanUrl)
            val docRef = db.collection("users").document(uid)
                .collection("history").document(docId)
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "url" to cleanUrl,
                "category" to request.category.name,
                "userAgent" to request.userAgent.trim().take(300),
                "referer" to request.referer.trim().take(500),
                "origin" to request.origin.trim().take(300),
                "lastPlayedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearHistory(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/history"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("history")
            path = col.path
            val snap = col.get().await()
            if (!snap.isEmpty) {
                snap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun validateTitle(raw: String): String {
        val clean = raw.trim().take(120)
        require(clean.isNotEmpty()) { "يرجى إدخال عنوان القناة أو المباراة" }
        return clean
    }

    private fun validateUrl(raw: String): String {
        val clean = raw.trim()
        require(isValidHttpUrl(clean) && clean.length in 10..1000) {
            "رابط البث غير صالح — يجب أن يبدأ بـ http:// أو https://"
        }
        return clean
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val clean = url.trim()
        return (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)) &&
            clean.length >= 10
    }

    private fun stableHashId(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
