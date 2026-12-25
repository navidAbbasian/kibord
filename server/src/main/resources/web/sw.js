const version = 'kibord-shell-4'
const files = ['index.html','app.js','party.js','boards.js','cards.js','app.css','manifest.webmanifest','icon-192.png','icon-180.png','icon-512.png',
  'avatar_fox.webp','avatar_owl.webp','banner_dooz.webp','vazirmatn_regular.ttf','vazirmatn_extrabold.ttf'].map(name=>'/play/'+name)
self.addEventListener('install', event=>event.waitUntil(caches.open(version).then(cache=>cache.addAll(files))))
self.addEventListener('activate', event=>event.waitUntil(caches.keys().then(keys=>Promise.all(
  keys.filter(k=>k.startsWith('kibord-shell-') && k!==version).map(k=>caches.delete(k))))))
self.addEventListener('fetch', event=>{
  const url = new URL(event.request.url)
  if(url.origin!==location.origin || event.request.method!=='GET') return
  const path = ['/play','/play/'].includes(url.pathname)?files[0]:url.pathname
  if(!files.includes(path)) return
  event.respondWith(fetch(path,{cache:'no-cache'}).catch(()=>caches.open(version).then(cache=>cache.match(path))))
})
