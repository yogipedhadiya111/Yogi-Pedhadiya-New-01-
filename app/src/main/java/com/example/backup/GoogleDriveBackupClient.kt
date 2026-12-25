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
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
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

    private val defaultHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val defaultRestClient: DriveRestClient by lazy {
        DriveRestClient(httpClient = defaultHttpClient)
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
            // AuthorizationRequest.Prompt is a single enum constant (NOT a bitmask).
            // SELECT_ACCOUNT shows the account picker; Play Services automatically
            // displays consent if that account has not yet granted drive.appdata.
            builder.setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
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
        defaultRestClient.fetchAccountInfo(accessToken)

    suspend fun listBackups(accessToken: String, accountEmail: String): Result<List<BackupMetadata>> =
        defaultRestClient.listBackups(accessToken, accountEmail)

    suspend fun uploadEncryptedBackup(
        accessToken: String,
        accountEmail: String,
        encryptedJson: String,
        createdAtMs: Long,
        smsCount: Int,
        settingsIncluded: Boolean,
        appVersion: String,
        checksumSha256: String,
    ): Result<BackupMetadata> = defaultRestClient.uploadEncryptedBackup(
        accessToken = accessToken,
        accountEmail = accountEmail,
        encryptedJson = encryptedJson,
        createdAtMs = createdAtMs,
        smsCount = smsCount,
        settingsIncluded = settingsIncluded,
        appVersion = appVersion,
        checksumSha256 = checksumSha256,
    )

    suspend fun downloadBackup(accessToken: String, fileId: String): Result<String> =
        defaultRestClient.downloadBackup(accessToken, fileId)

    suspend fun deleteBackup(accessToken: String, fileId: String): Result<Unit> =
        defaultRestClient.deleteBackup(accessToken, fileId)

    internal fun mapPlayServicesAuthError(error: Exception): BackupError {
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
}

/**
 * Pure OkHttp Drive v3 REST implementation separated from Play Services so it can be
 * regression-tested deterministically against a local mock HTTP server.
 */
internal class DriveRestClient(
    private val httpClient: OkHttpClient,
    private val apiBaseUrl: String = "https://www.googleapis.com/drive/v3",
    private val uploadBaseUrl: String = "https://www.googleapis.com/upload/drive/v3",
    private val maxListPages: Int = 10,
) {
    private val trimmedApiBase = apiBaseUrl.trimEnd('/')
    private val trimmedUploadBase = uploadBaseUrl.trimEnd('/')

    suspend fun fetchAccountInfo(accessToken: String): Result<GoogleDriveBackupClient.DriveAccountInfo> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$trimmedApiBase/about?fields=user(emailAddress,displayName)")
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
                Result.success(GoogleDriveBackupClient.DriveAccountInfo(email = email, displayName = displayName))
            }
        }

    suspend fun listBackups(accessToken: String, accountEmail: String): Result<List<BackupMetadata>> =
        withContext(Dispatchers.IO) {
            val collected = mutableListOf<BackupMetadata>()
            val seenIds = HashSet<String>()
            var pageToken: String? = null
            var pagesFetched = 0

            val query = URLEncoder.encode(
                "trashed = false and name contains 'messaflow_backup'",
                Charsets.UTF_8.name(),
            )
            val fields = URLEncoder.encode(
                "nextPageToken,files(id,name,size,modifiedTime,appProperties,trashed)",
                Charsets.UTF_8.name(),
            )

            while (pagesFetched < maxListPages) {
                val url = buildString {
                    append(trimmedApiBase)
                    append("/files?spaces=appDataFolder")
                    append("&q=").append(query)
                    append("&orderBy=modifiedTime%20desc")
                    append("&pageSize=50")
                    append("&fields=").append(fields)
                    if (!pageToken.isNullOrBlank()) {
                        append("&pageToken=").append(URLEncoder.encode(pageToken, Charsets.UTF_8.name()))
                    }
                }
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                val pageResult = executeRequest(request) { body ->
                    val root = JSONObject(body)
                    val arr = root.optJSONArray("files")
                    val pageItems = mutableListOf<BackupMetadata>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            if (obj.optBoolean("trashed", false)) continue
                            val name = obj.optString("name", "")
                            if (!name.startsWith("messaflow_backup")) continue
                            val fileId = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                            if (!seenIds.add(fileId)) continue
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
                                pageItems.add(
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
                    val nextToken = root.optString("nextPageToken", "").takeIf { it.isNotBlank() }
                    Result.success(pageItems to nextToken)
                }

                val (items, nextToken) = pageResult.getOrElse { return@withContext Result.failure(it) }
                collected.addAll(items)
                pagesFetched++
                if (nextToken == null) break
                pageToken = nextToken
            }

            Result.success(collected.sortedByDescending { it.createdAtMs })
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

        val listBeforeUpload = listBackups(accessToken, accountEmail)
        val preListError = (listBeforeUpload.exceptionOrNull() as? BackupDriveException)?.backupError
        if (preListError is BackupError.SignedOut || preListError is BackupError.OAuthNotConfigured) {
            return@withContext Result.failure(BackupDriveException(preListError))
        }
        val existingIds = listBeforeUpload
            .getOrDefault(emptyList())
            .map { it.fileId }

        val boundary = "messaflow_${UUID.randomUUID().toString().replace("-", "")}"
        val metadataJson = JSONObject().apply {
            put("name", BackupRules.DRIVE_BACKUP_FILE_NAME)
            put("mimeType", BackupRules.BACKUP_MIME_TYPE)
            put("parents", JSONArray().put("appDataFolder"))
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
            .url("$trimmedUploadBase/files?uploadType=multipart&fields=id,name,size,modifiedTime,appProperties")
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
                .url("$trimmedApiBase/files/$safeId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            try {
                httpClient.newCall(request).execute().use { response ->
                    val responseBody = response.body
                    if (!response.isSuccessful) {
                        val errBody = responseBody?.string().orEmpty()
                        return@withContext Result.failure(
                            BackupDriveException(mapHttpError(response.code, errBody))
                        )
                    }
                    if (responseBody == null) {
                        return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
                    }
                    val contentLength = responseBody.contentLength()
                    if (contentLength > BackupRules.MAX_BACKUP_FILE_BYTES) {
                        return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
                    }
                    val boundedBytes = readBoundedBytes(
                        stream = responseBody.byteStream(),
                        maxBytes = BackupRules.MAX_BACKUP_FILE_BYTES.toInt(),
                    ) ?: return@withContext Result.failure(BackupDriveException(BackupError.InvalidBackup))
                    Result.success(boundedBytes.toString(Charsets.UTF_8))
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
                .url("$trimmedApiBase/files/$safeId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            executeRequest(request) { Result.success(Unit) }
        }

    private fun readBoundedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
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

    companion object {
        private val RFC3339_REGEX = Regex(
            "^(\\d{4})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})(?:\\.(\\d+))?(Z|[+-]\\d{2}:\\d{2})$"
        )

        internal fun mapHttpError(code: Int, errorBody: String): BackupError {
            val reasons = extractErrorReasons(errorBody)
            val lower = errorBody.lowercase(Locale.US)
            return when (code) {
                401 -> BackupError.SignedOut
                403 -> when {
                    "storagequotaexceeded" in reasons ||
                        "quotaexceeded" in reasons ||
                        lower.contains("storagequotaexceeded") ||
                        lower.contains("storage quota") -> BackupError.QuotaExceeded
                    "accessnotconfigured" in reasons ||
                        "servicedisabled" in reasons ||
                        lower.contains("accessnotconfigured") ||
                        lower.contains("api has not been used") -> BackupError.OAuthNotConfigured
                    "ratelimitexceeded" in reasons ||
                        "userratelimitexceeded" in reasons -> BackupError.DriveApiError(429)
                    "autherror" in reasons || "invalidcredentials" in reasons -> BackupError.SignedOut
                    else -> BackupError.PermissionDenied
                }
                429 -> BackupError.DriveApiError(429)
                507 -> BackupError.QuotaExceeded
                else -> BackupError.DriveApiError(code)
            }
        }

        private fun extractErrorReasons(errorBody: String): Set<String> {
            if (errorBody.isBlank()) return emptySet()
            return try {
                val err = JSONObject(errorBody).optJSONObject("error") ?: return emptySet()
                val out = HashSet<String>()
                err.optString("status", "").takeIf { it.isNotBlank() }?.let {
                    out.add(it.lowercase(Locale.US))
                }
                val arr = err.optJSONArray("errors")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.optString("reason", "")
                            ?.takeIf { it.isNotBlank() }
                            ?.let { out.add(it.lowercase(Locale.US)) }
                    }
                }
                out
            } catch (_: Exception) {
                emptySet()
            }
        }

        /**
         * Parses RFC 3339 timestamps with UTC `Z`, numeric offsets (`+05:30`), and optional
         * fractional seconds of any precision safely on API 24+.
         */
        internal fun parseRfc3339Ms(value: String): Long {
            val trimmed = value.trim()
            val match = RFC3339_REGEX.matchEntire(trimmed) ?: return 0L
            return try {
                val year = match.groupValues[1].toInt()
                val month = match.groupValues[2].toInt()
                val day = match.groupValues[3].toInt()
                val hour = match.groupValues[4].toInt()
                val minute = match.groupValues[5].toInt()
                val second = match.groupValues[6].toInt()
                val fracRaw = match.groupValues[7]
                val millis = if (fracRaw.isEmpty()) {
                    0
                } else {
                    fracRaw.take(3).padEnd(3, '0').toInt()
                }
                val tzRaw = match.groupValues[8]
                val tzId = if (tzRaw == "Z") "UTC" else "GMT$tzRaw"
                Calendar.getInstance(TimeZone.getTimeZone(tzId)).apply {
                    isLenient = false
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month - 1)
                    set(Calendar.DAY_OF_MONTH, day)
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, second)
                    set(Calendar.MILLISECOND, millis)
                }.timeInMillis
            } catch (_: Exception) {
                0L
            }
        }
    }
}

class BackupDriveException(val backupError: BackupError) : Exception()
