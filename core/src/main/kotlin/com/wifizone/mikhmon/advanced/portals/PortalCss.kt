package com.wifizone.mikhmon.advanced.portals

/** Couleurs résolues d'un modèle (selon sa carte : claire, sombre, verre…). */
internal class Look(val s: Spec) {
    val p = s.palette
    val dark = s.surface == Surface.DARK || s.surface == Surface.GLASS || (s.surface == Surface.NONE && p.text?.let { isLight(it) } == true)
    val surface = p.surface ?: when (s.surface) {
        Surface.LIGHT -> "#ffffff"; Surface.DARK -> "#0f172a"; Surface.GLASS -> "rgba(13,17,33,.46)"
        Surface.FROST -> "rgba(255,255,255,.68)"; Surface.NONE -> "transparent"
    }
    val text = p.text ?: if (dark) "#f8fafc" else "#0f172a"
    val muted = p.muted ?: if (dark) "rgba(226,232,240,.74)" else "#64748b"
    val line = p.line ?: if (dark) "rgba(255,255,255,.16)" else "rgba(15,23,42,.10)"
    val field = p.field ?: when (s.surface) {
        Surface.LIGHT -> "#f8fafc"; Surface.DARK -> "rgba(255,255,255,.05)"; Surface.GLASS -> "rgba(255,255,255,.08)"
        Surface.FROST -> "rgba(255,255,255,.78)"; Surface.NONE -> "transparent"
    }
    val shadow = p.shadow ?: when (s.surface) {
        Surface.LIGHT -> "0 30px 70px -24px rgba(15,23,42,.5)"; Surface.DARK -> "0 30px 70px -20px rgba(0,0,0,.75)"
        Surface.GLASS, Surface.FROST -> "0 30px 80px -24px rgba(0,0,0,.5)"; Surface.NONE -> "none"
    }
    val errBg = if (dark) "rgba(248,113,113,.16)" else "rgba(220,38,38,.08)"
    val err = if (dark) "#fecaca" else "#b91c1c"

    companion object {
        fun isLight(c: String): Boolean {
            val h = c.removePrefix("#"); if (h.length != 6) return false
            val r = h.substring(0, 2).toInt(16); val g = h.substring(2, 4).toInt(16); val b = h.substring(4, 6).toInt(16)
            return (0.299 * r + 0.587 * g + 0.114 * b) > 150
        }
        fun isDark(c: String) = !isLight(c)
    }
}

internal object PortalCss {
    fun vars(l: Look) = ":root{--bg0:${l.p.bg0};--surface:${l.surface};--text:${l.text};--muted:${l.muted};--line:${l.line};--field:${l.field};" +
        "--accent:${l.p.accent};--accent2:${l.p.accent2};--on:${l.p.onAccent};--ring:${Html.rgba(l.p.accent, .2)};--glow:${Html.rgba(l.p.accent, .6)};" +
        "--hero:${l.p.hero};--hero2:${l.p.heroMuted};--shadow:${l.shadow};--r:${l.s.radius}px;--font:${l.s.font.css};--tfont:${l.s.titleFont.css};" +
        "--err-bg:${l.errBg};--err:${l.err}}"

