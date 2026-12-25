package com.example.backup

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Least-privilege Google Drive REST v3 client targeting ONLY the hidden `appDataFolder`.
 *
 * Authentication / Authorization:
 * - Uses official Google Play Services `Identity.getAuthorizationClient(context)`.
 * - Requests strictly ONE scope: `https://www.googleapis.com/auth/drive.appdata`.
 * - Never embeds OAuth client secrets or hardcoded tokens.
 * - Never logs access tokens, headers, SMS text, or backup payloads.
 */
object GoogleDriveBackupClient {
    const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    private const val GOOGLE_ACCOUNT_TYPE = "com.google"

    private const val DRIVE_ABOUT_URL =
        "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress,displayName)"
    private const val DRIVE_LIST_URL =
        "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&orderBy=modifiedTime%20desc&pageSize=20&fields=files(id,name,size,modifiedTime,appProperties)"
    private const val DRIVE_UPLOAD_MULTIPART_URL =
        "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,size,modifiedTime,appProperties"
    private const val DRIVE_FILE_URL_PREFIX = "https://www.googleapis.com/drive/v3/files/"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    sealed interface AuthOutcome {
        data class Authorized(val accessToken: String) : AuthOutcome
        data class NeedsResolution(val pendingIntent: PendingIntent) : AuthOutcome
        data class Failed(val error: BackupError) : AuthOutcome
    }

    data class DriveAccountInfo(
        val email: String,
        val displayName: String?,
    )

