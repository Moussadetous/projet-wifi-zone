package com.wifizone.mikhmon.advanced.portals

/**
 * Modèles de portail captif professionnels, vendus par paliers. Chaque modèle met tout en place tout seul : nom du
 * Wi-Fi, message, tarifs lus dans les profils du routeur, téléphone et informations du gérant, mode de connexion
 * (code seul, identifiant + mot de passe, ou les deux) et pages en plus selon le palier.
 */

/** Façon dont les clients se connectent. */
enum class PortalMode(val label: String, val hint: String) {
    CODE("Code seul", "Le client tape seulement le code de son ticket (tickets Mikhmon « code = mot de passe »)."),
    USER_PASS("Identifiant + mot de passe", "Le client tape un identifiant puis un mot de passe."),
    SMART("Les deux", "Code seul, ou identifiant + mot de passe quand le ticket en a un (le mot de passe est facultatif)."),
}

/** Un tarif (profil du routeur) tel qu'il est affiché. */
data class Plan(val fr: String, val en: String, val price: String, val speed: String? = null, val devices: Int = 1, val featured: Boolean = false)

/** Ce que le portail affiche. */
data class PortalData(
    val network: String,
    /** Message d'accueil (vide : celui du modèle). */
    val message: String = "",
    /** Téléphone / WhatsApp pour acheter un ticket (facultatif). */
    val phone: String = "",
    /** Autres informations du gérant (adresse, horaires…), une par ligne. */
    val info: List<String> = emptyList(),
    val mode: PortalMode = PortalMode.CODE,
    val plans: List<Plan> = emptyList(),
)

/** Paliers : chaque paiement ouvre un groupe de modèles. */
enum class Tier(val n: Int, val label: String, val price: Long, val pitch: String, val pages: List<String>, val perks: List<String>) {
    ESSENTIEL(1, "Essentiel", 1000, "Des pages nettes et rapides, prêtes en un geste.", listOf("login.html"),
        listOf("Page de connexion", "Tarifs et contact placés tout seuls")),
    PRO(2, "Pro", 3000, "Motifs, cartes de tarifs et guide de connexion.", listOf("login.html", "alogin.html"),
        listOf("Page de connexion + page « Connecté »", "Guide « Comment se connecter »", "Bouton d'appel et WhatsApp")),
    PREMIUM(3, "Premium", 5000, "Décors animés, verre dépoli, pages d'état et de déconnexion.",
        listOf("login.html", "alogin.html", "status.html", "logout.html", "errors.txt"),
        listOf("Décors animés", "Page d'état : temps restant, données", "Page de déconnexion", "Messages d'erreur en français")),
    BUSINESS(4, "Business", 10000, "Un portail complet par métier : onglets, aide, français/anglais.",
        listOf("login.html", "alogin.html", "status.html", "logout.html", "error.html", "errors.txt"),
        listOf("Pensé pour votre métier", "Onglets Connexion / Tarifs / Aide", "Français et anglais", "Mémorise le code du client")),
    SIGNATURE(5, "Signature", 20000, "Les plus beaux : scènes cinéma, tableau de bord, annonce défilante.",
        listOf("login.html", "alogin.html", "status.html", "logout.html", "error.html", "errors.txt"),
        listOf("Scènes animées haut de gamme", "Tableau de bord du temps restant", "Annonce défilante", "Tout le palier Business"));

    /** Article vendu par la boutique pour débloquer ce palier. */
    val item get() = "portail-palier-$n"

    companion object { fun of(n: Int) = values().first { it.n == n } }
}

/** Profil du routeur (ce qu'il en faut pour un tarif). */
data class ProfileIn(val name: String, val price: String?, val validity: String?, val rateLimit: String = "", val sharedUsers: String = "1")

