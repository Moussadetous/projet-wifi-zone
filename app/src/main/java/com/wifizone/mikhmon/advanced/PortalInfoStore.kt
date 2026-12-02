package com.wifizone.mikhmon.advanced

import android.content.Context
import com.wifizone.mikhmon.Services
import com.wifizone.mikhmon.advanced.portals.PortalMode

/**
 * « Mes informations » : ce que le gérant veut voir sur son portail (nom, message, téléphone, autres infos, mode de
 * connexion, tarifs affichés). Placé automatiquement dans tous les modèles.
 */
class PortalInfoStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("portail-infos", Context.MODE_PRIVATE)

    data class Info(
        val network: String, val message: String = "", val phone: String = "", val info: List<String> = emptyList(),
        /** null : mode compris automatiquement. */
        val mode: PortalMode? = null, val showPlans: Boolean = true, val hidden: Set<String> = emptySet(),
    )

    fun load(): Info = Info(
        network = sp.getString("nom", null)?.ifBlank { null } ?: Services.settings.load()?.hotspotName?.ifBlank { null } ?: "Wi-Fi",
        message = sp.getString("message", "").orEmpty(),
        phone = sp.getString("tel", "").orEmpty(),
        info = sp.getString("infos", "").orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() },
        mode = sp.getString("mode", null)?.let { m -> PortalMode.values().firstOrNull { it.name == m } },
        showPlans = sp.getBoolean("tarifs", true),
        hidden = sp.getStringSet("caches", emptySet()).orEmpty(),
    )

    fun save(i: Info) {
        sp.edit().putString("nom", i.network.trim()).putString("message", i.message.trim()).putString("tel", i.phone.trim())
            .putString("infos", i.info.joinToString("\n")).putString("mode", i.mode?.name).putBoolean("tarifs", i.showPlans)
            .putStringSet("caches", i.hidden).apply()
    }

    /** Modèle installé en dernier (identifiant, date). */
    fun installed(): Pair<String, Long>? = sp.getString("installe", null)?.let { it to sp.getLong("installe_le", 0L) }

    fun markInstalled(id: String) { sp.edit().putString("installe", id).putLong("installe_le", System.currentTimeMillis()).apply() }

    fun clearInstalled() { sp.edit().remove("installe").remove("installe_le").apply() }
}