    suspend fun requestDriveAuthorization(
        context: Context,
        forceAccountPickerAndConsent: Boolean,
        targetEmail: String? = null,
    ): AuthOutcome = suspendCancellableCoroutine { cont ->
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SCOPE_DRIVE_APPDATA)))
        if (forceAccountPickerAndConsent) {
            builder.setPrompt(
                AuthorizationRequest.Prompt.SELECT_ACCOUNT or AuthorizationRequest.Prompt.CONSENT
            )
        } else if (!targetEmail.isNullOrBlank()) {
            builder.setAccount(Account(targetEmail, GOOGLE_ACCOUNT_TYPE))
        }

        Identity.getAuthorizationClient(context)
            .authorize(builder.build())
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val pendingIntent = result.pendingIntent
                val token = result.accessToken
                when {
                    result.hasResolution() && pendingIntent != null ->
                        cont.resume(AuthOutcome.NeedsResolution(pendingIntent))
                    !token.isNullOrBlank() ->
                        cont.resume(AuthOutcome.Authorized(token))
                    else ->
                        cont.resume(AuthOutcome.Failed(BackupError.SignedOut))
                }
            }
            .addOnFailureListener { error ->
                if (!cont.isActive) return@addOnFailureListener
                cont.resume(AuthOutcome.Failed(mapPlayServicesAuthError(error)))
            }
    }

    fun extractTokenFromIntent(context: Context, data: Intent?): Result<String> {
        return try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (token.isNullOrBlank()) {
                Result.failure(BackupDriveException(BackupError.SignedOut))
            } else {
                Result.success(token)
            }
        } catch (e: Exception) {
            Result.failure(BackupDriveException(mapPlayServicesAuthError(e)))
        }
    }

    suspend fun clearCachedToken(context: Context, token: String) =
        suspendCancellableCoroutine { cont ->
            if (token.isBlank()) {
                cont.resume(Unit)
                return@suspendCancellableCoroutine
            }
            val request = ClearTokenRequest.builder()
                .setToken(token)
                .build()
            Identity.getAuthorizationClient(context)
                .clearToken(request)
                .addOnCompleteListener {
                    if (cont.isActive) cont.resume(Unit)
                }
        }

    suspend fun revokeAccess(context: Context, email: String?): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            if (email.isNullOrBlank()) {
                cont.resume(Result.success(Unit))
                return@suspendCancellableCoroutine
            }
            val request = RevokeAccessRequest.builder()
                .setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
                .setScopes(listOf(Scope(SCOPE_DRIVE_APPDATA)))
                .build()
            Identity.getAuthorizationClient(context)
                .revokeAccess(request)
                .addOnSuccessListener {
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(Result.failure(BackupDriveException(BackupError.SignedOut)))
                }
        }

    suspend fun fetchAccountInfo(accessToken: String): Result<DriveAccountInfo> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(DRIVE_ABOUT_URL)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            executeRequest(request) { body ->
                val userObj = JSONObject(body).optJSONObject("user")
                    ?: return@executeRequest Result.failure(BackupDriveException(BackupError.DriveApiError(500)))
                val email = userObj.optString("emailAddress", "").trim()
                if (email.isEmpty()) {
                    return@executeRequest Result.failure(BackupDriveException(BackupError.SignedOut))
                }
                val displayName = userObj.optString("displayName", "").takeIf { it.isNotBlank() }
                Result.success(DriveAccountInfo(email = email, displayName = displayName))
            }
        }

    suspend fun listBackups(accessToken: String, accountEmail: String): Result<List<BackupMetadata>> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(DRIVE_LIST_URL)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            executeRequest(request) { body ->
                val arr = JSONObject(body).optJSONArray("files")
                val list = mutableListOf<BackupMetadata>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "")
                        if (!name.startsWith("messaflow_backup")) continue
                        val fileId = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                        val sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L
                        val modifiedMs = parseRfc3339Ms(obj.optString("modifiedTime", ""))
                        val appProps = obj.optJSONObject("appProperties")
                        val createdMs = appProps?.optString("createdAtMs")?.toLongOrNull() ?: modifiedMs
                        val smsCount = appProps?.optString("smsCount")?.toIntOrNull() ?: 0
                        val settingsIncluded = appProps?.optString("settingsIncluded")?.toBooleanStrictOrNull() ?: true
                        val formatVersion = appProps?.optString("formatVersion")?.toIntOrNull()
                            ?: BackupRules.PAYLOAD_VERSION
                        val checksum = appProps?.optString("payloadSha256").orEmpty()
                        val appVersion = appProps?.optString("appVersion").orEmpty()
                        if (sizeBytes > 0L && createdMs > 0L) {
                            list.add(
                                BackupMetadata(
                                    fileId = fileId,
                                    fileName = name,
                                    createdAtMs = createdMs,
                                    sizeBytes = sizeBytes,
                                    smsCount = smsCount,
                                    settingsIncluded = settingsIncluded,
                                    appVersion = appVersion,
                                    formatVersion = formatVersion,
                                    checksumSha256 = checksum,
                                    accountEmail = accountEmail,
                                )
                            )
                        }
                    }
                }
                Result.success(list.sortedByDescending { it.createdAtMs })
            }
        }

    /**
     * Uploads a new encrypted backup to `appDataFolder` first, and only after success removes
     * older MessaFlow backups so a dropped upload never destroys the previous valid backup.
     */
    suspend fun uploadEncryptedBackup(
        accessToken: String,
        accountEmail: String,
        encryptedJson: String,
        createdAtMs: Long,
        smsCount: Int,
        settingsIncluded: Boolean,
        appVersion: String,
        checksumSha256: String,
    ): Result<BackupMetadata> = withContext(Dispatchers.IO) {
        val payloadBytes = encryptedJson.toByteArray(Charsets.UTF_8)
        if (payloadBytes.size > BackupRules.MAX_BACKUP_FILE_BYTES) {
            return@withContext Result.failure(BackupDriveException(BackupError.QuotaExceeded))
        }

        val existingIds = listBackups(accessToken, accountEmail)
            .getOrDefault(emptyList())
            .map { it.fileId }

        val boundary = "messaflow_boundary_${System.currentTimeMillis()}"
        val metadataJson = JSONObject().apply {
            put("name", BackupRules.DRIVE_BACKUP_FILE_NAME)
            put("mimeType", BackupRules.BACKUP_MIME_TYPE)
            put("parents", org.json.JSONArray().put("appDataFolder"))
            put(
                "appProperties",
                JSONObject().apply {
                    put("createdAtMs", createdAtMs.toString())
                    put("smsCount", smsCount.toString())
                    put("settingsIncluded", settingsIncluded.toString())
                    put("formatVersion", BackupRules.PAYLOAD_VERSION.toString())
                    put("appVersion", appVersion)
                    put("payloadSha256", checksumSha256.take(64))
                },
            )
        }.toString()

        val multipartBytes = buildMultipartRelatedBody(boundary, metadataJson, payloadBytes)
        val requestBody = multipartBytes.toRequestBody(
            "multipart/related; boundary=$boundary".toMediaType()
        )
        val request = Request.Builder()
            .url(DRIVE_UPLOAD_MULTIPART_URL)
            .header("Authorization", "Bearer $accessToken")
            .post(requestBody)
            .build()

        val uploadResult = executeRequest(request) { body ->
            val obj = JSONObject(body)
            val newId = obj.optString("id", "").takeIf { it.isNotBlank() }
                ?: return@executeRequest Result.failure(BackupDriveException(BackupError.DriveApiError(500)))
            val reportedSize = obj.optString("size", payloadBytes.size.toString()).toLongOrNull()
                ?: payloadBytes.size.toLong()
            Result.success(
                BackupMetadata(
                    fileId = newId,
                    fileName = obj.optString("name", BackupRules.DRIVE_BACKUP_FILE_NAME),
                    createdAtMs = createdAtMs,
                    sizeBytes = reportedSize.coerceAtLeast(payloadBytes.size.toLong()),
                    smsCount = smsCount,
                    settingsIncluded = settingsIncluded,
                    appVersion = appVersion,
                    formatVersion = BackupRules.PAYLOAD_VERSION,
                    checksumSha256 = checksumSha256,
                    accountEmail = accountEmail,
                )
            )
        }

        // Remove older backup copies only after the new upload succeeds.
        uploadResult.onSuccess { uploaded ->
            existingIds.filter { it != uploaded.fileId }.forEach { oldId ->
                runCatching { deleteBackup(accessToken, oldId) }
            }
        }
        uploadResult
    }

    suspend fun downloadBackup(accessToken: String, fileId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val safeId = fileId.trim()
            if (safeId.isEmpty() || !safeId.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
            }
            val request = Request.Builder()
                .url("$DRIVE_FILE_URL_PREFIX$safeId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            try {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty()
                        return@withContext Result.failure(
                            BackupDriveException(mapHttpError(response.code, errBody))
                        )
                    }
                    val contentLength = response.body?.contentLength() ?: -1L
                    if (contentLength > BackupRules.MAX_BACKUP_FILE_BYTES) {
                        return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
                    }
                    val bytes = response.body?.bytes()
                        ?: return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
                    if (bytes.size > BackupRules.MAX_BACKUP_FILE_BYTES) {
                        return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
                    }
                    Result.success(bytes.toString(Charsets.UTF_8))
                }
            } catch (_: UnknownHostException) {
                Result.failure(BackupDriveException(BackupError.Offline))
            } catch (_: SocketTimeoutException) {
                Result.failure(BackupDriveException(BackupError.Offline))
            } catch (_: IOException) {
                Result.failure(BackupDriveException(BackupError.Offline))
            } catch (_: Exception) {
                Result.failure(BackupDriveException(BackupError.InvalidBackup))
            }
        }

    suspend fun deleteBackup(accessToken: String, fileId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val safeId = fileId.trim()
            if (safeId.isEmpty() || !safeId.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
            }
            val request = Request.Builder()
                .url("$DRIVE_FILE_URL_PREFIX$safeId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            executeRequest(request) { Result.success(Unit) }
        }

    private fun buildMultipartRelatedBody(
        boundary: String,
        metadataJson: String,
        fileBytes: ByteArray,
    ): ByteArray {
        val header = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: ").append(BackupRules.BACKUP_MIME_TYPE).append("\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        val footer = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
        return header + fileBytes + footer
    }

    private fun <T> executeRequest(
        request: Request,
        onSuccess: (String) -> Result<T>,
    ): Result<T> {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(BackupDriveException(mapHttpError(response.code, body)))
                }
                onSuccess(body)
            }
        } catch (_: UnknownHostException) {
            Result.failure(BackupDriveException(BackupError.Offline))
        } catch (_: SocketTimeoutException) {
            Result.failure(BackupDriveException(BackupError.Offline))
        } catch (_: IOException) {
            Result.failure(BackupDriveException(BackupError.Offline))
        } catch (_: Exception) {
            Result.failure(BackupDriveException(BackupError.Unknown("unexpected")))
        }
    }

    private fun mapPlayServicesAuthError(error: Exception): BackupError {
        if (error is ApiException) {
            return when (error.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR -> BackupError.OAuthNotConfigured
                CommonStatusCodes.NETWORK_ERROR -> BackupError.Offline
                CommonStatusCodes.SIGN_IN_REQUIRED -> BackupError.SignedOut
                CommonStatusCodes.CANCELED -> BackupError.PermissionDenied
                else -> BackupError.Unknown("auth_${error.statusCode}")
            }
        }
        return BackupError.Unknown("auth_error")
    }

    private fun mapHttpError(code: Int, errorBody: String): BackupError {
        val lower = errorBody.lowercase(Locale.US)
        return when (code) {
            401 -> BackupError.SignedOut
            403 -> when {
                lower.contains("storagequotaexceeded") || lower.contains("quota") -> BackupError.QuotaExceeded
                lower.contains("accessnotconfigured") || lower.contains("api has not been used") -> BackupError.OAuthNotConfigured
                else -> BackupError.PermissionDenied
            }
            507 -> BackupError.QuotaExceeded
            else -> BackupError.DriveApiError(code)
        }
    }

    private fun parseRfc3339Ms(value: String): Long {
        if (value.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(value)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}

class BackupDriveException(val backupError: BackupError) : Exception()
