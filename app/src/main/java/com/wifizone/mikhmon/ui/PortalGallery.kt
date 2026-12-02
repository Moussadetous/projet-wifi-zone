package com.wifizone.mikhmon.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.wifizone.mikhmon.Services
import com.wifizone.mikhmon.advanced.AdvancedRepo
import com.wifizone.mikhmon.advanced.PortalDesign
import com.wifizone.mikhmon.advanced.portals.PortalCatalog
import com.wifizone.mikhmon.advanced.portals.PortalMode
import com.wifizone.mikhmon.advanced.portals.Spec
import com.wifizone.mikhmon.advanced.portals.Tier
import com.wifizone.mikhmon.tickets.gfx.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Couleurs des paliers (bandeaux de la galerie). */
private fun tierBrush(t: Tier) = when (t) {
    Tier.ESSENTIEL -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF2563EB)))
    Tier.PRO -> Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF0D9488)))
    Tier.PREMIUM -> Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFDB2777)))
    Tier.BUSINESS -> Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF475569)))
    Tier.SIGNATURE -> Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFF7C2D12)))
}

/** Vignette d'un modèle (image fournie avec l'application). */
@Composable
fun PortalThumb(id: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.assets.open("portails/$id.webp").use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFE2E8F0))) {
        img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter) }
    }
}

/** Ce qui sera placé dans les modèles (lu sur le routeur), relu quand on revient sur l'écran. */
@Composable
private fun rememberPrepared(): AdvancedRepo.Prepared? {
    val rev by Services.advanced.revision.collectAsState()
    val infoRev by infoRevision.collectAsState()
    val p by produceState<AdvancedRepo.Prepared?>(null, rev, infoRev) { value = runCatching { Services.advanced.prepare() }.getOrNull() }
    return p
}

/** Change quand « Mes informations » est enregistré. */
val infoRevision = kotlinx.coroutines.flow.MutableStateFlow(0)

@Composable
private fun PreparedSummary(p: AdvancedRepo.Prepared?, onEdit: () -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.SPARKLE, Brand.Indigo, 40.dp, Brand.Hero)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Placé automatiquement", fontWeight = FontWeight.Bold)
                Text("Dans chaque modèle, avec vos vraies informations", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (p == null) Loading() else {
            val d = p.data
            InfoLine("Nom du Wi-Fi", d.network)
            InfoLine("Connexion", d.mode.label)
            InfoLine("Tarifs", if (d.plans.isEmpty()) "aucun (masqués ou sans prix)" else d.plans.joinToString(" · ") { "${it.fr} ${it.price}" })
            InfoLine("Téléphone", d.phone.ifBlank { "—" })
            if (d.info.isNotEmpty()) InfoLine("Infos", d.info.joinToString(" · "))
        }
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.OutlinedButton(onEdit, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Modifier mes informations") }
    }
}

@Composable
private fun InfoLine(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(96.dp))
        Text(v, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 2)
    }
}

