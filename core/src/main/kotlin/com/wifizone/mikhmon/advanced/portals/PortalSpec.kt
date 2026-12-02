package com.wifizone.mikhmon.advanced.portals

/** Disposition de la page de connexion. */
enum class Layout { CENTER, BANNER, SPLIT, TICKET, MINIMAL, SCENE, TABS, DASH }

/** Fond de la carte : clair, sombre, verre sombre, verre clair, sans carte. */
enum class Surface { LIGHT, DARK, GLASS, FROST, NONE }

/** Présentation des tarifs. */
enum class PlanStyle { LIST, CARDS, PILLS, STUBS, TABLE }

enum class Font(val css: String) {
    SANS("system-ui,-apple-system,'Segoe UI',Roboto,'Helvetica Neue',Arial,sans-serif"),
    SERIF("Georgia,'Times New Roman','Noto Serif',serif"),
    ROUND("ui-rounded,'SF Pro Rounded',Nunito,system-ui,-apple-system,Roboto,sans-serif"),
    MONO("ui-monospace,'SF Mono',Menlo,Consolas,'Roboto Mono','Courier New',monospace"),
    CONDENSED("'Roboto Condensed','Arial Narrow',sans-serif-condensed,system-ui,sans-serif"),
}

/** Couleurs d'un modèle. Les couleurs de la carte se déduisent de [Surface] si elles ne sont pas données. */
data class Palette(
    val bg: String, val bg0: String, val accent: String, val accent2: String,
    val onAccent: String = "#ffffff",
    val surface: String? = null, val text: String? = null, val muted: String? = null, val line: String? = null, val field: String? = null,
    /** Texte posé sur le fond (hors carte). */
    val hero: String = "#ffffff", val heroMuted: String = "rgba(255,255,255,.78)",
    val shadow: String? = null,
)

/** Un modèle de portail. */
data class Spec(
    val id: String, val name: String, val tier: Tier, val pitch: String,
    val layout: Layout, val surface: Surface, val plans: PlanStyle, val decor: String, val palette: Palette,
    val font: Font = Font.SANS, val titleFont: Font = font, val icon: Glyph = Glyph.WIFI, val monogram: Boolean = false,
    val radius: Int = 22, val welcome: String = "Connexion rapide et sécurisée", val welcomeEn: String = "Fast and secure connection",
    /** CSS propre au modèle (ajouté en dernier). */
    val css: String = "",
)

