package com.mohamed.salih.nileshare

import android.app.Application
import com.google.android.gms.ads.MobileAds

class NileShareApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            MobileAds.initialize(this) {}
        } catch (e: Exception) {
            // ads are optional; the app must still run
        }
    }
}
