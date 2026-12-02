package com.wifizone.mikhmon.advanced

import com.wifizone.mikhmon.RouterOs
import kotlin.random.Random

/**
 * Profils d'utilisateurs du hotspot au format de Mikhmon (mêmes scripts que « Ajouter un profil » de Mikhmon v3) :
 * prix et validité lus par Mikhmon et par l'application, expiration des tickets, enregistrement des ventes.
 */
object Profiles {
    /** Expiration des tickets (codes de Mikhmon). */
    enum class Expiry(val code: String, val label: String) {
        REMOVE_RECORD("remc", "Supprimer à l'expiration + enregistrer la vente"),
        NOTICE_RECORD("ntfc", "Bloquer à l'expiration + enregistrer la vente"),
        REMOVE("rem", "Supprimer à l'expiration"),
        NOTICE("ntf", "Bloquer à l'expiration"),
        NONE("0", "Pas d'expiration"),
    }

    data class NewProfile(
        val name: String, val price: Long, val sellingPrice: Long, val validity: String, val rateLimit: String = "",
        val sharedUsers: Int = 1, val expiry: Expiry = Expiry.REMOVE_RECORD, val lockMac: Boolean = false,
        val addressPool: String = "none", val parentQueue: String = "none",
    ) {
        /** Nom tel que Mikhmon l'enregistre (espaces → tirets). */
        val cleanName get() = name.trim().replace(Regex("\\s+"), "-")
    }

    /** Validité acceptée par RouterOS et Mikhmon : « 3h », « 1d », « 7d », « 1w2d », « 30d »… */
    fun validValidity(v: String) = Regex("^(\\d+[wdhms])+$").matches(v.trim())
    fun validRate(v: String) = v.isBlank() || Regex("^\\d+[kKmMgG]?(/\\d+[kKmMgG]?)?$").matches(v.trim())
    fun validName(v: String) = v.isNotBlank() && v.trim().length <= 40 && !v.contains('"') && !v.contains('\\')

    // « § » remplace « $ » (variables de RouterOS) dans les scripts ci-dessous.
    private fun ros(s: String) = s.replace('§', '$')

    /** Script « on-login » de Mikhmon v3 (adduserprofile.php), à l'identique. */
    fun onLogin(p: NewProfile): String {
        val lock = if (p.lockMac) ros("; [:local mac §\"mac-address\"; /ip hotspot user set mac-address=§mac [find where name=§user]]") else ""
        val getlock = if (p.lockMac) "Enable" else "Disable"
        val price = p.price.toString(); val sprice = p.sellingPrice.toString(); val validity = p.validity.trim()
        val record = ros("; :local mac §\"mac-address\"; :local time [/system clock get time ]; /system script add name=\"§date-|-§time-|-§user-|-$price-|-§address-|-§mac-|-$validity-|-${p.cleanName}-|-§comment\" owner=\"§month§year\" source=\"§date\" comment=\"mikhmon\"")
        val base = ros(":put (\",${p.expiry.code},$price,$validity,$sprice,,$getlock,\"); {:local comment [ /ip hotspot user get [/ip hotspot user find where name=\"§user\"] comment]; :local ucode [:pic §comment 0 2]; :if (§ucode = \"vc\" or §ucode = \"up\" or §comment = \"\") do={ :local date [ /system clock get date ];:local year [ :pick §date 7 11 ];:local month [ :pick §date 0 3 ]; /sys sch add name=\"§user\" disable=no start-date=§date interval=\"$validity\"; :delay 5s; :local exp [ /sys sch get [ /sys sch find where name=\"§user\" ] next-run]; :local getxp [len §exp]; :if (§getxp = 15) do={ :local d [:pic §exp 0 6]; :local t [:pic §exp 7 16]; :local s (\"/\"); :local exp (\"§d§s§year §t\"); /ip hotspot user set comment=\"§exp\" [find where name=\"§user\"];}; :if (§getxp = 8) do={ /ip hotspot user set comment=\"§date §exp\" [find where name=\"§user\"];}; :if (§getxp > 15) do={ /ip hotspot user set comment=\"§exp\" [find where name=\"§user\"];};:delay 5s; /sys sch remove [find where name=\"§user\"]")
        return when (p.expiry) {
            Expiry.REMOVE, Expiry.NOTICE -> "$base$lock}}"
            Expiry.REMOVE_RECORD, Expiry.NOTICE_RECORD -> "$base$record$lock}}"
            Expiry.NONE -> ":put (\",,$price,,,noexp,$getlock,\")$lock"
        }
    }

