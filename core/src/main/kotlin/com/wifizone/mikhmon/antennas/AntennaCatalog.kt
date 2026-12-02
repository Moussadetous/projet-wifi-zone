package com.wifizone.mikhmon.antennas

/**
 * Antennes Wi-Fi extérieures courantes : réglages d'usine (adresse, identifiants, Wi-Fi de réglage), modes possibles
 * et chemin dans leur interface. Sources : guides et FAQ des fabricants (Wavlink WL-WN570HA1, Tenda O3/O6,
 * TP-Link Pharos, Ubiquiti airOS, MikroTik, Cambium ePMP) ; quand une valeur varie selon le modèle, l'étiquette au dos
 * de l'antenne fait foi et l'application la demande.
 */

/** Ce que l'antenne doit faire. */
enum class AntennaMode(val label: String, val explain: String) {
    AP("Point d'accès", "L'antenne diffuse le Wi-Fi de vos clients. Elle est branchée au MikroTik par le câble."),
    PTP_MASTER("Point à point — émetteur", "Côté MikroTik : envoie la connexion vers une antenne éloignée (lien entre deux sites)."),
    PTP_SLAVE("Point à point — récepteur", "Côté éloigné : reçoit la connexion de l'antenne émettrice et la donne par le câble."),
    REPEATER("Répéteur", "Capte un Wi-Fi existant et le rediffuse plus loin, avec le même nom ou un autre."),
    CLIENT("Client (CPE)", "Capte un Wi-Fi lointain (fournisseur, autre site) et le donne par le câble."),
}

/** Marque d'antenne et ses réglages d'usine. */
data class AntennaBrand(
    val id: String,
    val name: String,
    /** Modèles courants (affichés). */
    val models: String,
    /** Noms de Wi-Fi diffusés par défaut. */
    val ssid: List<Regex>,
    /** Préfixes d'adresse MAC du fabricant (BSSID). */
    val ouis: List<String>,
    /** Adresses de l'interface, dans l'ordre d'essai. */
    val ips: List<String>,
    /** Identifiants d'usine (identifiant, mot de passe) ; identifiant vide = mot de passe seul. */
    val logins: List<Pair<String, String>>,
    /** L'antenne diffuse-t-elle un Wi-Fi de réglage en sortie d'usine ? */
    val setupWifi: Boolean,
    /** Donne-t-elle une adresse au téléphone (DHCP) sur ce Wi-Fi ? (null : selon le modèle) */
    val dhcp: Boolean?,
    /** Nom de chaque mode dans l'interface de l'antenne (absent : mode non proposé). */
    val modes: Map<AntennaMode, String>,
    /** Où changer le nom et le mot de passe du Wi-Fi. */
    val wifiSteps: List<String>,
    /** Où choisir le mode. */
    val modeSteps: String,
    /** Remarques (première connexion, réinitialisation…). */
    val notes: List<String>,
    /** Mots qui reconnaissent son interface web. */
    val fingerprints: List<String>,
    /** Réglage direct possible (API RouterOS). */
    val direct: Boolean = false,
)

object AntennaCatalog {
    private fun rx(vararg p: String) = p.map { Regex(it, RegexOption.IGNORE_CASE) }

    val UBIQUITI = AntennaBrand(
        "ubiquiti", "Ubiquiti (airMAX)", "NanoStation, LiteBeam, PowerBeam, NanoBeam, Rocket, Bullet",
        rx("^(ubnt|airos|nanostation|nsm\\d|ns-?5|litebeam|lbe-|powerbeam|pbe-|nanobeam|nbe-|loco|rocket|bullet)"),
        listOf("00:15:6D", "00:27:22", "04:18:D6", "18:E8:29", "24:5A:4C", "24:A4:3C", "44:D9:E7", "68:72:51", "68:D7:9A", "70:A7:41",
            "74:83:C2", "74:AC:B9", "78:45:58", "78:8A:20", "80:2A:A8", "94:2A:6F", "B4:FB:E4", "D0:21:F9", "DC:9F:DB", "E0:63:DA",
            "E4:38:83", "F0:9F:C2", "F4:92:BF", "F4:E2:C6", "FC:EC:DA"),
        listOf("192.168.1.20", "192.168.1.1"), listOf("ubnt" to "ubnt"), setupWifi = false, dhcp = false,
        modes = mapOf(AntennaMode.AP to "Access Point", AntennaMode.PTP_MASTER to "Access Point PtP (ou Access Point + WDS)",
            AntennaMode.PTP_SLAVE to "Station PtP (ou Station + WDS)", AntennaMode.CLIENT to "Station"),
        wifiSteps = listOf("Onglet « Wireless » (icône antenne)", "SSID : le nom du Wi-Fi", "Security : WPA2-AES, puis « WPA Preshared Key » : le mot de passe",
            "« Save Changes » (ou « Change » puis « Apply » en haut de page)"),
        modeSteps = "Onglet « Wireless » › « Wireless Mode »",
        notes = listOf("Identifiants d'usine : ubnt / ubnt. À la première connexion, airOS demande un nouveau mot de passe et le pays.",
            "En sortie d'usine, l'antenne est en mode Station : elle ne diffuse pas de Wi-Fi de réglage. Branchez-la au MikroTik (PoE) ou réglez-la avec l'application UISP (Bluetooth) sur les modèles AC récents.",
            "Adresse : 192.168.1.20 (airRouter : 192.168.1.1) ; depuis airOS 6.3.2 elle prend d'abord une adresse par DHCP.",
            "Réinitialisation : bouton Reset maintenu 10 secondes."),
        fingerprints = listOf("airos", "ubiquiti", "ubnt", "airmax", "login.cgi", "uisp"),
    )

