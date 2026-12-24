package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.R

/**
 * Safely opens the publicly hosted HTTPS Privacy Policy URL when configured.
 * Never fabricates or navigates to a placeholder domain.
 */
fun openPrivacyPolicy(
    context: Context,
    onMessage: (String) -> Unit,
) {
    val configuredUrl = context.getString(R.string.privacy_policy_url).trim()
    if (configuredUrl.isEmpty() || !configuredUrl.startsWith("https://", ignoreCase = true)) {
        onMessage(context.getString(R.string.privacy_policy_url_missing))
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(configuredUrl))
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onMessage(context.getString(R.string.privacy_policy_url_unavailable))
    }
}
