package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.view.bookingWindowCovers
import com.example.toastytraveltools.view.campsiteMatchesQuery
import com.example.toastytraveltools.view.matchesCampsiteFilters
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/** The Explore screen's text search and filter predicates. */
class SearchFilterTests {

    private lateinit var savedZone: TimeZone

    @Before
    fun pinZone() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
    }

    @After
    fun restoreZone() = TimeZone.setDefault(savedZone)

    private val pine = Campsite(
        name = "Pine Ridge",
        description = "Lakeside fire pits",
        location = "Jasper",
        tags = listOf("WiFi", "pets")
    )

    @Test
    fun query_matchesAnyTextFieldIgnoringCase() {
        val cases = listOf(
            "pine" to true,       // name
            "FIRE" to true,       // description
            "jas" to true,        // location
            "wifi" to true,       // a tag
            "" to true,           // blank matches everything
            "banff" to false
        )
        for ((query, expected) in cases) {
            assertEquals("case=$query", expected, campsiteMatchesQuery(pine, query))
        }
    }

    private fun filters(location: String = "", guests: Int = 1, tags: String = "", limit: Long = 4) =
        matchesCampsiteFilters("Jasper National Park", limit, listOf("WiFi", "pet friendly"), location, guests, tags)

    @Test
    fun filters_locationAndGuests() {
        val cases = listOf(
            filters() to true,
            filters(location = "jasper") to true,
            filters(location = "Banff") to false,
            filters(guests = 4) to true,   // exactly the limit
            filters(guests = 5) to false   // one over
        )
        cases.forEachIndexed { i, (actual, expected) -> assertEquals("case=$i", expected, actual) }
    }

    @Test
    fun filters_anyOneTagIsEnough() {
        val cases = listOf(
            "" to true,
            " , ," to true,              // only blank entries: no tag filter
            "pet" to true,               // part of a tag
            "hot tub, wifi" to true,     // one of two matches
            "hot tub, sauna" to false
        )
        for ((tags, expected) in cases) {
            assertEquals("case='$tags'", expected, filters(tags = tags))
        }
    }

    @Test
    fun filters_everyConditionMustHold() {
        assertFalse(filters(location = "Jasper", guests = 9, tags = "wifi"))
    }

    private fun day(y: Int, m: Int, d: Int, h: Int = 0) =
        Date(Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0) }.timeInMillis)

    @Test
    fun bookingWindow_coversDaysInclusively() {
        val start = day(2027, 3, 1, 15)
        val end = day(2027, 3, 10, 9)
        val cases = listOf(
            "2027-02-28" to false,
            "2027-03-01" to true,  // first day, even though the window starts mid-afternoon
            "2027-03-05" to true,
            "2027-03-10" to true,  // last day
            "2027-03-11" to false
        )
        for ((date, expected) in cases) {
            assertEquals("case=$date", expected, bookingWindowCovers(start, end, date))
        }
    }

    @Test
    fun bookingWindow_missingEnd_coversNothing() {
        assertFalse(bookingWindowCovers(day(2027, 3, 1), null, "2027-03-05"))
        assertFalse(bookingWindowCovers(null, day(2027, 3, 10), "2027-03-05"))
    }
}
