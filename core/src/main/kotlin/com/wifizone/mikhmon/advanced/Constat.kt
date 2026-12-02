package com.wifizone.mikhmon.advanced

import com.wifizone.mikhmon.RouterOs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * « Premier constat » : l'état du routeur la première fois que l'application ouvre ses paramètres avancés
 * (pages du portail captif, profils et leurs planificateurs). Gardé sur le téléphone, il permet de tout remettre
 * comme avant, quoi qu'on ait changé depuis.
 */
class Constat(val root: File) {
    data class Meta(val at: Long, val router: String, val portalDir: String, val portalOk: Boolean, val files: List<Entry>, val profiles: Int)
    data class Entry(val rel: String, val dir: Boolean, val size: Long)

    private val metaFile get() = File(root, "meta.json")
    private val profilesFile get() = File(root, "profils.json")
    val portalDir get() = File(root, "portail")

    fun exists() = metaFile.isFile && profilesFile.isFile

    fun meta(): Meta? = runCatching {
        val o = JSONObject(metaFile.readText())
        val files = o.optJSONArray("files") ?: JSONArray()
        Meta(o.getLong("at"), o.optString("router"), o.optString("portal_dir", "hotspot"), o.optBoolean("portal_ok"),
            (0 until files.length()).map { files.getJSONObject(it).let { f -> Entry(f.getString("rel"), f.optBoolean("dir"), f.optLong("size")) } },
            o.optInt("profiles"))
    }.getOrNull()

    fun profiles(): Profiles.Snapshot? = runCatching {
        val o = JSONObject(profilesFile.readText())
        fun list(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { i -> a!!.getJSONObject(i).let { j -> j.keys().asSequence().associateWith { j.getString(it) } } }
        Profiles.Snapshot(list(o.optJSONArray("profiles")), list(o.optJSONArray("schedulers")))
    }.getOrNull()

    fun saveProfiles(s: Profiles.Snapshot) {
        root.mkdirs()
        fun arr(l: List<Map<String, String>>) = JSONArray().apply { l.forEach { put(JSONObject(it)) } }
        profilesFile.writeText(JSONObject().put("profiles", arr(s.profiles)).put("schedulers", arr(s.schedulers)).toString())
    }

    fun saveMeta(m: Meta) {
        root.mkdirs()
        val files = JSONArray().apply { m.files.forEach { put(JSONObject().put("rel", it.rel).put("dir", it.dir).put("size", it.size)) } }
        metaFile.writeText(JSONObject().put("at", m.at).put("router", m.router).put("portal_dir", m.portalDir)
            .put("portal_ok", m.portalOk).put("files", files).put("profiles", m.profiles).toString())
    }

    fun delete() { root.deleteRecursively() }
}

/** Copie du portail entre le routeur et un dossier du téléphone. */
object PortalCopy {
    /**
     * Télécharge tous les fichiers du portail dans [into] (vidé avant). [ftp] null : seulement par l'API (petits
     * fichiers) ; un fichier illisible lève une exception.
     */
    fun download(r: RouterOs, ftp: RouterFtp?, files: List<RFile>, into: File) {
        into.deleteRecursively(); into.mkdirs()
        for (f in files) {
            val out = safe(into, f.rel)
            if (f.dir) { out.mkdirs(); continue }
            val bytes = ftp?.retrieve(f.path) ?: Portal.readApi(r, f)
                ?: throw PortalException("« ${f.rel} » ne peut pas être lu sans FTP (${f.size} octets).")
            out.parentFile?.mkdirs(); out.writeBytes(bytes)
        }
    }

    /**
     * Remet sur le routeur les fichiers de [from] (dossier [dir] du routeur). [removeExtra] : supprime les fichiers
     * du portail qui n'y sont pas. Renvoie le nombre de fichiers écrits.
     */
    fun upload(r: RouterOs, ftp: RouterFtp?, dir: String, from: File, entries: List<Constat.Entry>, removeExtra: Boolean): Int {
        var n = 0
        for (e in entries.filter { it.dir }.sortedBy { it.rel.length }) ftp?.mkdir("$dir/${e.rel}")
        for (e in entries.filter { !it.dir }) {
            val src = safe(from, e.rel)
            if (!src.isFile) continue
            val bytes = src.readBytes()
            if (ftp != null) ftp.store("$dir/${e.rel}", bytes)
            else if (!Portal.writeApi(r, "$dir/${e.rel}", bytes)) throw PortalException("« ${e.rel} » ne peut pas être écrit sans FTP.")
            n++
        }
        if (removeExtra) {
            val keep = entries.map { it.rel }.toSet()
            Portal.list(r, dir).filter { it.rel !in keep }.sortedByDescending { it.rel.length }.forEach { runCatching { Portal.remove(r, it) } }
        }
        return n
    }

    /**
     * Fichiers d'un portail importé en .zip : chemins nettoyés (dossier commun comme « hotspot/ » retiré, fichiers
     * système ignorés, pas de « .. »). Limites : 300 fichiers, 8 Mo.
     */
    fun unzip(bytes: ByteArray, maxFiles: Int = 300, maxBytes: Long = 8_000_000): Map<String, ByteArray> {
        var out: Map<String, ByteArray> = LinkedHashMap()
        val acc = LinkedHashMap<String, ByteArray>()
        var total = 0L
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                val name = e.name.replace('\\', '/').trimStart('/')
                val base = name.substringAfterLast('/')
                if (name.startsWith("__MACOSX/") || base.startsWith(".") || base.isEmpty() || name.split('/').any { it == ".." }) continue
                val data = z.readBytes()
                total += data.size
                if (acc.size >= maxFiles || total > maxBytes) throw PortalException("Zip trop gros pour un portail (300 fichiers et 8 Mo au plus).")
                acc[name] = data
            }
        }
        out = acc
        while (out.isNotEmpty() && out.keys.all { it.contains('/') }) {
            val top = out.keys.first().substringBefore('/')
            if (!out.keys.all { it.startsWith("$top/") }) break
            out = out.mapKeys { it.key.removePrefix("$top/") }
        }
        return out
    }

    /** Chemin local sûr (pas de « .. » venu du routeur). */
    fun safe(base: File, rel: String): File {
        val f = File(base, rel)
        if (!f.canonicalPath.startsWith(base.canonicalPath + File.separator) && f.canonicalPath != base.canonicalPath)
            throw PortalException("Nom de fichier refusé : $rel")
        return f
    }
}
