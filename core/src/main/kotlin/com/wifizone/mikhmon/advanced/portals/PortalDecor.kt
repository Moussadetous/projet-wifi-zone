package com.wifizone.mikhmon.advanced.portals

import com.wifizone.mikhmon.advanced.portals.Html.svgUrl

/** Décors de fond (CSS + HTML dans .bg). Tout est dessiné en CSS/SVG : aucune image à télécharger. */
internal object PortalDecor {
    class D(val css: String, val html: String = "")

    private fun f(d: Double) = String.format(java.util.Locale.US, "%.1f", d)

    /** Étoiles en box-shadow (une couche). */
    private fun stars(seed: Long, n: Int, w: Int = 2000, h: Int = 1400, color: String = "#fff"): String {
        val r = Html.Rnd(seed)
        return (1..n).joinToString(",") { "${r.int(0, w)}px ${r.int(0, h)}px $color" }
    }

    fun of(key: String, l: Look): D {
        val a = l.p.accent; val b = l.p.accent2
        return when (key) {
            // ---------------------------------------------------------- palier 1
            "soft" -> D(""".o{position:absolute;border-radius:50%;-webkit-filter:blur(70px);filter:blur(70px);opacity:.5}
.o1{width:70vmax;height:70vmax;left:-30vmax;top:-36vmax;background:$a}.o2{width:62vmax;height:62vmax;right:-28vmax;bottom:-32vmax;background:$b}
.o3{width:30vmax;height:30vmax;right:4vmax;top:14vh;background:#fff;opacity:.5}""", "<i class=\"o o1\"></i><i class=\"o o2\"></i><i class=\"o o3\"></i>")
            "dots" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background-image:radial-gradient(rgba(255,255,255,.16) 1.2px,transparent 1.7px);background-size:22px 22px;-webkit-mask-image:linear-gradient(180deg,#000,transparent 80%);mask-image:linear-gradient(180deg,#000,transparent 80%)}
.bg:after{content:"";position:absolute;left:50%;top:-34vmax;width:84vmax;height:64vmax;margin-left:-42vmax;border-radius:50%;background:$a;-webkit-filter:blur(90px);filter:blur(90px);opacity:.42}""")
            "rays" -> D(""".bg:before{content:"";position:absolute;left:-50%;right:-50%;top:-10%;bottom:-30%;background:repeating-conic-gradient(from -90deg at 50% 100%,rgba(255,255,255,.17) 0 5deg,transparent 5deg 12deg)}
.bg:after{content:"";position:absolute;left:50%;bottom:-26vmax;width:64vmax;height:64vmax;margin-left:-32vmax;border-radius:50%;background:radial-gradient(circle,rgba(255,250,230,.75),rgba(255,250,230,0) 66%)}""")
            "waves" -> D(""".wv{position:absolute;left:0;bottom:0;width:100%;height:42vh}""",
                "<svg class=\"wv\" viewBox=\"0 0 1440 320\" preserveAspectRatio=\"none\"><path fill=\"rgba(255,255,255,.14)\" d=\"M0 160C180 110 330 100 520 140S880 230 1080 200 1340 120 1440 130V320H0z\"/>" +
                    "<path fill=\"rgba(255,255,255,.2)\" d=\"M0 230C220 190 420 180 640 215S1040 285 1240 250 1400 215 1440 220V320H0z\"/><path fill=\"rgba(255,255,255,.28)\" d=\"M0 285C260 260 520 255 760 275S1180 310 1440 285V320H0z\"/></svg>")
            "grid" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background-image:linear-gradient(rgba(15,23,42,.06) 1px,transparent 1px),linear-gradient(90deg,rgba(15,23,42,.06) 1px,transparent 1px);background-size:34px 34px;-webkit-mask-image:radial-gradient(ellipse at 70% 10%,#000 20%,transparent 70%);mask-image:radial-gradient(ellipse at 70% 10%,#000 20%,transparent 70%)}
.bg:after{content:"";position:absolute;right:-10vmax;top:-10vmax;width:46vmax;height:46vmax;border-radius:50%;background:radial-gradient(circle,${Html.rgba(a, .14)},transparent 70%)}""")
            "stripes" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:repeating-linear-gradient(135deg,rgba(0,0,0,.055) 0 16px,transparent 16px 34px)}
.bg:after{content:"";position:absolute;left:-10%;right:-10%;bottom:-8vh;height:36vh;background:#111827;transform:skewY(-6deg)}""")
            "topo" -> {
                val e = (1..10).joinToString("") { i -> "<ellipse cx=\"300\" cy=\"260\" rx=\"${40 + i * 34}\" ry=\"${26 + i * 22}\" transform=\"rotate(${-14 + i * 2} 300 260)\"/>" } +
                    (1..7).joinToString("") { i -> "<ellipse cx=\"40\" cy=\"700\" rx=\"${50 + i * 36}\" ry=\"${34 + i * 24}\" transform=\"rotate(${20 - i * 3} 40 700)\"/>" }
                D(""".topo{position:absolute;top:0;left:0;width:100%;height:100%}""",
                    "<svg class=\"topo\" viewBox=\"0 0 600 800\" preserveAspectRatio=\"xMidYMid slice\" fill=\"none\" stroke=\"rgba(255,255,255,.09)\" stroke-width=\"1.5\">$e</svg>")
            }
            "velvet" -> D(""".bg:before{content:"";position:absolute;top:-30%;left:-30%;width:160%;height:80%;background:linear-gradient(115deg,transparent 35%,rgba(255,255,255,.07) 48%,transparent 60%)}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:radial-gradient(ellipse at 50% 40%,transparent 40%,rgba(0,0,0,.45))}""")

            // ---------------------------------------------------------- palier 2 : motifs
            "kente" -> D(""".k{position:absolute;top:0;left:0;right:0;height:52vh;background:repeating-linear-gradient(90deg,#111827 0 12px,#f59e0b 12px 40px,#15803d 40px 54px,#f59e0b 54px 82px,#b91c1c 82px 96px,#f59e0b 96px 124px)}
.k:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:repeating-linear-gradient(0deg,rgba(17,24,39,.26) 0 9px,transparent 9px 26px,rgba(21,128,61,.34) 26px 31px,transparent 31px 56px)}
.k:before{content:"";position:absolute;left:0;right:0;bottom:0;height:40%;z-index:1;background:linear-gradient(180deg,transparent,#fef3c7)}""", "<div class=\"k\"></div>")
            "wax" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;opacity:.95;background-image:radial-gradient(circle at 25% 25%,#f97316 0 9px,transparent 10px),radial-gradient(circle at 25% 25%,transparent 0 14px,#fde047 15px 18px,transparent 19px),radial-gradient(circle at 25% 25%,transparent 0 23px,rgba(255,255,255,.5) 24px 25px,transparent 26px),radial-gradient(circle at 75% 75%,#fff 0 6px,transparent 7px),radial-gradient(circle at 75% 75%,transparent 0 11px,#f97316 12px 15px,transparent 16px),radial-gradient(circle at 75% 75%,transparent 0 21px,#fde047 22px 23px,transparent 24px);background-size:70px 70px}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:radial-gradient(ellipse at 50% 55%,rgba(30,58,138,.15),rgba(30,58,138,.75))}""")
            "bogolan" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;opacity:.5;background-image:${svgUrl("<svg xmlns='http://www.w3.org/2000/svg' width='96' height='96'><g fill='none' stroke='#efe2c6' stroke-width='3' stroke-linecap='round'><path d='M0 12l12 12 12-12 12 12 12-12 12 12 12-12 12 12 12-12'/><path d='M14 52h22M25 41v22'/><circle cx='70' cy='52' r='7'/><path d='M0 84h96' stroke-dasharray='3 9'/></g><g fill='#efe2c6'><circle cx='58' cy='72' r='2.5'/><circle cx='82' cy='72' r='2.5'/><circle cx='70' cy='34' r='2.5'/></g></svg>")};background-size:96px 96px}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:radial-gradient(ellipse at 50% 50%,rgba(63,42,29,0),rgba(40,26,17,.8))}""")
            "adire" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;opacity:.42;background-image:${svgUrl("<svg xmlns='http://www.w3.org/2000/svg' width='120' height='120'><g fill='none' stroke='#e0e7ff' stroke-width='2.4'><circle cx='30' cy='30' r='18'/><circle cx='30' cy='30' r='9'/><path d='M66 12v36M78 12v36M90 12v36M102 12v36'/><path d='M12 72h36M12 84h36M12 96h36M12 108h36'/><circle cx='90' cy='90' r='18'/><path d='M76 76l28 28M104 76l-28 28'/></g><circle cx='30' cy='30' r='3' fill='#e0e7ff'/></svg>")};background-size:120px 120px}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:linear-gradient(160deg,rgba(30,27,75,.2),rgba(30,27,75,.85))}""")
            "mosaic" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;height:62vh;background:conic-gradient(from 90deg at 50% 50%,#0ea5e9 0 25%,#6366f1 0 50%,#f59e0b 0 75%,#ec4899 0) 0 0/64px 64px}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;height:62vh;background:linear-gradient(180deg,rgba(15,23,42,.62),rgba(15,23,42,.66) 55%,#f8fafc 100%),repeating-linear-gradient(90deg,rgba(255,255,255,.9) 0 3px,transparent 3px 64px),repeating-linear-gradient(0deg,rgba(255,255,255,.9) 0 3px,transparent 3px 64px)}""")
            "synth" -> D(""".sun{position:absolute;left:50%;top:14vh;width:46vmin;height:46vmin;margin-left:-23vmin;border-radius:50%;background:linear-gradient(180deg,#fde047,#f472b6 60%,#a855f7);-webkit-mask-image:repeating-linear-gradient(180deg,#000 0 10px,transparent 10px 14px);mask-image:repeating-linear-gradient(180deg,#000 0 10px,transparent 10px 14px);opacity:.85}
.floor{position:absolute;left:-50%;right:-50%;bottom:-8%;height:52%;background-image:linear-gradient(rgba(236,72,153,.55) 2px,transparent 2px),linear-gradient(90deg,rgba(236,72,153,.55) 2px,transparent 2px);background-size:48px 48px;transform:perspective(320px) rotateX(62deg);transform-origin:50% 100%}
.bg:after{content:"";position:absolute;left:0;right:0;top:48%;height:30%;background:linear-gradient(180deg,rgba(168,85,247,.35),transparent)}""", "<div class=\"sun\"></div><div class=\"floor\"></div>")
            "paper" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background-image:linear-gradient(transparent 31px,rgba(28,25,23,.06) 32px);background-size:100% 32px}
.bg:after{content:"";position:absolute;top:0;bottom:0;left:8px;border-left:2px solid rgba(185,28,28,.25)}""")
            "mesh" -> D(""".m{position:absolute;border-radius:50%;-webkit-filter:blur(60px);filter:blur(60px);opacity:.9}
.m1{width:60vmax;height:60vmax;left:-20vmax;top:-24vmax;background:#818cf8}.m2{width:55vmax;height:55vmax;right:-22vmax;top:-10vmax;background:#f472b6}
.m3{width:60vmax;height:60vmax;left:-10vmax;bottom:-30vmax;background:#38bdf8}.m4{width:40vmax;height:40vmax;right:-6vmax;bottom:-12vmax;background:#fbbf24}""",
                "<i class=\"m m1\"></i><i class=\"m m2\"></i><i class=\"m m3\"></i><i class=\"m m4\"></i>")
            "route" -> D(""".rt{position:absolute;top:0;left:0;width:100%;height:100%}
.bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background-image:radial-gradient(rgba(255,255,255,.12) 1px,transparent 1.5px);background-size:18px 18px}""",
                "<svg class=\"rt\" viewBox=\"0 0 400 800\" preserveAspectRatio=\"xMidYMid slice\" fill=\"none\"><path d=\"M-20 640C80 520 120 420 210 360S360 230 430 120\" stroke=\"rgba(245,158,11,.6)\" stroke-width=\"2.5\" stroke-dasharray=\"2 10\" stroke-linecap=\"round\"/>" +
                    "<circle cx=\"210\" cy=\"360\" r=\"5\" fill=\"#f59e0b\"/><circle cx=\"210\" cy=\"360\" r=\"12\" stroke=\"rgba(245,158,11,.5)\" stroke-width=\"2\"/>" +
                    "<path d=\"M352 170l20-28 8 4-14 30 18 6 4-8 6 3-6 18-20-2 2-8-18-4-16 26-8-4z\" fill=\"rgba(255,255,255,.8)\"/></svg>")
            "bubbles" -> {
                val r = Html.Rnd(7)
                val bubbles = (1..14).joinToString("") { i ->
                    val sz = r.int(30, 150)
                    "<i style=\"left:${r.int(-5, 95)}%;top:${r.int(-5, 95)}%;width:${sz}px;height:${sz}px;animation-delay:-${r.int(0, 12)}s;animation-duration:${r.int(9, 16)}s\"></i>"
                }
                D(""".bb i{position:absolute;border-radius:50%;background:radial-gradient(circle at 30% 30%,rgba(255,255,255,.75),rgba(255,255,255,.08) 60%);border:1.5px solid rgba(255,255,255,.55);animation:float 12s ease-in-out infinite alternate}
@keyframes float{to{transform:translate(18px,-34px)}}""", "<div class=\"bb\">$bubbles</div>")
            }

            // ---------------------------------------------------------- palier 3 : scènes animées
            "sunset" -> D(""".sky{position:absolute;top:0;left:0;right:0;height:52vh;background:linear-gradient(180deg,#1e1b4b 0%,#6d28d9 22%,#db2777 50%,#f97316 74%,#fbbf24 94%)}
.sun{position:absolute;left:50%;top:27vh;width:36vmin;height:36vmin;margin-left:-18vmin;border-radius:50%;background:radial-gradient(circle,#fff7d6 0,#fde68a 40%,#fb923c 70%,rgba(251,146,60,0) 72%);animation:sunset 14s ease-in-out infinite alternate}
@keyframes sunset{from{transform:translateY(0)}to{transform:translateY(4vh)}}
.land{position:absolute;left:0;right:0;top:34vh;width:100%;height:19vh}
.bg:after{content:"";position:absolute;left:0;right:0;top:52.5vh;bottom:0;background:linear-gradient(180deg,#1a0b12,#0d0509)}
.bird{position:absolute;width:22px;height:8px;top:14vh;left:-30px;animation:fly 18s linear infinite}
.bird:before,.bird:after{content:"";position:absolute;top:0;width:11px;height:6px;border-top:2px solid #1a0b12;border-radius:50% 50% 0 0}
.bird:before{left:0;transform:rotate(12deg)}.bird:after{right:0;transform:rotate(-12deg)}
.b2{top:19vh;animation-delay:-7s;transform:scale(.7)}.b3{top:9vh;animation-delay:-12s;transform:scale(.55)}
@keyframes fly{to{left:110%}}""",
                "<div class=\"sky\"></div><div class=\"sun\"></div><i class=\"bird\"></i><i class=\"bird b2\"></i><i class=\"bird b3\"></i>" +
                    "<svg class=\"land\" viewBox=\"0 0 400 220\" preserveAspectRatio=\"xMidYMax slice\"><path d=\"M0 150Q100 128 200 140T400 134V220H0z\" fill=\"#3b0d2a\"/>" +
                    "<path d=\"M0 176Q120 160 230 172T400 166V220H0z\" fill=\"#1a0b12\"/><g fill=\"#1a0b12\" stroke=\"#1a0b12\" stroke-linecap=\"round\">" +
                    "<path d=\"M80 172l3-40M83 140l-12-14M83 146l14-16\" stroke-width=\"4\" fill=\"none\"/><ellipse cx=\"72\" cy=\"124\" rx=\"30\" ry=\"7\"/><ellipse cx=\"98\" cy=\"128\" rx=\"24\" ry=\"6\"/><ellipse cx=\"84\" cy=\"120\" rx=\"22\" ry=\"6\"/>" +
                    "<path d=\"M318 170l2-30M320 150l-9-10M320 154l10-12\" stroke-width=\"3\" fill=\"none\"/><ellipse cx=\"312\" cy=\"138\" rx=\"22\" ry=\"5\"/><ellipse cx=\"330\" cy=\"141\" rx=\"17\" ry=\"4.5\"/></g></svg>")
            "city" -> {
                val r = Html.Rnd(42)
                val sb = StringBuilder()
                var x = 0
                val win = StringBuilder()
                while (x < 400) {
                    val w = r.int(22, 46); val h = r.int(50, 150)
                    sb.append("<rect x=\"$x\" y=\"${220 - h}\" width=\"$w\" height=\"$h\"/>")
                    var yy = 220 - h + 8
                    while (yy < 212) {
                        var xx = x + 5
                        while (xx < x + w - 6) {
                            if (r.next() < 0.42) win.append("<rect class=\"w${r.int(1, 4)}\" x=\"$xx\" y=\"$yy\" width=\"4\" height=\"5\"/>")
                            xx += 8
                        }
                        yy += 11
                    }
                    x += w + r.int(1, 4)
                }
                D(""".sky{position:absolute;top:0;left:0;right:0;height:56vh;background:linear-gradient(180deg,#020617,#1e1b4b 45%,#4c1d95 80%,#7c3aed)}
.moon{position:absolute;right:12vw;top:7vh;width:13vmin;height:13vmin;border-radius:50%;background:radial-gradient(circle at 35% 35%,#fff,#e2e8f0 55%,#cbd5e1);box-shadow:0 0 50px 8px rgba(226,232,240,.35)}
.st1{position:absolute;top:0;left:0;width:2px;height:2px;border-radius:50%;box-shadow:${stars(3, 70, 2000, 700)};opacity:.75;animation:tw 4s ease-in-out infinite alternate}
@keyframes tw{to{opacity:.25}}
.city{position:absolute;left:0;right:0;top:16vh;width:100%;height:38vh}
.bg:after{content:"";position:absolute;left:0;right:0;top:54vh;bottom:0;background:linear-gradient(180deg,#05070f,#0b0f24 40%,#05070f)}
.city .w1{animation:win 6s steps(1) infinite}.city .w2{animation:win 9s steps(1) infinite -3s}.city .w3{animation:win 13s steps(1) infinite -5s}
@keyframes win{50%{opacity:.15}}""",
                    "<div class=\"sky\"></div><i class=\"st1\"></i><div class=\"moon\"></div><svg class=\"city\" viewBox=\"0 0 400 220\" preserveAspectRatio=\"xMidYMax slice\">" +
                        "<g fill=\"#0b1023\">$sb</g><g fill=\"#fde68a\">$win</g><rect y=\"214\" width=\"400\" height=\"6\" fill=\"#05070f\"/></svg>")
            }
            "ocean" -> D(""".sky{position:absolute;top:0;left:0;right:0;bottom:0;background:linear-gradient(180deg,#38bdf8,#bae6fd 24%,#e0f2fe 30%,#38bdf8 31%,#0369a1 60%,#0c4a6e)}
.sun{position:absolute;right:14vw;top:6vh;width:18vmin;height:18vmin;border-radius:50%;background:radial-gradient(circle,#fff,#fef9c3 55%,rgba(254,249,195,0) 70%)}
.wv{position:absolute;left:0;width:200%;height:16vh;animation:swell 12s linear infinite}
.wv1{top:28vh;opacity:.55;animation-duration:18s}.wv2{top:33vh;opacity:.75;animation-duration:13s;animation-direction:reverse}.wv3{top:39vh;animation-duration:9s}
.bg:after{content:"";position:absolute;left:0;right:0;top:54vh;bottom:0;background:linear-gradient(180deg,#075985,#0c4a6e)}
@keyframes swell{to{transform:translateX(-50%)}}""",
                "<div class=\"sky\"></div><div class=\"sun\"></div>" + (1..3).joinToString("") { i ->
                    val c = listOf("#0ea5e9", "#0284c7", "#075985")[i - 1]
                    "<svg class=\"wv wv$i\" viewBox=\"0 0 1600 200\" preserveAspectRatio=\"none\"><path fill=\"$c\" d=\"M0 80C100 40 200 40 300 80S500 120 600 80 800 40 900 80 1100 120 1200 80 1400 40 1500 80 1600 80 1600 80V400H0z\"/></svg>"
                })
            "aurora" -> D(""".sky{position:absolute;top:0;left:0;right:0;bottom:0;background:linear-gradient(180deg,#020617,#0b1d2e 60%,#052e2b)}
.st1{position:absolute;top:0;left:0;width:2px;height:2px;border-radius:50%;box-shadow:${stars(11, 90, 2000, 1000)};opacity:.7}
.au{position:absolute;left:-30%;width:160%;height:36vh;border-radius:50%;-webkit-filter:blur(40px);filter:blur(40px);opacity:.75;mix-blend-mode:screen;animation:aur 16s ease-in-out infinite alternate}
.au1{top:6vh;background:linear-gradient(90deg,transparent,#34d399,#22d3ee,transparent);transform:rotate(-8deg)}
.au2{top:18vh;background:linear-gradient(90deg,transparent,#a78bfa,#34d399,transparent);animation-duration:22s;animation-delay:-6s;transform:rotate(6deg)}
.au3{top:30vh;height:24vh;background:linear-gradient(90deg,transparent,#22d3ee,#4ade80,transparent);animation-duration:19s;animation-delay:-11s;opacity:.5}
@keyframes aur{0%{transform:translateX(-8%) rotate(-8deg) scaleY(.8)}100%{transform:translateX(8%) rotate(4deg) scaleY(1.2)}}
.hills{position:absolute;left:0;right:0;top:40vh;width:100%;height:16vh}
.bg:after{content:"";position:absolute;left:0;right:0;top:55.5vh;bottom:0;background:#020a10}""",
                "<div class=\"sky\"></div><i class=\"st1\"></i><i class=\"au au1\"></i><i class=\"au au2\"></i><i class=\"au au3\"></i>" +
                    "<svg class=\"hills\" viewBox=\"0 0 400 100\" preserveAspectRatio=\"none\"><path d=\"M0 60L60 30l50 34 60-44 70 46 50-30 60 40 50-24V100H0z\" fill=\"#04111a\"/><path d=\"M0 80l80-22 70 24 90-26 80 26 80-14V100H0z\" fill=\"#020a10\"/></svg>")
            "galaxy" -> D(""".sky{position:absolute;top:0;left:0;right:0;bottom:0;background:radial-gradient(ellipse at 30% 20%,rgba(168,85,247,.45),transparent 50%),radial-gradient(ellipse at 80% 70%,rgba(236,72,153,.38),transparent 50%),radial-gradient(ellipse at 60% 40%,rgba(59,130,246,.3),transparent 55%),#05020f}
.s1,.s2,.s3{position:absolute;top:0;left:0;border-radius:50%}
.s1{width:1px;height:1px;box-shadow:${stars(21, 160, 2000, 1600)};animation:tw 3s ease-in-out infinite alternate}
.s2{width:2px;height:2px;box-shadow:${stars(22, 60, 2000, 1600)};animation:tw 5s ease-in-out infinite alternate-reverse}
.s3{width:3px;height:3px;box-shadow:${stars(23, 18, 2000, 1600, "#c4b5fd")};animation:tw 7s ease-in-out infinite alternate}
@keyframes tw{to{opacity:.3}}
.neb{position:absolute;left:10%;top:22%;width:80vmax;height:30vmax;border-radius:50%;background:linear-gradient(90deg,transparent,rgba(167,139,250,.35),rgba(244,114,182,.3),transparent);-webkit-filter:blur(30px);filter:blur(30px);transform:rotate(-24deg);animation:neb 30s linear infinite}
@keyframes neb{to{transform:rotate(336deg)}}""", "<div class=\"sky\"></div><i class=\"neb\"></i><i class=\"s1\"></i><i class=\"s2\"></i><i class=\"s3\"></i>")
            "mountains" -> D(""".sky{position:absolute;top:0;left:0;right:0;bottom:0;background:linear-gradient(180deg,#fda4af 0%,#fdba74 38%,#fde68a 62%,#fff7ed)}
.sun{position:absolute;left:50%;top:16vh;width:30vmin;height:30vmin;margin-left:-15vmin;border-radius:50%;background:radial-gradient(circle,#fffbeb,#fde68a 50%,rgba(253,230,138,0) 70%);animation:rise2 20s ease-in-out infinite alternate}
@keyframes rise2{from{transform:translateY(6vh)}to{transform:translateY(-4vh)}}
.mt{position:absolute;left:0;right:0;top:14vh;width:100%;height:44vh}
.bg:after{content:"";position:absolute;left:0;right:0;top:57.5vh;bottom:0;background:linear-gradient(180deg,#7c2d5a,#4a1736)}
.mist{position:absolute;left:0;right:0;top:40vh;height:12vh;background:linear-gradient(180deg,transparent,rgba(255,255,255,.55),transparent);animation:mist 14s ease-in-out infinite alternate}
@keyframes mist{to{transform:translateX(6%)}}""",
                "<div class=\"sky\"></div><div class=\"sun\"></div><svg class=\"mt\" viewBox=\"0 0 400 260\" preserveAspectRatio=\"xMidYMax slice\">" +
                    "<path d=\"M0 140L60 90l40 30 70-80 60 60 50-40 70 70 50-20V260H0z\" fill=\"#f9a8d4\" opacity=\".75\"/>" +
                    "<path d=\"M0 170l70-50 50 36 80-60 70 54 60-30 70 40V260H0z\" fill=\"#e879a6\"/>" +
                    "<path d=\"M0 200l90-46 60 30 70-40 80 44 100-28V260H0z\" fill=\"#be4b7e\"/>" +
                    "<path d=\"M0 230l100-30 80 18 90-26 130 30V260H0z\" fill=\"#7c2d5a\"/></svg><div class=\"mist\"></div>")
            "blobs" -> D(""".bl{position:absolute;width:62vmax;height:62vmax;opacity:.9;-webkit-filter:blur(26px);filter:blur(26px);animation:morph 18s ease-in-out infinite alternate}
.bl1{left:-22vmax;top:-20vmax;background:linear-gradient(135deg,#8b5cf6,#ec4899)}
.bl2{right:-24vmax;bottom:-22vmax;background:linear-gradient(135deg,#06b6d4,#3b82f6);animation-duration:22s;animation-delay:-5s}
.bl3{left:20vw;top:34vh;width:34vmax;height:34vmax;background:linear-gradient(135deg,#f59e0b,#ef4444);opacity:.7;animation-duration:15s;animation-delay:-9s}
@keyframes morph{0%{border-radius:42% 58% 63% 37%/45% 41% 59% 55%;transform:translate(0,0) rotate(0)}50%{border-radius:61% 39% 36% 64%/57% 63% 37% 43%}100%{border-radius:38% 62% 45% 55%/62% 35% 65% 38%;transform:translate(4vmax,3vmax) rotate(40deg)}}""",
                "<i class=\"bl bl1\"></i><i class=\"bl bl2\"></i><i class=\"bl bl3\"></i>")
            "bokeh" -> {
                val r = Html.Rnd(5)
                val cols = listOf("#fbbf24", "#f97316", "#fde68a", "#fb7185", "#facc15")
                val dots = (1..18).joinToString("") {
                    val sz = r.int(40, 180)
                    "<i style=\"left:${r.int(-5, 95)}%;top:${r.int(-5, 95)}%;width:${sz}px;height:${sz}px;background:${cols[r.int(0, cols.size - 1)]};animation-delay:-${r.int(0, 10)}s;animation-duration:${r.int(7, 14)}s\"></i>"
                }
                D(""".bk i{position:absolute;border-radius:50%;opacity:.0;-webkit-filter:blur(8px);filter:blur(8px);mix-blend-mode:screen;animation:bok 10s ease-in-out infinite}
@keyframes bok{0%,100%{opacity:.08;transform:scale(.8)}50%{opacity:.55;transform:scale(1.08)}}""", "<div class=\"bk\">$dots</div>")
            }
            "rain" -> {
                val r = Html.Rnd(9)
                val drops = (1..46).joinToString("") {
                    "<i style=\"left:${r.int(0, 100)}%;height:${r.int(40, 110)}px;animation-delay:-${f(r.range(0.0, 2.0))}s;animation-duration:${f(r.range(0.7, 1.6))}s;opacity:${f(r.range(0.25, 0.8))}\"></i>"
                }
                D(""".sky{position:absolute;top:0;left:0;right:0;bottom:0;background:linear-gradient(180deg,#05010f,#1a0b2e 60%,#3b0764)}
.glow{position:absolute;left:-10%;right:-10%;bottom:-10vh;height:40vh;background:radial-gradient(ellipse at 30% 100%,rgba(244,114,182,.55),transparent 60%),radial-gradient(ellipse at 75% 100%,rgba(34,211,238,.5),transparent 60%)}
.rn i{position:absolute;top:-120px;width:1.5px;background:linear-gradient(180deg,transparent,#67e8f9);animation:drop 1s linear infinite}
.rn i:nth-child(3n){background:linear-gradient(180deg,transparent,#f9a8d4)}
@keyframes drop{to{transform:translateY(115vh)}}""", "<div class=\"sky\"></div><div class=\"glow\"></div><div class=\"rn\">$drops</div>")
            }
            "leaves" -> D(""".lf{position:absolute;width:56vmin;height:56vmin;transform-origin:0 100%;animation:sway 7s ease-in-out infinite alternate}
.lf1{left:-14vmin;bottom:-10vmin}.lf2{right:-16vmin;top:-12vmin;transform-origin:100% 0;animation-duration:9s;animation-delay:-3s}
.lf3{left:-10vmin;top:10vh;width:34vmin;height:34vmin;animation-duration:8s;animation-delay:-5s;opacity:.8}
@keyframes sway{from{transform:rotate(-3deg)}to{transform:rotate(4deg)}}""",
                listOf("lf lf1" to "", "lf lf2" to " transform=\"rotate(180 100 100)\"", "lf lf3" to " transform=\"rotate(-30 100 100)\"").joinToString("") { (c, t) ->
                    "<svg class=\"$c\" viewBox=\"0 0 200 200\"><g$t><path d=\"M10 190C10 90 70 20 190 10 180 130 110 190 10 190z\" fill=\"#16a34a\" opacity=\".85\"/>" +
                        "<path d=\"M10 190C60 130 110 80 170 30\" stroke=\"#bbf7d0\" stroke-width=\"3\" fill=\"none\" opacity=\".7\"/>" +
                        "<path d=\"M60 140l-6-40M90 110l-4-44M120 80l-2-40M70 130l40 4M100 100l44 2M128 70l40-2\" stroke=\"#bbf7d0\" stroke-width=\"2\" opacity=\".5\"/></g></svg>"
                })

            // ---------------------------------------------------------- palier 4 : métiers
            "damask" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;opacity:.13;background-image:${svgUrl("<svg xmlns='http://www.w3.org/2000/svg' width='80' height='100'><g fill='none' stroke='#c9a24a' stroke-width='2'><path d='M40 8c12 14 20 26 20 42S50 80 40 92C30 80 20 66 20 50S28 22 40 8z'/><path d='M40 30c6 8 9 14 9 20s-3 12-9 18c-6-6-9-12-9-18s3-12 9-20z'/><path d='M0 50h14M66 50h14'/><circle cx='0' cy='0' r='6'/><circle cx='80' cy='0' r='6'/><circle cx='0' cy='100' r='6'/><circle cx='80' cy='100' r='6'/></g></svg>")};background-size:80px 100px}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:radial-gradient(ellipse at 50% 30%,rgba(201,162,74,.18),transparent 60%)}""")
            "beans" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;opacity:.18;background-image:${svgUrl("<svg xmlns='http://www.w3.org/2000/svg' width='90' height='90'><g fill='#e7c9a5'><ellipse cx='22' cy='24' rx='9' ry='13' transform='rotate(-30 22 24)'/><ellipse cx='66' cy='60' rx='9' ry='13' transform='rotate(40 66 60)'/></g><g stroke='#3b2416' stroke-width='2' fill='none'><path d='M17 15c6 6 6 12 10 18' /><path d='M62 50c2 8 7 12 8 20'/></g></svg>")};background-size:90px 90px}
.steam{position:absolute;left:50%;top:4vh;width:60px;height:110px;margin-left:-30px;opacity:.25}
.steam i{position:absolute;bottom:0;width:10px;height:70px;border-radius:50%;border-left:3px solid #f6efe6;animation:steam 4s ease-in-out infinite}
.steam i:nth-child(2){left:22px;animation-delay:-1.3s}.steam i:nth-child(3){left:44px;animation-delay:-2.6s}
@keyframes steam{0%{transform:translateY(20px) scaleY(.6);opacity:0}50%{opacity:1}100%{transform:translateY(-30px) scaleY(1.1);opacity:0}}""", "<div class=\"steam\"><i></i><i></i><i></i></div>")
            "notebook" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background-image:linear-gradient(rgba(255,255,255,.09) 1px,transparent 1px),linear-gradient(90deg,rgba(255,255,255,.09) 1px,transparent 1px);background-size:24px 24px}
