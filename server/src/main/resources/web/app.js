import {extras,tabs,catalog} from './catalog.js'
import {rollNonce,verifyRoll} from './boards.js'
let sentNonce=''
import {cardDesk} from './cards.js'
const main=document.querySelector('main'), dialog=document.querySelector('dialog'), toast=document.querySelector('#toast')
const paths={
  quick:'M10 3a7 7 0 1 0 0 14 7 7 0 1 0 0-14M15 15l6 6M7 10h6m-3-3v6',
  host:'M4 20v-2a5 5 0 0 1 5-5h2a5 5 0 0 1 5 5v2M10 3a4 4 0 1 0 0 8 4 4 0 1 0 0-8M19 6v6m-3-3h6',
  join:'M14 4h6v16h-6M3 12h12m-5-5 5 5-5 5',
  rank:'M7 3h10v6a5 5 0 0 1-10 0ZM7 5H3q0 7 5 7m9-7h4q0 7-5 7m-4 3v5m-4 1h8',
  account:'M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8M4 21a8 7 0 0 1 16 0',
  help:'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20M9 9a3 3 0 1 1 4 3q-1 0-1 2m0 3h.1',
  install:'M5 11v9h14v-9M12 15V2m-5 5 5-5 5 5',
  local:'M3 8h18M3 16h18M8 3v18m8-18v18'
}
const icon=k=>'<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="'+paths[k]+'"/></svg>'
const btn=(key,text,cls='')=>'<button type="button" class="'+cls+'" data-action="'+key+'">'+text+'</button>'
const esc=v=>String(v??'').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')
const fa=v=>esc(v).replace(/\d/g,d=>'۰۱۲۳۴۵۶۷۸۹'[d])
document.addEventListener('error',e=>{
  if(e.target.matches?.('img[data-portrait]')){
    e.target.removeAttribute('data-portrait')
    e.target.src='/play/avatar_fox.webp'
  }
},true)
const avatar=(id,fallback='fox')=>/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(id)?
  '<img alt="" data-portrait src="/api/v1/web/avatars/'+id+'">':'<img alt="" src="/play/avatar_'+(/^(fox|cat|bear|frog|lion|owl|duck|husky|panda)$/.test(id)?id:fallback)+'.webp">'
