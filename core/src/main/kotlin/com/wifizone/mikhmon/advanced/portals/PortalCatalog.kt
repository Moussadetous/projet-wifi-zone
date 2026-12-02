package com.wifizone.mikhmon.advanced.portals

/** Les 50 modèles, 10 par palier. */
object PortalCatalog {
    private const val SLATE = "#0f172a"

    private fun p(bg: String, bg0: String, a: String, b: String, hero: String = "#ffffff", heroMuted: String = "rgba(255,255,255,.78)",
                  surface: String? = null, text: String? = null, muted: String? = null, line: String? = null, field: String? = null, on: String = "#ffffff") =
        Palette(bg, bg0, a, b, on, surface, text, muted, line, field, hero, heroMuted)

    val all: List<Spec> = listOf(
        // ------------------------------------------------------------------ Palier 1 — Essentiel
        Spec("horizon", "Horizon", Tier.ESSENTIEL, "Clair et rassurant, pour tous les Wi-Fi.", Layout.CENTER, Surface.LIGHT, PlanStyle.LIST, "soft",
            p("linear-gradient(160deg,#dbeafe,#eef2ff 50%,#fae8ff)", "#e0e7ff", "#2563eb", "#7c3aed", SLATE, "#475569"), css = ".o{opacity:.32}"),
        Spec("minuit", "Minuit", Tier.ESSENTIEL, "Sombre et élégant, lisible de nuit.", Layout.CENTER, Surface.DARK, PlanStyle.LIST, "dots",
            p("radial-gradient(ellipse at 50% -10%,#1e3a8a,#020617 62%)", "#020617", "#22d3ee", "#3b82f6", surface = "#0b1224")),
        Spec("savane", "Savane", Tier.ESSENTIEL, "Chaleureux comme un soleil couchant.", Layout.BANNER, Surface.LIGHT, PlanStyle.PILLS, "rays",
            p("linear-gradient(170deg,#f59e0b,#ea580c 50%,#c2410c)", "#ea580c", "#ea580c", "#c2410c", surface = "#fffbf5")),
        Spec("lagune", "Lagune", Tier.ESSENTIEL, "Frais et apaisant, vagues en bas de page.", Layout.CENTER, Surface.LIGHT, PlanStyle.CARDS, "waves",
            p("linear-gradient(165deg,#5eead4,#14b8a6 45%,#0f766e)", "#0f766e", "#0d9488", "#0f766e")),
        Spec("corail", "Corail", Tier.ESSENTIEL, "Vif et souriant, en-tête coloré.", Layout.BANNER, Surface.LIGHT, PlanStyle.LIST, "soft",
            p("linear-gradient(160deg,#fb7185,#e11d48 55%,#9f1239)", "#be123c", "#f43f5e", "#be123c"), css = ".o{opacity:.25}"),
        Spec("ardoise", "Ardoise", Tier.ESSENTIEL, "Sobre et minimaliste, grandes lettres.", Layout.MINIMAL, Surface.NONE, PlanStyle.TABLE, "grid",
            p("#f8fafc", "#f8fafc", "#0f172a", "#334155", SLATE, "#64748b", text = SLATE, muted = "#64748b", line = "rgba(15,23,42,.16)")),
        Spec("lavande", "Lavande", Tier.ESSENTIEL, "Doux et moderne, tons violets.", Layout.CENTER, Surface.LIGHT, PlanStyle.PILLS, "soft",
            p("linear-gradient(160deg,#ede9fe,#ddd6fe 45%,#a78bfa)", "#c4b5fd", "#8b5cf6", "#6d28d9", "#2e1065", "rgba(46,16,101,.7)"), css = ".o{opacity:.38}"),
        Spec("soleil", "Soleil", Tier.ESSENTIEL, "Jaune vif, impossible à rater.", Layout.BANNER, Surface.LIGHT, PlanStyle.LIST, "stripes",
            p("#facc15", "#facc15", "#111827", "#374151", "#111827", "rgba(17,24,39,.72)"), titleFont = Font.CONDENSED, css = ".prow.hot{background:#fef9c3}"),
        Spec("foret", "Forêt", Tier.ESSENTIEL, "Vert profond et carte crème.", Layout.CENTER, Surface.LIGHT, PlanStyle.LIST, "topo",
            p("linear-gradient(170deg,#166534,#052e16)", "#052e16", "#16a34a", "#15803d", surface = "#fefce8", field = "#fffdf0", line = "rgba(20,83,45,.14)")),
        Spec("bordeaux", "Bordeaux", Tier.ESSENTIEL, "Chic et feutré, initiales dorées.", Layout.CENTER, Surface.LIGHT, PlanStyle.TABLE, "velvet",
            p("linear-gradient(160deg,#881337,#4c0519)", "#4c0519", "#c08a2b", "#8a5a12", surface = "#fffaf3", field = "#fffdf8"),
            titleFont = Font.SERIF, monogram = true, welcome = "Bienvenue, installez-vous", welcomeEn = "Welcome, make yourself at home"),

        // ------------------------------------------------------------------ Palier 2 — Pro
        Spec("kente", "Kente", Tier.PRO, "Le tissage kente en en-tête, cartes de tarifs.", Layout.CENTER, Surface.LIGHT, PlanStyle.CARDS, "kente",
            p("#fef3c7", "#fef3c7", "#15803d", "#166534", "#1f2937", "#4b5563"),
            css = ".L-center .card:before{content:\"\";position:absolute;left:0;right:0;top:0;height:12px;border-radius:var(--r) var(--r) 0 0;background:repeating-linear-gradient(90deg,#111827 0 8px,#f59e0b 8px 24px,#15803d 24px 32px,#b91c1c 32px 40px)}"),
        Spec("wax", "Wax", Tier.PRO, "Motif wax bleu et orange, tickets détachables.", Layout.CENTER, Surface.LIGHT, PlanStyle.STUBS, "wax",
            p("#1e3a8a", "#1e3a8a", "#f97316", "#ea580c")),
        Spec("bogolan", "Bogolan", Tier.PRO, "Esprit bogolan, format ticket.", Layout.TICKET, Surface.LIGHT, PlanStyle.LIST, "bogolan",
            p("#3f2a1d", "#3f2a1d", "#a0632b", "#6b3f1d", surface = "#fdf8f0", text = "#2b1d12", muted = "#7c6650", line = "rgba(43,29,18,.15)", field = "#fbf3e6"),
            titleFont = Font.SERIF, welcome = "Bienvenue chez nous", welcomeEn = "Welcome"),
        Spec("adire", "Adire", Tier.PRO, "Indigo adire, grand titre à gauche.", Layout.SPLIT, Surface.LIGHT, PlanStyle.CARDS, "adire",
            p("#1e1b4b", "#1e1b4b", "#6366f1", "#4338ca")),
        Spec("mosaique", "Mosaïque", Tier.PRO, "Carreaux colorés et feuille blanche.", Layout.BANNER, Surface.LIGHT, PlanStyle.PILLS, "mosaic",
            p("#f8fafc", "#f8fafc", "#6366f1", "#0ea5e9")),
        Spec("neon", "Néon", Tier.PRO, "Rétro-futuriste, soleil et grille néon.", Layout.CENTER, Surface.DARK, PlanStyle.STUBS, "synth",
            p("linear-gradient(180deg,#0b0420,#1e0b3b 55%,#3b0764)", "#12062a", "#ec4899", "#8b5cf6", surface = "#120a24", line = "rgba(236,72,153,.28)"),
            css = ".card{border:1px solid rgba(236,72,153,.4);box-shadow:0 0 0 1px rgba(139,92,246,.25),0 30px 90px -20px rgba(236,72,153,.55)}"),
        Spec("papier", "Papier", Tier.PRO, "Éditorial, comme un journal.", Layout.MINIMAL, Surface.NONE, PlanStyle.TABLE, "paper",
            p("#f5f1e8", "#f5f1e8", "#b91c1c", "#7f1d1d", "#1c1917", "#78716c", text = "#1c1917", muted = "#78716c", line = "rgba(28,25,23,.18)"),
            titleFont = Font.SERIF, welcome = "Le Wi-Fi du quartier", welcomeEn = "Your neighbourhood Wi-Fi"),
        Spec("degrade", "Dégradé", Tier.PRO, "Dégradé multicolore très tendance.", Layout.CENTER, Surface.LIGHT, PlanStyle.CARDS, "mesh",
            p("#eef2ff", "#c7d2fe", "#6366f1", "#ec4899", SLATE, "rgba(15,23,42,.65)")),
        Spec("embarquement", "Embarquement", Tier.PRO, "Comme une carte d'embarquement.", Layout.TICKET, Surface.LIGHT, PlanStyle.TABLE, "route",
            p("linear-gradient(160deg,#0f172a,#1e293b)", "#0f172a", "#f59e0b", "#d97706"), titleFont = Font.CONDENSED,
            welcome = "Bon voyage sur Internet", welcomeEn = "Have a nice trip online"),
        Spec("bulles", "Bulles", Tier.PRO, "Ludique et arrondi, bulles flottantes.", Layout.CENTER, Surface.LIGHT, PlanStyle.PILLS, "bubbles",
            p("linear-gradient(170deg,#a5f3fc,#818cf8)", "#818cf8", "#06b6d4", "#6366f1"), font = Font.ROUND, radius = 28),

        // ------------------------------------------------------------------ Palier 3 — Premium
        Spec("crepuscule", "Crépuscule", Tier.PREMIUM, "Coucher de soleil animé sur la savane.", Layout.SCENE, Surface.GLASS, PlanStyle.CARDS, "sunset",
            p("#1e1b4b", "#1e1b4b", "#f97316", "#db2777")),
        Spec("metropole", "Métropole", Tier.PREMIUM, "Ville de nuit, fenêtres qui s'allument.", Layout.SCENE, Surface.GLASS, PlanStyle.LIST, "city",
            p("#020617", "#020617", "#38bdf8", "#6366f1")),
        Spec("ocean", "Océan", Tier.PREMIUM, "Vagues en mouvement, verre dépoli.", Layout.SCENE, Surface.FROST, PlanStyle.CARDS, "ocean",
            p("#0369a1", "#0369a1", "#0284c7", "#0369a1", SLATE, "rgba(15,23,42,.7)")),
        Spec("aurore", "Aurore boréale", Tier.PREMIUM, "Lumières du nord qui ondulent.", Layout.SCENE, Surface.GLASS, PlanStyle.CARDS, "aurora",
            p("#020617", "#020617", "#10b981", "#06b6d4")),
        Spec("galaxie", "Galaxie", Tier.PREMIUM, "Étoiles scintillantes et nébuleuse.", Layout.SPLIT, Surface.GLASS, PlanStyle.CARDS, "galaxy",
            p("#05020f", "#05020f", "#a78bfa", "#ec4899")),
        Spec("sommets", "Sommets", Tier.PREMIUM, "Montagnes à l'aube, soleil levant.", Layout.SCENE, Surface.FROST, PlanStyle.LIST, "mountains",
            p("#fdba74", "#fdba74", "#e11d48", "#f59e0b", "#4c0519", "rgba(76,5,25,.7)")),
        Spec("liquide", "Verre liquide", Tier.PREMIUM, "Formes liquides qui bougent.", Layout.SCENE, Surface.FROST, PlanStyle.CARDS, "blobs",
            p("#f5f3ff", "#ede9fe", "#8b5cf6", "#06b6d4", "#1e1b4b", "rgba(30,27,75,.7)")),
        Spec("lumieres", "Lumières", Tier.PREMIUM, "Halos dorés, ambiance lounge.", Layout.SCENE, Surface.GLASS, PlanStyle.STUBS, "bokeh",
            p("radial-gradient(ellipse at 50% 30%,#3b1d0b,#0c0603)", "#120804", "#f59e0b", "#ea580c"),
            welcome = "Détendez-vous, on s'occupe du Wi-Fi", welcomeEn = "Relax, we take care of the Wi-Fi"),
        Spec("pluie", "Pluie néon", Tier.PREMIUM, "Pluie de néons, style cyber.", Layout.SCENE, Surface.GLASS, PlanStyle.STUBS, "rain",
            p("#05010f", "#05010f", "#f472b6", "#22d3ee"), titleFont = Font.MONO),
        Spec("jardin", "Jardin", Tier.PREMIUM, "Feuillages qui se balancent.", Layout.SCENE, Surface.FROST, PlanStyle.CARDS, "leaves",
            p("linear-gradient(160deg,#dcfce7,#bbf7d0 50%,#86efac)", "#bbf7d0", "#16a34a", "#15803d", "#14532d", "rgba(20,83,45,.7)")),

        // ------------------------------------------------------------------ Palier 4 — Business
        Spec("hotel", "Hôtel", Tier.BUSINESS, "Bleu nuit et or, pour hôtels et résidences.", Layout.TABS, Surface.LIGHT, PlanStyle.TABLE, "damask",
            p("linear-gradient(170deg,#0b1b3a,#071126)", "#071126", "#c9a24a", "#9b7a2f", surface = "#fffdf8", field = "#fffaf0"),
            titleFont = Font.SERIF, icon = Glyph.BED, monogram = true, welcome = "Bienvenue dans notre établissement", welcomeEn = "Welcome to our establishment"),
        Spec("cafe", "Café & Restaurant", Tier.BUSINESS, "Chaleureux, pour cafés, maquis et restaurants.", Layout.TABS, Surface.LIGHT, PlanStyle.LIST, "beans",
            p("linear-gradient(170deg,#4a2c1a,#24140b)", "#24140b", "#c2773a", "#8f4f1f", surface = "#fbf7f2", field = "#fffaf3", text = "#2b1a10", muted = "#7c6553"),
            titleFont = Font.SERIF, icon = Glyph.CUP, welcome = "Un bon moment, une bonne connexion", welcomeEn = "Good times, good connection"),
        Spec("campus", "Campus", Tier.BUSINESS, "Pour écoles, universités et centres de formation.", Layout.TABS, Surface.LIGHT, PlanStyle.CARDS, "notebook",
            p("linear-gradient(160deg,#1e3a8a,#172554)", "#172554", "#2563eb", "#1d4ed8"), icon = Glyph.CAP,
            welcome = "Le Wi-Fi des étudiants", welcomeEn = "The student Wi-Fi", css = ".tag{background:#facc15;color:#1e1b4b}"),
        Spec("communaute", "Communauté", Tier.BUSINESS, "Lumineux, pour lieux de culte et associations.", Layout.TABS, Surface.LIGHT, PlanStyle.LIST, "halo",
            p("linear-gradient(180deg,#99f6e4,#ccfbf1 45%,#f0fdfa)", "#ccfbf1", "#0d9488", "#0f766e", "#134e4a", "rgba(19,78,74,.7)"),
            icon = Glyph.HEART, welcome = "Connectés ensemble", welcomeEn = "Connected together"),
        Spec("boutique", "Boutique", Tier.BUSINESS, "Mode et commerce, noir et rose.", Layout.TABS, Surface.LIGHT, PlanStyle.STUBS, "fashion",
            p("#111111", "#111111", "#ec4899", "#be185d"), icon = Glyph.BAG, welcome = "Faites vos achats connectés", welcomeEn = "Shop while connected"),
        Spec("gaming", "Gaming & Cyber", Tier.BUSINESS, "Pour cybercafés et salles de jeux.", Layout.TABS, Surface.DARK, PlanStyle.STUBS, "neongrid",
            p("linear-gradient(180deg,#030712,#0b0420 60%,#14052e)", "#030712", "#22c55e", "#a855f7", surface = "#0a0f14", line = "rgba(34,197,94,.25)"),
            titleFont = Font.MONO, icon = Glyph.GAME, welcome = "Zéro lag, que du jeu", welcomeEn = "Zero lag, pure gaming",
            css = ".card{border:1px solid rgba(34,197,94,.35);box-shadow:0 0 50px -12px rgba(34,197,94,.45),0 30px 70px -20px rgba(0,0,0,.8)}"),
        Spec("evenement", "Événement", Tier.BUSINESS, "Festivals, mariages, concerts, confettis.", Layout.TABS, Surface.LIGHT, PlanStyle.CARDS, "confetti",
            p("linear-gradient(150deg,#7c3aed,#db2777 55%,#f97316)", "#db2777", "#db2777", "#7c3aed"), icon = Glyph.STAR,
            welcome = "Profitez de l'événement", welcomeEn = "Enjoy the event"),
        Spec("clinique", "Clinique & Santé", Tier.BUSINESS, "Calme et propre, pour cliniques et pharmacies.", Layout.TABS, Surface.LIGHT, PlanStyle.LIST, "medical",
            p("#f0fdfa", "#f0fdfa", "#0d9488", "#0f766e"), icon = Glyph.CROSS,
            welcome = "Restez connecté pendant votre visite", welcomeEn = "Stay connected during your visit"),
        Spec("transport", "Gare & Transport", Tier.BUSINESS, "Signalétique jaune et noir, gares et cars.", Layout.TABS, Surface.LIGHT, PlanStyle.TABLE, "hazard",
            p("#facc15", "#facc15", "#111111", "#262626", "#111111", "rgba(17,17,17,.7)"), titleFont = Font.CONDENSED, icon = Glyph.BUS,
            welcome = "Bon voyage, restez connecté", welcomeEn = "Have a nice trip, stay connected"),
        Spec("coworking", "Bureau & Coworking", Tier.BUSINESS, "Professionnel, pour bureaux et espaces de travail.", Layout.TABS, Surface.DARK, PlanStyle.TABLE, "blueprint",
            p("linear-gradient(160deg,#0f172a,#020617)", "#020617", "#3b82f6", "#6366f1", surface = "#0f172a"), icon = Glyph.CASE,
            welcome = "Travaillez sans coupure", welcomeEn = "Work without interruption"),

        // ------------------------------------------------------------------ Palier 5 — Signature
        Spec("elite", "Élite", Tier.SIGNATURE, "Marbre noir et feuille d'or, prestige absolu.", Layout.DASH, Surface.GLASS, PlanStyle.CARDS, "marble",
            p("#0b0b0b", "#0b0b0b", "#e6c35c", "#a87d22", surface = "rgba(18,18,18,.72)", line = "rgba(230,195,92,.28)", on = "#1a1306"),
            titleFont = Font.SERIF, icon = Glyph.CROWN, monogram = true, welcome = "L'excellence, connectée", welcomeEn = "Excellence, connected",
            css = ".logo{background:linear-gradient(135deg,#f6e3a1,#c9a24a 55%,#8a6418);color:#1a1306}.hero5 h1{background:linear-gradient(90deg,#f6e3a1,#c9a24a,#f6e3a1);-webkit-background-clip:text;background-clip:text;color:transparent}"),
        Spec("afrofutur", "Afro-futur", Tier.SIGNATURE, "Anneaux dorés, motifs et violet profond.", Layout.DASH, Surface.GLASS, PlanStyle.CARDS, "afro",
            p("radial-gradient(ellipse at 50% 20%,#3b0764,#1a0b2e 60%)", "#1a0b2e", "#f5b301", "#a855f7"), icon = Glyph.SUN,
            welcome = "Le futur est connecté", welcomeEn = "The future is connected"),
        Spec("hologramme", "Hologramme", Tier.SIGNATURE, "Reflets irisés qui tournent.", Layout.DASH, Surface.FROST, PlanStyle.CARDS, "holo",
            p("#f5f3ff", "#ede9fe", "#6366f1", "#ec4899", "#1e1b4b", "rgba(30,27,75,.72)"), icon = Glyph.GEM),
        Spec("cosmos", "Cosmos", Tier.SIGNATURE, "Planète, anneaux et étoiles en mouvement.", Layout.DASH, Surface.GLASS, PlanStyle.CARDS, "cosmos",
            p("radial-gradient(ellipse at 20% 80%,#1e1b4b,#020010 60%)", "#020010", "#a78bfa", "#38bdf8"), icon = Glyph.PLANET,
            welcome = "Connexion à la vitesse de la lumière", welcomeEn = "Connected at light speed"),
        Spec("tokyo", "Néon Tokyo", Tier.SIGNATURE, "Enseignes néon qui clignotent sous la pluie.", Layout.DASH, Surface.GLASS, PlanStyle.CARDS, "tokyo",
            p("#09021a", "#09021a", "#f472b6", "#22d3ee"), titleFont = Font.CONDENSED, icon = Glyph.BOLT),
        Spec("vague", "Vague", Tier.SIGNATURE, "Vague numérique en 3D, bleu profond.", Layout.DASH, Surface.GLASS, PlanStyle.CARDS, "wave3d",
            p("linear-gradient(180deg,#020617,#0c1a3a)", "#020617", "#22d3ee", "#3b82f6")),
        Spec("suisse", "Suisse", Tier.SIGNATURE, "Typographie suisse, blanc, noir et rouge.", Layout.DASH, Surface.LIGHT, PlanStyle.CARDS, "swiss",
            p("#ffffff", "#ffffff", "#e30613", "#b80510", "#111111", "#555555", line = "rgba(17,17,17,.14)"), radius = 8,
            css = ".ticker{background:#111}.card{box-shadow:0 0 0 2px #111}.logo{border-radius:4px;background:#111;box-shadow:none}.carousel .pc{box-shadow:0 0 0 2px #111}.hero5 h1{letter-spacing:-.05em}"),
        Spec("origami", "Origami", Tier.SIGNATURE, "Papier plié pastel, tout en douceur.", Layout.DASH, Surface.FROST, PlanStyle.CARDS, "origami",
            p("#fdf2f8", "#fdf2f8", "#8b5cf6", "#ec4899", "#312e81", "rgba(49,46,129,.72)"), font = Font.ROUND, icon = Glyph.STAR),
        Spec("safari", "Safari", Tier.SIGNATURE, "Savane au soleil couchant, girafe et acacia.", Layout.DASH, Surface.GLASS, PlanStyle.CARDS, "safari",
            p("#7c2d12", "#7c2d12", "#f59e0b", "#ea580c"), icon = Glyph.SUN, welcome = "Connexion sans frontières", welcomeEn = "Connection without borders"),
        Spec("prisme", "Prisme", Tier.SIGNATURE, "Lumière blanche et arc-en-ciel, très luxe.", Layout.DASH, Surface.FROST, PlanStyle.CARDS, "prism",
            p("linear-gradient(180deg,#ffffff,#eef2ff)", "#f8fafc", "#6366f1", "#ec4899", SLATE, "#475569"), icon = Glyph.GEM,
            css = ".ticker{background:rgba(15,23,42,.82)}"),
    )

