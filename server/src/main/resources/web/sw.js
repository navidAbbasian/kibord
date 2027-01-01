// Cache public resources only. A complete new set must install before replacing the old shell.
const version='kibord-shell-20'
const list=(words,pattern)=>words.split(' ').map(x=>pattern.replace('*',x))
const styles=['clay','comic','retro','classic']
const files=[
  'index.html','card_faces.png','action_faces.png','app.js','lan.js','nearby.js','party.js','boards.js','cards.js','app.css','manifest.webmanifest','icon-192.png','icon-180.png','icon-512.png',
  ...styles.flatMap(style=>['theme_'+style+'.webp',...list('shuffle backgammon dooz dor esm_famil esm_famil_sorati esm_ramz forehead gandegoo haft hokm jarime kalamz khaj ludo mafia nofoozi sedasazi shelem spy taboo uno who_am_i','banner_'+style+'_*.webp')]),
  'vazirmatn_regular.ttf','vazirmatn_extrabold.ttf','offline.js','catalog.js','couch.js','sofa.js','studio.js','feel.js','history.js','hub.js','guides.js','parity.css','browser.css','browser.js','banner_shuffle.webp',
  ...list('dor_next_turn.mp3 desk_draw.wav desk_play.wav desk_shuffle.wav desk_stone.wav kalamz_button_click.wav kalamz_music_menu.mp3 dor_background_music.mp3 kalamz_music_round1.wav dor_countdown_beep.mp3 dor_explosion.mp3 kalamz_game_over.wav kalamz_correct_word.wav kalamz_word_skip.wav','audio/*'),
  ...list('fox panda owl cat lion frog husky duck bear','avatar_*.webp'),
  ...list('backgammon dooz dor esm_famil esm_famil_sorati esm_ramz forehead gandegoo haft hokm jarime kalamz khaj ludo mafia nofoozi sedasazi shelem spy taboo uno who_am_i','banner_*.webp'),
  ...list('esmfamil esmfamilsorati esmramz forehead gandegoo kalamz nofoozi sedasazi spy taboo whoami words','banks/*.json')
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
  const path=['/play','/play/'].includes(url.pathname)?'/play/index.html':url.pathname
  if(/^\/play\/audio\/[a-z_0-9]+\.(wav|mp3|ogg)$/.test(path)){
    event.respondWith((async()=>{
      const cache=await caches.open(version)
      let response=await cache.match(path)
      if(!response){
        response=await fetch(path)
        if(response.status===200)await cache.put(path,response.clone())
      }
      const range=event.request.headers.get('range')?.match(/^bytes=(\d+)-(\d*)$/)
      if(!range)return response
      const data=await response.arrayBuffer(),a=Number(range[1]),b=Math.min(Number(range[2]||data.byteLength-1),data.byteLength-1)
      if(a>b)return new Response(null,{status:416})
      return new Response(data.slice(a,b+1),{status:206,headers:{'Accept-Ranges':'bytes','Content-Type':response.headers.get('content-type'),'Content-Range':'bytes '+a+'-'+b+'/'+data.byteLength}})
    })())
    return
  }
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
