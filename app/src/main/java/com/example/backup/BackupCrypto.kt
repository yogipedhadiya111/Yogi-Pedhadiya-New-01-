package com.example.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-based authenticated encryption for MessaFlow backups.
 *
 * Design:
 * - Key derivation: PBKDF2WithHmacSHA256, 210,000 iterations, 16-byte random salt, 256-bit key.
 * - Authenticated cipher: AES/GCM/NoPadding, 12-byte random IV, 128-bit auth tag.
 * - Integrity check: GCM tag verification plus SHA-256 hash of decrypted UTF-8 payload.
 * - Cross-device recovery: Requires only the user's passphrase (no device Keystore lock-in).
 * - Never logs passphrases, keys, salts, IVs, or plaintext contents.
 */
object BackupCrypto {
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
    private const val KEY_ALGORITHM = "AES"
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    const val DEFAULT_ITERATIONS = 210_000
    private const val MIN_ALLOWED_ITERATIONS = 100_000
    private const val MAX_ALLOWED_ITERATIONS = 1_000_000

    private val secureRandom = SecureRandom()

    data class EncryptedEnvelopeHeader(
        val envelopeVersion: Int,
        val formatVersion: Int,
        val createdAtMs: Long,
        val smsCount: Int,
        val settingsIncluded: Boolean,
        val appVersion: String,
        val payloadSha256: String,
    )

    fun encrypt(
        plaintextJson: String,
        passphrase: CharArray,
        createdAtMs: Long,
        smsCount: Int,
        settingsIncluded: Boolean,
        appVersion: String,
        formatVersion: Int = BackupRules.PAYLOAD_VERSION,
        iterations: Int = DEFAULT_ITERATIONS,
    ): String {
        require(BackupRules.isValidPassphrase(passphrase)) {
            "Passphrase must be at least ${BackupRules.MIN_PASSPHRASE_LENGTH} characters."
        }
        require(iterations in MIN_ALLOWED_ITERATIONS..MAX_ALLOWED_ITERATIONS) {
            "Unsupported KDF iteration count."
        }
        val plaintextBytes = plaintextJson.toByteArray(Charsets.UTF_8)
        val payloadHash = sha256Hex(plaintextBytes)
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKey(passphrase, salt, iterations)
        return try {
            val secretKey = SecretKeySpec(keyBytes, KEY_ALGORITHM)
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
            val aad = buildAad(
                formatVersion = formatVersion,
                createdAtMs = createdAtMs,
                smsCount = smsCount,
                settingsIncluded = settingsIncluded,
                payloadSha256 = payloadHash,
            )
            cipher.updateAAD(aad)
            val ciphertext = cipher.doFinal(plaintextBytes)

            JSONObject().apply {
                put("format", BackupRules.ENVELOPE_FORMAT)
                put("envelopeVersion", BackupRules.ENVELOPE_VERSION)
                put("formatVersion", formatVersion)
                put("kdf", KDF_ALGORITHM)
                put("iterations", iterations)
                put("saltB64", BackupBase64.encode(salt))
                put("cipher", CIPHER_ALGORITHM)
                put("ivB64", BackupBase64.encode(iv))
                put("ciphertextB64", BackupBase64.encode(ciphertext))
                put("payloadSha256", payloadHash)
                put("createdAtMs", createdAtMs)
                put("smsCount", smsCount)
                put("settingsIncluded", settingsIncluded)
                put("appVersion", appVersion)
            }.toString()
        } finally {
            keyBytes.fill(0)
            plaintextBytes.fill(0)
        }
    }

    fun isEncryptedEnvelope(rawContent: String): Boolean {
        return try {
            val obj = JSONObject(rawContent)
            obj.optString("format") == BackupRules.ENVELOPE_FORMAT &&
                obj.optInt("envelopeVersion", 0) == BackupRules.ENVELOPE_VERSION &&
                obj.has("saltB64") &&
                obj.has("ivB64") &&
                obj.has("ciphertextB64")
        } catch (_: Exception) {
            false
        }
    }

