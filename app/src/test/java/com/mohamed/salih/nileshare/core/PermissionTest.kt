package com.mohamed.salih.nileshare.core

import android.Manifest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Joining a hotspot uses WifiNetworkSpecifier, which needs fine location on
 * every API level. Asking only for NEARBY_WIFI_DEVICES on 13+ is what made the
 * join fail on modern phones.
 */
class PermissionTest {

    @Test
    fun android13AndLaterAskForLocationAsWell() {
        for (sdk in listOf(33, 34, 35, 36)) {
            val asked = WifiDirect.permissionsFor(sdk)
            assertTrue("sdk $sdk must ask for nearby devices", Manifest.permission.NEARBY_WIFI_DEVICES in asked)
            assertTrue("sdk $sdk must ask for fine location", Manifest.permission.ACCESS_FINE_LOCATION in asked)
            assertTrue("sdk $sdk must ask for coarse location", Manifest.permission.ACCESS_COARSE_LOCATION in asked)
        }
    }

    @Test
    fun olderAndroidAsksForLocationOnly() {
        for (sdk in listOf(26, 30, 32)) {
            val asked = WifiDirect.permissionsFor(sdk)
            assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in asked)
            assertTrue(Manifest.permission.ACCESS_COARSE_LOCATION in asked)
            assertFalse("sdk $sdk has no nearby-devices permission", Manifest.permission.NEARBY_WIFI_DEVICES in asked)
        }
    }
}
