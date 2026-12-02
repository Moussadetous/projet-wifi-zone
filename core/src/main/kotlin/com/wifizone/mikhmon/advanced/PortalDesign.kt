package com.wifizone.mikhmon.advanced

/**
 * Page de connexion toute prête (login.html) : nom du Wi-Fi, message, couleurs, prix des tickets, contact.
 * Elle garde tout ce que RouterOS attend : formulaire « login » vers $(link-login-only), mot de passe chiffré avec
 * md5.js (CHAP), message d'erreur, essai gratuit si le hotspot le propose.
 */
object PortalDesign {
    enum class Theme(val label: String, val c1: String, val c2: String) {
        INDIGO("Indigo", "#3B5BFD", "#A62CC9"), ORANGE("Soleil", "#F59E0B", "#EA580C"), GREEN("Savane", "#16A34A", "#0D9488"),
        PINK("Wax", "#DB2777", "#7C3AED"), BLUE("Océan", "#0EA5E9", "#2563EB"), BLACK("Nuit", "#1E293B", "#0F172A"),
    }

    data class Price(val label: String, val price: String)

    data class Design(
        val network: String, val message: String = "Entrez le code de votre ticket pour vous connecter.",
        val theme: Theme = Theme.INDIGO, val phone: String = "", val codeOnly: Boolean = true,
        val prices: List<Price> = emptyList(),
    )

    /** Texte saisi → HTML (sans balises, et « $ » neutralisé : RouterOS le prendrait pour une variable). */
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("$", "&#36;")

    fun login(d: Design): String {
        val name = esc(d.network.ifBlank { "Wi-Fi Zone" })
        val digits = d.phone.filter { it.isDigit() }
        val password = if (d.codeOnly) "<input type=\"hidden\" name=\"password\">"
            else "<input name=\"password\" type=\"password\" placeholder=\"Mot de passe\" autocomplete=\"off\">"
        val copyCode = if (d.codeOnly) "f.password.value = f.username.value;" else ""
        val prices = if (d.prices.isEmpty()) "" else
            "<div class=\"prices\">" + d.prices.joinToString("") { "<div class=\"p\"><b>${esc(it.label)}</b><span>${esc(it.price)}</span></div>" } + "</div>"
        val contact = if (digits.isEmpty()) "" else
            "<div class=\"contact\">Acheter un ticket : <a href=\"tel:+$digits\">${esc(d.phone)}</a> · <a href=\"https://wa.me/$digits\">WhatsApp</a></div>"
        return """<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="pragma" content="no-cache">
<meta http-equiv="expires" content="-1">
<title>$name</title>
<style>
*{box-sizing:border-box}
html{min-height:100%;background-color:${d.theme.c1}}
body{margin:0;min-height:100vh;font-family:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;color:#0f172a;
display:flex;align-items:center;justify-content:center;padding:58px 18px 18px}
.bg{position:fixed;left:0;top:0;right:0;bottom:0;z-index:-1;background-color:${d.theme.c1};background-image:linear-gradient(150deg,${d.theme.c1},${d.theme.c2})}
.card{position:relative;width:100%;max-width:380px;background:#fff;border-radius:26px;padding:28px 22px 18px;box-shadow:0 20px 50px rgba(0,0,0,.25);text-align:center}
.logo{width:74px;height:74px;margin:-62px auto 10px;border-radius:24px;background:linear-gradient(150deg,${d.theme.c1},${d.theme.c2});
display:flex;align-items:center;justify-content:center;box-shadow:0 10px 24px rgba(0,0,0,.25)}
h1{font-size:24px;margin:6px 0 4px}
.msg{color:#64748b;margin:0 0 18px;font-size:15px;line-height:1.4}
input{width:100%;font-size:20px;padding:15px;border:2px solid #e2e8f0;border-radius:16px;margin-bottom:10px;text-align:center;
letter-spacing:2px;font-weight:700;outline:none}
input:focus{border-color:${d.theme.c1}}
button{width:100%;font-size:18px;font-weight:800;color:#fff;border:0;border-radius:16px;padding:16px;cursor:pointer;
background:linear-gradient(150deg,${d.theme.c1},${d.theme.c2})}
.err{background:#fee2e2;color:#b91c1c;border-radius:12px;padding:10px;margin-bottom:12px;font-size:14px}
.trial{display:block;margin-top:12px;color:${d.theme.c1};font-weight:700}
.prices{display:grid;grid-template-columns:repeat(auto-fit,minmax(100px,1fr));gap:8px;margin-top:18px}
.p{background:#f1f5f9;border-radius:14px;padding:10px 6px}
.p b{display:block;font-size:14px}.p span{font-size:17px;font-weight:800;color:${d.theme.c1}}
.contact{margin-top:16px;font-size:14px;color:#475569}.contact a{color:${d.theme.c1};font-weight:700}
footer{margin-top:18px;font-size:11px;color:#94a3b8}
</style>
</head>
<body>
$(if chap-id)
<form name="sendin" action="$(link-login-only)" method="post" style="display:none">
<input type="hidden" name="username">
<input type="hidden" name="password">
<input type="hidden" name="dst" value="$(link-orig)">
<input type="hidden" name="popup" value="true">
</form>
<script src="/md5.js"></script>
$(endif)
<script>
function doLogin() {
  var f = document.login;
  $copyCode
  $(if chap-id)
  document.sendin.username.value = f.username.value;
  document.sendin.password.value = hexMD5('$(chap-id)' + f.password.value + '$(chap-challenge)');
  document.sendin.submit();
  return false;
  $(endif)
  return true;
}
</script>
<div class="bg"></div>
<main class="card">
<div class="logo"><svg width="40" height="40" viewBox="0 0 24 24" fill="#fff"><path d="M12 18.5a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM4.2 11.6l1.9 1.9a8.4 8.4 0 0 1 11.8 0l1.9-1.9a11 11 0 0 0-15.6 0zM.5 7.9l1.9 1.9a13.6 13.6 0 0 1 19.2 0l1.9-1.9a16.2 16.2 0 0 0-23 0zM8 15.3l1.9 1.9a3 3 0 0 1 4.2 0l1.9-1.9a5.6 5.6 0 0 0-8 0z"/></svg></div>
<h1>$name</h1>
<p class="msg">${esc(d.message)}</p>
$(if error)<div class="err">$(error)</div>$(endif)
<form name="login" action="$(link-login-only)" method="post" onsubmit="return doLogin()">
<input type="hidden" name="dst" value="$(link-orig)">
<input type="hidden" name="popup" value="true">
<input name="username" type="text" value="$(username)" placeholder="${if (d.codeOnly) "Code du ticket" else "Identifiant"}" autocomplete="off" autocapitalize="characters" required>
$password
<button type="submit">Se connecter</button>
</form>
$(if trial == 'yes')<a class="trial" href="$(link-login-only)?dst=$(link-orig-esc)&amp;username=T-$(mac-esc)">Essai gratuit</a>$(endif)
$prices
$contact
<footer>$(identity)</footer>
</main>
</body>
</html>
"""
    }

