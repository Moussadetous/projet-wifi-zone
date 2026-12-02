package com.wifizone.mikhmon.advanced.portals

import com.wifizone.mikhmon.advanced.portals.Html.esc

/** Fabrique les pages d'un modèle avec les données du gérant. */
internal class PortalRender(private val s: Spec, private val d: PortalData, private val dial: String = "") {
    private val tier = s.tier.n
    private val bi = tier >= 4
    private val look = Look(s)
    private val name = d.network.trim().ifBlank { "Wi-Fi" }
    private val decor = PortalDecor.of(s.decor, look)

    /** Texte traduisible (français affiché ; anglais avec le bouton EN aux paliers 4 et 5). */
    private fun w(fr: String, en: String) = if (bi) "<span data-en=\"${esc(en)}\">${esc(fr)}</span>" else esc(fr)
    private fun ph(fr: String, en: String) = "placeholder=\"${esc(fr)}\"" + if (bi) " data-enph=\"${esc(en)}\"" else ""
    private fun anim(n: Int = 0) = if (tier >= 2 && n >= 0) " in" + (if (n > 0) " d$n" else "") else ""
    private val cardCls = when (s.surface) { Surface.GLASS, Surface.FROST -> "card glass"; else -> "card" }

    fun files(): Map<String, String> = s.tier.pages.associateWith { page(it) }

    fun page(file: String): String = when (file) {
        "login.html" -> login()
        "alogin.html" -> alogin()
        "status.html" -> status()
        "logout.html" -> logout()
        "error.html" -> error()
        "errors.txt" -> errorsTxt()
        else -> ""
    }

    // ------------------------------------------------------------------ morceaux communs
    private fun logo(extra: String = "") = "<div class=\"logo$extra\">${if (s.monogram) esc(Html.initials(name)) else s.icon.svg()}</div>"
    private fun title() = "<h1>${esc(name)}</h1>"
    private fun message(): String {
        val m = d.message.trim()
        return if (m.isNotEmpty()) "<p class=\"msg\">${esc(m)}</p>" else "<p class=\"msg\">${w(s.welcome, s.welcomeEn)}</p>"
    }

    private val sendin = "$(if chap-id)<form name=\"sendin\" action=\"$(link-login-only)\" method=\"post\" style=\"display:none\">" +
        "<input type=\"hidden\" name=\"username\"><input type=\"hidden\" name=\"password\"><input type=\"hidden\" name=\"dst\" value=\"$(link-orig)\">" +
        "<input type=\"hidden\" name=\"popup\" value=\"true\"></form>$(endif)"

    private fun fields(): String {
        val eye = if (tier >= 3) "<button type=\"button\" class=\"eye\" onclick=\"return eye(this)\" aria-label=\"Afficher\">${Ico.eye}</button>" else ""
        val user = { label: String, en: String, cls: String, phFr: String, phEn: String ->
            "<div class=\"f$cls\"><label for=\"u\">${w(label, en)}</label><input id=\"u\" name=\"username\" type=\"text\" value=\"$(username)\" ${ph(phFr, phEn)} " +
                "autocomplete=\"off\" autocapitalize=\"off\" autocorrect=\"off\" spellcheck=\"false\" required></div>"
        }
        return when (d.mode) {
            PortalMode.CODE -> user("Code du ticket", "Ticket code", " code", "Entrez votre code", "Enter your code") + "<input type=\"hidden\" name=\"password\">"
            PortalMode.USER_PASS -> user("Identifiant", "Username", "", "Votre identifiant", "Your username") +
                "<div class=\"f pw\"><label for=\"p\">${w("Mot de passe", "Password")}</label><input id=\"p\" name=\"password\" type=\"password\" " +
                "${ph("Votre mot de passe", "Your password")} autocomplete=\"off\">$eye</div>"
            PortalMode.SMART -> user("Code ou identifiant", "Code or username", " code", "Entrez votre code", "Enter your code") +
                "<div class=\"f pw\"><label for=\"p\">${w("Mot de passe", "Password")} <em>${w("(si votre ticket en a un)", "(if your ticket has one)")}</em></label>" +
                "<input id=\"p\" name=\"password\" type=\"password\" ${ph("Laissez vide pour un code seul", "Leave empty for a code-only ticket")} autocomplete=\"off\">$eye</div>"
        }
    }

