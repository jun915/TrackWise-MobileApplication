package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.*
import kotlin.coroutines.resume

object PKCE {
    fun generateVerifier(): String {
        val random = SecureRandom()
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    fun generateChallenge(verifier: String): String {
        val bytes = verifier.toByteArray(Charsets.US_ASCII)
        val digest = MessageDigest.getInstance("SHA-256")
        val hashed = digest.digest(bytes)
        return Base64.encodeToString(hashed, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}

data class CloudBackupFile(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedTime: String
)

class GoogleDriveBackupHelper(private val context: Context) {
    private val client = OkHttpClient()
    private val prefs = context.getSharedPreferences("google_drive_backup_prefs", Context.MODE_PRIVATE)

    companion object {
        const val REDIRECT_URI = "com.aistudio.trackwise.pksqmx://oauth2redirect"
        const val AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth"
        const val TOKEN_URL = "https://oauth2.googleapis.com/token"
        const val DRIVE_FOLDER_NAME = "TrackWise"
        const val TAG = "GDriveBackupHelper"
        private const val KEY_CUSTOM_CLIENT_ID = "custom_oauth_client_id"
        private const val KEY_SKIP_SMALLER_BACKUPS = "skip_smaller_backups"
        private const val KEY_LINKED_FOLDER_URI = "saf_linked_folder_uri"
        private const val KEY_LINKED_FOLDER_LABEL = "saf_linked_folder_label"
        private const val KEY_LAST_SAF_EXPORT = "saf_last_export_status"
    }

    // --- OAuth Client ID Resolution (BuildConfig secret or user override) ---

    fun getBuildConfigClientId(): String {
        return try {
            val field = com.example.BuildConfig::class.java.getDeclaredField("GOOGLE_DRIVE_CLIENT_ID")
            val raw = field.get(null) as? String ?: ""
            if (raw.contains("MY_GOOGLE_DRIVE_CLIENT_ID", ignoreCase = true)) "" else raw.trim()
        } catch (_: Exception) {
            ""
        }
    }

    fun getCustomClientId(): String {
        return prefs.getString(KEY_CUSTOM_CLIENT_ID, "")?.trim().orEmpty()
    }

    fun saveCustomClientId(clientId: String) {
        prefs.edit().putString(KEY_CUSTOM_CLIENT_ID, clientId.trim()).apply()
    }

    fun getActiveClientId(): String {
        val custom = getCustomClientId()
        if (custom.isNotBlank()) return custom
        return getBuildConfigClientId()
    }

    fun hasValidClientId(): Boolean {
        val id = getActiveClientId()
        return id.isNotBlank() && id.endsWith(".apps.googleusercontent.com")
    }

    fun isSkipSmallerBackupsEnabled(): Boolean {
        return prefs.getBoolean(KEY_SKIP_SMALLER_BACKUPS, false)
    }

    fun setSkipSmallerBackupsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SKIP_SMALLER_BACKUPS, enabled).apply()
    }

    // --- SAF (Native Android Google Drive & Files Picker) Helpers ---

    fun getLinkedFolderUri(): Uri? {
        val raw = prefs.getString(KEY_LINKED_FOLDER_URI, null)?.takeIf { it.isNotBlank() } ?: return null
        return try {
            Uri.parse(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun getLinkedFolderLabel(): String? {
        return prefs.getString(KEY_LINKED_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }
    }

    fun saveLinkedFolderUri(treeUri: Uri): String {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        } catch (e: Exception) {
            Log.w(TAG, "Persistable URI permission not granted for folder: ${e.message}")
        }
        val label = resolveFriendlyTreeLabel(treeUri)
        prefs.edit()
            .putString(KEY_LINKED_FOLDER_URI, treeUri.toString())
            .putString(KEY_LINKED_FOLDER_LABEL, label)
            .apply()
        return label
    }

    fun clearLinkedFolder() {
        prefs.edit()
            .remove(KEY_LINKED_FOLDER_URI)
            .remove(KEY_LINKED_FOLDER_LABEL)
            .apply()
    }

    fun getLastSafExportStatus(): String {
        return prefs.getString(KEY_LAST_SAF_EXPORT, "No Google Drive / file export yet.")
            ?: "No Google Drive / file export yet."
    }

    private fun resolveFriendlyTreeLabel(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val cleaned = docId.substringAfterLast(':').substringAfterLast('/')
            val providerHint = when {
                treeUri.authority?.contains("google", ignoreCase = true) == true -> "Google Drive"
                treeUri.authority?.contains("externalstorage", ignoreCase = true) == true -> "Device Storage"
                else -> "Selected Folder"
            }
            if (cleaned.isNotBlank()) "$providerHint / $cleaned" else providerHint
        } catch (_: Exception) {
            "Linked Backup Folder"
        }
    }

    fun resolveDocumentDisplayName(uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "trackwise_backup.json"
        } catch (_: Exception) {
            "trackwise_backup.json"
        }
    }

    fun writeBackupToDocumentUri(uri: Uri, backupContent: String): Pair<Boolean, String> {
        return try {
            val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: return Pair(false, "Could not open target file for writing.")
            outputStream.use { stream ->
                stream.write(backupContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            val fileName = resolveDocumentDisplayName(uri)
            val sizeKb = (backupContent.toByteArray(Charsets.UTF_8).size / 1024.0)
            val stamp = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(Date())
            val status = String.format(Locale.US, "Saved %s (%.1f KB) • %s", fileName, sizeKb, stamp)
            prefs.edit().putString(KEY_LAST_SAF_EXPORT, status).apply()
            Pair(true, status)
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing SAF backup document", e)
            Pair(false, "Save failed: ${e.message ?: "Unknown I/O error"}")
        }
    }

    fun writeBackupToLinkedFolder(backupContent: String): Pair<Boolean, String> {
        val treeUri = getLinkedFolderUri()
            ?: return Pair(false, "No backup folder linked yet.")
        return try {
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val filename = "trackwise_backup_$timestamp.json"
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/json",
                filename
            ) ?: return Pair(false, "Folder permission expired. Please re-link your folder.")
            writeBackupToDocumentUri(createdUri, backupContent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing to linked SAF folder", e)
            Pair(false, "Folder save failed: ${e.message ?: "Please re-link folder"}")
        }
    }

    // --- Direct Google Drive OAuth2 + PKCE (External Browser Only, No WebView) ---

    fun isConnected(): Boolean {
        return !prefs.getString("refresh_token", null).isNullOrBlank() ||
            !prefs.getString("access_token", null).isNullOrBlank()
    }

    fun getConnectedAccountEmail(): String? {
        return prefs.getString("connected_email", null)
    }

    fun disconnect() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("token_expiry")
            .remove("connected_email")
            .remove("pkce_verifier")
            .putString("last_drive_backup_status", "Disconnected from Google Drive.")
            .apply()
    }

    fun generateAuthUrl(): String? {
        val clientId = getActiveClientId()
        if (clientId.isBlank()) return null
        val verifier = PKCE.generateVerifier()
        val challenge = PKCE.generateChallenge(verifier)

        prefs.edit()
            .putString("pkce_verifier", verifier)
            .apply()

        return Uri.parse(AUTH_URL)
            .buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", "https://www.googleapis.com/auth/drive.file https://www.googleapis.com/auth/userinfo.email")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .build()
            .toString()
    }

    fun startExternalBrowserAuthFlow(): Pair<Boolean, String> {
        val urlString = generateAuthUrl()
            ?: return Pair(
                false,
                "Google Drive OAuth Client ID is not configured yet. Add GOOGLE_DRIVE_CLIENT_ID in AI Studio Secrets or enter it in OAuth Setup below — or use Instant Save to Google Drive above."
            )
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Pair(true, "Opened Google sign-in in your browser. Return to TrackWise once approved.")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting external browser auth flow", e)
            Pair(false, "Could not launch browser for Google sign-in: ${e.message}")
        }
    }

    suspend fun exchangeCodeForTokens(code: String): Pair<Boolean, String> = suspendCancellableCoroutine { continuation ->
        val verifier = prefs.getString("pkce_verifier", null)
        val clientId = getActiveClientId()

        if (verifier.isNullOrBlank() || clientId.isBlank()) {
            Log.e(TAG, "Missing PKCE verifier or OAuth client ID")
            continuation.resume(Pair(false, "Sign-in session expired. Please tap Connect Google Drive again."))
            return@suspendCancellableCoroutine
        }

        val formBody = FormBody.Builder()
            .add("client_id", clientId)
            .add("redirect_uri", REDIRECT_URI)
            .add("code", code)
            .add("code_verifier", verifier)
            .add("grant_type", "authorization_code")
            .build()

        val request = Request.Builder()
            .url(TOKEN_URL)
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Failed to swap code for token", e)
                continuation.resume(Pair(false, "Network error connecting to Google: ${e.message}"))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        val json = JSONObject(body)
                        val accessToken = json.getString("access_token")
                        val refreshToken = json.optString("refresh_token")
                        val expiresIn = json.optLong("expires_in", 3600L)

                        val edit = prefs.edit()
                            .putString("access_token", accessToken)
                            .putLong("token_expiry", System.currentTimeMillis() + (expiresIn * 1000L))

                        if (refreshToken.isNotBlank()) {
                            edit.putString("refresh_token", refreshToken)
                        }
                        edit.apply()

                        fetchUserEmailAndComplete(accessToken) { email ->
                            if (!email.isNullOrBlank()) {
                                prefs.edit().putString("connected_email", email).apply()
                            }
                            val msg = "Connected to Google Drive${if (!email.isNullOrBlank()) " ($email)" else ""}."
                            prefs.edit().putString("last_drive_backup_status", msg).apply()
                            continuation.resume(Pair(true, msg))
                        }
                    } else {
                        Log.e(TAG, "Error response from token endpoint: $body")
                        val errDesc = try {
                            val j = JSONObject(body ?: "{}")
                            j.optString("error_description").ifBlank { j.optString("error", "Authorization rejected") }
                        } catch (_: Exception) {
                            "Authorization failed (HTTP ${response.code})"
                        }
                        continuation.resume(Pair(false, "Google Drive sign-in failed: $errDesc"))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Exception during token parse", e)
                    continuation.resume(Pair(false, "Error parsing Google token: ${e.message}"))
                }
            }
        })
    }

    suspend fun handleRedirectUri(uri: Uri): Pair<Boolean, String> {
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            return Pair(false, "Google sign-in cancelled or denied ($error).")
        }
        val code = uri.getQueryParameter("code")
            ?: return Pair(false, "Missing authorization code in Google redirect.")
        return exchangeCodeForTokens(code)
    }

    private fun fetchUserEmailAndComplete(accessToken: String, callback: (String?) -> Unit) {
        val request = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v2/userinfo")
            .header("Authorization", "Bearer $accessToken")
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(null)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        val json = JSONObject(body)
                        callback(json.optString("email", null))
                    } else {
                        callback(null)
                    }
                } catch (_: Exception) {
                    callback(null)
                }
            }
        })
    }

    private suspend fun getValidAccessToken(): String? {
        val expiry = prefs.getLong("token_expiry", 0L)
        val accessToken = prefs.getString("access_token", null)
        val refreshToken = prefs.getString("refresh_token", null)

        if (!accessToken.isNullOrBlank() && expiry > System.currentTimeMillis() + 180_000L) {
            return accessToken
        }

        if (refreshToken.isNullOrBlank()) return null
        val clientId = getActiveClientId()
        if (clientId.isBlank()) return null

        return suspendCancellableCoroutine { continuation ->
            val formBody = FormBody.Builder()
                .add("client_id", clientId)
                .add("refresh_token", refreshToken)
                .add("grant_type", "refresh_token")
                .build()

            val request = Request.Builder()
                .url(TOKEN_URL)
                .post(formBody)
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e(TAG, "Failed to refresh token", e)
                    continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val body = response.body?.string()
                        if (response.isSuccessful && body != null) {
                            val json = JSONObject(body)
                            val newAccessToken = json.getString("access_token")
                            val expiresIn = json.optLong("expires_in", 3600L)
                            prefs.edit()
                                .putString("access_token", newAccessToken)
                                .putLong("token_expiry", System.currentTimeMillis() + (expiresIn * 1000L))
                                .apply()
                            continuation.resume(newAccessToken)
                        } else {
                            Log.e(TAG, "Token refresh error response: $body")
                            continuation.resume(null)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Exception refreshing token", e)
                        continuation.resume(null)
                    }
                }
            })
        }
    }

    suspend fun performGoogleDriveBackup(
        backupContent: String,
        forceBackup: Boolean = false
    ): Pair<Boolean, String> {
        val accessToken = getValidAccessToken()
            ?: return Pair(false, "Not connected to Google Drive or session expired. Please reconnect.")

        try {
            val folderId = findOrCreateBackupFolder(accessToken)
                ?: return Pair(false, "Failed to access or create TrackWise folder on Google Drive.")

            val currentSize = backupContent.toByteArray(Charsets.UTF_8).size
            if (!forceBackup && isSkipSmallerBackupsEnabled()) {
                val previousBackup = listCloudBackupsInternal(accessToken, folderId, 1).firstOrNull()
                if (previousBackup != null && currentSize <= previousBackup.sizeBytes) {
                    val skipped = "Skipped: Latest Drive backup (${previousBackup.sizeBytes / 1024} KB) is already up to date."
                    prefs.edit().putString("last_drive_backup_status", skipped).apply()
                    return Pair(false, skipped)
                }
            }

            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val filename = "trackwise_backup_$timestamp.json"

            val success = uploadBackupFile(accessToken, folderId, filename, backupContent)
            return if (success) {
                val sizeKb = currentSize / 1024.0
                val stamp = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(Date())
                val statusMsg = String.format(Locale.US, "Backed up %s (%.1f KB) • %s", filename, sizeKb, stamp)
                prefs.edit().putString("last_drive_backup_status", statusMsg).apply()
                Pair(true, statusMsg)
            } else {
                Pair(false, "Failed to upload backup to Google Drive.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error performing Drive backup", e)
            return Pair(false, "Drive backup error: ${e.message}")
        }
    }

    suspend fun listCloudBackups(limit: Int = 10): List<CloudBackupFile> {
        val accessToken = getValidAccessToken() ?: return emptyList()
        val folderId = findOrCreateBackupFolder(accessToken) ?: return emptyList()
        return listCloudBackupsInternal(accessToken, folderId, limit)
    }

    suspend fun downloadBackupContent(fileId: String): Pair<Boolean, String> {
        val accessToken = getValidAccessToken()
            ?: return Pair(false, "Session expired. Please reconnect Google Drive.")

        return suspendCancellableCoroutine { continuation ->
            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(Pair(false, "Download failed: ${e.message}"))
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val body = response.body?.string()
                        if (response.isSuccessful && !body.isNullOrBlank()) {
                            continuation.resume(Pair(true, body))
                        } else {
                            continuation.resume(Pair(false, "Could not read cloud backup (HTTP ${response.code})."))
                        }
                    } catch (e: Exception) {
                        continuation.resume(Pair(false, "Read error: ${e.message}"))
                    }
                }
            })
        }
    }

    private suspend fun findOrCreateBackupFolder(accessToken: String): String? = suspendCancellableCoroutine { continuation ->
        val query = "name = '$DRIVE_FOLDER_NAME' and mimeType = 'application/vnd.google-apps.folder' and trashed = false"
        val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("fields", "files(id)")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        val files = JSONObject(body).getJSONArray("files")
                        if (files.length() > 0) {
                            continuation.resume(files.getJSONObject(0).getString("id"))
                            return
                        }
                        createFolder(accessToken) { newFolderId ->
                            continuation.resume(newFolderId)
                        }
                    } else {
                        continuation.resume(null)
                    }
                } catch (_: Exception) {
                    continuation.resume(null)
                }
            }
        })
    }

    private fun createFolder(accessToken: String, callback: (String?) -> Unit) {
        val payload = JSONObject().apply {
            put("name", DRIVE_FOLDER_NAME)
            put("mimeType", "application/vnd.google-apps.folder")
        }
        val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val requestBody = payload.toString().toRequestBody(mediaType)

        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files")
            .header("Authorization", "Bearer $accessToken")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(null)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        callback(JSONObject(body).getString("id"))
                    } else {
                        callback(null)
                    }
                } catch (_: Exception) {
                    callback(null)
                }
            }
        })
    }

    private suspend fun listCloudBackupsInternal(
        accessToken: String,
        folderId: String,
        limit: Int
    ): List<CloudBackupFile> = suspendCancellableCoroutine { continuation ->
        val query = "'$folderId' in parents and name contains 'trackwise_backup_' and trashed = false"
        val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("fields", "files(id,name,size,modifiedTime)")
            .addQueryParameter("pageSize", limit.coerceIn(1, 20).toString())
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resume(emptyList())
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                        val list = mutableListOf<CloudBackupFile>()
                        for (i in 0 until files.length()) {
                            val obj = files.getJSONObject(i)
                            list.add(
                                CloudBackupFile(
                                    id = obj.optString("id"),
                                    name = obj.optString("name", "trackwise_backup.json"),
                                    sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
                                    modifiedTime = obj.optString("modifiedTime", "")
                                )
                            )
                        }
                        continuation.resume(list)
                    } else {
                        continuation.resume(emptyList())
                    }
                } catch (_: Exception) {
                    continuation.resume(emptyList())
                }
            }
        })
    }

    private suspend fun uploadBackupFile(
        accessToken: String,
        folderId: String,
        filename: String,
        content: String
    ): Boolean = suspendCancellableCoroutine { continuation ->
        val metadata = JSONObject().apply {
            put("name", filename)
            put("parents", JSONArray().put(folderId))
        }

        val boundary = "---GDriveBackupBoundary---"
        val mediaType = "multipart/related; boundary=$boundary".toMediaTypeOrNull()

        val bodyBuilder = StringBuilder()
        bodyBuilder.append("--$boundary\r\n")
        bodyBuilder.append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
        bodyBuilder.append(metadata.toString())
        bodyBuilder.append("\r\n--$boundary\r\n")
        bodyBuilder.append("Content-Type: application/json\r\n\r\n")
        bodyBuilder.append(content)
        bodyBuilder.append("\r\n--$boundary--\r\n")

        val requestBody = bodyBuilder.toString().toRequestBody(mediaType)

        val request = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            .header("Authorization", "Bearer $accessToken")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resume(false)
            }

            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response.isSuccessful)
            }
        })
    }

    fun getLastBackupStatus(): String {
        return prefs.getString("last_drive_backup_status", "Not synced yet.") ?: "Not synced yet."
    }
}
