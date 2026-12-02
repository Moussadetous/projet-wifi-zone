package com.wifizone.mikhmon.account

import com.wifizone.mikhmon.RouterOs
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Accès à vie : au plus [limit] routeurs par compte, géré par l'application seule (sans le serveur).
 *
 * La liste des routeurs du compte est gardée sur le téléphone ET sur chaque routeur utilisé (un script
 * « mikhmon-android-licence » qui ne contient que des commentaires : il ne fait rien). Réinstaller l'application ou
 * changer de téléphone ne remet donc pas le compteur à zéro : dès qu'un ancien routeur est revu, sa liste est
 * fusionnée avec celle du téléphone. Un routeur retiré par l'utilisateur libère sa place au bout de [cooldownDays] jours.
 */
class RouterSlots(private val prefs: Prefs, val limit: Int = 3, val cooldownDays: Int = 30, private val now: () -> Long = System::currentTimeMillis) {
    /** Un routeur du compte : ajouté le [added], retiré le [freed] (0 : jamais ; retiré si freed > added). */
    data class Slot(val hash: String, val name: String, val added: Long, val freed: Long = 0) {
        val active get() = freed < added
        val last get() = maxOf(added, freed)
    }

    sealed interface Decision {
        data class Allowed(val slots: List<Slot>, val isNew: Boolean) : Decision
        /** 4e routeur : refusé ; [freeAt] : date où une place se libère (routeur retiré récemment), sinon null. */
        data class Refused(val slots: List<Slot>, val freeAt: Long?) : Decision
    }

    companion object {
        const val SCRIPT = "mikhmon-android-licence"
        const val COMMENT = "Mikhmon Android : routeurs de l'acces a vie (ne pas supprimer)"
        private const val DAY = 86_400_000L

        fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        fun accountKey(email: String) = sha("mikhmon-account:" + email.trim().lowercase()).take(16)
        fun routerHash(serial: String) = sha("mikhmon-router:" + serial.trim()).take(16)

        /** Fusion : pour chaque routeur, l'événement le plus récent l'emporte (ajout ou retrait). */
        fun merge(a: List<Slot>, b: List<Slot>): List<Slot> =
            (a + b).groupBy { it.hash }.map { (hash, l) ->
                val lastFreed = l.maxOf { it.freed }
                val lastAdd = l.maxOf { it.added }
                val name = l.maxByOrNull { it.last }!!.name.ifBlank { l.firstOrNull { it.name.isNotBlank() }?.name.orEmpty() }
                if (lastFreed > lastAdd) Slot(hash, name, lastAdd, lastFreed)
                // Actif : on garde la plus ancienne date d'ajout depuis le dernier retrait (son rang dans la liste).
                else Slot(hash, name, l.map { it.added }.filter { it > lastFreed }.minOrNull() ?: lastAdd, lastFreed)
            }.sortedBy { it.added }

        fun encode(l: List<Slot>): String = JSONArray().apply {
            l.forEach { put(JSONObject().put("h", it.hash).put("n", it.name).put("a", it.added).put("f", it.freed)) }
        }.toString()

        fun decode(s: String?): List<Slot> = runCatching {
            val a = JSONArray(s ?: return emptyList())
            (0 until a.length()).map { a.getJSONObject(it).let { o -> Slot(o.getString("h"), o.optString("n"), o.getLong("a"), o.optLong("f")) } }
        }.getOrDefault(emptyList())

        /** Contenu du script : une ligne de commentaire par compte, « # <compte> <liste> ». */
        fun parseScript(source: String): Map<String, List<Slot>> =
            source.lines().mapNotNull { l ->
                val m = Regex("^#\\s*([0-9a-f]{16})\\s+(\\[.*])\\s*$").matchEntire(l.trim()) ?: return@mapNotNull null
                m.groupValues[1] to decode(m.groupValues[2])
            }.toMap()

        fun buildScript(all: Map<String, List<Slot>>): String =
            "# Mikhmon Android : routeurs de l'acces a vie (ce script ne fait rien)\n" +
                all.entries.joinToString("\n") { "# ${it.key} ${encode(it.value)}" }
    }

    private fun key(account: String) = "slots_$account"
    fun local(account: String): List<Slot> = decode(prefs.get(key(account)))
    private fun saveLocal(account: String, l: List<Slot>) = prefs.put(key(account), encode(l))

    /** Routeurs actifs du compte (au plus [limit] premiers ajoutés comptent). */
    fun active(account: String) = local(account).filter { it.active }

    /**
     * Le routeur [hash] peut-il utiliser l'accès à vie du compte ? Fusionne la liste du téléphone avec [onRouter]
     * (lue sur le routeur), l'ajoute s'il reste une place, et renvoie la liste à réécrire partout.
     */
    fun decide(account: String, hash: String, name: String, onRouter: List<Slot> = emptyList()): Decision {
        val t = now()
        var slots = merge(local(account), onRouter)
        val cooling = slots.filter { !it.active && t - it.freed < cooldownDays * DAY }
        val active = slots.filter { it.active }
        val mine = active.firstOrNull { it.hash == hash }
        val d: Decision = when {
            mine != null -> {
                val allowed = active.sortedBy { it.added }.take(limit).any { it.hash == hash }
                if (allowed) Decision.Allowed(slots, false) else Decision.Refused(slots, null)
            }
            active.size + cooling.size < limit -> {
                slots = merge(slots, listOf(Slot(hash, name, t)))
                Decision.Allowed(slots, true)
            }
            else -> Decision.Refused(slots, cooling.minOfOrNull { it.freed + cooldownDays * DAY }?.takeIf { active.size < limit })
        }
        saveLocal(account, slots)
        return d
    }

    /** Retire un routeur de la liste (sa place se libère au bout de [cooldownDays] jours). */
    fun free(account: String, hash: String) {
        val t = now()
        saveLocal(account, local(account).map { if (it.hash == hash && it.active) it.copy(freed = maxOf(t, it.added + 1)) else it })
    }

    // ------------------------------------------------------------------ copie sur le routeur
    fun readRouter(r: RouterOs, account: String): List<Slot> = runCatching {
        val s = r.command("/system/script/print", "?name=$SCRIPT").firstOrNull { it["name"] == SCRIPT } ?: return emptyList()
        parseScript(s["source"].orEmpty())[account].orEmpty()
    }.getOrDefault(emptyList())

    /** Écrit la liste du compte sur le routeur (les autres comptes du même routeur sont gardés). */
    fun writeRouter(r: RouterOs, account: String, slots: List<Slot>) {
        val s = r.command("/system/script/print", "?name=$SCRIPT").firstOrNull { it["name"] == SCRIPT }
        val all = (s?.get("source")?.let { parseScript(it) } ?: emptyMap()).toMutableMap()
        if (all[account] == slots) return
        all[account] = slots
        val src = buildScript(all)
        if (s == null) r.command("/system/script/add", "=name=$SCRIPT", "=comment=$COMMENT", "=source=$src")
        else r.command("/system/script/set", "=.id=${s[".id"]}", "=source=$src")
    }
}