    val MIKROTIK = AntennaBrand(
        "mikrotik", "MikroTik", "cAP, wAP, hAP, Groove, SXT, LHG, Disc, mANTBox",
        rx("^mikrotik(-|$|\\b)"),
        listOf("00:0C:42", "08:55:31", "18:FD:74", "2C:C8:1B", "48:8F:5A", "48:A9:8A", "4C:5E:0C", "64:D1:54", "6C:3B:6B", "74:4D:28",
            "78:9A:18", "B8:69:F4", "C4:AD:34", "CC:2D:E0", "D4:01:C3", "D4:CA:6D", "DC:2C:6E", "E4:8D:8C", "F4:1E:57"),
        listOf("192.168.88.1"), listOf("admin" to ""), setupWifi = true, dhcp = true,
        modes = mapOf(AntennaMode.AP to "ap-bridge", AntennaMode.PTP_MASTER to "bridge", AntennaMode.PTP_SLAVE to "station-bridge",
            AntennaMode.CLIENT to "station"),
        wifiSteps = listOf("Wireless (ou WiFi) › interface wlan1", "SSID : le nom du Wi-Fi", "Security Profiles : WPA2 PSK et le mot de passe"),
        modeSteps = "Wireless › wlan1 › Mode",
        notes = listOf("Réglage direct par l'application (comme votre routeur).",
            "Identifiant admin ; pas de mot de passe sur les anciens modèles, sinon il est imprimé sur l'étiquette.",
            "Les modèles d'intérieur (cAP, wAP, hAP) diffusent un Wi-Fi « MikroTik-… » ; les modèles point à point (SXT, LHG) se règlent par le câble."),
        fingerprints = listOf("routeros", "mikrotik", "webfig"), direct = true,
    )

    val COMFAST = AntennaBrand(
        "comfast", "Comfast", "CF-E314N, CF-E312A, CF-E130N, CF-E5, CF-E110N",
        rx("^comfast", "^cf[-_ ]?e?\\d", "^wifi-[0-9a-f]{4}$"),
        listOf("40:A5:EF"),
        listOf("192.168.10.1", "192.168.1.1"), listOf("admin" to "admin", "" to "admin"), setupWifi = true, dhcp = true,
        modes = mapOf(AntennaMode.AP to "AP", AntennaMode.REPEATER to "Repeater", AntennaMode.CLIENT to "Client",
            AntennaMode.PTP_MASTER to "AP (avec WDS / Bridge)", AntennaMode.PTP_SLAVE to "Client (avec WDS / Bridge)"),
        wifiSteps = listOf("Menu « Wireless » (ou « Wireless Settings »)", "SSID : le nom du Wi-Fi", "Encryption : WPA2-PSK, puis « Key » : le mot de passe",
            "« Apply » / « Save »"),
        modeSteps = "Page d'accueil ou menu « Operation Mode » / « Mode »",
        notes = listOf("Identifiants d'usine : admin / admin (certains modèles : mot de passe admin seul).",
            "Wi-Fi d'usine : COMFAST_XXXX (4 derniers caractères de l'adresse MAC), sans mot de passe.",
            "Réinitialisation : bouton Reset maintenu 10 secondes."),
        fingerprints = listOf("comfast", "four seas", "cf-e"),
    )

