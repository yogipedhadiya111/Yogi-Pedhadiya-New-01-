package com.example

import com.example.backup.BackupCrypto
import com.example.backup.BackupDriveException
import com.example.backup.BackupError
import com.example.backup.BackupRules
import com.example.backup.BackupSmsRepository
import com.example.backup.DriveRestClient
import com.example.backup.SmsBackupRecord
import com.example.backup.isRetryableDriveError
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoogleDriveBackupRegressionTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var client: DriveRestClient
    private val recordedRequests = CopyOnWriteArrayList<RecordedRequest>()
    @Volatile
    private var handler: (HttpExchange) -> Unit = { exchange -> sendJson(exchange, 404, """{"error":{"code":404}}""") }

    private data class RecordedRequest(
        val method: String,
        val pathAndQuery: String,
        val authHeader: String?,
        val bodyText: String,
    )

    @Before
    fun setUp() {
        recordedRequests.clear()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val bodyBytes = exchange.requestBody.readBytes()
            val query = exchange.requestURI.rawQuery
            val pathAndQuery = if (query.isNullOrEmpty()) exchange.requestURI.path else "${exchange.requestURI.path}?$query"
            recordedRequests.add(
                RecordedRequest(
                    method = exchange.requestMethod,
                    pathAndQuery = pathAndQuery,
                    authHeader = exchange.requestHeaders.getFirst("Authorization"),
                    bodyText = bodyBytes.toString(Charsets.UTF_8),
                )
            )
            handler(exchange)
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        client = DriveRestClient(
            httpClient = okHttp,
            apiBaseUrl = "$baseUrl/drive/v3",
            uploadBaseUrl = "$baseUrl/upload/drive/v3",
        )
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun fetchAccountInfo_parsesSuccessAndErrors() = runTest {
        handler = { ex ->
            sendJson(ex, 200, """{"user":{"emailAddress":"owner@example.com","displayName":"Owner"}}""")
        }
        val info = client.fetchAccountInfo("tok_1").getOrThrow()
        assertEquals("owner@example.com", info.email)
        assertEquals("Owner", info.displayName)
        assertEquals("Bearer tok_1", recordedRequests.last().authHeader)

        handler = { ex ->
            sendJson(ex, 401, """{"error":{"errors":[{"reason":"authError"}]}}""")
        }
        val err401 = (client.fetchAccountInfo("tok_expired").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.SignedOut, err401)

        handler = { ex ->
            sendJson(ex, 403, """{"error":{"errors":[{"reason":"accessNotConfigured"}]}}""")
        }
        val errOAuth = (client.fetchAccountInfo("tok_1").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.OAuthNotConfigured, errOAuth)

        handler = { ex ->
            sendJson(ex, 403, """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}""")
        }
        val errQuota = (client.fetchAccountInfo("tok_1").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.QuotaExceeded, errQuota)

        handler = { ex ->
            sendJson(ex, 403, """{"error":{"errors":[{"reason":"userRateLimitExceeded"}]}}""")
        }
        val errRate = (client.fetchAccountInfo("tok_1").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.DriveApiError(429), errRate)

        handler = { ex -> sendJson(ex, 429, """{"error":{"message":"Too many requests"}}""") }
        assertEquals(
            BackupError.DriveApiError(429),
            (client.fetchAccountInfo("tok_1").exceptionOrNull() as BackupDriveException).backupError,
        )

        handler = { ex -> sendJson(ex, 507, """{"error":{"message":"Insufficient Storage"}}""") }
        assertEquals(
            BackupError.QuotaExceeded,
            (client.fetchAccountInfo("tok_1").exceptionOrNull() as BackupDriveException).backupError,
        )
    }

    @Test
    fun listBackups_paginatesDedupesAndFiltersNonMessaFlowOrTrashed() = runTest {
        handler = { ex ->
            val query = ex.requestURI.rawQuery.orEmpty()
            if (query.contains("pageToken=page2")) {
                sendJson(
                    ex,
                    200,
                    """
                    {
                      "files": [
                        {"id":"id_dup","name":"messaflow_backup_v2.mfb","size":"2048","modifiedTime":"2026-12-20T10:00:00Z","trashed":false,"appProperties":{"createdAtMs":"2000","smsCount":"4"}},
                        {"id":"id_old","name":"messaflow_backup_v2.mfb","size":"1024","modifiedTime":"2026-12-19T10:00:00Z","trashed":false,"appProperties":{"createdAtMs":"1000","smsCount":"2"}},
                        {"id":"id_trashed","name":"messaflow_backup_v2.mfb","size":"1024","modifiedTime":"2026-12-21T10:00:00Z","trashed":true,"appProperties":{"createdAtMs":"3000"}},
                        {"id":"id_other","name":"unrelated_file.json","size":"500","modifiedTime":"2026-12-21T10:00:00Z","trashed":false}
                      ]
                    }
                    """.trimIndent(),
                )
            } else {
                sendJson(
                    ex,
                    200,
                    """
                    {
                      "nextPageToken": "page2",
                      "files": [
                        {"id":"id_dup","name":"messaflow_backup_v2.mfb","size":"2048","modifiedTime":"2026-12-20T10:00:00Z","trashed":false,"appProperties":{"createdAtMs":"2000","smsCount":"4"}}
                      ]
                    }
                    """.trimIndent(),
                )
            }
        }

        val list = client.listBackups("tok_1", "owner@example.com").getOrThrow()
        assertEquals(2, list.size)
        assertEquals("id_dup", list[0].fileId)
        assertEquals("id_old", list[1].fileId)
        assertTrue(recordedRequests.all { it.pathAndQuery.contains("spaces=appDataFolder") })
        assertTrue(recordedRequests.first().pathAndQuery.contains("trashed"))
    }

    @Test
    fun uploadEncryptedBackup_usesAppDataFolderAndDeletesOldOnlyAfterSuccess() = runTest {
        val encrypted = BackupCrypto.encrypt(
            plaintextJson = """{"format":"messaflow_backup_payload","version":2,"createdAtMs":5000,"sms":[{"address":"123","body":"TOP_SECRET_OTP_999"}]}""",
            passphrase = "UnitTestPassphrase!9".toCharArray(),
            createdAtMs = 5000L,
            smsCount = 1,
            settingsIncluded = true,
            appVersion = "1.2",
            iterations = 100_000,
        )
        handler = { ex ->
            when {
                ex.requestMethod == "GET" && ex.requestURI.path.endsWith("/files") -> {
                    sendJson(
                        ex,
                        200,
                        """{"files":[{"id":"old_file_1","name":"messaflow_backup_v2.mfb","size":"1200","modifiedTime":"2026-12-01T00:00:00Z","appProperties":{"createdAtMs":"1000"}}]}""",
                    )
                }
                ex.requestMethod == "POST" -> {
                    sendJson(ex, 200, """{"id":"new_file_2","name":"messaflow_backup_v2.mfb","size":"${encrypted.length}"}""")
                }
                ex.requestMethod == "DELETE" -> {
                    ex.sendResponseHeaders(204, -1)
                    ex.close()
                }
                else -> sendJson(ex, 404, "{}")
            }
        }

        val uploaded = client.uploadEncryptedBackup(
            accessToken = "tok_1",
            accountEmail = "owner@example.com",
            encryptedJson = encrypted,
            createdAtMs = 5000L,
            smsCount = 1,
            settingsIncluded = true,
            appVersion = "1.2",
            checksumSha256 = "abc123",
        ).getOrThrow()

        assertEquals("new_file_2", uploaded.fileId)
        val postReq = recordedRequests.first { it.method == "POST" }
        assertTrue(postReq.bodyText.contains(""""parents":["appDataFolder"]"""))
        assertFalse("Plaintext SMS must never appear in upload body", postReq.bodyText.contains("TOP_SECRET_OTP_999"))
        val deleteIdx = recordedRequests.indexOfFirst { it.method == "DELETE" }
        val postIdx = recordedRequests.indexOfFirst { it.method == "POST" }
        assertTrue("Old backup must be deleted only AFTER POST succeeds", deleteIdx > postIdx)
        assertTrue(recordedRequests[deleteIdx].pathAndQuery.endsWith("/old_file_1"))
    }

    @Test
    fun uploadEncryptedBackup_failureDoesNotDeletePreviousBackup() = runTest {
        for (statusCode in listOf(500, 507)) {
            recordedRequests.clear()
            handler = { ex ->
                when (ex.requestMethod) {
                    "GET" -> sendJson(
                        ex,
                        200,
                        """{"files":[{"id":"keep_me","name":"messaflow_backup_v2.mfb","size":"1200","modifiedTime":"2026-12-01T00:00:00Z","appProperties":{"createdAtMs":"1000"}}]}""",
                    )
                    "POST" -> sendJson(ex, statusCode, """{"error":{"code":$statusCode}}""")
                    else -> sendJson(ex, 500, "{}")
                }
            }
            val result = client.uploadEncryptedBackup(
                accessToken = "tok_1",
                accountEmail = "owner@example.com",
                encryptedJson = """{"format":"messaflow_encrypted_backup"}""",
                createdAtMs = 9000L,
                smsCount = 0,
                settingsIncluded = true,
                appVersion = "1.2",
                checksumSha256 = "def456",
            )
            assertTrue(result.isFailure)
            assertTrue("Must never DELETE old backup on HTTP $statusCode", recordedRequests.none { it.method == "DELETE" })
        }
    }

    @Test
    fun uploadEncryptedBackup_preList401FailsEarlyWithoutPosting() = runTest {
        handler = { ex -> sendJson(ex, 401, """{"error":{"errors":[{"reason":"authError"}]}}""") }
        val result = client.uploadEncryptedBackup(
            accessToken = "tok_expired",
            accountEmail = "owner@example.com",
            encryptedJson = "{}",
            createdAtMs = 1000L,
            smsCount = 0,
            settingsIncluded = true,
            appVersion = "1.2",
            checksumSha256 = "aaa",
        )
        assertEquals(BackupError.SignedOut, (result.exceptionOrNull() as BackupDriveException).backupError)
        assertTrue(recordedRequests.none { it.method == "POST" })
    }

    @Test
    fun downloadBackup_handlesSuccess404InvalidIdAndOversizedPayloads() = runTest {
        handler = { ex -> sendJson(ex, 200, """{"ok":true}""") }
        assertEquals("""{"ok":true}""", client.downloadBackup("tok_1", "valid_Id-1").getOrThrow())

        // Invalid path traversal / injected ID rejected before HTTP call
        val prevCount = recordedRequests.size
        val badIdErr = (client.downloadBackup("tok_1", "../etc/passwd").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.InvalidBackup, badIdErr)
        assertEquals(prevCount, recordedRequests.size)

        handler = { ex -> sendJson(ex, 404, """{"error":{"code":404}}""") }
        assertEquals(
            BackupError.DriveApiError(404),
            (client.downloadBackup("tok_1", "missing_id").exceptionOrNull() as BackupDriveException).backupError,
        )

        // Chunked oversized stream exceeding MAX_BACKUP_FILE_BYTES
        handler = { ex ->
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, 0) // chunked transfer encoding
            val chunk = ByteArray(64 * 1024) { 'A'.code.toByte() }
            val chunksNeeded = (BackupRules.MAX_BACKUP_FILE_BYTES / chunk.size).toInt() + 2
            ex.responseBody.use { os ->
                runCatching {
                    repeat(chunksNeeded) { os.write(chunk) }
                }
            }
        }
        val oversizedErr = (client.downloadBackup("tok_1", "huge_id").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.InvalidBackup, oversizedErr)
    }

    @Test
    fun deleteBackup_succeedsOn204AndRejectsInvalidId() = runTest {
        handler = { ex ->
            ex.sendResponseHeaders(204, -1)
            ex.close()
        }
        assertTrue(client.deleteBackup("tok_1", "file_123").isSuccess)
        val badErr = (client.deleteBackup("tok_1", "bad/id").exceptionOrNull() as BackupDriveException).backupError
        assertEquals(BackupError.InvalidBackup, badErr)
    }

    @Test
    fun parseRfc3339Ms_supportsUtcOffsetsAndFractionalSeconds() {
        val utc = DriveRestClient.parseRfc3339Ms("2026-12-25T10:30:00Z")
        val withMicros = DriveRestClient.parseRfc3339Ms("2026-12-25T10:30:00.123456Z")
        val withOffset = DriveRestClient.parseRfc3339Ms("2026-12-25T16:00:00+05:30")
        assertTrue(utc > 0L)
        assertEquals(utc + 123L, withMicros)
        assertEquals(utc, withOffset)
        assertEquals(0L, DriveRestClient.parseRfc3339Ms("not-a-timestamp"))
    }

    @Test
    fun retryableDriveErrors_matchTransientStatusesOnly() {
        assertTrue(BackupError.Offline.isRetryableDriveError())
        assertTrue(BackupError.DriveApiError(429).isRetryableDriveError())
        assertTrue(BackupError.DriveApiError(500).isRetryableDriveError())
        assertTrue(BackupError.DriveApiError(503).isRetryableDriveError())
        assertFalse(BackupError.DriveApiError(404).isRetryableDriveError())
        assertFalse(BackupError.DriveApiError(400).isRetryableDriveError())
        assertFalse(BackupError.SignedOut.isRetryableDriveError())
        assertFalse(BackupError.QuotaExceeded.isRetryableDriveError())
        assertFalse(BackupError.OAuthNotConfigured.isRetryableDriveError())
        assertFalse(BackupError.WrongPassphrase.isRetryableDriveError())
    }

    @Test
    fun smsRepository_requiresRoleAndPermissionBeforeReadingOrRestoring() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val readResult = BackupSmsRepository.readAllSmsForBackup(context)
        assertTrue(readResult.isFailure)
        assertTrue(readResult.exceptionOrNull() is SecurityException)

        val restoreResult = BackupSmsRepository.restoreSmsRecords(
            context,
            listOf(SmsBackupRecord("+919876543210", "Hi", 1_760_000_000_000L, 1, true, "1")),
        )
        assertTrue(restoreResult.isFailure)
        assertTrue(restoreResult.exceptionOrNull() is SecurityException)
    }

    @Test
    fun backupRestoreScreen_containsNoAdsAndMarksSensitiveFlow() {
        val screenFile = File("src/main/java/com/example/ui/screens/BackupRestoreScreen.kt")
        assertTrue("Expected BackupRestoreScreen.kt to exist", screenFile.exists())
        val content = screenFile.readText()
        assertFalse("BackupRestoreScreen must not render AnchoredAdaptiveBanner", content.contains("AnchoredAdaptiveBanner"))
        assertFalse("BackupRestoreScreen must not reference AdPlacement", content.contains("AdPlacement"))
        assertTrue("BackupRestoreScreen must guard sensitive flow", content.contains("AdManager.isSensitiveFlowActive = true"))
    }

    private fun sendJson(exchange: HttpExchange, code: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=UTF-8")
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