    private fun form(): String {
        val mem = if (tier >= 4) "<label class=\"mem\"><input type=\"checkbox\" id=\"mem\">${w("Mémoriser mon code sur ce téléphone", "Remember my code on this phone")}</label>" else ""
        return "$(if error)<div class=\"err\">${Ico.alert}<span>$(error)</span></div>$(endif)" +
            "<form class=\"login\" name=\"login\" action=\"$(link-login-only)\" method=\"post\" onsubmit=\"return doLogin()\">" +
            "<input type=\"hidden\" name=\"dst\" value=\"$(link-orig)\"><input type=\"hidden\" name=\"popup\" value=\"true\">" +
            fields() + mem +
            "<button class=\"btn\" id=\"go\" type=\"submit\"><span>${w("Se connecter", "Connect")}</span>${Ico.arrow}</button></form>" +
            "$(if trial == 'yes')<a class=\"trial\" href=\"$(link-login-only)?dst=$(link-orig-esc)&amp;username=T-$(mac-esc)\">${w("Essai gratuit", "Free trial")}</a>$(endif)"
    }

    private fun meta(p: Plan, en: Boolean): String {
        val bits = ArrayList<String>()
        p.speed?.let { bits += it }
        if (p.devices > 1) bits += if (en) "${p.devices} devices" else "${p.devices} appareils"
        return bits.joinToString(" · ")
    }

    private fun tr(p: Plan, cls: String = "") = if (bi) "<span$cls data-en=\"${esc(p.en)}\">${esc(p.fr)}</span>" else "<span$cls>${esc(p.fr)}</span>"
    private fun metaSpan(p: Plan, cls: String): String {
        val fr = meta(p, false); if (fr.isBlank()) return ""
        return if (bi) "<span class=\"$cls\" data-en=\"${esc(meta(p, true))}\">${esc(fr)}</span>" else "<span class=\"$cls\">${esc(fr)}</span>"
    }
    private fun hotTag() = "<span class=\"tag\">${w("Conseillé", "Best value")}</span>"

