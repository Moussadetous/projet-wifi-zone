package com.wifizone.mikhmon

import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.util.Log
import com.wifizone.mikhmon.account.RouterLicence
import com.wifizone.mikhmon.account.RouterSlots
import com.wifizone.mikhmon.advanced.PortalDesign
import com.wifizone.mikhmon.advanced.Profiles
import com.wifizone.mikhmon.advanced.portals.PortalCatalog
import com.wifizone.mikhmon.advanced.portals.PortalMode
import com.wifizone.mikhmon.antennas.AntennaCatalog
import com.wifizone.mikhmon.antennas.AntennaJs
import com.wifizone.mikhmon.antennas.AntennaMode
import com.wifizone.mikhmon.antennas.AntennaWifi
import com.wifizone.mikhmon.ui.AntennaFlow
import com.wifizone.mikhmon.ui.AntennaWebHolder
import com.wifizone.mikhmon.ui.Antennas
import com.wifizone.mikhmon.remote.RemoteAccess
import com.wifizone.mikhmon.remote.RemotePlan
import com.wifizone.mikhmon.testing.FakeRouterOs
import com.wifizone.mikhmon.tickets.PaperFormat
import com.wifizone.mikhmon.tickets.PrintSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import java.time.LocalDate
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Parcours réel de l'application sur Android, avec un faux routeur et un compte simulé (sans réseau). */
@RunWith(AndroidJUnit4::class)
class UiFlowTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private var fake: FakeRouterOs? = null

    @Before fun init() {
        Services.init(ctx.applicationContext as android.app.Application)
        // Captures propres : pas de demande d'autorisation ni d'alerte système de l'émulateur par-dessus l'application.
        sh("pm grant ${ctx.packageName} android.permission.POST_NOTIFICATIONS")
        sh("settings put global hide_error_dialogs 1")
        sh("cmd statusbar collapse")
        // La publicité en grand de l'accès à distance n'est montrée qu'une fois : pas sur les autres captures.
        RemoteAccess.promoShown = true
        // Aucun routeur déjà enregistré pour l'accès à vie du compte de test.
        RouterLicence.seedForTests("awa@gmail.com", emptyList())
    }

    private fun sh(cmd: String) {
        val pfd = inst.uiAutomation.executeShellCommand(cmd)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }

    @After fun tearDown() {
        MikhmonServer.stop()
        fake?.close()
        Services.account.seedForTests(null)
    }

    private fun shot(name: String) {
        // Ferme une éventuelle alerte « … ne répond pas » de l'émulateur avant la capture.
        sh("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
        Thread.sleep(400)
        sh("screencap -p /data/local/tmp/mikhmon-$name.png")
    }

    private val referral = """{"enabled":true,"code":"K7M4Q2","goal":4,"months":1,"max":0,"valid":5,"pending":1,"progress":1,"rewarded":1,
        "children":[{"name":"Moussa","valid":true},{"name":"Fatou","valid":false},{"name":"Ibrahim","valid":true},{"name":"Awa","valid":true},
        {"name":"Salif","valid":true},{"name":"Aïcha","valid":true}],"referred_by":null,"can_use_code":true,"share_url":"https://mprodigital.shop/mikhmon"}"""

    private fun account(status: String, items: List<String> = emptyList(), days: Long = 5, pending: String? = null): String {
        val end = OffsetDateTime.now(ZoneOffset.UTC).plusDays(if (status == "trial") days else -1).withNano(0).toString()
        val pend = if (pending == null) "null" else "{\"item\":\"$pending\",\"item_name\":\"\",\"price\":4000,\"amount\":5000,\"at\":\"$end\"}"
        return """{"user":{"id":"u1","name":"Awa Traoré","email":"awa@gmail.com","balance":1000},
            "app":{"id":"mikhmon-droid","name":"Mikhmon Android","trial_days":7,"lifetime_price":4000,"item_price":1000,
              "item_prices":{"portail-palier-1":1000,"portail-palier-2":3000,"portail-palier-3":5000,"portail-palier-4":10000,"portail-palier-5":20000}},
            "license":{"status":"$status","trial_end":"$end","days_left":$days},
            "items":[${items.joinToString(",") { "\"$it\"" }}],
            "pending":$pend,
            "referral":$referral,
            "currency":"francs CFA"}"""
    }

    private fun routerReady() {
        val f = FakeRouterOs().start().also { fake = it }
        val store = SettingsStore(ctx)
        store.reset()
        store.save(MikhmonSettings("127.0.0.1", "admin", "secret", "Mon-Routeur", "Wifi Zone Ouaga", "wifi.zone", "F", "mikhmon", "Ui-Test-Pass", routerPort = f.port))
        Services.router.reset()
    }

    private fun open(screen: String?, wait: Long, name: String) {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (screen != null) i.putExtra("open", screen)
        ActivityScenario.launch<MainActivity>(i).use {
            Thread.sleep(wait)
            shot(name)
        }
    }

    // ------------------------------------------------------------------ navigateur de Mikhmon
    private fun findWeb(v: View?): WebView? {
        if (v is WebView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findWeb(v.getChildAt(i))?.let { return it }
        return null
    }

    /** Exécute [f] sur le fil de l'interface (obligatoire pour WebView) et renvoie son résultat. */
    private fun <T> ui(sc: ActivityScenario<MainActivity>, f: (MainActivity) -> T): T {
        val out = ArrayList<T>(1)
        sc.onActivity { out += f(it) }
        return out[0]
    }

    private fun js(sc: ActivityScenario<MainActivity>, web: WebView, code: String): String? {
        val latch = CountDownLatch(1)
        var out: String? = null
        sc.onActivity { web.evaluateJavascript(code) { r -> out = r; latch.countDown() } }
        latch.await(10, TimeUnit.SECONDS)
        return out
    }

    private fun until(timeoutMs: Long, what: String, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (runCatching(cond).getOrDefault(false)) return
            Thread.sleep(300)
        }
        fail("Délai dépassé : $what\n${MikhmonServer.report()}")
    }

    /**
     * Les boutons d'impression de Mikhmon (« QR », puis le bouton « Premium » ajouté par l'application) ouvrent le
     * générateur de l'application, avec aperçu, au lieu d'une page blanche sans impression. Au retour, la même page
     * de Mikhmon est toujours là.
     */
    @Test fun mikhmonPrintButtonsOpenTheGenerator() {
        routerReady()
        Services.account.seedForTests(account("trial", listOf("tpl-carte-saphir")))
        Services.design.lastPremium = "tpl-carte-saphir"
        Services.design.savePrint("mk-qr", PrintSettings(PaperFormat.A4, perPage = 40))
        Services.design.savePrint("tpl-carte-saphir", PrintSettings(PaperFormat.A4, perPage = 24))
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("open", "mikhmon")
        ActivityScenario.launch<MainActivity>(i).use { sc ->
            until(90_000, "serveur Mikhmon") { MikhmonServer.state is MikhmonServer.State.Ready }
            val port = (MikhmonServer.state as MikhmonServer.State.Ready).port
            until(30_000, "navigateur Mikhmon") { ui(sc) { findWeb(it.window.decorView) } != null }
            val web = ui(sc) { findWeb(it.window.decorView)!! }
            // Connexion automatique, puis tableau de bord du routeur.
            until(90_000, "tableau de bord de Mikhmon") { ui(sc) { web.url.orEmpty().contains("/?session=") && web.progress == 100 } }

            val comment = Uri.encode("vc-517-11.17.26-Promo samedi")
            sc.onActivity { web.loadUrl("http://127.0.0.1:$port/?hotspot=users&comment=$comment&session=Mon-Routeur") }
            until(60_000, "bouton « Premium » dans la liste des utilisateurs") { js(sc, web, "!!document.getElementById('mkd-premium')") == "true" }
            Thread.sleep(1500)
            shot("11-mikhmon-utilisateurs")

            // Bouton « QR » de Mikhmon.
            sc.onActivity { web.evaluateJavascript("printV('qr','yes')", null) }
            until(15_000, "générateur ouvert par le bouton QR") { ui(sc) { !web.isAttachedToWindow } }
            assertFalse("Mikhmon ne doit plus ouvrir sa page d'impression", ui(sc) { web.url.orEmpty() }.contains("voucher/print.php"))
            Thread.sleep(7000)
            shot("12-impression-mikhmon-qr")

            // Retour : la même page de Mikhmon, sans rechargement.
            sc.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            until(15_000, "retour dans Mikhmon") { ui(sc) { web.isAttachedToWindow } }
            assertTrue(ui(sc) { web.url.orEmpty() }.contains("hotspot=users"))

            // Bouton « Premium » ajouté dans Mikhmon : même lot, modèles premium.
            sc.onActivity { web.evaluateJavascript("document.getElementById('mkd-premium').click()", null) }
            until(15_000, "générateur ouvert par le bouton Premium") { ui(sc) { !web.isAttachedToWindow } }
            Thread.sleep(7000)
            shot("13-impression-premium")
        }
    }

    /** Stock par profil, puis impression de tout un profil à 100 tickets par feuille. */
    @Test fun profileStockAndDenseSheet() {
        routerReady()
        Services.account.seedForTests(account("trial"))
        Services.design.templateId = "mk-small"
        Services.design.savePrint("mk-small", PrintSettings(PaperFormat.A4, perPage = 100))
        open("tickets", 6000, "14-tickets-stock")
        open("profil:1jour", 9000, "15-impression-profil-100")
    }

    /**
     * Accès à distance (Back To Home) : publicité en premier plan (routeur compatible, accès pas encore pris), écran
     * dédié, activation sur le routeur, puis vrai tunnel WireGuard (bibliothèque et service VPN d'Android).
     */
    @Test fun remoteAccess() {
        routerReady()
        Services.account.seedForTests(account("trial"))
        runBlocking { RemoteAccess.refreshSupport() }
        assertTrue("Le faux routeur (RouterOS 7.16) propose Back To Home", RemoteAccess.support.value?.supported == true)
        RemoteAccess.promoShown = false
        open(null, 7000, "16-acces-distance-pub")

        // Accès payé (article « distance-AAAAMMJJ ») : il s'active tout seul sur le routeur, sans bouton,
        // puis l'application propose l'autorisation VPN d'Android (dernière étape).
        Services.account.seedForTests(account("trial", listOf(RemotePlan.item(LocalDate.now()))))
        assertTrue(RemoteAccess.paid)
        val auto = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("open", "distance")
        ActivityScenario.launch<MainActivity>(auto).use {
            until(30_000, "activation automatique après l'achat") { RemoteAccess.configured.value }
            Thread.sleep(2500)
            shot("17-activation-automatique")
        }
        RemoteAccess.askPermission.value = false
        val c = RemoteAccess.config()!!
        assertEquals("192.168.216.1", c.routerAddress)
        open("distance", 5000, "18-acces-distance-actif")

        // Vrai tunnel WireGuard (sans routeur au bout) : autorisation VPN accordée par le test.
        sh("appops set ${ctx.packageName} ACTIVATE_VPN allow")
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(i).use {
            Thread.sleep(2000)
            if (RemoteAccess.permissionIntent() == null) {
                RemoteAccess.importConfig(c.copy(endpoint = "127.0.0.1:51820").text())
                RemoteAccess.ensureUp(SettingsStore(ctx).load()!!)
                assertTrue("Tunnel WireGuard ouvert", RemoteAccess.up.value)
                // Sur le Wi-Fi du routeur, une connexion passée par le tunnel doit être refaite en direct (plus rapide).
                val st = SettingsStore(ctx).load()!!
                assertTrue(RemoteAccess.modeChanged(st, viaTunnel = true))
                assertFalse(RemoteAccess.modeChanged(st, viaTunnel = false))
                // Le tunnel (VPN) n'est jamais pris pour le Wi-Fi du routeur.
                val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
                WifiNetwork.detect(ctx).network?.let { n ->
                    assertFalse(cm.getNetworkCapabilities(n)!!.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN))
                }
                Thread.sleep(1500)
                RemoteAccess.down()
                assertFalse(RemoteAccess.up.value)
                Log.i("UiFlowTest", "Tunnel WireGuard : ouverture et fermeture réussies")
                // Diagnostic complet (pas de vrai routeur au bout : le relais ne répond pas, et il doit le dire).
                val steps = runBlocking { RemoteAccess.diagnose() }
                Log.i("UiFlowTest", "Diagnostic :\n" + RemoteAccess.report(steps))
                assertTrue(steps.any { it.title == "Tunnel WireGuard" && it.ok == true })
                assertTrue(steps.any { it.title == "Réponse du routeur par le relais" && it.ok == false })
            } else Log.w("UiFlowTest", "Autorisation VPN non accordée par appops : test du tunnel ignoré")
        }
        runBlocking { RemoteAccess.deactivate() }
        assertFalse(RemoteAccess.configured.value)
    }

    /**
     * Paiement de l'accès à vie commencé puis abandonné (en attente 48 h sur la boutique) : les autres achats gardent
     * leur bouton de paiement ; « J'ai payé : vérifier » n'apparaît que sous l'article concerné. Taille du code à 160 %.
     */
    @Test fun paymentButtonsWithPendingPayment() {
        routerReady()
        Services.account.seedForTests(account("trial", listOf("tpl-carte-saphir"), pending = "lifetime"))
        Services.design.lastPremium = "tpl-aurore"
        Services.design.saveOptions("tpl-aurore", com.wifizone.mikhmon.tickets.TicketOptions(codeScale = 1.6f))
        Services.design.savePrint("tpl-aurore", PrintSettings(PaperFormat.A4, perPage = 10))
        open("studio", 8000, "19-modele-a-payer-code-160")
        open("compte", 4000, "20-paiement-en-attente")
    }

    /** Parrainage : code, partage de l'application, 4 amis = 1 mois, filleuls, saisie du code d'un parrain. */
    @Test fun referral() {
        routerReady()
        Services.account.seedForTests(account("lifetime"))
        open("parrainage", 3500, "21-parrainage")
        open(null, 5000, "22-accueil-parrainage")
    }

    /**
     * Onglet « Avancé » : sans accès à vie, tout est visible mais verrouillé ; avec, portail captif (lu et écrit par
     * FTP, service refermé ensuite), aperçu, portail tout prêt, nouveau profil, zone danger et retour au premier constat.
     */
    @Test fun advancedSettings() {
        routerReady()
        val f = fake!!
        Services.advanced.resetRouter()
        Services.account.seedForTests(account("trial"))
        open("avance", 9000, "23-avance-lecture-seule")
        val first = runBlocking { Services.advanced.constatInfo() }
        assertTrue("premier constat pris dès la première ouverture", first?.portalOk == true)
        assertEquals(4, first!!.profiles)
        assertTrue("FTP refermé après la lecture", f.ftpDisabled)

        Services.account.seedForTests(account("lifetime"))
        open("avance", 7000, "24-avance")
        open("avance:page:login.html", 5000, "25-portail-apercu")
        open("avance:modele", 6000, "26-portail-tout-pret")
        runBlocking { Services.advanced.save("login.html", PortalDesign.login(PortalDesign.Design("Wifi Zone Ouaga", phone = "+226 70 00 00 00")).toByteArray()) }
        assertTrue(String(f.files["hotspot/login.html"]!!).contains("Wifi Zone Ouaga"))
        assertEquals(1, runBlocking { Services.advanced.versions("login.html") }.size)
        open("avance:page:login.html", 5000, "27-portail-installe")
        open("avance:profil", 3000, "28-nouveau-profil")
        runBlocking { Services.advanced.createProfile(Profiles.NewProfile("2 heures", 200, 250, "2h", "1M/2M")) }
        assertTrue(f.profiles.any { it["name"] == "2-heures" })
        open("avance:danger:supprimer:semaine", 6000, "29-zone-danger-supprimer")
        open("avance:danger:constat", 6000, "30-premier-constat")
        val changes = runBlocking { Services.advanced.restoreConstat(portal = true, profiles = true) }
        Log.i("UiFlowTest", "Retour au premier constat : $changes")
        assertTrue(f.profiles.none { it["name"] == "2-heures" })
        assertEquals(com.wifizone.mikhmon.testing.FakeRouterOs.DEFAULT_LOGIN, String(f.files["hotspot/login.html"]!!))
        assertTrue(f.ftpDisabled)
    }

    /**
     * Modèles de portail : accueil en tuiles, galerie par paliers, aperçu d'un modèle débloqué et d'un modèle à débloquer,
     * « Mes informations », puis installation automatique (tarifs des profils, mode de connexion compris tout seul).
     */
    @Test fun portalTemplates() {
        routerReady()
        val f = fake!!
        Services.advanced.resetRouter()
        Services.account.seedForTests(account("lifetime", listOf("portail-palier-2")))
        open("avance", 8000, "33-avance-accueil")
        open("avance:modeles", 6000, "34-modeles-galerie")
        open("avance:modele:kente", 7000, "35-modele-kente")
        open("avance:modele:elite", 7000, "36-modele-elite-a-debloquer")
        open("avance:infos", 5000, "37-mes-informations")
        val prep = runBlocking { Services.advanced.prepare() }
        assertEquals("Tickets Mikhmon code = mot de passe", PortalMode.CODE, prep.data.mode)
        assertEquals(listOf("1 jour", "1 semaine", "1 mois"), prep.data.plans.map { it.fr })
        assertEquals("2 500 F", prep.data.plans[1].price)
        val kente = PortalCatalog.find("kente")!!
        val written = runBlocking { Services.advanced.install(kente, prep.data.copy(phone = "+226 70 00 00 00", info = listOf("Boutique Awa, marché central")), "226") }
        assertEquals(listOf("login.html", "alogin.html"), written)
        val login = String(f.files["hotspot/login.html"]!!)
        assertTrue(login.contains("Boutique Awa") && login.contains("var M='code'") && login.contains("2 500 F"))
        assertTrue(String(f.files["hotspot/alogin.html"]!!).contains("Connexion réussie"))
        assertTrue("FTP refermé", f.ftpDisabled)
        assertEquals("kente", Services.advanced.infos.installed()?.first)
        open("avance", 5000, "38-avance-modele-installe")
    }

    /** Fausse antenne Wavlink (interface web) : page de connexion (mot de passe admin), puis assistant. */
    private class FakeAntennaWeb : java.io.Closeable {
        private val srv = java.net.ServerSocket(0, 20, java.net.InetAddress.getByName("127.0.0.1"))
        val port get() = srv.localPort
        private val login = "<html><head><title>WAVLINK</title><meta name=viewport content='width=device-width'></head><body style='font-family:sans-serif;padding:20px'>" +
            "<h2>WAVLINK</h2><p>Login Password</p><input type='password' id='pwd' placeholder='Password'><br><br>" +
            "<button type='button' onclick=\"if(document.getElementById('pwd').value=='admin'){location='/wizard.html'}\">Login</button></body></html>"
        private val wizard = "<html><head><title>WAVLINK Setup Wizard</title><meta name=viewport content='width=device-width'></head><body style='font-family:sans-serif;padding:20px'>" +
            "<h2>Setup Wizard</h2><div><label><input type='radio' name='mode' value='repeater'>Repeater Mode</label><br><label><input type='radio' name='mode' value='ap' checked>AP Mode</label><br>" +
            "<label><input type='radio' name='mode' value='wisp'>WISP Mode</label></div><p>Wi-Fi Name (SSID)</p><input id='wifi_name' type='text'>" +
            "<p>Wi-Fi Password</p><input id='wifi_pwd' type='password'><br><br><button>Apply</button></body></html>"
        fun start(): FakeAntennaWeb {
            kotlin.concurrent.thread(isDaemon = true) {
                while (!srv.isClosed) {
                    val c = runCatching { srv.accept() }.getOrNull() ?: break
                    kotlin.concurrent.thread(isDaemon = true) {
                        c.use {
                            val r = c.getInputStream().bufferedReader()
                            val first = r.readLine().orEmpty()
                            while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break }
                            val body = if (first.contains("/wizard")) wizard else login
                            val bytes = body.toByteArray()
                            c.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray() + bytes)
                        }
                    }
                }
            }
            return this
        }
        override fun close() { runCatching { srv.close() } }
    }

    /**
     * Configuration d'antenne : Wi-Fi alentour (simulés), réglage direct d'une antenne MikroTik par l'API, puis
     * assistant dans l'interface web d'une Wavlink (connexion automatique avec « admin », remplissage des champs).
     */
    @Test fun antennaSetup() {
        routerReady()
        Services.account.seedForTests(account("lifetime"))
        AntennaWifi.testScan = listOf(
            AntennaWifi.Seen("COMFAST_3F2A_2G", "40:A5:EF:12:34:56", -47, 2437, false, AntennaCatalog.COMFAST),
            AntennaWifi.Seen("MikroTik-4F2A1C", "D4:01:C3:4F:2A:1C", -52, 2462, false, AntennaCatalog.MIKROTIK),
            AntennaWifi.Seen("WAVLINK-N", "02:11:22:33:44:55", -58, 2412, false, AntennaCatalog.WAVLINK),
            AntennaWifi.Seen("Tenda_8A7C21", "C8:3A:35:8A:7C:21", -71, 5180, true, AntennaCatalog.TENDA),
            AntennaWifi.Seen("Wifi Zone Ouaga", "02:AA:BB:CC:DD:EE", -40, 2437, true, null),
            AntennaWifi.Seen("Orange-4G-B2F1", "02:12:34:56:78:9A", -80, 2412, true, null))
        Antennas.flow.reset(); Antennas.flow.seen = null
        open("antenne", 6000, "39-antennes-recherche")

        // Antenne MikroTik (nouveau paquet Wi-Fi) : réglage direct.
        val ant = FakeRouterOs(radios = "wifi").start()
        try {
            val link = AntennaWifi.Link(null, "MikroTik-4F2A1C", "127.0.0.1", "127.0.0.1", { java.net.Socket() }, httpPort = 1, apiPort = ant.port)
            AntennaWifi.testLink = link
            val f = Antennas.flow
            f.reset(); f.brand = AntennaCatalog.MIKROTIK
            runBlocking { Antennas.probe(link) }
            assertTrue("antenne MikroTik reconnue par son API", f.found?.api == true)
            f.ssid = "Wifi Zone Ouaga"; f.key = "motdepasse123"; f.mode = AntennaMode.AP; f.identity = "Antenne marché"; f.pass = "secret"
            f.step = AntennaFlow.Step.CONFIG
            open("antenne", 4000, "40-antenne-mikrotik-reglages")
            val done = runBlocking { Antennas.applyMikrotik() }
            Log.i("UiFlowTest", "Antenne MikroTik : $done")
            val w = ant.wifi.single()
            assertEquals("ap", w["configuration.mode"]); assertEquals("Wifi Zone Ouaga", w["configuration.ssid"]); assertEquals("motdepasse123", w["security.passphrase"])
            assertEquals("Antenne marché", ant.identity)
            f.done = done; f.step = AntennaFlow.Step.DONE
            open("antenne", 3000, "41-antenne-mikrotik-reglee")
        } finally { ant.close() }

        // Wavlink : assistant dans son interface.
        val web = FakeAntennaWeb().start()
        try {
            val link = AntennaWifi.Link(null, "WAVLINK-N", "127.0.0.1", "127.0.0.1", { java.net.Socket() }, httpPort = web.port, apiPort = 1)
            AntennaWifi.testLink = link
            val f = Antennas.flow
            f.reset(); f.brand = AntennaCatalog.WAVLINK
            runBlocking { Antennas.probe(link) }
            assertEquals(AntennaCatalog.WAVLINK, f.found?.brand)
            f.ssid = "Wifi Zone Ouaga"; f.key = "motdepasse123"; f.mode = AntennaMode.REPEATER; f.step = AntennaFlow.Step.CONFIG
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("open", "antenne:web")
            ActivityScenario.launch<MainActivity>(i).use { sc ->
                until(40_000, "connexion automatique à la Wavlink (mot de passe d'usine)") { ui(sc) { AntennaWebHolder.web?.url.orEmpty().contains("wizard") } }
                Thread.sleep(1500)
                val wv = ui(sc) { AntennaWebHolder.web!! }
                val r = js(sc, wv, AntennaJs.fill(f.ssid, f.key, f.mode, AntennaCatalog.WAVLINK))
                Log.i("UiFlowTest", "Remplissage Wavlink : $r")
                assertEquals("\"Wifi Zone Ouaga\"", js(sc, wv, "document.getElementById('wifi_name').value"))
                assertEquals("\"motdepasse123\"", js(sc, wv, "document.getElementById('wifi_pwd').value"))
                assertEquals("true", js(sc, wv, "document.querySelector('input[value=repeater]').checked"))
                Thread.sleep(800)
                shot("42-antenne-assistant")
            }
        } finally {
            web.close(); AntennaWifi.testLink = null; AntennaWifi.testScan = null; Antennas.flow.reset()
        }
    }

    /** Pages du portail : import d'un portail .zip (avec image), puis « Revenir à l'état d'avant » (seulement cette opération). */
    @Test fun portalImportAndUndo() {
        routerReady()
        val f = fake!!
        Services.advanced.resetRouter()
        Services.account.seedForTests(account("lifetime"))
        runBlocking { Services.advanced.load().getOrThrow() }
        val bos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(bos).use { z ->
            fun add(n: String, b: ByteArray) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(b); z.closeEntry() }
            add("mon-portail/login.html", PortalDesign.login(PortalDesign.Design("Portail importé")).toByteArray())
            add("mon-portail/img/fond.png", ByteArray(2048) { 7 })
        }
        val files = com.wifizone.mikhmon.advanced.PortalCopy.unzip(bos.toByteArray())
        runBlocking { Services.advanced.saveAll(files, "Import de « mon-portail.zip »") }
        assertTrue(String(f.files["hotspot/login.html"]!!).contains("Portail importé"))
        assertTrue(f.files.containsKey("hotspot/img/fond.png"))
        open("avance:pages", 5000, "43-pages-import-export")
        open("avance:page:login.html", 5000, "44-page-exporter-importer")
        val undone = runBlocking { Services.advanced.undoLast() }
        Log.i("UiFlowTest", "Annulation : $undone")
        assertEquals(com.wifizone.mikhmon.testing.FakeRouterOs.DEFAULT_LOGIN, String(f.files["hotspot/login.html"]!!))
        assertFalse("image ajoutée par l'import supprimée", f.files.containsKey("hotspot/img/fond.png"))
        assertTrue(f.ftpDisabled)
    }

    /** Accès à vie : 3 routeurs au plus ; le 4e est refusé, un routeur retiré libère sa place au bout de 30 jours. */
    @Test fun lifetimeRouterLimit() {
        routerReady()
        Services.account.seedForTests(account("lifetime"))
        val t0 = System.currentTimeMillis() - 40L * 86_400_000L
        RouterLicence.seedForTests("awa@gmail.com", listOf(
            RouterSlots.Slot("a1a1a1a1a1a1a1a1", "Boutique · hAP ax²", t0),
            RouterSlots.Slot("b2b2b2b2b2b2b2b2", "Maison · hAP ac²", t0 + 86_400_000L),
            RouterSlots.Slot("c3c3c3c3c3c3c3c3", "Cyber · RB951Ui", t0 + 2 * 86_400_000L)))
        open(null, 6000, "31-trois-routeurs-maximum")
        assertNotNull("4e routeur refusé", RouterLicence.refused.value)
        runBlocking { RouterLicence.free("a1a1a1a1a1a1a1a1") }
        assertNotNull("place libre dans 30 jours", RouterLicence.refused.value?.freeAt)
        // La liste est aussi gardée sur le routeur (script qui ne fait rien).
        assertTrue(fake!!.scripts.any { it["name"] == RouterSlots.SCRIPT })
        // Liste effacée partout (téléphone et routeur) : le routeur est de nouveau accepté.
        fake!!.scripts.removeAll { it["name"] == RouterSlots.SCRIPT }
        RouterLicence.seedForTests("awa@gmail.com", emptyList())
        runBlocking { RouterLicence.check() }
        assertNull(RouterLicence.refused.value)
        open("compte", 3500, "32-compte-mes-routeurs")
    }

    @Test fun setupScreen() {
        SettingsStore(ctx).reset()
        Services.account.seedForTests(null)
        open(null, 2500, "01-configuration")
    }

    @Test fun loginAndPaywall() {
        routerReady()
        Services.account.seedForTests(null)
        open(null, 3000, "02-connexion-compte")
        Services.account.seedForTests(account("expired"))
        open(null, 3000, "03-essai-termine")
    }

    @Test fun mainScreens() {
        routerReady()
        Services.design.templateId = "tpl-carte-saphir"
        Services.account.seedForTests(account("trial", listOf("tpl-carte-saphir", "tpl-neon-cyan")))
        open(null, 6000, "04-accueil")
        open("clients", 7000, "05-clients")
        open("trafic", 9000, "06-trafic")
        open("tickets", 5000, "07-tickets")
        open("journal", 4000, "08-journal")
        open("studio", 7000, "09-studio")
        open("compte", 3000, "10-compte")
    }
}
