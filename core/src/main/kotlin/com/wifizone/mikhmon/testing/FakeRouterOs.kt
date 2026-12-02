package com.wifizone.mikhmon.testing

import com.wifizone.mikhmon.RouterOs
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Faux routeur RouterOS pour les tests et les démonstrations : identité, ressources, profils au format Mikhmon,
 * utilisateurs (ajout / suppression / désactivation), clients connectés, interfaces et trafic, journal, baux DHCP.
 */
class FakeRouterOs(
    private val user: String = "admin", private val pass: String = "secret",
    /** Version de RouterOS annoncée ; « Back To Home » n'existe qu'à partir de 7.12. */
    private val version: String = "7.16.1 (stable)",
    /** Le modèle propose-t-il « Back To Home » (champ back-to-home-vpn de /ip/cloud) ? */
    private val bth: Boolean = true,
    /** Paquet Wi-Fi : « wireless » (ancien), « wifi » (RouterOS 7.13+, modèles AX) ou « none ». */
    val radios: String = "wireless",
) : Closeable {
    /** Interfaces Wi-Fi (selon [radios]) et profils de sécurité de l'ancien paquet. */
    val wireless = if (radios == "wireless") mutableListOf(mutableMapOf(".id" to "*W1", "name" to "wlan1", "mode" to "ap-bridge", "ssid" to "MikroTik-4F2A1C",
        "band" to "2ghz-b/g/n", "frequency" to "auto", "security-profile" to "default", "disabled" to "false", "running" to "true")) else mutableListOf()
    val securityProfiles = mutableListOf(mutableMapOf(".id" to "*0", "name" to "default", "mode" to "none", "authentication-types" to "", "wpa2-pre-shared-key" to ""))
    val wifi = if (radios == "wifi") mutableListOf(mutableMapOf(".id" to "*1", "name" to "wifi1", "configuration.mode" to "ap", "configuration.ssid" to "MikroTik-9C3B21",
        "channel.band" to "5ghz-ax", "security.authentication-types" to "", "disabled" to "false", "running" to "true")) else mutableListOf()
    var identity = "Mon Routeur"
    private var bthState = "disabled"
    private val bthUsers = mutableListOf<Map<String, String>>()
    /** Pare-feu par défaut de MikroTik (defconf) : une règle dynamique puis les règles statiques. */
    val filter = mutableListOf(
        mutableMapOf(".id" to "*D1", "chain" to "forward", "action" to "passthrough", "dynamic" to "true", "comment" to "special dummy rule"),
        mutableMapOf(".id" to "*1", "chain" to "input", "action" to "accept", "connection-state" to "established,related,untracked", "dynamic" to "false", "comment" to "defconf: accept established,related,untracked"),
        mutableMapOf(".id" to "*2", "chain" to "input", "action" to "drop", "connection-state" to "invalid", "dynamic" to "false", "comment" to "defconf: drop invalid"),
        mutableMapOf(".id" to "*3", "chain" to "input", "action" to "drop", "in-interface-list" to "!LAN", "dynamic" to "false", "comment" to "defconf: drop all not coming from LAN"),
    )
    /** Adresses autorisées pour le service API (vide : toutes). */
    var apiAddress = ""

    /** Profils d'utilisateurs (modifiables : ajout, suppression, réglages). */
    val profiles = mutableListOf(
        mutableMapOf(".id" to "*P0", "name" to "default", "shared-users" to "1", "default" to "true", "status-autorefresh" to "1m"),
        mutableMapOf(".id" to "*P1", "name" to "1jour", "shared-users" to "1", "rate-limit" to "2M/5M", "status-autorefresh" to "1m",
            "on-login" to ":put (\",rem,500,1d,500,,Disable,\"); {:local comment [ /ip hotspot user get]}"),
        mutableMapOf(".id" to "*P2", "name" to "semaine", "shared-users" to "1", "rate-limit" to "5M/10M", "status-autorefresh" to "1m",
            "on-login" to ":put (\",rem,2500,7d,2500,,Disable,\"); {}"),
        mutableMapOf(".id" to "*P3", "name" to "mois", "shared-users" to "2", "rate-limit" to "10M/20M", "status-autorefresh" to "1m",
            "on-login" to ":put (\",remc,8000,30d,8000,,Disable,\"); {}"),
    )
    val schedulers = mutableListOf(
        mutableMapOf(".id" to "*C1", "name" to "1jour", "start-time" to "03:21:44", "interval" to "00:02:31", "on-event" to ":local x", "disabled" to "false", "comment" to "Monitor Profile 1jour"),
    )

    /** Scripts : ventes enregistrées par Mikhmon (et la liste des routeurs de l'accès à vie). */
    val scripts = mutableListOf(
        mutableMapOf(".id" to "*S1", "name" to "nov/17/2026-|-08:12:40-|-QJ5D2M-|-500-|-10.5.50.18-|-AA:BB:CC:00:11:22-|-1d-|-1jour-|-vc-482-11.17.26-", "owner" to "nov2026", "comment" to "mikhmon"),
        mutableMapOf(".id" to "*S2", "name" to "nov/17/2026-|-09:30:02-|-K7M4Q2-|-500-|-10.5.50.23-|-3C:2E:FF:41:8A:10-|-1d-|-1jour-|-vc-482-11.17.26-", "owner" to "nov2026", "comment" to "mikhmon"),
        mutableMapOf(".id" to "*S3", "name" to "nov/16/2026-|-18:02:13-|-wz-48213-|-2500-|-10.5.50.31-|-A4:50:46:12:CC:07-|-7d-|-semaine-|-up-915-11.16.26-", "owner" to "nov2026", "comment" to "mikhmon"),
    )
    /** Numéro de série (pour simuler un autre routeur). */
    var serial = "HEX0A1B2C3D"

    /** Fichiers du routeur (chemin → contenu ; null = dossier), dont les pages du portail captif. */
    val files = linkedMapOf<String, ByteArray?>(
        "hotspot" to null,
        "hotspot/login.html" to DEFAULT_LOGIN.toByteArray(),
        "hotspot/status.html" to "<html><body><h1>\$(identity)</h1><p>Bienvenue \$(username)</p><p>Temps restant : \$(session-time-left)</p><a href=\"\$(link-logout)\">Déconnexion</a></body></html>".toByteArray(),
        "hotspot/logout.html" to "<html><body><h1>Au revoir \$(username)</h1></body></html>".toByteArray(),
        "hotspot/alogin.html" to "<html><head><meta http-equiv=\"refresh\" content=\"2; url=\$(link-redirect)\"></head><body>Connecté</body></html>".toByteArray(),
        "hotspot/error.html" to "<html><body>Erreur : \$(error)</body></html>".toByteArray(),
        "hotspot/md5.js" to "function hexMD5(s){return s}".toByteArray(),
        "hotspot/errors.txt" to "invalid-password = code invalide".toByteArray(),
        "hotspot/img" to null,
        "hotspot/img/logo.png" to ByteArray(6000) { (it * 31 % 251).toByte() },
        "flash" to null,
    )
    /** Service FTP du routeur : fermé au départ (l'application doit l'ouvrir puis le refermer). */
    var ftpDisabled = true
    /** Connexions FTP réussies (pour les tests). */
    val ftpLogins = AtomicInteger(0)
    private val ftpServer = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val fileIds = HashMap<String, String>()
    private fun fileId(path: String) = synchronized(fileIds) { fileIds.getOrPut(path) { "*F" + (fileIds.size + 1) } }

    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val port: Int get() = server.localPort
    private val ids = AtomicInteger(100)
    private val tick = AtomicInteger(0)

    private data class U(val id: String, val name: String, var password: String, val profile: String, var comment: String,
                         var disabled: Boolean = false, val uptime: String = "0s", val bytesIn: Long = 0, val bytesOut: Long = 0,
                         val limitUptime: String = "", val limitBytes: String = "")

    private val users = mutableListOf(
        U("*1", "K7M4Q2", "K7M4Q2", "1jour", "vc-482-11.17.26-Lot du matin", uptime = "2h14m", bytesIn = 182_000_000, bytesOut = 1_640_000_000),
        U("*2", "PX3RW8", "PX3RW8", "1jour", "vc-482-11.17.26-Lot du matin", uptime = "47m", bytesIn = 41_000_000, bytesOut = 512_000_000),
        U("*3", "HB9T6N", "HB9T6N", "1jour", "vc-482-11.17.26-Lot du matin"),
        U("*4", "wz-48213", "7731", "semaine", "up-915-11.16.26-Abonnés", uptime = "1d3h", bytesIn = 920_000_000, bytesOut = 6_400_000_000),
        U("*5", "QJ5D2M", "QJ5D2M", "1jour", "nov/18/2026 09:12:44", uptime = "6h", bytesIn = 300_000_000, bytesOut = 2_100_000_000),
    )
    init {
        // Un gros lot non utilisé (comme après « Générer 150 tickets ») : impression dense, groupement par profil.
        val rnd = java.util.Random(7)
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(150) { i ->
            val code = (1..6).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
            users += U("*${300 + i}", code, code, "1jour", "vc-517-11.17.26-Promo samedi")
        }
    }

    private val active = mutableListOf(
        mapOf(".id" to "*A1", "user" to "K7M4Q2", "address" to "10.5.50.23", "mac-address" to "3C:2E:FF:41:8A:10", "server" to "hotspot1", "login-by" to "http-chap"),
        mapOf(".id" to "*A2", "user" to "wz-48213", "address" to "10.5.50.31", "mac-address" to "A4:50:46:12:CC:07", "server" to "hotspot1", "login-by" to "cookie"),
        mapOf(".id" to "*A3", "user" to "PX3RW8", "address" to "10.5.50.40", "mac-address" to "F0:99:BF:7A:31:2D", "server" to "hotspot1", "login-by" to "http-chap"),
    ).map { it.toMutableMap() }.toMutableList()

    private fun replies(s: List<String>): List<List<String>> {
        val args = s.drop(1).filter { it.startsWith("=") }.associate { w -> val i = w.indexOf('=', 1); w.substring(1, i) to w.substring(i + 1) }
        val query = s.drop(1).filter { it.startsWith("?") }.associate { w -> val i = w.indexOf('='); w.substring(1, i) to w.substring(i + 1) }
        val t = tick.incrementAndGet()
        fun re(vararg kv: Pair<String, String>) = listOf("!re") + kv.map { "=${it.first}=${it.second}" }
        return when (s[0]) {
            "/system/identity/print" -> listOf(re("name" to identity))
            "/system/identity/set" -> { args["name"]?.let { identity = it }; emptyList() }
            "/interface/wireless/print" -> if (radios == "wireless") rows(wireless, query) else listOf(listOf("!trap", "=message=no such command prefix"))
            "/interface/wireless/set" -> { wireless.firstOrNull { it[".id"] == args[".id"] }?.putAll(args - ".id"); emptyList() }
            "/interface/wireless/security-profiles/print" -> if (radios == "wireless") rows(securityProfiles, query) else listOf(listOf("!trap", "=message=no such command prefix"))
            "/interface/wireless/security-profiles/add" -> { val id = "*" + ids.incrementAndGet(); securityProfiles += (mutableMapOf(".id" to id) + args).toMutableMap(); listOf(listOf("!done", "=ret=$id")) }
            "/interface/wireless/security-profiles/set" -> { securityProfiles.firstOrNull { it[".id"] == args[".id"] }?.putAll(args - ".id"); emptyList() }
            "/interface/wifi/print" -> if (radios == "wifi") rows(wifi, query) else listOf(listOf("!trap", "=message=no such command prefix"))
            "/interface/wifi/set" -> { wifi.firstOrNull { it[".id"] == args[".id"] }?.putAll(args - ".id"); emptyList() }
            "/system/resource/print" -> listOf(re("uptime" to "12d4h31m", "board-name" to "hAP ac²", "version" to version,
                "cpu-load" to "${8 + t % 17}", "free-memory" to "84213760", "total-memory" to "134217728", "free-hdd-space" to "9000000",
                "total-hdd-space" to "16777216", "architecture-name" to "arm", "cpu-count" to "4"))
            "/system/clock/print" -> listOf(re("time-zone-name" to "Africa/Ouagadougou", "date" to "2026-11-17", "time" to "14:05:00"))
            "/ip/hotspot/print" -> listOf(re("name" to "hotspot1", "profile" to "hsprof1", "interface" to "bridge-hotspot"))
            "/ip/hotspot/profile/print" -> listOf(
                re(".id" to "*H1", "name" to "hsprof1", "dns-name" to "wifi.zone", "html-directory" to "hotspot", "default" to "false"),
                re(".id" to "*H0", "name" to "default", "dns-name" to "", "html-directory" to "hotspot", "default" to "true"))
            "/ip/hotspot/user/profile/print" -> rows(profiles, query)
            "/ip/hotspot/user/profile/add" -> {
                if (profiles.any { it["name"] == args["name"] }) listOf(listOf("!trap", "=message=failure: already have such name"))
                else {
                    val id = "*P" + ids.incrementAndGet()
                    profiles += (mutableMapOf(".id" to id) + args).toMutableMap()
                    listOf(listOf("!done", "=ret=$id"))
                }
            }
            "/ip/hotspot/user/profile/remove" -> { profiles.removeAll { it[".id"] == args[".id"] }; emptyList() }
            "/ip/hotspot/user/profile/set" -> { profiles.firstOrNull { it[".id"] == args[".id"] }?.putAll(args - ".id"); emptyList() }
            "/system/scheduler/print" -> rows(schedulers, query)
            "/system/scheduler/add" -> { val id = "*C" + ids.incrementAndGet(); schedulers += (mutableMapOf(".id" to id) + args).toMutableMap(); listOf(listOf("!done", "=ret=$id")) }
            "/system/scheduler/set" -> { schedulers.firstOrNull { it[".id"] == args[".id"] }?.putAll(args - ".id"); emptyList() }
            "/system/scheduler/remove" -> { schedulers.removeAll { it[".id"] == args[".id"] }; emptyList() }
            "/file/print" -> files.entries.toList().filter { e -> query["name"]?.let { it.trim('/') == e.key } ?: true }.map { (k, v) ->
                val kv = mutableListOf(".id" to fileId(k), "name" to k, "type" to (if (v == null) "directory" else k.substringAfterLast('.') + " file"))
                if (v != null) { kv += "size" to v.size.toString(); if (v.size < 4096) kv += "contents" to String(v) }
                re(*kv.toTypedArray())
            }
            "/file/set" -> {
                val k = files.keys.firstOrNull { fileId(it) == args[".id"] || it == args["numbers"] }
                if (k != null && args.containsKey("contents")) files[k] = args["contents"]!!.toByteArray()
                emptyList()
            }
            "/file/remove" -> {
                val k = files.keys.firstOrNull { fileId(it) == args[".id"] || it == args["numbers"] }
                if (k != null) files.keys.removeAll { it == k || it.startsWith("$k/") }
                emptyList()
            }
            "/ip/hotspot/user/print" -> users.filter { u -> (query["comment"]?.let { u.comment == it } ?: true) && (query["name"]?.let { u.name == it } ?: true) }.map { u ->
                re(".id" to u.id, "name" to u.name, "password" to u.password, "profile" to u.profile, "comment" to u.comment,
                    "disabled" to u.disabled.toString(), "uptime" to u.uptime, "bytes-in" to u.bytesIn.toString(), "bytes-out" to u.bytesOut.toString(),
                    "limit-uptime" to u.limitUptime, "limit-bytes-total" to u.limitBytes)
            }
            "/ip/hotspot/user/add" -> {
                val id = "*" + ids.incrementAndGet()
                users += U(id, args["name"].orEmpty(), args["password"].orEmpty(), args["profile"].orEmpty(), args["comment"].orEmpty(),
                    limitUptime = args["limit-uptime"].orEmpty(), limitBytes = args["limit-bytes-total"].orEmpty())
                listOf(listOf("!done", "=ret=$id"))
            }
            "/ip/hotspot/user/remove" -> { users.removeAll { it.id == args[".id"] }; emptyList() }
            "/ip/hotspot/user/set" -> { users.firstOrNull { it.id == args[".id"] }?.let { u -> args["disabled"]?.let { u.disabled = it == "yes" || it == "true" } }; emptyList() }
            "/ip/hotspot/active/print" -> active.mapIndexed { i, a ->
                val base = (i + 1) * 40_000_000L
                re(*a.entries.map { it.key to it.value }.toTypedArray(),
                    "uptime" to listOf("2h14m", "1d3h12m", "47m")[i % 3], "session-time-left" to listOf("21h46m", "5d20h", "23h13m")[i % 3],
                    "idle-time" to "${t % 9}s", "bytes-in" to (base + t * 180_000L * (i + 1)).toString(),
                    "bytes-out" to (base * 9 + t * 1_900_000L * (i + 2)).toString(), "packets-in" to "12000", "packets-out" to "54000")
            }
            "/ip/hotspot/active/remove" -> { active.removeAll { it[".id"] == args[".id"] }; emptyList() }
            "/ip/hotspot/host/print" -> active.map { re("mac-address" to it["mac-address"]!!, "address" to it["address"]!!, "authorized" to "true") }
            "/ip/dhcp-server/lease/print" -> listOf(
                re("mac-address" to "3C:2E:FF:41:8A:10", "address" to "10.5.50.23", "host-name" to "Galaxy-A14"),
                re("mac-address" to "A4:50:46:12:CC:07", "address" to "10.5.50.31", "host-name" to "Redmi-Note-12"),
                re("mac-address" to "F0:99:BF:7A:31:2D", "address" to "10.5.50.40", "host-name" to "iPhone-de-Awa"),
            )
            "/interface/print" -> listOf(
                re(".id" to "*1", "name" to "ether1", "type" to "ether", "running" to "true", "rx-byte" to "981234567890", "tx-byte" to "123456789012"),
                re(".id" to "*2", "name" to "bridge-hotspot", "type" to "bridge", "running" to "true", "rx-byte" to "123456789012", "tx-byte" to "981234567890"),
                re(".id" to "*3", "name" to "wlan1", "type" to "wlan", "running" to "true", "rx-byte" to "9812345678", "tx-byte" to "98123456789"),
            )
            "/interface/monitor-traffic" -> {
                val w = Math.sin(t / 3.0)
                listOf(re("name" to args["interface"].orEmpty(),
                    "rx-bits-per-second" to ((6.5 + 3.5 * w) * 1_000_000).toLong().toString(),
                    "tx-bits-per-second" to ((1.4 + 0.8 * Math.cos(t / 2.0)) * 1_000_000).toLong().toString()))
            }
            "/log/print" -> listOf(
                re(".id" to "*L1", "time" to "13:58:02", "topics" to "hotspot,account,info,debug", "message" to "K7M4Q2 (10.5.50.23): logged in"),
                re(".id" to "*L2", "time" to "13:41:17", "topics" to "hotspot,info,debug", "message" to "HB9T6N (10.5.50.52): login failed: invalid password"),
                re(".id" to "*L3", "time" to "13:30:45", "topics" to "hotspot,account,info,debug", "message" to "QJ5D2M (10.5.50.18): logged out: session timeout"),
                re(".id" to "*L4", "time" to "12:02:11", "topics" to "system,info,account", "message" to "user admin logged in from 10.5.50.2 via api"),
                re(".id" to "*L5", "time" to "11:47:33", "topics" to "dhcp,info", "message" to "dhcp-hotspot assigned 10.5.50.40 to F0:99:BF:7A:31:2D"),
            )
            "/system/script/print" -> rows(scripts, query)
            "/system/script/add" -> { val id = "*S" + ids.incrementAndGet(); scripts += (mutableMapOf(".id" to id) + args).toMutableMap(); listOf(listOf("!done", "=ret=$id")) }
            "/system/script/set" -> { scripts.firstOrNull { it[".id"] == args[".id"] }?.putAll(args - ".id"); emptyList() }
            "/system/script/remove" -> { scripts.removeAll { it[".id"] == args[".id"] }; emptyList() }
            "/system/routerboard/print" -> listOf(re("routerboard" to "true", "model" to "RB952Ui-5ac2nD", "serial-number" to serial))
            "/ip/firewall/filter/print" -> filter.map { f -> re(*f.entries.map { it.key to it.value }.toTypedArray()) }
            "/ip/firewall/filter/add" -> {
                val id = "*" + (filter.size + 10)
                val rule = mutableMapOf(".id" to id, "dynamic" to "false") + args.filterKeys { it != "place-before" }
                val before = args["place-before"]?.let { b -> filter.indexOfFirst { it[".id"] == b } } ?: -1
                if (before >= 0) filter.add(before, rule.toMutableMap()) else filter.add(rule.toMutableMap())
                listOf(listOf("!done", "=ret=$id"))
            }
            "/ip/firewall/filter/enable" -> { filter.firstOrNull { it[".id"] == args[".id"] }?.put("disabled", "false"); emptyList() }
            "/ip/service/print" -> listOf(
                re(".id" to "*S1", "name" to "api", "port" to "8728", "address" to apiAddress, "disabled" to "false"),
                re(".id" to "*S2", "name" to "winbox", "port" to "8291", "address" to "", "disabled" to "false"),
                re(".id" to "*S3", "name" to "ftp", "port" to ftpServer.localPort.toString(), "address" to "", "disabled" to ftpDisabled.toString()),
            )
            "/ip/service/set" -> {
                if (args[".id"] == "*S1") args["address"]?.let { apiAddress = it }
                if (args[".id"] == "*S3") args["disabled"]?.let { ftpDisabled = it == "yes" || it == "true" }
                emptyList()
            }
            "/ip/cloud/print" -> listOf(re(*(listOf("ddns-enabled" to "auto", "status" to "updated", "public-address" to "41.203.12.7") +
                (if (bth) listOf("back-to-home-vpn" to bthState, "vpn-status" to (if (bthState == "enabled") "BTH VPN is ready (using relay)" else "BTH VPN is disabled"))
                else emptyList())).toTypedArray()))
            "/ip/cloud/set" -> {
                if (!bth && args.containsKey("back-to-home-vpn")) listOf(listOf("!trap", "=message=expected end of command (line 1 column 10)"))
                else { args["back-to-home-vpn"]?.let { bthState = it }; emptyList() }
            }
            "/ip/cloud/back-to-home-users/print" ->
                if (!bth) listOf(listOf("!trap", "=message=no such command prefix"))
                else bthUsers.map { u -> re(*u.entries.map { it.key to it.value }.toTypedArray()) }
            "/ip/cloud/back-to-home-users/add" -> {
                val id = "*B" + (bthUsers.size + 1)
                bthUsers += mapOf(".id" to id, "name" to args["name"].orEmpty(), "allow-lan" to (args["allow-lan"] ?: "no"), "comment" to args["comment"].orEmpty())
                listOf(listOf("!done", "=ret=$id"))
            }
            "/ip/cloud/back-to-home-users/remove" -> { bthUsers.removeAll { it[".id"] == args[".id"] }; emptyList() }
            "/ip/cloud/back-to-home-users/set" -> emptyList()
            "/ip/cloud/back-to-home-users/show-client-config" -> {
                val id = args["numbers"] ?: args[".id"]
                val n = bthUsers.indexOfFirst { it[".id"] == id }
                if (n < 0) listOf(listOf("!trap", "=message=no such item"))
                else listOf(re("wg-client-config" to "[Interface]\nPrivateKey = r0KGQVZAhOlOp85cHpX1sMBqU47fuYfVZz+x8TbMIUw=\n" +
                    "Address = 192.168.216.${n + 2}/32,fc00:0:0:216::${n + 2}/128\nDNS = 192.168.216.1,fc00:0:0:216::1\nMTU = 1420\n\n" +
                    "[Peer]\nPublicKey = 4SHa/414EPJPFOH67MnaMei/wNaY4SrlIqwvdp13whQ=\nAllowedIPs = 0.0.0.0/0, ::/0\n" +
                    "Endpoint = ab12cd34ef56.vpn.mynetname.net:15180\nPersistentKeepalive = 25\n"))
            }
            else -> emptyList()
        }
    }

    /** Lignes d'une liste, filtrées par les requêtes « ?clé=valeur ». */
    private fun rows(list: List<Map<String, String>>, query: Map<String, String>) =
        list.filter { m -> query.all { (k, v) -> m[k].orEmpty() == v } }.map { m -> listOf("!re") + m.map { "=${it.key}=${it.value}" } }

    /** Petit serveur FTP (mode passif) sur les mêmes fichiers. */
    private fun serveFtp() {
        thread(isDaemon = true) {
            while (!ftpServer.isClosed) {
                val c = runCatching { ftpServer.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    c.use {
                        val rd = c.getInputStream().bufferedReader(); val wr = c.getOutputStream()
                        fun say(t: String) { wr.write((t + "\r\n").toByteArray()); wr.flush() }
                        if (ftpDisabled) { say("421 Service not available"); return@use }
                        say("220 Mon Routeur FTP server (MikroTik 7.16.1) ready")
                        var u = ""; var logged = false; var pasv: ServerSocket? = null
                        runCatching {
                            while (true) {
                                val line = rd.readLine() ?: break
                                val cmd = line.substringBefore(' ').uppercase(); val arg = line.substringAfter(' ', "").trim()
                                val path = arg.trim('/')
                                when {
                                    cmd == "USER" -> { u = arg; say("331 Password required for $arg") }
                                    cmd == "PASS" -> if (u == user && arg == pass) { logged = true; ftpLogins.incrementAndGet(); say("230 User $u logged in") } else say("530 Login incorrect")
                                    cmd == "QUIT" -> { say("221 Closing"); break }
                                    !logged -> say("530 Please login with USER and PASS")
                                    cmd == "TYPE" -> say("200 Type set to I")
                                    cmd == "EPSV" -> { pasv = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")); say("229 Entering Extended Passive Mode (|||${pasv!!.localPort}|)") }
                                    cmd == "PASV" -> { pasv = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")); val p = pasv!!.localPort; say("227 Entering Passive Mode (127,0,0,1,${p / 256},${p % 256})") }
                                    cmd == "RETR" -> {
                                        val b = synchronized(this) { files[path] }
                                        if (b == null) { say("550 $path: No such file"); pasv?.close() }
                                        else { say("150 Opening BINARY mode data connection"); pasv!!.accept().use { d -> d.getOutputStream().write(b) }; pasv?.close(); say("226 Transfer complete") }
                                    }
                                    cmd == "STOR" -> {
                                        say("150 Opening BINARY mode data connection")
                                        val b = pasv!!.accept().use { d -> d.getInputStream().readBytes() }; pasv?.close()
                                        synchronized(this) { files[path] = b }
                                        say("226 Transfer complete")
                                    }
                                    cmd == "MKD" -> { synchronized(this) { if (!files.containsKey(path)) files[path] = null }; say("257 \"/$path\" created") }
                                    cmd == "DELE" -> { synchronized(this) { files.remove(path) }; say("250 DELE command successful") }
                                    else -> say("502 Command not implemented")
                                }
                            }
                        }
                        runCatching { pasv?.close() }
                    }
                }
            }
        }
    }

    fun start(): FakeRouterOs {
        serveFtp()
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val c = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    c.use {
                        val i = BufferedInputStream(c.getInputStream()); val o = BufferedOutputStream(c.getOutputStream())
                        runCatching {
                            while (true) {
                                val s = RouterOs.readSentence(i)
                                if (s.isEmpty()) continue
                                if (s[0] == "/login") {
                                    if ("=name=$user" in s && "=password=$pass" in s) RouterOs.writeSentence(o, listOf("!done"))
                                    else {
                                        RouterOs.writeSentence(o, listOf("!trap", "=message=invalid user name or password (6)"))
                                        RouterOs.writeSentence(o, listOf("!done"))
                                    }
                                    continue
                                }
                                val tag = s.firstOrNull { it.startsWith(".tag=") }
                                val rs = synchronized(this) { replies(s) }
                                for (r in rs) RouterOs.writeSentence(o, if (tag != null && r.first() != "!done") r + tag else r)
                                if (rs.none { it.firstOrNull() == "!done" }) RouterOs.writeSentence(o, listOf("!done"))
                            }
                        }
                    }
                }
            }
        }
        return this
    }

    override fun close() { runCatching { server.close() }; runCatching { ftpServer.close() } }

    companion object {
        /** login.html d'origine de RouterOS (simplifié), avec CHAP et md5.js. */
        val DEFAULT_LOGIN = """<html>
<head><title>mikrotik hotspot > login</title>
<meta http-equiv="Content-Type" content="text/html; charset=utf-8">
</head>
<body>
${'$'}(if chap-id)
<form name="sendin" action="${'$'}(link-login-only)" method="post">
<input type="hidden" name="username" /><input type="hidden" name="password" />
<input type="hidden" name="dst" value="${'$'}(link-orig)" /><input type="hidden" name="popup" value="true" />
</form>
<script type="text/javascript" src="/md5.js"></script>
<script type="text/javascript">
function doLogin() {
  document.sendin.username.value = document.login.username.value;
  document.sendin.password.value = hexMD5('${'$'}(chap-id)' + document.login.password.value + '${'$'}(chap-challenge)');
  document.sendin.submit();
  return false;
}
</script>
${'$'}(endif)
<h2>${'$'}(identity)</h2>
<p>Please log on to use the internet hotspot service</p>
<form name="login" action="${'$'}(link-login-only)" method="post" ${'$'}(if chap-id) onSubmit="return doLogin()" ${'$'}(endif)>
<input type="hidden" name="dst" value="${'$'}(link-orig)" /><input type="hidden" name="popup" value="true" />
login <input name="username" type="text" value="${'$'}(username)"/>
password <input name="password" type="password"/>
<input type="submit" value="OK" />
</form>
${'$'}(if error)<br /><div style="color: #FF8080; font-size: 14px">${'$'}(error)</div>${'$'}(endif)
</body>
</html>
"""
    }
}