/** Bouton d'achat d'un palier (ou « Débloqué ✓ », ou « Bientôt disponible » si la boutique n'a pas encore son prix). */
@Composable
private fun TierBuy(t: Tier, p: Purchase, full: Boolean, guard: Guard, compact: Boolean = false) {
    val acc by Services.account.account.collectAsState()
    val owned = acc?.items?.contains(t.item) == true
    val price = acc?.itemPrices?.get(t.item)
    when {
        owned -> Pill("Débloqué ✓", Brand.Green, filled = true)
        price == null -> Text("Bientôt disponible", color = Brand.Muted, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        !full -> BigButton("Débloquer le palier — ${Fmt.money(price, "F")}", brush = tierBrush(t), icon = Icons.LOCK) { guard.locked = true }
        else -> BuyArea(p, acc, t.item, "Modèles de portail — palier ${t.n} « ${t.label} »", "Débloquer le palier — ${Fmt.money(price, "F")}",
            brush = tierBrush(t), icon = Icons.CROWN)
    }
}

// ====================================================================== galerie
@Composable
fun PortalGalleryScreen(activity: Activity, nav: Nav) {
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    val p = remember { Purchase(activity, scope) }
    val prepared = rememberPrepared()
    val acc by Services.account.account.collectAsState()
    val installed = remember { Services.advanced.infos.installed() }

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("Modèles de portail", { nav.back() }, "50 modèles pros, en 5 paliers")
        LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) { PreparedSummary(prepared) { nav.open(Overlay.PortalInfo) } }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).clickable { nav.open(Overlay.PortalReady) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    PortalThumb("classique", Modifier.width(64.dp).aspectRatio(0.62f))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("Classique", fontWeight = FontWeight.Bold); Spacer(Modifier.width(8.dp)); Pill("Offert", Brand.Green) }
                        Text("Le modèle simple, inclus avec l'accès à vie : nom, couleurs, prix.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", color = Brand.Muted, fontSize = 22.sp)
                }
            }
            Tier.values().forEach { t ->
                val owned = acc?.items?.contains(t.item) == true
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(22.dp)).background(Color.White)) {
                        Column(Modifier.fillMaxWidth().background(tierBrush(t)).padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Palier ${t.n}", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(Modifier.weight(1f))
                                val price = acc?.itemPrices?.get(t.item)
                                Text(if (owned) "Débloqué ✓" else price?.let { Fmt.money(it, "F") } ?: Fmt.money(t.price, "F"),
                                    color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            }
                            Text(t.label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text(t.pitch, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodySmall)
                        }
                        Column(Modifier.padding(14.dp)) {
                            t.perks.forEach { Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                VIcon(Icons.CHECK, Brand.Green, size = 14.dp); Spacer(Modifier.width(8.dp)); Text(it, style = MaterialTheme.typography.bodySmall)
                            } }
                            if (!owned) { Spacer(Modifier.height(10.dp)); TierBuy(t, p, full, guard) }
                        }
                    }
                }
                items(PortalCatalog.byTier(t), key = { it.id }) { s ->
                    Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).clickable { nav.open(Overlay.PortalTemplate(s.id)) }.padding(8.dp)) {
                        Box {
                            PortalThumb(s.id, Modifier.fillMaxWidth().aspectRatio(0.6f))
                            if (!owned) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp).clip(CircleShape).background(Color(0xCC0F172A)),
                                contentAlignment = Alignment.Center) { VIcon(Icons.LOCK, Color.White, size = 14.dp) }
                            if (installed?.first == s.id) Text("Installé", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(50)).background(Brand.Green).padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(s.name, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp))
                        Text(s.pitch, color = Brand.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 2, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
        }
    }
    PurchaseDialogs(p)
    LockedDialog(activity, guard)
}

// ====================================================================== un modèle
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalWebPreview(html: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    AndroidView(
        factory = { c ->
            WebView(c).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                }
            }
        },
        update = { w ->
            // Aperçu : aucun envoi du formulaire, aucun lien suivi.
            // Aperçu en français (le bouton EN reste là pour essayer l'anglais).
            val page = html.replace("</body>", "<script>document.addEventListener('submit',function(e){e.preventDefault()},true);" +
                "try{localStorage.removeItem('wz.lang')}catch(e){}if(window.lang)lang('fr')</script></body>")
            if (w.tag != page) { w.tag = page; w.loadDataWithBaseURL("file://${ctx.cacheDir.absolutePath}/", page, "text/html", "utf-8", null) }
        },
        modifier = modifier,
    )
}

private val PAGE_LABELS = mapOf("login.html" to "Connexion", "alogin.html" to "Connecté", "status.html" to "État", "logout.html" to "Déconnexion", "error.html" to "Erreur")

