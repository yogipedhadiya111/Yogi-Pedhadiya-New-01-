package com.example

import com.example.data.PreferencesStore
import com.example.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeDefaultTest {

    @Test
    fun freshInstall_defaultsToDayModeLight() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("messages_app_prefs", 0).edit().clear().commit()
        val store = PreferencesStore(context)
        assertEquals(ThemeMode.LIGHT, store.load().themeMode)
    }

    @Test
    fun existingUserPreference_isPreservedOnLoad() {
        val context = RuntimeEnvironment.getApplication()
        val store = PreferencesStore(context)

        val dark = store.load().copy(themeMode = ThemeMode.DARK)
        store.save(dark)
        assertEquals(ThemeMode.DARK, store.load().themeMode)

        val system = store.load().copy(themeMode = ThemeMode.SYSTEM)
        store.save(system)
        assertEquals(ThemeMode.SYSTEM, store.load().themeMode)
    }
}
