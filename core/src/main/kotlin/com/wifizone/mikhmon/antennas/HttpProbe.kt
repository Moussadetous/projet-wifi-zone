package com.wifizone.mikhmon.antennas

import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/**
 * Lecture de la page d'accueil d'une antenne (HTTP, ou HTTPS à certificat auto-signé), par des sockets liées au Wi-Fi
 * de l'antenne. Sert à trouver son adresse et à reconnaître sa marque.
 */
object HttpProbe {
    data class Page(val ip: String, val https: Boolean, val port: Int, val status: Int, val headers: Map<String, String>, val body: String) {
        val title get() = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(body)?.groupValues?.get(1)?.trim().orEmpty()
        val location get() = headers["location"]
        /** Tout ce qui permet de reconnaître la marque. */
        val text get() = (headers.entries.joinToString(" ") { "${it.key}: ${it.value}" } + " " + body).take(30_000)
        val url get() = (if (https) "https://" else "http://") + ip + (if ((https && port != 443) || (!https && port != 80)) ":$port" else "") + "/"
    }

    /** Adresses privées (RFC 1918, liaison locale) : seules acceptées en HTTPS sans certificat vérifié. */
    fun isPrivate(ip: String): Boolean {
        val p = ip.split('.').mapNotNull { it.toIntOrNull() }
        if (p.size != 4) return false
        return p[0] == 10 || (p[0] == 172 && p[1] in 16..31) || (p[0] == 192 && p[1] == 168) || (p[0] == 169 && p[1] == 254)
    }

    /** Antennes : certificats auto-signés. N'est utilisé que pour des adresses privées. */
    private val localTls by lazy {
        val tm = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(tm), SecureRandom()) }.socketFactory
    }

    fun tcpOpen(ip: String, port: Int, timeoutMs: Int = 1500, socketFactory: () -> Socket = { Socket() }): Boolean = runCatching {
        socketFactory().use { it.connect(InetSocketAddress(ip, port), timeoutMs); true }
    }.getOrDefault(false)

    fun get(ip: String, port: Int, tls: Boolean, path: String = "/", timeoutMs: Int = 3000, socketFactory: () -> Socket = { Socket() }): Page {
        require(!tls || isPrivate(ip) || ip == "127.0.0.1") { "HTTPS sans vérification réservé au réseau local" }
        val raw = socketFactory()
        raw.connect(InetSocketAddress(ip, port), timeoutMs)
        raw.soTimeout = timeoutMs
        val s: Socket = if (tls) (localTls.createSocket(raw, ip, port, true) as SSLSocket).apply { startHandshake() } else raw
        s.use {
            val req = "GET $path HTTP/1.0\r\nHost: $ip\r\nUser-Agent: Mozilla/5.0 (Linux; Android) MikhmonAndroid\r\nAccept: text/html,*/*\r\nConnection: close\r\n\r\n"
            s.getOutputStream().apply { write(req.toByteArray()); flush() }
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            val inp = s.getInputStream()
            while (out.size() < 262_144) { val n = runCatching { inp.read(buf) }.getOrDefault(-1); if (n < 0) break; out.write(buf, 0, n) }
            val all = String(out.toByteArray(), Charsets.ISO_8859_1)
            val sep = all.indexOf("\r\n\r\n").let { if (it < 0) all.length else it }
            val head = all.substring(0, sep).split("\r\n")
            val status = head.firstOrNull()?.split(' ')?.getOrNull(1)?.toIntOrNull() ?: 0
            val headers = head.drop(1).mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim().lowercase() to l.substring(it + 1).trim() } }.toMap()
            val body = if (sep + 4 <= all.length) String(all.substring(sep + 4).toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8) else ""
            return Page(ip, tls, port, status, headers, body)
        }
    }

    /** Page d'accueil de l'antenne : HTTP d'abord, HTTPS si l'antenne y renvoie (ou si HTTP est fermé). */
    fun probe(ip: String, timeoutMs: Int = 3000, socketFactory: () -> Socket = { Socket() }, httpPort: Int = 80, httpsPort: Int = 443): Page? {
        val h = runCatching { get(ip, httpPort, false, "/", timeoutMs, socketFactory) }.getOrNull()
        if (h != null && h.status in 300..399 && h.location.orEmpty().startsWith("https", true)) {
            val path = h.location!!.substringAfter("://").substringAfter('/', "").let { "/$it" }
            runCatching { get(ip, httpsPort, true, path, timeoutMs, socketFactory) }.getOrNull()?.let { return it.copy(headers = h.headers + it.headers) }
            return h
        }
        if (h != null) return h
        return runCatching { get(ip, httpsPort, true, "/", timeoutMs, socketFactory) }.getOrNull()
    }
}
