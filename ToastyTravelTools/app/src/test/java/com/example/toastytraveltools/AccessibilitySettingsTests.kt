package com.example.toastytraveltools

import androidx.compose.ui.unit.sp
import com.example.toastytraveltools.model.AccessibilitySettings
import com.example.toastytraveltools.model.ColorBlindMode
import com.example.toastytraveltools.view.lotteryBadgeSymbol
import com.example.toastytraveltools.view.scalePercent
import com.example.toastytraveltools.view.theme.Typography
import com.example.toastytraveltools.view.theme.scaled
import com.example.toastytraveltools.view.theme.toastyColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AccessibilitySettingsTests {

    @Test
    fun defaults_areOffAndOneX() {
        val s = AccessibilitySettings()
        assertEquals(ColorBlindMode.Off, s.colorBlindMode)
        assertEquals(1f, s.fontScale)
        assertEquals(1f, s.buttonScale)
        assertEquals(1f, s.componentScale)
    }

    @Test
    fun clampScale_keepsValuesInRange() {
        assertEquals(AccessibilitySettings.MIN_SCALE, AccessibilitySettings.clampScale(0.1f))
        assertEquals(AccessibilitySettings.MAX_SCALE, AccessibilitySettings.clampScale(9f))
        assertEquals(1f, AccessibilitySettings.clampScale(Float.NaN))
    }

    @Test
    fun clampScale_snapsToNearestStep() {
        assertEquals(1.15f, AccessibilitySettings.clampScale(1.16f))
        assertEquals(1.2f, AccessibilitySettings.clampScale(1.18f))
        assertEquals(1f, AccessibilitySettings.clampScale(1.0000001f))
    }

    @Test
    fun sliderSteps_matchRangeAndStep() {
        // 0.85..1.5 in 0.05 steps is 14 values, so 12 steps between the two ends
        assertEquals(12, AccessibilitySettings.SLIDER_STEPS)
    }

    @Test
    fun normalized_clampsEveryScale() {
        val s = AccessibilitySettings(fontScale = 3f, buttonScale = 0f, componentScale = 1.23f).normalized()
        assertEquals(1.5f, s.fontScale)
        assertEquals(0.85f, s.buttonScale)
        assertEquals(1.25f, s.componentScale)
    }

    @Test
    fun colorBlindMode_fromName_fallsBackToOff() {
        assertEquals(ColorBlindMode.RedGreen, ColorBlindMode.fromName("RedGreen"))
        assertEquals(ColorBlindMode.Off, ColorBlindMode.fromName("Purple"))
        assertEquals(ColorBlindMode.Off, ColorBlindMode.fromName(null))
    }

    @Test
    fun typographyScaled_multipliesSizeAndLineHeight() {
        val scaled = Typography.scaled(1.2f)
        assertEquals(18f, scaled.bodyLarge.fontSize.value, 0.01f)
        assertEquals(24f, scaled.bodyLarge.lineHeight.value, 0.01f)
        assertEquals(Typography.bodyLarge.fontFamily, scaled.bodyLarge.fontFamily)
        assertEquals(15.sp, Typography.bodyLarge.fontSize)
    }

    @Test
    fun typographyScaled_atOne_isUnchanged() {
        assertSame(Typography, Typography.scaled(1f))
    }

    @Test
    fun redGreenScheme_replacesPrimarySecondaryAndError() {
        for (dark in listOf(false, true)) {
            val off = toastyColorScheme(dark, ColorBlindMode.Off)
            val rg = toastyColorScheme(dark, ColorBlindMode.RedGreen)
            assertNotEquals(off.primary, rg.primary)
            assertNotEquals(off.secondary, rg.secondary)
            assertNotEquals(off.error, rg.error)
            assertEquals(off.background, rg.background)
        }
    }

    @Test
    fun blueYellowScheme_replacesSecondaryOnly() {
        for (dark in listOf(false, true)) {
            val off = toastyColorScheme(dark, ColorBlindMode.Off)
            val by = toastyColorScheme(dark, ColorBlindMode.BlueYellow)
            assertNotEquals(off.secondary, by.secondary)
            assertEquals(off.primary, by.primary)
            assertEquals(off.error, by.error)
        }
    }

    @Test
    fun scalePercent_formatsAsWholePercent() {
        assertEquals("100%", scalePercent(1f))
        assertEquals("85%", scalePercent(0.85f))
        assertEquals("150%", scalePercent(1.5f))
    }

    @Test
    fun lotteryBadgeSymbol_differsPerState() {
        val symbols = listOf("Registration open", "Scheduled", "Draw complete").map(::lotteryBadgeSymbol)
        assertEquals(3, symbols.toSet().size)
    }
}
