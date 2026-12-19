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

    companion object {
        const val PORT = 8988

        fun permissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= 33) {
                arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }

        fun missing(ctx: Context): List<String> =
            permissions().filter {
                ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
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
        val m = manager ?: return
        val c = channel ?: return
        if (missing(ctx).isNotEmpty()) {
            onError?.invoke("محتاج صلاحية الأجهزة القريبة عشان يلاقي الأجهزة")
            return
        }
        m.discoverPeers(c, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = Unit
            override fun onFailure(reason: Int) {
                onError?.invoke(reasonText(reason))
            }
        })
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
                onError?.invoke(reasonText(reason))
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
        WifiP2pManager.P2P_UNSUPPORTED -> "الجهاز مش بيدعم Wi-Fi Direct"
        WifiP2pManager.BUSY -> "الواي فاي مشغول، جرّب تاني"
        WifiP2pManager.ERROR -> "حصل خطأ في Wi-Fi Direct"
        else -> "فشل الاتصال"
    }
}