    fun parseHeader(rawEnvelope: String): Result<EncryptedEnvelopeHeader> {
        return try {
            val obj = JSONObject(rawEnvelope)
            if (obj.optString("format") != BackupRules.ENVELOPE_FORMAT) {
                return Result.failure(IllegalArgumentException("Unrecognized envelope format"))
            }
            val envVersion = obj.optInt("envelopeVersion", 0)
            if (envVersion != BackupRules.ENVELOPE_VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported envelope version"))
            }
            val formatVersion = obj.optInt("formatVersion", 0)
            val createdAtMs = obj.optLong("createdAtMs", 0L)
            val payloadHash = obj.optString("payloadSha256", "")
            if (formatVersion !in 1..BackupRules.PAYLOAD_VERSION || createdAtMs <= 0L || payloadHash.length != 64) {
                return Result.failure(IllegalArgumentException("Invalid envelope metadata"))
            }
            Result.success(
                EncryptedEnvelopeHeader(
                    envelopeVersion = envVersion,
                    formatVersion = formatVersion,
                    createdAtMs = createdAtMs,
                    smsCount = obj.optInt("smsCount", 0).coerceAtLeast(0),
                    settingsIncluded = obj.optBoolean("settingsIncluded", true),
                    appVersion = obj.optString("appVersion", ""),
                    payloadSha256 = payloadHash,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decrypt(rawEnvelope: String, passphrase: CharArray): Result<Pair<EncryptedEnvelopeHeader, String>> {
        return try {
            val obj = JSONObject(rawEnvelope)
            val header = parseHeader(rawEnvelope).getOrElse { return Result.failure(it) }
            val kdf = obj.optString("kdf", "")
            val cipherName = obj.optString("cipher", "")
            val iterations = obj.optInt("iterations", 0)
            if (kdf != KDF_ALGORITHM || cipherName != CIPHER_ALGORITHM ||
                iterations !in MIN_ALLOWED_ITERATIONS..MAX_ALLOWED_ITERATIONS
            ) {
                return Result.failure(InvalidBackupFormatException())
            }
            val salt = BackupBase64.decode(obj.optString("saltB64", ""))
            val iv = BackupBase64.decode(obj.optString("ivB64", ""))
            val ciphertext = BackupBase64.decode(obj.optString("ciphertextB64", ""))
            if (salt.size != SALT_BYTES || iv.size != IV_BYTES || ciphertext.size < 16) {
                return Result.failure(InvalidBackupFormatException())
            }

            val keyBytes = deriveKey(passphrase, salt, iterations)
            val plaintextBytes = try {
                val secretKey = SecretKeySpec(keyBytes, KEY_ALGORITHM)
                val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
                val aad = buildAad(
                    formatVersion = header.formatVersion,
                    createdAtMs = header.createdAtMs,
                    smsCount = header.smsCount,
                    settingsIncluded = header.settingsIncluded,
                    payloadSha256 = header.payloadSha256,
                )
                cipher.updateAAD(aad)
                cipher.doFinal(ciphertext)
            } finally {
                keyBytes.fill(0)
            }

            val actualHash = sha256Hex(plaintextBytes)
            if (!MessageDigest.isEqual(
                    actualHash.toByteArray(Charsets.US_ASCII),
                    header.payloadSha256.lowercase().toByteArray(Charsets.US_ASCII),
                )
            ) {
                plaintextBytes.fill(0)
                return Result.failure(InvalidBackupFormatException())
            }
            val plaintext = plaintextBytes.toString(Charsets.UTF_8)
            plaintextBytes.fill(0)
            Result.success(header to plaintext)
        } catch (_: AEADBadTagException) {
            Result.failure(WrongPassphraseException())
        } catch (e: WrongPassphraseException) {
            Result.failure(e)
        } catch (e: InvalidBackupFormatException) {
            Result.failure(e)
        } catch (_: Exception) {
            Result.failure(InvalidBackupFormatException())
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun buildAad(
        formatVersion: Int,
        createdAtMs: Long,
        smsCount: Int,
        settingsIncluded: Boolean,
        payloadSha256: String,
    ): ByteArray {
        return "${BackupRules.ENVELOPE_FORMAT}|${BackupRules.ENVELOPE_VERSION}|$formatVersion|$createdAtMs|$smsCount|$settingsIncluded|$payloadSha256"
            .toByteArray(Charsets.UTF_8)
    }
}

class WrongPassphraseException : Exception("Backup passphrase is incorrect.")
class InvalidBackupFormatException : Exception("Backup file is corrupted or unsupported.")

/**
 * Wraps the user's backup passphrase locally using an Android Keystore AES-256-GCM key
 * strictly so opt-in automatic background backups (WorkManager) can run unattended.
 *
 * Cross-device restore never depends on this Keystore key — only the user's passphrase is needed.
 */
object KeystorePassphraseVault {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "messaflow_auto_backup_wrap_key"
    private const val PREFS_NAME = "messaflow_backup_keystore_vault"
    private const val KEY_CIPHERTEXT = "wrapped_passphrase_ct"
    private const val KEY_IV = "wrapped_passphrase_iv"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128

    fun hasStoredPassphrase(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_CIPHERTEXT, null).isNullOrBlank() &&
            !prefs.getString(KEY_IV, null).isNullOrBlank()
    }

    fun storePassphrase(context: Context, passphrase: CharArray): Result<Unit> {
        val raw = String(passphrase).toByteArray(Charsets.UTF_8)
        return try {
            val secretKey = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(raw)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CIPHERTEXT, BackupBase64.encode(ciphertext))
                .putString(KEY_IV, BackupBase64.encode(iv))
                .apply()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            raw.fill(0)
        }
    }

    fun loadPassphrase(context: Context): CharArray? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ctB64 = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        val ivB64 = prefs.getString(KEY_IV, null) ?: return null
        return try {
            val secretKey = getExistingKey() ?: return null
            val ciphertext = BackupBase64.decode(ctB64)
            val iv = BackupBase64.decode(ivB64)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
            val plaintext = cipher.doFinal(ciphertext)
            val chars = plaintext.toString(Charsets.UTF_8).toCharArray()
            plaintext.fill(0)
            chars
        } catch (_: Exception) {
            null
        }
    }

    fun clearPassphrase(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    private fun getExistingKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}

/**
 * Pure-Kotlin RFC 4648 Base64 codec so encryption works identically on API 24+ and plain JVM tests.
 */
internal object BackupBase64 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, ch -> this[ch.code] = index }
    }

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(ALPHABET[(triple shr 18) and 0x3F])
            out.append(ALPHABET[(triple shr 12) and 0x3F])
            out.append(if (i + 1 < data.size) ALPHABET[(triple shr 6) and 0x3F] else '=')
            out.append(if (i + 2 < data.size) ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun decode(encoded: String): ByteArray {
        val clean = encoded.filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        require(clean.length % 4 == 0) { "Invalid Base64 length" }
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val outLen = (clean.length / 4) * 3 - padding
        val out = ByteArray(outLen)
        var outIndex = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i])
            val c1 = decodeChar(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') 0 else decodeChar(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') 0 else decodeChar(clean[i + 3])
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIndex < outLen) out[outIndex++] = ((triple shr 16) and 0xFF).toByte()
            if (outIndex < outLen) out[outIndex++] = ((triple shr 8) and 0xFF).toByte()
            if (outIndex < outLen) out[outIndex++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun decodeChar(ch: Char): Int {
        val value = if (ch.code in 0..127) DECODE_TABLE[ch.code] else -1
        require(value >= 0) { "Invalid Base64 character" }
        return value
    }
}
