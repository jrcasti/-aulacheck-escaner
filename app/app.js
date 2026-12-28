'use strict';
// Store only the base deployment URL. Never store credentials, evaluation data or tokens.
const KEY='aulacheck_android_portal_v1';
const validPortal=s=>typeof s==='string'&&/^https:\/\/script\.google\.com\/macros\/s\/[A-Za-z0-9_-]{15,250}\/exec$/.test(s);
const $=id=>document.getElementById(id);
const allowed=new Set(['home','scan','create','tickets','project','results','students','calendar']);
function portalTarget(url,screen='home'){
 if(!validPortal(url)||!allowed.has(screen))return '';
 const t=new URL(url);t.searchParams.set('mobile','1');t.searchParams.set('screen',screen);return t.href;
}
function storedPortal(){try{const raw=localStorage.getItem(KEY)||'';return validPortal(raw)?raw:'';}catch(_){return '';}}
let portal=storedPortal(),installPrompt=null;
function showSetup(candidate=''){
 $('setup').hidden=false;$('cancelSetup').hidden=!portal;
 $('portalUrl').value=candidate||portal;
 $('setupMessage').textContent='';
}
function render(){
 $('setup').hidden=!!portal;
 $('openPortal').hidden=!portal;$('actions').hidden=!portal;
 $('status').textContent=!navigator.onLine?'Sin conexión. El menú está disponible; el portal requiere Internet.':portal?'Portal configurado. Utiliza tu cuenta de AulaCheck.':'Conecta tu portal para comenzar.';
 if(portal){
  $('openPortal').href=portalTarget(portal);
  document.querySelectorAll('[data-screen]').forEach(el=>{el.href=portalTarget(portal,el.dataset.screen);el.rel='noopener noreferrer';});
 }else{$('openPortal').removeAttribute('href');document.querySelectorAll('[data-screen]').forEach(el=>el.removeAttribute('href'));}
}
function importedPortal(){
 let value='';
 try{const h=new URLSearchParams(location.hash.slice(1));value=h.get('portal')||'';if(location.hash)history.replaceState(null,'',location.pathname+location.search);}catch(_){}
 return validPortal(value)?value:'';
}
render();
const candidate=importedPortal();
if(candidate&&candidate!==portal){showSetup(candidate);$('setupMessage').textContent='Confirma que el enlace proviene de tu administrador.';}
$('settings').addEventListener('click',()=>showSetup());
$('cancelSetup').addEventListener('click',()=>{render();});
$('setupForm').addEventListener('submit',e=>{
 e.preventDefault();const next=$('portalUrl').value.trim();
 if(!validPortal(next)){$('setupMessage').textContent='Usa el enlace exacto de Google Apps Script que termina en /exec, sin parámetros adicionales.';return;}
 portal=next;
 let saved=true;try{localStorage.setItem(KEY,portal);}catch(_){saved=false;}
 render();if(!saved)$('status').textContent='Portal configurado por ahora; el navegador no permite guardar la configuración.';$('openPortal').focus();
});
window.addEventListener('offline',()=>render());window.addEventListener('online',()=>render());
function installed(){
 const standalone=window.matchMedia('(display-mode: standalone)').matches;
 if(standalone){$('installButton').hidden=true;$('installHelp').textContent='AulaCheck está abierto como aplicación instalada.';}
}
window.addEventListener('beforeinstallprompt',e=>{
 e.preventDefault();installPrompt=e;$('installButton').hidden=false;$('installHelp').textContent='Añade AulaCheck a tu pantalla principal para abrirlo como una app.';
});
$('installButton').addEventListener('click',async()=>{
 if(!installPrompt)return;
 const p=installPrompt;installPrompt=null;$('installButton').hidden=true;
 try{await p.prompt();const result=await p.userChoice;if(result?.outcome==='accepted')$('installHelp').textContent='AulaCheck se está añadiendo a tu pantalla principal.';else $('installHelp').textContent='Puedes instalarla después desde el menú de Chrome.';}catch(_){$('installHelp').textContent='Usa el menú de Chrome para añadirla a la pantalla principal.';}
});
window.addEventListener('appinstalled',()=>{installPrompt=null;$('installButton').hidden=true;$('installHelp').textContent='AulaCheck se instaló. Puedes abrirlo desde tu pantalla principal.';});
installed();
if('serviceWorker' in navigator&&location.protocol==='https:')navigator.serviceWorker.register('./sw.js',{scope:'./'}).catch(()=>{});
