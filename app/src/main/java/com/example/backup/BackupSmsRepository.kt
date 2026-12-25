package com.example.backup

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import android.util.Log
import com.example.sms.DefaultSmsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads and merges user-authorized SMS records under Android's ROLE_SMS and READ_SMS rules.
 *
 * Safeguards:
 * - Never logs SMS text, OTPs, sender addresses, or contact details.
 * - Never deletes or overwrites existing device messages during restore.
 * - Skips duplicate messages using a SHA-256 fingerprint of normalized address, timestamp, and body.
 */
data class SmsRestoreResult(
    val insertedCount: Int,
    val skippedDuplicateCount: Int,
    val failedCount: Int,
)

/**
 * Inserts only non-duplicate SMS records. Existing messages are never deleted or overwritten.
 * Per-row provider errors are counted cleanly so valid records continue to restore.
 */
object BackupSmsRepository {
    private const val TAG = "BackupSmsRepository"
    private const val MAX_SMS_RECORDS_PER_BACKUP = 20_000

    suspend fun readAllSmsForBackup(context: Context): Result<List<SmsBackupRecord>> =
        withContext(Dispatchers.IO) {
            if (!DefaultSmsHelper.isDefaultSmsApp(context) || !DefaultSmsHelper.hasReadSmsPermission(context)) {
                return@withContext Result.failure(SecurityException("ROLE_SMS and READ_SMS required"))
            }
            val records = mutableListOf<SmsBackupRecord>()
            try {
                val projection = arrayOf(
                    Telephony.Sms.THREAD_ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                    Telephony.Sms.TYPE,
                    Telephony.Sms.READ,
                )
                context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.DATE} ASC",
                )?.use { cursor ->
                    val threadIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                    val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                    val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)
                    while (cursor.moveToNext() && records.size < MAX_SMS_RECORDS_PER_BACKUP) {
                        val address = cursor.getString(addrIdx)?.trim().orEmpty()
                        val dateMs = cursor.getLong(dateIdx)
                        if (address.isEmpty() || dateMs <= 0L) continue
                        val rawType = cursor.getInt(typeIdx)
                        val normalizedType = if (
                            rawType == Telephony.Sms.MESSAGE_TYPE_SENT ||
                            rawType == Telephony.Sms.MESSAGE_TYPE_OUTBOX
                        ) {
                            BackupPayloadCodec.SMS_TYPE_SENT
                        } else {
                            BackupPayloadCodec.SMS_TYPE_INBOX
                        }
                        records.add(
                            SmsBackupRecord(
                                address = address,
                                body = cursor.getString(bodyIdx).orEmpty(),
                                dateMs = dateMs,
                                type = normalizedType,
                                read = cursor.getInt(readIdx) != 0,
                                threadId = cursor.getString(threadIdx),
                            )
                        )
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read SMS provider"))
                Result.success(records)
            } catch (e: SecurityException) {
                Log.w(TAG, "SMS backup read denied (${e.javaClass.simpleName})")
                Result.failure(e)
            } catch (e: Exception) {
                Log.w(TAG, "SMS backup read failed (${e.javaClass.simpleName})")
                Result.failure(e)
            }
        }

    suspend fun restoreSmsRecords(
        context: Context,
        records: List<SmsBackupRecord>,
    ): Result<SmsRestoreResult> = withContext(Dispatchers.IO) {
        if (!DefaultSmsHelper.isDefaultSmsApp(context) || !DefaultSmsHelper.hasReadSmsPermission(context)) {
            return@withContext Result.failure(SecurityException("ROLE_SMS and READ_SMS required"))
        }
        if (records.isEmpty()) return@withContext Result.success(SmsRestoreResult(0, 0, 0))

        try {
            val existingFingerprints = HashSet<String>()
            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.DATE,
                Telephony.Sms.BODY,
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                while (cursor.moveToNext()) {
                    val addr = cursor.getString(addrIdx).orEmpty()
                    val date = cursor.getLong(dateIdx)
                    val body = cursor.getString(bodyIdx).orEmpty()
                    if (addr.isNotEmpty() && date > 0L) {
                        existingFingerprints.add(BackupRules.computeSmsFingerprint(addr, date, body))
                    }
                }
            }

            var inserted = 0
            var skipped = 0
            var failed = 0
            records.forEach { rec ->
                if (rec.address.isBlank() || rec.dateMs <= 0L) {
                    failed++
                    return@forEach
                }
                val fingerprint = BackupRules.computeSmsFingerprint(rec.address, rec.dateMs, rec.body)
                if (!existingFingerprints.add(fingerprint)) {
                    skipped++
                    return@forEach
                }
                val isSent = rec.type == BackupPayloadCodec.SMS_TYPE_SENT
                val uri = if (isSent) Telephony.Sms.Sent.CONTENT_URI else Telephony.Sms.Inbox.CONTENT_URI
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, rec.address)
                    put(Telephony.Sms.BODY, rec.body)
                    put(Telephony.Sms.DATE, rec.dateMs)
                    put(Telephony.Sms.READ, if (rec.read) 1 else 0)
                    put(Telephony.Sms.TYPE, if (isSent) Telephony.Sms.MESSAGE_TYPE_SENT else Telephony.Sms.MESSAGE_TYPE_INBOX)
                }
                try {
                    val insertedUri = context.contentResolver.insert(uri, values)
                    if (insertedUri != null) {
                        inserted++
                    } else {
                        failed++
                    }
                } catch (_: Exception) {
                    failed++
                }
            }
            Result.success(SmsRestoreResult(inserted, skipped, failed))
        } catch (e: SecurityException) {
            Log.w(TAG, "SMS restore denied (${e.javaClass.simpleName})")
            Result.failure(e)
        } catch (e: Exception) {
            Log.w(TAG, "SMS restore failed (${e.javaClass.simpleName})")
            Result.failure(e)
        }
    }
}
