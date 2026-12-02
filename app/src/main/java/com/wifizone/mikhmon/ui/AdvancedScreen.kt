package com.wifizone.mikhmon.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.BitmapFactory
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.wifizone.mikhmon.Services
import com.wifizone.mikhmon.account.RouterLicence
import com.wifizone.mikhmon.advanced.PortalCopy
import com.wifizone.mikhmon.advanced.PortalDesign
import com.wifizone.mikhmon.advanced.portals.PortalCatalog
import com.wifizone.mikhmon.advanced.Profiles
import com.wifizone.mikhmon.router.Profile
import com.wifizone.mikhmon.tickets.gfx.Icons
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Noms parlants des pages du portail captif de RouterOS. */
internal val PAGE_NAMES = mapOf(
    "login.html" to "Page de connexion", "status.html" to "Page « Connecté » (état)", "logout.html" to "Page de déconnexion",
    "alogin.html" to "Connexion réussie", "error.html" to "Page d'erreur", "rlogin.html" to "Redirection vers la connexion",
    "redirect.html" to "Redirection", "radvert.html" to "Publicité", "flogin.html" to "Échec de connexion",
    "fstatus.html" to "Échec (état)", "flogout.html" to "Échec (déconnexion)", "errors.txt" to "Messages d'erreur",
    "md5.js" to "Script de chiffrement (ne pas modifier)",
)

internal fun pageName(rel: String) = PAGE_NAMES[rel] ?: rel.substringAfterLast('/')

internal fun date(t: Long) = SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE).format(Date(t))

/** Les modifications sont réservées à l'accès à vie (sur un routeur autorisé). */
@Composable
fun rememberFullAccess(): Boolean {
    val acc by Services.account.account.collectAsState()
    val refused by RouterLicence.refused.collectAsState()
    return acc?.status == "lifetime" && refused == null
}

/** Garde : action permise, sinon la fenêtre « Réservé à l'accès à vie ». */
class Guard { var locked by mutableStateOf(false) }

@Composable
fun LockedDialog(activity: Activity, g: Guard) {
    if (!g.locked) return
    val acc by Services.account.account.collectAsState()
    val scope = rememberCoroutineScope()
    val p = remember { Purchase(activity, scope) }
    AlertDialog(
        onDismissRequest = { g.locked = false },
        icon = { IconBadge(Icons.CROWN, Brand.Amber, 52.dp, Brand.Premium) },
        title = { Text("Réservé à l'accès à vie") },
        text = {
            Column {
                Text("Vous pouvez tout découvrir ici. Pour modifier le portail captif ou les profils de votre routeur, " +
                    "activez l'accès à vie : vous payez une seule fois.", color = Brand.Muted)
                if (acc != null && acc?.status != "lifetime") {
                    Spacer(Modifier.height(14.dp))
                    BuyArea(p, acc, "lifetime", "", "Accès à vie — ${Fmt.money(acc!!.lifetimePrice, "F")}", icon = Icons.CROWN)
                }
            }
        },
        confirmButton = { TextButton({ g.locked = false }) { Text("Plus tard") } },
    )
    PurchaseDialogs(p)
}

@Composable
private fun LockBanner(activity: Activity) {
    val acc by Services.account.account.collectAsState()
    val scope = rememberCoroutineScope()
    val p = remember { Purchase(activity, scope) }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(22.dp)).background(Brand.Premium).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VIcon(Icons.LOCK, Color.White, size = 24.dp)
            Spacer(Modifier.width(10.dp))
            Text("Réservé à l'accès à vie", color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text("Découvrez tout ce que vous pourrez faire : les boutons s'activent avec l'accès à vie.", color = Color.White.copy(alpha = 0.95f))
        if (acc != null && acc?.status != "lifetime") {
            Spacer(Modifier.height(12.dp))
            BuyArea(p, acc, "lifetime", "", "Activer l'accès à vie — ${Fmt.money(acc!!.lifetimePrice, "F")}", brush = Brand.Hero, icon = Icons.CROWN)
        }
    }
    PurchaseDialogs(p)
}

// ====================================================================== onglet « Avancé » : accueil en tuiles
@Composable
private fun Tile(title: String, sub: String, icon: com.wifizone.mikhmon.tickets.gfx.Icon, brush: androidx.compose.ui.graphics.Brush,
                 modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(if (danger) Brand.Red.copy(alpha = 0.06f) else Color.White)
        .then(if (danger) Modifier.border(1.5.dp, Brand.Red.copy(alpha = 0.45f), RoundedCornerShape(22.dp)) else Modifier)
        .clickable(onClick = onClick).padding(16.dp)) {
        IconBadge(icon, Brand.Indigo, 46.dp, brush)
        Spacer(Modifier.height(14.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (danger) Brand.Red else Brand.Ink, maxLines = 1)
        Text(sub, color = Brand.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, minLines = 2)
    }
}

