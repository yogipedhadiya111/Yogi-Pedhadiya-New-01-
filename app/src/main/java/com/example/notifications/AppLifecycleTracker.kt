package com.example.notifications

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tracks whether an app activity is currently visible in the foreground.
 * Used to skip optional engagement notifications while the user is actively using MessaFlow.
 */
object AppLifecycleTracker {
    private val foreground = AtomicBoolean(false)

    val isInForeground: Boolean
        get() = foreground.get()

    fun setForeground(inForeground: Boolean) {
        foreground.set(inForeground)
    }
}
