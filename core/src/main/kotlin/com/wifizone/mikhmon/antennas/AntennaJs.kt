package com.wifizone.mikhmon.antennas

/**
 * Scripts injectés dans l'interface web d'une antenne (navigateur de l'application) : connexion avec les identifiants
 * d'usine ou ceux de l'étiquette, puis remplissage des champs (nom du Wi-Fi, mot de passe, mode). L'utilisateur garde
 * la main : il vérifie et appuie sur « Enregistrer » dans l'antenne.
 */
object AntennaJs {
    /** Chaîne JavaScript entre apostrophes. */
    fun str(s: String): String = buildString {
        append('\'')
        for (c in s) when (c) {
            '\\' -> append("\\\\"); '\'' -> append("\\'"); '\n' -> append("\\n"); '\r' -> append("\\r")
            '<' -> append("\\x3c"); '>' -> append("\\x3e"); ' ' -> append("\\u2028"); ' ' -> append("\\u2029")
            else -> append(c)
        }
        append('\'')
    }

    private fun arr(l: List<String>) = l.joinToString(",", "[", "]") { str(it) }

    /** Texte → motif d'expression régulière JavaScript (caractères spéciaux échappés). */
    fun jsEscape(s: String) = s.replace(Regex("""[.*+?^${'$'}{}()|\[\]\\/]""")) { "\\" + it.value }

    /** Fonctions communes : visibilité, libellé d'un champ, saisie compatible avec les interfaces modernes, cadres. */
    private const val LIB = """function vis(e){try{var r=e.getBoundingClientRect(),s=e.ownerDocument.defaultView.getComputedStyle(e);return r.width>0&&r.height>0&&s.visibility!='hidden'&&s.display!='none'}catch(x){return true}}
function ctx(e){var tr=e.closest?e.closest('tr'):null;if(tr&&tr.textContent.length<300)return tr.textContent;var ps=e.previousElementSibling;if(ps&&ps.textContent&&ps.textContent.trim().length<60)return ps.textContent;var p=e.parentElement;if(p){var own='';for(var n=p.firstChild;n;n=n.nextSibling){if(n.nodeType==3)own+=n.textContent;else if(n!==e&&n.tagName=='LABEL')own+=n.textContent}if(own.trim())return own;var pp=p.previousElementSibling;if(pp&&pp.textContent.trim().length<60)return pp.textContent}return ''}
function lab(e){var t=[e.name,e.id,e.placeholder,e.getAttribute('aria-label'),e.title,e.className].join(' ');try{if(e.id){var l=e.ownerDocument.querySelector('label[for="'+e.id+'"]');if(l)t+=' '+l.textContent}}catch(x){}return (t+' '+ctx(e)).toLowerCase()}
function setv(e,v){try{var w=e.ownerDocument.defaultView;var pr=e.tagName=='SELECT'?w.HTMLSelectElement.prototype:w.HTMLInputElement.prototype;Object.getOwnPropertyDescriptor(pr,'value').set.call(e,v)}catch(x){e.value=v}
['input','change','keyup','blur'].forEach(function(k){try{e.dispatchEvent(new Event(k,{bubbles:true}))}catch(x){}})}
function docs(d,acc){acc.push(d);var f=d.querySelectorAll('iframe,frame');for(var i=0;i<f.length;i++){try{if(f[i].contentDocument)docs(f[i].contentDocument,acc)}catch(x){}}return acc}"""

    /**
     * Page actuelle : champs mot de passe visibles, champ identifiant, page de réglages Wi-Fi (champ SSID ou mot de passe
     * Wi-Fi : ce n'est pas une page de connexion), titre.
     */
    val INSPECT = "(function(){$LIB\nvar n=0,u=0,w=0;docs(document,[]).forEach(function(d){var p=[].filter.call(d.querySelectorAll('input[type=password]'),vis);n+=p.length;" +
        "[].filter.call(d.querySelectorAll('input'),vis).forEach(function(e){var t=(e.type||'text').toLowerCase();var l=lab(e);" +
        "if((t=='text'&&/ssid|essid|wi-?fi name|network name|wireless name/.test(l))||(t=='password'&&/wi-?fi|wireless|wpa|psk|pre-?shared|ssid|security key|passphrase/.test(l)))w++});" +
        "if(p.length==1){var f=p[0].form||d;u+=[].filter.call(f.querySelectorAll('input'),function(e){var t=(e.type||'text').toLowerCase();return vis(e)&&(t=='text'||t=='email')}).length}});" +
        "return JSON.stringify({pw:n,user:u>0,wifi:w>0,title:document.title||''})})()"

    /** Connexion : remplit identifiant (si [user] non vide) et mot de passe, puis valide. */
    fun login(user: String, pass: String): String = """(function(u,p){$LIB
var res='';docs(document,[]).forEach(function(d){if(res)return;var pw=[].filter.call(d.querySelectorAll('input[type=password]'),vis);if(pw.length!=1)return;
if(/wi-?fi|wireless|wpa|psk|pre-?shared|ssid|passphrase/.test(lab(pw[0]))){res='wifi';return}
if([].some.call(d.querySelectorAll('input[type=text]'),function(e){return vis(e)&&/ssid|essid|wi-?fi name|network name|wireless name/.test(lab(e))})){res='wifi';return}
var f=pw[0].form||d;var us=[].filter.call(f.querySelectorAll('input'),function(e){var t=(e.type||'text').toLowerCase();return vis(e)&&(t=='text'||t=='email')&&e!==pw[0]});
if(us.length&&u)setv(us[0],u);setv(pw[0],p);
var b=null,cs=f.querySelectorAll('button,input[type=submit],input[type=button],input[type=image],a,div[role=button],span[role=button],div[onclick],span[onclick]');
for(var i=0;i<cs.length;i++){var c=cs[i];if(!vis(c))continue;var s=((c.value||'')+' '+(c.textContent||'')+' '+(c.id||'')+' '+(c.className||'')).toLowerCase();
if(c.type=='submit'||/log ?in|sign ?in|connexion|se connecter|submit|entrer|valider|\bok\b|登录|确定/.test(s)){b=c;break}}
setTimeout(function(){if(b){b.click()}else if(pw[0].form){pw[0].form.submit()}else{['keydown','keypress','keyup'].forEach(function(k){pw[0].dispatchEvent(new KeyboardEvent(k,{key:'Enter',keyCode:13,which:13,bubbles:true}))})}},200);
res=us.length?(u?'user+pass':'pass'):'pass'});return JSON.stringify({login:res=='wifi'?'':res,settings:res=='wifi'})})(${str(user)},${str(pass)})"""

