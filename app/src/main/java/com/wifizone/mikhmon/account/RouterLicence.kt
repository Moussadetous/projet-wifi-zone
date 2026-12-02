package com.wifizone.mikhmon.account

import android.content.Context
import com.wifizone.mikhmon.Services
import com.wifizone.mikhmon.remote.BackToHome
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Accès à vie : 3 routeurs au plus par compte, vérifié par l'application (voir [RouterSlots]) à chaque connexion au
 * routeur. Le 4e routeur est refusé (l'essai gratuit n'est pas concerné).
 */
object RouterLicence {
    const val LIMIT = 3
    /** Routeur actuel refusé (4e routeur d'un compte à vie), sinon null. */
    val refused = MutableStateFlow<RouterSlots.Decision.Refused?>(null)
    /** Routeurs du compte (pour l'écran Compte). */
    val slots = MutableStateFlow<List<RouterSlots.Slot>>(emptyList())
    /** Empreinte du routeur connecté. */
    val current = MutableStateFlow<String?>(null)

    private val store by lazy {
        val sp = Services.app.getSharedPreferences("licence-routeurs", Context.MODE_PRIVATE)
        RouterSlots(object : Prefs {
            override fun get(key: String): String? = sp.getString(key, null)
            override fun put(key: String, value: String?) { sp.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply() }
        }, LIMIT)
    }

    private fun accountKey(): String? = Services.account.account.value?.takeIf { it.status == "lifetime" }?.email?.ifBlank { null }?.let { RouterSlots.accountKey(it) }

    /** Vérifie le routeur connecté. Sans accès à vie, ou routeur sans numéro de série : rien n'est limité. */
    suspend fun check() {
        val acc = accountKey()
        if (acc == null) { refused.value = null; slots.value = emptyList(); return }
        val d = runCatching {
            Services.router.call { r ->
                val serial = BackToHome.hardwareId(r)
                if (serial.isBlank()) return@call null
                val hash = RouterSlots.routerHash(serial)
                current.value = hash
                val name = listOf(runCatching { r.command("/system/identity/print").firstOrNull()?.get("name") }.getOrNull(),
                    runCatching { r.command("/system/routerboard/print").firstOrNull()?.get("model") }.getOrNull())
                    .filter { !it.isNullOrBlank() }.joinToString(" · ")
                val d = store.decide(acc, hash, name, store.readRouter(r, acc))
                val list = when (d) { is RouterSlots.Decision.Allowed -> d.slots; is RouterSlots.Decision.Refused -> d.slots }
                runCatching { store.writeRouter(r, acc, list) }
                d
            }
        }.getOrNull()
        refused.value = d as? RouterSlots.Decision.Refused
        slots.value = store.local(acc)
    }

    /** Retire un routeur de la liste du compte (sa place se libère au bout de 30 jours). */
    suspend fun free(hash: String) {
        val acc = accountKey() ?: return
        store.free(acc, hash)
        slots.value = store.local(acc)
        check()
    }

    val cooldownDays get() = store.cooldownDays

    /** Tests : liste des routeurs du compte remplacée. */
    fun seedForTests(email: String, list: List<RouterSlots.Slot>) {
        val sp = Services.app.getSharedPreferences("licence-routeurs", Context.MODE_PRIVATE)
        sp.edit().putString("slots_" + RouterSlots.accountKey(email), RouterSlots.encode(list)).commit()
        refused.value = null
    }
}
