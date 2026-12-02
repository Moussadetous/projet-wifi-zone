package com.wifizone.mikhmon.advanced

import com.wifizone.mikhmon.RouterOs
import java.io.IOException
import java.net.Socket

class PortalException(message: String) : IOException(message)

/** Un fichier ou dossier du routeur ([path] complet, ex. « hotspot/login.html » ; [rel] relatif au dossier du portail). */
data class RFile(val id: String, val path: String, val rel: String, val dir: Boolean, val size: Long)

/**
 * Pages du portail captif (dossier « html-directory » du profil du serveur hotspot) : liste par l'API, lecture et
 * écriture par FTP (service ouvert le temps de l'opération puis refermé s'il l'était), et par l'API pour les petits
 * fichiers si le FTP n'est pas joignable.
 */
object Portal {
    /** Taille maximale lue ou écrite par l'API (au-delà, RouterOS ne renvoie pas le contenu). */
    const val API_MAX = 4000
    val TEXT = setOf("html", "htm", "css", "js", "txt", "json", "xml", "svg")

    fun isText(rel: String) = rel.substringAfterLast('.', "").lowercase() in TEXT

    /** Dossier des pages du premier serveur hotspot (« hotspot » par défaut, parfois « flash/hotspot »). */
    fun directory(r: RouterOs): String {
        val prof = runCatching { r.command("/ip/hotspot/print").firstOrNull()?.get("profile") }.getOrNull()
        val profiles = runCatching { r.command("/ip/hotspot/profile/print") }.getOrDefault(emptyList())
        val p = profiles.firstOrNull { it["name"] == prof } ?: profiles.firstOrNull { it["default"] == "true" } ?: profiles.firstOrNull()
        val d = (p?.get("html-directory-override")?.takeIf { it.isNotBlank() } ?: p?.get("html-directory")).orEmpty()
        return d.trim().trim('/').ifBlank { "hotspot" }
    }

    /** Fichiers et dossiers du portail, triés (dossiers d'abord). */
    fun list(r: RouterOs, dir: String): List<RFile> =
        r.command("/file/print", "=.proplist=.id,name,type,size").mapNotNull {
            val name = it["name"].orEmpty().trim('/')
            if (!name.startsWith("$dir/")) return@mapNotNull null
            val isDir = it["type"] == "directory"
            RFile(it[".id"].orEmpty(), name, name.removePrefix("$dir/"), isDir, sizeOf(it["size"]))
        }.sortedWith(compareBy({ !it.dir }, { it.rel }))

    /** « 4 512 », « 4.5 KiB », « 1.2 MiB » (selon la version de RouterOS) → octets. */
    fun sizeOf(s: String?): Long {
        val t = s.orEmpty().replace(" ", "").trim()
        t.toLongOrNull()?.let { return it }
        val m = Regex("([0-9.]+)(KiB|MiB|GiB|kB|MB|B)?", RegexOption.IGNORE_CASE).matchEntire(t) ?: return 0
        val n = m.groupValues[1].toDoubleOrNull() ?: return 0
        return (n * when (m.groupValues[2].lowercase()) { "kib", "kb" -> 1024.0; "mib", "mb" -> 1048576.0; "gib" -> 1073741824.0; else -> 1.0 }).toLong()
    }

    /** Service FTP du routeur : (id, port, fermé ?) ; null s'il n'existe pas. */
    private fun ftpService(r: RouterOs) = runCatching { r.command("/ip/service/print") }.getOrDefault(emptyList())
        .firstOrNull { it["name"] == "ftp" }

    /**
     * Ouvre une session FTP sur le routeur (le service est activé le temps de [block], puis refermé s'il l'était).
     * [socketFactory] : sockets liées au bon réseau (Wi-Fi du routeur ou tunnel).
     */
    fun <T> withFtp(r: RouterOs, host: String, user: String, pass: String, socketFactory: () -> Socket, block: (RouterFtp) -> T): T {
        val svc = ftpService(r) ?: throw PortalException("Le routeur n'a pas de service FTP.")
        val port = svc["port"]?.toIntOrNull() ?: RouterFtp.PORT
        val wasDisabled = svc["disabled"] == "true"
        if (wasDisabled) r.command("/ip/service/set", "=.id=${svc[".id"]}", "=disabled=no")
        try {
            var last: Exception? = null
            repeat(3) { attempt ->
                try {
                    return RouterFtp.connect(host, user, pass, port, 8000, socketFactory).use(block)
                } catch (e: FtpException) {
                    // Service tout juste ouvert : il lui faut parfois un instant.
                    if (e.code != 0 || !wasDisabled) throw e
                    last = e; Thread.sleep(700L * (attempt + 1))
                }
            }
            throw last!!
        } finally {
            if (wasDisabled) runCatching { r.command("/ip/service/set", "=.id=${svc[".id"]}", "=disabled=yes") }
        }
    }

    /** Lecture d'un petit fichier par l'API (sans FTP) ; null si RouterOS ne donne pas son contenu. */
    fun readApi(r: RouterOs, f: RFile): ByteArray? {
        if (f.size > API_MAX) return null
        val row = r.command("/file/print", "?name=${f.path}", "=.proplist=name,size,contents").firstOrNull() ?: return null
        val c = row["contents"] ?: return null
        val b = c.toByteArray(Charsets.UTF_8)
        return if (f.size == 0L || b.size.toLong() == f.size || c.isNotEmpty()) b else null
    }

    /** Écriture d'un petit fichier texte existant par l'API (sans FTP). */
    fun writeApi(r: RouterOs, path: String, bytes: ByteArray): Boolean {
        if (bytes.size > API_MAX) return false
        val row = r.command("/file/print", "?name=$path", "=.proplist=.id,name").firstOrNull { it["name"]?.trim('/') == path } ?: return false
        r.command("/file/set", "=.id=${row[".id"]}", "=contents=${String(bytes, Charsets.UTF_8)}")
        return true
    }

    fun remove(r: RouterOs, f: RFile) { r.command("/file/remove", "=.id=${f.id}") }
}
