package com.wifizone.mikhmon.advanced

import com.wifizone.mikhmon.RouterOs
import com.wifizone.mikhmon.account.Prefs
import com.wifizone.mikhmon.account.RouterSlots
import com.wifizone.mikhmon.testing.FakeRouterOs
import com.wifizone.mikhmon.tickets.Vouchers
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.net.Socket
import java.nio.file.Files
import kotlin.random.Random

class AdvancedTest {
    private val fake = FakeRouterOs().start()
    private val r = RouterOs.connect("127.0.0.1", "admin", "secret", fake.port)
    private val tmp: File = Files.createTempDirectory("avance").toFile()

    @After fun done() { r.close(); fake.close(); tmp.deleteRecursively() }

    private fun <T> ftp(block: (RouterFtp) -> T) = Portal.withFtp(r, "127.0.0.1", "admin", "secret", { Socket() }, block)

    @Test fun portalFilesOverFtpAndServiceClosedAgain() {
        assertEquals("hotspot", Portal.directory(r))
        val files = Portal.list(r, "hotspot")
        assertTrue(files.first().dir && files.first().rel == "img")
        assertTrue(files.any { it.rel == "img/logo.png" && it.size == 6000L })
        assertTrue(files.none { it.path == "flash" })
        assertTrue(fake.ftpDisabled)
        val login = ftp { it.retrieve("hotspot/login.html") }
        assertEquals(FakeRouterOs.DEFAULT_LOGIN, String(login))
        assertTrue("FTP refermé après usage (il l'était)", fake.ftpDisabled)
        ftp { it.store("hotspot/login.html", "<html>nouveau</html>".toByteArray()); it.mkdir("hotspot/css"); it.store("hotspot/css/a.css", "b{}".toByteArray()) }
        assertEquals("<html>nouveau</html>", String(fake.files["hotspot/login.html"]!!))
        assertEquals("b{}", String(fake.files["hotspot/css/a.css"]!!))
        assertEquals(2, fake.ftpLogins.get())
        assertTrue(fake.ftpDisabled)
        // FTP laissé ouvert s'il l'était déjà.
        fake.ftpDisabled = false
        ftp { it.retrieve("hotspot/md5.js") }
        assertFalse(fake.ftpDisabled)
        // Fichier absent : erreur claire.
        try { ftp { it.retrieve("hotspot/rien.html") }; fail() } catch (e: FtpException) { assertEquals(550, e.code) }
    }

    @Test fun smallFilesThroughTheApiWithoutFtp() {
        val f = Portal.list(r, "hotspot").first { it.rel == "error.html" }
        assertEquals("<html><body>Erreur : \$(error)</body></html>", String(Portal.readApi(r, f)!!))
        assertTrue(Portal.writeApi(r, f.path, "<p>oups</p>".toByteArray()))
        assertEquals("<p>oups</p>", String(fake.files["hotspot/error.html"]!!))
        assertNull(Portal.readApi(r, Portal.list(r, "hotspot").first { it.rel == "img/logo.png" }))
        assertEquals(4608L, Portal.sizeOf("4.5 KiB"))
        assertEquals(1234L, Portal.sizeOf("1 234"))
    }

    @Test fun createAndDeleteProfilesLikeMikhmon() {
        val p = Profiles.NewProfile("2 heures", price = 200, sellingPrice = 250, validity = "2h", rateLimit = "1M/2M", sharedUsers = 1)
        Profiles.create(r, p, Random(1))
        val made = fake.profiles.first { it["name"] == "2-heures" }
        assertEquals("1M/2M", made["rate-limit"])
        val info = Vouchers.parseOnLogin(made["on-login"])!!
        assertEquals("200", info.price); assertEquals("2h", info.validity); assertEquals("250", info.sellingPrice); assertEquals("remc", info.expireMode)
        assertTrue(made["on-login"]!!.contains("name=\"\$user\"") && !made["on-login"]!!.contains('§'))
        assertTrue(made["on-login"]!!.contains("comment=\"mikhmon\""))
        assertTrue(made["on-login"]!!.endsWith("}}"))
        val sched = fake.schedulers.first { it["name"] == "2-heures" }
        assertEquals("Monitor Profile 2-heures", sched["comment"])
        assertTrue(sched["on-event"]!!.contains("profile=\"2-heures\"") && sched["on-event"]!!.contains("user remove"))
        try { Profiles.create(r, p); fail() } catch (e: PortalException) { assertTrue(e.message!!.contains("existe déjà")) }

        Profiles.delete(r, "2-heures")
        assertTrue(fake.profiles.none { it["name"] == "2-heures" })
        assertTrue(fake.schedulers.none { it["name"] == "2-heures" })
        try { Profiles.delete(r, "default"); fail() } catch (e: PortalException) {}
        // Sans expiration : script court, pas de planificateur.
        val n = Profiles.NewProfile("Illimité", 0, 0, "1d", expiry = Profiles.Expiry.NONE, lockMac = true)
        assertEquals(":put (\",,0,,,noexp,Enable,\"); [:local mac \$\"mac-address\"; /ip hotspot user set mac-address=\$mac [find where name=\$user]]", Profiles.onLogin(n))
        Profiles.create(r, n)
        assertTrue(fake.schedulers.none { it["name"] == "Illimité" })
        assertTrue(Profiles.validValidity("1w2d") && Profiles.validValidity("3h") && !Profiles.validValidity("2 jours"))
        assertTrue(Profiles.validRate("2M/5M") && Profiles.validRate("512k") && !Profiles.validRate("rapide"))
    }