const cards=cardDesk({btn,esc,fa,avatar,modal,notify,draw,send,close:()=>dialog.close(),move:(value,target='')=>{
  if(local?.offline){dialog.close();return session.act(value,target)}
  const m=state.match
  if(!m || pending || !ready || m.paused || m.result)return
  dialog.close()
  if(value==='roll')target=sentNonce=rollNonce()
  pending=send('PLAY',{id:m.id,seq:m.seq+1,value,target})
  draw()
}})
const valid=code=>/^[A-Z]{6}$/.test(code)
let invite=(new URLSearchParams(location.search).get('room')||'').toUpperCase()
if(!valid(invite)) invite=''
let user, state={}, socket, ready=false, stopped=false, reconnect, generation=0, attempt=0, afterLogin='', goal=1, mode, local, pending, toastTimer
const processId=crypto.randomUUID?.()||'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replace(/x/g,()=> (crypto.getRandomValues(new Uint8Array(1))[0]%16).toString(16))
function notify(text){
  const area=dialog.open?dialog.querySelector('small'):toast
  area.textContent=text
  if(area===toast){clearTimeout(toastTimer);toastTimer=setTimeout(()=>toast.textContent='',4200)}
}
function modal(title,content){
  dialog.innerHTML='<h2>'+title+'</h2>'+content+'<small role="alert"></small>'+btn('close','بستن','plain')
  if(!dialog.open) dialog.showModal()
  dialog.scrollTop=0
}
async function request(path,data){
  const res=await fetch('/api/v1/'+path,data?{method:'POST',headers:{'X-KiBord-Web':'1','Content-Type':'application/json'},body:JSON.stringify(data)}:{cache:'no-store'})
  if(res.status===204) return null
  const body=await res.json().catch(()=>null)
  if(!res.ok || !body) throw Error(body?.error||'دوباره امتحان کن')
  return body
}
async function login(type,data={}){
  if(login.busy)return
  login.busy=true
  try{
    user=await request(type==='logout'?'web/logout':'auth/'+type,data)
    disconnect()
    dialog.close()
    stopped=false
    state={}
    draw()
    if(user) connect()
  }catch(e){notify(e instanceof TypeError?'اتصال اینترنت رو بررسی کن':e.message)}
  finally{login.busy=false}
}
function disconnect(){
  clearTimeout(reconnect)
  const old=socket
  socket=null
  ready=false
  pending=null
  sentNonce=''
  old?.close()
}
function connect(){
  if(!user || stopped || local || socket || navigator.onLine===false)return
  clearTimeout(reconnect)
  const ws=socket=new WebSocket((location.protocol==='https:'?'wss://':'ws://')+location.host+'/ws/v2?client=web&cards=1&boards=1&party=1&process='+processId+'&generation='+(++generation))
  let chain=Promise.resolve()
  ws.onmessage=e=>{
    chain=chain.then(()=>receive(e)).catch(error=>{
      if(socket!==ws)return
      console.error(error)
      disconnect()
      draw()
      notify('خواندن وضعیت بازی ناموفق بود')
    })
  }
  async function receive(e){
    if(socket!==ws)return
    const next=JSON.parse(e.data)
    if(next.terminal){
      stopped=true
      disconnect()
      state={}
      dialog.close()
      draw()
      notify(next.note||'نشست بسته شد')
      return
    }
    if(next.match?.scene.proof){
      const valid=await verifyRoll(next.match,ready?state.match:null,sentNonce)
      if(socket!==ws)return
      if(!valid){
        disconnect()
        draw()
        notify('تاس تأیید نشد، اتصال قطع شد')
        return
      }
    }
    if(!ready||next.note||next.match?.seq!==state.match?.seq)sentNonce=''
    attempt=0
    ready=true
    if(next.match?.scene.fineTable?.ballot || next.note || next.match?.seq!==state.match?.seq || next.match?.id!==state.match?.id)pending=null
    if((next.match && next.match.seq!==state.match?.seq && dialog.querySelector('[data-action^="desk:"]')) || next.match && !state.match || next.queue && !state.queue || next.match?.result)dialog.close()
    state=next
    if(next.match && invite){invite='';history.replaceState(null,'','/play/')}
    draw()
    if(next.note)notify(next.note)
    const key=afterLogin
    afterLogin=''
    if(key && !next.match && !next.queue)action(key)
  }
  ws.onclose=e=>{
    if(socket!==ws)return
    disconnect()
    if(e.reason==="unauthorized"){user=null;state={};notify('دوباره وارد شو')}
    else if(!document.hidden)reconnect=setTimeout(connect,Math.min(8000,500*2**attempt++))
    draw()
  }
}
function send(op,params={}){
  if(!ready || socket?.readyState!==WebSocket.OPEN){notify('صبر کن تا وصل بشی');return false}
  socket.send(JSON.stringify({op,game:'DOOZ',...params}))
  return true
}
let modes=[], picked, manual=false
const bannerName=game=>({NAMES:'esm_famil',INFILTRATOR:'nofoozi'}[game]||game.toLowerCase())
const partyHints={
  NAMES:'جواب‌ها رو با حرف مشخص بنویس. داوری با بقیه‌ست. یکتا ۱۰ و تکراری ۵ امتیاز.',
  MAFIA:'شب نقش‌ها فعال می‌شن، روز با اشاره به مظنون‌ها رأی می‌دید.',
  SPY:'جاسوس کلمه رو نمی‌دونه. با سرنخ‌ها و رأی‌گیری پیداش کن.',
  INFILTRATOR:'یکی از شما واژهٔ متفاوت داره. سرنخ بده و رأی بده.'
}
const findMode=q=>modes.find(x=>x.game===q.game && x.size===(q.size??q.players.length) && x.variant===q.variant)
const title=q=>[findMode(q)?.title||q.game,findMode(q)?.label].filter(Boolean).map(esc).join(' · ')
const goalLabel=(x,g)=>x.game==='JARIME'?(g?fa(g)+' دسته':'خودکار'):
  !g||x.game==='BACKGAMMON'&&g===1?'تک‌دست':fa(g)+' '+(x.game==='DOOZ'||x.game==='HOKM'&&x.size!==3?'برد':x.game==='HOKM'?'بدهی':'امتیاز')
