package com.wifizone.mikhmon.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.http.SslError
import android.provider.Settings
import android.webkit.HttpAuthHandler
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.wifizone.mikhmon.RouterOsException
import com.wifizone.mikhmon.Services
import com.wifizone.mikhmon.antennas.AntennaBrand
import com.wifizone.mikhmon.antennas.AntennaCatalog
import com.wifizone.mikhmon.antennas.AntennaJs
import com.wifizone.mikhmon.antennas.AntennaMode
import com.wifizone.mikhmon.antennas.AntennaWifi
import com.wifizone.mikhmon.antennas.HttpProbe
import com.wifizone.mikhmon.antennas.MikrotikRadio
import com.wifizone.mikhmon.tickets.gfx.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Réglage d'une antenne, d'un écran à l'autre (recherche, connexion, réglages, assistant dans l'antenne). */
class AntennaFlow {
    enum class Step { SCAN, FOUND, CONFIG, DONE }

    var step by mutableStateOf(Step.SCAN)
    var seen by mutableStateOf<List<AntennaWifi.Seen>?>(null)
    var target by mutableStateOf<AntennaWifi.Seen?>(null)
    var brand by mutableStateOf<AntennaBrand?>(null)
    var link by mutableStateOf<AntennaWifi.Link?>(null)
    var found by mutableStateOf<AntennaWifi.Found?>(null)
    var busy by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var ssid by mutableStateOf("")
    var key by mutableStateOf("")
    var mode by mutableStateOf(AntennaMode.AP)
    var identity by mutableStateOf("")
    /** Identifiants de l'étiquette (si ceux d'usine ne marchent pas). */
    var user by mutableStateOf("")
    var pass by mutableStateOf("")
    var done by mutableStateOf<List<String>>(emptyList())

    fun reset() { step = Step.SCAN; target = null; found = null; link = null; busy = null; error = null; done = emptyList() }
}

object Antennas {
    val flow = AntennaFlow()

    /** Fin du réglage : le téléphone quitte l'antenne. */
    fun finish(ctx: android.content.Context) {
        AntennaWifi.release(ctx)
        flow.reset()
    }

    /** Cherche l'interface de l'antenne sur [l] et prépare les réglages. */
    suspend fun probe(l: AntennaWifi.Link, extraIp: String? = null) {
        val f = flow
        f.link = l
        val found = runCatching { AntennaWifi.probe(l, f.brand, extraIp) }.getOrNull()
        f.found = found
        if (found != null) {
            f.brand = found.brand
            if (f.ssid.isBlank()) f.ssid = Services.advanced.infos.load().network
            if (f.mode !in found.brand.modes.keys) f.mode = found.brand.modes.keys.firstOrNull() ?: AntennaMode.AP
        }
        f.step = AntennaFlow.Step.FOUND
    }

    /** Se connecte au Wi-Fi d'une antenne puis cherche son interface. */
    suspend fun connect(ctx: android.content.Context, seen: AntennaWifi.Seen, key: String, brand: AntennaBrand?) {
        flow.target = seen; flow.brand = brand ?: seen.brand
        probe(AntennaWifi.connect(ctx, seen.ssid, key.ifBlank { null }))
    }

    /** Antenne MikroTik : réglage direct par l'API (identifiants d'usine, puis ceux de l'étiquette). */
    suspend fun applyMikrotik(): List<String> = withContext(Dispatchers.IO) {
        val f = flow
        val l = f.link ?: throw IllegalStateException("Pas de connexion à l'antenne.")
        val fd = f.found ?: throw IllegalStateException("Antenne non trouvée.")
        val creds = (if (f.pass.isNotEmpty()) listOf(f.user.ifBlank { "admin" } to f.pass) else emptyList()) + listOf("admin" to "")
        var last: Exception? = null
        for ((u, p) in creds) {
            try {
                return@withContext AntennaWifi.routerOs(l, fd.ip, u, p).use { r ->
                    val radio = MikrotikRadio.radios(r).firstOrNull() ?: throw IllegalStateException("Aucune interface Wi-Fi sur cette antenne.")
                    try { MikrotikRadio.apply(r, radio, f.mode, f.ssid, f.key, f.identity) }
                    catch (e: MikrotikRadio.LinkDropped) { listOf("réglages envoyés : l'antenne a redémarré son Wi-Fi") }
                }
            } catch (e: RouterOsException) { if (e.kind != RouterOsException.Kind.BAD_LOGIN) throw e; last = e }
        }
        throw IllegalStateException("Mot de passe refusé par l'antenne : entrez celui de l'étiquette. (${last?.message})")
    }
}