@Composable
fun AdvancedScreen(activity: Activity, nav: Nav) {
    val repo = Services.advanced
    val full = rememberFullAccess()
    val rev by repo.revision.collectAsState()
    val profiles by polling(60_000, rev) { Services.router.profiles() }
    val portal by repo.portal.collectAsState()
    /** Modèle installé : (vignette, nom, détail). */
    val installed = remember(rev) {
        repo.infos.installed()?.let { (id, at) ->
            val spec = PortalCatalog.find(id)
            when {
                spec != null -> Triple(id, spec.name, "Palier ${spec.tier.n} · ${spec.tier.label} · installé le ${date(at)}")
                id == "classique" -> Triple(id, "Classique", "Modèle offert · installé le ${date(at)}")
                else -> null
            }
        }
    }

    LaunchedEffect(Unit) {
        repo.constatInfo()
        if (repo.portal.value?.isSuccess != true) repo.load()
    }

    LazyColumnScreen {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brand.Hero).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Icons.SLIDERS, Color.White, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Paramètres avancés", color = Color.White, fontWeight = FontWeight.Black, fontSize = 23.sp, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(4.dp))
                Text("Votre portail Wi-Fi et vos profils, comme un pro", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                if (full) Pill("Accès à vie ✓", Color.White) else Pill("Lecture seule", Color.White)
            }
            Spacer(Modifier.height(12.dp))
            if (!full) LockBanner(activity)
        }
        // Portail actuel
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).clickable { nav.open(Overlay.PortalGallery) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (installed != null) PortalThumb(installed.first, Modifier.width(70.dp).aspectRatio(0.62f))
                else Box(Modifier.width(70.dp).aspectRatio(0.62f).clip(RoundedCornerShape(16.dp)).background(Brand.Bg), contentAlignment = Alignment.Center) {
                    VIcon(Icons.GLOBE, Brand.Muted, size = 26.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("PORTAIL ACTUEL", color = Brand.Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(installed?.second ?: "Page d'origine du routeur", fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text(installed?.third
                        ?: when {
                            portal == null -> "Lecture des pages du routeur…"
                            portal?.isFailure == true -> "Pages illisibles pour le moment"
                            else -> "${portal?.getOrNull()?.files?.count { !it.dir } ?: 0} fichiers dans « ${portal?.getOrNull()?.dir} »"
                        }, color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text("Changer de modèle ›", color = Brand.Indigo, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        // Tuiles
        item {
            Tile("Modèles de portail", "50 modèles pros, 5 paliers, avec vos tarifs et votre nom", Icons.SPARKLE, Brand.Premium,
                Modifier.fillMaxWidth()) { nav.open(Overlay.PortalGallery) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("Mes informations", "Nom, téléphone, infos à afficher", Icons.PHONE,
                    androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF2563EB))), Modifier.weight(1f)) { nav.open(Overlay.PortalInfo) }
                Tile("Profils de tickets", profiles?.getOrNull()?.let { "${it.size} profils · prix, durée, débit" } ?: "Prix, durée, débit", Icons.TICKET,
                    androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF0D9488))), Modifier.weight(1f)) { nav.open(Overlay.Profiles) }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("Configuration d'antenne", "Ubiquiti, Comfast, Wavlink, MikroTik…", Icons.SIGNAL,
                    androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEA580C))), Modifier.weight(1f)) { nav.open(Overlay.AntennaSetup) }
                Tile("Pages du portail", "Code, import, export, versions", Icons.CODE,
                    androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))), Modifier.weight(1f)) { nav.open(Overlay.PortalPages) }
            }
            Spacer(Modifier.height(12.dp))
            Tile("Zone danger", "Supprimer un profil, revenir au premier constat", Icons.UNDO,
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.Red, Color(0xFF991B1B))), Modifier.fillMaxWidth(), danger = true) { nav.open(Overlay.Danger) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ====================================================================== pages du portail (éditeur)
@Composable
fun PortalPagesScreen(activity: Activity, nav: Nav) {
    val repo = Services.advanced
    val scope = rememberCoroutineScope()
    val portal by repo.portal.collectAsState()
    val rev by repo.revision.collectAsState()
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var exportAsk by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<String, Map<String, ByteArray>>?>(null) }
    var result by remember { mutableStateOf<Pair<String, String>?>(null) }
    val last by produceState<com.wifizone.mikhmon.advanced.AdvancedRepo.Batch?>(null, rev) { value = repo.batches().lastOrNull() }
    LaunchedEffect(Unit) { if (repo.portal.value?.isSuccess != true) { loading = true; repo.load(); loading = false } }

    suspend fun zipBytes(): ByteArray { val o = java.io.ByteArrayOutputStream(); repo.exportZip(o); return o.toByteArray() }
    val saveZip = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PortalFiles.write(activity, uri, zipBytes()) } }
                .onSuccess { Toast.makeText(activity, "Portail enregistré sur le téléphone ✓", Toast.LENGTH_SHORT).show() }
                .onFailure { result = "Export impossible" to (it.message ?: "Erreur") }
        }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val name = PortalFiles.displayName(activity, uri); val bytes = PortalFiles.read(activity, uri)
                    name to (if (PortalFiles.isZip(name, bytes)) PortalCopy.unzip(bytes) else mapOf("login.html" to bytes))
                }
            }.onSuccess { if (it.second.isEmpty()) result = "Import" to "Ce fichier ne contient aucune page." else pending = it }
                .onFailure { result = "Import impossible" to (it.message ?: "Fichier illisible") }
        }
    }
    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("Pages du portail", { nav.back() }, "Le code de vos pages, pour les experts")
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 4.dp, 16.dp, 24.dp)) {
            item {
                Panel(Modifier.fillMaxWidth()) {
                    Text("Chaque enregistrement garde l'ancienne version sur ce téléphone (« Versions »). Pour changer de style sans code, utilisez les modèles.",
                        color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.material3.OutlinedButton({ scope.launch { loading = true; repo.load(); loading = false } }, enabled = !loading,
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(if (loading) "Lecture…" else "Relire depuis le routeur") }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.OutlinedButton({ exportAsk = true }, Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Exporter (.zip)", maxLines = 1) }
                        androidx.compose.material3.OutlinedButton({ if (full) pick.launch(arrayOf("*/*")) else guard.locked = true }, Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Importer", maxLines = 1) }
                    }
                    Text("Import : un portail complet en .zip (avec ses images), ou une page .html qui remplace login.html.", color = Brand.Muted,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
                last?.let { b ->
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.5.dp, Brand.Red.copy(alpha = 0.35f), RoundedCornerShape(18.dp)).padding(14.dp)) {
                        Text("Dernière opération : ${b.label}", fontWeight = FontWeight.SemiBold)
                        Text("le ${date(b.at)} · ${b.files.size} fichier(s)", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        BigButton("Revenir à l'état d'avant", brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.Red, Color(0xFFB91C1C))), loading = busy, icon = Icons.UNDO) {
                            if (!full) { guard.locked = true; return@BigButton }
                            busy = true
                            scope.launch {
                                runCatching { repo.undoLast() }.onSuccess { result = "Opération annulée" to it.joinToString("\n") { l -> "• $l" } }
                                    .onFailure { result = "Annulation impossible" to (it.message ?: "Erreur") }
                                busy = false
                            }
                        }
                        Text("N'annule que cette opération (pas tout comme au premier constat).", color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            val st = portal
            when {
                st == null -> item { Loading() }
                st.isFailure -> item { ErrorNote("Pages du portail illisibles : ${st.exceptionOrNull()?.message}") }
                else -> {
                    val p = st.getOrThrow()
                    item { Text("Dossier « ${p.dir} » · ${p.files.count { !it.dir }} fichiers", style = MaterialTheme.typography.labelMedium, color = Brand.Muted) }
                    p.warning?.let { w -> item { Text(w, color = Brand.Orange, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) } }
                    val order = PAGE_NAMES.keys.toList()
                    val pages = p.files.filter { !it.dir }.sortedWith(compareBy({ order.indexOf(it.rel).let { i -> if (i < 0) 100 else i } }, { it.rel.contains('/') }, { it.rel }))
                    items(pages.size) { i ->
                        val f = pages[i]
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .clickable { nav.open(Overlay.PortalPage(f.rel)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(if (f.rel.endsWith(".html")) Icons.GLOBE else if (com.wifizone.mikhmon.advanced.Portal.isText(f.rel)) Icons.CODE else Icons.GRID,
                                if (f.rel == "login.html") Brand.Indigo else Brand.Muted, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pageName(f.rel), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("${f.rel} · ${Fmt.bytes(f.size)}", color = Brand.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            Text("›", color = Brand.Muted, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
    if (exportAsk) AlertDialog(
        onDismissRequest = { exportAsk = false },
        title = { Text("Exporter le portail") },
        text = { Text("Toutes les pages du portail (avec images) dans un fichier .zip : à envoyer ou à garder sur le téléphone.") },
        confirmButton = { TextButton({
            exportAsk = false
            scope.launch {
                runCatching { val z = zipBytes(); PortalFiles.share(activity, z, "portail-${portal?.getOrNull()?.dir?.replace('/', '-') ?: "hotspot"}.zip") }
                    .onFailure { result = "Export impossible" to (it.message ?: "Erreur") }
            }
        }) { Text("Partager") } },
        dismissButton = { TextButton({ exportAsk = false; saveZip.launch("portail-${portal?.getOrNull()?.dir?.replace('/', '-') ?: "hotspot"}.zip") }) { Text("Enregistrer sur le téléphone") } },
    )
    pending?.let { (name, files) ->
        val login = files["login.html"]
        val warn = login?.let { PortalDesign.loginProblems(String(it)) }.orEmpty()
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Importer « $name » ?") },
            text = {
                Text("${files.size} fichier(s) seront envoyés dans le portail du routeur : " + files.keys.take(6).joinToString(", ") + (if (files.size > 6) "…" else "") +
                    (if (login == null) "\n\nCe fichier n'a pas de login.html : est-ce bien un portail ?" else "") +
                    (if (warn.isEmpty()) "" else "\n\nAttention (login.html) :\n" + warn.joinToString("\n") { "• $it" }) +
                    "\n\nLes pages actuelles sont gardées : « Revenir à l'état d'avant » les remet.")
            },
            confirmButton = {
                TextButton({
                    pending = null; busy = true
                    scope.launch {
                        runCatching { repo.saveAll(files, "Import de « $name »") }
                            .onSuccess { result = "Portail importé ✓" to "${files.size} fichier(s) envoyés au routeur. Pour revenir en arrière : « Revenir à l'état d'avant »." }
                            .onFailure { result = "Import impossible" to (it.message ?: "Erreur") }
                        busy = false
                    }
                }) { Text("Importer") }
            },
            dismissButton = { TextButton({ pending = null }) { Text("Annuler") } },
        )
    }
    result?.let { (t, m) -> AlertDialog(onDismissRequest = { result = null }, title = { Text(t) }, text = { Text(m) }, confirmButton = { TextButton({ result = null }) { Text("OK") } }) }
    LockedDialog(activity, guard)
}

// ====================================================================== profils
@Composable
fun ProfilesScreen(activity: Activity, nav: Nav) {
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val rev by Services.advanced.revision.collectAsState()
    val profiles by polling(60_000, rev) { Services.router.profiles() }
    val users by polling(60_000, rev) { Services.router.users() }
    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("Profils de tickets", { nav.back() }, "Prix, durée et débit de chaque ticket")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                val list = profiles?.getOrNull()
                val count = users?.getOrNull()?.groupingBy { it.profile }?.eachCount().orEmpty()
                if (list == null) { if (profiles?.isFailure == true) ErrorNote("Profils illisibles : ${profiles?.exceptionOrNull()?.message}") else Loading() }
                else list.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { ProfileRow(p, count[p.name] ?: 0) }
                        if (p.name != "default") Box(Modifier.size(40.dp).clip(CircleShape).clickable { if (full) nav.advDialog = "supprimer:${p.name}" else guard.locked = true },
                            contentAlignment = Alignment.Center) { VIcon(Icons.TRASH, Brand.Red.copy(alpha = 0.8f), size = 18.dp) }
                    }
                }
            }
            Text("Supprimer un profil est une action de la zone danger : une confirmation vous est demandée.", color = Brand.Muted,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
        }
        Column(Modifier.padding(16.dp)) { BigButton("Nouveau profil", icon = Icons.TICKET) { if (full) nav.open(Overlay.NewProfile) else guard.locked = true } }
    }
    DangerDialogs(activity, nav, users?.getOrNull())
    LockedDialog(activity, guard)
}

// ====================================================================== zone danger
@Composable
fun DangerScreen(activity: Activity, nav: Nav) {
    val repo = Services.advanced
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val constat by repo.constat.collectAsState()
    val rev by repo.revision.collectAsState()
    val profiles by polling(60_000, rev) { Services.router.profiles() }
    val users by polling(60_000, rev) { Services.router.users() }
    LaunchedEffect(Unit) { repo.constatInfo() }
    fun act(f: () -> Unit) { if (full) f() else guard.locked = true }
    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("Zone danger", { nav.back() }, "Actions irréversibles sur le routeur")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Red.copy(alpha = 0.05f))
                .border(1.5.dp, Brand.Red.copy(alpha = 0.55f), RoundedCornerShape(22.dp)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Icons.UNDO, Brand.Red, size = 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Revenir à l'état du premier constat", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                val c = constat
                Text(
                    if (c == null) "Le premier constat est pris à la première ouverture de l'onglet Avancé (routeur joignable)."
                    else "Constat du ${date(c.at)}${if (c.router.isNotBlank()) " sur « ${c.router} »" else ""} : " +
                        "${if (c.portalOk) "${c.files.count { !it.dir }} fichiers du portail" else "portail non lu"}, ${c.profiles} profils. " +
                        "Tout ce qui a changé depuis sera remis comme à ce moment-là.",
                    color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                BigButton("Revenir au premier constat", brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.Red, Color(0xFFB91C1C))),
                    enabled = c != null, icon = Icons.UNDO) { act { nav.advDialog = "constat" } }
            }
            SectionTitle("Supprimer un profil")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(12.dp)) {
                val list = profiles?.getOrNull().orEmpty().filter { it.name != "default" }
                val count = users?.getOrNull()?.groupingBy { it.profile }?.eachCount().orEmpty()
                if (profiles == null) Loading()
                list.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Profil « ${p.name} »", fontWeight = FontWeight.SemiBold)
                            Text("${count[p.name] ?: 0} ticket(s) sur le routeur", color = Brand.Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton({ act { nav.advDialog = "supprimer:${p.name}" } }, shape = RoundedCornerShape(12.dp)) {
                            VIcon(Icons.TRASH, Brand.Red, size = 16.dp); Spacer(Modifier.width(6.dp)); Text("Supprimer", color = Brand.Red)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    DangerDialogs(activity, nav, users?.getOrNull())
    LockedDialog(activity, guard)
}

/** Confirmations de la zone danger (suppression d'un profil, retour au premier constat). */
@Composable
private fun DangerDialogs(activity: Activity, nav: Nav, users: List<com.wifizone.mikhmon.router.HsUser>?) {
    val repo = Services.advanced
    val scope = rememberCoroutineScope()
    val constat by repo.constat.collectAsState()
    var busy by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Pair<String, String>?>(null) }
    val dlg = nav.advDialog
    if (dlg != null && dlg.startsWith("supprimer:")) {
        val name = dlg.removePrefix("supprimer:")
        val n = users?.count { it.profile == name } ?: 0
        DangerDialog(
            title = "Supprimer le profil « $name » ?",
            text = "Le profil et son contrôle d'expiration (Mikhmon) seront supprimés du routeur." +
                (if (n > 0) "\n\n$n ticket(s) utilisent ce profil : ils perdront leur prix, leur durée et leur débit, et risquent de ne plus fonctionner." else "") +
                "\n\nVous pourrez le retrouver avec « Revenir au premier constat » s'il existait à ce moment-là.",
            confirmWord = name, action = "Supprimer définitivement", busy = busy == "supprimer",
            onCancel = { nav.advDialog = null },
        ) {
            busy = "supprimer"
            scope.launch {
                runCatching { repo.deleteProfile(name) }
                    .onSuccess { Toast.makeText(activity, "Profil « $name » supprimé", Toast.LENGTH_SHORT).show() }
                    .onFailure { result = "Suppression impossible" to (it.message ?: "Erreur") }
                busy = null; nav.advDialog = null
            }
        }
    }
    if (dlg == "constat") {
        var portalToo by remember { mutableStateOf(true) }
        var profilesToo by remember { mutableStateOf(true) }
        DangerDialog(
            title = "Revenir au premier constat ?",
            text = "Le routeur sera remis comme le ${constat?.let { date(it.at) } ?: "—"} :\n" +
                "• pages du portail : fichiers d'origine remis, fichiers ajoutés depuis supprimés ;\n" +
                "• profils : profils créés depuis supprimés, profils supprimés recréés, réglages remis.\n\n" +
                "Les tickets et les ventes ne sont pas touchés.",
            confirmWord = "CONSTAT", action = "Tout remettre comme avant", busy = busy == "constat",
            extra = {
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(portalToo, { portalToo = it }); Spacer(Modifier.width(8.dp)); Text("Pages du portail") }
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(profilesToo, { profilesToo = it }); Spacer(Modifier.width(8.dp)); Text("Profils de tickets") }
            },
            onCancel = { nav.advDialog = null },
        ) {
            busy = "constat"
            scope.launch {
                runCatching { repo.restoreConstat(portalToo && constat?.portalOk == true, profilesToo) }
                    .onSuccess {
                        if (portalToo) repo.infos.clearInstalled()
                        result = "Routeur remis comme au premier constat" to (it.ifEmpty { listOf("Rien n'avait changé.") }.joinToString("\n") { "• $it" })
                    }
                    .onFailure { result = "Retour impossible" to (it.message ?: "Erreur") }
                busy = null; nav.advDialog = null
            }
        }
    }
    result?.let { (t, m) ->
        AlertDialog(onDismissRequest = { result = null }, title = { Text(t) }, text = { Text(m) },
            confirmButton = { TextButton({ result = null }) { Text("OK") } })
    }
}

@Composable
private fun LazyColumnScreen(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().background(Brand.Bg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), content = content)
}

@Composable
private fun ProfileRow(p: Profile, tickets: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(Icons.TICKET, Brand.Indigo, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
            val bits = listOfNotNull(p.validity?.let { Fmt.ros(it) }, p.rateLimit.ifBlank { null }?.let { "débit $it" },
                "${p.sharedUsers.ifBlank { "1" }} appareil(s)", "$tickets ticket(s)")
            Text(bits.joinToString(" · "), color = Brand.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        p.price?.let { Text(Fmt.money(it.toLongOrNull() ?: 0, Services.settings.load()?.currency?.ifBlank { null } ?: "F"), fontWeight = FontWeight.Bold, color = Brand.Indigo) }
    }
}

/** Confirmation rouge : il faut recopier [confirmWord] pour valider. */
@Composable
private fun DangerDialog(
    title: String, text: String, confirmWord: String, action: String, busy: Boolean,
    extra: (@Composable () -> Unit)? = null, onCancel: () -> Unit, onConfirm: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        icon = { Text("⚠", fontSize = 30.sp, color = Brand.Red) },
        title = { Text(title, color = Brand.Red) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("ZONE DANGER", color = Brand.Red, fontWeight = FontWeight.Black, letterSpacing = 2.sp, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Text(text)
                extra?.let { Spacer(Modifier.height(8.dp)); it() }
                Spacer(Modifier.height(12.dp))
                Text("Pour confirmer, tapez « $confirmWord » :", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(typed, { typed = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    placeholder = { Text(confirmWord, color = Brand.Muted.copy(alpha = 0.6f)) },
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Brand.Red.copy(alpha = 0.55f), focusedBorderColor = Brand.Red,
                        unfocusedContainerColor = Color.White, focusedContainerColor = Color.White))
            }
        },
        confirmButton = {
            TextButton(onConfirm, enabled = !busy && typed.trim().equals(confirmWord, ignoreCase = true)) {
                Text(if (busy) "Un instant…" else action, color = if (typed.trim().equals(confirmWord, true)) Brand.Red else Brand.Muted, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onCancel, enabled = !busy) { Text("Annuler") } },
    )
}

// ====================================================================== aperçu HTML
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlPreview(html: String, base: File, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { c ->
            WebView(c).apply {
                settings.javaScriptEnabled = false
                @Suppress("DEPRECATION")
                settings.allowFileAccess = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                }
            }
        },
        update = { w ->
            if (w.tag != html) { w.tag = html; w.loadDataWithBaseURL("file://${base.absolutePath}/", html, "text/html", "utf-8", null) }
        },
        modifier = modifier,
    )
}

private fun previewOf(html: String, error: Boolean): String {
    val router = Services.settings.load()?.hotspotName?.ifBlank { null } ?: "Mon Wi-Fi"
    return PortalDesign.preview(html, PortalDesign.sampleVars(router) + if (error) mapOf("error" to "code invalide") else emptyMap())
}

// ====================================================================== une page du portail
@Composable
fun PortalPageScreen(activity: Activity, nav: Nav, rel: String) {
    val repo = Services.advanced
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    val st = repo.portal.collectAsState().value?.getOrNull()
    val rev by repo.revision.collectAsState()
    val isText = com.wifizone.mikhmon.advanced.Portal.isText(rel)
    val original = remember(st, rev) { st?.let { repo.text(it, rel) } ?: "" }
    var text by remember(original) { mutableStateOf(original) }
    var tab by remember { mutableStateOf(if (rel.endsWith(".html") || rel.endsWith(".htm")) 0 else 1) }
    var showError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var problems by remember { mutableStateOf<List<String>>(emptyList()) }
    var versions by remember { mutableStateOf<List<Pair<Long, File>>?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    val changed = text != original
    var exportAsk by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    var justImported by remember { mutableStateOf(false) }

    fun save(bytes: ByteArray, done: String, label: String = "Modification de $rel", after: () -> Unit = {}) {
        saving = true
        scope.launch {
            runCatching { repo.save(rel, bytes, label) }
                .onSuccess { Toast.makeText(activity, done, Toast.LENGTH_SHORT).show(); after() }
                .onFailure { msg = it.message ?: "Enregistrement impossible" }
            saving = false
        }
    }

    /** Version enregistrée sur le routeur (copie du téléphone). */
    fun current(): ByteArray = st?.let { repo.bytes(it, rel) } ?: text.toByteArray()

    val saveAs = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument(PortalFiles.mimeOf(rel))) { uri ->
        if (uri != null) scope.launch {
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PortalFiles.write(activity, uri, current()) } }
                .onSuccess { Toast.makeText(activity, "${rel.substringAfterLast('/')} enregistré sur le téléphone ✓", Toast.LENGTH_SHORT).show() }
                .onFailure { msg = it.message ?: "Export impossible" }
        }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PortalFiles.displayName(activity, uri) to PortalFiles.read(activity, uri) } }
                .onSuccess { pendingImport = it }.onFailure { msg = it.message ?: "Fichier illisible" }
        }
    }

    /** Remet la version d'avant de cette page (celle d'avant le dernier enregistrement ou import). */
    fun previous() {
        if (!full) { guard.locked = true; return }
        scope.launch {
            val v = repo.versions(rel).firstOrNull()
            if (v == null) msg = "Aucune version d'avant pour cette page : elle n'a pas encore été modifiée depuis l'application."
            else save(v.second.readBytes(), "Version du ${date(v.first)} remise ✓", "Retour à la version d'avant de $rel") { justImported = false }
        }
    }

    @Composable
    fun FileActions() {
        if (justImported) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(Brand.Green.copy(alpha = 0.1f)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Fichier importé sur le routeur ✓", color = Brand.Green, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton({ previous() }) { Text("Revenir à la version d'avant", color = Brand.Red) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ exportAsk = true }, Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
                VIcon(Icons.DOWNLOAD, Brand.Indigo, size = 16.dp); Spacer(Modifier.width(4.dp)); Text("Exporter", maxLines = 1) }
            OutlinedButton({ if (full) pick.launch(arrayOf("*/*")) else guard.locked = true }, Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
                VIcon(Icons.CODE, Brand.Indigo, size = 16.dp); Spacer(Modifier.width(4.dp)); Text("Importer", maxLines = 1) }
            OutlinedButton({ previous() }, Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
                VIcon(Icons.UNDO, Brand.Red, size = 16.dp); Spacer(Modifier.width(4.dp)); Text("Avant", maxLines = 1, color = Brand.Red) }
        }
    }

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader(pageName(rel), { nav.back() }, "${st?.dir ?: "hotspot"}/$rel")
        if (st == null) { Loading(); return@Column }
        if (isText) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Segmented(listOf("Aperçu", "Code"), tab, { tab = it })
                Spacer(Modifier.height(8.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(Color.White)) {
                if (tab == 0) HtmlPreview(previewOf(text, showError), st.local, Modifier.fillMaxSize())
                else {
                    BasicTextField(text, { if (full) text = it else guard.locked = true },
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Brand.Ink, lineHeight = 17.sp),
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp))
                }
            }
            Column(Modifier.padding(16.dp)) {
                if (tab == 0 && text.contains("\$(if error)")) Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(showError, { showError = it }); Spacer(Modifier.width(8.dp)); Text("Voir avec un message d'erreur", style = MaterialTheme.typography.bodySmall)
                }
                FileActions()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ scope.launch { versions = repo.versions(rel) } }, Modifier.weight(1f)) { Text("Toutes les versions") }
                    TextButton({ text = original }, Modifier.weight(1f), enabled = changed) { Text("Annuler mes changements") }
                }
                BigButton(if (changed) "Enregistrer sur le routeur" else "Aucune modification", enabled = changed || !full, loading = saving, icon = Icons.CHECK) {
                    if (!full) { guard.locked = true; return@BigButton }
                    val p = if (rel == "login.html") PortalDesign.loginProblems(text) else emptyList()
                    if (p.isNotEmpty()) problems = p else save(text.toByteArray(), "Page enregistrée sur le routeur ✓")
                }
            }
        } else {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                FileActions()
                Spacer(Modifier.height(10.dp))
                val f = PortalCopy.safe(st.local, rel)
                val bmp = remember(f, rev) { runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() }
                Panel(Modifier.fillMaxWidth()) {
                    if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 320.dp))
                    else Text("Fichier non modifiable ici (${Fmt.bytes(f.length())}).", color = Brand.Muted)
                }
            }
        }
    }

    if (exportAsk) AlertDialog(
        onDismissRequest = { exportAsk = false },
        title = { Text("Exporter ${rel.substringAfterLast('/')}") },
        text = { Text("La version enregistrée sur le routeur. Envoyez-la vers une autre application (WhatsApp, e-mail, Drive…) ou gardez-la sur le téléphone.") },
        confirmButton = { TextButton({ exportAsk = false; PortalFiles.share(activity, current(), rel) }) { Text("Partager") } },
        dismissButton = { TextButton({ exportAsk = false; saveAs.launch(rel.substringAfterLast('/')) }) { Text("Enregistrer sur le téléphone") } },
    )
    pendingImport?.let { (name, bytes) ->
        val warn = if (rel == "login.html" && com.wifizone.mikhmon.advanced.Portal.isText(name)) PortalDesign.loginProblems(String(bytes)) else emptyList()
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Importer « $name » ?") },
            text = {
                Text("Il remplacera « $rel » sur le routeur (${Fmt.bytes(bytes.size.toLong())}). La page actuelle est gardée : le bouton « Avant » la remet." +
                    if (warn.isEmpty()) "" else "\n\nAttention :\n" + warn.joinToString("\n") { "• $it" })
            },
            confirmButton = {
                TextButton({
                    pendingImport = null
                    save(bytes, "« $name » importé sur le routeur ✓", "Import de $rel") { justImported = true; text = String(bytes) }
                }) { Text("Importer", color = if (warn.isEmpty()) Brand.Indigo else Brand.Red) }
            },
            dismissButton = { TextButton({ pendingImport = null }) { Text("Annuler") } },
        )
    }
    if (problems.isNotEmpty()) AlertDialog(
        onDismissRequest = { problems = emptyList() },
        title = { Text("Attention : connexion en danger", color = Brand.Red) },
        text = { Text("Avec cette page, vos clients risquent de ne plus pouvoir se connecter :\n" + problems.joinToString("\n") { "• $it" } +
            "\n\nVérifiez le code, ou enregistrez quand même (l'ancienne version reste disponible dans « Versions »).") },
        confirmButton = { TextButton({ problems = emptyList(); save(text.toByteArray(), "Page enregistrée sur le routeur") }) { Text("Enregistrer quand même", color = Brand.Red) } },
        dismissButton = { TextButton({ problems = emptyList() }) { Text("Corriger") } },
    )
    versions?.let { list ->
        AlertDialog(
            onDismissRequest = { versions = null },
            title = { Text("Versions précédentes") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (list.isEmpty()) Text("Aucune ancienne version : elles sont gardées ici à chaque enregistrement.", color = Brand.Muted)
                    list.forEach { (t, f) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            versions = null
                            if (!full) guard.locked = true else save(f.readBytes(), "Version du ${date(t)} remise ✓")
                        }.padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            VIcon(Icons.UNDO, Brand.Indigo, size = 18.dp); Spacer(Modifier.width(10.dp))
                            Text("Remettre la version du ${date(t)}", modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { TextButton({ versions = null }) { Text("Fermer") } },
        )
    }
    msg?.let { AlertDialog(onDismissRequest = { msg = null }, title = { Text("Routeur") }, text = { Text(it) }, confirmButton = { TextButton({ msg = null }) { Text("OK") } }) }
    LockedDialog(activity, guard)
}

// ====================================================================== portail tout prêt
@Composable
fun PortalReadyScreen(activity: Activity, nav: Nav) {
    val repo = Services.advanced
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    val st = repo.portal.collectAsState().value?.getOrNull()
    val settings = remember { Services.settings.load() }
    val cur = settings?.currency?.ifBlank { null } ?: "F"
    val infos = remember { Services.advanced.infos.load() }
    var name by remember { mutableStateOf(infos.network) }
    var message by remember { mutableStateOf(infos.message.ifBlank { "Entrez le code de votre ticket pour vous connecter." }) }
    var theme by remember { mutableStateOf(PortalDesign.Theme.INDIGO) }
    var phone by remember { mutableStateOf(infos.phone) }
    var codeOnly by remember { mutableStateOf(infos.mode != com.wifizone.mikhmon.advanced.portals.PortalMode.USER_PASS) }
    var showPrices by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val profiles by polling(120_000) { Services.router.profiles() }
    val prices = if (!showPrices) emptyList() else profiles?.getOrNull().orEmpty().filter { it.price != null && it.name != "default" }
        .map { PortalDesign.Price(it.validity?.let { v -> Fmt.ros(v).replace(" 0 h", "") } ?: it.name, Fmt.money(it.price!!.toLongOrNull() ?: 0, cur)) }
    val design = PortalDesign.Design(name, message, theme, phone, codeOnly, prices)
    val html = PortalDesign.login(design)

    Column(Modifier.fillMaxSize().background(Brand.Bg).verticalScroll(rememberScrollState())) {
        BackHeader("Portail tout prêt", { nav.back() }, "Votre page de connexion, sans écrire de code")
        Column(Modifier.padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(430.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, Brand.Line, RoundedCornerShape(22.dp))) {
                HtmlPreview(previewOf(html, false), st?.local ?: activity.cacheDir, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(12.dp))
            Panel(Modifier.fillMaxWidth()) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nom de votre Wi-Fi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(message, { message = it.take(160) }, label = { Text("Message d'accueil") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(phone, { phone = it.take(20) }, label = { Text("Téléphone / WhatsApp pour acheter (facultatif)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text("Couleurs", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalDesign.Theme.values().forEach { t ->
                        val c = Color(android.graphics.Color.parseColor(t.c1))
                        SelectChip(t.label, theme == t, color = c) { theme = t }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Code seul", fontWeight = FontWeight.SemiBold)
                        Text("Le client tape seulement le code du ticket (tickets Mikhmon « code = mot de passe »).", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(codeOnly, { codeOnly = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Afficher les prix", fontWeight = FontWeight.SemiBold)
                        Text("Lus dans vos profils : ${prices.size} tarif(s).", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(showPrices, { showPrices = it })
                }
            }
            Spacer(Modifier.height(12.dp))
            BigButton("Installer sur le routeur", brush = Brand.Premium, loading = saving, icon = Icons.DOWNLOAD) {
                if (!full) guard.locked = true else if (st == null) msg = "Pages du portail non chargées : ouvrez l'onglet Avancé sur le Wi-Fi du routeur." else confirm = true
            }
            Text("La page de connexion actuelle est gardée sur ce téléphone : vous pourrez la remettre à tout moment.",
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 10.dp))
            Spacer(Modifier.height(20.dp))
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Remplacer la page de connexion ?") },
        text = { Text("login.html sera remplacée par ce portail. L'ancienne page reste dans « Versions » (page de connexion) et dans le premier constat.") },
        confirmButton = {
            TextButton({
                confirm = false; saving = true
                scope.launch {
                    runCatching { repo.save("login.html", html.toByteArray()); repo.infos.markInstalled("classique") }
                        .onSuccess { Toast.makeText(activity, "Portail installé sur le routeur ✓", Toast.LENGTH_LONG).show(); nav.back() }
                        .onFailure { msg = it.message ?: "Installation impossible" }
                    saving = false
                }
            }) { Text("Installer") }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } },
    )
    msg?.let { AlertDialog(onDismissRequest = { msg = null }, title = { Text("Routeur") }, text = { Text(it) }, confirmButton = { TextButton({ msg = null }) { Text("OK") } }) }
    LockedDialog(activity, guard)
}

// ====================================================================== nouveau profil
@Composable
fun NewProfileScreen(activity: Activity, nav: Nav) {
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    val cur = Services.settings.load()?.currency?.ifBlank { null } ?: "F"
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var validity by remember { mutableStateOf("1d") }
    var rate by remember { mutableStateOf("2M/5M") }
    var shared by remember { mutableStateOf(1) }
    var expiry by remember { mutableStateOf(Profiles.Expiry.REMOVE_RECORD) }
    var lock by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val errors = buildList {
        if (name.isNotBlank() && !Profiles.validName(name)) add("Nom : 40 caractères au plus, sans guillemets.")
        if (!Profiles.validValidity(validity)) add("Durée : par exemple 3h, 1d, 7d ou 30d.")
        if (!Profiles.validRate(rate)) add("Débit : par exemple 2M/5M (envoi/réception), ou vide pour illimité.")
    }
    Column(Modifier.fillMaxSize().background(Brand.Bg).verticalScroll(rememberScrollState())) {
        BackHeader("Nouveau profil", { nav.back() }, "Un type de ticket : prix, durée, débit")
        Column(Modifier.padding(horizontal = 16.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nom du profil (ex. 1jour, 3heures)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(price, { price = it.filter(Char::isDigit).take(9) }, label = { Text("Prix ($cur)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(sell, { sell = it.filter(Char::isDigit).take(9) }, label = { Text("Prix de vente") }, singleLine = true, placeholder = { Text(price.ifBlank { "0" }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Text("Durée du ticket", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1h" to "1 h", "3h" to "3 h", "12h" to "12 h", "1d" to "1 jour", "3d" to "3 jours", "7d" to "1 semaine", "30d" to "1 mois")
                        .forEach { (v, l) -> SelectChip(l, validity == v) { validity = v } }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(validity, { validity = it.trim().take(12) }, label = { Text("Durée (format RouterOS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text("Débit (envoi/réception)", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to "Illimité", "1M/2M" to "1M/2M", "2M/5M" to "2M/5M", "5M/10M" to "5M/10M", "10M/20M" to "10M/20M")
                        .forEach { (v, l) -> SelectChip(l, rate == v) { rate = v } }
                }
                Spacer(Modifier.height(12.dp))
                Text("Appareils par ticket", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..4).forEach { n -> SelectChip("$n", shared == n) { shared = n } } }
                Spacer(Modifier.height(12.dp))
                Text("À l'expiration", style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                Profiles.Expiry.values().forEach { e ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { expiry = e }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(expiry == e, { expiry = e })
                        Text(e.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Bloquer sur le premier appareil", fontWeight = FontWeight.SemiBold)
                        Text("Le ticket ne marche que sur l'appareil qui l'a utilisé en premier.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(lock, { lock = it })
                }
            }
            errors.forEach { Spacer(Modifier.height(6.dp)); ErrorNote(it) }
            Spacer(Modifier.height(12.dp))
            BigButton("Créer le profil", enabled = name.isNotBlank() && errors.isEmpty(), loading = saving, icon = Icons.CHECK) {
                if (!full) { guard.locked = true; return@BigButton }
                saving = true
                scope.launch {
                    val p = Profiles.NewProfile(name, price.toLongOrNull() ?: 0, sell.toLongOrNull() ?: price.toLongOrNull() ?: 0, validity, rate, shared, expiry, lock)
                    runCatching { Services.advanced.createProfile(p) }
                        .onSuccess { Toast.makeText(activity, "Profil « ${p.cleanName} » créé ✓", Toast.LENGTH_SHORT).show(); nav.back() }
                        .onFailure { msg = it.message ?: "Création impossible" }
                    saving = false
                }
            }
            Text("Le profil est créé comme dans Mikhmon : prix, durée et expiration des tickets fonctionnent aussi dans Mikhmon.",
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 10.dp))
            Spacer(Modifier.height(20.dp))
        }
    }
    msg?.let { AlertDialog(onDismissRequest = { msg = null }, title = { Text("Routeur") }, text = { Text(it) }, confirmButton = { TextButton({ msg = null }) { Text("OK") } }) }
    LockedDialog(activity, guard)
}
