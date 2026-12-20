package com.example.qrsafetyscanner

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.net.URI
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

sealed interface CommunityFlagState {
    data object Loading : CommunityFlagState
    data object Flagged : CommunityFlagState
    data object NotFlagged : CommunityFlagState
    data object Unavailable : CommunityFlagState
}

sealed interface ReportSubmitResult {
    data object Reported : ReportSubmitResult
    data object AlreadyReported : ReportSubmitResult
    data object NotSignedIn : ReportSubmitResult
    data class Error(val message: String) : ReportSubmitResult
}

/**
 * Normalizes QR content before hashing/comparing so harmless URL differences
 * (scheme/host capitalization, default ports, trailing slashes) map to the same key.
 */
fun normalizeQrContent(rawText: String): String {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed.any { it.isWhitespace() || it.code < 32 }) return trimmed

    return try {
        val uri = URI(trimmed)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if ((scheme != "http" && scheme != "https") || host.isNullOrBlank()) {
            return trimmed
        }

        val portPart = when {
            uri.port == -1 -> ""
            scheme == "http" && uri.port == 80 -> ""
            scheme == "https" && uri.port == 443 -> ""
            else -> ":${uri.port}"
        }

        val rawPath = uri.rawPath.orEmpty()
        val normalizedPath = when {
            rawPath.isEmpty() || rawPath == "/" -> ""
            else -> rawPath.trimEnd('/')
        }

        val userInfoPart = uri.rawUserInfo?.let { "$it@" }.orEmpty()
        val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
        val fragmentPart = uri.rawFragment?.takeIf { it.isNotEmpty() }?.let { "#$it" }.orEmpty()

        "$scheme://$userInfoPart$host$portPart$normalizedPath$queryPart$fragmentPart"
    } catch (_: Exception) {
        trimmed
    }
}

fun hashNormalizedQrContent(normalizedContent: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(normalizedContent.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}

object QrReportRepository {
    private const val COLLECTION_REPORTED_QRS = "reported_qrs"

    suspend fun checkIfReported(rawContent: String): CommunityFlagState {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return CommunityFlagState.Unavailable
        val normalized = normalizeQrContent(rawContent)
        if (normalized.isEmpty()) return CommunityFlagState.NotFlagged

        val contentHash = hashNormalizedQrContent(normalized)
        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_REPORTED_QRS)
            .document(contentHash)

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                // Keep auth reference local to confirm non-null before query
                val uid = currentUser.uid
                if (uid.isBlank()) {
                    continuation.resume(CommunityFlagState.Unavailable)
                    return@suspendCancellableCoroutine
                }
                docRef.get()
                    .addOnSuccessListener { snapshot ->
                        if (continuation.isActive) {
                            continuation.resume(
                                if (snapshot.exists()) CommunityFlagState.Flagged
                                else CommunityFlagState.NotFlagged
                            )
                        }
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(CommunityFlagState.Unavailable)
                        }
                    }
            }
        }
    }

    suspend fun reportQrContent(rawContent: String): ReportSubmitResult {
        val currentUser = FirebaseAuth.getInstance().currentUser
            ?: return ReportSubmitResult.NotSignedIn

        val normalized = normalizeQrContent(rawContent)
        if (normalized.isEmpty()) {
            return ReportSubmitResult.Error("No QR content to report.")
        }
        if (normalized.length > 2048) {
            return ReportSubmitResult.Error("QR content is too long to report.")
        }

        val contentHash = hashNormalizedQrContent(normalized)
        val isUrl = extractValidHttpUrl(normalized) != null
        val docRef = FirebaseFirestore.getInstance()
            .collection(COLLECTION_REPORTED_QRS)
            .document(contentHash)

        val payload = hashMapOf(
            "contentHash" to contentHash,
            "normalizedContent" to normalized,
            "isUrl" to isUrl,
            "reportedByUid" to currentUser.uid,
            "reportedAt" to FieldValue.serverTimestamp()
        )

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                docRef.get()
                    .addOnSuccessListener { existing ->
                        if (existing.exists()) {
                            if (continuation.isActive) {
                                continuation.resume(ReportSubmitResult.AlreadyReported)
                            }
                            return@addOnSuccessListener
                        }
                        docRef.set(payload)
                            .addOnSuccessListener {
                                if (continuation.isActive) {
                                    continuation.resume(ReportSubmitResult.Reported)
                                }
                            }
                            .addOnFailureListener { exception ->
                                if (!continuation.isActive) return@addOnFailureListener
                                val code = (exception as? FirebaseFirestoreException)?.code
                                if (code == FirebaseFirestoreException.Code.ALREADY_EXISTS ||
                                    code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                                ) {
                                    // Check if another user created it concurrently; otherwise surface error
                                    docRef.get()
                                        .addOnSuccessListener { snap ->
                                            if (!continuation.isActive) return@addOnSuccessListener
                                            if (snap.exists()) {
                                                continuation.resume(ReportSubmitResult.AlreadyReported)
                                            } else {
                                                continuation.resume(
                                                    ReportSubmitResult.Error(
                                                        exception.localizedMessage
                                                            ?: "Could not submit report."
                                                    )
                                                )
                                            }
                                        }
                                        .addOnFailureListener {
                                            if (continuation.isActive) {
                                                continuation.resume(
                                                    ReportSubmitResult.Error(
                                                        exception.localizedMessage
                                                            ?: "Could not submit report."
                                                    )
                                                )
                                            }
                                        }
                                } else {
                                    continuation.resume(
                                        ReportSubmitResult.Error(
                                            exception.localizedMessage ?: "Could not submit report."
                                        )
                                    )
                                }
                            }
                    }
                    .addOnFailureListener { exception ->
                        if (continuation.isActive) {
                            continuation.resume(
                                ReportSubmitResult.Error(
                                    exception.localizedMessage ?: "Could not check existing reports."
                                )
                            )
                        }
                    }
            }
        }
    }
}
