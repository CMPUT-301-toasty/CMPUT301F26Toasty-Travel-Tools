package com.example.toastytraveltools.controller

import android.content.Context
import android.content.SharedPreferences
import com.example.toastytraveltools.model.AccessibilitySettings
import com.example.toastytraveltools.model.ColorBlindMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores [AccessibilitySettings] on this device in SharedPreferences and publishes them as a
 * [StateFlow], so the theme re-renders the whole app as soon as a setting changes.
 */
class AccessibilityPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())

    /** The current settings, always normalized (scales clamped and snapped). */
    val settings: StateFlow<AccessibilitySettings> = _settings.asStateFlow()

    /** Applies [transform] to the current settings, then saves and publishes the result. */
    fun update(transform: (AccessibilitySettings) -> AccessibilitySettings) {
        val next = transform(_settings.value).normalized()
        write(next)
        _settings.value = next
    }

    /** Puts every setting back to its default. */
    fun reset() = update { AccessibilitySettings() }

    private fun read(): AccessibilitySettings = AccessibilitySettings(
        colorBlindMode = ColorBlindMode.fromName(prefs.getString(KEY_COLOR_BLIND, null)),
        fontScale = prefs.getFloat(KEY_FONT, 1f),
        buttonScale = prefs.getFloat(KEY_BUTTON, 1f),
        componentScale = prefs.getFloat(KEY_COMPONENT, 1f),
    ).normalized()

    private fun write(s: AccessibilitySettings) {
        prefs.edit()
            .putString(KEY_COLOR_BLIND, s.colorBlindMode.name)
            .putFloat(KEY_FONT, s.fontScale)
            .putFloat(KEY_BUTTON, s.buttonScale)
            .putFloat(KEY_COMPONENT, s.componentScale)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "accessibility"
        const val KEY_COLOR_BLIND = "color_blind_mode"
        const val KEY_FONT = "font_scale"
        const val KEY_BUTTON = "button_scale"
        const val KEY_COMPONENT = "component_scale"
    }
}