object Plans {
    /** Tarifs affichés : profils qui ont un prix, du moins cher au plus cher ; celui du milieu est « conseillé ». */
    fun from(profiles: List<ProfileIn>, currency: String, max: Int = 6): List<Plan> {
        val priced = profiles.filter { it.name != "default" && (it.price?.toLongOrNull() ?: 0L) > 0 }
            .sortedBy { it.price!!.toLong() }.take(max)
        return priced.mapIndexed { i, p ->
            val (fr, en) = p.validity?.let { duration(it) } ?: (p.name to p.name)
            Plan(fr, en, money(p.price!!.toLong(), currency), speed(p.rateLimit), p.sharedUsers.toIntOrNull() ?: 1,
                featured = priced.size >= 3 && i == priced.size / 2)
        }
    }

    /** « 1d » → « 1 jour », « 7d » → « 1 semaine », « 30d » → « 1 mois », « 3h » → « 3 heures »… (français, anglais). */
    fun duration(v: String): Pair<String, String>? {
        val m = Regex("(\\d+)([wdhms])").findAll(v.trim().lowercase())
        var s = 0L
        var any = false
        for (x in m) { any = true; s += x.groupValues[1].toLong() * when (x.groupValues[2]) { "w" -> 604800L; "d" -> 86400L; "h" -> 3600L; "m" -> 60L; else -> 1L } }
        Regex("^(\\d+):(\\d\\d):(\\d\\d)$").find(v.trim())?.let { t -> any = true; s += t.groupValues[1].toLong() * 3600 + t.groupValues[2].toLong() * 60 + t.groupValues[3].toLong() }
        if (!any || s <= 0) return null
        fun pl(n: Long, fr: String, frs: String, en: String) = "$n ${if (n > 1) frs else fr}" to "$n ${if (n > 1) en + "s" else en}"
        val day = 86400L
        return when {
            s % (30 * day) == 0L -> pl(s / (30 * day), "mois", "mois", "month")
            s % (7 * day) == 0L -> pl(s / (7 * day), "semaine", "semaines", "week")
            s % day == 0L -> pl(s / day, "jour", "jours", "day")
            s > day -> { val d = s / day; val h = (s % day) / 3600; "$d j ${h} h" to "$d d ${h} h" }
            s % 3600 == 0L -> pl(s / 3600, "heure", "heures", "hour")
            s > 3600 -> { val h = s / 3600; val mi = (s % 3600) / 60; "$h h ${mi.toString().padStart(2, '0')}" to "$h h ${mi.toString().padStart(2, '0')}" }
            else -> pl(maxOf(1, s / 60), "minute", "minutes", "minute")
        }
    }

    /** Limite de débit RouterOS (« envoi/réception ») → vitesse de téléchargement : « 2M/5M » → « 5 Mb/s ». */
    fun speed(rate: String): String? {
        val first = rate.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val down = first.split('/').let { it.getOrNull(1) ?: it[0] }
        val m = Regex("^(\\d+(?:\\.\\d+)?)([kKmMgG]?)$").matchEntire(down) ?: return null
        val n = m.groupValues[1].toDouble()
        val bps = n * when (m.groupValues[2].lowercase()) { "k" -> 1e3; "m" -> 1e6; "g" -> 1e9; else -> 1.0 }
        if (bps <= 0) return null
        return if (bps >= 1e6) "${trim(bps / 1e6)} Mb/s" else "${trim(bps / 1e3)} kb/s"
    }

    private fun trim(d: Double) = if (d == Math.floor(d)) d.toLong().toString() else String.format(java.util.Locale.US, "%.1f", d).replace('.', ',')

    fun money(n: Long, cur: String) = n.toString().reversed().chunked(3).joinToString(" ").reversed() + (if (cur.isBlank()) "" else " $cur")
}

/** Mode de connexion compris d'après la page actuelle du routeur et ses tickets. */
object ModeDetector {
    data class Detection(val mode: PortalMode, val reason: String)

