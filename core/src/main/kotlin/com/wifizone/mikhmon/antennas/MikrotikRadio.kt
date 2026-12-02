package com.wifizone.mikhmon.antennas

import com.wifizone.mikhmon.RouterOs

/**
 * Réglage direct d'une antenne MikroTik par l'API RouterOS : nom du Wi-Fi, mot de passe, mode.
 * Gère l'ancien paquet « wireless » (RouterOS 6 et 7) et le nouveau « wifi » (RouterOS 7.13+, modèles AX).
 */
object MikrotikRadio {
    /** La connexion s'est coupée pendant la dernière commande : la radio a redémarré avec les nouveaux réglages. */
    class LinkDropped : Exception("La connexion à l'antenne s'est coupée pendant l'enregistrement : c'est normal, elle redémarre son Wi-Fi.")

    private fun lastStep(f: () -> Unit) {
        try { f() } catch (e: com.wifizone.mikhmon.RouterOsException) {
            if (e.kind == com.wifizone.mikhmon.RouterOsException.Kind.CONNECTION) throw LinkDropped() else throw e
        }
    }

    enum class Pkg { WIRELESS, WIFI }

    data class Radio(val id: String, val name: String, val pkg: Pkg, val mode: String, val ssid: String, val band: String, val secured: Boolean, val running: Boolean)

    const val PROFILE = "mikhmon-antenne"

    fun radios(r: RouterOs): List<Radio> {
        val wifi = runCatching { r.command("/interface/wifi/print") }.getOrDefault(emptyList())
        if (wifi.isNotEmpty()) return wifi.map {
            Radio(it[".id"].orEmpty(), it["name"].orEmpty(), Pkg.WIFI, it["configuration.mode"] ?: it["mode"].orEmpty(),
                it["configuration.ssid"] ?: it["ssid"].orEmpty(), it["channel.band"] ?: it["band"].orEmpty(),
                (it["security.authentication-types"] ?: "").isNotBlank(), it["running"] == "true")
        }
        val profiles = runCatching { r.command("/interface/wireless/security-profiles/print") }.getOrDefault(emptyList()).associateBy { it["name"].orEmpty() }
        return runCatching { r.command("/interface/wireless/print") }.getOrDefault(emptyList()).map {
            val prof = profiles[it["security-profile"].orEmpty()]
            Radio(it[".id"].orEmpty(), it["name"].orEmpty(), Pkg.WIRELESS, it["mode"].orEmpty(), it["ssid"].orEmpty(), it["band"].orEmpty(),
                prof != null && prof["mode"] != "none", it["running"] == "true")
        }
    }

    /** Valeur RouterOS du mode (null : pas possible en direct). */
    fun modeValue(pkg: Pkg, m: AntennaMode): String? = when (pkg) {
        Pkg.WIRELESS -> when (m) { AntennaMode.AP -> "ap-bridge"; AntennaMode.PTP_MASTER -> "bridge"; AntennaMode.PTP_SLAVE -> "station-bridge"; AntennaMode.CLIENT -> "station"; AntennaMode.REPEATER -> null }
        Pkg.WIFI -> when (m) { AntennaMode.AP, AntennaMode.PTP_MASTER -> "ap"; AntennaMode.PTP_SLAVE -> "station-bridge"; AntennaMode.CLIENT -> "station"; AntennaMode.REPEATER -> null }
    }

    /**
     * Applique les réglages à [radio] : mode, nom du Wi-Fi, mot de passe (vide : Wi-Fi ouvert), nom de l'antenne.
     * Renvoie les changements faits.
     */
    fun apply(r: RouterOs, radio: Radio, mode: AntennaMode, ssid: String, key: String, identity: String = ""): List<String> {
        require(ssid.isNotBlank() && ssid.length <= 32) { "Nom du Wi-Fi : 1 à 32 caractères." }
        require(key.isEmpty() || key.length in 8..63) { "Mot de passe Wi-Fi : 8 à 63 caractères (ou vide pour un Wi-Fi ouvert)." }
        val m = modeValue(radio.pkg, mode) ?: throw IllegalArgumentException("Mode « ${mode.label} » : à régler dans l'interface de l'antenne (WebFig).")
        val done = ArrayList<String>()
        if (identity.isNotBlank()) { r.command("/system/identity/set", "=name=${identity.trim()}"); done += "nom de l'antenne : ${identity.trim()}" }
        when (radio.pkg) {
            Pkg.WIRELESS -> {
                val profiles = r.command("/interface/wireless/security-profiles/print")
                val mine = profiles.firstOrNull { it["name"] == PROFILE }
                val sec = if (key.isEmpty()) listOf("=mode=none")
                else listOf("=mode=dynamic-keys", "=authentication-types=wpa2-psk", "=unicast-ciphers=aes-ccm", "=group-ciphers=aes-ccm", "=wpa2-pre-shared-key=$key")
                if (mine == null) r.command("/interface/wireless/security-profiles/add", "=name=$PROFILE", *sec.toTypedArray())
                else r.command("/interface/wireless/security-profiles/set", "=.id=${mine[".id"]}", *sec.toTypedArray())
                done += if (key.isEmpty()) "Wi-Fi ouvert (sans mot de passe)" else "mot de passe Wi-Fi WPA2 enregistré"
                done += "${radio.name} : mode ${mode.label.lowercase()} ($m), nom du Wi-Fi « $ssid »"
                // En dernier : la radio redémarre (la connexion du téléphone à l'antenne peut se couper).
                lastStep { r.command("/interface/wireless/set", "=.id=${radio.id}", "=mode=$m", "=ssid=$ssid", "=security-profile=$PROFILE", "=disabled=no") }
            }
            Pkg.WIFI -> {
                val sec = if (key.isEmpty()) listOf("=security.authentication-types=") else listOf("=security.authentication-types=wpa2-psk,wpa3-psk", "=security.passphrase=$key")
                done += if (key.isEmpty()) "Wi-Fi ouvert (sans mot de passe)" else "mot de passe Wi-Fi WPA2/WPA3 enregistré"
                done += "${radio.name} : mode ${mode.label.lowercase()} ($m), nom du Wi-Fi « $ssid »"
                lastStep { r.command("/interface/wifi/set", "=.id=${radio.id}", "=configuration.mode=$m", "=configuration.ssid=$ssid", *sec.toTypedArray(), "=disabled=no") }
            }
        }
        return done
    }
}
