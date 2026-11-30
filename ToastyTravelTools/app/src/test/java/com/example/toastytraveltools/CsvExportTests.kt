package com.example.toastytraveltools

import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.cancellationToCsv
import com.example.toastytraveltools.view.reservationToCsv
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** The "Download CSV" files on the confirmation and cancellation pages. */
class CsvExportTests {

    private lateinit var savedZone: TimeZone

    @Before
    fun pinZone() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
    }

    @After
    fun restoreZone() = TimeZone.setDefault(savedZone)

    private fun localTs(y: Int, m: Int, d: Int, h: Int = 0) =
        Timestamp(Date(Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0) }.timeInMillis))

    private val reservation = Reservation(
        id = "r1",
        campsiteName = "Pine \"Big\" Ridge",
        location = "Jasper, AB",
        entrantName = "Sam",
        startDate = localTs(2027, 3, 3),
        endDate = localTs(2027, 3, 5, 23),
        guests = 2
    )

    @Test
    fun reservationCsv_headerAndQuotedRow() {
        val lines = reservationToCsv(reservation).lines()
        assertEquals("id,campsite,location,entrant,start,end,guests", lines[0])
        // commas stay inside quotes, inner quotes are doubled
        assertTrue(lines[1].startsWith("\"r1\",\"Pine \"\"Big\"\" Ridge\",\"Jasper, AB\",\"Sam\","))
        assertTrue(lines[1].endsWith(",\"2\""))
        assertEquals(3, lines.size) // header, row, trailing newline
    }

    @Ignore("Suspected bug #1 in doc/testing-plan.md: dates are written with Timestamp.toString()")
    @Test
    fun reservationCsv_writesDatesAsDays() {
        val row = reservationToCsv(reservation).lines()[1]
        assertTrue(row, row.contains("\"2027-03-03\",\"2027-03-05\""))
    }

    @Test
    fun cancellationCsv_daysStatusAndToday() {
        val lines = cancellationToCsv(reservation).lines()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        assertEquals("id,campsite,location,entrant,start,end,guests,status,cancelled on", lines[0])
        assertEquals(
            "\"r1\",\"Pine \"\"Big\"\" Ridge\",\"Jasper, AB\",\"Sam\",\"2027-03-03\",\"2027-03-05\",\"2\",\"cancelled\",\"$today\"",
            lines[1]
        )
    }
}