    const val BASE = """*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}
html{min-height:100%;background-color:var(--bg0)}
body{min-height:100vh;font-family:var(--font);font-size:15px;line-height:1.45;color:var(--text);-webkit-font-smoothing:antialiased;-moz-osx-font-smoothing:grayscale;-webkit-text-size-adjust:100%;overflow-x:hidden}
input,button{font-family:inherit;color:inherit}
a{color:inherit}
.bg{position:fixed;top:0;left:0;right:0;bottom:0;z-index:0;overflow:hidden;pointer-events:none}
.page{position:relative;z-index:1;min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:34px 16px 20px}
.card{position:relative;width:100%;max-width:410px;background:var(--surface);color:var(--text);border-radius:var(--r);padding:28px 22px 22px;box-shadow:var(--shadow)}
.glass{-webkit-backdrop-filter:blur(16px) saturate(1.5);backdrop-filter:blur(16px) saturate(1.5);border:1px solid rgba(255,255,255,.24)}
.logo{display:flex;align-items:center;justify-content:center;flex:none;width:66px;height:66px;border-radius:21px;background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);box-shadow:0 14px 30px -12px var(--glow);font:800 25px/1 var(--tfont);letter-spacing:-.02em}
.logo svg{width:32px;height:32px}
h1{font-family:var(--tfont);font-size:26px;font-size:clamp(22px,7vw,30px);line-height:1.12;font-weight:800;letter-spacing:-.02em;word-wrap:break-word;overflow-wrap:break-word}
.msg{margin-top:6px;color:var(--muted);font-size:15px}
.i{display:inline-block;flex:none;width:18px;height:18px;vertical-align:-3px}
form.login{margin-top:20px;text-align:left}
.f{position:relative;margin-bottom:12px}
.f label{display:block;margin:0 0 7px 2px;font-size:11.5px;font-weight:800;letter-spacing:.09em;text-transform:uppercase;color:var(--muted)}
.f label em{font-style:normal;font-weight:600;letter-spacing:0;text-transform:none}
.f input{display:block;width:100%;height:56px;padding:0 16px;border:2px solid var(--line);border-radius:calc(var(--r) * .62);background:var(--field);color:var(--text);font-size:18px;font-weight:700;letter-spacing:.03em;outline:none;-webkit-appearance:none;appearance:none;transition:border-color .2s,box-shadow .2s}
.f input::-webkit-input-placeholder{color:var(--muted);opacity:.65;font-weight:600;letter-spacing:.01em;font-family:var(--font);font-size:16px}
.f input::placeholder{color:var(--muted);opacity:.65;font-weight:600;letter-spacing:.01em;font-family:var(--font);font-size:16px}
.f input:focus{border-color:var(--accent);box-shadow:0 0 0 4px var(--ring)}
.f.code input{text-align:center;font-size:22px;letter-spacing:.18em;font-family:ui-monospace,'SF Mono',Menlo,Consolas,'Roboto Mono',monospace}
.f.pw input{padding-right:54px}
.eye{position:absolute;right:8px;bottom:8px;display:flex;align-items:center;justify-content:center;width:40px;height:40px;border:0;border-radius:12px;background:transparent;color:var(--muted);cursor:pointer}
.eye .i{width:20px;height:20px}.eye .eye2,.eye.on .eye1{display:none}.eye.on .eye2{display:inline-block}
.btn{position:relative;display:flex;align-items:center;justify-content:center;width:100%;height:56px;margin-top:4px;border:0;border-radius:calc(var(--r) * .62);background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);font-size:17px;font-weight:800;letter-spacing:.01em;text-decoration:none;cursor:pointer;box-shadow:0 16px 32px -14px var(--glow);transition:transform .15s}
.btn:active{transform:scale(.985)}
.btn .i{width:20px;height:20px;margin-left:10px}
.btn.busy{pointer-events:none}.btn.busy>*{visibility:hidden}
.btn.busy:after{content:"";position:absolute;left:50%;top:50%;width:22px;height:22px;margin:-11px 0 0 -11px;border:3px solid rgba(255,255,255,.35);border-top-color:#fff;border-radius:50%;animation:spin .8s linear infinite}
.btn.ghost{background:transparent;color:var(--text);border:2px solid var(--line);box-shadow:none}
.btn.ghost .i{margin:0 10px 0 0}
@keyframes spin{to{transform:rotate(360deg)}}
.err{display:flex;align-items:flex-start;margin:0 0 14px;padding:12px 14px;border-radius:14px;background:var(--err-bg);color:var(--err);font-size:14px;font-weight:600;line-height:1.35;text-align:left}
.err .i{margin:0 8px 0 0}
.trial{display:block;margin-top:14px;text-align:center;font-weight:800;color:var(--accent);text-decoration:none}
.mem{display:flex;align-items:center;margin:2px 0 14px 2px;font-size:14px;color:var(--muted);cursor:pointer}
.mem input{width:18px;height:18px;margin-right:9px;accent-color:var(--accent)}
.sec{margin-top:24px;text-align:left}
.sec>h2{display:flex;align-items:center;margin-bottom:11px;font-size:11.5px;font-weight:800;letter-spacing:.12em;text-transform:uppercase;color:var(--muted)}
.sec>h2:after{content:"";flex:1;height:1px;margin-left:10px;background:var(--line)}
.tag{display:inline-block;padding:3px 8px;border-radius:99px;background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);font-size:10px;font-weight:800;letter-spacing:.05em;text-transform:uppercase;line-height:1.2;vertical-align:2px;white-space:nowrap}
.info ul{list-style:none}
.info li{display:flex;align-items:flex-start;padding:9px 0;border-top:1px solid var(--line);font-size:14.5px}
.info li:first-child{border-top:0;padding-top:2px}
.info .i{margin:1px 10px 0 0;color:var(--accent)}
.buy{margin-top:18px;text-align:center;font-size:14px;color:var(--muted)}
.buy a{color:var(--accent);font-weight:800;text-decoration:none;white-space:nowrap}
.buy2 .row{display:flex}
.buy2 a.c{flex:1;display:flex;align-items:center;justify-content:center;height:50px;border-radius:calc(var(--r) * .55);font-weight:800;font-size:15px;text-decoration:none}
.buy2 a.c+a.c{margin-left:10px}
.buy2 .call{background:var(--field);border:2px solid var(--line);color:var(--text)}
.buy2 .wa{background:#25D366;color:#fff;box-shadow:0 12px 24px -14px rgba(37,211,102,.9)}
.buy2 a.c .i{width:20px;height:20px;margin-right:8px}
.buy2 .num{margin-top:9px;text-align:center;font-size:13px;color:var(--muted);letter-spacing:.02em}
.steps ol{display:flex;list-style:none}
.steps li{flex:1;padding:0 4px;text-align:center;font-size:12.5px;font-weight:600;line-height:1.3;color:var(--muted)}
.steps li i{display:flex;align-items:center;justify-content:center;width:34px;height:34px;margin:0 auto 8px;border-radius:50%;background:var(--ring);color:var(--accent);font-style:normal;font-weight:900;font-size:15px}
.faq details{border-top:1px solid var(--line)}
.faq details:first-of-type{border-top:0}
.faq summary{display:flex;align-items:center;justify-content:space-between;padding:12px 2px;font-weight:700;font-size:14.5px;list-style:none;cursor:pointer}
.faq summary::-webkit-details-marker{display:none}
.faq summary:after{content:"+";margin-left:12px;font-size:20px;font-weight:400;line-height:1;color:var(--accent)}
.faq details[open] summary:after{content:"\2013"}
.faq p{padding:0 2px 13px;color:var(--muted);font-size:14px}
.foot{display:flex;align-items:center;justify-content:center;flex-wrap:wrap;margin-top:18px;font-size:12px;color:var(--hero2);text-align:center}
.foot .i{width:14px;height:14px;margin-right:5px}
.lang{display:inline-flex;padding:3px;border-radius:99px;background:var(--field);border:1px solid var(--line);font-size:12px;font-weight:800;line-height:1}
.lang b{padding:6px 10px;border-radius:99px;color:var(--muted);cursor:pointer}
.lang b.on{background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on)}
@keyframes rise{from{opacity:0;transform:translateY(18px)}to{opacity:1;transform:none}}
@media (prefers-reduced-motion:reduce){*,*:before,*:after{animation:none!important;transition:none!important}}
"""