/** Icônes (grille 24 × 24, traits). */
enum class Glyph(val path: String) {
    WIFI("<path d='M2 8.8a15 15 0 0 1 20 0'/><path d='M5 12.6a10 10 0 0 1 14 0'/><path d='M8.5 16.3a5 5 0 0 1 7 0'/><circle cx='12' cy='19.6' r='1.4' fill='currentColor' stroke='none'/>"),
    CUP("<path d='M4 9h13v4.5A5.5 5.5 0 0 1 11.5 19h-2A5.5 5.5 0 0 1 4 13.5z'/><path d='M17 10.5h1.2a2.6 2.6 0 0 1 0 5.2H17'/><path d='M8 2.8c0 1.4 1 1.6 1 3M12 2.8c0 1.4 1 1.6 1 3'/><path d='M3 22h15'/>"),
    BED("<path d='M3 19V6'/><path d='M3 15h18v4'/><path d='M21 15v-2.5a3 3 0 0 0-3-3h-7V15'/><circle cx='7' cy='11.5' r='2'/>"),
    CAP("<path d='M2 9.5 12 5l10 4.5-10 4.5z'/><path d='M6 11.4V16c0 1.4 2.7 3 6 3s6-1.6 6-3v-4.6'/><path d='M22 9.5v5.5'/>"),
    HEART("<path d='M12 20.5s-7.5-4.6-9.3-9.3A4.9 4.9 0 0 1 12 7a4.9 4.9 0 0 1 9.3 4.2C19.5 15.9 12 20.5 12 20.5z'/>"),
    BAG("<path d='M5 8h14l-1.1 12.2a1.6 1.6 0 0 1-1.6 1.4H7.7a1.6 1.6 0 0 1-1.6-1.4z'/><path d='M9 10V6.5a3 3 0 0 1 6 0V10'/>"),
    GAME("<path d='M7 7.5h10a5 5 0 0 1 5 5v.5a3.8 3.8 0 0 1-6.9 2.2L14 13.5h-4l-1.1 1.7A3.8 3.8 0 0 1 2 13v-.5a5 5 0 0 1 5-5z'/><path d='M7.5 9.5v3.5M5.75 11.25h3.5'/><circle cx='16' cy='10.5' r='.9' fill='currentColor'/><circle cx='18' cy='12.5' r='.9' fill='currentColor'/>"),
    STAR("<path d='M12 2.8l2.7 5.8 6.3.7-4.7 4.3 1.3 6.2L12 16.7l-5.6 3.1 1.3-6.2L3 9.3l6.3-.7z'/>"),
    CROSS("<rect x='3' y='3' width='18' height='18' rx='5'/><path d='M12 7.5v9M7.5 12h9'/>"),
    BUS("<rect x='4' y='3' width='16' height='15' rx='3'/><path d='M4 10.5h16'/><path d='M7.5 21v-3M16.5 21v-3'/><circle cx='8' cy='14.2' r='1' fill='currentColor'/><circle cx='16' cy='14.2' r='1' fill='currentColor'/><path d='M9 6.5h6'/>"),
    CASE("<rect x='3' y='7' width='18' height='13' rx='2.5'/><path d='M9 7V5.2A2.2 2.2 0 0 1 11.2 3h1.6A2.2 2.2 0 0 1 15 5.2V7'/><path d='M3 12.5h18'/><path d='M12 11v3'/>"),
    CROWN("<path d='M3 8.5l4.5 3.8L12 5l4.5 7.3L21 8.5 19.2 18H4.8z'/><path d='M5 21h14'/>"),
    PLANET("<circle cx='12' cy='12' r='5.6'/><path d='M4.2 15.8C2.6 17.6 2.4 19 3.4 19.6c1.7 1 6.6-.9 11-4.2s7.4-7.2 6.5-9c-.5-1-2-1-4 .1'/>"),
    LEAF("<path d='M4.5 19.5C4.5 10 10.5 4.5 20 4.5c0 9.5-5.5 15.5-15 15'/><path d='M4.5 19.5c3-4.2 6.2-6.8 10.3-8.8'/>"),
    SUN("<circle cx='12' cy='12' r='4.2'/><path d='M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M5.3 18.7l1.6-1.6M17.1 6.9l1.6-1.6'/>"),
    BOLT("<path d='M13.5 2.5 4.5 14h7l-1 7.5 9-11.5h-7z'/>"),
    GEM("<path d='M6.5 3.5h11l4 5.5L12 21 2.5 9z'/><path d='M2.5 9h19M9 3.5 7.5 9 12 21l4.5-12L15 3.5'/>"),
    ;

    fun svg(cls: String = "", size: Int = 24) =
        "<svg class='$cls' viewBox='0 0 24 24' width='$size' height='$size' fill='none' stroke='currentColor' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'>$path</svg>"
}

