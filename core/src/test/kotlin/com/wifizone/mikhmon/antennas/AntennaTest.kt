package com.wifizone.mikhmon.antennas

import com.wifizone.mikhmon.RouterOs
import com.wifizone.mikhmon.testing.FakeRouterOs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class AntennaTest {
    @Test fun antennasAreRecognisedByWifiNameOrMac() {
        assertEquals(AntennaCatalog.COMFAST, AntennaCatalog.identify("COMFAST_3F2A_2G"))
        assertEquals(AntennaCatalog.COMFAST, AntennaCatalog.identify("Wifi-1A2B"))
        assertEquals(AntennaCatalog.WAVLINK, AntennaCatalog.identify("WAVLINK-N"))
        assertEquals(AntennaCatalog.WAVLINK, AntennaCatalog.identify("\"WAVLINK-AC\""))
        assertEquals(AntennaCatalog.MIKROTIK, AntennaCatalog.identify("MikroTik-4F2A1C"))
        assertEquals(AntennaCatalog.TENDA, AntennaCatalog.identify("Tenda_8A7C21"))
        assertEquals(AntennaCatalog.TPLINK, AntennaCatalog.identify("TP-LINK_A1B2C3"))
        assertEquals(AntennaCatalog.UBIQUITI, AntennaCatalog.identify("Liaison site 2", "24:a4:3c:11:22:33"))
        assertEquals(AntennaCatalog.MIKROTIK, AntennaCatalog.identify("Boutique", "D4-01-C3-AA-BB-CC"))
        assertNull(AntennaCatalog.identify("Wifi Zone Ouaga", "12:34:56:78:9A:BC"))
        assertEquals(listOf("192.168.2.1", "192.168.0.1"), AntennaCatalog.candidates(AntennaCatalog.TENDA, null).take(2))
        assertEquals("192.168.10.1", AntennaCatalog.candidates(AntennaCatalog.TENDA, "192.168.10.1").first())
        assertEquals("192.168.0.100", AntennaCatalog.staticIpFor("192.168.0.254"))
        assertEquals("192.168.1.101", AntennaCatalog.staticIpFor("192.168.1.100"))
        // Chaque marque : adresse, identifiants, au moins un mode, un chemin de réglage.
        AntennaCatalog.brands.forEach { b -> assertTrue(b.id, b.ips.isNotEmpty() && b.logins.isNotEmpty() && b.modes.isNotEmpty() && b.wifiSteps.isNotEmpty()) }
    }

    @Test fun webInterfaceTellsTheBrand() {
        assertEquals(AntennaCatalog.UBIQUITI, AntennaCatalog.fingerprint("<html><title>airOS</title><form action=\"/login.cgi\">"))
        assertEquals(AntennaCatalog.COMFAST, AntennaCatalog.fingerprint("<title>COMFAST Wireless</title>"))
        assertEquals(AntennaCatalog.MIKROTIK, AntennaCatalog.fingerprint("<title>RouterOS router configuration page</title>"))
        assertEquals(AntennaCatalog.WAVLINK, AntennaCatalog.fingerprint("server: lighttpd <div class=logo>WAVLINK</div>"))
        assertEquals(AntennaCatalog.TPLINK, AntennaCatalog.fingerprint("<title>TP-LINK</title> PharOS"))
        assertEquals(AntennaCatalog.OTHER, AntennaCatalog.fingerprint("<title>LuCI</title> OpenWrt"))
        assertNull(AntennaCatalog.fingerprint("<title>Bonjour</title>"))
    }

    /** Petite antenne simulée (HTTP) : page de connexion d'une Wavlink. */
    private fun fakeHttp(body: String, status: String = "200 OK", extra: String = ""): ServerSocket {
        val srv = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!srv.isClosed) {
                val c = runCatching { srv.accept() }.getOrNull() ?: break
                c.use {
                    val r = c.getInputStream().bufferedReader()
                    while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break }
                    c.getOutputStream().write("HTTP/1.1 $status\r\nServer: lighttpd\r\nContent-Type: text/html\r\n$extra\r\n$body".toByteArray())
                }
            }
        }
        return srv
    }

    @Test fun antennaPageIsReadAndRecognised() {
        fakeHttp("<html><head><title>WAVLINK</title></head><body><input type=password name=pwd></body></html>").use { srv ->
            val p = HttpProbe.probe("127.0.0.1", httpPort = srv.localPort, httpsPort = 1)!!
            assertEquals(200, p.status)
            assertEquals("WAVLINK", p.title)
            assertEquals("lighttpd", p.headers["server"])
            assertEquals(AntennaCatalog.WAVLINK, AntennaCatalog.fingerprint(p.text))
            assertEquals("http://127.0.0.1:${srv.localPort}/", p.url)
            assertTrue(HttpProbe.tcpOpen("127.0.0.1", srv.localPort))
        }
        assertTrue(HttpProbe.isPrivate("192.168.10.1") && HttpProbe.isPrivate("10.5.50.1") && HttpProbe.isPrivate("172.20.1.1"))
        assertTrue(!HttpProbe.isPrivate("8.8.8.8") && !HttpProbe.isPrivate("172.40.1.1"))
        try { HttpProbe.get("8.8.8.8", 443, true); fail() } catch (e: IllegalArgumentException) {}
    }

    @Test fun mikrotikAntennaIsConfiguredDirectly() {
        FakeRouterOs(radios = "wireless").start().use { fake ->
            RouterOs.connect("127.0.0.1", "admin", "secret", fake.port).use { r ->
                val radio = MikrotikRadio.radios(r).single()
                assertEquals(MikrotikRadio.Pkg.WIRELESS, radio.pkg)
                assertEquals("ap-bridge", radio.mode)
                assertEquals("MikroTik-4F2A1C", radio.ssid)
                val done = MikrotikRadio.apply(r, radio, AntennaMode.PTP_SLAVE, "Lien-Site2", "motdepasse123", "Antenne Site 2")
                assertEquals(3, done.size)
                val w = fake.wireless.single()
                assertEquals("station-bridge", w["mode"]); assertEquals("Lien-Site2", w["ssid"]); assertEquals(MikrotikRadio.PROFILE, w["security-profile"])
                val prof = fake.securityProfiles.single { it["name"] == MikrotikRadio.PROFILE }
                assertEquals("motdepasse123", prof["wpa2-pre-shared-key"]); assertEquals("dynamic-keys", prof["mode"])
                assertEquals("Antenne Site 2", fake.identity)
                // Deuxième passage : même profil, Wi-Fi ouvert.
                MikrotikRadio.apply(r, MikrotikRadio.radios(r).single(), AntennaMode.AP, "Wifi Zone", "")
                assertEquals(1, fake.securityProfiles.count { it["name"] == MikrotikRadio.PROFILE })
                assertEquals("none", fake.securityProfiles.single { it["name"] == MikrotikRadio.PROFILE }["mode"])
                assertEquals("ap-bridge", fake.wireless.single()["mode"])
                try { MikrotikRadio.apply(r, radio, AntennaMode.AP, "X", "court"); fail() } catch (e: IllegalArgumentException) {}
                try { MikrotikRadio.apply(r, radio, AntennaMode.REPEATER, "X", ""); fail() } catch (e: IllegalArgumentException) {}
            }
        }
        FakeRouterOs(radios = "wifi").start().use { fake ->
            RouterOs.connect("127.0.0.1", "admin", "secret", fake.port).use { r ->
                val radio = MikrotikRadio.radios(r).single()
                assertEquals(MikrotikRadio.Pkg.WIFI, radio.pkg)
                MikrotikRadio.apply(r, radio, AntennaMode.CLIENT, "Fournisseur", "12345678")
                val w = fake.wifi.single()
                assertEquals("station", w["configuration.mode"]); assertEquals("Fournisseur", w["configuration.ssid"])
                assertEquals("12345678", w["security.passphrase"]); assertEquals("wpa2-psk,wpa3-psk", w["security.authentication-types"])
            }
        }
    }

    @Test fun assistantScriptsAreWellFormed() {
        val fill = AntennaJs.fill("Wifi 'Zone' <Ouaga>", "clé\\secrète", AntennaMode.PTP_MASTER, AntennaCatalog.UBIQUITI)
        assertTrue(fill.contains("'Wifi \\'Zone\\' \\x3cOuaga\\x3e'"))
        assertTrue(fill.contains("'clé\\\\secrète'"))
        assertTrue(fill.contains("access point ptp"))
        assertTrue(!fill.contains("\\Q"))
        assertEquals("ap\\-bridge".replace("\\-", "-"), "ap-bridge")
        assertEquals("access point \\(ptp\\)", AntennaJs.jsEscape("access point (ptp)"))
        System.getenv("ANTENNA_JS")?.let { dir ->
            File(dir).mkdirs()
            File(dir, "inspect.js").writeText(AntennaJs.INSPECT)
            File(dir, "login-wavlink.js").writeText(AntennaJs.login("", "admin"))
            File(dir, "login-comfast.js").writeText(AntennaJs.login("admin", "admin"))
            AntennaMode.values().forEach { m -> File(dir, "fill-${m.name}.js").writeText(AntennaJs.fill("Wifi Zone", "motdepasse123", m, null)) }
            File(dir, "fill-ubnt-PTP_MASTER.js").writeText(AntennaJs.fill("Lien", "motdepasse123", AntennaMode.PTP_MASTER, AntennaCatalog.UBIQUITI))
        }
    }
}