    const val MOTION = """.in{animation:rise .7s cubic-bezier(.2,.8,.2,1) both}.d1{animation-delay:.08s}.d2{animation-delay:.16s}.d3{animation-delay:.24s}"""

    fun plans(style: PlanStyle) = when (style) {
        PlanStyle.LIST -> """.plist{border:1px solid var(--line);border-radius:calc(var(--r) * .7);overflow:hidden;background:var(--field)}
.prow{display:flex;align-items:center;padding:13px 16px;border-top:1px solid var(--line)}
.prow:first-child{border-top:0}
.prow .d{flex:1;font-weight:800}
.prow .d .tag{margin-left:6px}
.prow .s{display:block;margin-top:1px;font-size:12px;font-weight:600;color:var(--muted)}
.prow .p{margin-left:12px;font-weight:900;font-size:16px;color:var(--accent);white-space:nowrap}
.prow.hot{background:var(--ring)}"""
        PlanStyle.CARDS -> """.pgrid{display:flex;flex-wrap:wrap;margin:-5px}
.pc{position:relative;flex:1 1 40%;min-width:128px;margin:5px;padding:16px 10px 14px;border-radius:calc(var(--r) * .7);background:var(--field);border:1.5px solid var(--line);text-align:center}
.pc .d{font-weight:800;font-size:14.5px}
.pc .p{margin-top:3px;font-size:21px;font-weight:900;letter-spacing:-.01em;color:var(--accent);white-space:nowrap}
.pc .s{margin-top:3px;font-size:11.5px;font-weight:600;color:var(--muted)}
.pc.hot{border-color:var(--accent);box-shadow:0 14px 28px -18px var(--glow)}
.pc .tag{position:absolute;top:-9px;left:50%;transform:translateX(-50%)}"""
        PlanStyle.PILLS -> """.pills{display:flex;flex-wrap:wrap;margin:-4px}
.pill{display:flex;align-items:center;margin:4px;padding:10px 14px;border-radius:99px;border:1.5px solid var(--line);background:var(--field);font-weight:700;font-size:14px;white-space:nowrap}
.pill b{margin-left:8px;color:var(--accent);font-weight:900}
.pill.hot{border-color:var(--accent);background:var(--ring)}"""
        PlanStyle.STUBS -> """.st{display:flex;align-items:stretch;margin-bottom:9px;border-radius:14px;overflow:hidden;background:var(--field);border:1.5px solid var(--line)}
.st .l{flex:1;padding:11px 14px;min-width:0}
.st .l b{display:block;font-size:15px;font-weight:800}
.st .l .tag{margin-left:6px}
.st .l .s{display:block;margin-top:1px;font-size:12px;font-weight:600;color:var(--muted)}
.st .r{position:relative;display:flex;align-items:center;padding:0 16px 0 18px;background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);font-weight:900;font-size:16px;white-space:nowrap}
.st .r:before{content:"";position:absolute;left:-1px;top:6px;bottom:6px;border-left:2px dashed rgba(255,255,255,.55)}
.st.hot{border-color:var(--accent)}"""
        PlanStyle.TABLE -> """.ptab{width:100%;border-collapse:collapse;font-size:14.5px}
.ptab th{padding:0 6px 8px;font-size:11px;font-weight:800;letter-spacing:.1em;text-transform:uppercase;color:var(--muted);text-align:left}
.ptab td{padding:12px 6px;border-top:1px solid var(--line);font-weight:700}
.ptab td.s{font-weight:600;color:var(--muted);font-size:13px}
.ptab th:last-child,.ptab td:last-child{text-align:right}
.ptab td:last-child{font-weight:900;color:var(--accent);white-space:nowrap}
.ptab tr.hot td{background:var(--ring)}
.ptab tr.hot td:first-child{border-radius:10px 0 0 10px}.ptab tr.hot td:last-child{border-radius:0 10px 10px 0}"""
    }

