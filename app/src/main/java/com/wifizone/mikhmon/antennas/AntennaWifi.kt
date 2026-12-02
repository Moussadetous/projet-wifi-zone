package com.wifizone.mikhmon.antennas

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import androidx.core.content.ContextCompat
import com.wifizone.mikhmon.RouterOs
import com.wifizone.mikhmon.WifiNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.Socket
import kotlin.coroutines.resume

/**
 * Wi-Fi des antennes : recherche des Wi-Fi alentour, connexion temporaire au Wi-Fi d'une antenne (le téléphone quitte
 * le Wi-Fi du MikroTik, puis y revient tout seul), recherche de son interface et de sa marque.
 */
object AntennaWifi {
    /** Un Wi-Fi vu par le téléphone. */
    data class Seen(val ssid: String, val bssid: String, val level: Int, val freq: Int, val secured: Boolean, val brand: AntennaBrand?)

    /** Connexion à une antenne : réseau Android, adresses, sockets liées à ce réseau. */
    class Link(val network: Network?, val ssid: String, val gateway: String?, val myIp: String?,
               val socketFactory: () -> Socket, val httpPort: Int = 80, val apiPort: Int = RouterOs.PORT, val manual: Boolean = false)

    /** Antenne trouvée : adresse, page d'accueil, marque, API RouterOS ouverte. */
    data class Found(val ip: String, val page: HttpProbe.Page?, val brand: AntennaBrand, val api: Boolean) {
        val url get() = page?.url ?: "http://$ip/"
    }

    /** Tests : Wi-Fi « vus » et connexion simulée (127.0.0.1). */
    @Volatile var testScan: List<Seen>? = null
    @Volatile var testLink: Link? = null

    private var callback: ConnectivityManager.NetworkCallback? = null
    private var legacyId: Int = -1

    fun permissions(): Array<String> = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPermissions(ctx: Context) = testScan != null ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Android ne donne la liste des Wi-Fi que si la localisation est activée. */
    fun locationOn(ctx: Context): Boolean {
        if (testScan != null) return true
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return true
        return if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled
        else runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(true)
    }

    private fun toSeen(r: ScanResult): Seen {
        @Suppress("DEPRECATION")
        val ssid = (if (Build.VERSION.SDK_INT >= 33) r.wifiSsid?.toString() else r.SSID).orEmpty().removeSurrounding("\"")
        val caps = r.capabilities.orEmpty()
        return Seen(ssid, r.BSSID.orEmpty(), r.level, r.frequency, caps.contains("WPA") || caps.contains("WEP") || caps.contains("SAE"),
            AntennaCatalog.identify(ssid, r.BSSID.orEmpty()))
    }

