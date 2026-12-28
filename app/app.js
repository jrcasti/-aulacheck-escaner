'use strict';
// Deployment URL confirmed by the AulaCheck administrator. It is a public login
// endpoint, not a credential. No user inputs, hashes, old settings, or URL
// parameters are allowed to select a different authentication destination.
const PORTAL_URL='https://script.google.com/macros/s/AKfycbzKXlzXj6yxSnrH70erLVWKljR-8Fqc5L7vWOJgHzuPTSSILMnmvAAqnUf5ZILmWCzf/exec';
const $=id=>document.getElementById(id);
const target=new URL(PORTAL_URL);
target.searchParams.set('mobile','1');target.searchParams.set('screen','home');
const portalTarget=target.href;
let installPrompt=null,requestedLaunch=false,launching=false;

function appStart(){
 // Supports both a fresh install with the manifest's new start URL and
 // an existing WebAPK with the previous start URL, as long as it is standalone.
 try{
  const standalone=['standalone','fullscreen','minimal-ui'].some(m=>window.matchMedia('(display-mode: '+m+')').matches);
  const explicit=new URLSearchParams(location.search).get('launch')==='1';
  return standalone||explicit;
 }catch(_){return false;}
}
function removeObsoleteSetup(){
 // Remove only the legacy launcher setting. No scanner records or browser
 // sessions are removed. Ignore old installation links and forged hashes.
 try{localStorage.removeItem('aulacheck_android_portal_v1');}catch(_){}
 try{if(location.hash)history.replaceState(null,'',location.pathname+location.search);}catch(_){}
}
function renderStatus(){
 $('status').textContent=navigator.onLine===false?'Sin conexión. Conéctate a Internet para ingresar.':launching?'Abriendo el acceso seguro de AulaCheck…':'Ingresa al portal seguro de AulaCheck.';
}
function launchPortal(){
 if(launching||navigator.onLine===false){renderStatus();return;}
 launching=true;renderStatus();
 try{location.replace(portalTarget);}catch(_){launching=false;renderStatus();}
}

// Register the launcher-only worker, but do not block the user's login on it.
// Cache-busted assets let existing installations load this update immediately
// on the next online page load instead of running the old setup screen.
if('serviceWorker' in navigator&&location.protocol==='https:'){
 try{navigator.serviceWorker.register('./sw.js',{scope:'./'}).catch(()=>{});}catch(_){}
}
removeObsoleteSetup();
$('openPortal').href=portalTarget;
requestedLaunch=appStart();
if(requestedLaunch)$('installPanel').hidden=true;
renderStatus();
window.addEventListener('offline',()=>renderStatus());
window.addEventListener('online',()=>{renderStatus();if(requestedLaunch)launchPortal();});
// If the browser is offline, retain a retry link and wait for connection.
$('openPortal').addEventListener('click',e=>{if(navigator.onLine===false){e.preventDefault();renderStatus();}});
window.addEventListener('beforeinstallprompt',e=>{
 if(requestedLaunch)return;
 e.preventDefault();installPrompt=e;$('installButton').hidden=false;
 $('installHelp').textContent='Añade AulaCheck a tu pantalla principal. Su icono abrirá directamente el acceso.';
});
$('installButton').addEventListener('click',async()=>{
 if(!installPrompt)return;
 const p=installPrompt;installPrompt=null;$('installButton').hidden=true;
 try{
  await p.prompt();const result=await p.userChoice;
  $('installHelp').textContent=result?.outcome==='accepted'?'AulaCheck se está añadiendo. Abre su icono para ingresar.':'Puedes instalarla después desde el menú de Chrome.';
 }catch(_){$('installHelp').textContent='Usa el menú de Chrome para añadirla a la pantalla principal.';}
});
window.addEventListener('appinstalled',()=>{
 installPrompt=null;$('installButton').hidden=true;$('installHelp').textContent='AulaCheck se instaló. Abre el icono para ingresar directamente.';
});
if(requestedLaunch)launchPortal();