    val WAVLINK = AntennaBrand(
        "wavlink", "Wavlink", "WL-WN570HA1, WL-WN570HA2, WL-WN572HG3, Aerial HD",
        rx("^wavlink"),
        emptyList(),
        listOf("192.168.10.1", "192.168.20.1"), listOf("" to "admin", "admin" to "admin"), setupWifi = true, dhcp = true,
        modes = mapOf(AntennaMode.AP to "AP Mode", AntennaMode.REPEATER to "Repeater Mode", AntennaMode.CLIENT to "WISP Mode",
            AntennaMode.PTP_MASTER to "AP Mode (WDS)", AntennaMode.PTP_SLAVE to "Repeater / WISP Mode (WDS)"),
        wifiSteps = listOf("« Wireless » (ou l'assistant « Setup Wizard »)", "SSID : le nom du Wi-Fi", "Security : WPA2-PSK, puis le mot de passe", "« Apply »"),
        modeSteps = "« Setup Wizard » : choisissez le mode en haut de page",
        notes = listOf("Mot de passe d'usine : admin (pas d'identifiant).", "Wi-Fi d'usine : WAVLINK-N (2,4 GHz) et WAVLINK-AC (5 GHz), sans mot de passe.",
            "Adresse : 192.168.10.1."),
        fingerprints = listOf("wavlink", "winstars"),
    )

    val TPLINK = AntennaBrand(
        "tplink", "TP-Link (Pharos)", "CPE210, CPE220, CPE510, CPE605, WBS210",
        rx("^tp-?link[_-]", "^pharos"),
        emptyList(),
        listOf("192.168.0.254", "192.168.0.1"), listOf("admin" to "admin"), setupWifi = true, dhcp = false,
        modes = mapOf(AntennaMode.AP to "Access Point", AntennaMode.CLIENT to "Client", AntennaMode.REPEATER to "Repeater (Range Extender)",
            AntennaMode.PTP_MASTER to "Access Point", AntennaMode.PTP_SLAVE to "Client"),
        wifiSteps = listOf("« Quick Setup » ou onglet « Wireless »", "SSID : le nom du Wi-Fi", "Security : WPA-PSK / WPA2-PSK, puis « PSK Password »", "« Save » puis « Apply »"),
        modeSteps = "« Quick Setup » › « Operation Mode »",
        notes = listOf("Identifiants d'usine : admin / admin ; adresse 192.168.0.254.",
            "Elle ne donne pas d'adresse : réglez le téléphone en IP fixe 192.168.0.100 (voir le guide).",
            "Pour un lien point à point, TP-Link conseille une antenne en « Access Point » et l'autre en « Client »."),
        fingerprints = listOf("tp-link", "tplink", "pharos"),
    )

    val TENDA = AntennaBrand(
        "tenda", "Tenda (série O)", "O1, O3, O4, O6, O8, O9",
        rx("^tenda[_-]"),
        listOf("C8:3A:35", "04:95:E6", "50:2B:73", "D8:32:14", "B0:DF:C1", "CC:2D:21", "E8:65:D4"),
        listOf("192.168.2.1", "192.168.0.1"), listOf("admin" to "admin"), setupWifi = true, dhcp = false,
        modes = mapOf(AntennaMode.AP to "AP", AntennaMode.CLIENT to "Client (ou WISP)", AntennaMode.REPEATER to "Universal Repeater",
            AntennaMode.PTP_MASTER to "AP", AntennaMode.PTP_SLAVE to "Client"),
        wifiSteps = listOf("« Quick Setup » (ou « Wireless › Basic »)", "SSID : le nom du Wi-Fi", "Security : WPA2-PSK, puis « Key »", "« Save »"),
        modeSteps = "« Quick Setup » › mode de fonctionnement",
        notes = listOf("Identifiants d'usine : admin / admin ; adresse 192.168.2.1. Le mode d'usine est « AP ».",
            "Elle ne donne pas toujours d'adresse : réglez le téléphone en IP fixe 192.168.2.100 si besoin.",
            "Le mode P2MP n'accepte que WEP ou aucune sécurité : préférez AP + Client."),
        fingerprints = listOf("tenda"),
    )