function playerRange(game){
  const n=modes.filter(x=>x.game===game).map(x=>x.size)
  return fa(Math.min(...n))+(Math.max(...n)>Math.min(...n)?' تا '+fa(Math.max(...n)):'')+' نفر'
}
let tab='all',session,reveal,version=0
function endSession(){
  version++
  session?.stop()
  session=reveal=local=null
  main.classList.remove('sofa')
  cards.reset()
  dialog.close()
  draw()
  connect()
}
async function begin(couch){
  const token=++version
  const config=picked
  dialog.close()
  disconnect()
  local={loading:true}
  document.body.classList.remove('home')
  main.innerHTML='<p class="center">آماده‌سازی بازی…</p>'
  const shield=(name,open)=>{
    cards.reset()
    local={loading:true}
    reveal=open
    main.innerHTML='<article><h2>گوشی رو بده به '+esc(name)+'</h2><p>فقط خودت به صفحه نگاه کن</p>'+btn('reveal','آماده‌ام','gold')+btn('leave','خروج','plain')+'</article>'
  }
  try{
    if(config.party){
      main.classList.add('sofa')
      const module=await import('./sofa.js')
      if(token!==version)return
      session=await module.gather({main,config,esc,fa,notify,exit:endSession})
    }else{
      const robots=couch==='bots'
      const people=Array.from({length:config.size},(_,i)=>robots?(i?'ربات '+fa(i+1):'شما'):'نفر '+fa(i+1))
      const {tableSession}=await import('./couch.js')
      const next=await tableSession({mode:config,goal,people,robots,shield,notify,render:m=>{
        if(version===token){local=m;draw()}
      }})
      if(token!==version)return
      session=next
      session.start()
    }
  }catch(error){
    console.error(error)
    if(token===version){endSession();notify('فایل‌های بازی کامل نیست. یک بار با اینترنت بازش کن.')}
  }
}