    /** Planificateur « Monitor Profile » de Mikhmon : retire (ou bloque) les tickets expirés du profil. */
    fun monitor(p: NewProfile): String {
        val mode = if (p.expiry == Expiry.NOTICE || p.expiry == Expiry.NOTICE_RECORD) "set limit-uptime=1s" else "remove"
        return ros(":local dateint do={:local montharray ( \"jan\",\"feb\",\"mar\",\"apr\",\"may\",\"jun\",\"jul\",\"aug\",\"sep\",\"oct\",\"nov\",\"dec\" );:local days [ :pick §d 4 6 ];:local month [ :pick §d 0 3 ];:local year [ :pick §d 7 11 ];:local monthint ([ :find §montharray §month]);:local month (§monthint + 1);:if ( [len §month] = 1) do={:local zero (\"0\");:return [:tonum (\"§year§zero§month§days\")];} else={:return [:tonum (\"§year§month§days\")];}}; :local timeint do={ :local hours [ :pick §t 0 2 ]; :local minutes [ :pick §t 3 5 ]; :return (§hours * 60 + §minutes) ; }; :local date [ /system clock get date ]; :local time [ /system clock get time ]; :local today [§dateint d=§date] ; :local curtime [§timeint t=§time] ; :foreach i in [ /ip hotspot user find where profile=\"${p.cleanName}\" ] do={ :local comment [ /ip hotspot user get §i comment]; :local name [ /ip hotspot user get §i name]; :local gettime [:pic §comment 12 20]; :if ([:pic §comment 3] = \"/\" and [:pic §comment 6] = \"/\") do={:local expd [§dateint d=§comment] ; :local expt [§timeint t=§gettime] ; :if ((§expd < §today and §expt < §curtime) or (§expd < §today and §expt > §curtime) or (§expd = §today and §expt < §curtime)) do={ [ /ip hotspot user $mode §i ]; [ /ip hotspot active remove [find where user=§name] ];}}}")
    }

    /** Crée le profil sur le routeur (et son planificateur d'expiration). Renvoie son identifiant. */
    fun create(r: RouterOs, p: NewProfile, rnd: Random = Random.Default): String {
        val name = p.cleanName
        require(validName(name)) { "Nom de profil invalide" }
        if (r.command("/ip/hotspot/user/profile/print", "?name=$name").any { it["name"] == name })
            throw PortalException("Un profil « $name » existe déjà.")
        val args = mutableListOf("/ip/hotspot/user/profile/add", "=name=$name", "=shared-users=${p.sharedUsers.coerceAtLeast(1)}",
            "=status-autorefresh=1m", "=on-login=${onLogin(p)}")
        if (p.rateLimit.isNotBlank()) args += "=rate-limit=${p.rateLimit.trim()}"
        if (p.addressPool.isNotBlank()) args += "=address-pool=${p.addressPool}"
        if (p.parentQueue.isNotBlank()) args += "=parent-queue=${p.parentQueue}"
        val id = r.command(*args.toTypedArray()).firstOrNull()?.get("ret").orEmpty()
        val sched = r.command("/system/scheduler/print", "?name=$name").firstOrNull { it["name"] == name }
        if (p.expiry != Expiry.NONE) {
            val start = "0${rnd.nextInt(1, 6)}:${rnd.nextInt(10, 60)}:${rnd.nextInt(10, 60)}"
            val every = "00:02:${rnd.nextInt(10, 60)}"
            val common = listOf("=name=$name", "=start-time=$start", "=interval=$every", "=on-event=${monitor(p)}", "=disabled=no", "=comment=Monitor Profile $name")
            if (sched == null) r.command("/system/scheduler/add", *common.toTypedArray())
            else r.command("/system/scheduler/set", "=.id=${sched[".id"]}", *common.toTypedArray())
        } else if (sched != null) r.command("/system/scheduler/remove", "=.id=${sched[".id"]}")
        return id
    }

    /** Supprime le profil et son planificateur (comme Mikhmon). Le profil « default » ne peut pas être supprimé. */
    fun delete(r: RouterOs, name: String) {
        if (name == "default") throw PortalException("Le profil « default » de RouterOS ne peut pas être supprimé.")
        val p = r.command("/ip/hotspot/user/profile/print", "?name=$name").firstOrNull { it["name"] == name }
            ?: throw PortalException("Le profil « $name » n'existe plus.")
        r.command("/ip/hotspot/user/profile/remove", "=.id=${p[".id"]}")
        r.command("/system/scheduler/print", "?name=$name").filter { it["name"] == name }
            .forEach { r.command("/system/scheduler/remove", "=.id=${it[".id"]}") }
    }

