package com.example.calls

import android.content.Context
import android.provider.CallLog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Privacy-first repository reading real device call history strictly when BOTH:
 * 1. An eligible Android role (`ROLE_CALL_SCREENING` or `ROLE_DIALER`) is held, AND
 * 2. Runtime `READ_CALL_LOG` permission is actively granted.
 *
 * Uses `CallLog.Calls.CACHED_NAME` directly so no broad `READ_CONTACTS` permission is needed.
 * Never logs, caches to disk, or transmits phone numbers, contact names, or call records.
 */
object CallLogRepository {

    private const val MAX_RAW_ROWS = 250

    fun loadRecentCalls(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Result<List<CallLogItem>> {
        if (!CallScreeningHelper.canReadCallHistoryNow(context)) {
            return Result.success(emptyList())
        }

        return runCatching {
            val raw = mutableListOf<CallLogItem>()
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
            )

            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numberIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durationIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)

                var count = 0
                while (cursor.moveToNext() && count < MAX_RAW_ROWS) {
                    val id = cursor.getLong(idIdx).toString()
                    val rawNumber = cursor.getString(numberIdx)?.trim().orEmpty()
                    val cachedName = cursor.getString(nameIdx)?.trim().orEmpty()
                    val type = cursor.getInt(typeIdx)
                    val dateMs = cursor.getLong(dateIdx)
                    val durationSec = cursor.getLong(durationIdx).coerceAtLeast(0L)

                    val hasName = cachedName.isNotEmpty()
                    val display = when {
                        hasName -> cachedName
                        rawNumber.isNotEmpty() -> rawNumber
                        else -> "Unknown"
                    }

                    raw.add(
                        CallLogItem(
                            id = id,
                            displayName = display,
                            phoneNumber = rawNumber,
                            direction = mapCallType(type),
                            timestampMillis = dateMs,
                            durationSeconds = durationSec,
                            repeatedCount = 1,
                            hasContactName = hasName,
                        )
                    )
                    count++
                }
            }

            collapseRepeatedCalls(raw, nowMillis = nowMillis, timeZone = timeZone)
        }
    }

    internal fun mapCallType(type: Int): CallDirection = when (type) {
        CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
        CallLog.Calls.REJECTED_TYPE -> CallDirection.REJECTED
        CallLog.Calls.BLOCKED_TYPE -> CallDirection.BLOCKED
        CallLog.Calls.VOICEMAIL_TYPE -> CallDirection.VOICEMAIL
        else -> CallDirection.UNKNOWN
    }

    /**
     * Collapses consecutive call rows sharing the same caller key, calendar day bucket,
     * and missed/answered direction into a single row with `repeatedCount`.
     */
    fun collapseRepeatedCalls(
        rawEntries: List<CallLogItem>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<CallLogItem> {
        if (rawEntries.isEmpty()) return emptyList()
        val sorted = rawEntries.sortedByDescending { it.timestampMillis }
        val result = mutableListOf<CallLogItem>()

        for (entry in sorted) {
            val prev = result.lastOrNull()
            val canMerge = prev != null &&
                callerKey(prev) == callerKey(entry) &&
                dayKey(prev.timestampMillis, timeZone) == dayKey(entry.timestampMillis, timeZone) &&
                dateBucket(prev.timestampMillis, nowMillis, timeZone) == dateBucket(entry.timestampMillis, nowMillis, timeZone) &&
                prev.direction.isMissedOrRejected == entry.direction.isMissedOrRejected

            if (canMerge && prev != null) {
                result[result.lastIndex] = prev.copy(
                    repeatedCount = prev.repeatedCount + entry.repeatedCount.coerceAtLeast(1),
                )
            } else {
                result.add(entry)
            }
        }
        return result
    }

    fun filterCalls(entries: List<CallLogItem>, query: String): List<CallLogItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return entries
        val lower = trimmed.lowercase(Locale.getDefault())
        val queryDigits = trimmed.filter(Char::isDigit)

        return entries.filter { item ->
            item.displayName.lowercase(Locale.getDefault()).contains(lower) ||
                item.phoneNumber.lowercase(Locale.getDefault()).contains(lower) ||
                (queryDigits.length >= 2 && item.phoneNumber.filter(Char::isDigit).contains(queryDigits))
        }
    }

    fun groupCallsByDate(
        entries: List<CallLogItem>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<CallLogGroup> {
        if (entries.isEmpty()) return emptyList()
        val sorted = entries.sortedByDescending { it.timestampMillis }
        val buckets = linkedMapOf<CallDateBucket, MutableList<CallLogItem>>()
        for (item in sorted) {
            val bucket = dateBucket(item.timestampMillis, nowMillis, timeZone)
            buckets.getOrPut(bucket) { mutableListOf() }.add(item)
        }
        return listOf(CallDateBucket.TODAY, CallDateBucket.YESTERDAY, CallDateBucket.OLDER)
            .mapNotNull { bucket ->
                val list = buckets[bucket]
                if (list.isNullOrEmpty()) null else CallLogGroup(bucket = bucket, items = list)
            }
    }

    fun dateBucket(
        timestampMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CallDateBucket {
        val nowCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = nowCal.timeInMillis
        val yesterdayStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis

        return when {
            timestampMillis >= todayStart -> CallDateBucket.TODAY
            timestampMillis >= yesterdayStart -> CallDateBucket.YESTERDAY
            else -> CallDateBucket.OLDER
        }
    }

    fun formatCallTimestamp(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val timeFmt = SimpleDateFormat("h:mm a", locale).apply { this.timeZone = timeZone }
        val date = Date(timestampMillis)
        val bucket = dateBucket(timestampMillis, nowMillis, timeZone)
        if (bucket == CallDateBucket.TODAY || bucket == CallDateBucket.YESTERDAY) {
            return timeFmt.format(date)
        }

        val weekAgoStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }.timeInMillis

        return if (timestampMillis >= weekAgoStart) {
            val dayFmt = SimpleDateFormat("EEE", locale).apply { this.timeZone = timeZone }
            "${dayFmt.format(date)} • ${timeFmt.format(date)}"
        } else {
            val dateFmt = SimpleDateFormat("MMM d", locale).apply { this.timeZone = timeZone }
            "${dateFmt.format(date)} • ${timeFmt.format(date)}"
        }
    }

    private fun dayKey(timestampMillis: Long, timeZone: TimeZone): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMillis }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun callerKey(item: CallLogItem): String {
        val digits = item.phoneNumber.filter(Char::isDigit)
        return when {
            digits.length >= 7 -> digits.takeLast(10)
            item.phoneNumber.isNotBlank() -> item.phoneNumber.lowercase(Locale.ROOT)
            else -> item.displayName.lowercase(Locale.ROOT)
        }
    }
}