function lobby(){
  const invitation=invite||state.invitations?.find(i=>modes.some(x=>x.game===i.game))?.code
  const games=catalog(modes.filter(x=>x.preferred),tab)
  const shelf=group=>'<div class="shelf">'+group.map(x=>btn('select-'+x.game,'<img alt="" src="/play/banner_'+bannerName(x.game)+'.webp"><b>'+esc(x.title)+'<small>'+(x.range?fa(x.range)+' نفر':playerRange(x.game))+'</small></b>','tile')).join('')+'</div>'
  return '<section><div class="row">'+btn('join',icon('join')+'ورود با کد')+
    '<span class="center live">'+(ready?'● آنلاین':user?(stopped?'نشست بسته شد':'اتصال…'):'مهمان')+'</span></div>'+
    (stopped?btn('retry','اتصال دوباره'):'')+
    (valid(invitation)?btn('invite'+invitation,'دعوت به میز '+invitation,'gold'):'')+
    '<nav class="tabs">'+Object.entries(tabs).map(([k,t])=>btn('tab-'+k,t,k===tab?'chosen':'')).join('')+'</nav>'+
    (tab==='offline'?'<small class="cacheState"><span>در حال ذخیرهٔ بازی‌ها…</span><b>آمادهٔ بازی بدون اینترنت</b></small>':'')+
    shelf(games)+
    (!games.length?btn('reload','تلاش دوباره برای دریافت بازی‌ها'):'')+
    btn('local',icon('local')+'دوز روی یک گوشی')+'</section><footer>'+btn('help',icon('help')+'روش بازی')+btn('install',icon('install')+'نصب روی گوشی')+'</footer>'
}
function gameMenu(game){
  picked=modes.find(x=>x.game===game && x.preferred)||extras.find(x=>x.game===game)
  manual=true
  goal=picked.defaultGoal
  const one=tab!=='online'&&(picked.party||['DOOZ','BACKGAMMON','LUDO','HAFT','JARIME'].includes(game))
  const offline=(one?btn('phone','همین گوشی · بدون اینترنت','gold'):'')+
    (!picked.party&&tab!=='online'?btn('practice','با ربات · بدون اینترنت'):'')
  modal(esc(picked.title),'<img class="cover" src="/play/banner_'+bannerName(game)+'.webp" alt="">'+
    offline+(picked.onlyLocal||tab==='offline'?'':btn('bots','تمرین با ربات · اینترنتی')+btn('host',icon('host')+'بازی با دوست‌ها')+btn('quick',icon('quick')+'حریف‌یابی آنلاین','gold')+
    btn('join',icon('join')+'ورود با کد')+(picked.party?'':btn('rank',icon('rank')+'برترین‌ها'))))
}
function waiting(q){
  const teams=q.teamToken && q.host
  return '<article><h2>'+title(q)+'</h2><p>'+goalLabel(q,q.goal)+' · '+fa(q.size)+' نفر · '+fa(q.elapsed)+' ثانیه</p>'+
    (q.room?'<output>'+esc(q.room)+'</output><p>لینک یا کد رو برای دوستت بفرست</p>'+btn('share','فرستادن لینک','gold')+btn('copy','کپی لینک'):'<p>در جست‌وجوی حریف…</p>')+
    (teams?'<p>هم‌تیمی خودت رو انتخاب کن</p>':'')+
    '<div class="chips">'+q.players.map((n,i)=>teams&&i?btn('partner'+i,esc(n),q.partner===i?'chosen':''):'<b>'+esc(n)+'</b>').join('')+
    (teams&&q.ready<4?btn('partner-1','کامپیوتر',q.partner<0?'chosen':''):'')+'</div>'+
    (q.fill && (!teams||q.ready<4||q.partner>0)?btn('fill',q.ready===q.size?'شروع بازی':'شروع با کامپیوتر','gold'):'')+
    btn('cancel','انصراف','plain')+'</article>'
}
const lines=['012','345','678','036','147','258','048','246']
const winner=b=>lines.find(l=>b[l[0]]!=='.' && [...l].every(i=>b[i]===b[l[0]]))
function game(m){
  const b=m.scene.dooz, win=winner(b), r=m.result
  const status=r?(local?(!r.winners.length?'مساوی شد':m.players[r.winners[0]].name+' برد'):r.inactive!=null?'پایان بازی':!r.winners.length?'مساوی شد':r.winners.includes(m.seat)?'بردی!':'حریفت برد'):
    local?'نوبت '+m.players[m.turn].name:!ready?'اتصال مجدد…':m.paused?'منتظر بازگشت '+esc(m.paused):m.breakMillis?fa(m.scene.text):
    (m.turn===m.seat?'نوبت تو':'نوبت حریف')+' · '+fa(m.seconds)+' ثانیه'
  return '<section class="center"><div class="row">'+m.players.map((p,i)=>'<div class="player '+(!r && m.turn===i?'active':'')+'">'+avatar(p.avatar,i?'owl':'fox')+'<span class="name">'+(i===m.seat&&!m.shared?'تو':esc(p.name))+'</span><b class="'+(i?'o':'x')+'">'+(i?'○':'×')+'</b></div>').join('')+'</div>'+
    '<p>'+m.scene.table.map(fa).join(' · ')+'</p><h2 class="turn" role="status">'+status+'</h2><div class="board">'+
    [...b].map((c,i)=>'<button aria-label="خانه '+fa(i+1)+' '+c+'" data-action="cell'+i+'" class="'+(win?.includes(String(i))?'win':'')+'" '+
      (c!=='.'||r||m.offline&&(m.breakMillis||m.turn!==m.seat)||(!local&&(!ready||pending||m.paused||m.breakMillis||!m.scene.moves.some(x=>x.key===String(i))))?'disabled':'')+'>'+(c==='.'?'':'<i class="'+c.toLowerCase()+'"></i>')+'</button>').join('')+'</div>'+
    (r?'<p>'+fa(r.reason)+(r.delta!=null?' · تغییر رتبه '+fa(r.delta):'')+'</p>'+
      (local||r.replay?(r.requested?.includes(m.seat)?'<p>منتظر پاسخ حریف</p>':btn('again','دوباره بازی کنیم','gold')):'')+btn('leave','بازگشت'):
      btn(local?'leave':'resign',local?'پایان بازی':'تسلیم','plain'))+'</section>'
}
function draw(){
  if(local?.loading)return
  const m=local||state.match, table=state.standings?.table
  document.body.classList.toggle('home',!m&&!state.queue&&!table)
  const header='<header><img src="/play/icon-180.png" alt=""><b>کی بُرد؟</b>'+
    (m||state.queue?'':btn('account',(user?avatar(user.avatar):icon('account'))+'<span class="name">'+esc(user?.displayName||'ورود و ثبت‌نام')+'</span>'))+'</header>'
  if(m && (!local||m.offline) && m.game!=='DOOZ'){
    main.dataset.key=''
    cards.render(main,m,title(m),m.offline||ready,!m.offline&&!!pending)
    return
  }
  cards.reset()
  if(m && !m.result && !local && main.dataset.key===JSON.stringify([m.id,m.seq,m.turn,m.seat,m.scene,m.paused,!!m.breakMillis,ready,pending])){
    if(ready && !m.paused && !m.breakMillis)main.querySelector('.turn').textContent=(m.turn===m.seat?'نوبت تو':'نوبت حریف')+' · '+fa(m.seconds)+' ثانیه'
    return
  }
  main.dataset.key=m&&!m.result&&!local?JSON.stringify([m.id,m.seq,m.turn,m.seat,m.scene,m.paused,!!m.breakMillis,ready,pending]):''
  const old=main.querySelectorAll('.board i')
  const prev=[...old].map(el=>[el.parentElement.dataset.action,el])
  main.innerHTML=header+(m?game(m):state.queue?waiting(state.queue):table?
    '<article><h2>برترین‌های '+esc(picked?.title||'دوز')+'</h2><ol>'+table.rows.map(row=>'<li class="'+(row.self?'live':'')+'">'+fa(row.position)+' · '+esc(row.name)+'<b>'+fa(row.score.elo)+'</b></li>').join('')+'</ol>'+(!table.rows.length?'هنوز رتبه‌ای ثبت نشده':'')+btn('back','بازگشت')+'</article>':lobby())
  for(const [key,el] of prev){
    const piece=main.querySelector('[data-action="'+key+'"] i')
    if(piece?.className.split(' ')[0]===el.className.split(' ')[0])piece.classList.add('placed')
  }
}

