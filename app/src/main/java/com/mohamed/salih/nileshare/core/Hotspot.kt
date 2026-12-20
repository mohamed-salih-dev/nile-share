package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

/**
 * Portable-hotspot transport, the fast and predictable alternative to Wi-Fi
 * Direct discovery. One phone opens a local-only hotspot (no internet, so it
 * does not touch the mobile data), the other joins it, and the same TCP [Link]
 * runs over that private network.
 */
object Hotspot {

    /** Same port Wi-Fi Direct uses, so one firewall rule covers both. */
    const val PORT = WifiDirect.PORT

    /** Every IPv4 the phone currently has, with the interface that owns it. */
    fun addresses(): List<Pair<String, String>> = try {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .flatMap { nif ->
                Collections.list(nif.inetAddresses)
                    .filterIsInstance<Inet4Address>()
                    .filter { !it.isLoopbackAddress }
                    .map { nif.name to (it.hostAddress ?: "") }
            }
            .filter { it.second.isNotBlank() }
    } catch (e: Exception) {
        emptyList()
    }

    /** Interfaces that can never be the hotspot: cellular, tunnels, loopback. */
    private fun isExcluded(name: String): Boolean {
        val n = name.lowercase()
        return n.startsWith("rmnet") || n.startsWith("ccmni") || n.startsWith("pdp") ||
            n.startsWith("clat") || n.startsWith("tun") || n.startsWith("ppp") ||
            n.startsWith("tap") || n.startsWith("ipsec") || n.startsWith("dummy") ||
            n.startsWith("p2p") || n.startsWith("lo")
    }

    /**
     * The address the guest should dial. Only the hotspot's own interface will
     * do: a carrier address (10.x on rmnet) is unreachable from the other phone,
     * which is exactly the mistake that made the first code useless.
     */
    fun hostAddress(): String? {
        val all = addresses().filterNot { isExcluded(it.first) }
        val ap = all.firstOrNull { (name, ip) ->
            (name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") ||
                name.startsWith("wlan1") || name.startsWith("wlan2")) && ip.startsWith("192.168.")
        }
        if (ap != null) return ap.second
        val apAny = all.firstOrNull { (name, _) ->
            name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap")
        }
        if (apAny != null) return apAny.second
        // A local-only hotspot is always 192.168.x.x; anything else is not it.
        return all.firstOrNull { (_, ip) -> ip.startsWith("192.168.") }?.second
    }

    fun supported(): Boolean = Build.VERSION.SDK_INT >= 26
}

/** One phone opens the hotspot and waits for the other one to dial in. */
class HotspotHost(private val ctx: Context) {

    private val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    var ssid: String = ""
        private set
    var pass: String = ""
        private set

    var onReady: ((String, String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    @RequiresApi(Build.VERSION_CODES.O)
    fun start() {
        val w = wifi ?: run {
            onError?.invoke("الجهاز مش بيدعم نقطة اتصال")
            return
        }
        if (reservation != null) {
            onReady?.invoke(ssid, pass)
            return
        }
        try {
            w.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(r: WifiManager.LocalOnlyHotspotReservation) {
                    reservation = r
                    @Suppress("DEPRECATION")
                    val cfg = r.wifiConfiguration
                    ssid = cfg?.SSID ?: ""
                    pass = cfg?.preSharedKey ?: ""
                    onReady?.invoke(ssid, pass)
                }

                override fun onStopped() {
                    reservation = null
                }

                override fun onFailed(reason: Int) {
                    onError?.invoke(reasonText(reason))
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: SecurityException) {
            onError?.invoke("محتاج صلاحية الموقع (وعلى أندرويد ١٣ صلاحية الأجهزة القريبة) عشان يشغّل نقطة الاتصال")
        } catch (e: Exception) {
            onError?.invoke("مش قادر أشغّل نقطة الاتصال: ${e.message ?: "خطأ"}")
        }
    }

    fun stop() {
        try {
            reservation?.close()
        } catch (e: Exception) {
            // ignore
        }
        reservation = null
    }

    private fun reasonText(reason: Int): String = when (reason) {
        WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL -> "مفيش قناة واي فاي فاضية — اقفل الواي فاي وجرّب تاني"
        WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE -> "الواي فاي في وضع مش متوافق — اقفل الواي فاي وجرّب تاني"
        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> "الجهاز أو الروم مانع تشغيل نقطة الاتصال"
        else -> "نقطة الاتصال ما اشتغلتش (كود $reason)"
    }
}

/** The other phone: joins the hotspot by name and password, then dials the host. */
class HotspotGuest(private val ctx: Context) {

    private val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var network: Network? = null

    @RequiresApi(Build.VERSION_CODES.Q)
    fun join(ssid: String, pass: String, onJoined: (Network, String) -> Unit, onError: (String) -> Unit) {
        val manager = cm ?: run {
            onError("مش قادر أستخدم شبكة الجهاز")
            return
        }
        if (ssid.isBlank()) {
            onError("اسم الشبكة فاضي")
            return
        }
        stop()
        val spec = WifiNetworkSpecifier.Builder().setSsid(ssid).apply {
            if (pass.isNotBlank()) setWpa2Passphrase(pass)
        }.build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: Network) {
                network = n
                val host = hostAddress(n)
                if (host != null) onJoined(n, host) else onError("اتصلت بالشبكة بس مش لاقي عنوان الجهاز التاني")
            }

            override fun onUnavailable() {
                onError("مقدرتش أتصل بالشبكة — اتأكد إن الجهاز التاني لسه شغال نقطة اتصال وإن الاسم وكلمة السر صح")
            }

            override fun onLost(n: Network) {
                if (network == n) network = null
            }
        }
        callback = cb
        // Two shapes of the same request. Some ROMs refuse the one that drops
        // the internet capability, so the plain form is tried as well before
        // giving up; both are ordinary ConnectivityManager requests.
        val strict = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(spec)
            .build()
        val plain = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(spec)
            .build()
        val started = try {
            manager.requestNetwork(strict, cb, 45_000)
            true
        } catch (e: SecurityException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        } catch (e: Exception) {
            false
        }
        if (started) return
        try {
            manager.requestNetwork(plain, cb, 45_000)
        } catch (e: SecurityException) {
            onError("أندرويد رفض طلب الشبكة — صلاحية الموقع للتطبيق لازم تكون مفتوحة (السماح عند الاستخدام)")
        } catch (e: IllegalArgumentException) {
            onError("اسم الشبكة أو كلمة السر مش مقبولين — امسح الكود تاني")
        } catch (e: Exception) {
            onError("مش قادر أطلب الشبكة: ${e.message ?: "خطأ"}")
        }
    }

    private fun hostAddress(n: Network): String? = try {
        val lp = cm?.getLinkProperties(n)
        val gateway = lp?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress
        val dhcp = lp?.dhcpServerAddress?.hostAddress
        gateway ?: dhcp
    } catch (e: Exception) {
        null
    }

    fun stop() {
        try {
            callback?.let { cm?.unregisterNetworkCallback(it) }
        } catch (e: Exception) {
            // ignore
        }
        callback = null
        network = null
    }
}
