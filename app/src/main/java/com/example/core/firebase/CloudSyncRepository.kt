package com.example.core.firebase

import android.content.Context
import com.example.R
import com.example.core.database.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface CloudSyncUiState {
    data object Loading : CloudSyncUiState
    data class Ready(
        val starredCount: Int = 0,
        val bookmarkCount: Int = 0,
        val lastSyncedLabel: String? = null,
    ) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

class CloudSyncRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeStarredEditions(): Flow<List<CloudStarredEdition>> = flow {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("starredEditions")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudStarredEdition::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeBookmarks(): Flow<List<CloudBookmark>> = flow {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("bookmarks")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudBookmark::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun syncPreferences(
        prefs: UserPreferences,
        displayName: String? = auth.currentUser?.displayName,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeName = displayName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    if (safeName != null) put("displayName", safeName)
                    put("appLanguage", prefs.appLanguage.name)
                    put("readingPreset", prefs.readingPreset.name)
                    put("darkMode", prefs.darkMode)
                    put("defaultReaderTheme", prefs.defaultReaderTheme.name)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    if (safeName != null) put("displayName", safeName)
                    put("appLanguage", prefs.appLanguage.name)
                    put("readingPreset", prefs.readingPreset.name)
                    put("darkMode", prefs.darkMode)
                    put("defaultReaderTheme", prefs.defaultReaderTheme.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncStarredEdition(
        editionDate: String,
        displayDate: String,
        title: String,
        lastPage: Int,
        pageCount: Int,
        starred: Boolean,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/starredEditions/$editionDate"
        return try {
            val uid = requireUserId()
            require(EDITION_DATE_REGEX.matches(editionDate)) { "Invalid editionDate format" }
            require(DISPLAY_DATE_REGEX.matches(displayDate)) { "Invalid displayDate format" }
            val safeTitle = title.trim().ifEmpty { "Daily Jang Quetta" }.take(160)
            val safeLastPage = lastPage.coerceIn(0, 5000).toLong()
            val safePageCount = pageCount.coerceIn(0, 5000).toLong()

            val docRef = db.collection("users").document(uid)
                .collection("starredEditions").document(editionDate)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "lastPage" to safeLastPage,
                        "pageCount" to safePageCount,
                        "starred" to starred,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "editionDate" to editionDate,
                        "displayDate" to displayDate,
                        "title" to safeTitle,
                        "lastPage" to safeLastPage,
                        "pageCount" to safePageCount,
                        "starred" to starred,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStarredEdition(editionDate: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/starredEditions/$editionDate"
        return try {
            val uid = requireUserId()
            require(EDITION_DATE_REGEX.matches(editionDate)) { "Invalid editionDate format" }
            val docRef = db.collection("users").document(uid)
                .collection("starredEditions").document(editionDate)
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

    suspend fun addBookmark(docKey: String, pageNumber: Int, label: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks"
        return try {
            val uid = requireUserId()
            val safeDocKey = docKey.trim().take(128)
            require(safeDocKey.isNotEmpty()) { "docKey must not be blank" }
            val safeLabel = label.trim().ifEmpty { "Page ${pageNumber + 1}" }.take(120)
            val safePage = pageNumber.coerceIn(0, 5000).toLong()

            val docRef = db.collection("users").document(uid)
                .collection("bookmarks").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "docKey" to safeDocKey,
                    "pageNumber" to safePage,
                    "label" to safeLabel,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            require(bookmarkId.isNotBlank()) { "bookmarkId must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("bookmarks").document(bookmarkId)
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

    companion object {
        private val EDITION_DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
        private val DISPLAY_DATE_REGEX = Regex("^[0-9]{2}-[0-9]{2}-[0-9]{4}$")
    }
}