    val CAMBIUM = AntennaBrand(
        "cambium", "Cambium (ePMP / Force)", "ePMP 1000, 2000, 3000, Force 180, 190, 200, 300",
        rx("^(cambium|epmp|cnpilot)"),
        listOf("58:C1:7A", "00:04:56"),
        listOf("192.168.0.1", "192.168.0.2", "169.254.1.1"), listOf("admin" to "admin"), setupWifi = false, dhcp = false,
        modes = mapOf(AntennaMode.AP to "Access Point", AntennaMode.PTP_MASTER to "Access Point (PTP)", AntennaMode.PTP_SLAVE to "Subscriber Module",
            AntennaMode.CLIENT to "Subscriber Module"),
        wifiSteps = listOf("« Configuration › Radio »", "SSID : le nom du réseau", "« Configuration › Security » : WPA2, puis la clé", "« Save » puis « Reboot »"),
        modeSteps = "« Configuration › Radio › Device Mode »",
        notes = listOf("Identifiants d'usine : admin / admin ; adresse 192.168.0.1 (point d'accès) ou 192.168.0.2 (abonné).",
            "Pas de Wi-Fi de réglage : branchez l'antenne au MikroTik par le câble."),
        fingerprints = listOf("cambium", "epmp", "cnpilot"),
    )

    /** Antenne inconnue : on essaie les réglages les plus courants. */
    val OTHER = AntennaBrand(
        "autre", "Autre antenne", "OpenWrt, Mercusys, Totolink, Netis…",
        emptyList(), emptyList(),
        listOf("192.168.1.1", "192.168.0.1", "192.168.10.1", "192.168.1.254", "192.168.0.254"),
        listOf("admin" to "admin", "admin" to "", "root" to "", "" to "admin", "user" to "user"), setupWifi = true, dhcp = null,
        modes = mapOf(AntennaMode.AP to "AP / Access Point", AntennaMode.CLIENT to "Client / Station / WISP", AntennaMode.REPEATER to "Repeater",
            AntennaMode.PTP_MASTER to "AP / Bridge (WDS)", AntennaMode.PTP_SLAVE to "Client / Station (WDS)"),
        wifiSteps = listOf("Menu « Wireless » / « Wi-Fi »", "SSID : le nom du Wi-Fi", "Sécurité WPA2-PSK et le mot de passe", "Enregistrer / Appliquer"),
        modeSteps = "Menu « Mode » / « Operation Mode » / « Network Mode »",
        notes = listOf("Les identifiants et l'adresse sont imprimés sur l'étiquette au dos de l'antenne."),
        fingerprints = listOf("luci", "openwrt", "mercusys", "totolink", "netis"),
    )

    val brands = listOf(MIKROTIK, COMFAST, WAVLINK, UBIQUITI, TPLINK, TENDA, CAMBIUM, OTHER)

    fun byId(id: String) = brands.firstOrNull { it.id == id } ?: OTHER

    /** Antenne reconnue d'après le nom du Wi-Fi et l'adresse MAC de l'émetteur (null : pas une antenne connue). */
    fun identify(ssid: String, bssid: String = ""): AntennaBrand? {
        val s = ssid.trim().removeSurrounding("\"")
        brands.firstOrNull { b -> b.ssid.any { it.containsMatchIn(s) } }?.let { return it }
        val mac = bssid.uppercase().replace('-', ':')
        if (mac.length >= 8) brands.firstOrNull { b -> b.ouis.any { mac.startsWith(it) } }?.let { return it }
        return null
    }

    /** Marque reconnue d'après l'interface web (titre, contenu, en-têtes). */
    fun fingerprint(text: String): AntennaBrand? {
        val t = text.lowercase()
        return brands.filter { it !== OTHER }.firstOrNull { b -> b.fingerprints.any { t.contains(it) } }
            ?: OTHER.takeIf { OTHER.fingerprints.any { t.contains(it) } }
    }

    /** Adresses à essayer : la passerelle du Wi-Fi d'abord, puis celles de la marque, puis les plus courantes. */
    fun candidates(brand: AntennaBrand?, gateway: String?): List<String> =
        (listOfNotNull(gateway?.takeIf { it.isNotBlank() && it != "0.0.0.0" }) + (brand?.ips ?: emptyList()) + brands.flatMap { it.ips }).distinct()

    /** Adresse fixe à donner au téléphone pour joindre [deviceIp] (même réseau /24). */
    fun staticIpFor(deviceIp: String): String {
        val p = deviceIp.split('.')
        if (p.size != 4) return "192.168.1.100"
        val last = p[3].toIntOrNull() ?: 1
        return "${p[0]}.${p[1]}.${p[2]}.${if (last == 100) 101 else 100}"
    }
}