    fun layout(l: Layout) = when (l) {
        Layout.CENTER -> """.L-center .card{margin-top:40px;padding-top:52px;text-align:center}
.L-center .card>.logo{position:absolute;left:50%;top:-34px;margin-left:-34px;width:68px;height:68px}"""
        Layout.BANNER -> """.L-banner{justify-content:flex-start;padding:0}
.L-banner .hero{display:flex;align-items:center;width:100%;max-width:520px;padding:46px 22px 78px;color:var(--hero);text-align:left}
.L-banner .hero .logo{margin-right:16px}
.L-banner .hero .msg{color:var(--hero2)}
.L-banner .sheet{position:relative;flex:1;width:100%;max-width:520px;margin-top:-46px;padding:26px 22px 22px;background:var(--surface);color:var(--text);border-radius:30px 30px 0 0;box-shadow:0 -18px 50px -24px rgba(0,0,0,.45)}
.L-banner .sheet form.login{margin-top:4px}
.L-banner .foot{color:var(--muted)}
@media (min-width:560px){.L-banner .sheet{flex:none;margin-bottom:30px;border-radius:30px}}"""
        Layout.SPLIT -> """.L-split .wrap{width:100%;max-width:410px}
.L-split .side{margin:0 6px 22px;color:var(--hero);text-align:left}
.L-split .side .logo{margin-bottom:18px}
.L-split .side h1{font-size:34px;font-size:clamp(30px,10vw,44px);letter-spacing:-.03em}
.L-split .side .msg{color:var(--hero2);font-size:16px}
.L-split .ticks{list-style:none;margin-top:14px}
.L-split .ticks li{display:flex;align-items:center;margin-top:7px;font-size:14px;font-weight:700}
.L-split .ticks .i{margin-right:8px}
@media (min-width:860px){.L-split .wrap{display:flex;align-items:center;max-width:920px}.L-split .side{flex:1;margin:0 56px 0 0}.L-split .card{flex:0 0 410px}}"""
        Layout.TICKET -> """.L-ticket .tk{position:relative;width:100%;max-width:400px;-webkit-filter:drop-shadow(0 28px 34px rgba(0,0,0,.38));filter:drop-shadow(0 28px 34px rgba(0,0,0,.38))}
.L-ticket .stub{padding:28px 22px 24px;border-radius:var(--r) var(--r) 0 0;background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);text-align:center}
.L-ticket .stub .logo{margin:0 auto 14px;background:rgba(255,255,255,.16);border:1px solid rgba(255,255,255,.4);box-shadow:none}
.L-ticket .stub .msg{color:rgba(255,255,255,.86)}
.L-ticket .cut{position:relative;height:26px;background:radial-gradient(circle at 0 50%,transparent 12px,var(--surface) 12.5px) left/51% 100% no-repeat,radial-gradient(circle at 100% 50%,transparent 12px,var(--surface) 12.5px) right/51% 100% no-repeat}
.L-ticket .cut:after{content:"";position:absolute;left:22px;right:22px;top:12px;border-top:2px dashed var(--line)}
.L-ticket .body{padding:4px 22px 22px;background:var(--surface);color:var(--text);border-radius:0 0 var(--r) var(--r)}
.L-ticket .body form.login{margin-top:6px}"""
        Layout.MINIMAL -> """.L-min .min{width:100%;max-width:420px;text-align:left}
.L-min .logo{width:54px;height:54px;border-radius:17px;margin-bottom:28px}
.L-min h1{font-size:40px;font-size:clamp(34px,11vw,50px);letter-spacing:-.04em;line-height:1.02}
.L-min .msg{font-size:16px;margin-top:10px}
.L-min .f input{height:60px;padding:0 2px;border-width:0 0 2px;border-radius:0;background:transparent;text-align:left}
.L-min .f input:focus{box-shadow:none}
.L-min .f.code input{text-align:left}
.L-min .foot{color:var(--muted)}"""
        Layout.SCENE -> """.L-scene{justify-content:flex-start;padding-top:13vh}
.L-scene .hero3{width:100%;max-width:410px;padding:0 8px 26px;text-align:center;color:var(--hero)}
.L-scene .hero3 .logo{width:74px;height:74px;margin:0 auto 16px;border-radius:24px;text-shadow:none}
.L-scene .hero3 .logo svg{width:36px;height:36px}
.L-scene .hero3 h1{font-size:32px;font-size:clamp(30px,9.5vw,42px);letter-spacing:-.03em}
.L-scene .hero3 .msg{color:var(--hero2);font-size:16px}
.L-scene .card.more{margin-top:14px}
.L-scene form.login{margin-top:0}
.L-scene .more>.sec:first-child{margin-top:0}"""
        Layout.TABS -> """.L-tabs .card{padding:22px 20px 20px}
.L-tabs .top{display:flex;align-items:center;text-align:left}
.L-tabs .top .logo{width:54px;height:54px;border-radius:17px;margin-right:13px}
.L-tabs .top .tt{flex:1;min-width:0}
.L-tabs .top h1{font-size:21px;font-size:clamp(19px,5.6vw,23px)}
.L-tabs .top .msg{margin-top:2px;font-size:13px}
.L-tabs .top .lang{margin-left:8px;align-self:flex-start}
.tb{display:none}
.tabs{display:flex;margin:18px 0 4px;padding:4px;border-radius:16px;background:var(--field);border:1px solid var(--line)}
.tabs label{flex:1;padding:10px 4px;border-radius:12px;text-align:center;font-weight:800;font-size:13.5px;color:var(--muted);cursor:pointer}
#tb1:checked~.tabs label[for=tb1],#tb2:checked~.tabs label[for=tb2],#tb3:checked~.tabs label[for=tb3]{background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);box-shadow:0 8px 18px -10px var(--glow)}
.pn{display:none}
#tb1:checked~.pn1,#tb2:checked~.pn2,#tb3:checked~.pn3{display:block;animation:rise .35s both}
.pn .sec:first-child{margin-top:16px}
.seeprices{display:flex;align-items:center;justify-content:space-between;margin-top:14px;padding:12px 14px;border-radius:14px;background:var(--ring);color:var(--text);font-weight:700;font-size:14px;cursor:pointer}
.seeprices b{color:var(--accent);font-weight:900}"""
        Layout.DASH -> """.ticker{position:fixed;top:0;left:0;right:0;z-index:5;height:34px;overflow:hidden;background:rgba(0,0,0,.34);-webkit-backdrop-filter:blur(12px);backdrop-filter:blur(12px);border-bottom:1px solid rgba(255,255,255,.12);color:#fff;font-size:12.5px;font-weight:700;letter-spacing:.02em;white-space:nowrap}
.ticker .tk{display:inline-block;padding-left:100%;line-height:34px;animation:marquee 26s linear infinite}
@keyframes marquee{to{transform:translateX(-100%)}}
.L-dash{justify-content:flex-start;padding-top:62px}
.L-dash>.lang{position:absolute;top:46px;right:14px;z-index:3}
.L-dash .hero5{width:100%;max-width:440px;padding:22px 8px 26px;text-align:center;color:var(--hero)}
.L-dash .hero5 .logo{width:86px;height:86px;margin:0 auto 18px;border-radius:28px;font-size:32px}
.L-dash .hero5 .logo svg{width:42px;height:42px}
.L-dash .hero5 h1{font-size:34px;font-size:clamp(30px,9.5vw,42px);letter-spacing:-.03em}
.L-dash .hero5 .msg{color:var(--hero2);font-size:16px}
.L-dash .card{max-width:440px}
.L-dash .card.more{margin-top:16px}
.L-dash .band{width:100%;max-width:440px;margin-top:20px}
.L-dash .band>h2{margin:0 4px 10px;font-size:11.5px;font-weight:800;letter-spacing:.12em;text-transform:uppercase;color:var(--hero2)}
.carousel{display:flex;overflow-x:auto;margin:0 -16px;padding:10px 16px 14px;scroll-snap-type:x mandatory;-webkit-overflow-scrolling:touch}
.carousel::-webkit-scrollbar{display:none}
.carousel .pc{position:relative;flex:0 0 150px;margin-right:10px;padding:18px 12px 16px;border-radius:calc(var(--r) * .8);background:var(--surface);color:var(--text);border:1px solid var(--line);text-align:center;scroll-snap-align:start;box-shadow:var(--shadow)}
.carousel .pc .d{font-weight:800;font-size:15px}
.carousel .pc .p{margin-top:4px;font-size:22px;font-weight:900;color:var(--accent);white-space:nowrap}
.carousel .pc .s{margin-top:4px;font-size:11.5px;color:var(--muted);font-weight:600}
.carousel .pc .tag{position:absolute;top:-9px;left:50%;transform:translateX(-50%)}
.carousel .pc.hot{border-color:var(--accent)}"""
    }

