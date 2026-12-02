package com.wifizone.mikhmon.advanced

import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

class FtpException(val code: Int, message: String) : IOException(message)

/**
 * Client FTP minimal (mode passif, binaire) pour lire et écrire les fichiers du routeur : les pages du portail captif
 * sont dans sa mémoire, et l'API RouterOS ne sait lire que les tout petits fichiers. Les connexions de données vont
 * toujours à l'adresse de la connexion de commande (elle passe aussi par le tunnel de l'accès à distance).
 */
class RouterFtp private constructor(
    private val host: String, private val ctrl: Socket, private val timeoutMs: Int, private val socketFactory: () -> Socket,
) : Closeable {
    private val reader = BufferedReader(InputStreamReader(ctrl.getInputStream(), Charsets.UTF_8))
    private val writer: OutputStream = ctrl.getOutputStream()

    companion object {
        const val PORT = 21

        fun connect(host: String, user: String, pass: String, port: Int = PORT, timeoutMs: Int = 8000,
                    socketFactory: () -> Socket = { Socket() }): RouterFtp {
            val s = socketFactory()
            try {
                s.connect(InetSocketAddress(host, port), timeoutMs)
                s.soTimeout = timeoutMs
            } catch (e: IOException) {
                runCatching { s.close() }
                throw FtpException(0, "Service FTP du routeur injoignable ($host:$port) : ${e.message}")
            }
            val f = RouterFtp(host, s, timeoutMs, socketFactory)
            try {
                f.expect(f.reply(), 220)
                val u = f.cmd("USER $user")
                if (u.first == 331) f.expect(f.cmd("PASS $pass"), 230) else f.expect(u, 230)
                f.expect(f.cmd("TYPE I"), 200)
            } catch (e: Exception) { f.close(); throw e }
            return f
        }

        /** Port d'une réponse « 227 Entering Passive Mode (h1,h2,h3,h4,p1,p2) ». */
        fun pasvPort(text: String): Int? {
            val m = Regex("(\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)").find(text) ?: return null
            return m.groupValues[5].toInt() * 256 + m.groupValues[6].toInt()
        }

        /** Port d'une réponse « 229 Entering Extended Passive Mode (|||port|) ». */
        fun epsvPort(text: String): Int? = Regex("\\(\\|\\|\\|(\\d+)\\|\\)").find(text)?.groupValues?.get(1)?.toInt()
    }

    private fun reply(): Pair<Int, String> {
        val first = reader.readLine() ?: throw FtpException(0, "Le routeur a fermé la connexion FTP")
        val code = first.take(3).toIntOrNull() ?: throw FtpException(0, "Réponse FTP illisible : $first")
        val sb = StringBuilder(first)
        if (first.length > 3 && first[3] == '-') {
            while (true) {
                val l = reader.readLine() ?: break
                sb.append('\n').append(l)
                if (l.startsWith("$code ")) break
            }
        }
        return code to sb.toString()
    }

    private fun cmd(c: String): Pair<Int, String> {
        writer.write((c + "\r\n").toByteArray(Charsets.UTF_8)); writer.flush()
        return reply()
    }

    private fun expect(r: Pair<Int, String>, vararg ok: Int) {
        if (r.first !in ok) throw FtpException(r.first, when (r.first) {
            530 -> "Le routeur refuse la connexion FTP (identifiant ou droits « ftp » de l'utilisateur)."
            550 -> "Fichier introuvable ou refusé par le routeur : ${r.second.drop(4)}"
            421 -> "Le service FTP du routeur est fermé."
            else -> "FTP : ${r.second}"
        })
    }

    private fun data(): Socket {
        var port: Int? = null
        val e = cmd("EPSV")
        if (e.first == 229) port = epsvPort(e.second)
        if (port == null) {
            val p = cmd("PASV")
            expect(p, 227)
            port = pasvPort(p.second) ?: throw FtpException(227, "Réponse PASV illisible : ${p.second}")
        }
        val s = socketFactory()
        try {
            s.connect(InetSocketAddress(host, port), timeoutMs)
            s.soTimeout = timeoutMs
        } catch (ex: IOException) {
            runCatching { s.close() }
            throw FtpException(0, "Connexion de données FTP refusée (port $port) : ${ex.message}")
        }
        return s
    }

    /** Lit un fichier ([path] tel que /file/print le donne, ex. « hotspot/login.html »). */
    fun retrieve(path: String): ByteArray {
        val d = data()
        d.use {
            expect(cmd("RETR /$path"), 125, 150)
            val out = ByteArrayOutputStream()
            d.getInputStream().copyTo(out)
            d.close()
            expect(reply(), 226, 250)
            return out.toByteArray()
        }
    }

    /** Écrit (ou remplace) un fichier. */
    fun store(path: String, bytes: ByteArray) {
        val d = data()
        d.use {
            expect(cmd("STOR /$path"), 125, 150)
            d.getOutputStream().apply { write(bytes); flush() }
            d.close()
        }
        expect(reply(), 226, 250)
    }

    /** Crée un dossier (sans erreur s'il existe déjà). */
    fun mkdir(path: String) { cmd("MKD /$path") }

    fun delete(path: String) { expect(cmd("DELE /$path"), 250, 200) }

    override fun close() {
        runCatching { writer.write("QUIT\r\n".toByteArray()); writer.flush() }
        runCatching { ctrl.close() }
    }
}