    fun byTier(t: Tier) = all.filter { it.tier == t }
    fun find(id: String) = all.firstOrNull { it.id == id }

    /** Pages du modèle avec les données du gérant ([dial] : indicatif du pays pour WhatsApp, ex. « 226 »). */
    fun render(spec: Spec, data: PortalData, dial: String = ""): Map<String, String> = PortalRender(spec, data, dial).files()

    /** Variables d'exemple de RouterOS pour l'aperçu d'une page ([page] : login.html, status.html…). */
    fun previewVars(network: String, page: String = "login.html", error: Boolean = false): Map<String, String> =
        com.wifizone.mikhmon.advanced.PortalDesign.sampleVars(network) + mapOf(
            "session-time-left" to "5h12m40s", "uptime" to "47m20s", "bytes-out-nice" to "412.6 MiB", "bytes-in-nice" to "38.1 MiB",
            "link-redirect" to "#", "username" to (if (page == "login.html") "" else "K7M4Q2"),
        ) + (if (error) mapOf("error" to "code incorrect : vérifiez les lettres et les chiffres (O et 0, I et 1)") else emptyMap())

    /** Données d'exemple (aperçus de la galerie). */
    fun sample() = PortalData(
        network = "Wifi Zone", phone = "+226 70 00 00 00", info = listOf("Tickets en vente à la boutique, 7 j/7"),
        plans = listOf(
            Plan("1 heure", "1 hour", "200 F", "2 Mb/s"), Plan("1 jour", "1 day", "500 F", "5 Mb/s"),
            Plan("1 semaine", "1 week", "2 500 F", "5 Mb/s", featured = true), Plan("1 mois", "1 month", "8 000 F", "10 Mb/s", 2),
        ),
    )
}
