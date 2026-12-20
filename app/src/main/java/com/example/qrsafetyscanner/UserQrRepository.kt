package com.example.qrsafetyscanner

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

const val MAX_QR_NOTE_LENGTH = 80

fun sanitizeQrNote(rawNote: String?): String? {
    val trimmed = rawNote?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return trimmed.take(MAX_QR_NOTE_LENGTH)
}

data class ScanHistoryItem(
    val id: String,
    val content: String,
    val normalizedContent: String,
    val contentHash: String,
    val safetyStatus: String,
    val communityFlagged: Boolean,
    val scannedAtMillis: Long?
)

data class SavedQrItem(
    val contentHash: String,
    val content: String,
    val normalizedContent: String,
    val safetyStatus: String,
    val communityFlagged: Boolean,
    val note: String? = null,
    val savedAtMillis: Long?
)

data class UserReportItem(
    val contentHash: String,
    val content: String,
    val normalizedContent: String,
    val note: String? = null,
    val reportedAtMillis: Long?
)

fun toSafetyStatusCode(urlCheckState: UrlCheckState?): String {
    return when (urlCheckState) {
        UrlCheckState.NoKnownThreat -> "SAFE"
        is UrlCheckState.KnownThreat -> "THREAT"
        UrlCheckState.NotHttpUrl -> "NOT_URL"
        UrlCheckState.Error -> "ERROR"
        UrlCheckState.Loading, null -> "CHECKING"
    }
}

object UserQrRepository {
    private const val COLLECTION_USERS = "users"
    private const val SUBCOLLECTION_HISTORY = "scan_history"
    private const val SUBCOLLECTION_SAVED = "saved_qrs"
    private const val SUBCOLLECTION_REPORTS = "report_history"
    private const val MAX_ITEMS = 50L

