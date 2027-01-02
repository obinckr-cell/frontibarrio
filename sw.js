/* service worker de frontibarrio: abre sin internet con lo último descargado */
const CACHE="frontibarrio-v12";
const BASE=["./","index.html","manifest.json","icono-192.png","icono-512.png","icono-maskable-512.png"];
self.addEventListener("install",e=>{e.waitUntil(caches.open(CACHE).then(c=>c.addAll(BASE.map(u=>new Request(u,{cache:"reload"})))).then(()=>self.skipWaiting()))});
self.addEventListener("activate",e=>{e.waitUntil(caches.keys().then(ks=>{const viejas=ks.filter(k=>k!==CACHE);return Promise.all(viejas.map(k=>caches.delete(k))).then(()=>self.clients.claim()).then(()=>{
  /* si había una versión anterior, la página abierta se recarga para mostrar la nueva (sin esperarla, para no bloquear la activación) */
  if(viejas.length)self.clients.matchAll({type:"window"}).then(l=>l.forEach(c=>c.navigate(c.url).catch(()=>{})));
})}))});
self.addEventListener("fetch",e=>{
  const r=e.request,u=new URL(r.url);
  if(r.method!=="GET"||u.pathname.endsWith(".apk"))return;
  /* firestore y el inicio de sesión van directo a internet (firebase ya guarda su copia sin internet) */
  if(u.hostname.includes("googleapis.com")||u.hostname.includes("firebaseio.com"))return;
  /* la página: primero internet para tener la última versión; si no hay, la guardada */
  if(r.mode==="navigate"||u.pathname.endsWith(".html")){
    e.respondWith(fetch(r,{cache:"no-cache"}).then(res=>{const c=res.clone();caches.open(CACHE).then(k=>k.put(r,c));return res}).catch(()=>caches.match(r).then(x=>x||caches.match("index.html"))));return;
  }
  /* scripts de firebase, íconos y demás: primero lo guardado */
  e.respondWith(caches.match(r).then(x=>x||fetch(r).then(res=>{if(res.ok||res.type==="opaque"){const c=res.clone();caches.open(CACHE).then(k=>k.put(r,c))}return res})));
});
/* tocar una notificación abre la app en ese chat */
self.addEventListener("notificationclick",e=>{
  e.notification.close();const ruta=(e.notification.data||{}).ruta||"";
  e.waitUntil(self.clients.matchAll({type:"window",includeUncontrolled:true}).then(l=>{
    const c=l[0];if(c){c.postMessage({ruta});return c.focus()}
    return self.clients.openWindow("./"+(ruta?"?ruta="+encodeURIComponent(ruta):""));
  }));
});