.bg:after{content:"";position:absolute;right:-12vmax;top:-12vmax;width:50vmax;height:50vmax;border-radius:50%;background:radial-gradient(circle,rgba(250,204,21,.45),transparent 65%)}""")
            "halo" -> D(""".bg:before{content:"";position:absolute;left:-50%;right:-50%;top:-60%;height:120%;background:repeating-conic-gradient(from 0deg at 50% 50%,rgba(255,255,255,.5) 0 4deg,transparent 4deg 14deg);-webkit-mask-image:radial-gradient(circle at 50% 50%,#000,transparent 60%);mask-image:radial-gradient(circle at 50% 50%,#000,transparent 60%);animation:turn 120s linear infinite}
@keyframes turn{to{transform:rotate(360deg)}}
.bg:after{content:"";position:absolute;left:50%;top:-20vmax;width:70vmax;height:70vmax;margin-left:-35vmax;border-radius:50%;background:radial-gradient(circle,rgba(255,255,255,.9),rgba(255,255,255,0) 60%)}""")
            "fashion" -> D(""".bg:before{content:"";position:absolute;right:-22vmax;top:-18vmax;width:64vmax;height:64vmax;border-radius:50%;background:linear-gradient(135deg,#f472b6,#db2777)}
.bg:after{content:"";position:absolute;left:-12vmax;bottom:-16vmax;width:40vmax;height:40vmax;border-radius:50%;border:3px solid rgba(244,114,182,.5)}
.dl{position:absolute;left:0;right:0;top:0;bottom:0;background-image:radial-gradient(rgba(255,255,255,.12) 1px,transparent 1.5px);background-size:16px 16px}""", "<i class=\"dl\"></i>")
            "neongrid" -> D(""".floor{position:absolute;left:-50%;right:-50%;bottom:-6%;height:56%;background-image:linear-gradient(rgba(34,197,94,.6) 2px,transparent 2px),linear-gradient(90deg,rgba(168,85,247,.6) 2px,transparent 2px);background-size:44px 44px;transform:perspective(300px) rotateX(64deg);transform-origin:50% 100%;animation:grid 2.4s linear infinite}
@keyframes grid{to{background-position:0 44px}}
.bg:after{content:"";position:absolute;left:0;right:0;top:40%;height:20%;background:linear-gradient(180deg,transparent,rgba(34,197,94,.25),transparent)}
.st1{position:absolute;top:0;left:0;width:2px;height:2px;border-radius:50%;box-shadow:${stars(31, 60, 2000, 600)};opacity:.6}""", "<i class=\"st1\"></i><div class=\"floor\"></div>")
            "confetti" -> {
                val r = Html.Rnd(13)
                val cols = listOf("#fde047", "#f472b6", "#38bdf8", "#4ade80", "#fb923c", "#fff")
                val bits = (1..40).joinToString("") {
                    "<i style=\"left:${r.int(0, 100)}%;background:${cols[r.int(0, cols.size - 1)]};animation-delay:-${f(r.range(0.0, 8.0))}s;animation-duration:${f(r.range(5.0, 10.0))}s;width:${r.int(6, 11)}px;height:${r.int(10, 18)}px\"></i>"
                }
                D(""".cf i{position:absolute;top:-30px;border-radius:2px;opacity:.9;animation:conf 7s linear infinite}
@keyframes conf{0%{transform:translateY(0) rotate(0)}100%{transform:translateY(112vh) rotate(720deg)}}""", "<div class=\"cf\">$bits</div>")
            }
            "medical" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;opacity:.5;background-image:${svgUrl("<svg xmlns='http://www.w3.org/2000/svg' width='70' height='70'><path d='M31 22h8v9h9v8h-9v9h-8v-9h-9v-8h9z' fill='#99f6e4'/></svg>")};background-size:70px 70px}
.bg:after{content:"";position:absolute;left:0;right:0;top:0;height:50vh;background:linear-gradient(180deg,#0d9488,rgba(13,148,136,0))}""")
            "hazard" -> D(""".bg:before{content:"";position:absolute;left:0;right:0;top:0;height:16px;background:repeating-linear-gradient(135deg,#111 0 16px,#facc15 16px 32px)}
.bg:after{content:"";position:absolute;left:0;right:0;bottom:0;height:16px;background:repeating-linear-gradient(135deg,#111 0 16px,#facc15 16px 32px)}
.road{position:absolute;left:50%;top:0;bottom:0;width:10px;margin-left:-5px;background:repeating-linear-gradient(180deg,rgba(17,17,17,.18) 0 40px,transparent 40px 70px);animation:road 1.6s linear infinite}
@keyframes road{to{background-position:0 70px}}""", "<i class=\"road\"></i>")
            "blueprint" -> D(""".bg:before{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background-image:linear-gradient(rgba(96,165,250,.14) 1px,transparent 1px),linear-gradient(90deg,rgba(96,165,250,.14) 1px,transparent 1px),linear-gradient(rgba(96,165,250,.07) 1px,transparent 1px),linear-gradient(90deg,rgba(96,165,250,.07) 1px,transparent 1px);background-size:100px 100px,100px 100px,20px 20px,20px 20px}
.bg:after{content:"";position:absolute;left:-15vmax;top:-15vmax;width:60vmax;height:60vmax;border-radius:50%;background:radial-gradient(circle,rgba(59,130,246,.4),transparent 65%)}""")

            // ---------------------------------------------------------- palier 5 : signature
            "marble" -> D(""".bg:before{content:"";position:absolute;top:-20%;left:-20%;right:-20%;bottom:-20%;background:linear-gradient(115deg,transparent 30%,rgba(255,255,255,.08) 31%,transparent 33%),linear-gradient(65deg,transparent 52%,rgba(255,255,255,.06) 53%,transparent 55.5%),linear-gradient(140deg,transparent 64%,rgba(201,162,74,.14) 65%,transparent 66.5%),linear-gradient(20deg,transparent 18%,rgba(255,255,255,.05) 19%,transparent 21%),radial-gradient(ellipse at 30% 20%,#2a2a2a,#0b0b0b 70%)}
.gold{position:absolute;left:-30%;top:0;width:60%;height:100%;background:linear-gradient(100deg,transparent,rgba(240,208,120,.12),transparent);animation:shine 9s ease-in-out infinite}
@keyframes shine{0%{transform:translateX(-40%)}60%,100%{transform:translateX(260%)}}""", "<i class=\"gold\"></i>")
            "afro" -> D(""".ring1,.ring2,.ring3{position:absolute;left:50%;top:26vh;border-radius:50%;border:2px dashed rgba(245,179,1,.45);animation:turn 40s linear infinite}
.ring1{width:70vmin;height:70vmin;margin:-35vmin 0 0 -35vmin}.ring2{width:100vmin;height:100vmin;margin:-50vmin 0 0 -50vmin;border-style:dotted;border-width:4px;animation-direction:reverse;animation-duration:60s}
.ring3{width:132vmin;height:132vmin;margin:-66vmin 0 0 -66vmin;border-color:rgba(168,85,247,.45);animation-duration:90s}
@keyframes turn{to{transform:rotate(360deg)}}
.bg:before{content:"";position:absolute;left:0;right:0;bottom:0;height:34vh;opacity:.55;background:linear-gradient(135deg,#f5b301 25%,transparent 25%) -24px 0/48px 48px,linear-gradient(225deg,#f5b301 25%,transparent 25%) -24px 0/48px 48px,linear-gradient(315deg,#a855f7 25%,transparent 25%) 0 0/48px 48px,linear-gradient(45deg,#a855f7 25%,transparent 25%) 0 0/48px 48px;-webkit-mask-image:linear-gradient(180deg,transparent,#000);mask-image:linear-gradient(180deg,transparent,#000)}
.bg:after{content:"";position:absolute;left:50%;top:26vh;width:40vmin;height:40vmin;margin:-20vmin 0 0 -20vmin;border-radius:50%;background:radial-gradient(circle,rgba(245,179,1,.55),transparent 70%);animation:pulse 4s ease-in-out infinite alternate}
@keyframes pulse{to{transform:scale(1.25);opacity:.6}}""", "<i class=\"ring1\"></i><i class=\"ring2\"></i><i class=\"ring3\"></i>")
            "holo" -> D(""".hl{position:absolute;left:-50%;top:-50%;width:200%;height:200%;background:conic-gradient(from 0deg,#a5f3fc,#c4b5fd,#fbcfe8,#fde68a,#bbf7d0,#a5f3fc);-webkit-filter:blur(50px) saturate(1.2);filter:blur(50px) saturate(1.2);animation:turn 24s linear infinite;opacity:.95}
@keyframes turn{to{transform:rotate(360deg)}}
.bg:after{content:"";position:absolute;top:0;left:0;right:0;bottom:0;background:repeating-linear-gradient(115deg,rgba(255,255,255,.0) 0 18px,rgba(255,255,255,.18) 18px 20px)}""", "<i class=\"hl\"></i>")
            "cosmos" -> D(""".s1,.s2{position:absolute;top:0;left:0;border-radius:50%}
.s1{width:1px;height:1px;box-shadow:${stars(41, 170, 2000, 1600)};animation:drift 120s linear infinite}
.s2{width:2px;height:2px;box-shadow:${stars(42, 50, 2000, 1600)};animation:drift 80s linear infinite}
@keyframes drift{to{transform:translateY(-600px)}}
.planet{position:absolute;right:-14vmin;top:6vh;width:62vmin;height:62vmin;border-radius:50%;background:radial-gradient(circle at 30% 30%,#c4b5fd,#7c3aed 45%,#2e1065 75%);box-shadow:inset -24px -24px 60px rgba(0,0,0,.55),0 0 80px rgba(124,58,237,.45);animation:spinp 60s linear infinite}
.planet:before{content:"";position:absolute;left:-30%;top:42%;width:160%;height:18%;border-radius:50%;border:6px solid rgba(251,207,232,.55);transform:rotate(-18deg);box-shadow:0 0 20px rgba(251,207,232,.4)}
@keyframes spinp{to{background-position:200px 0}}
.moon2{position:absolute;left:10vw;bottom:16vh;width:12vmin;height:12vmin;border-radius:50%;background:radial-gradient(circle at 35% 35%,#e0f2fe,#38bdf8 60%,#0c4a6e);box-shadow:0 0 30px rgba(56,189,248,.4);animation:orbit 18s ease-in-out infinite alternate}
@keyframes orbit{to{transform:translate(10vw,-8vh)}}""", "<i class=\"s1\"></i><i class=\"s2\"></i><i class=\"planet\"></i><i class=\"moon2\"></i>")
            "tokyo" -> {
                val r = Html.Rnd(77)
                val drops = (1..34).joinToString("") { "<i style=\"left:${r.int(0, 100)}%;animation-delay:-${f(r.range(0.0, 2.0))}s;animation-duration:${f(r.range(0.8, 1.5))}s\"></i>" }
                D(""".sky{position:absolute;top:0;left:0;right:0;bottom:0;background:linear-gradient(180deg,#09021a,#1e0b3b 55%,#2d0a3e)}
.sign{position:absolute;border-radius:10px;border:3px solid currentColor;box-shadow:0 0 12px currentColor,inset 0 0 12px currentColor;animation:flick 6s infinite}
.sg1{left:7vw;top:12vh;width:16vmin;height:42vmin;color:#f472b6}.sg2{right:9vw;top:18vh;width:30vmin;height:12vmin;color:#22d3ee;animation-delay:-2s}
.sg3{right:14vw;top:36vh;width:12vmin;height:12vmin;border-radius:50%;color:#facc15;animation-delay:-4s}
@keyframes flick{0%,19%,21%,60%,62%,100%{opacity:1}20%,61%{opacity:.25}}
.street{position:absolute;left:0;right:0;bottom:0;height:24vh;background:linear-gradient(180deg,rgba(244,114,182,.25),rgba(34,211,238,.18) 40%,#05010d)}
.rn i{position:absolute;top:-100px;width:1px;height:80px;background:linear-gradient(180deg,transparent,rgba(255,255,255,.7));animation:drop 1.1s linear infinite}
@keyframes drop{to{transform:translateY(115vh)}}""", "<div class=\"sky\"></div><i class=\"sign sg1\"></i><i class=\"sign sg2\"></i><i class=\"sign sg3\"></i><div class=\"street\"></div><div class=\"rn\">$drops</div>")
            }
            "wave3d" -> {
                val lines = (0 until 16).joinToString("") { i ->
                    val y = 40 + i * 12
                    "<path d=\"M-50 $y C100 ${y - 40 + i * 2} 250 ${y + 50} 400 $y S650 ${y - 45} 850 $y\" style=\"animation-delay:-${i * 0.3}s\" stroke-opacity=\"${f(0.25 + i * 0.045)}\"/>"
                }
                D(""".w3{position:absolute;left:-10%;top:10vh;width:120%;height:48vh}
.w3 path{fill:none;stroke:#22d3ee;stroke-width:1.4;animation:wv 7s ease-in-out infinite alternate}
@keyframes wv{to{transform:translateY(-18px) scaleY(1.08)}}
.bg:after{content:"";position:absolute;left:-10vmax;top:-10vmax;width:60vmax;height:60vmax;border-radius:50%;background:radial-gradient(circle,rgba(34,211,238,.25),transparent 65%)}""",
                    "<svg class=\"w3\" viewBox=\"0 0 800 260\" preserveAspectRatio=\"none\">$lines</svg>")
            }
            "swiss" -> D(""".sq{position:absolute;right:-6vmin;top:-6vmin;width:46vmin;height:46vmin;background:#e30613}
.gl{position:absolute;top:0;left:0;width:100%;height:100%}
.gl line{stroke:#111;stroke-width:1;stroke-dasharray:1400;stroke-dashoffset:1400;animation:ln 3s ease-out forwards}
.gl line:nth-child(2){animation-delay:.3s}.gl line:nth-child(3){animation-delay:.6s}.gl line:nth-child(4){animation-delay:.9s}
@keyframes ln{to{stroke-dashoffset:0}}""",
                "<i class=\"sq\"></i><svg class=\"gl\" viewBox=\"0 0 400 800\" preserveAspectRatio=\"none\" opacity=\".18\"><line x1=\"24\" y1=\"0\" x2=\"24\" y2=\"800\"/><line x1=\"0\" y1=\"120\" x2=\"400\" y2=\"120\"/><line x1=\"376\" y1=\"0\" x2=\"376\" y2=\"800\"/><line x1=\"0\" y1=\"700\" x2=\"400\" y2=\"700\"/></svg>")
            "origami" -> D(""".og{position:absolute;top:0;left:0;width:100%;height:100%}
.og polygon{animation:fold 8s ease-in-out infinite alternate;transform-origin:50% 50%}
.og polygon:nth-child(2n){animation-delay:-3s}.og polygon:nth-child(3n){animation-delay:-5s}
@keyframes fold{to{transform:translateY(-10px);opacity:.75}}""",
                "<svg class=\"og\" viewBox=\"0 0 400 800\" preserveAspectRatio=\"xMidYMid slice\">" +
                    "<polygon points=\"0,0 160,0 60,140\" fill=\"#fbcfe8\"/><polygon points=\"160,0 400,0 300,110\" fill=\"#c7d2fe\"/><polygon points=\"60,140 160,0 300,110\" fill=\"#e0e7ff\"/>" +
                    "<polygon points=\"300,110 400,0 400,260\" fill=\"#a5b4fc\"/><polygon points=\"0,0 60,140 0,300\" fill=\"#f9a8d4\"/>" +
                    "<polygon points=\"0,560 120,640 0,800\" fill=\"#fde68a\"/><polygon points=\"120,640 300,800 0,800\" fill=\"#fcd34d\"/><polygon points=\"120,640 400,600 300,800\" fill=\"#fef3c7\"/>" +
                    "<polygon points=\"400,600 400,800 300,800\" fill=\"#fbbf24\"/><polygon points=\"0,560 400,600 120,640\" fill=\"#fff7ed\"/></svg>")
            "safari" -> D(""".sky{position:absolute;top:0;left:0;right:0;height:56vh;background:linear-gradient(180deg,#7c2d12 0%,#ea580c 34%,#f59e0b 60%,#fde68a 80%)}
.sun{position:absolute;left:50%;top:22vh;width:44vmin;height:44vmin;margin-left:-22vmin;border-radius:50%;background:radial-gradient(circle,#fffbeb,#fde68a 45%,#fb923c 68%,rgba(251,146,60,0) 70%);animation:sunset 16s ease-in-out infinite alternate}
@keyframes sunset{from{transform:translateY(0)}to{transform:translateY(4vh)}}
.sv{position:absolute;left:0;right:0;top:26vh;width:100%;height:30vh}
.bg:after{content:"";position:absolute;left:0;right:0;top:55.5vh;bottom:0;background:linear-gradient(180deg,#1c0802,#0e0401)}
.gf{animation:walk 40s linear infinite}
@keyframes walk{from{transform:translateX(-60px)}to{transform:translateX(460px)}}
.bird{position:absolute;width:22px;height:8px;top:20vh;left:-30px;animation:fly 20s linear infinite}
.bird:before,.bird:after{content:"";position:absolute;top:0;width:11px;height:6px;border-top:2px solid #431407;border-radius:50% 50% 0 0}
.bird:before{left:0;transform:rotate(12deg)}.bird:after{right:0;transform:rotate(-12deg)}.b2{top:26vh;animation-delay:-9s}
@keyframes fly{to{left:110%}}""",
                "<div class=\"sky\"></div><div class=\"sun\"></div><i class=\"bird\"></i><i class=\"bird b2\"></i><svg class=\"sv\" viewBox=\"0 0 400 260\" preserveAspectRatio=\"xMidYMax slice\">" +
                    "<path d=\"M0 196Q120 176 230 188T400 182V260H0z\" fill=\"#431407\"/>" +
                    "<g class=\"gf\" fill=\"#2a0e05\"><path d=\"M40 196l4-30h-6l-2-16 20-4 18-36 4 2-14 34 6 4 2 18-6 2-2 26h-4l2-24h-14l-2 24h-4z\"/><circle cx=\"80\" cy=\"112\" r=\"4\"/></g>" +
                    "<g fill=\"#2a0e05\" stroke=\"#2a0e05\" stroke-linecap=\"round\"><path d=\"M300 192l3-44M303 158l-14-16M303 164l16-18\" stroke-width=\"5\" fill=\"none\"/>" +
                    "<ellipse cx=\"290\" cy=\"140\" rx=\"36\" ry=\"8\"/><ellipse cx=\"320\" cy=\"144\" rx=\"28\" ry=\"7\"/><ellipse cx=\"304\" cy=\"135\" rx=\"26\" ry=\"7\"/></g>" +
                    "<path d=\"M0 226Q140 206 250 220T400 214V260H0z\" fill=\"#1c0802\"/></svg>")
            "prism" -> D(""".beam{position:absolute;left:80%;top:9vh;width:140vmax;height:12vmin;transform-origin:0 50%;-webkit-filter:blur(6px);filter:blur(6px);opacity:.6;animation:beam 6s ease-in-out infinite alternate}
.beam{background:linear-gradient(90deg,rgba(255,255,255,.9),transparent)}
.bm1{transform:rotate(30deg);background:linear-gradient(90deg,#f43f5e,transparent)}.bm2{transform:rotate(38deg);background:linear-gradient(90deg,#f59e0b,transparent);animation-delay:-1s}
.bm3{transform:rotate(46deg);background:linear-gradient(90deg,#22c55e,transparent);animation-delay:-2s}.bm4{transform:rotate(54deg);background:linear-gradient(90deg,#3b82f6,transparent);animation-delay:-3s}
.bm5{transform:rotate(62deg);background:linear-gradient(90deg,#8b5cf6,transparent);animation-delay:-4s}
@keyframes beam{to{opacity:.35}}
.tri{position:absolute;left:80%;top:9vh;width:0;height:0;margin:-10vmin 0 0 -9vmin;border-left:9vmin solid transparent;border-right:9vmin solid transparent;border-bottom:16vmin solid rgba(255,255,255,.7);-webkit-filter:drop-shadow(0 10px 30px rgba(99,102,241,.35));filter:drop-shadow(0 10px 30px rgba(99,102,241,.35))}
.in-beam{position:absolute;right:20%;top:9vh;width:70vw;height:3px;background:linear-gradient(90deg,transparent,#fff);transform:rotate(-12deg);transform-origin:100% 50%}""",
                "<i class=\"beam bm1\"></i><i class=\"beam bm2\"></i><i class=\"beam bm3\"></i><i class=\"beam bm4\"></i><i class=\"beam bm5\"></i><i class=\"in-beam\"></i><i class=\"tri\"></i>")
            else -> D("")
        }
    }
}
