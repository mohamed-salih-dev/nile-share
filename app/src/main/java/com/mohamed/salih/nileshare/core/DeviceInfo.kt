package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.telephony.TelephonyManager

data class DeviceInfo(
    val model: String,
    val android: String,
    val carrier: String?,
    val battery: Int?,
    val netKind: String
)

object DeviceReader {

    fun read(ctx: Context): DeviceInfo {
        return DeviceInfo(
            model = Build.MODEL ?: "Android",
            android = "Android " + (Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString()),
            carrier = carrier(ctx),
            battery = battery(ctx),
            netKind = network(ctx)
        )
    }

    private fun carrier(ctx: Context): String? = try {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val name = tm?.networkOperatorName
        if (name.isNullOrBlank()) null else name
    } catch (e: Exception) {
        null
    }

    private fun battery(ctx: Context): Int? = try {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (level in 0..100) level else null
    } catch (e: Exception) {
        null
    }

    private fun network(ctx: Context): String = try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        when {
            caps == null -> "offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "data"
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "online"
            else -> "offline"
        }
    } catch (e: Exception) {
        "offline"
    }
}
