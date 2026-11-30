package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.isCampsiteOwner
import com.example.toastytraveltools.view.ownedCampsites
import com.example.toastytraveltools.view.reservationsForCampsite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnershipTests {

    @Test
    fun isCampsiteOwner_onlyTheSameNonBlankDevice() {
        val cases = listOf(
            ("device-a" to "device-a") to true,
            ("device-a" to "device-b") to false,
            ("device-a" to "DEVICE-A") to false,  // ids are case-sensitive
            // legacy campsites have no ownerId; a missing device id must not claim them
            ("" to "") to false,
            ("  " to "  ") to false,
            ("" to "device-a") to false,
            ("device-a" to "") to false
        )
        for ((ids, expected) in cases) {
            assertEquals("case=$ids", expected, isCampsiteOwner(ownerId = ids.first, deviceId = ids.second))
        }
    }

    @Test
    fun ownedCampsites_keepsOnlyThisDevicesCampsites() {
        val sites = listOf(
            Campsite(id = "1", name = "Mine", ownerId = "me"),
            Campsite(id = "2", name = "Theirs", ownerId = "them"),
            Campsite(id = "3", name = "Legacy", ownerId = ""),
            Campsite(id = "4", name = "Also mine", ownerId = "me")
        )
        assertEquals(listOf("1", "4"), ownedCampsites(sites, "me").map { it.id })
        assertTrue(ownedCampsites(sites, "").isEmpty())
    }

    @Test
    fun reservationsForCampsite_filtersByName_orKeepsAll() {
        val reservations = listOf(
            Reservation(id = "r1", campsiteName = "Lakeview"),
            Reservation(id = "r2", campsiteName = "Pine Ridge"),
            Reservation(id = "r3", campsiteName = "Lakeview")
        )
        assertEquals(listOf("r1", "r3"), reservationsForCampsite(reservations, "Lakeview").map { it.id })
        assertEquals(3, reservationsForCampsite(reservations, null).size)
        assertTrue(reservationsForCampsite(reservations, "Unknown").isEmpty())
    }
}
