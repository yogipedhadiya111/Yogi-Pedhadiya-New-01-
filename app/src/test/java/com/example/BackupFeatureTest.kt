package com.example

import com.example.backup.AutoBackupFrequency
import com.example.backup.BackupCrypto
import com.example.backup.BackupMetadata
import com.example.backup.BackupPayload
import com.example.backup.BackupPayloadCodec
import com.example.backup.BackupRules
import com.example.backup.SmsBackupRecord
import com.example.backup.WrongPassphraseException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupFeatureTest {

    @Test
    fun encryptDecryptRoundTripPreservesPayloadAndMetadata() {
        val samplePayload = BackupPayload(
            formatVersion = BackupRules.PAYLOAD_VERSION,
            createdAtMs = 1_760_000_000_000L,
            appVersion = "1.0",
            preferencesJson = """{"format":"messages_local_backup","preferences":{"themeMode":"DARK"}}""",
            smsRecords = listOf(
                SmsBackupRecord(
                    address = "+91 98765 43210",
                    body = "Hello from test backup",
                    dateMs = 1_760_000_000_123L,
                    type = BackupPayloadCodec.SMS_TYPE_INBOX,
                    read = true,
                    threadId = "42",
                )
            ),
        )
        val plaintext = BackupPayloadCodec.encodePayload(samplePayload)
        val encrypted = BackupCrypto.encrypt(
            plaintextJson = plaintext,
            passphrase = "StrongPassphrase!123".toCharArray(),
            createdAtMs = samplePayload.createdAtMs,
            smsCount = samplePayload.smsRecords.size,
            settingsIncluded = true,
            appVersion = "1.0",
            iterations = 100_000,
        )

        assertTrue(BackupCrypto.isEncryptedEnvelope(encrypted))
        assertFalse(encrypted.contains("Hello from test backup"))

        val decrypted = BackupCrypto.decrypt(encrypted, "StrongPassphrase!123".toCharArray())
        assertTrue(decrypted.isSuccess)
        val (header, decodedText) = decrypted.getOrThrow()
        assertEquals(samplePayload.createdAtMs, header.createdAtMs)
        assertEquals(1, header.smsCount)

        val decodedPayload = BackupPayloadCodec.decodePayload(decodedText).getOrThrow()
        assertEquals(1, decodedPayload.smsRecords.size)
        assertEquals("Hello from test backup", decodedPayload.smsRecords.first().body)
        assertEquals("+91 98765 43210", decodedPayload.smsRecords.first().address)
    }

    @Test
    fun decryptRejectsWrongPassphrase() {
        val encrypted = BackupCrypto.encrypt(
            plaintextJson = """{"format":"messaflow_backup_payload","version":2,"createdAtMs":1000,"settings":{}}""",
            passphrase = "CorrectPassphrase!".toCharArray(),
            createdAtMs = 1000L,
            smsCount = 0,
            settingsIncluded = true,
            appVersion = "1.0",
            iterations = 100_000,
        )
        val result = BackupCrypto.decrypt(encrypted, "WrongPassphrase!".toCharArray())
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is WrongPassphraseException)
    }

    @Test
    fun decryptRejectsTamperedHeaderOrCiphertext() {
        val encrypted = BackupCrypto.encrypt(
            plaintextJson = """{"format":"messaflow_backup_payload","version":2,"createdAtMs":1000,"settings":{}}""",
            passphrase = "CorrectPassphrase!".toCharArray(),
            createdAtMs = 1000L,
            smsCount = 0,
            settingsIncluded = true,
            appVersion = "1.0",
            iterations = 100_000,
        )
        val tamperedHeader = JSONObject(encrypted).apply {
            put("smsCount", 99)
        }.toString()
        assertTrue(BackupCrypto.decrypt(tamperedHeader, "CorrectPassphrase!".toCharArray()).isFailure)

        val tamperedHash = JSONObject(encrypted).apply {
            put("payloadSha256", "0".repeat(64))
        }.toString()
        assertTrue(BackupCrypto.decrypt(tamperedHash, "CorrectPassphrase!".toCharArray()).isFailure)
    }

    @Test
    fun decryptRejectsInvalidEnvelopeJson() {
        assertFalse(BackupCrypto.isEncryptedEnvelope("not valid json"))
        assertTrue(BackupCrypto.decrypt("{}", "CorrectPassphrase!".toCharArray()).isFailure)
        assertTrue(BackupPayloadCodec.decodePayload("{\"format\":\"unknown\"}").isFailure)
    }

    @Test
    fun legacyV1BackupSnapshotDecodesGracefully() {
        val legacy = """
            {
              "format": "messages_local_backup",
              "version": 1,
              "exportedAtMs": 1700000000000,
              "preferences": {"themeMode": "LIGHT"},
              "smsSnapshot": [
                {"threadId": "7", "sender": "BankAlert", "body": "Txn alert", "timestampMs": 1700000001000, "isOutgoing": false}
              ]
            }
        """.trimIndent()
        val decoded = BackupPayloadCodec.decodePayload(legacy).getOrThrow()
        assertEquals(1, decoded.formatVersion)
        assertEquals(1, decoded.smsRecords.size)
        assertEquals("BankAlert", decoded.smsRecords.first().address)
        assertEquals(BackupPayloadCodec.SMS_TYPE_INBOX, decoded.smsRecords.first().type)
    }

    @Test
    fun duplicateSmsFingerprintsMatchNormalizedAddressesAndDistinguishDifferentBodies() {
        val fp1 = BackupRules.computeSmsFingerprint("+91 98765-43210", 1_700_000_000L, "Hello")
        val fp2 = BackupRules.computeSmsFingerprint("+919876543210", 1_700_000_000L, "Hello ")
        val fp3 = BackupRules.computeSmsFingerprint("+919876543210", 1_700_000_000L, "Different")
        val fpAlpha1 = BackupRules.computeSmsFingerprint("vk-hdfcbk", 1_700_000_000L, "Code")
        val fpAlpha2 = BackupRules.computeSmsFingerprint("VK-HDFCBK", 1_700_000_000L, "Code")

        assertEquals(fp1, fp2)
        assertNotEquals(fp1, fp3)
        assertEquals(fpAlpha1, fpAlpha2)
    }

    @Test
    fun restoreButtonEligibilityRequiresSignedInValidRemoteBackupAndIdleState() {
        val validRemote = BackupMetadata(
            fileId = "abc123",
            fileName = BackupRules.DRIVE_BACKUP_FILE_NAME,
            createdAtMs = 1_760_000_000_000L,
            sizeBytes = 2048L,
            smsCount = 5,
            settingsIncluded = true,
            appVersion = "1.0",
            formatVersion = 2,
            checksumSha256 = "a".repeat(64),
            accountEmail = "user@example.com",
        )
        assertTrue(BackupRules.canRestore(validRemote, isBusy = false, isSignedIn = true))
        assertFalse(BackupRules.canRestore(null, isBusy = false, isSignedIn = true))
        assertFalse(BackupRules.canRestore(validRemote, isBusy = true, isSignedIn = true))
        assertFalse(BackupRules.canRestore(validRemote, isBusy = false, isSignedIn = false))
        assertFalse(BackupRules.canRestore(validRemote.copy(sizeBytes = 0L), isBusy = false, isSignedIn = true))
        assertFalse(BackupRules.canRestore(validRemote.copy(fileId = ""), isBusy = false, isSignedIn = true))
    }

    @Test
    fun autoBackupFrequencyDefaultsToOffAndMapsIntervals() {
        assertEquals(AutoBackupFrequency.OFF, AutoBackupFrequency.fromKey(null))
        assertEquals(AutoBackupFrequency.OFF, AutoBackupFrequency.fromKey("invalid"))
        assertEquals(null, AutoBackupFrequency.OFF.intervalHours)
        assertEquals(24L, AutoBackupFrequency.DAILY.intervalHours)
        assertEquals(168L, AutoBackupFrequency.WEEKLY.intervalHours)
        assertEquals(720L, AutoBackupFrequency.MONTHLY.intervalHours)
    }

    @Test
    fun passphraseValidationAndSizeFormattingWork() {
        assertFalse(BackupRules.isValidPassphrase("short".toCharArray()))
        assertFalse(BackupRules.isValidPassphrase("        ".toCharArray()))
        assertTrue(BackupRules.isValidPassphrase("ValidPass1".toCharArray()))
        assertEquals("0 B", BackupRules.formatByteSize(0L))
        assertEquals("512 B", BackupRules.formatByteSize(512L))
        assertEquals("1.5 KB", BackupRules.formatByteSize(1536L))
        assertEquals("2.00 MB", BackupRules.formatByteSize(2L * 1024L * 1024L))
    }
}
