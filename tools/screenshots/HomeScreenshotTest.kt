package com.mohamed.salih.nileshare.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.mohamed.salih.nileshare.ui.Backdrop
import com.mohamed.salih.nileshare.ui.GlassCard
import org.junit.Rule
import org.junit.Test

/**
 * Renders the app's own composables on the JVM so every pass can be looked at
 * without touching a phone. The home screen needs a stored-preference store the
 * JVM renderer does not provide, so this renders the shell it sits in.
 */
class HomeScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2340),
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    @Test
    fun shell() {
        paparazzi.snapshot {
            Backdrop {
                Column(Modifier.fillMaxSize().padding(24.dp)) {
                    GlassCard {
                        Text("زاهري شير")
                    }
                }
            }
        }
    }
}