@Composable
fun PortalTemplateScreen(activity: Activity, nav: Nav, id: String) {
    val spec = PortalCatalog.find(id)
    if (spec == null) { LaunchedEffect(Unit) { nav.back() }; return }
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    val p = remember { Purchase(activity, scope) }
    val acc by Services.account.account.collectAsState()
    val prepared = rememberPrepared()
    val owned = acc?.items?.contains(spec.tier.item) == true
    val pages = spec.tier.pages.filter { it.endsWith(".html") }
    var page by remember { mutableStateOf(0) }
    var showError by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val dial = remember { dialPrefix(activity).removePrefix("+") }
    val data = prepared?.data ?: PortalCatalog.sample()
    val files = remember(data, spec) { PortalCatalog.render(spec, data, dial) }
    val file = pages.getOrElse(page) { "login.html" }
    val html = PortalDesign.preview(files[file].orEmpty(), PortalCatalog.previewVars(data.network, file, showError && file == "login.html"))

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader(spec.name, { nav.back() }, "Palier ${spec.tier.n} · ${spec.tier.label} — ${spec.pitch}")
        if (pages.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pages.forEachIndexed { i, f -> SelectChip(PAGE_LABELS[f] ?: f, page == i) { page = i } }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(26.dp)).border(3.dp, Color(0xFF0F172A), RoundedCornerShape(26.dp))) {
            PortalWebPreview(html, Modifier.fillMaxSize())
        }
        Column(Modifier.padding(16.dp, 10.dp, 16.dp, 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${data.mode.label} · ${data.plans.size} tarif(s) · ${data.network}", color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f), maxLines = 1)
                Text("Modifier", color = Brand.Indigo, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { nav.open(Overlay.PortalInfo) }.padding(6.dp))
            }
            if (file == "login.html") Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(showError, { showError = it }); Spacer(Modifier.width(8.dp)); Text("Voir avec un message d'erreur", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            when {
                owned -> BigButton("Installer sur le routeur (${spec.tier.pages.size} fichier${if (spec.tier.pages.size > 1) "s" else ""})",
                    brush = tierBrush(spec.tier), loading = installing, icon = Icons.DOWNLOAD) { if (!full) guard.locked = true else confirm = true }
                else -> TierBuy(spec.tier, p, full, guard)
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Installer « ${spec.name} » ?") },
        text = {
            Text("Ces pages du portail seront remplacées : ${spec.tier.pages.joinToString(", ")}.\n\nLes anciennes restent sur ce téléphone " +
                "(« Versions » de chaque page, et « Revenir au premier constat » dans la zone danger).")
        },
        confirmButton = {
            TextButton({
                confirm = false; installing = true
                scope.launch {
                    runCatching { Services.advanced.install(spec, data, dial) }
                        .onSuccess { Toast.makeText(activity, "« ${spec.name} » installé sur le routeur ✓", Toast.LENGTH_LONG).show() }
                        .onFailure { msg = it.message ?: "Installation impossible" }
                    installing = false
                }
            }) { Text("Installer") }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } },
    )
    msg?.let { AlertDialog(onDismissRequest = { msg = null }, title = { Text("Routeur") }, text = { Text(it) }, confirmButton = { TextButton({ msg = null }) { Text("OK") } }) }
    PurchaseDialogs(p)
    LockedDialog(activity, guard)
}

