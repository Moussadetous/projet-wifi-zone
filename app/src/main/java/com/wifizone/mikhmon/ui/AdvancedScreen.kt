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
import com.wifizone.mikhmon.advanced.Profiles
import com.wifizone.mikhmon.router.Profile
import com.wifizone.mikhmon.tickets.gfx.Icons
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Noms parlants des pages du portail captif de RouterOS. */
private val PAGE_NAMES = mapOf(
    "login.html" to "Page de connexion", "status.html" to "Page « Connecté » (état)", "logout.html" to "Page de déconnexion",
    "alogin.html" to "Connexion réussie", "error.html" to "Page d'erreur", "rlogin.html" to "Redirection vers la connexion",
    "redirect.html" to "Redirection", "radvert.html" to "Publicité", "flogin.html" to "Échec de connexion",
    "fstatus.html" to "Échec (état)", "flogout.html" to "Échec (déconnexion)", "errors.txt" to "Messages d'erreur",
    "md5.js" to "Script de chiffrement (ne pas modifier)",
)

private fun pageName(rel: String) = PAGE_NAMES[rel] ?: rel.substringAfterLast('/')

private fun date(t: Long) = SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE).format(Date(t))

/** Les modifications sont réservées à l'accès à vie (sur un routeur autorisé). */
@Composable
private fun rememberFull(): Boolean {
    val acc by Services.account.account.collectAsState()
    val refused by RouterLicence.refused.collectAsState()
    return acc?.status == "lifetime" && refused == null
}

/** Garde : action permise, sinon la fenêtre « Réservé à l'accès à vie ». */
class Guard { var locked by mutableStateOf(false) }

