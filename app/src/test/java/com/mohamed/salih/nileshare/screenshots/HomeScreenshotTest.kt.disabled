package com.mohamed.salih.nileshare.screenshots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.mohamed.salih.nileshare.ui.HomeContent
import org.junit.Rule
import org.junit.Test

/**
 * Renders the real home layout on the JVM so every pass can be compared with
 * his mockup without touching a phone.
 */
class HomeScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2340),
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    @Test
    fun home() {
        paparazzi.snapshot {
            HomeContent(onOpen = { }, onMenu = { }, onBell = { })
        }
    }
}