    const val PAGES = """.solo{text-align:center}
.ok{display:flex;align-items:center;justify-content:center;width:78px;height:78px;margin:0 auto 16px;border-radius:50%;background:linear-gradient(135deg,var(--accent),var(--accent2));color:var(--on);box-shadow:0 16px 36px -12px var(--glow)}
.ok .i{width:38px;height:38px}
.ok.pop{animation:pop .7s cubic-bezier(.2,1.4,.3,1) both}
.ok.warn{background:linear-gradient(135deg,#f97316,#dc2626)}
@keyframes pop{from{transform:scale(.3);opacity:0}}
.draw path{stroke-dasharray:30;stroke-dashoffset:30;animation:draw .55s .35s forwards}
@keyframes draw{to{stroke-dashoffset:0}}
.user{display:inline-flex;align-items:center;margin-top:14px;padding:7px 14px;border-radius:99px;background:var(--field);border:1px solid var(--line);font-weight:800;letter-spacing:.08em;font-family:ui-monospace,Menlo,Consolas,'Roboto Mono',monospace}
.big{margin-top:18px;padding:16px;border-radius:calc(var(--r) * .7);background:var(--ring)}
.big small,.ring small{display:block;font-size:11.5px;font-weight:800;letter-spacing:.1em;text-transform:uppercase;color:var(--muted)}
.big b{display:block;margin-top:4px;font-size:28px;font-weight:900;color:var(--accent)}
.stats{display:flex;flex-wrap:wrap;margin:12px -5px 18px}
.stats>div{flex:1 1 40%;margin:5px;padding:12px 13px;border-radius:14px;background:var(--field);border:1px solid var(--line);text-align:left}
.stats small{display:flex;align-items:center;font-size:11.5px;font-weight:700;color:var(--muted)}
.stats small .i{width:14px;height:14px;margin-right:5px}
.stats b{display:block;margin-top:3px;font-size:17px;font-weight:800}
.ring{position:relative;width:200px;height:200px;margin:16px auto 6px}
.ring svg{width:100%;height:100%;transform:rotate(-90deg)}
.ring circle{fill:none;stroke-width:10}
.ring .rt{stroke:var(--line)}
.ring .rv{stroke-linecap:round;stroke-dasharray:301.6;stroke-dashoffset:0;transition:stroke-dashoffset 1s linear}
.ring .rc{position:absolute;top:0;left:0;right:0;bottom:0;display:flex;flex-direction:column;align-items:center;justify-content:center}
.ring b{margin-top:6px;font-size:21px;font-weight:900;letter-spacing:-.01em}
.wait{margin-top:12px;font-size:13px;color:var(--muted)}
.wait:before{content:"";display:inline-block;width:12px;height:12px;margin-right:8px;border:2px solid var(--line);border-top-color:var(--accent);border-radius:50%;vertical-align:-2px;animation:spin .8s linear infinite}"""
}
