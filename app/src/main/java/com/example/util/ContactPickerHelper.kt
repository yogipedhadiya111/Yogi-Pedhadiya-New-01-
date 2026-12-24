package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings

/**
 * Creates a system phone-number picker intent.
 * Uses Android's built-in temporary URI grant so no broad READ_CONTACTS permission is needed.
 */
fun createPhoneContactPickerIntent(): Intent =
    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI).apply {
        type = ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE
    }

/**
 * Reads the single user-selected phone number from a picker result URI.
 * Never scans or uploads the user's contacts directory.
 */
fun readPickedPhoneNumber(context: Context, uri: Uri?): String? {
    if (uri == null) return null
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (idx >= 0) cursor.getString(idx)?.trim()?.takeIf { it.isNotEmpty() } else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Opens this app's Android system Settings page so the user can review or re-enable permissions.
 */
fun openAppDetailsSettings(context: Context): Boolean {
    return try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