// ====================================================================== mes informations
@Composable
fun PortalInfoScreen(activity: Activity, nav: Nav) {
    val store = Services.advanced.infos
    val start = remember { store.load() }
    val prepared = rememberPrepared()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(start.network) }
    var message by remember { mutableStateOf(start.message) }
    var phone by remember { mutableStateOf(start.phone) }
    var info by remember { mutableStateOf(start.info.joinToString("\n")) }
    var mode by remember { mutableStateOf(start.mode) }
    var showPlans by remember { mutableStateOf(start.showPlans) }
    var hidden by remember { mutableStateOf(start.hidden) }
    var updating by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val installed = remember { store.installed()?.let { PortalCatalog.find(it.first) } }

    fun current() = com.wifizone.mikhmon.advanced.PortalInfoStore.Info(name.ifBlank { start.network }, message, phone,
        info.lines().map { it.trim() }.filter { it.isNotEmpty() }, mode, showPlans, hidden)

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("Mes informations", { store.save(current()); infoRevision.value++; nav.back() }, "Placées automatiquement dans tous les modèles")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nom de votre Wi-Fi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(message, { message = it.take(140) }, label = { Text("Message d'accueil") },
                    placeholder = { Text("Vide : le message du modèle") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(phone, { phone = it.take(22) }, label = { Text("Téléphone / WhatsApp pour acheter") }, singleLine = true,
                    placeholder = { Text("Ex. +226 70 00 00 00") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(info, { info = it.take(400) }, label = { Text("Autres informations (une par ligne)") }, minLines = 3,
                    placeholder = { Text("Ex. Tickets en vente à la boutique Awa, marché central\nOuvert de 7 h à 22 h") }, modifier = Modifier.fillMaxWidth())
                Text("Elles s'affichent dans un encadré « Bon à savoir », à la bonne place dans chaque modèle.", color = Brand.Muted,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
            SectionTitle("Mode de connexion")
            Panel(Modifier.fillMaxWidth()) {
                val det = prepared?.detection
                if (det != null) {
                    Text("Compris tout seul : ${det.mode.label}", fontWeight = FontWeight.Bold)
                    Text(det.reason, color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("Automatique", mode == null) { mode = null }
                    PortalMode.values().forEach { m -> SelectChip(m.label, mode == m) { mode = m } }
                }
                Text((mode ?: det?.mode)?.hint.orEmpty(), color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
            SectionTitle("Tarifs affichés")
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Afficher les tarifs", fontWeight = FontWeight.SemiBold)
                        Text("Lus dans vos profils : durée, prix, débit.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(showPlans, { showPlans = it })
                }
                val priced = prepared?.profiles.orEmpty().filter { (it.price?.toLongOrNull() ?: 0L) > 0L && it.name != "default" }
                if (showPlans) priced.forEach { pr ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(pr.name, fontWeight = FontWeight.SemiBold)
                            Text("${pr.validity?.let { Fmt.ros(it) } ?: "—"} · ${pr.price} ${Services.settings.load()?.currency ?: "F"}", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(pr.name !in hidden, { on -> hidden = if (on) hidden - pr.name else hidden + pr.name })
                    }
                }
                if (showPlans && prepared != null && priced.isEmpty()) Text("Aucun profil avec un prix : créez-en dans « Profils de tickets ».", color = Brand.Muted,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.padding(16.dp)) {
            if (installed != null) {
                BigButton("Enregistrer et mettre à jour « ${installed.name} »", loading = updating, icon = Icons.DOWNLOAD) {
                    store.save(current()); infoRevision.value++
                    updating = true
                    scope.launch {
                        runCatching { val pr = Services.advanced.prepare(); Services.advanced.install(installed, pr.data, dialPrefix(activity).removePrefix("+")) }
                            .onSuccess { Toast.makeText(activity, "Portail mis à jour sur le routeur ✓", Toast.LENGTH_LONG).show(); nav.back() }
                            .onFailure { msg = it.message ?: "Mise à jour impossible" }
                        updating = false
                    }
                }
                TextButton({ store.save(current()); infoRevision.value++; nav.back() }, Modifier.align(Alignment.CenterHorizontally)) { Text("Enregistrer seulement") }
            } else BigButton("Enregistrer", icon = Icons.CHECK) {
                store.save(current()); infoRevision.value++
                Toast.makeText(activity, "Informations enregistrées ✓", Toast.LENGTH_SHORT).show(); nav.back()
            }
        }
    }
    msg?.let { AlertDialog(onDismissRequest = { msg = null }, title = { Text("Routeur") }, text = { Text(it) }, confirmButton = { TextButton({ msg = null }) { Text("OK") } }) }
}