    // ------------------------------------------------------------------ aperçu sur le téléphone
    /** Valeurs d'exemple des variables de RouterOS pour l'aperçu. */
    fun sampleVars(router: String) = mapOf(
        "identity" to router, "link-login-only" to "#", "link-login" to "#", "link-orig" to "", "link-orig-esc" to "",
        "link-logout" to "#", "link-status" to "#", "link-redirect" to "#", "link-advert" to "#", "username" to "",
        "ip" to "10.5.50.23", "mac" to "3C:2E:FF:41:8A:10", "mac-esc" to "3C%3A2E%3AFF%3A41%3A8A%3A10", "hostname" to "wifi.zone",
        "uptime" to "1h20m", "session-time-left" to "22h40m", "bytes-in-nice" to "120.4 MiB", "bytes-out-nice" to "1.2 GiB",
        "remain-bytes-total-nice" to "", "refresh-timeout" to "1m", "refresh-timeout-secs" to "60", "server-name" to "hotspot1",
        "login-by" to "http-chap", "server-address" to "10.5.50.1:80",
    )

    private val TOKEN = Regex("\\$\\(([^()]*)\\)")

    /**
     * Remplace les variables et conditions de RouterOS ($(if …) $(elif …) $(else) $(endif), $(nom)) par des valeurs
     * d'exemple, pour afficher la page comme un client la verrait. [flags] : variables vraies en plus de [vars].
     */
    fun preview(html: String, vars: Map<String, String>, flags: Set<String> = emptySet()): String {
        fun truth(cond: String): Boolean {
            val c = cond.trim()
            Regex("^([\\w-]+)\\s*(==|!=)\\s*'([^']*)'$").matchEntire(c)?.let { m ->
                val v = vars[m.groupValues[1]].orEmpty()
                return if (m.groupValues[2] == "==") v == m.groupValues[3] else v != m.groupValues[3]
            }
            return c in flags || vars[c].orEmpty().isNotEmpty()
        }
        val out = StringBuilder()
        // Pile : (cette branche est affichée, une branche a déjà été prise, le bloc parent est affiché)
        data class Lvl(var on: Boolean, var taken: Boolean, val parent: Boolean)
        val stack = ArrayList<Lvl>()
        fun visible() = stack.isEmpty() || stack.last().let { it.on && it.parent }
        var pos = 0
        for (m in TOKEN.findAll(html)) {
            if (visible()) out.append(html, pos, m.range.first)
            pos = m.range.last + 1
            val t = m.groupValues[1].trim()
            when {
                t.startsWith("if ") -> { val p = visible(); val v = truth(t.removePrefix("if ")); stack += Lvl(v, v, p) }
                t.startsWith("elif ") -> stack.lastOrNull()?.let { l -> val v = !l.taken && truth(t.removePrefix("elif ")); l.on = v; if (v) l.taken = true }
                t == "else" -> stack.lastOrNull()?.let { l -> l.on = !l.taken; l.taken = true }
                t == "endif" -> if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                else -> if (visible()) out.append(vars[t] ?: "")
            }
        }
        if (visible()) out.append(html, pos, html.length)
        return out.toString()
    }

    /** Éléments sans lesquels les clients ne peuvent plus se connecter (vérifiés avant d'enregistrer login.html). */
    fun loginProblems(html: String): List<String> {
        val p = ArrayList<String>()
        val h = html.lowercase()
        if (!h.contains("\$(link-login-only)") && !h.contains("\$(link-login)")) p += "le formulaire n'envoie plus vers \$(link-login-only)"
        if (!Regex("name\\s*=\\s*\"?username").containsMatchIn(h)) p += "le champ « username » (code du ticket) a disparu"
        if (!Regex("name\\s*=\\s*\"?password").containsMatchIn(h)) p += "le champ « password » a disparu"
        if (h.contains("\$(chap-id)") && !h.contains("md5.js") && !h.contains("function hexmd5")) p += "le script md5.js n'est plus chargé (connexion chiffrée)"
        return p
    }
}
