package com.example.toastytraveltools.model

import kotlin.math.roundToInt

/**
 * Which colour-safe palette the app uses.
 *
 * - [Off]: the normal Toasty palette.
 * - [RedGreen]: for protanopia/deuteranopia; swaps the green primary and red error for blue and orange.
 * - [BlueYellow]: for tritanopia; swaps the clay/sand secondary for a magenta family.
 */
enum class ColorBlindMode { Off, RedGreen, BlueYellow;

    companion object {
        /** Parses a stored [name], falling back to [Off] for null or unknown values. */
        fun fromName(name: String?): ColorBlindMode = entries.firstOrNull { it.name == name } ?: Off
    }
}

/**
 * The user's accessibility settings, stored on the device.
 *
 * @param colorBlindMode the colour palette to use
 * @param fontScale multiplier on every text style
 * @param buttonScale multiplier on button height and padding
 * @param componentScale multiplier on icons, tabs, nav rows, switches, thumbnails and touch targets
 */
data class AccessibilitySettings(
    val colorBlindMode: ColorBlindMode = ColorBlindMode.Off,
    val fontScale: Float = 1f,
    val buttonScale: Float = 1f,
    val componentScale: Float = 1f,
) {
    companion object {
        const val MIN_SCALE = 0.85f
        const val MAX_SCALE = 1.5f
        const val STEP = 0.05f

        /** Number of slider steps between [MIN_SCALE] and [MAX_SCALE], not counting the ends. */
        val SLIDER_STEPS: Int = ((MAX_SCALE - MIN_SCALE) / STEP).roundToInt() - 1

        /**
         * Keeps [value] in [MIN_SCALE]..[MAX_SCALE] and snaps it to the nearest [STEP].
         * NaN becomes 1.
         */
        fun clampScale(value: Float): Float {
            if (value.isNaN()) return 1f
            val clamped = value.coerceIn(MIN_SCALE, MAX_SCALE)
            val snapped = MIN_SCALE + ((clamped - MIN_SCALE) / STEP).roundToInt() * STEP
            // round off float noise, e.g. 1.0000001 -> 1.0
            return ((snapped * 100).roundToInt() / 100f).coerceIn(MIN_SCALE, MAX_SCALE)
        }
    }

    /** A copy with every scale clamped and snapped by [clampScale]. */
    fun normalized(): AccessibilitySettings = copy(
        fontScale = clampScale(fontScale),
        buttonScale = clampScale(buttonScale),
        componentScale = clampScale(componentScale),
    )
}
