package com.mohamed.salih.nileshare.screenshots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.mohamed.salih.nileshare.core.DeviceInfo
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.ui.HomePreview
import org.junit.Rule
import org.junit.Test

/**
 * Renders the real home screen on the JVM so every pass can be compared with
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
            HomePreview(
                device = DeviceInfo("Pixel 5", "Android 14", "Orange", 82, "Wi-Fi"),
                last = HistoryEntry("send", "صور", 3, 1_766_800_000_000)
            )
        }
    }
}
