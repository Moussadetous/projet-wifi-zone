package com.wifizone.mikhmon.advanced

import com.wifizone.mikhmon.advanced.portals.ModeDetector
import com.wifizone.mikhmon.advanced.portals.Plans
import com.wifizone.mikhmon.advanced.portals.PortalCatalog
import com.wifizone.mikhmon.advanced.portals.PortalData
import com.wifizone.mikhmon.advanced.portals.PortalMode
import com.wifizone.mikhmon.advanced.portals.ProfileIn
import com.wifizone.mikhmon.advanced.portals.Tier
import com.wifizone.mikhmon.testing.FakeRouterOs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PortalCatalogTest {
    private val known = setOf("link-login-only", "link-orig", "chap-id", "chap-challenge", "username", "error", "trial", "link-orig-esc", "mac-esc",
        "link-logout", "link-redirect", "session-time-left", "uptime", "bytes-out-nice", "bytes-in-nice", "remain-bytes-total", "remain-bytes-total-nice",
        "refresh-timeout", "refresh-timeout-secs", "link-login", "error-orig", "ip")

    @Test fun fiftyTemplatesTenPerTier() {
        assertEquals(50, PortalCatalog.all.size)
        assertEquals(50, PortalCatalog.all.map { it.id }.toSet().size)
        Tier.values().forEach { t -> assertEquals(t.label, 10, PortalCatalog.byTier(t).size) }
        assertEquals(listOf(1000L, 3000L, 5000L, 10000L, 20000L), Tier.values().map { it.price })
        assertEquals("portail-palier-3", Tier.PREMIUM.item)
    }

    @Test fun everyPageIsValidForRouterOs() {
        val modes = PortalMode.values()
        PortalCatalog.all.forEachIndexed { i, spec ->
            val data = PortalCatalog.sample().copy(mode = modes[i % 3], message = if (i % 2 == 0) "" else "Bienvenue \$ <b>chez nous</b>")
            val files = PortalCatalog.render(spec, data, "226")
            assertEquals(spec.id, spec.tier.pages.toSet(), files.keys)
            for ((name, html) in files) {
                val where = "${spec.id}/$name"
                assertTrue(where, html.isNotBlank())
                assertTrue("$where trop lourd : ${html.length}", html.length < 60_000)
                assertFalse("$where : null", html.replace(Regex("(?s)<script>.*?</script>"), "").contains("null"))
                // Seules les variables connues de RouterOS, conditions équilibrées.
                val tokens = Regex("\\$\\(([^()]*)\\)").findAll(html).map { it.groupValues[1].trim() }.toList()
                tokens.forEach { t ->
                    val v = t.removePrefix("if ").removePrefix("elif ").substringBefore(" ").trim()
                    assertTrue("$where : variable inconnue « $t »", t == "else" || t == "endif" || v in known)
                }
                assertEquals("$where : if/endif", tokens.count { it.startsWith("if ") }, tokens.count { it == "endif" })
                assertFalse("$where : texte saisi non protégé", html.contains("<b>chez nous</b>"))
                if (name.endsWith(".html")) assertTrue(where, html.startsWith("<!DOCTYPE html>") && html.trimEnd().endsWith("</html>"))
            }
            val login = files.getValue("login.html")
            assertTrue(spec.id, PortalDesign.loginProblems(login).isEmpty())
            assertTrue(spec.id, login.contains("function hexMD5") && login.contains("name=\"sendin\"") && login.contains("\$(if chap-id)"))
            when (data.mode) {
                PortalMode.CODE -> assertTrue(spec.id, login.contains("<input type=\"hidden\" name=\"password\">"))
                else -> assertTrue(spec.id, login.contains("type=\"password\""))
            }
            assertTrue(spec.id, login.contains("8 000 F") && login.contains("Wifi Zone") && login.contains("tel:+22670000000"))
            assertTrue(spec.id, login.contains("Tickets en vente à la boutique"))
            if (spec.tier.n >= 4) assertTrue(spec.id, login.contains("data-en=") && login.contains("function lang("))
            // Aperçu : plus aucune variable.
            val shown = PortalDesign.preview(login, PortalDesign.sampleVars("R"))
            assertFalse(spec.id, shown.contains("\$("))
        }
    }

    @Test fun plansFromRouterProfiles() {
        val plans = Plans.from(listOf(
            ProfileIn("default", null, null), ProfileIn("1jour", "500", "1d", "2M/5M"), ProfileIn("mois", "8000", "30d", "10M/20M", "2"),
            ProfileIn("semaine", "2500", "7d", "5M/10M"), ProfileIn("2h", "200", "2h", "1M/2M"), ProfileIn("gratuit", "0", "1h")), "F")
        assertEquals(listOf("2 heures", "1 jour", "1 semaine", "1 mois"), plans.map { it.fr })
        assertEquals(listOf("2 hours", "1 day", "1 week", "1 month"), plans.map { it.en })
        assertEquals(listOf("200 F", "500 F", "2 500 F", "8 000 F"), plans.map { it.price })
        assertEquals(listOf("2 Mb/s", "5 Mb/s", "10 Mb/s", "20 Mb/s"), plans.map { it.speed })
        assertEquals(listOf(false, false, true, false), plans.map { it.featured })
        assertEquals(2, plans.last().devices)
        assertEquals("1 j 12 h" to "1 d 12 h", Plans.duration("1d12h"))
        assertEquals("30 minutes" to "30 minutes", Plans.duration("30m"))
        assertEquals("2 semaines" to "2 weeks", Plans.duration("14d"))
        assertNull(Plans.duration("illimité"))
        assertEquals("512 kb/s", Plans.speed("256k/512k"))
        assertEquals("1,5 Mb/s", Plans.speed("1M/1.5M 2M/3M"))
        assertNull(Plans.speed(""))
    }

    @Test fun connectionModeIsUnderstood() {
        val vc = (1..20).map { "K$it" to "K$it" }
        val up = (1..20).map { "user$it" to "pw$it" }
        assertEquals(PortalMode.CODE, ModeDetector.detect(null, vc).mode)
        assertEquals(PortalMode.USER_PASS, ModeDetector.detect(null, up).mode)
        assertEquals(PortalMode.SMART, ModeDetector.detect(null, vc.take(10) + up.take(10)).mode)
        // Sans tickets : d'après la page actuelle.
        assertEquals(PortalMode.USER_PASS, ModeDetector.detect(FakeRouterOs.DEFAULT_LOGIN, emptyList()).mode)
        assertEquals(PortalMode.CODE, ModeDetector.detect(PortalDesign.login(PortalDesign.Design("X")), emptyList()).mode)
        assertEquals(PortalMode.CODE, ModeDetector.detect("", emptyList()).mode)
        val both = PortalCatalog.render(PortalCatalog.find("horizon")!!, PortalCatalog.sample().copy(mode = PortalMode.SMART)).getValue("login.html")
        assertEquals(PortalMode.SMART, ModeDetector.detect(both, emptyList()).mode)
    }

    /** PORTAL_DUMP=/dossier : écrit chaque modèle (aperçu avec données d'exemple) pour fabriquer les vignettes. */
    @Test fun dumpForThumbnails() {
        val dir = System.getenv("PORTAL_DUMP")?.let { File(it) } ?: return
        dir.mkdirs()
        val vars = PortalDesign.sampleVars("Wifi Zone") + mapOf("username" to "", "session-time-left" to "5h12m40s", "uptime" to "47m20s",
            "bytes-out-nice" to "412.6 MiB", "bytes-in-nice" to "38.1 MiB", "link-redirect" to "#")
        val classic = PortalDesign.login(PortalDesign.Design("Wifi Zone", phone = "+226 70 00 00 00",
            prices = PortalCatalog.sample().plans.map { PortalDesign.Price(it.fr, it.price) }))
        File(dir, "classique--login.html").writeText(PortalDesign.preview(classic, vars))
        for (spec in PortalCatalog.all) {
            val files = PortalCatalog.render(spec, PortalCatalog.sample(), "226")
            for ((name, html) in files) if (name.endsWith(".html"))
                File(dir, "${spec.id}--${name.removeSuffix(".html")}.html").writeText(PortalDesign.preview(html, vars).replace(Regex("<meta http-equiv=\"refresh\"[^>]*>"), ""))
            File(dir, "${spec.id}--erreur.html").writeText(PortalDesign.preview(files.getValue("login.html"), vars + ("error" to "code incorrect : vérifiez les lettres et les chiffres")))
        }
    }
}