    /** Recherche les Wi-Fi alentour : antennes reconnues d'abord, puis par puissance du signal. */
    @SuppressLint("MissingPermission")
    suspend fun scan(ctx: Context): List<Seen> {
        testScan?.let { return it }
        val wm = ctx.applicationContext.getSystemService(WifiManager::class.java) ?: return emptyList()
        withTimeoutOrNull(9000) {
            suspendCancellableCoroutine<Unit> { cont ->
                val rcv = object : BroadcastReceiver() {
                    override fun onReceive(c: Context, i: Intent) { runCatching { ctx.applicationContext.unregisterReceiver(this) }; if (cont.isActive) cont.resume(Unit) }
                }
                ContextCompat.registerReceiver(ctx.applicationContext, rcv, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION), ContextCompat.RECEIVER_EXPORTED)
                cont.invokeOnCancellation { runCatching { ctx.applicationContext.unregisterReceiver(rcv) } }
                @Suppress("DEPRECATION")
                val started = runCatching { wm.startScan() }.getOrDefault(false)
                if (!started) { runCatching { ctx.applicationContext.unregisterReceiver(rcv) }; if (cont.isActive) cont.resume(Unit) }
            }
        }
        val list = runCatching { wm.scanResults }.getOrDefault(emptyList()).map { toSeen(it) }.filter { it.ssid.isNotBlank() }
        return list.groupBy { it.ssid }.map { (_, l) -> l.maxByOrNull { it.level }!! }
            .sortedWith(compareBy<Seen>({ it.brand == null }, { -it.level }))
    }

    private fun linkOf(ctx: Context, n: Network, ssid: String, manual: Boolean): Link {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val lp = cm.getLinkProperties(n)
        val ip = lp?.linkAddresses?.map { it.address }?.firstOrNull { it is Inet4Address }?.hostAddress
        val gw = lp?.routes?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
            ?: (if (Build.VERSION.SDK_INT >= 30) lp?.dhcpServerAddress?.hostAddress else null)
        return Link(n, ssid, gw, ip, { n.socketFactory.createSocket() }, manual = manual)
    }

    /**
     * Se connecte au Wi-Fi [ssid] de l'antenne ([key] : mot de passe, vide si ouvert). Android demande l'accord de
     * l'utilisateur (Android 10 et plus). Renvoie la connexion, ou une erreur claire.
     */
    @SuppressLint("MissingPermission")
    suspend fun connect(ctx: Context, ssid: String, key: String?): Link {
        testLink?.let { return it }
        release(ctx)
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        if (Build.VERSION.SDK_INT >= 29) {
            val spec = WifiNetworkSpecifier.Builder().setSsid(ssid).apply { if (!key.isNullOrEmpty()) setWpa2Passphrase(key) }.build()
            val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(spec).build()
            val n = withTimeoutOrNull(60_000) {
                suspendCancellableCoroutine<Network?> { cont ->
                    val cb = object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) { if (cont.isActive) cont.resume(network) }
                        override fun onUnavailable() { if (cont.isActive) cont.resume(null) }
                    }
                    callback = cb
                    cm.requestNetwork(req, cb)
                }
            }
            if (n == null) { release(ctx); throw IllegalStateException("Connexion à « $ssid » impossible : demande refusée, antenne trop loin ou mot de passe faux.") }
            // Laisse le temps à l'antenne de donner une adresse (DHCP).
            repeat(10) { if (cm.getLinkProperties(n)?.linkAddresses?.any { it.address is Inet4Address } == true) return linkOf(ctx, n, ssid, false); kotlinx.coroutines.delay(500) }
            return linkOf(ctx, n, ssid, false)
        }
        // Android 8 et 9 : ancienne méthode.
        val wm = ctx.applicationContext.getSystemService(WifiManager::class.java)
        @Suppress("DEPRECATION")
        val conf = WifiConfiguration().apply {
            SSID = "\"$ssid\""
            if (key.isNullOrEmpty()) allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE) else preSharedKey = "\"$key\""
        }
        @Suppress("DEPRECATION")
        legacyId = wm.addNetwork(conf)
        @Suppress("DEPRECATION")
        if (legacyId < 0 || !wm.enableNetwork(legacyId, true)) throw IllegalStateException("Connexion à « $ssid » refusée par Android : connectez-vous dans les réglages Wi-Fi, puis touchez « Déjà connecté ».")
        repeat(40) {
            kotlinx.coroutines.delay(750)
            val n = WifiNetwork.detect(ctx).network
            @Suppress("DEPRECATION")
            val cur = wm.connectionInfo?.ssid?.removeSurrounding("\"")
            if (n != null && cur == ssid) return linkOf(ctx, n, ssid, false)
        }
        throw IllegalStateException("Le téléphone n'a pas réussi à rejoindre « $ssid ».")
    }

    /** Le téléphone est déjà sur le Wi-Fi de l'antenne (connexion faite dans les réglages, IP fixe…). */
    fun current(ctx: Context): Link? {
        testLink?.let { return it }
        val n = WifiNetwork.detect(ctx).network ?: return null
        @Suppress("DEPRECATION")
        val ssid = runCatching { ctx.applicationContext.getSystemService(WifiManager::class.java).connectionInfo?.ssid?.removeSurrounding("\"") }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" } ?: "Wi-Fi actuel"
        return linkOf(ctx, n, ssid, true)
    }

    /** Tout le trafic de l'application (navigateur compris) passe par le Wi-Fi de l'antenne. */
    fun bind(ctx: Context, l: Link) { if (testLink == null) l.network?.let { ctx.getSystemService(ConnectivityManager::class.java).bindProcessToNetwork(it) } }

    fun unbind(ctx: Context) { if (testLink == null) runCatching { ctx.getSystemService(ConnectivityManager::class.java).bindProcessToNetwork(null) } }

    /** Fin du réglage : le téléphone quitte l'antenne et revient sur son Wi-Fi habituel. */
    fun release(ctx: Context) {
        unbind(ctx)
        callback?.let { cb -> runCatching { ctx.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb) } }
        callback = null
        if (legacyId >= 0 && Build.VERSION.SDK_INT < 29) {
            val wm = ctx.applicationContext.getSystemService(WifiManager::class.java)
            @Suppress("DEPRECATION")
            runCatching { wm.removeNetwork(legacyId); wm.reconnect() }
            legacyId = -1
        }
    }

    /**
     * Cherche l'interface de l'antenne : la passerelle du Wi-Fi puis les adresses de la marque. Une antenne MikroTik
     * se reconnaît à son API (port 8728). Renvoie null si rien ne répond.
     */
    suspend fun probe(l: Link, hint: AntennaBrand?, extraIp: String? = null): Found? = withContext(Dispatchers.IO) {
        val ips = (listOfNotNull(extraIp?.trim()?.takeIf { it.isNotEmpty() }) + AntennaCatalog.candidates(hint, l.gateway)).distinct()
        for (ip in ips) {
            val api = HttpProbe.tcpOpen(ip, l.apiPort, 1200, l.socketFactory)
            val page = if (api && hint == AntennaCatalog.MIKROTIK) null else HttpProbe.probe(ip, 2500, l.socketFactory, httpPort = l.httpPort)
            if (api) return@withContext Found(ip, page, AntennaCatalog.MIKROTIK, true)
            if (page != null) {
                val brand = AntennaCatalog.fingerprint(page.text) ?: hint ?: AntennaCatalog.OTHER
                return@withContext Found(ip, page, brand, false)
            }
        }
        null
    }

    /** Connexion à l'API d'une antenne MikroTik (sur le Wi-Fi de l'antenne). */
    fun routerOs(l: Link, ip: String, user: String, pass: String): RouterOs = RouterOs.connect(ip, user, pass, l.apiPort, 6000) { l.socketFactory() }
}