    // ------------------------------------------------------------------ état du premier constat
    /** Réglages d'un profil qu'on peut écrire (le reste est calculé par RouterOS). */
    val WRITABLE = listOf("idle-timeout", "keepalive-timeout", "status-autorefresh", "shared-users", "add-mac-cookie", "mac-cookie-timeout",
        "address-list", "address-pool", "rate-limit", "on-login", "on-logout", "parent-queue", "queue-type", "transparent-proxy",
        "open-status-page", "advertise", "advertise-url", "advertise-interval", "advertise-timeout", "incoming-filter", "outgoing-filter",
        "incoming-packet-mark", "outgoing-packet-mark", "insert-queue-before", "session-timeout")
    private val SCHED_KEYS = listOf("start-date", "start-time", "interval", "on-event", "policy", "disabled", "comment")

    data class Snapshot(val profiles: List<Map<String, String>>, val schedulers: List<Map<String, String>>)

    fun snapshot(r: RouterOs): Snapshot {
        val profiles = r.command("/ip/hotspot/user/profile/print").map { p -> p.filterKeys { it == "name" || it in WRITABLE } }
        val names = profiles.mapNotNull { it["name"] }.toSet()
        val scheds = runCatching { r.command("/system/scheduler/print") }.getOrDefault(emptyList())
            .filter { it["name"] in names || it["comment"].orEmpty().startsWith("Monitor Profile") }
            .map { s -> s.filterKeys { it == "name" || it in SCHED_KEYS } }
        return Snapshot(profiles, scheds)
    }

    /**
     * Remet les profils (et leurs planificateurs Mikhmon) comme sur [s] : profils créés depuis supprimés, profils
     * supprimés recréés, réglages modifiés remis. Renvoie la liste des changements.
     */
    fun restore(r: RouterOs, s: Snapshot): List<String> {
        val done = ArrayList<String>()
        val now = r.command("/ip/hotspot/user/profile/print")
        val want = s.profiles.associateBy { it["name"].orEmpty() }
        for (p in now) {
            val n = p["name"].orEmpty()
            if (n !in want && n != "default" && p["default"] != "true") {
                r.command("/ip/hotspot/user/profile/remove", "=.id=${p[".id"]}"); done += "profil « $n » supprimé"
            }
        }
        for ((n, w) in want) {
            val cur = now.firstOrNull { it["name"] == n }
            if (cur == null) {
                val args = listOf("/ip/hotspot/user/profile/add", "=name=$n") + w.filterKeys { it in WRITABLE }.map { "=${it.key}=${it.value}" }
                runCatching { r.command(*args.toTypedArray()) }.recoverCatching {
                    // Réglage refusé par cette version : on recrée l'essentiel.
                    val keep = setOf("shared-users", "rate-limit", "on-login", "on-logout", "status-autorefresh")
                    r.command("/ip/hotspot/user/profile/add", "=name=$n", *w.filterKeys { it in keep }.map { "=${it.key}=${it.value}" }.toTypedArray())
                }.getOrThrow()
                done += "profil « $n » recréé"
            } else {
                val diff = w.filterKeys { it in WRITABLE }.filter { (k, v) -> cur[k].orEmpty() != v }
                if (diff.isNotEmpty()) {
                    val ok = runCatching { r.command("/ip/hotspot/user/profile/set", "=.id=${cur[".id"]}", *diff.map { "=${it.key}=${it.value}" }.toTypedArray()) }.isSuccess ||
                        diff.all { (k, v) -> runCatching { r.command("/ip/hotspot/user/profile/set", "=.id=${cur[".id"]}", "=$k=$v") }.isSuccess }
                    if (ok) done += "profil « $n » remis comme avant"
                }
            }
        }
        // Planificateurs d'expiration de Mikhmon.
        val schedNow = runCatching { r.command("/system/scheduler/print") }.getOrDefault(emptyList())
        val wantS = s.schedulers.associateBy { it["name"].orEmpty() }
        for (x in schedNow) {
            val n = x["name"].orEmpty()
            if (n !in wantS && x["comment"].orEmpty().startsWith("Monitor Profile")) r.command("/system/scheduler/remove", "=.id=${x[".id"]}")
        }
        for ((n, w) in wantS) {
            val cur = schedNow.firstOrNull { it["name"] == n }
            val kv = w.filterKeys { it in SCHED_KEYS && it != "start-date" }.map { "=${it.key}=${it.value}" }
            if (cur == null) runCatching { r.command("/system/scheduler/add", "=name=$n", *kv.toTypedArray()) }
            else if (w.filterKeys { it in SCHED_KEYS }.any { (k, v) -> cur[k].orEmpty() != v }) runCatching { r.command("/system/scheduler/set", "=.id=${cur[".id"]}", *kv.toTypedArray()) }
        }
        return done
    }
}
