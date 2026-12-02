package com.wifizone.mikhmon.advanced

import android.content.Context
import com.wifizone.mikhmon.RouterOs
import com.wifizone.mikhmon.Services
import com.wifizone.mikhmon.account.RouterSlots
import com.wifizone.mikhmon.advanced.portals.ModeDetector
import com.wifizone.mikhmon.advanced.portals.Plans
import com.wifizone.mikhmon.advanced.portals.PortalCatalog
import com.wifizone.mikhmon.advanced.portals.PortalData
import com.wifizone.mikhmon.advanced.portals.ProfileIn
import com.wifizone.mikhmon.advanced.portals.Spec
import com.wifizone.mikhmon.router.Profile
import com.wifizone.mikhmon.remote.BackToHome
import com.wifizone.mikhmon.remote.RemoteAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Paramètres avancés du routeur : pages du portail captif (copie de travail sur le téléphone, versions précédentes),
 * profils de tickets, et « premier constat » (état d'origine, pour tout remettre comme avant).
 */
class AdvancedRepo(private val ctx: Context) {
    data class PortalState(val dir: String, val files: List<RFile>, val local: File, val viaFtp: Boolean, val warning: String? = null)

    private val _portal = MutableStateFlow<Result<PortalState>?>(null)
    val portal: StateFlow<Result<PortalState>?> = _portal
    private val _constat = MutableStateFlow<Constat.Meta?>(null)
    val constat: StateFlow<Constat.Meta?> = _constat
    /** Change à chaque modification (pour relire profils et pages). */
    val revision = MutableStateFlow(0)
    private val lock = Mutex()
    private var key: String? = null

    /** Dossier de ce routeur sur le téléphone (un par routeur : numéro de série). */
    private suspend fun base(): File {
        val k = key ?: Services.router.call { r -> RouterSlots.sha("avance:" + BackToHome.serial(r)).take(12) }.also { key = it }
        return File(ctx.filesDir, "avance/$k").apply { mkdirs() }
    }

    fun resetRouter() { key = null; _portal.value = null; _constat.value = null }

    private suspend fun constatStore() = Constat(File(base(), "constat"))
    private suspend fun work() = File(base(), "portail")

    /**
     * Opération sur le portail : FTP (ouvert le temps de l'opération), sinon l'API seule pour les petits fichiers.
     * [block] reçoit le client FTP, ou null sans FTP.
     */
    private suspend fun <T> portalOp(block: (RouterOs, RouterFtp?) -> T): Pair<T, Boolean> = Services.router.call { r ->
        val s = Services.settings.load() ?: throw IllegalStateException("Routeur non configuré")
        val host = RemoteAccess.bridgeTarget(s).first
        try {
            Portal.withFtp(r, host, s.routerUser, s.routerPass, { RemoteAccess.bridgeSocket(host, s) }) { f -> block(r, f) } to true
        } catch (e: java.io.IOException) {
            if (e is com.wifizone.mikhmon.RouterOsException) throw e
            try { block(r, null) to false } catch (e2: PortalException) {
                throw PortalException("${e2.message}\nLe transfert de fichiers (FTP) du routeur ne répond pas : ${e.message}" +
                    if (RemoteAccess.remoteMode(s)) "\nÀ distance, le pare-feu du routeur peut le bloquer : réessayez sur le Wi-Fi du routeur." else "")
            }
        }
    }

    /** Lit les pages du portail (copie de travail) et prend le premier constat s'il n'existe pas encore. */
    suspend fun load(): Result<PortalState> = lock.withLock {
        val res = runCatching {
            val local = work()
            val (st, ftp) = portalOp { r, f ->
                val dir = Portal.directory(r)
                val files = Portal.list(r, dir)
                PortalCopy.download(r, f, files, File(local.parentFile, "portail.tmp"))
                dir to files
            }
            withContext(Dispatchers.IO) {
                val tmp = File(local.parentFile, "portail.tmp")
                local.deleteRecursively(); tmp.renameTo(local)
            }
            PortalState(st.first, st.second, local, ftp, if (ftp) null else "Transfert de fichiers (FTP) indisponible : seuls les petits fichiers sont lus et modifiés.")
        }
        // Premier constat : profils toujours (API) ; pages du portail dès qu'elles ont pu être lues.
        runCatching { ensureConstat(res.getOrNull()) }
        _portal.value = res
        res
    }

    private suspend fun ensureConstat(p: PortalState?) {
        val c = constatStore()
        val m = c.meta()
        if (m != null && (m.portalOk || p == null)) { _constat.value = m; return }
        val snap = m?.let { c.profiles() } ?: Services.router.call { Profiles.snapshot(it) }.also { c.saveProfiles(it) }
        val router = runCatching { Services.router.resource().identity }.getOrDefault("")
        if (p != null) withContext(Dispatchers.IO) { c.portalDir.deleteRecursively(); p.local.copyRecursively(c.portalDir, overwrite = true) }
        val meta = Constat.Meta(m?.at ?: System.currentTimeMillis(), m?.router?.ifBlank { null } ?: router, p?.dir ?: m?.portalDir ?: "hotspot", p != null,
            p?.files?.map { Constat.Entry(it.rel, it.dir, it.size) } ?: emptyList(), snap.profiles.size)
        c.saveMeta(meta)
        _constat.value = meta
    }

    /** Lit le constat déjà pris (sans contacter le routeur pour les pages). */
    suspend fun constatInfo(): Constat.Meta? = runCatching { constatStore().meta() }.getOrNull()?.also { _constat.value = it }

    fun text(p: PortalState, rel: String): String = runCatching { PortalCopy.safe(p.local, rel).readText() }.getOrDefault("")

    private suspend fun versionsDir(rel: String) = File(base(), "versions/" + rel.replace('/', '_'))

    /** Versions précédentes d'une page (plus récente d'abord) : date → fichier. */
    suspend fun versions(rel: String): List<Pair<Long, File>> = runCatching {
        (versionsDir(rel).listFiles() ?: emptyArray()).mapNotNull { f -> f.name.toLongOrNull()?.let { it to f } }.sortedByDescending { it.first }
    }.getOrDefault(emptyList())

    /** Enregistre une page sur le routeur ; l'ancienne version est gardée sur le téléphone. */
    suspend fun save(rel: String, bytes: ByteArray, label: String = "Modification de $rel") = saveAll(mapOf(rel to bytes), label)

    /** Enregistre plusieurs pages d'un coup (un seul accès FTP) ; les anciennes versions sont gardées. */
    suspend fun saveAll(files: Map<String, ByteArray>, label: String = "Modification") = lock.withLock {
        val p = _portal.value?.getOrNull() ?: throw PortalException("Pages du portail non chargées : ouvrez l'onglet Avancé sur le Wi-Fi du routeur, puis réessayez.")
        ensureConstat(p)
        val now = System.currentTimeMillis()
        val created = ArrayList<String>()
        withContext(Dispatchers.IO) {
            for (rel in files.keys) {
                val cur = PortalCopy.safe(p.local, rel)
                if (!cur.isFile) { created += rel; continue }
                val vd = versionsDir(rel).apply { mkdirs() }
                cur.copyTo(File(vd, now.toString()), overwrite = true)
                (vd.listFiles() ?: emptyArray()).sortedByDescending { it.name }.drop(15).forEach { it.delete() }
            }
        }
        write(p, files)
        withContext(Dispatchers.IO) { for ((rel, bytes) in files) PortalCopy.safe(p.local, rel).apply { parentFile?.mkdirs(); writeBytes(bytes) } }
        recordBatch(Batch(now, label, files.keys.toList(), created))
        revision.value++
    }

    /** Écrit des fichiers sur le routeur (dossiers créés au besoin). */
    private suspend fun write(p: PortalState, files: Map<String, ByteArray>) {
        portalOp { r, f ->
            if (f != null) files.keys.mapNotNull { it.substringBeforeLast('/', "").ifEmpty { null } }.distinct().sortedBy { it.length }
                .forEach { d -> runCatching { f.mkdir("${p.dir}/$d") } }
            for ((rel, bytes) in files) {
                if (f != null) f.store("${p.dir}/$rel", bytes)
                else if (!Portal.writeApi(r, "${p.dir}/$rel", bytes)) throw PortalException("« $rel » ne peut pas être écrit sans FTP (fichier nouveau ou trop grand).")
            }
        }
    }

    // ------------------------------------------------------------------ historique : revenir à l'état d'avant
    /** Une opération sur le portail (enregistrement, import, modèle) : fichiers touchés et fichiers créés. */
    data class Batch(val at: Long, val label: String, val files: List<String>, val created: List<String>)

    private suspend fun batchesFile() = File(base(), "historique.json")

    suspend fun batches(): List<Batch> = runCatching {
        val a = org.json.JSONArray(batchesFile().readText())
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            fun l(k: String) = o.optJSONArray(k)?.let { arr -> (0 until arr.length()).map { arr.getString(it) } }.orEmpty()
            Batch(o.getLong("at"), o.optString("label"), l("files"), l("created"))
        } }
    }.getOrDefault(emptyList())

    private suspend fun saveBatches(l: List<Batch>) {
        val a = org.json.JSONArray()
        l.takeLast(20).forEach { b -> a.put(org.json.JSONObject().put("at", b.at).put("label", b.label)
            .put("files", org.json.JSONArray(b.files)).put("created", org.json.JSONArray(b.created))) }
        batchesFile().writeText(a.toString())
    }

    private suspend fun recordBatch(b: Batch) = saveBatches(batches() + b)

    /** Annule la dernière opération : anciennes versions remises, fichiers ajoutés supprimés. Renvoie le résumé. */
    suspend fun undoLast(): List<String> = lock.withLock {
        val all = batches()
        val b = all.lastOrNull() ?: throw PortalException("Rien à annuler.")
        val p = _portal.value?.getOrNull() ?: throw PortalException("Pages du portail non chargées.")
        val restore = LinkedHashMap<String, ByteArray>()
        for (rel in b.files) if (rel !in b.created) File(versionsDir(rel), b.at.toString()).takeIf { it.isFile }?.let { restore[rel] = it.readBytes() }
        if (restore.isNotEmpty()) write(p, restore)
        if (b.created.isNotEmpty()) Services.router.call { r ->
            val now = Portal.list(r, p.dir)
            b.created.forEach { rel -> now.firstOrNull { it.rel == rel }?.let { runCatching { Portal.remove(r, it) } } }
        }
        withContext(Dispatchers.IO) {
            restore.forEach { (rel, bytes) -> PortalCopy.safe(p.local, rel).writeBytes(bytes) }
            b.created.forEach { rel -> PortalCopy.safe(p.local, rel).delete() }
        }
        saveBatches(all.dropLast(1))
        if (b.label.startsWith("Modèle")) infos.clearInstalled()
        revision.value++
        listOf("« ${b.label} » annulé") + restore.keys.map { "$it : version d'avant remise" } + b.created.map { "$it : supprimé (ajouté par l'opération)" }
    }

    // ------------------------------------------------------------------ export / import
    /** Toutes les pages du portail (copie de travail) dans un .zip. */
    suspend fun exportZip(out: java.io.OutputStream) = withContext(Dispatchers.IO) {
        val p = _portal.value?.getOrNull() ?: throw PortalException("Pages du portail non chargées.")
        java.util.zip.ZipOutputStream(out).use { z ->
            p.local.walkTopDown().filter { it.isFile }.forEach { f ->
                z.putNextEntry(java.util.zip.ZipEntry("${p.dir}/" + f.relativeTo(p.local).invariantSeparatorsPath))
                f.inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
    }

    /** Contenu d'une page de la copie de travail (export d'un fichier). */
    fun bytes(p: PortalState, rel: String): ByteArray? = runCatching { PortalCopy.safe(p.local, rel).readBytes() }.getOrNull()

    // ------------------------------------------------------------------ modèles de portail    // ------------------------------------------------------------------ modèles de portail
    val infos by lazy { PortalInfoStore(ctx) }

    /** Ce qui sera placé dans les modèles : informations du gérant, tarifs des profils, mode de connexion compris. */
    data class Prepared(val data: PortalData, val detection: ModeDetector.Detection, val profiles: List<Profile>)

    suspend fun prepare(): Prepared {
        val i = infos.load()
        val profiles = runCatching { Services.router.profiles() }.getOrDefault(emptyList())
        val cur = Services.settings.load()?.currency?.ifBlank { null } ?: "F"
        val plans = Plans.from(profiles.filter { it.name !in i.hidden }.map { ProfileIn(it.name, it.price, it.validity, it.rateLimit, it.sharedUsers) }, cur)
        val tickets = runCatching { Services.router.users() }.getOrDefault(emptyList()).map { it.name to it.password }
        val html = _portal.value?.getOrNull()?.let { text(it, "login.html") }
        val det = ModeDetector.detect(html, tickets)
        return Prepared(PortalData(i.network, i.message, i.phone, i.info, i.mode ?: det.mode, if (i.showPlans) plans else emptyList()), det, profiles)
    }

    /** Installe toutes les pages d'un modèle sur le routeur. Renvoie les fichiers écrits. */
    suspend fun install(spec: Spec, data: PortalData, dial: String): List<String> {
        if (_portal.value?.isSuccess != true) load().getOrThrow()
        val files = PortalCatalog.render(spec, data, dial)
        saveAll(files.mapValues { it.value.toByteArray() }, "Modèle « ${spec.name} »")
        infos.markInstalled(spec.id)
        return files.keys.toList()
    }

    suspend fun createProfile(p: Profiles.NewProfile) {
        lock.withLock { ensureConstat(_portal.value?.getOrNull()) }
        Services.router.call { Profiles.create(it, p) }
        revision.value++
    }

    suspend fun deleteProfile(name: String) {
        lock.withLock { ensureConstat(_portal.value?.getOrNull()) }
        Services.router.call { Profiles.delete(it, name) }
        revision.value++
    }

    /** Remet le routeur comme au premier constat. Renvoie le résumé des changements. */
    suspend fun restoreConstat(portal: Boolean, profiles: Boolean): List<String> = lock.withLock {
        val c = constatStore()
        val m = c.meta() ?: throw PortalException("Aucun constat enregistré pour ce routeur.")
        val done = ArrayList<String>()
        if (profiles) {
            val snap = c.profiles() ?: throw PortalException("Constat des profils illisible.")
            done += Services.router.call { Profiles.restore(it, snap) }
        }
        if (portal) {
            if (!m.portalOk) throw PortalException("Les pages du portail n'avaient pas pu être lues lors du premier constat.")
            val (n, _) = portalOp { r, f -> PortalCopy.upload(r, f, m.portalDir, c.portalDir, m.files, removeExtra = true) }
            done += "$n fichier(s) du portail remis"
        }
        revision.value++
        done
    }.also { load() }
}