/** Petites icônes de l'interface. */
internal object Ico {
    private fun s(p: String, cls: String = "i") = "<svg class='$cls' viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'>$p</svg>"
    val arrow = s("<path d='M5 12h14M13 6l6 6-6 6'/>")
    val lock = s("<rect x='4.5' y='10.5' width='15' height='10' rx='2.5'/><path d='M8 10.5V7.5a4 4 0 0 1 8 0v3'/>")
    val eye = s("<path d='M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z'/><circle cx='12' cy='12' r='3'/>", "i eye1") +
        s("<path d='M3 3l18 18'/><path d='M10.6 5.1A10.8 10.8 0 0 1 12 5c6.4 0 10 7 10 7a17.6 17.6 0 0 1-3.2 4.1M6.6 6.6C3.7 8.4 2 12 2 12s3.6 7 10 7a9.8 9.8 0 0 0 5.4-1.6'/><path d='M9.9 9.9a3 3 0 0 0 4.2 4.2'/>", "i eye2")
    val alert = s("<circle cx='12' cy='12' r='9.5'/><path d='M12 7.5v5.5M12 16.5v.01'/>")
    val clock = s("<circle cx='12' cy='12' r='9'/><path d='M12 7v5l3.2 2'/>")
    val speed = s("<path d='M4.5 17.5a8.5 8.5 0 1 1 15 0'/><path d='M12 13l4-4.5'/>")
    val devices = s("<rect x='3' y='5' width='13' height='10' rx='1.8'/><path d='M7 19h5'/><rect x='17.5' y='9' width='4' height='11' rx='1.2'/>")
    val phone = s("<path d='M5 3.5h3.2l1.6 4.2-2.1 1.4a11 11 0 0 0 7.2 7.2l1.4-2.1 4.2 1.6V19a2 2 0 0 1-2 2A16.5 16.5 0 0 1 3 5.5a2 2 0 0 1 2-2z'/>")
    val wa = "<svg class='i' viewBox='0 0 24 24' fill='currentColor'><path d='M12 2.2A9.8 9.8 0 0 0 3.6 17l-1.4 4.8 4.9-1.3A9.8 9.8 0 1 0 12 2.2zm0 17.9a8.1 8.1 0 0 1-4.2-1.2l-.3-.2-2.9.8.8-2.8-.2-.3A8.1 8.1 0 1 1 12 20.1zm4.5-6.1c-.2-.1-1.5-.7-1.7-.8s-.4-.1-.6.1-.7.8-.8 1-.3.2-.5.1a6.6 6.6 0 0 1-3.3-2.9c-.2-.4.2-.4.7-1.3.1-.2 0-.3 0-.4l-.8-1.8c-.2-.5-.4-.4-.6-.4h-.5a1 1 0 0 0-.7.3 2.9 2.9 0 0 0-.9 2.2 5.1 5.1 0 0 0 1.1 2.7 11.6 11.6 0 0 0 4.4 3.9c1.6.7 2.3.8 3.1.6a2.6 2.6 0 0 0 1.7-1.2 2.1 2.1 0 0 0 .1-1.2c0-.1-.2-.2-.5-.3z'/></svg>"
    val info = s("<circle cx='12' cy='12' r='9.5'/><path d='M12 11v6M12 7.5v.01'/>")
    val pin = s("<path d='M12 21s-7-6.1-7-11.5a7 7 0 0 1 14 0C19 14.9 12 21 12 21z'/><circle cx='12' cy='9.5' r='2.5'/>")
    val check = s("<path d='M5 12.5l4.5 4.5L19 7.5'/>")
    val shield = s("<path d='M12 3 4.5 6v5.5c0 4.6 3.1 8.3 7.5 9.5 4.4-1.2 7.5-4.9 7.5-9.5V6z'/><path d='M8.8 12.2l2.2 2.2 4.3-4.6'/>")
    val down = s("<path d='M12 4v12M6.5 10.5 12 16l5.5-5.5'/><path d='M5 20h14'/>")
    val up = s("<path d='M12 20V8M6.5 13.5 12 8l5.5 5.5'/><path d='M5 4h14'/>")
    val logout = s("<path d='M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3'/><path d='M10 16l-4-4 4-4M6 12h10'/>")
    val wave = s("<path d='M7 11.5V6.2a1.5 1.5 0 0 1 3 0v5M10 10.5V4.7a1.5 1.5 0 0 1 3 0v5.8M13 10.5V5.7a1.5 1.5 0 0 1 3 0v6.8M16 9.5a1.5 1.5 0 0 1 3 0V14a7 7 0 0 1-7 7h-.6a6.4 6.4 0 0 1-5.3-2.8L3.6 14.6a1.6 1.6 0 0 1 2.6-1.8L7 14'/>")
    val retry = s("<path d='M20 11a8 8 0 1 0-2.3 5.7'/><path d='M20 4.5V11h-6.5'/>")
}
