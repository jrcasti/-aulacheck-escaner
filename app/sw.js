'use strict';
const CACHE='aulacheck-android-shell-1.0.1';
const BASE=new URL('./',self.location.href);
const ASSETS=['./','./index.html','./app.css?v=1.0.1','./app.js?v=1.0.1','./manifest.webmanifest?v=1.0.1','./icon-192.png','./icon-512.png','./icon-maskable.png'].map(p=>new URL(p,BASE).href);
const set=new Set(ASSETS);
self.addEventListener('install',event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(ASSETS)).then(()=>self.skipWaiting())));
self.addEventListener('activate',event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k.startsWith('aulacheck-android-shell-')&&k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim())));
self.addEventListener('fetch',event=>{
 const r=event.request,u=new URL(r.url);
 if(r.method!=='GET'||u.origin!==BASE.origin||!u.pathname.startsWith(BASE.pathname))return;
 // Only cache the fixed public launcher assets. Never cache the portal, scanner data or user URLs.
 if(r.mode==='navigate'&&(u.pathname===BASE.pathname||u.pathname===new URL('index.html',BASE).pathname)){
  event.respondWith(fetch(r,{cache:'no-store'}).catch(()=>caches.match(new URL('index.html',BASE).href)));return;
 }
 if(set.has(u.href))event.respondWith(caches.match(u.href).then(hit=>hit||fetch(r)));
});