    private fun plansBody(style: PlanStyle): String = when (style) {
        PlanStyle.LIST -> "<div class=\"plist\">" + d.plans.joinToString("") { p ->
            "<div class=\"prow${if (p.featured) " hot" else ""}\"><div class=\"d\">${tr(p)}${if (p.featured) hotTag() else ""}${metaSpan(p, "s")}</div><div class=\"p\">${esc(p.price)}</div></div>"
        } + "</div>"
        PlanStyle.CARDS -> "<div class=\"pgrid\">" + d.plans.joinToString("") { p ->
            "<div class=\"pc${if (p.featured) " hot" else ""}\">${if (p.featured) hotTag() else ""}<div class=\"d\">${tr(p)}</div><div class=\"p\">${esc(p.price)}</div>${metaSpan(p, "s")}</div>"
        } + "</div>"
        PlanStyle.PILLS -> "<div class=\"pills\">" + d.plans.joinToString("") { p ->
            "<div class=\"pill${if (p.featured) " hot" else ""}\">${tr(p)}<b>${esc(p.price)}</b></div>"
        } + "</div>"
        PlanStyle.STUBS -> "<div class=\"stubs\">" + d.plans.joinToString("") { p ->
            "<div class=\"st${if (p.featured) " hot" else ""}\"><div class=\"l\"><b>${tr(p)}${if (p.featured) " " + hotTag() else ""}</b>${metaSpan(p, "s")}</div><div class=\"r\">${esc(p.price)}</div></div>"
        } + "</div>"
        PlanStyle.TABLE -> {
            val speed = d.plans.any { it.speed != null }
            "<table class=\"ptab\"><tr><th>${w("Durée", "Duration")}</th>${if (speed) "<th>${w("Débit", "Speed")}</th>" else ""}<th>${w("Prix", "Price")}</th></tr>" +
                d.plans.joinToString("") { p ->
                    "<tr${if (p.featured) " class=\"hot\"" else ""}><td>${tr(p)}</td>${if (speed) "<td class=\"s\">${esc(p.speed ?: "—")}</td>" else ""}<td>${esc(p.price)}</td></tr>"
                } + "</table>"
        }
    }

    private fun plans(style: PlanStyle = s.plans, n: Int = 1): String =
        if (d.plans.isEmpty()) "" else "<div class=\"sec plans${anim(n)}\"><h2>${w("Nos tarifs", "Our prices")}</h2>${plansBody(style)}</div>"

    private fun info(n: Int = 2): String {
        val lines = d.info.map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ""
        return "<div class=\"sec info${anim(n)}\"><h2>${w("Bon à savoir", "Good to know")}</h2><ul>" +
            lines.joinToString("") { "<li>${Ico.info}<span>${esc(it)}</span></li>" } + "</ul></div>"
    }

    private fun digits(): String {
        val raw = d.phone.trim()
        val dg = raw.filter { it.isDigit() }
        return when {
            raw.startsWith("+") -> dg
            raw.startsWith("00") -> dg.drop(2)
            dial.isNotBlank() && !dg.startsWith(dial) -> dial + dg
            else -> dg
        }
    }

    private fun contact(n: Int = 2): String {
        if (d.phone.isBlank()) return ""
        val dg = digits()
        if (tier == 1) return "<p class=\"buy\">${w("Acheter un ticket :", "Buy a ticket:")} <a href=\"tel:+$dg\">${esc(d.phone.trim())}</a></p>"
        return "<div class=\"sec buy2${anim(n)}\"><h2>${w("Acheter un ticket", "Buy a ticket")}</h2><div class=\"row\">" +
            "<a class=\"c call\" href=\"tel:+$dg\">${Ico.phone}${w("Appeler", "Call")}</a>" +
            "<a class=\"c wa\" href=\"https://wa.me/$dg\">${Ico.wa}WhatsApp</a></div><p class=\"num\">${esc(d.phone.trim())}</p></div>"
    }

    private fun steps(n: Int = 3): String {
        if (tier < 2) return ""
        val second = when (d.mode) { PortalMode.USER_PASS -> "Entrez vos identifiants" to "Enter your login"; else -> "Tapez votre code" to "Type your code" }
        return "<div class=\"sec steps${anim(n)}\"><h2>${w("Comment se connecter", "How to connect")}</h2><ol>" +
            "<li><i>1</i>${w("Achetez un ticket", "Buy a ticket")}</li><li><i>2</i>${w(second.first, second.second)}</li>" +
            "<li><i>3</i>${w("Profitez d'Internet", "Enjoy the Internet")}</li></ol></div>"
    }

    private fun faq(n: Int = 3): String {
        if (tier < 4) return ""
        val where = if (d.phone.isNotBlank()) " ${esc(d.phone.trim())}" else ""
        fun q(fr: String, en: String, afr: String, aen: String) = "<details><summary>${w(fr, en)}</summary><p>${w(afr, aen)}</p></details>"
        return "<div class=\"sec faq${anim(n)}\"><h2>${w("Questions fréquentes", "FAQ")}</h2>" +
            q("Mon code ne marche pas ?", "My code doesn't work?",
                "Vérifiez les lettres et les chiffres (O et 0, I et 1) et la connexion Wi-Fi. Un code ne marche que sur le nombre d'appareils prévu.",
                "Check letters and digits (O and 0, I and 1) and your Wi-Fi connection. A code only works on the planned number of devices.") +
            q("Quand mon temps commence-t-il ?", "When does my time start?",
                "À votre première connexion. Il continue même si vous vous déconnectez.",
                "At your first login. It keeps running even if you log out.") +
            q("Comment acheter un ticket ?", "How do I buy a ticket?",
                "Auprès du gérant du Wi-Fi$where. Choisissez la durée qui vous convient.",
                "From the Wi-Fi manager$where. Pick the duration you need.") +
            "<details><summary>${w("Comment me déconnecter ?", "How do I log out?")}</summary><p>${w("Ouvrez la page de déconnexion :", "Open the logout page:")} <a href=\"$(link-logout)\">$(link-logout)</a></p></details>" +
            "</div>"
    }

    /** Onglet Connexion : renvoi vers l'onglet Tarifs (« 4 tarifs, dès 200 F »). */
    private fun seePrices(): String {
        if (d.plans.isEmpty()) return ""
        val n = d.plans.size
        return "<label class=\"seeprices\" for=\"tb2\"><span>${w("Voir nos $n tarifs", "See our $n prices")}</span><span>${w("dès", "from")} <b>${esc(d.plans.first().price)}</b> ›</span></label>"
    }

    private fun foot() = "<footer class=\"foot\">${Ico.lock}<span>${w("Connexion sécurisée", "Secure connection")}</span>&nbsp;·&nbsp;${esc(name)}</footer>"
    private fun langSwitch() = if (bi) "<div class=\"lang\"><b data-l=\"fr\" class=\"on\" onclick=\"lang('fr')\">FR</b><b data-l=\"en\" onclick=\"lang('en')\">EN</b></div>" else ""

    // ------------------------------------------------------------------ pages
    private fun css(login: Boolean): String {
        val sb = StringBuilder(PortalCss.vars(look)).append(PortalCss.BASE)
        if (tier >= 2) sb.append(PortalCss.MOTION)
        sb.append(".bg{background:").append(s.palette.bg).append("}")
        if (login) { sb.append(PortalCss.layout(s.layout)); sb.append(PortalCss.plans(s.plans)) }
        else { sb.append(PortalCss.layout(Layout.CENTER)); sb.append(PortalCss.PAGES); if (tier >= 3) sb.append(PortalCss.plans(PlanStyle.PILLS)) }
        if (login && (s.layout == Layout.SCENE || s.layout == Layout.DASH))
            sb.append(if (Look.isLight(s.palette.hero)) ".hero3,.hero5{text-shadow:0 2px 18px rgba(0,0,0,.45)}" else ".hero3,.hero5{text-shadow:0 1px 14px rgba(255,255,255,.55)}")
        sb.append(decor.css).append(s.css)
        return sb.toString().replace(Regex("\\n\\s*"), "")
    }

    private fun doc(title: String, body: String, script: String, login: Boolean, head: String = ""): String = """<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta http-equiv="pragma" content="no-cache">
<meta http-equiv="expires" content="-1">
<meta name="theme-color" content="${s.palette.bg0}">
$head<title>${esc(title)}</title>
<style>${css(login)}</style>
</head>
<body class="t$tier">
<div class="bg">${decor.html}</div>
$body
${if (script.isNotBlank()) "<script>$script</script>" else ""}
</body>
</html>
"""

    private fun login(): String {
        val body = when (s.layout) {
            Layout.CENTER -> "<div class=\"page L-center\"><main class=\"$cardCls${anim()}\">${logo()}${title()}${message()}${form()}${plans()}${info()}${contact()}${steps()}</main>${foot()}</div>"
            Layout.BANNER -> "<div class=\"page L-banner\"><header class=\"hero${anim()}\">${logo()}<div>${title()}${message()}</div></header>" +
                "<main class=\"sheet${anim(1)}\">${form()}${plans()}${info()}${contact()}${steps()}${foot()}</main></div>"
            Layout.SPLIT -> "<div class=\"page L-split\"><div class=\"wrap\"><header class=\"side${anim()}\">${logo()}${title()}${message()}<ul class=\"ticks\">" +
                "<li>${Ico.check}${w("Haut débit", "High speed")}</li><li>${Ico.check}${w("Connexion sécurisée", "Secure connection")}</li><li>${Ico.check}${w("Tickets dès ", "Tickets from ")}${esc(d.plans.firstOrNull()?.price ?: "")}</li></ul></header>" +
                "<main class=\"$cardCls${anim(1)}\">${form()}${plans()}${info()}${contact()}${steps()}</main></div>${foot()}</div>"
            Layout.TICKET -> "<div class=\"page L-ticket\"><main class=\"tk${anim()}\"><div class=\"stub\">${logo()}${title()}${message()}</div><div class=\"cut\"></div>" +
                "<div class=\"body\">${form()}${plans()}${info()}${contact()}${steps()}</div></main>${foot()}</div>"
            Layout.SCENE -> "<div class=\"page L-scene\"><header class=\"hero3${anim()}\">${logo()}${title()}${message()}</header>" +
                "<main class=\"$cardCls${anim(1)}\">${form()}</main>" +
                "<section class=\"$cardCls more${anim(2)}\">${plans(n = -1)}${info(-1)}${contact(-1)}${steps(-1)}</section>${foot()}</div>"
            Layout.MINIMAL -> "<div class=\"page L-min\"><main class=\"min${anim()}\">${logo()}${title()}${message()}${form()}${plans()}${info()}${contact()}${steps()}${foot()}</main></div>"
            Layout.TABS -> "<div class=\"page L-tabs\"><main class=\"$cardCls${anim()}\"><div class=\"top\">${logo()}<div class=\"tt\">${title()}${message()}</div>${langSwitch()}</div>" +
                "<input class=\"tb\" type=\"radio\" name=\"tb\" id=\"tb1\" checked><input class=\"tb\" type=\"radio\" name=\"tb\" id=\"tb2\"><input class=\"tb\" type=\"radio\" name=\"tb\" id=\"tb3\">" +
                "<nav class=\"tabs\"><label for=\"tb1\">${w("Connexion", "Log in")}</label><label for=\"tb2\">${w("Tarifs", "Prices")}</label><label for=\"tb3\">${w("Aide", "Help")}</label></nav>" +
                "<section class=\"pn pn1\">${form()}${seePrices()}${contact()}</section>" +
                "<section class=\"pn pn2\">${plans().ifBlank { "<div class=\"sec\"><p class=\"msg\">${w("Demandez les tarifs au gérant.", "Ask the manager for prices.")}</p></div>" }}${info()}${contact()}</section>" +
                "<section class=\"pn pn3\">${steps()}${faq()}</section></main>${foot()}</div>"
            Layout.DASH -> {
                val tick = (listOf(d.message.trim().ifBlank { s.welcome }) + d.plans.map { "${it.fr} : ${it.price}" } + listOfNotNull(d.phone.trim().ifBlank { null }?.let { "Tickets : $it" }))
                    .joinToString("   ✦   ") { esc(it) }
                "<div class=\"ticker\"><div class=\"tk\">$tick</div></div>" +
                    "<div class=\"page L-dash\">${langSwitch()}<header class=\"hero5${anim()}\">${logo()}${title()}${message()}</header>" +
                    "<main class=\"$cardCls${anim(1)}\">${form()}</main>" +
                    (if (d.plans.isEmpty()) "" else "<section class=\"band${anim(2)}\"><h2>${w("Nos tarifs", "Our prices")}</h2><div class=\"carousel\">" + d.plans.joinToString("") { p ->
                        "<div class=\"pc${if (p.featured) " hot" else ""}\">${if (p.featured) hotTag() else ""}<div class=\"d\">${tr(p)}</div><div class=\"p\">${esc(p.price)}</div>${metaSpan(p, "s")}</div>"
                    } + "</div></section>") +
                    "<section class=\"$cardCls more${anim(3)}\">${info(-1)}${contact(-1)}${steps(-1)}${faq(-1)}</section>${foot()}</div>"
            }
        }
        val js = PortalJs.MD5 + "\n" + PortalJs.login(d.mode) + (if (bi) PortalJs.LANG else "")
        return doc(name, sendin + "\n" + body, js, login = true)
    }

    private fun solo(inner: String) = "<div class=\"page L-center\"><main class=\"$cardCls solo${anim()}\">${logo()}$inner</main>${foot()}</div>"

    private fun alogin(): String {
        val body = "<div class=\"page\"><main class=\"$cardCls solo${anim()}\"><div class=\"ok pop\">${Ico.check.replace("class='i'", "class='i draw'")}</div>" +
            "<h1>${w("Connexion réussie", "You're connected")}</h1><p class=\"msg\">${w("Bienvenue sur", "Welcome to")} ${esc(name)}</p>" +
            "<p class=\"wait\">${w("Redirection en cours…", "Redirecting…")}</p>" +
            "<a class=\"btn\" style=\"margin-top:18px\" href=\"$(link-redirect)\"><span>${w("Continuer", "Continue")}</span>${Ico.arrow}</a></main>${foot()}</div>"
        return doc(name, body, if (bi) PortalJs.LANG else "", login = false,
            head = "<meta http-equiv=\"refresh\" content=\"3; url=$(link-redirect)\">\n")
    }

    private fun status(): String {
        val ring = tier >= 5
        val left = if (ring) "$(if session-time-left)<div class=\"ring\" id=\"ring\" data-left=\"$(session-time-left)\" data-used=\"$(uptime)\">" +
            "<svg viewBox=\"0 0 120 120\"><defs><linearGradient id=\"rg\" x1=\"0\" x2=\"1\"><stop offset=\"0\" stop-color=\"${s.palette.accent}\"/><stop offset=\"1\" stop-color=\"${s.palette.accent2}\"/></linearGradient></defs>" +
            "<circle class=\"rt\" cx=\"60\" cy=\"60\" r=\"48\"/><circle class=\"rv\" cx=\"60\" cy=\"60\" r=\"48\" stroke=\"url(#rg)\"/></svg>" +
            "<div class=\"rc\"><small>${w("Temps restant", "Time left")}</small><b id=\"left\">$(session-time-left)</b></div></div>$(endif)"
        else "$(if session-time-left)<div class=\"big\"><small>${w("Temps restant", "Time left")}</small><b>$(session-time-left)</b></div>$(endif)"
        val body = "<div class=\"page\"><main class=\"$cardCls solo${anim()}\"><div class=\"ok\">${Ico.check}</div>" +
            "<h1>${w("Vous êtes connecté", "You are connected")}</h1><p class=\"msg\">${w("Bonne navigation sur", "Enjoy browsing on")} ${esc(name)}</p>" +
            "<div class=\"user\">$(username)</div>$left" +
            "<div class=\"stats\"><div><small>${Ico.clock}${w("Connecté depuis", "Connected for")}</small><b>$(uptime)</b></div>" +
            "<div><small>${Ico.down}${w("Reçu", "Downloaded")}</small><b>$(bytes-out-nice)</b></div>" +
            "<div><small>${Ico.up}${w("Envoyé", "Uploaded")}</small><b>$(bytes-in-nice)</b></div>" +
            "$(if remain-bytes-total)<div><small>${Ico.speed}${w("Données restantes", "Data left")}</small><b>$(remain-bytes-total-nice)</b></div>$(endif)</div>" +
            "<a class=\"btn ghost\" href=\"$(link-logout)\">${Ico.logout}<span>${w("Se déconnecter", "Log out")}</span></a></main>${foot()}</div>"
        val js = (if (ring) PortalJs.RING else "") + (if (bi) PortalJs.LANG else "")
        return doc(name, body, js, login = false, head = "$(if refresh-timeout)<meta http-equiv=\"refresh\" content=\"$(refresh-timeout-secs)\">$(endif)\n")
    }

    private fun logout(): String {
        val more = if (d.plans.isEmpty()) "" else "<div class=\"sec\"><h2>${w("Nos tarifs", "Our prices")}</h2>${plansBody(PlanStyle.PILLS)}</div>"
        val body = "<div class=\"page\"><main class=\"$cardCls solo${anim()}\"><div class=\"ok\">${Ico.wave}</div>" +
            "<h1>${w("À bientôt !", "See you soon!")}</h1><p class=\"msg\">${w("Vous êtes déconnecté de", "You are logged out of")} ${esc(name)}</p>" +
            "<div class=\"stats\"><div><small>${Ico.clock}${w("Durée", "Duration")}</small><b>$(uptime)</b></div>" +
            "<div><small>${Ico.down}${w("Reçu", "Downloaded")}</small><b>$(bytes-out-nice)</b></div></div>" +
            "<a class=\"btn\" href=\"$(link-login)\"><span>${w("Se reconnecter", "Log in again")}</span>${Ico.arrow}</a>$more${contact(-1)}</main>${foot()}</div>"
        return doc(name, body, if (bi) PortalJs.LANG else "", login = false)
    }

    private fun error(): String {
        val body = "<div class=\"page\"><main class=\"$cardCls solo${anim()}\"><div class=\"ok warn\">${Ico.alert}</div>" +
            "<h1>${w("Oups, un souci", "Something went wrong")}</h1><p class=\"msg\">$(error)</p>" +
            "<a class=\"btn\" style=\"margin-top:20px\" href=\"$(link-login-only)\"><span>${w("Réessayer", "Try again")}</span>${Ico.retry}</a>${contact(-1)}</main>${foot()}</div>"
        return doc(name, body, if (bi) PortalJs.LANG else "", login = false)
    }

    /** Messages d'erreur de RouterOS en français (clés de errors.txt). */
    private fun errorsTxt(): String {
        val wrong = when (d.mode) {
            PortalMode.USER_PASS -> "identifiant ou mot de passe incorrect : vérifiez les lettres et les chiffres"
            else -> "code incorrect : vérifiez les lettres et les chiffres (O et 0, I et 1)"
        }
        return """# Messages d'erreur du portail (en français), installés par Mikhmon Android.
# Variables : ${'$'}(error-orig) message d'origine, ${'$'}(ip) adresse du client, ${'$'}(username) identifiant.
internal-error = erreur interne du Wi-Fi, réessayez ($(error-orig))
config-error = erreur de configuration du Wi-Fi ($(error-orig))
not-logged-in = vous n'êtes pas connecté
ippool-empty = trop d'appareils connectés en ce moment, réessayez dans un instant
shutting-down = le Wi-Fi redémarre, réessayez dans un instant
user-session-limit = ce code est déjà utilisé sur le nombre maximum d'appareils
license-session-limit = le Wi-Fi est complet pour le moment, réessayez plus tard
wrong-mac-username = identifiant invalide ($(username))
chap-missing = le navigateur n'a pas envoyé le mot de passe : réessayez
invalid-username = $wrong
invalid-mac = ce code est lié à un autre appareil
uptime-limit = le temps de ce code est épuisé : achetez un nouveau ticket
traffic-limit = les données de ce code sont épuisées : achetez un nouveau ticket
radius-timeout = le serveur de connexion ne répond pas, réessayez
auth-in-progress = connexion déjà en cours, patientez un instant
radius-reply = $(error-orig)
"""
    }
}
