package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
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

    /** The interface the phone is actually using for its default route. */
    fun defaultInterfaceName(ctx: Context): String? = try {
        val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        cm?.getLinkProperties(network)?.interfaceName
    } catch (e: Throwable) {
        null
    }

    /**
     * The address the guest should dial: the hotspot interface itself, never the
     * phone's default route. A carrier address (10.x on cellular) is unreachable
     * from the other phone and made every QR useless, so only a 192.168 address
     * on an interface that is not the default route is accepted.
     */
    fun hostAddress(ctx: Context): String? =
        pickHostAddress(addresses(), defaultInterfaceName(ctx))

    /**
     * The choosing rule on its own, so it can be tested without a phone:
     * only a 192.168 address, never on the interface carrying the default
     * route, and the hotspot-looking interface wins over everything else.
     */
    fun pickHostAddress(rows: List<Pair<String, String>>, activeIface: String?): String? {
        fun apLike(n: String): Boolean {
            val name = n.lowercase()
            return name.startsWith("ap") || name.startsWith("swlan") ||
                name.startsWith("softap") || name.startsWith("wlan1") || name.startsWith("wlan2")
        }
        val usable = rows.filterNot { isExcluded(it.first) }.filter { it.first != activeIface }
        usable.firstOrNull { (n, ip) -> apLike(n) && ip.startsWith("192.168.") }?.let { return it.second }
        usable.firstOrNull { (_, ip) -> ip.startsWith("192.168.") }?.let { return it.second }
        usable.firstOrNull { (n, ip) -> apLike(n) && ip.isNotBlank() }?.let { return it.second }
        return null
    }

    fun supported(): Boolean = Build.VERSION.SDK_INT >= 26

    /** Every Wi-Fi network this phone currently has, not just the default one. */
    private fun wifiNetworks(ctx: Context): List<Network> = try {
        val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        cm?.allNetworks?.filter { n ->
            cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: emptyList()
    } catch (e: Throwable) {
        emptyList()
    }

    /**
     * The gateway of the Wi-Fi network we are joined to. Never the cellular
     * default route: a phone on a local-only hotspot keeps mobile data as its
     * active network, and its gateway (10.x) is unreachable from the other
     * phone. That address is what made every dial fail.
     */
    fun wifiGateway(ctx: Context): String? {
        val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val candidates = mutableListOf<Pair<Int, String>>()
        for (n in wifiNetworks(ctx)) {
            val lp = try {
                cm.getLinkProperties(n)
            } catch (e: Throwable) {
                null
            } ?: continue
            val iface = (lp.interfaceName ?: "").lowercase()
            val gateways = mutableListOf<String?>()
            gateways.add(lp.routes.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress)
            gateways.add(lp.dhcpServerAddress?.hostAddress)
            gateways.add(lp.routes.firstOrNull { it.gateway != null }?.gateway?.hostAddress)
            val gw = gateways.filterNotNull().firstOrNull { it.isNotBlank() } ?: continue
            val apLike = iface.startsWith("ap") || iface.startsWith("swlan") || iface.startsWith("softap")
            val score = when {
                apLike && gw.startsWith("192.168.") -> 0
                gw.startsWith("192.168.") -> 1
                gw.startsWith("10.") || gw.startsWith("172.") -> 2
                else -> 9
            }
            candidates.add(score to gw)
        }
        return candidates.sortedBy { it.first }.firstOrNull { it.first < 9 }?.second
    }

    /** This phone's own address on the Wi-Fi network it is joined to. */
    fun wifiAddress(ctx: Context): String? = try {
        val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        wifiNetworks(ctx).firstNotNullOfOrNull { n ->
            cm?.getLinkProperties(n)?.linkAddresses
                ?.mapNotNull { it.address }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress
        }
    } catch (e: Throwable) {
        null
    }

    /** The Wi-Fi network name, when the platform lets us read it. */
    fun currentSsid(ctx: Context): String = try {
        val w = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val raw = w?.connectionInfo?.ssid ?: ""
        val clean = raw.trim('"')
        if (clean == "<unknown ssid>" || clean == "0x") "" else clean
    } catch (e: Throwable) {
        ""
    }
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

    /** A request is already with the platform; a second one is refused. */
    @Volatile
    private var pending = false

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
        if (pending) return
        pending = true
        try {
            w.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(r: WifiManager.LocalOnlyHotspotReservation) {
                    pending = false
                    reservation = r
                    @Suppress("DEPRECATION")
                    val cfg = r.wifiConfiguration
                    ssid = cfg?.SSID ?: ""
                    pass = cfg?.preSharedKey ?: ""
                    onReady?.invoke(ssid, pass)
                }

                override fun onStopped() {
                    pending = false
                    reservation = null
                }

                override fun onFailed(reason: Int) {
                    pending = false
                    onError?.invoke(reasonText(reason))
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: SecurityException) {
            pending = false
            onError?.invoke("محتاج صلاحية الموقع (وعلى أندرويد ١٣ صلاحية الأجهزة القريبة) عشان يشغّل نقطة الاتصال")
        } catch (e: Exception) {
            pending = false
            val text = e.message ?: ""
            if (text.contains("already has an active", ignoreCase = true)) {
                // The hotspot this phone opened a moment ago is still running:
                // its own callback carries the name and password. Not a failure.
                return
            }
            onError?.invoke("مش قادر أشغّل نقطة الاتصال: ${text.ifBlank { "خطأ" }}")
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
        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> "الروم مانع تشغيل نقطة الاتصال — استخدم نفس شبكة الواي فاي بدالها"
        else -> "نقطة الاتصال ما اشتغلتش (كود $reason)"
    }
}

/**
 * Joins the hotspot without any system dialog: Android's network-suggestion API
 * lets an app ask the platform to auto-connect to a known network. It is a
 * different code path from WifiNetworkSpecifier, which some ROMs refuse.
 */
class HotspotSuggestion(private val ctx: Context) {

    private val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var suggestion: WifiNetworkSuggestion? = null

    @RequiresApi(Build.VERSION_CODES.Q)
    fun join(
        ssid: String,
        pass: String,
        onState: (String) -> Unit,
        onConnected: () -> Unit,
        onError: (String) -> Unit
    ) {
        val w = wifi ?: run {
            onError("الجهاز مش بيدعم اقتراح الشبكات")
            return
        }
        if (ssid.isBlank()) {
            onError("اسم الشبكة فاضي")
            return
        }
        val s = WifiNetworkSuggestion.Builder()
            .setSsid(ssid)
            .apply { if (pass.isNotBlank()) setWpa2Passphrase(pass) }
            .build()
        suggestion = s
        onState("بطلب من أندرويد يدخل على الشبكة…")
        val status = try {
            w.addNetworkSuggestions(listOf(s))
        } catch (e: SecurityException) {
            onError("أندرويد رفض اقتراح الشبكة — الصلاحية ناقصة")
            return
        } catch (e: Throwable) {
            onError("مش قادر أقترح الشبكة: ${e.message ?: "خطأ"}")
            return
        }
        if (status != WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
            onError(
                when (status) {
                    WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE -> "الشبكة مضافة قبل كده — بستنى الاتصال"
                    WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_EXCEEDS_MAX_PER_APP -> "عدد الشبكات المحفوظة كتير"
                    WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED -> "أندرويد مانع التطبيق من اقتراح شبكات"
                    else -> "أندرويد ما قبلش اقتراح الشبكة (كود $status)"
                }
            )
            if (status != WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE) return
        }
        Thread {
            onState("بستنى أندرويد يدخل على الشبكة…")
            val deadline = System.currentTimeMillis() + 25_000
            while (System.currentTimeMillis() < deadline) {
                try {
                    @Suppress("DEPRECATION")
                    val current = w.connectionInfo?.ssid?.trim('"') ?: ""
                    if (current == ssid) {
                        onState("اتصلت بالشبكة")
                        onConnected()
                        return@Thread
                    }
                } catch (e: Throwable) {
                    // keep waiting
                }
                try {
                    Thread.sleep(700)
                } catch (e: InterruptedException) {
                    return@Thread
                }
            }
            onError("أندرويد ما دخلش الشبكة لوحده — جرّب زر الاتصال المباشر")
        }.also { it.isDaemon = true; it.start() }
    }

    fun forget() {
        try {
            suggestion?.let { wifi?.removeNetworkSuggestions(listOf(it)) }
        } catch (e: Throwable) {
            // ignore
        }
        suggestion = null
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
            onError("محتاج صلاحية الموقع للتطبيق عشان يدخل على شبكة الجهاز التاني — افتحها من إعدادات التطبيق وجرّب تاني")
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
