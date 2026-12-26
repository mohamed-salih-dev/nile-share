package com.mohamed.salih.nileshare.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat

data class Peer(val name: String, val address: String, val status: Int) {
    val statusLabel: String
        get() = when (status) {
            WifiP2pDevice.AVAILABLE -> "متاح"
            WifiP2pDevice.INVITED -> "اتبعته دعوة"
            WifiP2pDevice.CONNECTED -> "متصل"
            WifiP2pDevice.FAILED -> "فشل"
            WifiP2pDevice.UNAVAILABLE -> "غير متاح"
            else -> "—"
        }
}

/**
 * Wi-Fi Direct (peer to peer) transport. Works with no internet and no router:
 * one device becomes the group owner and the other joins its group, then they
 * talk over a plain TCP socket on the group's local network.
 */
class WifiDirect(private val ctx: Context) {

    private val manager: WifiP2pManager? =
        ctx.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null

    var onPeers: ((List<Peer>) -> Unit)? = null
    var onConnection: ((WifiP2pInfo?) -> Unit)? = null
    var onThisDevice: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onState: ((Boolean) -> Unit)? = null

    /**
     * Framework noise (INTERNAL_ERROR, BUSY, UNSUPPORTED). The user cannot act
     * on any of it, so it never reaches the screen.
     */
    var onDiagnostic: ((String) -> Unit)? = null