    suspend fun loadScanHistory(): List<ScanHistoryItem> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyList()
        val query = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_HISTORY)
            .orderBy("scannedAt", Query.Direction.DESCENDING)
            .limit(MAX_ITEMS)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                query.get()
                    .addOnSuccessListener { snapshot ->
                        if (!continuation.isActive) return@addOnSuccessListener
                        val items = snapshot.documents.mapNotNull { doc ->
                            val content = doc.getString("content") ?: return@mapNotNull null
                            val normalized = doc.getString("normalizedContent") ?: content
                            val hash = doc.getString("contentHash") ?: hashNormalizedQrContent(normalized)
                            val status = doc.getString("safetyStatus") ?: "CHECKING"
                            val flagged = doc.getBoolean("communityFlagged") ?: false
                            val scannedAt = doc.getTimestamp("scannedAt")?.toDate()?.time
                            ScanHistoryItem(
                                id = doc.id,
                                content = content,
                                normalizedContent = normalized,
                                contentHash = hash,
                                safetyStatus = status,
                                communityFlagged = flagged,
                                scannedAtMillis = scannedAt
                            )
                        }
                        continuation.resume(items)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(emptyList())
                        }
                    }
            }
        }
    }

    suspend fun addScanHistory(
        rawContent: String,
        urlCheckState: UrlCheckState?,
        communityFlagged: Boolean
    ): String? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        val content = rawContent.trim().take(2048)
        if (content.isEmpty()) return null
        val normalized = normalizeQrContent(content).take(2048)
        val contentHash = hashNormalizedQrContent(normalized)
        val safetyStatus = toSafetyStatusCode(urlCheckState)

        val payload = hashMapOf(
            "content" to content,
            "normalizedContent" to normalized,
            "contentHash" to contentHash,
            "safetyStatus" to safetyStatus,
            "communityFlagged" to communityFlagged,
            "scannedAt" to FieldValue.serverTimestamp()
        )

        val collectionRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_HISTORY)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                collectionRef.add(payload)
                    .addOnSuccessListener { docRef ->
                        if (continuation.isActive) {
                            continuation.resume(docRef.id)
                        }
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(null)
                        }
                    }
            }
        }
    }

    suspend fun updateScanHistoryStatus(
        docId: String,
        urlCheckState: UrlCheckState?,
        communityFlagged: Boolean
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val safetyStatus = toSafetyStatusCode(urlCheckState)
        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_HISTORY)
            .document(docId)

        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                docRef.update(
                    mapOf(
                        "safetyStatus" to safetyStatus,
                        "communityFlagged" to communityFlagged
                    )
                ).addOnCompleteListener {
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
            }
        }
    }

    suspend fun loadSavedQrs(): List<SavedQrItem> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyList()
        val query = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_SAVED)
            .orderBy("savedAt", Query.Direction.DESCENDING)
            .limit(MAX_ITEMS)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                query.get()
                    .addOnSuccessListener { snapshot ->
                        if (!continuation.isActive) return@addOnSuccessListener
                        val items = snapshot.documents.mapNotNull { doc ->
                            val content = doc.getString("content") ?: return@mapNotNull null
                            val normalized = doc.getString("normalizedContent") ?: content
                            val hash = doc.getString("contentHash") ?: doc.id
                            val status = doc.getString("safetyStatus") ?: "CHECKING"
                            val flagged = doc.getBoolean("communityFlagged") ?: false
                            val note = sanitizeQrNote(doc.getString("note"))
                            val savedAt = (doc.get("savedAt") as? Timestamp)?.toDate()?.time
                            SavedQrItem(
                                contentHash = hash,
                                content = content,
                                normalizedContent = normalized,
                                safetyStatus = status,
                                communityFlagged = flagged,
                                note = note,
                                savedAtMillis = savedAt
                            )
                        }
                        continuation.resume(items)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(emptyList())
                        }
                    }
            }
        }
    }

    suspend fun saveQr(
        rawContent: String,
        urlCheckState: UrlCheckState?,
        communityFlagged: Boolean,
        rawNote: String? = null
    ): Result<SavedQrItem> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google to save QR codes."))
        val content = rawContent.trim().take(2048)
        if (content.isEmpty()) {
            return Result.failure(IllegalArgumentException("No QR content to save."))
        }
        val normalized = normalizeQrContent(content).take(2048)
        val contentHash = hashNormalizedQrContent(normalized)
        val safetyStatus = toSafetyStatusCode(urlCheckState)
        val note = sanitizeQrNote(rawNote)

        val payload = hashMapOf<String, Any>(
            "contentHash" to contentHash,
            "content" to content,
            "normalizedContent" to normalized,
            "safetyStatus" to safetyStatus,
            "communityFlagged" to communityFlagged,
            "savedAt" to FieldValue.serverTimestamp()
        )
        if (note != null) {
            payload["note"] = note
        }

        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_SAVED)
            .document(contentHash)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                docRef.set(payload)
                    .addOnSuccessListener {
                        if (continuation.isActive) {
                            continuation.resume(
                                Result.success(
                                    SavedQrItem(
                                        contentHash = contentHash,
                                        content = content,
                                        normalizedContent = normalized,
                                        safetyStatus = safetyStatus,
                                        communityFlagged = communityFlagged,
                                        note = note,
                                        savedAtMillis = System.currentTimeMillis()
                                    )
                                )
                            )
                        }
                    }
                    .addOnFailureListener { exception ->
                        if (continuation.isActive) {
                            continuation.resume(Result.failure(exception))
                        }
                    }
            }
        }
    }

    suspend fun loadUserReports(): List<UserReportItem> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyList()
        val query = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_REPORTS)
            .orderBy("reportedAt", Query.Direction.DESCENDING)
            .limit(MAX_ITEMS)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                query.get()
                    .addOnSuccessListener { snapshot ->
                        if (!continuation.isActive) return@addOnSuccessListener
                        val items = snapshot.documents.mapNotNull { doc ->
                            val content = doc.getString("content") ?: return@mapNotNull null
                            val normalized = doc.getString("normalizedContent") ?: content
                            val hash = doc.getString("contentHash") ?: doc.id
                            val note = sanitizeQrNote(doc.getString("note"))
                            val reportedAt = (doc.get("reportedAt") as? Timestamp)?.toDate()?.time
                            UserReportItem(
                                contentHash = hash,
                                content = content,
                                normalizedContent = normalized,
                                note = note,
                                reportedAtMillis = reportedAt
                            )
                        }
                        continuation.resume(items)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(emptyList())
                        }
                    }
            }
        }
    }

    suspend fun saveUserReport(
        rawContent: String,
        rawNote: String? = null
    ): Result<UserReportItem> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google to save report history."))
        val content = rawContent.trim().take(2048)
        if (content.isEmpty()) {
            return Result.failure(IllegalArgumentException("No QR content to report."))
        }
        val normalized = normalizeQrContent(content).take(2048)
        val contentHash = hashNormalizedQrContent(normalized)
        val note = sanitizeQrNote(rawNote)

        val payload = hashMapOf<String, Any>(
            "contentHash" to contentHash,
            "content" to content,
            "normalizedContent" to normalized,
            "reportedAt" to FieldValue.serverTimestamp()
        )
        if (note != null) {
            payload["note"] = note
        }

        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_REPORTS)
            .document(contentHash)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                docRef.set(payload)
                    .addOnSuccessListener {
                        if (continuation.isActive) {
                            continuation.resume(
                                Result.success(
                                    UserReportItem(
                                        contentHash = contentHash,
                                        content = content,
                                        normalizedContent = normalized,
                                        note = note,
                                        reportedAtMillis = System.currentTimeMillis()
                                    )
                                )
                            )
                        }
                    }
                    .addOnFailureListener { exception ->
                        if (continuation.isActive) {
                            continuation.resume(Result.failure(exception))
                        }
                    }
            }
        }
    }

    suspend fun unsaveQr(contentHash: String): Result<Unit> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google to manage saved QR codes."))
        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_SAVED)
            .document(contentHash)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                docRef.delete()
                    .addOnSuccessListener {
                        if (continuation.isActive) {
                            continuation.resume(Result.success(Unit))
                        }
                    }
                    .addOnFailureListener { exception ->
                        if (continuation.isActive) {
                            continuation.resume(Result.failure(exception))
                        }
                    }
            }
        }
    }
}