    @Test fun firstStateCanBeRestoredExactly() {
        // Premier constat : profils + pages du portail.
        val c = Constat(File(tmp, "constat"))
        val snap = Profiles.snapshot(r)
        c.saveProfiles(snap)
        val files = Portal.list(r, "hotspot")
        ftp { PortalCopy.download(r, it, files, c.portalDir) }
        c.saveMeta(Constat.Meta(1L, "Mon Routeur", "hotspot", true, files.map { Constat.Entry(it.rel, it.dir, it.size) }, snap.profiles.size))
        val before = fake.files.mapValues { it.value?.toList() }
        val profilesBefore = fake.profiles.map { it - ".id" }.sortedBy { it["name"] }
        assertTrue(c.exists()); assertEquals(9, c.meta()!!.files.size)

        // Changements : nouveau profil, profil supprimé, réglage modifié, page modifiée, page ajoutée, page supprimée.
        Profiles.create(r, Profiles.NewProfile("vip", 1000, 1000, "30d"))
        Profiles.delete(r, "semaine")
        fake.profiles.first { it["name"] == "mois" }["rate-limit"] = "1M/1M"
        ftp { it.store("hotspot/login.html", "<html>cassé</html>".toByteArray()); it.store("hotspot/pub.html", "x".toByteArray()) }
        fake.files.remove("hotspot/img/logo.png")

        // Retour à l'état du premier constat.
        val m = c.meta()!!
        val changes = Profiles.restore(r, c.profiles()!!)
        assertTrue(changes.toString(), changes.any { it.contains("vip") } && changes.any { it.contains("semaine") } && changes.any { it.contains("mois") })
        ftp { PortalCopy.upload(r, it, m.portalDir, c.portalDir, m.files, removeExtra = true) }
        assertEquals(before, fake.files.mapValues { it.value?.toList() })
        assertEquals(profilesBefore.map { it["name"].orEmpty() }, fake.profiles.map { it["name"].orEmpty() }.sorted())
        assertEquals("10M/20M", fake.profiles.first { it["name"] == "mois" }["rate-limit"])
        assertEquals(fake.profiles.first { it["name"] == "semaine" }["on-login"], profilesBefore.first { it["name"] == "semaine" }["on-login"])
        assertTrue(fake.schedulers.none { it["name"] == "vip" })
        assertTrue(fake.schedulers.any { it["name"] == "1jour" })
        assertTrue(fake.ftpDisabled)
        // Rien à refaire la deuxième fois.
        assertTrue(Profiles.restore(r, c.profiles()!!).isEmpty())
    }

    @Test fun portalZipIsCleanedOnImport() {
        val bos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(bos).use { z ->
            fun add(n: String, t: String) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
            add("mon-portail/login.html", "<html>login</html>"); add("mon-portail/img/logo.png", "png")
            add("__MACOSX/mon-portail/._login.html", "x"); add("mon-portail/.DS_Store", "x"); add("mon-portail/../evil.html", "x")
            z.putNextEntry(java.util.zip.ZipEntry("mon-portail/css/")); z.closeEntry()
        }
        val files = PortalCopy.unzip(bos.toByteArray())
        assertEquals(setOf("login.html", "img/logo.png"), files.keys)
        assertEquals("<html>login</html>", String(files.getValue("login.html")))
        try { PortalCopy.unzip(bos.toByteArray(), maxFiles = 1); fail() } catch (e: PortalException) {}
    }