    /** [tickets] : (identifiant, mot de passe) des tickets du routeur. */
    fun detect(loginHtml: String?, tickets: List<Pair<String, String>>): Detection {
        val t = tickets.filter { it.first.isNotBlank() && !it.first.startsWith("T-") && it.first != "default-trial" }
        if (t.size >= 5) {
            val same = t.count { it.first == it.second }.toDouble() / t.size
            val pct = (same * 100).toInt()
            return when {
                same >= 0.8 -> Detection(PortalMode.CODE, "$pct % de vos tickets ont le même code et mot de passe : un seul champ suffit.")
                same <= 0.2 -> Detection(PortalMode.USER_PASS, "Vos tickets ont un identifiant et un mot de passe différents.")
                else -> Detection(PortalMode.SMART, "Vous avez les deux sortes de tickets ($pct % « code seul ») : le mot de passe devient facultatif.")
            }
        }
        val h = loginHtml.orEmpty()
        if (h.isBlank()) return Detection(PortalMode.CODE, "Mode le plus courant avec Mikhmon (code = mot de passe).")
        // Page installée par l'application : son mode est écrit dedans.
        Regex("var M='(code|up|smart)'").find(h)?.let { m ->
            val mode = when (m.groupValues[1]) { "up" -> PortalMode.USER_PASS; "smart" -> PortalMode.SMART; else -> PortalMode.CODE }
            return Detection(mode, "Mode de votre portail actuel : ${mode.label.lowercase()}.")
        }
        val copies = Regex("password\\.value\\s*=\\s*[^;]*username\\.value", RegexOption.IGNORE_CASE).containsMatchIn(h)
        val visible = Regex("<input[^>]*>", RegexOption.IGNORE_CASE).findAll(h).map { it.value }
            .any { tag -> Regex("name\\s*=\\s*[\"']?password", RegexOption.IGNORE_CASE).containsMatchIn(tag) &&
                !Regex("type\\s*=\\s*[\"']?hidden", RegexOption.IGNORE_CASE).containsMatchIn(tag) }
        return when {
            copies && visible -> Detection(PortalMode.SMART, "Votre page actuelle accepte le code seul et le mot de passe.")
            copies || !visible -> Detection(PortalMode.CODE, "Votre page actuelle ne demande que le code du ticket.")
            else -> Detection(PortalMode.USER_PASS, "Votre page actuelle demande un identifiant et un mot de passe.")
        }
    }
}

internal object Html {
    /** Texte saisi → HTML (sans balises, « $ » neutralisé : RouterOS le prendrait pour une variable). */
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;").replace("$", "&#36;")

    /** SVG → url(data:…) pour le CSS. */
    fun svgUrl(svg: String) = "url(\"data:image/svg+xml," + svg.trim().replace("%", "%25").replace("#", "%23").replace("<", "%3C").replace(">", "%3E")
        .replace("\"", "'").replace("\n", " ") + "\")"

    /** #rrggbb + opacité → rgba(). */
    fun rgba(hex: String, a: Double): String {
        val h = hex.removePrefix("#")
        if (h.length != 6) return hex
        return "rgba(${h.substring(0, 2).toInt(16)},${h.substring(2, 4).toInt(16)},${h.substring(4, 6).toInt(16)},$a)"
    }

    /** Initiales du nom du Wi-Fi (« Wifi Zone Ouaga » → « WZ »). */
    fun initials(name: String): String {
        val w = name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
        return when {
            w.isEmpty() -> "W"
            w.size == 1 -> w[0].take(2).uppercase()
            else -> (w[0].take(1) + w[1].take(1)).uppercase()
        }
    }

    /** Générateur pseudo-aléatoire stable (décors : étoiles, fenêtres…). */
    class Rnd(seed: Long) {
        private var s = seed
        fun next(): Double { s = (s * 6364136223846793005L + 1442695040888963407L); return ((s ushr 11) and ((1L shl 53) - 1)).toDouble() / (1L shl 53) }
        fun range(a: Double, b: Double) = a + (b - a) * next()
        fun int(a: Int, b: Int) = a + (next() * (b - a + 1)).toInt().coerceAtMost(b - a)
    }
}