@Composable
private fun LockedDialog(activity: Activity, g: Guard) {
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

// ====================================================================== onglet « Avancé »
@Composable
fun AdvancedScreen(activity: Activity, nav: Nav) {
    val repo = Services.advanced
    val full = rememberFull()
    val guard = remember { Guard() }
    fun act(f: () -> Unit) { if (full) f() else guard.locked = true }
    val scope = rememberCoroutineScope()
    val portal by repo.portal.collectAsState()
    val constat by repo.constat.collectAsState()
    val rev by repo.revision.collectAsState()
    var loading by remember { mutableStateOf(false) }
    val profiles by polling(60_000, rev) { Services.router.profiles() }
    val users by polling(60_000, rev) { Services.router.users() }
    var busy by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) {
        repo.constatInfo()
        if (repo.portal.value?.isSuccess != true) { loading = true; repo.load(); loading = false }
    }

    LazyColumnScreen {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brand.Hero).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Icons.SLIDERS, Color.White, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Paramètres avancés", color = Color.White, fontWeight = FontWeight.Black, fontSize = 23.sp)
                        Text("Portail captif, profils de tickets, retour à l'état d'origine", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (full) Pill("Accès à vie ✓", Color.White, filled = false) else Pill("Lecture seule", Color.White)
            }
            Spacer(Modifier.height(12.dp))
            if (!full) LockBanner(activity)
        }

        // -------------------------------------------------------------- portail captif
        item {
            SectionTitle("Portail captif", action = if (loading) null else "Relire", onAction = { scope.launch { loading = true; repo.load(); loading = false } })
            Panel(Modifier.fillMaxWidth()) {
                Text("La page que vos clients voient avant de se connecter au Wi-Fi. Modifiez-la ici, voyez le résultat tout de suite : " +
                    "l'ancienne version est gardée sur ce téléphone.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                BigButton("Portail tout prêt", brush = Brand.Premium, icon = Icons.SPARKLE) { nav.open(Overlay.PortalReady) }
                Spacer(Modifier.height(12.dp))
                val st = portal
                when {
                    loading && st == null -> Loading()
                    st == null -> {}
                    st.isFailure -> ErrorNote("Pages du portail illisibles : ${st.exceptionOrNull()?.message}")
                    else -> {
                        val p = st.getOrThrow()
                        Text("Dossier « ${p.dir} » · ${p.files.count { !it.dir }} fichiers", style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
                        p.warning?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Brand.Orange, style = MaterialTheme.typography.bodySmall) }
                        val order = PAGE_NAMES.keys.toList()
                        val pages = p.files.filter { !it.dir }.sortedWith(compareBy({ order.indexOf(it.rel).let { i -> if (i < 0) 100 else i } }, { it.rel.contains('/') }, { it.rel }))
                        pages.forEach { f ->
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Brand.Bg)
                                .clickable { nav.open(Overlay.PortalPage(f.rel)) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(if (f.rel.endsWith(".html")) Icons.GLOBE else if (com.wifizone.mikhmon.advanced.Portal.isText(f.rel)) Icons.CODE else Icons.GRID,
                                    if (f.rel == "login.html") Brand.Indigo else Brand.Muted, 34.dp)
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

        // -------------------------------------------------------------- profils
        item {
            SectionTitle("Profils de tickets")
            Panel(Modifier.fillMaxWidth()) {
                Text("Prix, durée et débit de chaque type de ticket (comme dans Mikhmon).", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                val list = profiles?.getOrNull()
                val count = users?.getOrNull()?.groupingBy { it.profile }?.eachCount().orEmpty()
                if (list == null) { if (profiles?.isFailure == true) ErrorNote("Profils illisibles : ${profiles?.exceptionOrNull()?.message}") else Loading() }
                else list.forEach { p -> ProfileRow(p, count[p.name] ?: 0) }
                Spacer(Modifier.height(12.dp))
                BigButton("Nouveau profil", icon = Icons.TICKET) { act { nav.open(Overlay.NewProfile) } }
            }
        }

        // -------------------------------------------------------------- zone danger
        item {
            SectionTitle("Zone danger")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Red.copy(alpha = 0.05f))
                .border(1.5.dp, Brand.Red.copy(alpha = 0.55f), RoundedCornerShape(22.dp)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚠", fontSize = 20.sp, color = Brand.Red)
                    Spacer(Modifier.width(8.dp))
                    Text("Actions irréversibles sur le routeur", color = Brand.Red, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("Supprimer un profil peut empêcher les tickets de ce profil de fonctionner. Lisez bien avant de confirmer.",
                    color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                val list = profiles?.getOrNull().orEmpty().filter { it.name != "default" }
                val count = users?.getOrNull()?.groupingBy { it.profile }?.eachCount().orEmpty()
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
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Red.copy(alpha = 0.25f)))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Icons.UNDO, Brand.Red, size = 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Revenir à l'état du premier constat", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                val c = constat
                Text(
                    if (c == null) "Le premier constat est pris à la première ouverture de cet écran (routeur joignable)."
                    else "Constat du ${date(c.at)}${if (c.router.isNotBlank()) " sur « ${c.router} »" else ""} : " +
                        "${if (c.portalOk) "${c.files.count { !it.dir }} fichiers du portail" else "portail non lu"}, ${c.profiles} profils. " +
                        "Tout ce qui a changé depuis sera remis comme à ce moment-là.",
                    color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                BigButton("Revenir au premier constat", brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.Red, Color(0xFFB91C1C))),
                    enabled = c != null, loading = busy == "constat", icon = Icons.UNDO) { act { nav.advDialog = "constat" } }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    // Confirmations de la zone danger.
    val dlg = nav.advDialog
    if (dlg != null && dlg.startsWith("supprimer:")) {
        val name = dlg.removePrefix("supprimer:")
        val n = users?.getOrNull()?.count { it.profile == name } ?: 0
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
                    .onSuccess { result = "Routeur remis comme au premier constat" to (it.ifEmpty { listOf("Rien n'avait changé.") }.joinToString("\n") { "• $it" }) }
                    .onFailure { result = "Retour impossible" to (it.message ?: "Erreur") }
                busy = null; nav.advDialog = null
            }
        }
    }
    result?.let { (t, m) ->
        AlertDialog(onDismissRequest = { result = null }, title = { Text(t) }, text = { Text(m) },
            confirmButton = { TextButton({ result = null }) { Text("OK") } })
    }
    LockedDialog(activity, guard)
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
    val full = rememberFull()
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

    fun save(bytes: ByteArray, done: String) {
        saving = true
        scope.launch {
            runCatching { repo.save(rel, bytes) }
                .onSuccess { Toast.makeText(activity, done, Toast.LENGTH_SHORT).show() }
                .onFailure { msg = it.message ?: "Enregistrement impossible" }
            saving = false
        }
    }

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader(pageName(rel), { nav.overlay = null }, "${st?.dir ?: "hotspot"}/$rel")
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ scope.launch { versions = repo.versions(rel) } }, Modifier.weight(1f)) { Text("Versions") }
                    OutlinedButton({ text = original }, Modifier.weight(1f), enabled = changed) { Text("Annuler") }
                }
                Spacer(Modifier.height(8.dp))
                BigButton(if (changed) "Enregistrer sur le routeur" else "Aucune modification", enabled = changed || !full, loading = saving, icon = Icons.CHECK) {
                    if (!full) { guard.locked = true; return@BigButton }
                    val p = if (rel == "login.html") PortalDesign.loginProblems(text) else emptyList()
                    if (p.isNotEmpty()) problems = p else save(text.toByteArray(), "Page enregistrée sur le routeur ✓")
                }
            }
        } else {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                val f = PortalCopy.safe(st.local, rel)
                val bmp = remember(f, rev) { runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() }
                Panel(Modifier.fillMaxWidth()) {
                    if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 320.dp))
                    else Text("Fichier non modifiable ici (${Fmt.bytes(f.length())}).", color = Brand.Muted)
                }
            }
        }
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
    val full = rememberFull()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    val st = repo.portal.collectAsState().value?.getOrNull()
    val settings = remember { Services.settings.load() }
    val cur = settings?.currency?.ifBlank { null } ?: "F"
    var name by remember { mutableStateOf(settings?.hotspotName?.ifBlank { null } ?: "Wi-Fi Zone") }
    var message by remember { mutableStateOf("Entrez le code de votre ticket pour vous connecter.") }
    var theme by remember { mutableStateOf(PortalDesign.Theme.INDIGO) }
    var phone by remember { mutableStateOf("") }
    var codeOnly by remember { mutableStateOf(true) }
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
        BackHeader("Portail tout prêt", { nav.overlay = null }, "Votre page de connexion, sans écrire de code")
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
                    runCatching { repo.save("login.html", html.toByteArray()) }
                        .onSuccess { Toast.makeText(activity, "Portail installé sur le routeur ✓", Toast.LENGTH_LONG).show(); nav.overlay = null }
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
    val full = rememberFull()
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
        BackHeader("Nouveau profil", { nav.overlay = null }, "Un type de ticket : prix, durée, débit")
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
                        .onSuccess { Toast.makeText(activity, "Profil « ${p.cleanName} » créé ✓", Toast.LENGTH_SHORT).show(); nav.overlay = null }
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
