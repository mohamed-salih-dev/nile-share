package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The address rule, given fake interfaces. No phone involved. */
class HotspotAddressTest {

    @Test
    fun neverPicksTheCarrierAddress() {
        val rows = listOf(
            "rmnet_data0" to "10.220.178.225",
            "wlan0" to "192.168.1.44"
        )
        // Cellular is the default route here, so it is excluded twice over.
        assertEquals("192.168.1.44", Hotspot.pickHostAddress(rows, "rmnet_data0"))
    }

    @Test
    fun picksTheHotspotInterfaceOverTheWifiOne() {
        val rows = listOf(
            "wlan0" to "192.168.1.44",
            "ap0" to "192.168.43.1"
        )
        assertEquals("192.168.43.1", Hotspot.pickHostAddress(rows, "rmnet_data0"))
    }

    @Test
    fun excludesTheInterfaceCarryingTheDefaultRoute() {
        val rows = listOf(
            "wlan0" to "192.168.1.44",
            "swlan0" to "192.168.232.1"
        )
        // On a router network the default route is wlan0; the hotspot is swlan0.
        assertEquals("192.168.232.1", Hotspot.pickHostAddress(rows, "wlan0"))
    }

    @Test
    fun returnsNullRatherThanACarrierAddress() {
        val rows = listOf(
            "rmnet_data0" to "10.220.178.225",
            "clat4" to "192.0.0.4"
        )
        assertNull(Hotspot.pickHostAddress(rows, "rmnet_data0"))
    }

    @Test
    fun noAddressWhenThereIsNoInterface() {
        assertNull(Hotspot.pickHostAddress(emptyList(), null))
    }

    @Test
    fun hotspotInterfaceWithoutAnAddressYetIsNotUsedAsAnIp() {
        val rows = listOf("ap0" to "", "wlan0" to "192.168.1.44")
        assertEquals("192.168.1.44", Hotspot.pickHostAddress(rows, "rmnet_data0"))
    }
}