private val ORANGE = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEA580C)))

@Composable
private fun BrandBadge(b: AntennaBrand?, size: Int = 40) {
    val letters = (b?.name ?: "Wi").take(2).uppercase()
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.3f).dp)).background(if (b == null) Brush.linearGradient(listOf(Color(0xFF94A3B8), Color(0xFF64748B))) else ORANGE),
        contentAlignment = Alignment.Center) {
        if (b == null) VIcon(Icons.WIFI, Color.White, size = (size * 0.5f).dp)
        else Text(letters, color = Color.White, fontWeight = FontWeight.Black, fontSize = (size * 0.36f).sp)
    }
}

@Composable
private fun Bars(level: Int) {
    val n = when { level >= -55 -> 4; level >= -67 -> 3; level >= -78 -> 2; else -> 1 }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        (1..4).forEach { i -> Box(Modifier.width(4.dp).height((4 + i * 3).dp).clip(RoundedCornerShape(1.dp)).background(if (i <= n) Brand.Green else Brand.Line)) }
    }
}

// ====================================================================== écran principal
@Composable
fun AntennaScreen(activity: Activity, nav: Nav) {
    val f = Antennas.flow
    val full = rememberFullAccess()
    val guard = remember { Guard() }
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf<AntennaWifi.Seen?>(null) }
    var askKey by remember { mutableStateOf("") }
    var askBrand by remember { mutableStateOf<AntennaBrand?>(null) }
    var brandInfo by remember { mutableStateOf<AntennaBrand?>(null) }
    var manualIp by remember { mutableStateOf("") }
    var showOthers by remember { mutableStateOf(false) }
    var permTick by remember { mutableStateOf(0) }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permTick++ }

    fun act(block: () -> Unit) { if (full) block() else guard.locked = true }

    fun scan() {
        f.busy = "Recherche des Wi-Fi alentour…"; f.error = null
        scope.launch {
            runCatching { AntennaWifi.scan(activity) }.onSuccess { f.seen = it }.onFailure { f.error = it.message }
            f.busy = null
        }
    }

    fun probe(link: AntennaWifi.Link, extra: String? = null) {
        f.busy = "Recherche de l'interface de l'antenne…"; f.error = null
        scope.launch { runCatching { Antennas.probe(link, extra) }.onFailure { f.error = it.message }; f.busy = null }
    }

    fun connect(seen: AntennaWifi.Seen, key: String, brand: AntennaBrand?) {
        f.error = null
        f.busy = "Connexion à « ${seen.ssid} »… acceptez la demande d'Android"
        scope.launch { runCatching { Antennas.connect(activity, seen, key, brand) }.onFailure { f.error = it.message }; f.busy = null }
    }

    // Retour des autorisations ou des réglages Android : on relit l'état.
    var tick by remember { mutableStateOf(0) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // Tests : recherche lancée tout de suite.
    androidx.compose.runtime.LaunchedEffect(Unit) { if (AntennaWifi.testScan != null && f.seen == null && f.step == AntennaFlow.Step.SCAN) scan() }

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("Configuration d'antenne", { Antennas.finish(activity); nav.back() }, "Ubiquiti, Comfast, Wavlink, MikroTik, Tenda, TP-Link…")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            f.busy?.let { Panel(Modifier.fillMaxWidth().padding(bottom = 12.dp)) { Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = Brand.Indigo)
                Spacer(Modifier.width(12.dp)); Text(it, fontWeight = FontWeight.SemiBold)
            } } }
            f.error?.let { ErrorNote(it, Modifier.padding(bottom = 12.dp)) }
            when (f.step) {
                AntennaFlow.Step.SCAN -> {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(ORANGE).padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VIcon(Icons.SIGNAL, Color.White, size = 26.dp); Spacer(Modifier.width(10.dp))
                            Text("Réglez votre antenne en 1 minute", color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        listOf("Allumez l'antenne (réglages d'usine, ou après un reset).",
                            "L'application trouve son Wi-Fi et s'y connecte : le téléphone quitte un instant le Wi-Fi du MikroTik.",
                            "Elle entre avec les identifiants d'usine, puis règle le nom, le mot de passe et le mode (point d'accès, point à point, répéteur…).")
                            .forEachIndexed { i, s -> Row(Modifier.padding(top = 6.dp)) {
                                Text("${i + 1}", color = Color(0xFFEA580C), fontWeight = FontWeight.Black, fontSize = 12.sp,
                                    modifier = Modifier.size(20.dp).clip(CircleShape).background(Color.White).padding(top = 2.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                Spacer(Modifier.width(8.dp)); Text(s, color = Color.White, style = MaterialTheme.typography.bodySmall)
                            } }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (permTick + tick >= 0 && !AntennaWifi.hasPermissions(activity)) {
                        Panel(Modifier.fillMaxWidth()) {
                            Text("Android demande votre accord pour voir les Wi-Fi alentour (autorisation « Position » ou « Appareils à proximité »). L'application ne garde aucune position.",
                                color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(10.dp))
                            BigButton("Autoriser la recherche Wi-Fi", icon = Icons.WIFI) { perms.launch(AntennaWifi.permissions()) }
                        }
                    } else if (!AntennaWifi.locationOn(activity)) {
                        Panel(Modifier.fillMaxWidth()) {
                            Text("Activez la localisation du téléphone : Android ne montre pas les Wi-Fi alentour sans elle.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(10.dp))
                            BigButton("Activer la localisation", icon = Icons.GLOBE) { activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                        }
                    } else BigButton("Rechercher les antennes", brush = ORANGE, loading = f.busy != null, icon = Icons.SIGNAL) { scan() }
                    val list = f.seen
                    if (list != null) {
                        val ants = list.filter { it.brand != null }
                        val others = list.filter { it.brand == null }
                        SectionTitle(if (ants.isEmpty()) "Aucune antenne reconnue" else "Antennes trouvées (${ants.size})")
                        if (ants.isEmpty()) Text("Vérifiez que l'antenne est allumée et proche, ou choisissez son Wi-Fi ci-dessous.", color = Brand.Muted,
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                        ants.forEach { s -> SeenRow(s) { act { asking = s; askKey = ""; askBrand = s.brand } } }
                        if (others.isNotEmpty()) {
                            SectionTitle("Autres Wi-Fi (${others.size})", action = if (showOthers) "Masquer" else "Afficher", onAction = { showOthers = !showOthers })
                            if (showOthers) others.forEach { s -> SeenRow(s) { act { asking = s; askKey = ""; askBrand = null } } }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton({ act { AntennaWifi.current(activity)?.let { l -> f.link = l; probe(l) } ?: run { f.error = "Le téléphone n'est connecté à aucun Wi-Fi." } } },
                        Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Déjà connecté au Wi-Fi de l'antenne") }
                    SectionTitle("Marques prises en charge")
                    AntennaCatalog.brands.forEach { b ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { brandInfo = b }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            BrandBadge(b, 36); Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b.name, fontWeight = FontWeight.SemiBold)
                                Text("${b.ips.first()} · ${b.logins.first().let { (u, p) -> if (u.isEmpty()) "mot de passe $p" else "$u / ${p.ifEmpty { "(vide)" }}" }}" +
                                    if (b.direct) " · réglage direct" else "", color = Brand.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            Text("›", color = Brand.Muted, fontSize = 20.sp)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                AntennaFlow.Step.FOUND -> FoundStep(activity, f, manualIp, { manualIp = it }, { f.link?.let { l -> probe(l, manualIp) } })
                AntennaFlow.Step.CONFIG -> ConfigStep(activity, nav, f, full, guard)
                AntennaFlow.Step.DONE -> {
                    Panel(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.CHECK, Brand.Green, 44.dp); Spacer(Modifier.width(12.dp))
                            Text("Antenne réglée", fontWeight = FontWeight.Black, fontSize = 20.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        f.done.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                        Spacer(Modifier.height(10.dp))
                        Text("Le téléphone va revenir sur le Wi-Fi du MikroTik.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(12.dp))
                    BigButton("Terminer", icon = Icons.CHECK) { Antennas.finish(activity); nav.back() }
                }
            }
        }
    }

    asking?.let { s ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("Se connecter à « ${s.ssid} »") },
            text = {
                Column {
                    Text(if (askBrand != null) "Antenne ${askBrand!!.name} reconnue." else "Quelle est la marque de l'antenne ?", color = Brand.Muted)
                    if (askBrand == null) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AntennaCatalog.brands.forEach { b -> SelectChip(b.name.substringBefore(" ("), false) { askBrand = b } }
                    }
                    if (s.secured) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(askKey, { askKey = it }, label = { Text("Mot de passe du Wi-Fi (étiquette)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Le téléphone quitte un instant le Wi-Fi du MikroTik ; il y revient à la fin.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton({ asking = null; connect(s, askKey, askBrand) }) { Text("Se connecter") } },
            dismissButton = { TextButton({ asking = null }) { Text("Annuler") } },
        )
    }
    brandInfo?.let { b -> BrandDialog(b) { brandInfo = null } }
    LockedDialog(activity, guard)
}

@Composable
private fun SeenRow(s: AntennaWifi.Seen, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BrandBadge(s.brand)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.ssid, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(listOfNotNull(s.brand?.name, if (s.freq > 4000) "5 GHz" else "2,4 GHz", if (s.secured) "protégé" else "ouvert").joinToString(" · "),
                color = Brand.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        if (s.secured) { VIcon(Icons.LOCK, Brand.Muted, size = 14.dp); Spacer(Modifier.width(8.dp)) }
        Bars(s.level)
    }
}

@Composable
private fun BrandDialog(b: AntennaBrand, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(b.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(b.models, color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text("Adresse : ${b.ips.joinToString(" ou ")}", fontWeight = FontWeight.SemiBold)
                Text("Identifiants d'usine : " + b.logins.joinToString(" ou ") { (u, p) -> if (u.isEmpty()) "mot de passe « $p »" else "$u / ${p.ifEmpty { "(vide)" }}" })
                Spacer(Modifier.height(8.dp))
                Text("Modes", fontWeight = FontWeight.Bold)
                b.modes.forEach { (m, l) -> Text("• ${m.label} : « $l »", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(8.dp))
                Text("Nom et mot de passe du Wi-Fi", fontWeight = FontWeight.Bold)
                b.wifiSteps.forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodySmall) }
                Text("Mode : ${b.modeSteps}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                b.notes.forEach { Text("• $it", color = Brand.Muted, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClose) { Text("OK") } },
    )
}

@Composable
private fun FoundStep(activity: Activity, f: AntennaFlow, manualIp: String, setIp: (String) -> Unit, retry: () -> Unit) {
    val fd = f.found
    val l = f.link
    if (fd != null) {
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandBadge(fd.brand, 48); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Antenne ${fd.brand.name} trouvée", fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text("${fd.ip}${fd.page?.title?.takeIf { it.isNotBlank() }?.let { " · « $it »" } ?: ""}", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(if (fd.api) "Réglage direct par l'application (API RouterOS)." else "L'application va ouvrir son interface, se connecter et remplir vos réglages.",
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        BigButton("Choisir les réglages", brush = ORANGE, icon = Icons.SLIDERS) { f.step = AntennaFlow.Step.CONFIG }
    } else {
        val b = f.brand ?: AntennaCatalog.OTHER
        val ip = b.ips.first()
        Panel(Modifier.fillMaxWidth()) {
            Text("L'interface de l'antenne ne répond pas", fontWeight = FontWeight.Black, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text("Le téléphone est sur « ${l?.ssid ?: "?"} »" + (l?.myIp?.let { " (adresse $it)" } ?: " mais n'a pas reçu d'adresse") + ".",
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            if (b.dhcp != true || l?.myIp == null) {
                Spacer(Modifier.height(10.dp))
                Text("Cette antenne ne donne pas d'adresse : réglez une IP fixe sur le téléphone.", fontWeight = FontWeight.SemiBold)
                listOf("Réglages Android › Wi-Fi › « ${l?.ssid ?: "Wi-Fi de l'antenne"} » › Modifier (crayon) › Options avancées",
                    "Paramètres IP : Statique", "Adresse IP : ${AntennaCatalog.staticIpFor(ip)}", "Passerelle : $ip", "Longueur du préfixe : 24",
                    "Enregistrez, revenez ici et touchez « Réessayer ».")
                    .forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp)) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton({ activity.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Ouvrir les réglages Wi-Fi") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(manualIp, setIp, label = { Text("Adresse de l'antenne (étiquette), ex. $ip") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(12.dp))
        BigButton("Réessayer", brush = ORANGE, icon = Icons.UNDO) {
            if (l?.manual == true || l == null) { AntennaWifi.current(activity)?.let { f.link = it } }
            retry()
        }
        TextButton({ Antennas.finish(activity) }, Modifier.fillMaxWidth()) { Text("Recommencer la recherche") }
    }
}

@Composable
private fun ConfigStep(activity: Activity, nav: Nav, f: AntennaFlow, full: Boolean, guard: Guard) {
    val fd = f.found ?: return
    val b = fd.brand
    val scope = rememberCoroutineScope()
    var applying by remember { mutableStateOf(false) }
    val keyOk = f.key.isEmpty() || f.key.length in 8..63
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandBadge(b, 36); Spacer(Modifier.width(10.dp))
            Text("${b.name} · ${fd.ip}", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        if (fd.api) {
            OutlinedTextField(f.identity, { f.identity = it.take(40) }, label = { Text("Nom de l'antenne (facultatif)") }, singleLine = true,
                placeholder = { Text("Ex. Antenne marché") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(f.ssid, { f.ssid = it.take(32) }, label = { Text(if (f.mode == AntennaMode.CLIENT || f.mode == AntennaMode.PTP_SLAVE) "Nom du Wi-Fi à capter" else "Nom du Wi-Fi") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(f.key, { f.key = it.take(63) }, label = { Text("Mot de passe du Wi-Fi (8 caractères min., vide = ouvert)") }, singleLine = true,
            isError = !keyOk, modifier = Modifier.fillMaxWidth())
    }
    SectionTitle("Ce que l'antenne doit faire")
    b.modes.forEach { (m, label) ->
        val on = f.mode == m
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Color(0xFFFFF7ED) else Color.White)
            .border(if (on) 2.dp else 1.dp, if (on) Color(0xFFEA580C) else Brand.Line, RoundedCornerShape(16.dp)).clickable { f.mode = m }.padding(12.dp)) {
            Text(m.label, fontWeight = FontWeight.Bold, color = if (on) Color(0xFFC2410C) else Brand.Ink)
            Text(m.explain, color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            Text("Dans l'antenne : « $label »", color = Brand.Indigo, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 2.dp))
        }
    }
    Spacer(Modifier.height(12.dp))
    if (fd.api) {
        Panel(Modifier.fillMaxWidth()) {
            Text("Identifiants de l'antenne", fontWeight = FontWeight.SemiBold)
            Text("Essayés d'abord : admin sans mot de passe. Sinon, celui de l'étiquette.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(f.pass, { f.pass = it }, label = { Text("Mot de passe (étiquette)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        Text("Si vous êtes connecté par le Wi-Fi de l'antenne, la connexion va se couper à l'enregistrement : c'est normal.",
            color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(8.dp))
        BigButton("Appliquer sur l'antenne", brush = ORANGE, enabled = f.ssid.isNotBlank() && keyOk, loading = applying, icon = Icons.CHECK) {
            if (!full) { guard.locked = true; return@BigButton }
            applying = true; f.error = null
            scope.launch {
                runCatching { Antennas.applyMikrotik() }.onSuccess { f.done = it; f.step = AntennaFlow.Step.DONE }.onFailure { f.error = it.message }
                applying = false
            }
        }
    } else {
        BigButton("Ouvrir l'antenne et remplir", brush = ORANGE, enabled = f.ssid.isNotBlank() && keyOk, icon = Icons.GLOBE) {
            if (!full) guard.locked = true else nav.open(Overlay.AntennaWeb)
        }
        Text("L'application se connecte avec les identifiants d'usine (${b.logins.joinToString(" ou ") { (u, p) -> if (u.isEmpty()) p else "$u / $p" }}), " +
            "remplit vos réglages, puis vous appuyez sur « Enregistrer » dans l'antenne.", color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp))
    }
    Spacer(Modifier.height(24.dp))
}

// ====================================================================== assistant dans l'interface de l'antenne
/** Navigateur de l'antenne gardé pour les tests. */
object AntennaWebHolder { @Volatile var web: WebView? = null }

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AntennaWebScreen(activity: Activity, nav: Nav) {
    val f = Antennas.flow
    val fd = f.found
    val l = f.link
    if (fd == null || l == null) { androidx.compose.runtime.LaunchedEffect(Unit) { nav.back() }; return }
    val b = fd.brand
    var status by remember { mutableStateOf("Ouverture de l'antenne…") }
    var needCreds by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf(true) }
    val creds = remember { b.logins + AntennaCatalog.OTHER.logins.filter { it !in b.logins } }
    val attempt = remember { intArrayOf(0) }
    val webRef = remember { arrayOfNulls<WebView>(1) }

    DisposableEffect(Unit) {
        AntennaWifi.bind(activity, l)
        onDispose { AntennaWifi.unbind(activity); AntennaWebHolder.web = null }
    }

    /** Une fois connecté, plus de connexion automatique (évite de toucher une page de réglages). */
    val loggedIn = remember { booleanArrayOf(false) }

    fun inspectAndLogin(w: WebView) {
        w.evaluateJavascript(AntennaJs.INSPECT) { r ->
            val o = runCatching { JSONObject(JSONObject("{\"v\":$r}").getString("v")) }.getOrNull() ?: return@evaluateJavascript
            val pw = o.optInt("pw")
            val login = pw == 1 && !o.optBoolean("wifi")
            when {
                !login && pw >= 2 && !o.optBoolean("wifi") -> { status = "L'antenne demande de créer un mot de passe (première connexion) : remplissez la page, puis continuez."; needCreds = false }
                !login -> { loggedIn[0] = attempt[0] > 0 || loggedIn[0] || pw == 0; status = "Connecté à l'antenne ✓ — ouvrez la page Wi-Fi puis touchez « Remplir mes réglages »"; needCreds = false }
                loggedIn[0] -> { status = "Page de connexion : entrez les identifiants si l'antenne les redemande." }
                f.pass.isNotEmpty() && attempt[0] == creds.size -> { attempt[0]++; status = "Connexion avec les identifiants de l'étiquette…"; w.evaluateJavascript(AntennaJs.login(f.user, f.pass), null) }
                attempt[0] < creds.size -> {
                    val (u, p) = creds[attempt[0]++]
                    status = "Connexion automatique (${if (u.isEmpty()) "mot de passe $p" else "$u / ${p.ifEmpty { "vide" }}"})…"
                    w.evaluateJavascript(AntennaJs.login(u, p), null)
                }
                else -> { status = "Identifiants d'usine refusés : entrez ceux de l'étiquette."; needCreds = true }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        BackHeader("${b.name} · ${fd.ip}", { nav.back() }, status)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) { view.postDelayed({ inspectAndLogin(view) }, 700) }
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = false
                        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String?, realm: String?) {
                            when {
                                attempt[0] < creds.size -> { val (u, p) = creds[attempt[0]++]; handler.proceed(u.ifEmpty { "admin" }, p) }
                                f.pass.isNotEmpty() && attempt[0] == creds.size -> { attempt[0]++; handler.proceed(f.user.ifEmpty { "admin" }, f.pass) }
                                else -> { handler.cancel(); needCreds = true; status = "Identifiants d'usine refusés : entrez ceux de l'étiquette." }
                            }
                        }
                        @SuppressLint("WebViewClientOnReceivedSslError")
                        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError?) {
                            // Antennes : certificat auto-signé, accepté seulement sur le réseau local.
                            val host = runCatching { android.net.Uri.parse(error?.url).host }.getOrNull().orEmpty()
                            if (HttpProbe.isPrivate(host)) handler.proceed() else handler.cancel()
                        }
                    }
                    webRef[0] = this
                    AntennaWebHolder.web = this
                    loadUrl(fd.url)
                }
            }, modifier = Modifier.fillMaxSize())
        }
        // Assistant
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color.White).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { open = !open }) {
                IconBadge(Icons.SPARKLE, Brand.Indigo, 30.dp, ORANGE); Spacer(Modifier.width(10.dp))
                Text("Assistant", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (open) "Réduire" else "Ouvrir", color = Brand.Indigo, style = MaterialTheme.typography.labelLarge)
            }
            if (open) Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                if (needCreds) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(f.user, { f.user = it }, label = { Text("Identifiant") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(f.pass, { f.pass = it }, label = { Text("Mot de passe") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    BigButton("Se connecter avec l'étiquette", icon = Icons.LOCK) {
                        needCreds = false; attempt[0] = creds.size
                        webRef[0]?.let { w -> w.evaluateJavascript(AntennaJs.login(f.user, f.pass), null) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("À régler : ${f.mode.label} → dans l'antenne « ${b.modes[f.mode] ?: f.mode.label} »", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                Text("Où : ${b.modeSteps}", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                b.wifiSteps.forEachIndexed { i, s -> Text("${i + 1}. $s", color = Brand.Muted, style = MaterialTheme.typography.bodySmall) }
                report?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Brand.Green, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("Remplir mes réglages", Modifier.weight(1f), brush = ORANGE, icon = Icons.SPARKLE) {
                    webRef[0]?.evaluateJavascript(AntennaJs.fill(f.ssid, f.key, f.mode, b)) { r ->
                        val o = runCatching { JSONObject(JSONObject("{\"v\":$r}").getString("v")) }.getOrNull()
                        report = if (o == null) "Rien à remplir sur cette page : ouvrez la page Wi-Fi de l'antenne."
                        else listOf(
                            if (o.optInt("ssid") > 0) "Nom du Wi-Fi ✓" else "nom du Wi-Fi : champ non trouvé ici",
                            if (f.key.isEmpty()) "Wi-Fi ouvert" else if (o.optInt("key") > 0) "Mot de passe ✓" else "mot de passe : champ non trouvé ici",
                            o.optString("mode").takeIf { it.isNotBlank() }?.let { "Mode « $it » ✓" } ?: "mode : à choisir dans la page",
                        ).joinToString(" · ") + "\nVérifiez, puis appuyez sur « Save / Apply » dans l'antenne."
                        open = true
                    }
                }
                OutlinedButton({
                    f.done = listOf("${b.name} : réglages faits dans son interface (${f.mode.label.lowercase()}, « ${f.ssid} »)")
                    f.step = AntennaFlow.Step.DONE; nav.back()
                }, Modifier.height(56.dp), shape = RoundedCornerShape(16.dp)) { Text("Terminé") }
            }
        }
    }
}