    /** Mots qui désignent chaque mode dans les interfaces (anglais surtout), et ceux à éviter. */
    fun modeWords(m: AntennaMode, brand: AntennaBrand?): Pair<List<String>, List<String>> {
        val own = brand?.modes?.get(m)?.substringBefore(" (")?.trim()?.lowercase()?.let { listOf(jsEscape(it)) } ?: emptyList()
        return when (m) {
            AntennaMode.AP -> own + listOf("access ?point", "\\bap ?mode", "^\\s*ap\\b", "ap-bridge", "point d.acc") to
                listOf("client", "station", "repeat", "wisp", "ptp", "p2mp", "router", "subscriber")
            AntennaMode.PTP_MASTER -> own + listOf("access point ptp", "ptp", "point.to.point", "bridge", "wds", "access ?point", "\\bap\\b") to
                listOf("station", "client", "repeat", "subscriber", "wisp")
            AntennaMode.PTP_SLAVE -> own + listOf("station ptp", "station-bridge", "station", "client", "subscriber") to
                listOf("access ?point", "repeat", "^\\s*ap\\b", "\\bap mode")
            AntennaMode.REPEATER -> own + listOf("universal repeater", "repeat", "extender", "r.p.teur") to emptyList()
            AntennaMode.CLIENT -> own + listOf("station", "client", "subscriber", "wisp", "cpe") to
                listOf("access ?point", "repeat", "^\\s*ap\\b", "\\bap mode", "ptp")
        }
    }

    /**
     * Remplit la page actuelle : nom du Wi-Fi, mot de passe Wi-Fi, mode. Renvoie ce qui a été trouvé
     * (JSON : ssid, key = nombre de champs remplis ; mode = option choisie).
     */
    fun fill(ssid: String, key: String, mode: AntennaMode?, brand: AntennaBrand?): String {
        val (want, avoid) = mode?.let { modeWords(it, brand) } ?: (emptyList<String>() to emptyList())
        val own = mode != null && brand?.modes?.get(mode) != null
        return """(function(cfg){$LIB
var R={ssid:0,key:0,mode:'',frames:0};
function match(o,w){if(!new RegExp(cfg.want[w],'i').test(o))return false;if(w==0&&cfg.own)return true;for(var a=0;a<cfg.avoid.length;a++){if(new RegExp(cfg.avoid[a],'i').test(o))return false}return true}
docs(document,[]).forEach(function(d){R.frames++;var ins=d.querySelectorAll('input');
for(var i=0;i<ins.length;i++){var e=ins[i];var t=(e.type||'text').toLowerCase();if(!vis(e)||e.disabled||e.readOnly)continue;var l=lab(e);
if(cfg.ssid&&t=='text'&&/ssid|essid|network name|wi-?fi name|wireless name|nom du (r.seau|wi)/.test(l)&&!/hid|broadcast|isolat|bssid|remote|upstream|root|scan|mac/.test(l)){setv(e,cfg.ssid);R.ssid++}
else if(cfg.key&&(t=='password'||t=='text')&&/psk|passphrase|pre-?shared|wpa|wireless (key|password)|wi-?fi (key|password)|security key|cl. |\bkey\b|password/.test(l)&&!/admin|login|user|old|current|mgmt|management|radius|eap|confirm/.test(l)){setv(e,cfg.key);R.key++}}
if(cfg.want.length&&!R.mode){var ss=d.querySelectorAll('select');for(var j=0;j<ss.length&&!R.mode;j++){var s=ss[j];if(!vis(s)||s.disabled)continue;
if(!/mode|operation|work|role/.test(lab(s)))continue;for(var w=0;w<cfg.want.length&&!R.mode;w++){for(var k=0;k<s.options.length;k++){var o=s.options[k];if(match(o.text+' '+o.value,w)){if(s.selectedIndex!=k){s.selectedIndex=k;['input','change'].forEach(function(n){s.dispatchEvent(new Event(n,{bubbles:true}))})}R.mode=o.text.trim();break}}}}
if(!R.mode){var rs=d.querySelectorAll('input[type=radio]');for(var w2=0;w2<cfg.want.length&&!R.mode;w2++){for(var q=0;q<rs.length;q++){var r=rs[q];if(r.disabled)continue;var lb=r.id?d.querySelector('label[for="'+r.id+'"]'):null;var lt=lb?lb.textContent:(r.parentElement&&r.parentElement.tagName=='LABEL'?r.parentElement.textContent:ctx(r));var lr=(lt+' '+(r.value||'')).toLowerCase();
if(match(lr,w2)){if(!r.checked)r.click();R.mode=(lt||r.value).trim();break}}}}}});
return JSON.stringify(R)})({ssid:${str(ssid)},key:${str(key)},want:${arr(want)},avoid:${arr(avoid)},own:$own})"""
    }
}