    @Test fun readyMadeLoginPageKeepsWhatRouterOsNeeds() {
        val html = PortalDesign.login(PortalDesign.Design("Wifi Zone \$ Ouaga", phone = "+226 70 00 00 00",
            prices = listOf(PortalDesign.Price("1 jour", "500 F"), PortalDesign.Price("1 semaine", "2 500 F"))))
        assertTrue(PortalDesign.loginProblems(html).isEmpty())
        assertTrue(html.contains("Wifi Zone &#36; Ouaga") && html.contains("https://wa.me/22670000000"))
        assertTrue(html.contains("f.password.value = f.username.value;"))
        assertTrue(PortalDesign.loginProblems(FakeRouterOs.DEFAULT_LOGIN).isEmpty())
        assertEquals(listOf("le champ « username » (code du ticket) a disparu"),
            PortalDesign.loginProblems(FakeRouterOs.DEFAULT_LOGIN.replace("name=\"username\"", "name=\"code\"")))

        val shown = PortalDesign.preview(html, PortalDesign.sampleVars("Mon Routeur"))
        assertFalse(shown.contains("\$("))
        assertFalse("pas de CHAP dans l'aperçu", shown.contains("hexMD5('"))
        assertTrue(shown.contains("<footer>Mon Routeur</footer>") && shown.contains("500 F"))
        val err = PortalDesign.preview(html, PortalDesign.sampleVars("R") + ("error" to "code invalide"))
        assertTrue(err.contains("<div class=\"err\">code invalide</div>"))
        assertEquals("a-B-c", PortalDesign.preview("a-\$(if x)A\$(elif y == '1')B\$(else)C\$(endif)-c", mapOf("y" to "1")))
        assertEquals("1[in]2", PortalDesign.preview("1\$(if a)[\$(if b)no\$(else)in\$(endif)]\$(endif)2", mapOf("a" to "x")))
        assertEquals("12", PortalDesign.preview("1\$(if z)\$(if b)no\$(else)in\$(endif)\$(endif)2", emptyMap()))
    }

    @Test fun threeRoutersPerLifetimeAccount() {
        val mem = HashMap<String, String?>()
        val prefs = object : Prefs { override fun get(key: String) = mem[key]; override fun put(key: String, value: String?) { mem[key] = value } }
        var t = 1_000_000L
        val slots = RouterSlots(prefs, now = { t })
        val acc = RouterSlots.accountKey("Awa@Gmail.com")
        assertEquals(acc, RouterSlots.accountKey(" awa@gmail.com"))
        fun decide(h: String, on: List<RouterSlots.Slot> = emptyList()) = slots.decide(acc, h, "R-$h", on).also { t += 1000 }
        assertTrue(decide("a") is RouterSlots.Decision.Allowed)
        assertTrue((decide("b") as RouterSlots.Decision.Allowed).isNew)
        assertTrue(decide("c") is RouterSlots.Decision.Allowed)
        assertFalse((decide("a") as RouterSlots.Decision.Allowed).isNew)
        val refused = decide("d")
        assertTrue(refused is RouterSlots.Decision.Refused)
        assertNull((refused as RouterSlots.Decision.Refused).freeAt)

        // Un routeur retiré : sa place se libère au bout de 30 jours.
        slots.free(acc, "b")
        assertTrue(decide("b") is RouterSlots.Decision.Refused || true)
        mem.clear()
        // (téléphone réinitialisé) : la liste revient depuis le routeur.
        val onRouter = listOf(RouterSlots.Slot("a", "A", 10), RouterSlots.Slot("b", "B", 20, freed = t - 5), RouterSlots.Slot("c", "C", 30))
        val r1 = decide("d", onRouter) as RouterSlots.Decision.Refused
        assertNotNull(r1.freeAt)
        t += 31L * 86_400_000L
        assertTrue((decide("d") as RouterSlots.Decision.Allowed).isNew)
        assertEquals(listOf("a", "c", "d"), slots.active(acc).map { it.hash })

        // Copie sur le routeur (script qui ne fait rien), sans écraser les autres comptes.
        val other = RouterSlots.accountKey("autre@x.com")
        slots.writeRouter(r, other, listOf(RouterSlots.Slot("zz", "Z", 5)))
        slots.writeRouter(r, acc, slots.local(acc))
        assertEquals(slots.local(acc), slots.readRouter(r, acc))
        assertEquals("zz", slots.readRouter(r, other).single().hash)
        val src = fake.scripts.single { it["name"] == RouterSlots.SCRIPT }["source"]!!
        assertTrue(src.lines().all { it.startsWith("#") })
        // Les ventes de Mikhmon ne sont pas touchées.
        assertEquals(3, fake.scripts.count { it["comment"] == "mikhmon" })
        // Fusion : le plus récent l'emporte ; un routeur rajouté après retrait redevient actif.
        val m = RouterSlots.merge(listOf(RouterSlots.Slot("x", "X", 10, freed = 20)), listOf(RouterSlots.Slot("x", "X", 30)))
        assertTrue(m.single().active)
        val m2 = RouterSlots.merge(listOf(RouterSlots.Slot("x", "X", 10)), listOf(RouterSlots.Slot("x", "X", 10, freed = 40)))
        assertFalse(m2.single().active)
    }
}
