// Cache public resources only. A complete new set must install before replacing the old shell.
const version='kibord-shell-5'
const list=(words,pattern)=>words.split(' ').map(x=>pattern.replace('*',x))
const files=[
  'index.html','app.js','party.js','boards.js','cards.js','app.css','manifest.webmanifest','icon-192.png','icon-180.png','icon-512.png',
  'vazirmatn_regular.ttf','vazirmatn_extrabold.ttf','offline.js','catalog.js','couch.js','sofa.js',
  ...list('fox panda owl cat lion frog husky duck bear','avatar_*.webp'),
  ...list('backgammon dooz dor esm_famil esm_famil_sorati esm_ramz forehead gandegoo haft hokm jarime kalamz khaj ludo mafia nofoozi proverb sedasazi shelem spy taboo uno who_am_i','banner_*.webp'),
  ...list('esmfamil esmfamilsorati esmramz forehead gandegoo kalamz nofoozi proverbs sedasazi spy taboo whoami words','banks/*.json')
].map(name=>'/play/'+name)
files.push('/api/v1/web/modes')
self.addEventListener('install',event=>event.waitUntil((async()=>{
  const cache=await caches.open(version)
  await cache.addAll(files.map(path=>new Request(path,{cache:'reload'})))
  await self.skipWaiting()
})()))
self.addEventListener('activate',event=>event.waitUntil((async()=>{
  for(const key of await caches.keys())if(key.startsWith('kibord-shell-')&&key!==version)await caches.delete(key)
  await self.clients.claim()
})()))
self.addEventListener('fetch',event=>{
  const url=new URL(event.request.url)
  if(url.origin!==location.origin||event.request.method!=='GET')return
  const path=['/play','/play/'].includes(url.pathname)?files[0]:url.pathname
  if(!files.includes(path))return
  event.respondWith((async()=>{
    const cache=await caches.open(version)
    const saved=await cache.match(path)
    if(saved&&!path.endsWith('.html')&&!path.startsWith('/api/'))return saved
    try{
      const response=await fetch(path,{cache:'no-cache'})
      if(response.ok||!saved)return response
    }catch(error){if(!saved)throw error}
    return saved
  })())
})
