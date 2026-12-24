package com.example.sms

import android.Manifest
import android.app.Service
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.provider.Telephony
import android.telephony.SmsManager
import android.text.format.DateFormat
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.DeliveryState
import com.example.model.MessageCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date

private const val TAG = "DefaultSmsHelper"

sealed interface RealSmsReadResult {
    data class Success(val conversations: List<Conversation>) : RealSmsReadResult
    data object NotAuthorized : RealSmsReadResult
    data class Failure(val errorMessage: String) : RealSmsReadResult
}

object DefaultSmsHelper {

    fun isDefaultSmsApp(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
            } else {
                Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query default SMS role status")
            false
        }
    }

    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasSendSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun createRoleRequestIntent(context: Context): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
                } else {
                    null
                }
            } else {
                Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                    putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to create default SMS role intent")
            null
        }
    }

    /**
     * Reads REAL device SMS messages on Dispatchers.IO ONLY when this app holds
     * ROLE_SMS and READ_SMS permission. Never logs, uploads, or transmits message contents.
     * Never deletes or alters messages during loading.
     */
    suspend fun readLocalConversations(
        context: Context,
        categoryOverrides: Map<String, MessageCategory> = emptyMap(),
        archivedThreadIds: Set<String> = emptySet(),
        starredThreadIds: Set<String> = emptySet(),
        starredMessageIds: Set<String> = emptySet(),
        pinnedThreadIds: Set<String> = emptySet(),
    ): RealSmsReadResult =
        withContext(Dispatchers.IO) {
            if (!isDefaultSmsApp(context) || !hasReadSmsPermission(context)) {
                return@withContext RealSmsReadResult.NotAuthorized
            }

            val grouped = linkedMapOf<String, MutableList<RawSms>>()
            try {
                val projection = arrayOf(
                    Telephony.Sms._ID,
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
                    "${Telephony.Sms.DATE} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                    val threadIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                    val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                    val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

                    var count = 0
                    while (cursor.moveToNext() && count < 500) {
                        count++
                        val threadKey = cursor.getString(threadIdx)
                            ?: cursor.getString(addrIdx)
                            ?: continue
                        val sms = RawSms(
                            id = cursor.getLong(idIdx).toString(),
                            threadId = threadKey,
                            address = cursor.getString(addrIdx).orEmpty().ifBlank { "Unknown" },
                            body = cursor.getString(bodyIdx).orEmpty(),
                            dateMs = cursor.getLong(dateIdx),
                            isOutgoing = cursor.getInt(typeIdx) == Telephony.Sms.MESSAGE_TYPE_SENT ||
                                cursor.getInt(typeIdx) == Telephony.Sms.MESSAGE_TYPE_OUTBOX,
                            isUnread = cursor.getInt(readIdx) == 0,
                        )
                        grouped.getOrPut(threadKey) { mutableListOf() }.add(sms)
                    }
                } ?: return@withContext RealSmsReadResult.Failure(
                    "Unable to query device SMS inbox (null cursor)."
                )

                val conversations = grouped.entries.mapIndexed { index, (threadKey, items) ->
                    val latest = items.first()
                    val sortedChrono = items.sortedBy { it.dateMs }
                    val classification = SmsClassifier.classify(
                        address = latest.address,
                        body = latest.body,
                        isOutgoing = latest.isOutgoing,
                    )
                    val manualCategory = categoryOverrides[threadKey]?.takeIf { it != MessageCategory.ALL }
                    val effectiveCategory = manualCategory ?: classification.category
                    val otpCode = if (effectiveCategory == MessageCategory.OTPS) {
                        classification.otpCode ?: SmsClassifier.extractOtpCode(latest.body)
                    } else {
                        null
                    }
                    Conversation(
                        id = "sms_$threadKey",
                        threadId = threadKey,
                        senderName = latest.address,
                        phoneNumber = latest.address.takeIf { it != "Unknown" },
                        category = effectiveCategory,
                        preview = latest.body,
                        timestampLabel = formatShortDate(latest.dateMs),
                        avatarColorIndex = index % 5,
                        messages = sortedChrono.map { sms ->
                            val msgUiId = "sms_msg_${sms.id}"
                            ChatMessage(
                                id = msgUiId,
                                body = sms.body,
                                timestampLabel = formatFullDate(sms.dateMs),
                                timestampMs = sms.dateMs,
                                isOutgoing = sms.isOutgoing,
                                deliveryState = if (sms.isOutgoing) {
                                    DeliveryState.SENT_SMS_SUBMITTED
                                } else {
                                    DeliveryState.RECEIVED
                                },
                                isStarred = msgUiId in starredMessageIds,
                            )
                        },
                        otpCode = otpCode,
                        unreadCount = items.count { it.isUnread && !it.isOutgoing },
                        autoCategory = classification.category,
                        isManualCategory = manualCategory != null,
                        isArchived = threadKey in archivedThreadIds,
                        isStarred = threadKey in starredThreadIds,
                        isPinned = threadKey in pinnedThreadIds,
                    )
                }.sortedByDescending { it.isPinned }
                RealSmsReadResult.Success(conversations)
            } catch (e: SecurityException) {
                Log.w(TAG, "SMS read denied (${e.javaClass.simpleName})")
                RealSmsReadResult.NotAuthorized
            } catch (e: Exception) {
                Log.w(TAG, "Local SMS query failed (${e.javaClass.simpleName})")
                RealSmsReadResult.Failure(
                    e.localizedMessage ?: "Failed to load SMS conversations from device."
                )
            }
        }

    /**
     * Submits a real SMS ONLY when this app is the default SMS handler and SEND_SMS is granted.
     * Also records the outgoing message in Telephony.Sms.Sent so real threads stay in sync.
     */
    suspend fun sendRealSms(context: Context, recipient: String, body: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isDefaultSmsApp(context) || !hasSendSmsPermission(context)) {
                return@withContext Result.failure(
                    IllegalStateException("App is not the default SMS handler or SEND_SMS permission is missing.")
                )
            }
            try {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                val parts = smsManager.divideMessage(body)
                if (parts.size > 1) {
                    smsManager.sendMultipartTextMessage(recipient, null, parts, null, null)
                } else {
                    smsManager.sendTextMessage(recipient, null, body, null, null)
                }
                // Record sent SMS in platform database when holding ROLE_SMS.
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, recipient)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                }
                try {
                    context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
                } catch (_: Exception) {
                    // Sending itself succeeded; avoid logging message body.
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.w(TAG, "SMS submission failed (${e.javaClass.simpleName})")
                Result.failure(e)
            }
        }

    /**
     * Deletes a real SMS thread ONLY after explicit user confirmation inside the UI.
     */
    suspend fun deleteThread(context: Context, threadId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isDefaultSmsApp(context) || !hasReadSmsPermission(context)) {
                return@withContext Result.failure(
                    IllegalStateException("Default SMS role required to delete device messages.")
                )
            }
            try {
                val rows = context.contentResolver.delete(
                    Telephony.Sms.CONTENT_URI,
                    "${Telephony.Sms.THREAD_ID} = ?",
                    arrayOf(threadId),
                )
                if (rows >= 0) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Unable to delete conversation."))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Thread deletion failed (${e.javaClass.simpleName})")
                Result.failure(e)
            }
        }

    /**
     * Marks all real unread SMS messages as read ONLY after explicit user confirmation.
     * Does not modify message content, sender, or timestamps.
     */
    suspend fun markAllAsRead(context: Context): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!isDefaultSmsApp(context) || !hasReadSmsPermission(context)) {
                return@withContext Result.failure(
                    IllegalStateException("Default SMS role required to update message read status.")
                )
            }
            try {
                val values = ContentValues().apply {
                    put(Telephony.Sms.READ, 1)
                }
                val updated = context.contentResolver.update(
                    Telephony.Sms.CONTENT_URI,
                    values,
                    "${Telephony.Sms.READ} = 0",
                    null,
                )
                Result.success(updated.coerceAtLeast(0))
            } catch (e: Exception) {
                Log.w(TAG, "Mark all read failed (${e.javaClass.simpleName})")
                Result.failure(e)
            }
        }

    /**
     * Marks only the specified real SMS threads as read.
     * Requires ROLE_SMS and READ_SMS; never modifies message content, sender, or timestamps.
     */
    suspend fun markThreadsAsRead(context: Context, threadIds: Collection<String>): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!isDefaultSmsApp(context) || !hasReadSmsPermission(context)) {
                return@withContext Result.failure(
                    IllegalStateException("Default SMS role required to update message read status.")
                )
            }
            val validIds = threadIds.filter { it.isNotBlank() && !it.startsWith("new_") }.distinct()
            if (validIds.isEmpty()) return@withContext Result.success(0)
            try {
                val values = ContentValues().apply {
                    put(Telephony.Sms.READ, 1)
                }
                var totalUpdated = 0
                validIds.forEach { threadId ->
                    val updated = context.contentResolver.update(
                        Telephony.Sms.CONTENT_URI,
                        values,
                        "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                        arrayOf(threadId),
                    )
                    totalUpdated += updated.coerceAtLeast(0)
                }
                Result.success(totalUpdated)
            } catch (e: Exception) {
                Log.w(TAG, "Mark threads read failed (${e.javaClass.simpleName})")
                Result.failure(e)
            }
        }

    private fun formatShortDate(timestampMs: Long): String {
        val now = java.util.Calendar.getInstance()
        val msg = java.util.Calendar.getInstance().apply { timeInMillis = timestampMs }
        val sameYear = now.get(java.util.Calendar.YEAR) == msg.get(java.util.Calendar.YEAR)
        val sameDay = sameYear && now.get(java.util.Calendar.DAY_OF_YEAR) == msg.get(java.util.Calendar.DAY_OF_YEAR)
        val diffDays = ((now.timeInMillis - timestampMs) / (24L * 60L * 60L * 1000L))
        return when {
            sameDay -> DateFormat.format("hh:mm a", Date(timestampMs)).toString()
            diffDays in 0..5 -> DateFormat.format("EEE", Date(timestampMs)).toString()
            sameYear -> DateFormat.format("MMM d", Date(timestampMs)).toString()
            else -> DateFormat.format("MMM d, yyyy", Date(timestampMs)).toString()
        }
    }

    private fun formatFullDate(timestampMs: Long): String {
        return DateFormat.format("dd MMM, hh:mm a", Date(timestampMs)).toString()
    }

    private data class RawSms(
        val id: String,
        val threadId: String,
        val address: String,
        val body: String,
        val dateMs: Long,
        val isOutgoing: Boolean,
        val isUnread: Boolean,
    )
}

/**
 * Required for Android ROLE_SMS eligibility.
 * Ignores all broadcasts whenever the app is not the default SMS handler.
 * Never logs or transmits SMS contents.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        if (!DefaultSmsHelper.isDefaultSmsApp(context)) return
        // When default, store incoming SMS locally into Telephony.Sms.Inbox without logging content.
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return
        val sender = messages.firstOrNull()?.displayOriginatingAddress ?: return
        val fullBody = messages.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, sender)
                put(Telephony.Sms.BODY, fullBody)
                put(Telephony.Sms.DATE, System.currentTimeMillis())
                put(Telephony.Sms.READ, 0)
            }
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        } catch (_: Exception) {
            // Never log SMS contents.
        }
    }
}

/**
 * Required for Android ROLE_SMS eligibility. MMS delivery/parsing is not implemented in this build.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!DefaultSmsHelper.isDefaultSmsApp(context)) return
        // MMS delivery/parsing is intentionally not implemented in this build.
    }
}

/**
 * Required for Android ROLE_SMS eligibility.
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
