package com.wifizone.mikhmon.advanced.portals

/**
 * Scripts des pages (sans « $ » : RouterOS remplace « $(…) » partout dans ses pages). Le MD5 est intégré : la page
 * marche même si md5.js a disparu du routeur.
 */
internal object PortalJs {
    /** MD5 sur une chaîne d'octets (comme md5.js de RouterOS : code CHAP avec octets échappés en octal). */
    const val MD5 = "function hexMD5(s){var k=[],r=[7,12,17,22,5,9,14,20,4,11,16,23,6,10,15,21],h=[1732584193,-271733879,-1732584194,271733878]," +
        "n=s.length,w=[],i,j,a,b,c,d,f,g,t,x,q,L;for(i=0;i<64;i++)k[i]=Math.floor(Math.abs(Math.sin(i+1))*4294967296)|0;" +
        "for(i=0;i<n;i++)w[i>>2]|=(s.charCodeAt(i)&255)<<(i%4*8);w[n>>2]|=128<<(n%4*8);L=((n+8>>6)+1)*16;for(i=0;i<L;i++)w[i]|=0;w[L-2]=n*8;" +
        "for(i=0;i<L;i+=16){a=h[0];b=h[1];c=h[2];d=h[3];for(j=0;j<64;j++){if(j<16){f=b&c|~b&d;g=j}else if(j<32){f=d&b|~d&c;g=(5*j+1)%16}" +
        "else if(j<48){f=b^c^d;g=(3*j+5)%16}else{f=c^(b|~d);g=7*j%16}t=d;d=c;c=b;x=a+f+k[j]+w[i+g]|0;q=r[(j>>4)*4+j%4];b=b+(x<<q|x>>>32-q)|0;a=t}" +
        "h[0]=h[0]+a|0;h[1]=h[1]+b|0;h[2]=h[2]+c|0;h[3]=h[3]+d|0}t='';for(i=0;i<16;i++)t+=((h[i>>2]>>>i%4*8&255)+256).toString(16).slice(1);return t}"

    /** Connexion : code seul (mot de passe = code), identifiant + mot de passe, ou les deux ; CHAP si le routeur le demande. */
    fun login(mode: PortalMode): String {
        val m = when (mode) { PortalMode.CODE -> "code"; PortalMode.USER_PASS -> "up"; PortalMode.SMART -> "smart" }
        return """var M='$m';
function doLogin(){var f=document.login,u=f.username.value.replace(/^\s+|\s+${'$'}/g,''),p=f.password?f.password.value:'',b=document.getElementById('go');
if(!u){f.username.focus();return false}if(M=='code'||(M=='smart'&&!p))p=u;f.username.value=u;if(b)b.className+=' busy';
try{if(f.mem){if(f.mem.checked)localStorage.setItem('wz.code',u);else localStorage.removeItem('wz.code')}}catch(e){}
$(if chap-id)
document.sendin.username.value=u;document.sendin.password.value=hexMD5('$(chap-id)'+p+'$(chap-challenge)');document.sendin.submit();return false;
$(endif)
if(f.password)f.password.value=p;return true}
function eye(b){var i=document.getElementById('p');if(!i)return false;var s=i.type=='password';i.type=s?'text':'password';b.className=s?'eye on':'eye';return false}
window.onpageshow=function(){var b=document.getElementById('go');if(b)b.className=b.className.replace(' busy','')};
(function(){try{var f=document.login,c=localStorage.getItem('wz.code');if(f&&f.mem&&c&&!f.username.value){f.username.value=c;f.mem.checked=true}}catch(e){}})();
"""
    }

    /** Français / anglais : les textes portent data-en (et data-enph pour les champs). */
    const val LANG = "function lang(l){var e=document.querySelectorAll('[data-en]'),i,x;for(i=0;i<e.length;i++){x=e[i];" +
        "if(x.getAttribute('data-fr')===null)x.setAttribute('data-fr',x.textContent);x.textContent=l=='en'?x.getAttribute('data-en'):x.getAttribute('data-fr')}" +
        "e=document.querySelectorAll('[data-enph]');for(i=0;i<e.length;i++){x=e[i];if(x.getAttribute('data-frph')===null)x.setAttribute('data-frph',x.getAttribute('placeholder')||'');" +
        "x.setAttribute('placeholder',l=='en'?x.getAttribute('data-enph'):x.getAttribute('data-frph'))}document.documentElement.lang=l;" +
        "e=document.querySelectorAll('.lang b');for(i=0;i<e.length;i++)e[i].className=e[i].getAttribute('data-l')==l?'on':'';" +
        "try{localStorage.setItem('wz.lang',l)}catch(z){}return false}" +
        "(function(){var l=null;try{l=localStorage.getItem('wz.lang')}catch(e){}if(!l&&/^en/i.test(navigator.language||''))l='en';if(l=='en')lang('en')})();"

    /** Tableau de bord : anneau du temps restant et compte à rebours. */
    const val RING = "function secs(t){t=String(t||'');var s=0,a,r=/(\\d+)([wdhms])/g,k={w:604800,d:86400,h:3600,m:60,s:1};while((a=r.exec(t)))s+=a[1]*k[a[2]];" +
        "a=t.match(/(\\d+):(\\d+):(\\d+)/);if(a)s+=a[1]*3600+a[2]*60+a[3]*1;return s}" +
        "function fmt(s){var d=Math.floor(s/86400),h=Math.floor(s%86400/3600),m=Math.floor(s%3600/60),x=Math.floor(s%60);function z(n){return(n<10?'0':'')+n}" +
        "return(d?d+' j ':'')+(d||h?h+' h ':'')+z(m)+' min '+(d?'':z(x)+' s')}" +
        "(function(){var e=document.getElementById('ring');if(!e)return;var l=secs(e.getAttribute('data-left')),u=secs(e.getAttribute('data-used'));if(!l)return;" +
        "var c=e.querySelector('.rv'),t=document.getElementById('left'),t0=Date.now();function draw(){var left=Math.max(0,l-(Date.now()-t0)/1000);" +
        "if(c)c.style.strokeDashoffset=(301.6*(1-left/(l+u))).toFixed(1);if(t)t.textContent=fmt(left)}draw();setInterval(draw,1000)})();"
}
