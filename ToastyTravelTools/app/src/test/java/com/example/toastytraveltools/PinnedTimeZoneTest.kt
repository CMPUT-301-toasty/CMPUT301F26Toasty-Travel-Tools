package com.example.toastytraveltools

import org.junit.AfterClass
import org.junit.BeforeClass
import java.util.Locale
import java.util.TimeZone

/**
 * Base for tests whose dates depend on the device time zone or locale.
 *
 * Pins America/Edmonton (it has daylight saving and is far from UTC, so UTC/local mix-ups show
 * up) and Locale.US for the whole class. This runs in @BeforeClass, before JUnit creates the
 * test instance, so dates built in property initializers are made in the pinned zone too. An
 * @Before would run after those initializers, using whatever zone the machine has (UTC on CI).
 */
abstract class PinnedTimeZoneTest {
    companion object {
        private var savedZone: TimeZone? = null
        private var savedLocale: Locale? = null

        @JvmStatic
        @BeforeClass
        fun pinZoneAndLocale() {
            savedZone = TimeZone.getDefault()
            savedLocale = Locale.getDefault()
            TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
            Locale.setDefault(Locale.US)
        }

        @JvmStatic
        @AfterClass
        fun restoreZoneAndLocale() {
            savedZone?.let { TimeZone.setDefault(it) }
            savedLocale?.let { Locale.setDefault(it) }
        }
    }
}
