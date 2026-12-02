package com.wifizone.mikhmon.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

/** Fichiers du portail : partage, nom d'un fichier choisi, type. */
object PortalFiles {
    fun mimeOf(name: String) = when (name.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html"; "css" -> "text/css"; "js" -> "application/javascript"; "txt" -> "text/plain"; "json" -> "application/json"
        "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "gif" -> "image/gif"; "svg" -> "image/svg+xml"; "ico" -> "image/x-icon"
        "zip" -> "application/zip"; else -> "application/octet-stream"
    }

    /** Envoie un fichier vers une autre application (WhatsApp, e-mail, Drive, Bluetooth…). */
    fun share(activity: Activity, bytes: ByteArray, name: String) {
        val dir = File(activity.cacheDir, "partage").apply { mkdirs() }
        val f = File(dir, name.substringAfterLast('/')).apply { writeBytes(bytes) }
        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).setType(mimeOf(name)).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.startActivity(Intent.createChooser(i, "Exporter ${f.name}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    fun displayName(activity: Activity, uri: Uri): String =
        runCatching {
            activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "fichier"

    fun read(activity: Activity, uri: Uri): ByteArray =
        activity.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Fichier illisible.")

    fun write(activity: Activity, uri: Uri, bytes: ByteArray) {
        activity.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: throw IllegalStateException("Impossible d'écrire le fichier.")
    }

    /** Un .zip commence par « PK ». */
    fun isZip(name: String, bytes: ByteArray) = name.lowercase().endsWith(".zip") || (bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte())
}