    companion object {
        const val PORT = 8988

        /**
         * What the transfer actually needs, by API level. On 13 and later the
         * nearby-devices permission covers the hotspot and the scan, but joining
         * a network through WifiNetworkSpecifier still needs fine location, so
         * both are asked for together — at the moment the flow needs them.
         */
        fun permissionsFor(sdk: Int): List<String> = if (sdk >= 33) {
            listOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            // Coarse is declared alongside fine: the Wi-Fi APIs on Android 11
            // check the pair, and a grant of fine alone does not always cover it.
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }

        fun permissions(): Array<String> = permissionsFor(Build.VERSION.SDK_INT).toTypedArray()

        fun missing(ctx: Context): List<String> =
            permissions().filter {
                ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
            }

        /**
         * Android only reports Wi-Fi Direct peers while system location is on,
         * even when the permission is granted. Without this the scan "succeeds"
         * and simply never lists anything, which looks like a broken app.
         */
        fun locationOn(ctx: Context): Boolean = try {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
            if (Build.VERSION.SDK_INT >= 28) {
                lm?.isLocationEnabled ?: true
            } else {
                android.provider.Settings.Secure.getInt(
                    ctx.contentResolver,
                    android.provider.Settings.Secure.LOCATION_MODE,
                    android.provider.Settings.Secure.LOCATION_MODE_OFF
                ) != android.provider.Settings.Secure.LOCATION_MODE_OFF
            }
        } catch (e: Exception) {
            true
        }

        fun wifiOn(ctx: Context): Boolean = try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            wm?.isWifiEnabled ?: true
        } catch (e: Exception) {
            true
        }
    }

    fun available(): Boolean = manager != null

    @SuppressLint("MissingPermission")
    fun start() {
        val m = manager ?: run {
            onError?.invoke("الجهاز مش بيدعم Wi-Fi Direct")
            return
        }
        if (channel == null) {
            channel = m.initialize(ctx, Looper.getMainLooper()) {
                onError?.invoke("مش قادر أبدأ Wi-Fi Direct")
            }
        }
        if (receiver == null) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                        WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                            val enabled = intent.getIntExtra(
                                WifiP2pManager.EXTRA_WIFI_STATE,
                                WifiP2pManager.WIFI_P2P_STATE_DISABLED
                            ) == WifiP2pManager.WIFI_P2P_STATE_ENABLED
                            onState?.invoke(enabled)
                            if (!enabled) onError?.invoke("Wi-Fi Direct مقفول على الجهاز — افتح الواي فاي وجرّب تاني")
                        }
                        WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> requestConnectionInfo()
                        WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                            @Suppress("DEPRECATION")
                            val device = intent.getParcelableExtra<WifiP2pDevice>(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE)
                            device?.deviceName?.let { onThisDevice?.invoke(it) }
                        }
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(ctx, r, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiver = r
        }
    }

    @SuppressLint("MissingPermission")
    fun discover() {
        val m = manager ?: run {
            onError?.invoke("الجهاز مش بيدعم Wi-Fi Direct")
            return
        }
        val c = channel ?: run {
            onError?.invoke("Wi-Fi Direct مش جاهز — اقفل الشاشة وافتحها تاني")
            return
        }
        if (missing(ctx).isNotEmpty()) {
            onError?.invoke("محتاج صلاحية «الأجهزة القريبة» (وعلى أندرويد ١٢ وتحت صلاحية الموقع) عشان يلاقي الأجهزة")
            return
        }
        if (!locationOn(ctx)) {
            onError?.invoke("فعّل الموقع من إعدادات الجهاز — أندرويد مش بيعرض أجهزة Wi-Fi Direct والموقع مقفول")
            return
        }
        if (!wifiOn(ctx)) {
            onError?.invoke("الواي فاي مقفول — افتحه وجرّب تاني")
            return
        }
        try {
            m.discoverPeers(c, object : WifiP2pManager.ActionListener {
                override fun onSuccess() = Unit
                override fun onFailure(reason: Int) {
                    onDiagnostic?.invoke("discoverPeers failed: ${reasonText(reason)}")
                }
            })
        } catch (e: SecurityException) {
            onError?.invoke("محتاج صلاحية «الأجهزة القريبة»")
        } catch (e: Exception) {
            onDiagnostic?.invoke("discoverPeers threw: ${e.message}")
        }
    }

    fun stopDiscover() {
        val m = manager ?: return
        val c = channel ?: return
        try {
            m.stopPeerDiscovery(c, null)
        } catch (e: Exception) {
            // ignore
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestPeers() {
        val m = manager ?: return
        val c = channel ?: return
        try {
            m.requestPeers(c) { list ->
                onPeers?.invoke(
                    list.deviceList.map { Peer(it.deviceName ?: "جهاز", it.deviceAddress, it.status) }
                )
            }
        } catch (e: SecurityException) {
            onError?.invoke("محتاج صلاحية الأجهزة القريبة")
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(peer: Peer) {
        val m = manager ?: return
        val c = channel ?: return
        if (missing(ctx).isNotEmpty()) {
            onError?.invoke("محتاج صلاحية الأجهزة القريبة عشان يتصل")
            return
        }
        val config = android.net.wifi.p2p.WifiP2pConfig().apply {
            deviceAddress = peer.address
            groupOwnerIntent = 0
        }
        m.connect(c, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = Unit
            override fun onFailure(reason: Int) {
                // This one is a real attempt the user asked for, so it is shown,
                // but in plain words rather than a framework code.
                onDiagnostic?.invoke("connect failed: ${reasonText(reason)}")
                onError?.invoke("مش قادر أتصل بالجهاز ده — جرّب الجهاز التاني أو امسح الكود")
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun requestConnectionInfo() {
        val m = manager ?: return
        val c = channel ?: return
        try {
            m.requestConnectionInfo(c) { info -> onConnection?.invoke(info) }
        } catch (e: SecurityException) {
            onError?.invoke("محتاج صلاحية الأجهزة القريبة")
        }
    }

    fun disconnect() {
        val m = manager ?: return
        val c = channel ?: return
        try {
            m.removeGroup(c, null)
        } catch (e: Exception) {
            // ignore
        }
    }

    fun stop() {
        stopDiscover()
        receiver?.let {
            try {
                ctx.unregisterReceiver(it)
            } catch (e: Exception) {
                // ignore
            }
        }
        receiver = null
        channel?.close()
        channel = null
    }

    private fun reasonText(reason: Int): String = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "الجهاز أو الروم مش بيدعم Wi-Fi Direct"
        WifiP2pManager.BUSY -> "الواي فاي مشغول، جرّب تاني بعد لحظة"
        WifiP2pManager.ERROR -> "خطأ داخلي في Wi-Fi Direct (كود $reason)"
        else -> "فشل الاتصال (كود $reason)"
    }
}