function account(){
  modal(user?esc(user.displayName):'ورود به بازی',
    (!user?btn('guest','ادامه به‌عنوان مهمان','gold'):'<p>'+fa(Object.values(state.ratings??{}).reduce((sum,r)=>sum+r.games,0))+' بازی · '+fa(state.wallet?.coins??0)+' سکه</p>')+
    (!user||user.isGuest?btn('login','ورود با حساب قبلی')+btn('register','ساخت حساب'):'')+
    (user?btn('logout','خروج از حساب'):''))
}
function settings(){
  const choices=modes.filter(x=>x.game===picked.game)
  const sizes=[...new Set(choices.map(x=>x.size))]
  const variants=[...new Set(choices.map(x=>x.variant))]
  const chips=values=>'<div class="chips">'+values.join('')+'</div>'
  modal(esc(picked.title)+' · '+(mode==='phone'?'همین گوشی':mode==='practice'?'ربات آفلاین':mode==='bots'?'بازی با ربات':mode==='host'?'میز خصوصی':'حریف‌یابی'),
    (variants.length>1?'<p>مدل بازی</p>'+chips(variants.map(v=>btn('variant-'+v,esc(choices.find(x=>x.variant===v).label),v===picked.variant?'chosen':''))):'')+
    '<p>'+esc(partyHints[picked.game]||picked.hint)+'</p>'+
    '<p>'+(picked.game==='HOKM'?'مدل حکم':'تعداد بازیکن‌ها')+'</p>'+chips(sizes.filter(n=>choices.some(x=>x.size===n&&x.variant===picked.variant)).map(n=>{
      const label=variants.length===1?choices.find(x=>x.size===n).label:''
      return btn('size-'+n,fa(n)+' نفر '+esc(label),n===picked.size?'chosen':'')
    }))+
    (picked.goals.length>1?'<p>'+(picked.game==='JARIME'?'تعداد بسته‌های ورق':picked.game==='HOKM'&&picked.size===3?'سقف بدهی':picked.game==='DOOZ'?'تا چند برد؟':'تا چند امتیاز؟')+'</p>'+chips(picked.goals.map(n=>btn('goal'+n,goalLabel(picked,n),n===goal?'chosen':''))):'')+
    (mode==='host'&&picked.teams?chips([btn('teams','انتخاب هم‌تیمی',manual?'chosen':''),btn('random','تیمی تصادفی',!manual?'chosen':'')]):'')+
    (mode==='practice'?btn('startPractice','شروع با ربات','gold'):mode==='phone'?btn('startPhone','شروع روی همین گوشی','gold'):mode==='bots'?btn('startBots','شروع بازی با ربات','gold'):mode==='host'?btn('create','ساخت اتاق و دعوت','gold'):btn('queue','حریف تصادفی · دوستانه','gold')+(picked.party?'':btn('ranked',user.isGuest?'ثبت‌نام برای بازی رتبه‌دار' :'بازی رتبه‌دار'))))
}
function startLocal(){
  disconnect()
  local={players:[{name:'نفر اول'},{name:'نفر دوم'}],turn:0,scene:{table:[],dooz:'.........'}}
  draw()
}
function play(i){
  if(local){
    if(local.result||local.scene.dooz[i]!=='.')return
    const b=[...local.scene.dooz]
    b[i]='XO'[local.turn]
    local.scene.dooz=b.join('')
    if(winner(local.scene.dooz)||!b.includes('.'))local.result={winners:winner(local.scene.dooz)?[local.turn]:[]}
    local.turn=1-local.turn
  }else{
    const m=state.match
    if(!m || pending || !m.scene.moves.some(x=>x.key===i))return
    pending=send('PLAY',{id:m.id,seq:m.seq+1,value:i})
  }
  draw()
}
async function action(key){
  if(key.startsWith('tab-')){
    const nav=main.querySelector('.tabs'),pos=nav.scrollLeft
    tab=key.slice(4)
    draw()
    main.querySelector('.tabs').scrollLeft=pos
    return
  }
  if(key==='reveal')return reveal?.()
  if(key==='phone'){
    mode='phone'
    return picked.party?begin(mode):settings()
  }
  if(key==='practice'){mode='practice';return settings()}
  if(key==='startPhone'||key==='startPractice')return begin(mode==='practice'?'bots':'phone')
  if(local?.offline||local?.loading){
    if(key==='leave'||key==='confirm')return endSession()
    if(key==='again'){session.stop();return begin(mode==='practice'?'bots':'phone')}
    if(key==='resign')return modal('بازی رو تموم می‌کنی؟',btn('confirm','پایان بازی'))
    if(key.startsWith('cell'))return session.act(key.slice(4))
  }
  if(key==='reload')return boot()
  if(key.startsWith('desk:'))return cards.action(key.slice(5))
  if(key.startsWith('select-'))return gameMenu(key.slice(7))
  if(key.startsWith('partner'))return send('PARTNER',{id:state.queue.teamToken,seq:Number(key.slice(7))})
  if(key==='teams'||key==='random'){manual=key==='teams';return settings()}
  if(key.startsWith('size-')||key.startsWith('variant-')){
    const variant=key.startsWith('variant-')?key.slice(8):picked.variant
    const size=key.startsWith('size-')?Number(key.slice(5)):picked.size
    const options=modes.filter(x=>x.game===picked.game&&x.variant===variant)
    picked=options.find(x=>x.size===size)||options[0]
    if(!picked.goals.includes(goal))goal=picked.defaultGoal
    return settings()
  }
  if(key.startsWith('cell'))return play(key.slice(4))
  if(key.startsWith('invite')){invite=key.slice(6);key='join'}
  if(key==='join' && invite && !user){
    return modal('دعوت به میز '+invite,btn('accept','بازی در مرورگر','gold')+'<a href="kibord://join/'+invite+'">باز کردن در اپ اندروید</a>')
  }
  if(key==='accept')key='join'
  if(['host','quick','join','rank'].includes(key)&&!ready){
    afterLogin=key
    if(!user)return account()
    stopped=false
    connect()
    return notify('در حال اتصال…')
  }
  if(key.startsWith('goal')){goal=Number(key.slice(4));return settings()}
  switch(key){
    case 'close':afterLogin='';dialog.close();break
    case 'retry':stopped=false;connect();draw();break
    case 'help':return modal('روش بازی','<p>بازی رو انتخاب کن و میز بساز یا وارد صف شو. برای بازی کردن کارت، یک بار انتخابش کن و دوباره لمسش کن یا به وسط میز بکش. در دوز هر نفر به نوبت یک خانهٔ خالی رو انتخاب می‌کنه. سه مهرهٔ هم‌شکل کنار هم در یک ردیف، ستون یا قطر برنده‌ست. برای بازی با دوستت میز بساز و لینک یا کدش رو بفرست.</p>')
    case 'install':return modal('نصب روی گوشی','<p>در سافاری آیفون روی اشتراک‌گذاری بزن. «افزودن به صفحهٔ اصلی» رو انتخاب کن و افزودن رو بزن.</p><p lang="en" dir="ltr">Share → Add to Home Screen → Add</p>')
    case 'account':afterLogin='';return account()
    case 'guest':case 'logout':return login(key)
    case 'login':case 'register':{
      const reg=key==='register'
      return modal(reg?'ساخت حساب':'ورود','<form data-kind="'+key+'">'+
        (reg?'<input name="displayName" aria-label="نام نمایشی" placeholder="نام نمایشی" required>':'')+
        '<input name="username" autocomplete="username" dir="ltr" autocapitalize="none" placeholder="نام کاربری" aria-label="نام کاربری" required>'+
        '<input name="password" dir="ltr" type="password" autocomplete="'+(reg?'new':'current')+'-password" aria-label="رمز عبور" placeholder="رمز عبور" required><button class="gold">'+(reg?'ثبت‌نام':'ورود')+'</button></form>')
    }
    case 'startBots':
      if(!ready){
        afterLogin=key
        if(!user)return login('guest')
        stopped=false
        return connect()
      }
      dialog.close()
      return send('HOST',{game:picked.game,variant:picked.variant,size:picked.size,goal,value:'bots'})
    case 'bots':case 'host':case 'quick':dialog.close();mode=key;return settings()
    case 'ranked':if(user.isGuest){afterLogin='quick';return action('register')}
    case 'queue':case 'create':dialog.close();return send(key==='create'?'HOST':'QUEUE',{game:picked.game,variant:picked.variant,size:picked.size,goal,ranked:key==='ranked',value:key==='create'&&picked.teams&&manual?'teams':''})
    case 'join':return modal('ورود به میز','<form data-kind="join"><input id="code" name="code" aria-label="کد شش‌حرفی" autocomplete="off" placeholder="ABCDEF" required value="'+invite+'"><button class="gold">پیوستن</button></form>'+(invite?'<a href="kibord://join/'+invite+'">باز کردن در اپ اندروید</a>':''))
    case 'rank':return (dialog.close(),send('RANK',{game:picked.game,lifetime:true}))
    case 'back':return send('OPEN')
    case 'local':return startLocal()
    case 'share':case 'copy':{
      const url=location.origin+'/play/?room='+state.queue.room
      try{
        if(key==='share'&&navigator.share)return await navigator.share({title:title(state.queue)+' | کی بُرد؟',url})
        await navigator.clipboard.writeText(url)
        notify('لینک کپی شد')
      }catch(e){if(e.name!=='AbortError')modal('لینک میز','<input readonly dir="ltr" value="'+url+'">')}
      break
    }
    case 'cancel':case 'fill':return send(key.toUpperCase(),{id:state.queue.teamToken})
    case 'resign':return modal('تسلیم می‌شی؟','<p>بازی با باخت تو تموم می‌شه.</p>'+btn('confirm','تسلیم می‌شم'))
    case 'confirm':dialog.close();return send('RESIGN',{id:state.match.id})
    case 'again':case 'leave':
      if(!local)return send(key.toUpperCase(),{id:state.match.id})
      if(key==='again')return startLocal()
      local=null;draw();connect()
  }
}
document.addEventListener('click',e=>{
  const button=e.target.closest('[data-action]')
  if(button)action(button.dataset.action)
})
dialog.addEventListener('cancel',()=>afterLogin='')
dialog.addEventListener('submit',e=>{
  e.preventDefault()
  const kind=e.target.dataset.kind,data=Object.fromEntries(new FormData(e.target))
  if(kind!=='join')return login(kind,data)
  const code=data.code.trim().toUpperCase().split('?ROOM=').pop()
  if(!valid(code))return notify('کد باید شش حرف انگلیسی باشه')
  if(send('JOIN',{value:code}))dialog.close()
})
window.addEventListener('pagehide',disconnect)
window.addEventListener('pageshow',connect)
window.addEventListener('online',()=>{if(!user&&!local)boot();else connect()})
window.addEventListener('offline',()=>{disconnect();draw()})
document.addEventListener('visibilitychange',()=>{if(!document.hidden)connect()})
async function boot(){
  try{modes=await request('web/modes')}catch{notify('برای ذخیرهٔ بازی‌ها یک بار با اینترنت وارد شو')}
  if(local)return
  try{user=navigator.onLine?await request('web/session'):null}catch{user=null}
  if(local)return
  draw()
  if(user){afterLogin=invite?'join':'';connect()}
  else if(invite)action('join')
}
boot()
if('serviceWorker' in navigator){
  navigator.serviceWorker.register('/play/sw.js').then(reg=>{
    const report=()=>{if(!local&&!state.match&&reg.active?.state==='activated')document.body.classList.add('cached')}
    navigator.serviceWorker.ready.then(report)
    navigator.serviceWorker.addEventListener('controllerchange',()=>document.body.classList.add('cached'))
    const worker=reg.installing
    worker?.addEventListener('statechange',()=>{
      if(worker.state==='redundant'&&!local)notify('دانلود کامل نشد. برای بازی آفلاین دوباره با اینترنت وارد شو.')
      if(worker.state==='activated')document.body.classList.add('cached')
    })
  }).catch(()=>notify('ذخیرهٔ آفلاین انجام نشد'))
}
