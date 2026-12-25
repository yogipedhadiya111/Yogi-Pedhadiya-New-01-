package com.example.backup

import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes and validates MessaFlow v2 backup payloads (settings + optional SMS records)
 * and reads legacy v1 local JSON snapshots for backwards-compatible restore.
 */
object BackupPayloadCodec {

    fun encodePayload(payload: BackupPayload): String {
        val prefsObj = JSONObject(payload.preferencesJson)
        val smsArray = JSONArray()
        payload.smsRecords.forEach { rec ->
            smsArray.put(
                JSONObject().apply {
                    put("address", rec.address)
                    put("body", rec.body)
                    put("dateMs", rec.dateMs)
                    put("type", rec.type)
                    put("read", rec.read)
                    if (!rec.threadId.isNullOrBlank()) {
                        put("threadId", rec.threadId)
                    }
                }
            )
        }
        return JSONObject().apply {
            put("format", BackupRules.PAYLOAD_FORMAT)
            put("version", payload.formatVersion)
            put("createdAtMs", payload.createdAtMs)
            put("appVersion", payload.appVersion)
            put("settings", prefsObj)
            put("smsRecords", smsArray)
        }.toString()
    }

    fun decodePayload(rawJson: String): Result<BackupPayload> {
        return try {
            val root = JSONObject(rawJson)
            val format = root.optString("format", "")
            when (format) {
                BackupRules.PAYLOAD_FORMAT -> decodeV2(root)
                "messages_local_backup" -> decodeLegacyV1(root)
                else -> Result.failure(InvalidBackupFormatException())
            }
        } catch (_: Exception) {
            Result.failure(InvalidBackupFormatException())
        }
    }

    private fun decodeV2(root: JSONObject): Result<BackupPayload> {
        val version = root.optInt("version", 0)
        if (version !in 1..BackupRules.PAYLOAD_VERSION) {
            return Result.failure(InvalidBackupFormatException())
        }
        val createdAtMs = root.optLong("createdAtMs", 0L)
        if (createdAtMs <= 0L) {
            return Result.failure(InvalidBackupFormatException())
        }
        val settingsObj = root.optJSONObject("settings") ?: return Result.failure(InvalidBackupFormatException())
        val smsRecords = mutableListOf<SmsBackupRecord>()
        val smsArr = root.optJSONArray("smsRecords")
        if (smsArr != null) {
            for (i in 0 until smsArr.length()) {
                val obj = smsArr.optJSONObject(i) ?: continue
                val address = obj.optString("address", "").trim()
                val dateMs = obj.optLong("dateMs", 0L)
                if (address.isEmpty() || dateMs <= 0L) continue
                val body = obj.optString("body", "")
                val type = obj.optInt("type", SMS_TYPE_INBOX)
                    .let { if (it == SMS_TYPE_SENT || it == SMS_TYPE_OUTBOX) SMS_TYPE_SENT else SMS_TYPE_INBOX }
                smsRecords.add(
                    SmsBackupRecord(
                        address = address,
                        body = body,
                        dateMs = dateMs,
                        type = type,
                        read = obj.optBoolean("read", true),
                        threadId = obj.optString("threadId", "").takeIf { it.isNotBlank() },
                    )
                )
            }
        }
        return Result.success(
            BackupPayload(
                formatVersion = version,
                createdAtMs = createdAtMs,
                appVersion = root.optString("appVersion", ""),
                preferencesJson = settingsObj.toString(),
                smsRecords = smsRecords,
            )
        )
    }

    private fun decodeLegacyV1(root: JSONObject): Result<BackupPayload> {
        val createdAtMs = root.optLong("exportedAtMs", System.currentTimeMillis())
        val smsRecords = mutableListOf<SmsBackupRecord>()
        val snapshotArr = root.optJSONArray("smsSnapshot")
        if (snapshotArr != null) {
            for (i in 0 until snapshotArr.length()) {
                val obj = snapshotArr.optJSONObject(i) ?: continue
                val sender = obj.optString("sender", "").trim()
                val timestampMs = obj.optLong("timestampMs", 0L)
                if (sender.isEmpty() || timestampMs <= 0L) continue
                smsRecords.add(
                    SmsBackupRecord(
                        address = sender,
                        body = obj.optString("body", ""),
                        dateMs = timestampMs,
                        type = if (obj.optBoolean("isOutgoing", false)) SMS_TYPE_SENT else SMS_TYPE_INBOX,
                        read = true,
                        threadId = obj.optString("threadId", "").takeIf { it.isNotBlank() },
                    )
                )
            }
        }
        return Result.success(
            BackupPayload(
                formatVersion = 1,
                createdAtMs = createdAtMs,
                appVersion = "legacy",
                preferencesJson = root.toString(),
                smsRecords = smsRecords,
            )
        )
    }

    fun countSettingsItems(preferencesJson: String): Int {
        return try {
            val root = JSONObject(preferencesJson)
            var total = 0
            if (root.has("preferences")) total++
            total += root.optJSONArray("pinnedThreadIds")?.length() ?: 0
            total += root.optJSONArray("archivedThreadIds")?.length() ?: 0
            total += root.optJSONArray("starredThreadIds")?.length() ?: 0
            total += root.optJSONArray("starredMessageIds")?.length() ?: 0
            total += root.optJSONArray("blockedNumbers")?.length() ?: 0
            total += root.optJSONObject("categoryOverrides")?.length() ?: 0
            total += root.optJSONArray("scheduledMessages")?.length() ?: 0
            total
        } catch (_: Exception) {
            0
        }
    }

    const val SMS_TYPE_INBOX = 1
    const val SMS_TYPE_SENT = 2
    const val SMS_TYPE_OUTBOX = 4
}
