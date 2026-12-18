package com.example.qrsafetyscanner

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// LOCAL DEVELOPMENT ONLY: Points to 127.0.0.1:8000 (e.g., via `adb reverse tcp:8000 tcp:8000`).
// Replace with your HTTPS backend URL before release.
private const val BACKEND_CHECK_URL = "http://127.0.0.1:8000/check"
private const val TIMEOUT_MS = 10_000

sealed interface UrlCheckState {
    data object NotHttpUrl : UrlCheckState
    data object Loading : UrlCheckState
    data class KnownThreat(val threatTypes: List<String>) : UrlCheckState
    data object NoKnownThreat : UrlCheckState
    data object Error : UrlCheckState
}

/**
 * Returns the trimmed URL if [rawText] is a valid HTTP or HTTPS URL, or null otherwise.
 */
fun extractValidHttpUrl(rawText: String): String? {
    val candidate = rawText.trim()
    if (candidate.isEmpty()) return null
    if (candidate.any { it.isWhitespace() || it.code < 32 }) return null

    return try {
        val uri = URI(candidate)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.port != -1 && uri.port !in 1..65535) return null
        URL(candidate)
        candidate
    } catch (_: Exception) {
        null
    }
}

/**
 * Queries the local Safe Browsing backend for [url] and maps the response to [UrlCheckState].
 */
suspend fun checkUrlSafety(url: String): UrlCheckState = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(BACKEND_CHECK_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }

        val payload = JSONObject().put("url", url).toString().toByteArray(Charsets.UTF_8)
        connection.outputStream.use { output ->
            output.write(payload)
        }

        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            return@withContext UrlCheckState.Error
        }

        val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val json = JSONObject(responseText)
        val isMatch = json.getBoolean("match")
        if (!isMatch) {
            return@withContext UrlCheckState.NoKnownThreat
        }

        val threatArray = json.optJSONArray("threatTypes")
        val threatTypes = buildList {
            if (threatArray != null) {
                for (i in 0 until threatArray.length()) {
                    val item = threatArray.optString(i).trim()
                    if (item.isNotEmpty()) {
                        add(item)
                    }
                }
            }
        }
        UrlCheckState.KnownThreat(threatTypes)
    } catch (_: Exception) {
        UrlCheckState.Error
    } finally {
        connection?.disconnect()
    }
}
