package com.mohamed.salih.nileshare.ui

import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.mohamed.salih.nileshare.BuildConfig

@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            FrameLayout(ctx).apply {
                val adView = AdView(ctx)
                adView.adUnitId = BuildConfig.ADMOB_BANNER_ID
                adView.setAdSize(AdSize.BANNER)
                addView(adView)
                try {
                    adView.loadAd(AdRequest.Builder().build())
                } catch (e: Exception) {
                    // ignore
                }
            }
        }
    )
}
