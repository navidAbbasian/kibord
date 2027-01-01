import {resultBanner,decorateDesk,celebrate} from './browser.js'
import {nearby} from './nearby.js'
import {lanParty} from './lan.js'
import {remember,playCounts,stats as showStats,shareWin,slots,removeSlot} from './history.js'
import {bannerPrefix,sound,tune,musicSwitch,preferences} from './feel.js'
import {guides} from './guides.js'
import {hub} from './hub.js'
import {read,save,bankOwner,sourceFor} from './studio.js'
import {extras,tabs,catalog} from './catalog.js'
import {rollNonce,verifyRoll} from './boards.js'
let sentNonce=''
const webRelease='0.0.0', androidCode='0', webBuild='0'
import {cardDesk} from './cards.js'
const main=document.querySelector('main'), dialog=document.querySelector('dialog'), toast=document.querySelector('#toast')
// Keep text faces playable on a slow connection or failed sprite download.
for(const [file,flag] of [['card_faces','plainFaces'],['action_faces','plainActions']]){
  const sprite=new Image()
  const html=document.documentElement
  html.dataset[flag]='1'
  sprite.src='/play/'+file+'.png'
  sprite.decode().then(()=>{delete html.dataset[flag]}).catch(()=>{})
}
const paths={
  shuffle:'M3 6h3c6 0 6 12 12 12h3m-3-3 3 3-3 3M3 18h3q2 0 4-3m4-6q2-3 4-3h3m-3-3 3 3-3 3',
  gear:'M12 8a4 4 0 1 0 .1 0M10 2h4l1 3 3 1 3 3-2 3 2 3-3 3-3 1-1 3h-4l-1-3-3-1-3-3 2-3-2-3 3-3 3-1Z',
  pad:'M7 6h10q3 0 4 5l1 7q-1 3-4 0l-2-3H8l-2 3q-3 3-4 0l1-7q1-5 4-5M6 10h4M8 8v4m7-1h.1m2-2h.1',
  world:'M12 2a10 10 0 1 0 .1 0M3 9l8 6v6M12 3l-2 5 5 2 5 6',
  disconnected:'M2 3l20 18M3 9l2-1m4-3q7-2 13 4M6 13l4-2m4-1 4 3m-8 4 2 2 2-2',
  cards:'M5 7l-3 12 4 1M9 5l-1 15h5M11 5l7-2 5 15-7 2Z',
  die:'M3 3h18v18H3zM7 7h.2M17 7h.2M12 12h.2M7 17h.2M17 17h.2',
  key:'M8 7a5 5 0 1 0 .1 0M13 12h9m-2 0v3m-4-3v2',
  sliders:'M3 6h7m4 0h7M3 12h12m4 0h2M3 18h3m4 0h11M10 4v4m5 2v4m-9 2v4',
  wifi:'M2 9Q12 0 22 9L20 11Q12 4 4 11ZM6 13Q12 7 18 13L16 15Q12 11 8 15ZM10 17Q12 15 14 17L12 20Z',
  mobile:'M6 2h12v20H6zM10 19h4',
  people:'M9 5a4 4 0 1 0 .01 0M2 20v-2q0-4 7-4t7 4v2zM16 5q6 4 0 8M18 15q4 1 4 5h-4',

  robot:'M12 2v4M5 6h14v14H5zM2 11v5m20-5v5M9 11v1m6-1v1m-6 4h6',
  book:'M12 6Q8 3 2 5v15q6-2 10 1 4-3 10-1V5q-6-2-10 1v15',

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
const avatar=(id,fallback='fox')=>id==='rareNova'?'<span class="dragon">🐉</span>':/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(id)?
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
  const area=dialog.open?dialog.querySelector('small[role=alert],.nearNotice')||toast:toast
  area.textContent=text
  if(area===toast){clearTimeout(toastTimer);toastTimer=setTimeout(()=>toast.textContent='',4200)}
}
function dismissSheet(onClosed){
  if(dialog.dataset.panel!=='modes')return dialog.close()
  if(dialog.hasAttribute('data-leaving'))return
  dialog.dataset.leaving=''
  const motion=dialog.getAnimations().find(a=>a.animationName==='modeOut')
  const finish=()=>{
    if(!dialog.hasAttribute('data-leaving'))return
    delete dialog.dataset.leaving
    if(!dialog.open)return
    dialog.close()
    onClosed?.()
  }
  if(motion)motion.finished.then(finish,finish)
  else finish()
}
function modal(title,content){
  delete dialog.dataset.leaving
  dialog.dataset.panel=''
  dialog.innerHTML='<h2>'+title+'</h2>'+content+'<small role="alert"></small>'+btn('close','بستن','plain')
  if(dialog.querySelector('.pageBadge,.shelf,.access')||title==='بانک محتوا'){
    const back=dialog.querySelector('[data-action=close]')
    back.setAttribute('aria-label','بازگشت')
    back.textContent='→'
    dialog.querySelector('h2').prepend(back)
  }
  if(dialog.querySelector('.lanRoom')){
    const back=dialog.querySelector('[data-action=close]')
    back.textContent='برگشت'
    dialog.querySelector('h2').append(back)
  }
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
    bankOwner(user)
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
  if(!user || stopped || (local&&!Object.keys(state.openGames||{}).length) || socket || navigator.onLine===false)return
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
    if(sentAt && next.echo===sentAt){responseMs=Math.max(0,Date.now()-sentAt);sentAt=0}
    if(next.terminal){
      if(next.note==='deleted'){user=null;return login('logout')}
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
    const updatePanel=JSON.stringify([state.contacts,state.found,state.wallet,state.invitations,state.publicTables,state.cup,state.cupOptions,state.watchable,state.watching])!==JSON.stringify([next.contacts,next.found,next.wallet,next.invitations,next.publicTables,next.cup,next.cupOptions,next.watchable,next.watching])
    if(next.match && next.match.id!==state.match?.id)recentGame(next.match.game)
    const newInvite=next.invitations?.find(i=>!state.invitations?.some(x=>x.code===i.code))
    const gamesChanged=JSON.stringify(next.openGames)!==JSON.stringify(state.openGames)
    if(next.match?.game==='BACKGAMMON'&&!next.match.result&&next.match.id!==state.match?.id)
      history.pushState({bg:next.match.id},'',location.href)
    state=next
    if(local)return
    if(updatePanel||gamesChanged)pages.refresh()
    if(next.match && invite){invite='';history.replaceState(null,'','/play/')}
    draw()
    if(next.note)notify(next.note)
    else if(newInvite)notify('دعوت به میز • '+newInvite.host+' • '+newInvite.code)
    const key=afterLogin
    afterLogin=''
    if(key && !next.match && !next.queue)action(key)
  }
  ws.onclose=e=>{
    if(socket!==ws)return
    disconnect()
    if(e.reason==="unauthorized"){user=null;bankOwner(null);state={};notify('دوباره وارد شو')}
    else if(!document.hidden)reconnect=setTimeout(connect,Math.min(8000,500*2**attempt++))
    draw()
  }
}
let sentAt=0,responseMs=null
function send(op,params={}){
  if(!ready || socket?.readyState!==WebSocket.OPEN){notify('صبر کن تا وصل بشی');return false}
  sentAt=Date.now();socket.send(JSON.stringify({op,game:'DOOZ',stamp:sentAt,...params}))
  return true
}
let custom={}
function playerField(i,label){
  const value=esc(custom['name'+i]||'').replaceAll('"','&quot;')
  return '<input data-pref="name'+i+'" maxlength="18" aria-label="'+label+'" placeholder="'+label+'" value="'+value+'">'
}
function setupHeading(game){
  const symbols={BACKGAMMON:'🎲',LUDO:'🎯',DOOZ:'⭕'}
  if(game==='LUDO'||game==='DOOZ')return '<div class="boardSymbol">'+symbols[game]+'</div><h3>'+esc(picked.title)+'</h3>'
  return symbols[game]?'<div class="boardSymbol">'+symbols[game]+'</div>':
    '<img class="modeCover" alt="" src="/play/'+bannerPrefix()+bannerName(game)+'.webp">'
}
function localOptions(){
 const {game,size,variant}=picked
 if(mode!=='practice'&&mode!=='phone'||picked.party)return ''
 const option=(key,label,items,initial=items[0][0])=>'<label>'+label+' <select data-pref="'+key+'">'+items.map(([v,t])=>'<option value="'+v+'" '+(String(custom[key]??initial)===String(v)?'selected':'')+'>'+t+'</option>').join('')+'</select></label>'
 return '<section class="localOptions">'+(game==='DOOZ'&&mode==='practice'?option('level','ربات چقدر زرنگ باشه؟',[['EASY','آسون'],['MEDIUM','معمولی'],['HARD','سخت']],'MEDIUM'):'')+
 (game==='BACKGAMMON'?option('minutes','زمان هر بازیکن',[3,2].map(n=>[n,fa(n)+' دقیقه'])):'')+
 (game==='LUDO'?Array.from({length:4},(_,i)=>{const a=[['human','آدم'],['bot','ربات'],['empty','خالی']]
 const init=(i>=size)?2:i&&mode==='practice'?1:0
 return '<div class="row">'+option('seat'+i,['قرمز','سبز','زرد','آبی'][i],a,a[init][0])+playerField(i,'بازیکن '+fa(i+1))+'</div>'}).join(''):'')+'</section>'
}
dialog.addEventListener('input',e=>{if(e.target.dataset.pref)custom[e.target.dataset.pref]=e.target.value})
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
function endSession(discard=true){
  if(discard&&picked&&session?.seed!=null&&!removeSlot(picked.game,session.seed))notify("حذف ذخیره انجام نشد")
  version++
  session?.stop()
  session=reveal=local=null
  main.classList.remove('sofa')
  cards.reset()
  dialog.close()
  draw()
  connect()
}
async function begin(couch,resume=null){
  const token=++version
  recentGame(picked.game)
  const config={...picked,group}
  const choices=config.game==='LUDO'?Array.from({length:4},(_,i)=>({i,kind:custom['seat'+i]||((i>=picked.size)?'empty':i&&couch==='bots'?'bot':'human')})).filter(x=>x.kind!=='empty'):null
  if(choices){
    if(choices.length<2||!choices.some(x=>x.kind==='human'))return notify('حداقل دو رنگ و یک بازیکن انسانی انتخاب کن')
    custom.colors=choices.map(x=>x.i).join('')
    config.size=choices.length
  }
  const saveInfo={config:picked,goal,custom,couch,mode,group}
  dialog.close()
  if(!Object.keys(state.openGames||{}).length)disconnect()
  local={loading:true}
  const crossfade=config.party&&!resume&&document.startViewTransition&&
    document.documentElement.dataset.reduceMotion!=='1'&&!matchMedia('(prefers-reduced-motion: reduce)').matches
  if(crossfade)main.inert=true
  else{
    document.body.classList.remove('home')
    main.innerHTML='<p class="center">آماده‌سازی بازی…</p>'
  }
  const shield=(name,open)=>{
    cards.reset()
    local={loading:true}
    reveal=open
    main.innerHTML='<article><h2>گوشی رو بده به '+esc(name)+'</h2><p>فقط خودت به صفحه نگاه کن</p>'+btn('reveal','آماده‌ام','gold')+btn('leave','خروج','plain')+'</article>'
  }
  try{
    if(config.party){
      const module=await import('./sofa.js')
      const mount=async()=>{
        if(token!==version)return
        document.body.classList.remove('home')
        main.classList.add('sofa')
        musicSwitch(true)
        session=await module.gather({resume,saveInfo,main,config,esc,fa,notify,exit:()=>endSession(),defer:()=>endSession(false)})
      }
      if(crossfade)await document.startViewTransition(mount).updateCallbackDone
      else await mount()
      main.inert=false
    }else{
      const robots=couch==='bots'
      const bots=choices?.map(x=>x.kind==='bot')
      const seatName=(i,robot)=>custom['name'+i]?.trim().replaceAll('|',' ')||(robot?'ربات '+fa(i+1):robots?'شما':'نفر '+fa(i+1))
      const people=choices?choices.map(({i,kind})=>seatName(i,kind==='bot')):Array.from({length:config.size},(_,i)=>seatName(i,robots&&i>0))
      const {tableSession}=await import('./couch.js')
      const next=await tableSession({resume,saveInfo,mode:config,goal,people,robots,bots,custom,shield,notify,render:m=>{
        if(version===token){local=m;draw()}
      }})
      if(token!==version)return
      session=next
      if(config.game==='BACKGAMMON')history.pushState({bg:'local'},'',location.href)
      session.start()
    }
  }catch(error){
    console.error(error)
    if(token===version){main.inert=false;endSession(false);notify('فایل‌های بازی کامل نیست. یک بار با اینترنت بازش کن.')}
  }
}

let group=0,away=false,randomGames=[]
const library=()=>catalog(modes.filter(x=>x.preferred),'all')
const pages=hub({icon,bannerPrefix,btn,avatar,esc,fa,modal,notify,request,library,status:()=>({state,user}),send,dialog,draw,setUser:u=>{user=u},guideKey:bannerName,rank:arg=>{
 if(!user)return account()
 dialog.close()
 return send('RANK',{game:arg==='overall'?'DOOZ':arg,lifetime:true,overall:arg==='overall'})
}})
function fits(g){
  if(!group)return true
  if(away)return modes.some(x=>x.game===g.game&&x.size===group)
  if(['HOKM','KHAJ','UNO','SHELEM'].includes(g.game))return false
  const limits={dor:[4,12,2],kalamz:[4,20,2],gandegoo:[4,6,2],who_am_i:[2,8],esm_famil_sorati:[2,8],NAMES:[2,12],INFILTRATOR:[3,12]}
  if(g.onlyLocal||limits[g.game]){
    const [a,z,q=1]=limits[g.game]||[4,99]
    return group>=a&&group<=z&&group%q===0
  }
  return modes.some(x=>x.game===g.game&&x.size===group)
}
function recentGame(game){
  save('recent',game)
  save('recentSix',[game,...read('recentSix',[]).filter(x=>x!==game)].slice(0,6))
}
const normalizeGame=s=>s.replace(/ي/g,'ی').replace(/ك/g,'ک').replace(/[‌\s\u064B-\u065F]/g,'').toLowerCase()
document.addEventListener('input',e=>{
  if(!e.target.matches('.hubSearch'))return
  const q=normalizeGame(e.target.value)
  const grid=e.target.nextElementSibling
  let found=false
  for(const tile of grid.children){
    tile.hidden=!normalizeGame(tile.querySelector('b').firstChild.textContent+tile.dataset.action.slice(7)).includes(q)
    if(!tile.hidden)found=true
  }
  grid.nextElementSibling.hidden=found||!q
})
function lobby(){
  const invitation=invite||state.invitations?.find(i=>modes.some(x=>x.game===i.game))?.code
  const games=catalog(modes.filter(x=>x.preferred),tab).filter(fits)
  randomGames=games
  const recent=!group&&games.find(x=>x.game===read('recent'))
  const pendingGame=read('lastPending')
  const unfinished=games.find(x=>x.game===pendingGame)
  const hero=tab==='all'&&games.length?btn(recent?'recent':'shuffle','<img alt="" src="/play/'+bannerPrefix()+(recent?bannerName(recent.game):'shuffle')+'.webp"><span><small>'+(recent?'آخرین بازی':'پیشنهاد کی بُرد؟')+'</small><b>'+(recent?'یه دست '+esc(recent.title)+'؟':'یه دست بازی کنیم؟')+'</b><strong>'+(recent?'دوباره بازی کن':'انتخاب تصادفی')+'</strong></span>','feature'):''
  const shelf=group=>'<div class="shelf">'+group.map(x=>btn('select-'+x.game,'<img alt="" src="/play/'+bannerPrefix()+bannerName(x.game)+'.webp">'+(['HAFT','JARIME'].includes(x.game)?'<i class="fresh">جدید</i>':'')+'<b>'+esc(x.title)+'<small>'+(x.range?fa(x.range)+' نفر':playerRange(x.game))+'</small></b>','tile')).join('')+'</div>'
  return '<section class="library">'+
    Object.entries(state.openGames||{}).map(([id,label])=>btn('reopen:'+id,'بازگشت · '+esc(label),'gold')).join('')+
    (stopped?btn('retry','اتصال دوباره'):'')+
    (valid(invitation)?btn('invite'+invitation,'دعوت به میز '+invitation,'gold'):'')+
    '<div class="filters"><nav class="tabs">'+Object.entries(tabs).map(([k,t],i)=>btn('tab-'+k,icon(['pad','world','disconnected','cards','die','people'][i])+t,k===tab?'chosen':'')).join('')+'</nav>'+btn('group',group?fa(group)+' نفر':icon('sliders')+'<span class="visuallyHidden">چند نفرید؟</span>','filter')+'</div>'+(unfinished&&tab!=='online'?btn('resume:'+unfinished.game,'ادامهٔ '+esc(unfinished.title),'gold'):'')+hero+
    (tab==='offline'?'<small class="cacheState"><span>در حال ذخیرهٔ بازی‌ها…</span><b>آمادهٔ بازی بدون اینترنت</b></small>':'')+
    (tab==='all'&&!group&&read('recentSix',[]).length>1?'<details><summary>بازی‌های اخیر</summary>'+shelf(read('recentSix',[]).map(id=>games.find(g=>g.game===id)).filter(Boolean))+'</details>':'')+
    '<input type="search" class="hubSearch" aria-label="جست‌وجوی بازی" placeholder="جست‌وجوی بازی" autocomplete="off">'+
    shelf(games)+'<p class="missingGame" hidden>بازی پیدا نشد</p>'+
    (!games.length?group?btn('resetGroup','همهٔ بازی‌ها'):btn('reload','تلاش دوباره برای دریافت بازی‌ها'):'')+
    '</section><footer>'+btn('findGame',icon('quick')+'جست‌وجو')+btn('help',icon('help')+'روش بازی')+btn('install',icon('install')+'نصب روی گوشی')+'</footer><nav class="dock">'+btn('home',icon('pad')+'بازی‌ها','chosen')+btn('kb:tables',icon('die')+'میزها')+btn('kb:people',icon('people')+'دوستان'+(state.contacts?.requests.length?' · '+fa(state.contacts.requests.length):''))+'</nav>'
}
let identity=null,identityTimer,identityPending=false
const identityInvite=(new URLSearchParams(location.search).get('who')||'').toUpperCase()
function identityMenu(){
  const initial=valid(identityInvite)?identityInvite:''
  modal('من کی‌ام؟ • چند گوشی','<div class="whoHero">🏷️</div><p>با هم توی یک جمع بازی کنید. هر گوشی اینترنت می‌خواد و نیازی به وای‌فای مشترک نیست. اتاق بعد از یک ساعت بدون حرکت بسته می‌شه.</p>'+
    '<input id="who-code" dir="ltr" maxlength="6" aria-label="کد اتاق" placeholder="ABCDEF" value="'+initial+'">'+btn('who-join','ورود به اتاق','gold')+
    btn('who-create','ساخت • ۱۰ سؤال')+btn('who-long','ساخت • ۲۰ سؤال'))
  dialog.dataset.panel='identity'
}
async function identityMove(op){
  if(identityPending)return
  const previous=identity
  const code=document.getElementById('who-code')?.value.trim().toUpperCase()||previous?.code||''
  const word=document.getElementById('who-word')?.value.trim()||''
  if(op==='suggest'){
    const field=dialog.querySelector('#who-word')
    if(!field)return
    const before=field.value
    try{
      const data=await sourceFor('who_am_i')
      const options=data.map(x=>x.word).filter(x=>x&&x.length<=30&&x!==before)
      if(!field.isConnected||field.value!==before)return
      if(!options.length)return notify('پیشنهاد تازه‌ای پیدا نشد')
      field.value=options[Math.floor(Math.random()*options.length)]
      field.dispatchEvent(new Event('input'))
    }catch{notify('بانک کلمات در دسترس نیست')}
    return
  }
  if(op==='join'&&!valid(code))return notify('کد شش حرفی رو وارد کن')
  if(op==='word'&&!word)return notify('یه کلمه بنویس')
  if(op==='share'){
    const url=location.origin+'/play/?who='+previous.code
    try{if(navigator.share)await navigator.share({url});else{await navigator.clipboard.writeText(url);notify('لینک کپی شد')}}catch{}
    return
  }
  clearTimeout(identityTimer)
  identityPending=true
  try{
    const v=await request('identity',{op:op==='long'?'create':op,limit:op==='long'?20:10,code,word:op==='word'?word:'',round:previous?.round||0,remaining:previous?.remaining||0})
    if(!dialog.open || identity!==previous || state.match)return
    identity=v
    if(op==='view'&&JSON.stringify(previous)===JSON.stringify(v))return
    if(op==='view'&&previous?.phase==='write'&&v.phase==='write'&&v.target&&v.target===previous.target&&v.round===previous.round)return
    const names='<div class="whoSeats">'+v.names.map((n,i)=>'<div><span>🏷️</span><b>'+esc(n)+'</b><small>'+fa(v.scores[i])+' امتیاز</small></div>').join('')+'</div>'
    const others=v.others.map(x=>'<p>'+esc(x)+'</p>').join('')
    const body=v.phase==='waiting'?names+btn('who-share','فرستادن لینک')+(v.host&&v.names.length>1?btn('who-start','شروع','gold'):'منتظر شروع بازی'):
      v.phase==='write'?(v.target?'<section class="whoWrite"><small>راند '+fa(v.round)+'</small><div class="whoHero">🤫</div><label>یواشکی برای '+esc(v.target)+' یه کلمه بنویس!<small>آدم معروف، شخصیت کارتونی یا هر اسمی که همه بشناسن</small><input id="who-word" autocomplete="off" placeholder="مثلاً فردوسی" maxlength="30"></label>'+btn('who-suggest','پیشنهاد از بانک محتوا','plain')+btn('who-word','فرستادم 🤐','gold')+'</section>':'منتظر بقیه…'):
      v.phase==='ask'?others+(v.answered?'منتظر بقیه…':'<p>هویت خودت رو با سؤال‌های بله یا نه پیدا کن. '+fa(v.remaining)+' سؤال باقی مونده.</p>'+btn('who-ask','یک سؤال پرسیدم')+btn('who-solved','حدس زدم','gold')+btn('who-pass','نمی‌دونم')):
      names+others+(v.host?btn('who-start','دور بعدی'):'')
    modal('من کی‌ام؟ • '+esc(v.code),body)
    dialog.dataset.panel='identity'
    const input=dialog.querySelector('#who-word')
    if(input){
      const submit=dialog.querySelector('[data-action="who-word"]')
      input.oninput=()=>{submit.disabled=!input.value.trim()}
      input.oninput()
    }
  }catch(e){if(op!=='view'||navigator.onLine)notify(e.message);if(op==='view'&&navigator.onLine)identity=null}
  finally{
    identityPending=false
    if(identity && dialog.open)identityTimer=setTimeout(()=>identityMove('view'),2500)
  }
}
dialog.addEventListener('close',()=>{clearTimeout(identityTimer);identity=null})
const lan=lanParty({record:remember,dialog,modal,btn,esc,fa,notify,other:game=>
  (['NAMES','INFILTRATOR','MAFIA','who_am_i'].includes(game)?btn('phone','بازی نوبتی با یک گوشی','plain'):'')+
  (game==='who_am_i'?btn('who','اتاق اینترنتی با لینک','plain'):'')})
function gameMenu(game){
  turnSeconds=game==='BACKGAMMON'?180:30
  custom={}
  picked=modes.find(x=>x.game===game && x.preferred)||extras.find(x=>x.game===game)
  if(group)picked=modes.find(x=>x.game===game&&x.size===group&&x.variant===picked.variant)||picked
  manual=true
  goal=picked.defaultGoal
  const one=(!group||!away)&&tab!=='online'&&((picked.onlyLocal&&game!=='who_am_i')||['SPY','DOOZ','BACKGAMMON','LUDO','HAFT','JARIME'].includes(game))
  const glyphs={
    robot:'M11 3h2v3h3a4 4 0 0 1 4 4v7a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3v-7a4 4 0 0 1 4-4h3zM7 10v3h3v-3zM14 10v3h3v-3zM8 16v1.5h8V16zM1 10h2v6H1zM21 10h2v6h-2z',
    wifi:paths.wifi,people:'M8 4a3.5 3.5 0 1 0 .01 0M1 20v-3q0-4 7-4t7 4v3ZM14 5a3.5 3.5 0 1 1 0 5q2-2 0-5M15 13q8 0 8 4v3h-6v-3q0-2-2-4',
    rank:'M6 3h12v2h4v3q0 5-6 6l-3 2v3h4v2H7v-2h4v-3l-3-2q-6-1-6-6V5h4ZM4 7v1q0 3 3 4l-1-5ZM20 7h-2l-1 5q3-1 3-4Z'
  }
  const glyph=k=>glyphs[k]?'<svg aria-hidden="true" viewBox="0 0 24 24" fill="currentColor"><path fill-rule="evenodd" d="'+glyphs[k]+'"/></svg>':icon(k)
  const row=(action,symbol,label,hint)=>btn(action,'<i>'+glyph(symbol)+'</i><span>'+label+'<small>'+hint+'</small></span><b aria-hidden="true">‹</b>','modeRow')
  const offline=(one?row('phone','mobile','همین گوشی','همه کنار هم، بدون اینترنت'):'')+
    (!group&&!picked.party&&game!=='BACKGAMMON'&&tab!=='online'?row('practice','robot','با ربات','تمرین روی گوشی، بدون اینترنت'):'')+
    ((!group||!away)&&nearby[game]&&tab!=='online'?row('lan','wifi','چند گوشی نزدیک','وای‌فای مشترک یا هات‌اسپات'):'')
  const sizes=[...new Set(modes.filter(x=>x.game===game).map(x=>x.size))].sort((a,b)=>a-b)
  const range=game==='KHAJ'?'۲ یا ۴':fa(sizes.length>1?sizes[0]+' تا '+sizes.at(-1):sizes[0])
  const online=picked.onlyLocal||tab==='offline'||(group&&!away)?'':(
    row('host','people','با دوست‌ها از راه دور','میز خصوصی آنلاین · '+range+' نفر')+
    (group?'':row('quick','rank','حریف‌یابی آنلاین',picked.party?'حریف تصادفی · دوستانه':'حریف تصادفی یا رقابت رتبه‌دار')))
  const saved=tab!=='online'&&read('resume.'+game)?
    btn('resume:'+game,'ادامهٔ آخرین بازی','gold')+btn('slots:'+game,'نگه داشتن بازی فعلی · پنج ذخیرهٔ آخر','plain'):''
  modal('<img src="/play/'+bannerPrefix()+bannerName(game)+'.webp" alt=""><span>'+esc(picked.title)+'<small>چطوری بازی کنیم؟</small></span>',
    offline+online+
    btn('kb:guide:'+game,icon('book')+'راهنمای بازی','plain')+saved)
  prepareSheet()
}
function prepareSheet(){
  dialog.dataset.panel='modes'
  const close=dialog.querySelector('[data-action="close"]')
  close.setAttribute('aria-label','بستن')
  close.textContent='×'
  dialog.querySelector('h2').tabIndex=-1
  dialog.querySelector('h2').focus({preventScroll:true})
  dialog.scrollTop=0
}
function waiting(q){
  const teams=q.teamToken && q.host
  const badge={MAFIA:'🌙',INFILTRATOR:'🥸',NAMES:'✍️'}[q.game]
  return (badge?'<article class="groupLobby '+q.game+'"><div class="whoHero">'+badge+'</div><h2>لابی '+title(q):'<article><h2>'+title(q))+'</h2><p>'+goalLabel(q,q.goal)+' · '+fa(q.size)+' نفر · '+fa(q.elapsed)+' ثانیه</p>'+
    (responseMs!=null?'<small>پاسخ سرور • '+fa(responseMs)+' میلی‌ثانیه</small>':'')+
    (q.typicalWait!=null?'<p>انتظار معمول میزهای اخیر · '+fa(q.typicalWait)+' ثانیه</p>':'')+
    (q.listed?'<p>میز عمومی</p>':'')+
    (q.room?'<output>'+esc(q.room)+'</output>'+(q.qr?.length?btn('qr','نمایش کد تصویری'):'')+(q.game==='BACKGAMMON'?'<p>زمان هر نفر '+fa(q.turnSeconds/60)+' دقیقه</p>':q.game!=='JARIME'?'<p>نوبت '+fa(q.turnSeconds||30)+' ثانیه</p>':'')+'<p>لینک یا کد رو برای دوستت بفرست</p>'+btn('share','فرستادن لینک','gold')+btn('copy','کپی لینک'):'<p>در جست‌وجوی حریف…</p>')+
    (q.host?btn('kb:people','دعوت از دوستان'):'')+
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
  const handNo=m.offline?m.tally.wins[0]+m.tally.wins[1]+m.tally.draws+(m.breakMillis||r?0:1):0
  if(r&&m.offline){
    const i=r.winners[0]
    const note=i==null?'مساوی شد!':m.shared?m.players[1-i].name+' نوبت بعد حالشو بگیر! 😏':
      i===1?'این دفعه ربات زرنگ‌تر بود — تلافی کن! 😤':'دمت گرم، ربات رو حریف شدی! 🎉'
    return '<article class="localFinish doozFinish '+(i===1?'blueWinner':'')+'"><div class="winnerIcon">'+(!m.shared&&i===1?'🤖':'🏆')+'</div><h2>'+
      (i==null?'مساوی شد!':fa(m.players[i].name)+' برد!')+'</h2><strong>'+(i===1?'⭕ ':'❌ ')+fa(m.tally.wins[i??0])+' — '+fa(m.tally.wins[i===1?0:1])+(i===1?' ❌':' ⭕')+'</strong><p>'+
      fa(handNo)+' دست · '+fa(m.tally.draws)+' مساوی</p><p>'+esc(note)+'</p>'+btn('brag','پز بده!')+btn('again','دوباره بازی 🔁','gold')+
      btn('changeSetup','تغییر تنظیمات','plain')+btn('leave','بازگشت به خانه')+'</article>'
  }
  const status=r?(local?(!r.winners.length?'مساوی شد':esc(m.players[r.winners[0]].name)+' برد'):r.inactive!=null?'پایان بازی':!r.winners.length?'مساوی شد':r.winners.includes(m.seat)?'بردی!':'حریفت برد'):
    local?m.breakMillis?(win?(b[win[0]]==='X'?'❌':'⭕')+' این دست رو برد!':'مساوی شد'):'نوبت '+(m.turn?'⭕':'❌'):!ready?'اتصال مجدد…':m.holding?'مکث توافقی':m.paused?'منتظر بازگشت '+esc(m.paused):m.breakMillis?fa(m.scene.text):
    (m.turn===m.seat?'نوبت تو':'نوبت حریف')+' · '+fa(m.seconds)+' ثانیه'
  return '<section class="center gridGame'+(local?' practice':'')+'"><div class="row">'+m.players.map((p,i)=>'<div class="player '+(!r && m.turn===i?'active':'')+'">'+avatar(p.avatar,i?'owl':'fox')+'<span class="name">'+esc(p.frame||'')+(i===m.seat&&!m.shared&&!local?'تو':esc(p.name))+'</span>'+(local?'<strong>'+fa(m.tally.wins[i])+'</strong>':'')+'<b class="'+(i?'o':'x')+'">'+(i?'○':'×')+'</b></div>').join(local?'<small class="drawCount">🤝<br><b>'+fa(m.tally.draws)+'</b><br>مساوی</small>':'')+'</div>'+
    '<p>'+(local?'دست '+fa(handNo)+' · تا '+fa(m.goal||1)+' برد':m.scene.table.map(fa).join(' · '))+'</p><h2 class="turn" role="status">'+status+'</h2>'+(!local&&!r?'<progress max="'+(m.paused?60:m.missed?Math.min(m.turnSeconds||30,20):m.turnSeconds||30)+'" value="'+m.seconds+'"></progress>':'')+'<div class="board">'+(win?'<svg data-trim="'+esc(m.players[b[win[0]]==='X'?0:1]?.trim||'')+'" class="victory" viewBox="0 0 300 300"><line x1="'+(50+win[0]%3*100)+'" y1="'+(50+Math.floor(win[0]/3)*100)+'" x2="'+(50+win[2]%3*100)+'" y2="'+(50+Math.floor(win[2]/3)*100)+'"/></svg>':'')+
    [...b].map((c,i)=>'<button aria-label="خانه '+fa(i+1)+' '+c+'" data-action="cell'+i+'" class="'+(win?.includes(String(i))?'win':'')+'" '+
      (c!=='.'||r||m.offline&&(m.breakMillis||m.turn!==m.seat)||(!local&&(!ready||pending||m.paused||m.breakMillis||!m.scene.moves.some(x=>x.key===String(i))))?'disabled':'')+'>'+(c==='.'?'':'<i data-trim="'+esc(m.players[c==='X'?0:1]?.trim||'')+'" class="'+c.toLowerCase()+'"></i>')+'</button>').join('')+'</div>'+
    (local&&!r&&m.breakMillis&&!m.lastLine?'<div class="nextBoard"><span>'+(win?'🎉':'🤝')+'</span><b>'+status+'</b><small>'+fa(m.players[0].name)+' '+fa(m.tally.wins[0])+' — '+fa(m.tally.wins[1])+' '+fa(m.players[1].name)+'</small>'+btn('nextBoard','دست بعدی 👉')+'</div>':'')+
    (!local&&!r?btn('doozChat',icon('help')+esc(m.chat.at(-1)||'یه چیزی بگو…')):'')+(r?resultBanner(m,avatar,esc)+(r.winners.includes(m.seat)&&r.inactive==null?btn('brag','پز بده!'):'')+'<p>'+fa(r.reason||'')+(r.receipt?'<br>'+fa(esc(r.receipt)):'')+(r.delta!=null?' · تغییر رتبه '+fa(r.delta):'')+'</p>'+
      (local||r.replay&&!r.proposal?(r.requested?.includes(m.seat)?'<p>منتظر پاسخ حریف</p>':btn('again','دوباره بازی کنیم','gold')):'')+btn('leave','بازگشت'):
      btn(local?'leave':'resign',local?'پایان بازی':'تسلیم','plain'))+'</section>'
}
function resultText(m){
  return m.result.winners.length?'برنده · '+m.result.winners.map(i=>m.players[i]?.name).join(' و '):m.result.reason||'مساوی'
}
let updateAvailable=false
function offerUpdate(){
  if(updateAvailable&&!local&&!state.match&&!state.queue&&document.body.classList.contains('home')&&!main.querySelector('[data-action="updateNow"]')){
    main.querySelector('header')?.insertAdjacentHTML('afterend',btn('updateNow','نسخهٔ جدید آماده‌ست · به‌روزرسانی','gold'))
  }
}
function draw(){
  if(local?.loading)return
  const m=local||state.match, table=state.standings?.table
  let bar=document.getElementById('table-controls')
  const controls=local?{}:m?.controls||{}
  let nextMenu=document.getElementById('next-game')
  const result=m?.result
  if(local||!Object.keys(result?.rematches||{}).length)nextMenu?.remove()
  else{
    if(!nextMenu){
      nextMenu=document.createElement('details')
      nextMenu.id='next-game'
      document.body.append(nextMenu)
    }
    const proposal=result.proposal
    const html='<summary>'+(proposal?'پیشنهاد • '+fa(result.rematches[proposal]):'تغییر بازی، هدف یا تیم')+'</summary>'+
      (proposal?((result.requested.includes(m.seat)?'منتظر بقیه':btn('rematch-'+proposal,'قبول پیشنهاد'))+btn('rematch-cancel','لغو پیشنهاد')):
        Object.entries(result.rematches).map(([k,v])=>btn('rematch-'+k,fa(v))).join(''))
    if(nextMenu.dataset.html!==html){nextMenu.innerHTML=html;nextMenu.dataset.html=html;nextMenu.open=!!proposal}
  }
  if(!controls.no&&!controls.resume&&!controls.return)bar?.remove()
  else {
    if(!bar){
      bar=document.createElement('div')
      bar.id='table-controls'
      document.body.append(bar)
    }
    const html=Object.entries(controls).map(([key,title])=>btn('table-'+key,esc(title))).join('')
    if(bar.dataset.html!==html){bar.dataset.html=html;bar.innerHTML=html}
  }
  const prize=m?.offline&&m.result?.winners?.some(i=>m.players?.[i]?.winx==='winxGold')
  const trophy=document.getElementById('goldVictory')
  if(!prize)trophy?.remove()
  else if(!trophy){
    const fx=document.createElement('div')
    fx.id='goldVictory'
    fx.textContent='✨ 🏆 ✨'
    document.body.append(fx)
  }
  if(m?.result)remember(m.id,m.game||'DOOZ',resultText(m),!local,session?.seed)
  musicSwitch(!!m)
  tune(m?'kalamz_music_round1.wav':'kalamz_music_menu.mp3')
  if(m?.game==='DOOZ'&&m.seq&&main.dataset.lastStone!==m.id+'-'+m.seq){
    main.dataset.lastStone=m.id+'-'+m.seq
    sound('desk_stone.wav')
  }
  document.body.classList.toggle('home',!m&&!state.queue&&!table)
  const header='<header><img src="/play/icon-180.png" alt=""><b>کی بُرد؟</b>'+(!m&&!state.queue&&!table?btn('joinMenu',icon('key')+'ورود به میز','joinTop'):'')+
    (m||state.queue?'':btn('account',(user?avatar(state.wallet?.rare||user.avatar):icon('account'))+(user?'<i class="presence '+(ready?'live':'')+'" aria-label="'+(ready?'آنلاین':'در انتظار اتصال')+'"></i>':'')+'<span class="name">'+esc(user?(state.wallet?.wearing||'')+user.displayName:'ورود و ثبت‌نام')+'</span>'))+'</header>'
  if(m && (!local||m.offline) && m.game!=='DOOZ'){
    main.dataset.key=''
    const previousFelt=m.offline&&m.result&&m.scene?.khaj?main.querySelector('.KHAJ .felt'):null
    cards.render(main,m,title(m),m.offline||ready,!m.offline&&!!pending)
    decorateDesk(main,m,title(m),{btn,fa,avatar,esc})
    const khajEnd=main.querySelector('.khajEnd')
    if(previousFelt&&khajEnd&&!previousFelt.isConnected){
      previousFelt.inert=true
      previousFelt.setAttribute('aria-hidden','true')
      khajEnd.before(previousFelt)
    }
    return
  }
  cards.reset()
  if(m && !m.result && !local && main.dataset.key===JSON.stringify([m.id,m.seq,m.turn,m.seat,m.scene,m.chat,m.paused,!!m.breakMillis,ready,pending])){
    const countdown=main.querySelector('.gridGame progress')
    if(countdown)countdown.value=m.seconds
    if(ready && !m.paused && !m.breakMillis)main.querySelector('.turn').textContent=(m.turn===m.seat?'نوبت تو':'نوبت حریف')+' · '+fa(m.seconds)+' ثانیه'
    return
  }
  main.dataset.key=m&&!m.result&&!local?JSON.stringify([m.id,m.seq,m.turn,m.seat,m.scene,m.chat,m.paused,!!m.breakMillis,ready,pending]):''
  if(m?.result?.winners.includes(m.seat)&&!main.querySelector('.recap,.doozFinish'))celebrate()
  const sameBoard=!!main.querySelector('.board')
  const old=main.querySelectorAll('.board i')
  const prev=[...old].map(el=>[el.parentElement.dataset.action,el])
  main.innerHTML=(m?'<header class="gridTitle"><b>دوز</b>'+(!local?'<small>'+(m.ranked?'رتبه‌دار':'دوستانه')+'</small>':'')+'</header>':header)+(m?game(m):state.queue?waiting(state.queue):table?
    '<article><h2>برترین‌های '+(state.standings.overall?'کلی':esc(library().find(x=>x.game===state.standings.game)?.title))+'</h2><div class="chips">'+btn('season',state.standings.lifetime?'این فصل':'همیشگی')+btn('friendsOnly',state.standings.friends?'همه':'دوستان')+'</div>'+(table.mine?'<p class="myRank">'+esc(table.mine.name)+' · امتیاز تو '+fa(table.mine.score.elo)+(table.mine.position?'':' · '+fa(Math.max(0,10-table.mine.score.games))+' بازی تا ورود به جدول')+'</p>':'')+(table.mine?.position?'<p>رتبهٔ تو '+fa(table.mine.position)+' · جزو '+fa(Math.ceil(table.mine.position*100/Math.max(1,table.qualified)))+'٪ برتر</p>':'')+'<ol>'+table.rows.map(row=>'<li class="'+(row.self?'live':'')+'">'+fa(row.position)+' · '+esc(row.name)+'<b>'+fa(row.score.elo)+'</b></li>').join('')+'</ol>'+(!table.rows.length?'هنوز رتبه‌ای ثبت نشده':'')+btn('back','بازگشت')+'</article>':lobby())
  offerUpdate()
  if(sameBoard)main.querySelector('.board')?.classList.add('stable')
  for(const [key,el] of prev){
    const piece=main.querySelector('[data-action="'+key+'"] i')
    if(piece?.className.split(' ')[0]===el.className.split(' ')[0])piece.classList.add('placed')
  }
}

async function showVersions(){
  modal('نسخهٔ وب و اندروید','<section class="versions">'+
    '<p>وب در حال اجرا <bdi>'+webRelease+'</bdi></p><p>شناسهٔ بیلد وب <code>'+webBuild+'</code></p>'+
    '<p class="androidRelease">اندروید مرجع این بیلد <bdi>'+webRelease+' ('+androidCode+')</bdi></p>'+
    '<p class="syncState" role="status">بررسی نسخهٔ سرور…</p>'+
    '<small>شمارهٔ اندروید از پروژه خوانده می‌شود. برای مقایسه با گوشی خودت، شمارهٔ نسخهٔ نصب‌شده رو از اطلاعات برنامه وارد کن.</small>'+
    '<input aria-label="نسخهٔ نصب‌شدهٔ اندروید" placeholder="مثلاً 1.7.4" dir="ltr" maxlength="24" autocomplete="off">'+
    '<p class="compareResult" aria-live="polite"></p>'+btn('versions','بررسی دوباره','plain')+'</section>')
  const box=dialog.querySelector('.versions'),input=box.querySelector('input'),status=box.querySelector('.syncState')
  input.oninput=()=>{
    const version=input.value.trim().replace(/[۰-۹]/g,c=>String(c.charCodeAt(0)-1776)).replace(/[٠-٩]/g,c=>String(c.charCodeAt(0)-1632)).replaceAll('٫','.')
    box.querySelector('.compareResult').textContent=!version?'':!/^\d+\.\d+\.\d+$/.test(version)?'شمارهٔ سه‌بخشی رو وارد کن':version===webRelease?'شمارهٔ نسخهٔ گوشی و وب یکسانه':'شمارهٔ نسخهٔ گوشی و وب فرق داره'
  }
  try{
    const response=await fetch('/health',{cache:'no-store'})
    if(!response.ok)throw Error()
    const live=await response.json()
    if(!dialog.open||!box.isConnected)return
    if(!live.webBuild||!live.release||!live.androidCode)throw Error()
    box.querySelector('.androidRelease').innerHTML='اندروید مرجع سرور <bdi>'+esc(live.release)+' ('+esc(live.androidCode)+')</bdi>'
    status.dataset.synced=String(live.webBuild===webBuild&&live.release===webRelease&&live.androidCode===androidCode)
    status.textContent=live.release!==webRelease||live.androidCode!==androidCode?'انتشار اندروید و وب فعلی متفاوته':live.webBuild!==webBuild?'شمارهٔ انتشار یکیه، ولی بیلد وب روی سرور فرق داره':'شمارهٔ انتشار یکیه و وب به‌روزه'
    if(status.dataset.synced==='false'){
      status.insertAdjacentHTML('beforeend','<br>بیلد روی سرور <code>'+esc(live.webBuild)+'</code>')
      navigator.serviceWorker?.getRegistration().then(reg=>reg?.update()).catch(()=>{})
    }
  }catch{status.textContent='ارتباط با سرور برقرار نشد. وضعیت به‌روز بودن مشخص نیست.'}
}
function menuSheet(title,hint,rows){
  modal('<span>'+title+'<small>'+hint+'</small></span>',rows.filter(Boolean).map(([key,symbol,label,note])=>
    btn(key,'<i>'+icon(symbol)+'</i><span>'+label+'<small>'+note+'</small></span><b aria-hidden="true">‹</b>','modeRow')).join(''))
  prepareSheet()
}
function profileMenu(){
  menuSheet(user?esc((state.wallet?.wearing||'')+user.displayName):'حساب من',
    user?fa(state.wallet?.coins??0)+' سکه':'',[
      ['manageAccount','account',user?'حساب من':'ورود یا ثبت‌نام','پروفایل و مدیریت حساب'],
      user&&['kb:career','sliders','کارنامه','نتیجهٔ بازی‌ها و رتبهٔ من'],
      ['kb:ranks','rank','رتبه‌بندی','برترین بازیکن‌ها و دوستان'],
      user&&!user.isGuest&&['kb:shop','die','فروشگاه','جایزهٔ روزانه، مأموریت‌ها و نشان‌ها'],
      ['kb:cup','shuffle','جام دوستان','قرعه‌کشی و ثبت برنده‌ها روی این دستگاه'],
      ['kb:teams','shuffle','تیم‌کشی','تقسیم بازیکن‌ها به تیم‌ها'],
      ['kb:banks','cards','بانک محتوا','کلمه‌ها، سؤال‌ها و دسته‌های من'],
      ['kb:guide','book','راهنمای بازی‌ها','قوانین و نکته‌ها'],
      ['preferences','gear','تنظیمات','ظاهر، صدا و تنظیمات بازی']
    ])
}
function account(){
  modal(user?esc((state.wallet?.wearing||'')+user.displayName):'ورود به بازی',
    (!user?btn('guest','ادامه به‌عنوان مهمان','gold'):'<p>'+fa(Object.values(state.ratings??{}).reduce((sum,r)=>sum+r.games,0))+' بازی · '+fa(state.wallet?.coins??0)+' سکه</p>')+
    (user?.isGuest?'<p>برای حفظ دسترسی به حساب مهمان، قبل از خروج یا پاک کردن داده‌های مرورگر حساب بساز.</p>':'')+
    (!user||user.isGuest?btn('login','ورود با حساب قبلی')+btn('register','ساخت حساب'):'')+
    (user&&!user.isGuest?btn('recoveryKey','ساخت کد بازیابی'):'')+(user?btn('kb:profile','حساب من · مدیریت آواتار'):'')+(user?btn('logout','خروج از حساب'):''))
}
// Keep local defaults separate from queue sizes and explicit group filters.
function openLocal(next){
  mode=next
  if(picked.party)return begin(mode)
  if(!group&&['UNO','HAFT','JARIME','HOKM'].includes(picked.game)){
    const preferred=modes.find(x=>x.game===picked.game&&x.variant===picked.variant&&x.size===(picked.game==='HOKM'?3:4))
    if(preferred){picked=preferred;goal=preferred.defaultGoal}
  }
  const target={UNO:200,HOKM:picked.size===3?17:7,SHELEM:500,DOOZ:3}[picked.game]
  if(picked.goals.includes(target))goal=target
  return picked.game==='BACKGAMMON'?boardVariants():settings()
}
function setupPage(title,content,game){
  modal(title,content)
  dialog.dataset.panel='setup'
  const head=dialog.querySelector('h2')
  const back=dialog.querySelector('[data-action=close]')
  back.textContent=game==='JARIME'||game==='HAFT'?'خروج':'→'
  back.setAttribute('aria-label','برگشت')
  head.prepend(back)
  head.insertAdjacentHTML('beforeend',btn('setupGuide:'+game,'؟','setupHelp'))
  if(game==='BACKGAMMON'&&!dialog.querySelector('.variantPicker')){
    const setup=dialog.querySelector('.tableSetup')
    const timer=setup.querySelector('select[data-pref=minutes]')
    const row=document.createElement('div')
    row.className='chips'
    for(const opt of Array.from(timer.options).reverse()){
      const button=document.createElement('button')
      button.type='button'
      button.textContent=opt.text
      button.classList.toggle('chosen',opt.selected)
      button.onclick=()=>{custom.minutes=opt.value;settings()}
      row.append(button)
    }
    timer.hidden=true
    timer.after(row)
    const title=({DEFAULT:'تخته‌نرد کلاسیک',DUTCH:'تخته‌نرد هلندی',IRANI:'تخته‌نرد ایرانی',HYPER:'هایپرگامون'})[picked.variant]
    setup.querySelector('.boardSymbol').insertAdjacentHTML('afterend','<h3>'+esc(title||picked.label)+'</h3>')
    const select=setup.querySelector('[data-action=boardVariants]')
    select.textContent='تغییر مدل'
    const local=setup.querySelector('.localOptions')
    local.insertAdjacentHTML('afterend','<p>چطوری بازی می‌کنید؟</p><div class="duo">'+
      btn('startPhone','🤝<b>همین گوشی</b>هر دو نفر نوبتی روی یک گوشی')+btn('lan','📶<b>دو گوشی</b>وای‌فای یا هات‌اسپات')+'</div>'+
      btn('startPractice','تمرین با ربات','plain'))
    setup.querySelector('.gold').remove()
    setup.querySelector('.setupNearby')?.remove()
    setup.append(select)
  }
  if(game==='LUDO'||game==='DOOZ'){
    const setup=dialog.querySelector('.tableSetup')
    const local=setup.querySelector('.localOptions')
    const intro=setup.querySelector('h3')
    const modes=game==='DOOZ'?'<div class="duo">'+btn('phone','👥<b>دو نفره</b>نوبتی، همین گوشی',mode==='phone'?'chosen':'')+btn('practice','🤖<b>با ربات</b>حریف هوشمند',mode==='practice'?'chosen':'')+'</div>':''
    intro.insertAdjacentHTML('afterend','<small>'+(game==='LUDO'?'برای هر رنگ بگو کی بازی می‌کنه: آدم، ربات یا خالی':'سه‌تا مهره‌ت رو توی یه خط بچین — سطری، ستونی یا قطری!')+'</small>'+modes)
    const nearbyButton=setup.querySelector('.setupNearby')
    if(nearbyButton){
      intro.parentNode.insertBefore(nearbyButton,setup.querySelector('.duo')?.nextSibling||intro.nextSibling.nextSibling)
      nearbyButton.innerHTML='📶 <span>چند گوشی<small>با دوستات روی وای‌فای یا هات‌اسپات · هر کس با گوشی خودش</small></span>'
    }
    if(game==='DOOZ'){
      const names=setup.querySelector('input')
      setup.insertBefore(local,names)
      names.insertAdjacentHTML('beforebegin','<b>کی‌ها بازی می‌کنن؟</b>')
      if(mode==='practice')names.insertAdjacentHTML('afterend','<div class="botName">⭕ ربات · <span></span></div>')
    }
    for(const select of local.querySelectorAll('select')){
      const group=document.createElement('div')
      group.className='playerOptions'
      group.setAttribute('role','group')
      group.setAttribute('aria-label',select.parentNode.firstChild.textContent.trim())
      for(const opt of select.options){
        const button=document.createElement('button')
        button.type='button'
        button.textContent=opt.text+({human:' 🙂',bot:' 🤖',EASY:' 🙂',MEDIUM:' 😎',HARD:' 🤖'}[opt.value]||'')
        button.dataset.value=opt.value
        button.onclick=()=>{
          select.value=opt.value
          select.dispatchEvent(new Event('input',{bubbles:true}))
        }
        group.append(button)
      }
      select.after(group)
      select.hidden=true
      const refresh=()=>{
        for(const button of group.children)button.setAttribute('aria-pressed',String(button.dataset.value===select.value))
        if(select.dataset.pref==='level')setup.querySelector('.botName span').textContent=select.selectedOptions[0].text
        const name=select.closest('.row')?.querySelector('input')
        if(name){
          name.hidden=select.value==='empty'
          name.disabled=select.value==='bot'
          name.placeholder=select.value==='bot'?'ربات':name.getAttribute('aria-label')
        }
      }
      select.oninput=refresh
      refresh()
    }
  }
  head.tabIndex=-1
  head.focus({preventScroll:true})
}
function boardVariants(){
  const labels={
    DEFAULT:['🏛️','تخته‌نرد کلاسیک','همون تخته‌ی همیشگی: چیدمان استاندارد، زدن و بستن و مارس!'],
    DUTCH:['🌷','تخته‌نرد هلندی','صفحه خالیه! اول باید هر ۱۵ مهره رو وارد کنی و تا مهره‌ای به خونه‌ت نرسه، حق زدن نداری.'],
    HYPER:['⚡','هایپرگامون','فقط ۳ مهره برای هر نفر — کوتاه، تند و پرهیجان!'],
    IRANI:['🏺','تخته‌نرد ایرانی','بدون دوبل، دست به مهره — سگ‌مارس ۳ امتیازه!']
  }
  const options=modes.filter(x=>x.game==='BACKGAMMON')
  setupPage('تخته‌نرد','<section class="tableSetup variantPicker" data-cover="BACKGAMMON">'+
    setupHeading('BACKGAMMON')+'<h3>تخته‌نرد</h3><p>کدوم روش رو بازی می‌کنی؟</p>'+
    [...new Set(options.map(x=>x.variant))].map(v=>{
      const [icon,title,desc]=labels[v]||['🎲',esc(options.find(x=>x.variant===v).label),'']
      return btn('variant-'+v,'<i>'+icon+'</i><span>'+title+'<small>'+desc+'</small></span>','boardChoice')
    }).join('')+'</section>','BACKGAMMON')
}
let turnSeconds=30
function settings(){
  const choices=modes.filter(x=>x.game===picked.game)
  const sizes=[...new Set(choices.map(x=>x.size))]
  const variants=[...new Set(choices.map(x=>x.variant))]
  const chips=values=>'<div class="chips">'+values.join('')+'</div>'
  if(mode==='practice'||mode==='phone'){
    const {game,size,variant}=picked
    const practice=mode==='practice'
    const names=['LUDO','BACKGAMMON','JARIME','HAFT'].includes(game)?'':playerField(0,practice?'اسم تو':'بازیکن ۱')+(practice?'':playerField(1,'بازیکن ۲'))
    const counts=sizes.filter(n=>choices.some(x=>x.size===n&&x.variant===variant))
    const selection=(title,html)=>'<div class="setupLine"><b>'+title+'</b>'+html+'</div>'
    const model=(v)=>{
      const label=esc(choices.find(x=>x.variant===v).label)
      const hints={DEFAULT:'چیدمان معمولی · ۱۵ مهره برای هر نفر',DUTCH:'ورود مهره‌ها از بیرون زمین',HYPER:'بازی سریع با سه مهره',IRANI:'قوانین ایرانی'}
      return btn('variant-'+v,(game==='SHELEM'?(label.includes('بدون')?'غیرفعال':'فعال'):label)+(game==='BACKGAMMON'?'<small>'+hints[v]+'</small>':''),v===variant?'chosen':'')
    }
    const sizeLine=game==='LUDO'||counts.length<2?'':selection('چند نفرید؟',chips(counts.map(n=>btn('size-'+n,fa(n)+' نفر',n===size?'chosen':''))))
    const models=game==='BACKGAMMON'?btn('boardVariants',esc(picked.label)+' · تغییر مدل','plain'):variants.length<2?'':selection(game==='JARIME'?'جریمهٔ هر اشتباه':game==='SHELEM'?'پاداش شلم':'مدل بازی',chips(variants.map(model)))
    const goals=picked.goals.length<2?'':selection(game==='JARIME'?'تعداد دسته‌های ورق':game==='HOKM'&&size===3?'سقف بدهی':game==='DOOZ'?'تا چند برد؟':'تا چند امتیاز؟',chips(picked.goals.map(n=>btn('goal'+n,n&&['HOKM','SHELEM','UNO'].includes(game)?fa(n):goalLabel(picked,n),n===goal?'chosen':''))))
    const simple=game==='HAFT'||game==='JARIME'
    const rules=simple?'<div class="quickRules">'+guides[game.toLowerCase()].map((line,i,list)=>
      i%2||i===list.length-1?'<p>'+esc(line)+'</p>':'<h4>'+esc(line)+'</h4>').join('')+'</div>':''
    const counter=simple?'<div class="seatCounter">'+
      (size>Math.min(...counts)?btn('size-'+(size-1),'−','plain'):'')+
      '<b>'+fa(size)+' نفر</b>'+(size<Math.max(...counts)?btn('size-'+(size+1),'+','plain'):'')+'</div>':''
    const details=game==='KHAJ'?(size===4?'یار روبه‌رو با تو هم‌تیمه. خاج، سور و امتیازها رو با هم جمع می‌کنید.':'تک به تک با ربات · تا ۶۲ امتیاز'):
      game==='HOKM'&&size===3?'مردابادی · سهمیه‌های ۳، ۵ و ۹ با طلب و بدهی':
      game==='SHELEM'?'با پاداش شلم، تیمی که همهٔ ۱۶۵ امتیاز رو بگیره، ۳۳۰ امتیاز می‌بره.':
      game==='UNO'&&variant==='DEFAULT'?'هم‌رنگ یا هم‌شماره بازی کن و دستت رو خالی کن.':picked.hint
    const caption=details?'<p>'+esc(details)+'</p>':''
    setupPage(esc(picked.title)+(practice&&!simple?' با ربات':''),
      '<section class="tableSetup" data-cover="'+game+'">'+setupHeading(game)+names+
      '<div class="setupChoices">'+(game==='SHELEM'?'<b>تو و یارت مقابل دو ربات · ۴ نفره</b>':'')+(counter||sizeLine)+
      (['JARIME','SHELEM'].includes(game)?goals+models+caption:models+caption+goals)+'</div>'+
      localOptions()+(!simple&&nearby[game]?btn('lan',icon('wifi')+'چند گوشی نزدیک','setupNearby'):'')+
      btn(practice?'startPractice':'startPhone',simple?(practice?'بازی با ربات':'شروع روی همین گوشی'):'شروع '+esc(picked.title),'gold')+rules+'</section>',game)
    return
  }
  modal(esc(picked.title)+' · '+(mode==='phone'?'همین گوشی':mode==='practice'?'ربات آفلاین':mode==='bots'?'بازی با ربات':mode==='host'?'ساخت میز':'حریف‌یابی'),
    (variants.length>1?'<p>مدل بازی</p>'+chips(variants.map(v=>btn('variant-'+v,esc(choices.find(x=>x.variant===v).label),v===picked.variant?'chosen':''))):'')+
    '<p>'+esc(partyHints[picked.game]||picked.hint)+'</p>'+
    '<p>'+(picked.game==='HOKM'?'مدل حکم':'تعداد بازیکن‌ها')+'</p>'+chips(sizes.filter(n=>choices.some(x=>x.size===n&&x.variant===picked.variant)).map(n=>{
      const label=variants.length===1?choices.find(x=>x.size===n).label:''
      return btn('size-'+n,fa(n)+' نفر '+esc(label),n===picked.size?'chosen':'')
    }))+
    (picked.goals.length>1?'<p>'+(picked.game==='JARIME'?'تعداد بسته‌های ورق':picked.game==='HOKM'&&picked.size===3?'سقف بدهی':picked.game==='DOOZ'?'تا چند برد؟':'تا چند امتیاز؟')+'</p>'+chips(picked.goals.map(n=>btn('goal'+n,goalLabel(picked,n),n===goal?'chosen':''))):'')+
    (mode==='host'&&picked.game==='BACKGAMMON'?'<p>زمان کل هر بازیکن</p>'+chips([120,180].map(n=>btn('timer-'+n,fa(n/60)+' دقیقه',turnSeconds===n?'chosen':''))):mode==='host'&&picked.game!=='JARIME'?'<p>زمان نوبت میز دوستانه</p>'+chips([15,30,45,60].map(n=>btn('timer-'+n,fa(n)+' ثانیه',turnSeconds===n?'chosen':''))):'')+
    (mode==='host'&&picked.teams?chips([btn('teams','انتخاب هم‌تیمی',manual?'chosen':''),btn('random','تیمی تصادفی',!manual?'chosen':'')]):'')+
    (mode==='bots'?btn('startBots','شروع بازی با ربات','gold'):mode==='host'?btn('create','ساخت اتاق و دعوت','gold')+btn('listed','ساخت میز عمومی'):btn('queue','حریف تصادفی · دوستانه','gold')+btn('bots','تمرین با ربات روی سرور','plain')+(picked.party?'':btn('ranked',user.isGuest?'ثبت‌نام برای بازی رتبه‌دار' :'بازی رتبه‌دار'))))
}
function play(i){
  const m=state.match
  if(!m || pending || !m.scene.moves.some(x=>x.key===i))return
  pending=send('PLAY',{id:m.id,seq:m.seq+1,value:i})
  draw()
}
window.addEventListener('popstate',()=>{
  if(dialog.open)return dismissSheet()
  if(local?.game==='BACKGAMMON'&&!local.result)return endSession(false)
  if(!local&&state.match?.game==='BACKGAMMON'&&!state.match.result)action('minimize')
})
async function action(key){
  if(key==='privateGames')return modal('ساخت میز خصوصی','<div class="shelf">'+library().filter(g=>!g.onlyLocal).map(g=>
    btn('kb:host:'+g.game,'<img alt="" src="/play/'+bannerPrefix()+bannerName(g.game)+'.webp"><b>'+esc(g.title)+'</b>','tile')).join('')+'</div>')
  if(!user&&(key==='kb:people'||key==='kb:ranks'||key==='manageAccount'))return action('login')
  if(key.startsWith('nearGame:')){
    const game=key.slice(9)
    gameMenu(game)
    return lan('lan',game)
  }
  if(key==='lan'||key.startsWith('lan-'))return lan(key,picked.game)
  if(key==='minimize'&&state.match&&!local)return send('CONTROL',{id:state.match.id,value:'minimize'})
  if(key.startsWith('reopen:')&&!local){
    dialog.close()
    return send('CONTROL',{id:key.slice(7),value:'reopen'})
  }
  if(key.startsWith('rematch-')&&state.match?.result)return send('REMATCH',{id:state.match.id,value:key.slice(8)})
  if(key.startsWith('timer-')){turnSeconds=Number(key.slice(6));return settings()}
  if(key==='qr'){
    const rows=state.queue?.qr||[]
    const path=rows.flatMap((row,y)=>[...row].map((v,x)=>v==='1'?'M'+x+' '+y+'h1v1h-1z':'')).join('')
    return modal('ورود به میز','<svg viewBox="-4 -4 37 37" width="222" shape-rendering="crispEdges"><rect x="-4" y="-4" width="37" height="37" fill="white"/><path fill="black" d="'+path+'"/></svg>')
  }
  if(key==='updateNow'){
    if(!local&&!state.match&&!state.queue)location.reload()
    return
  }
  if(key==='logout'&&user?.isGuest&&!confirm('با خروج، دسترسی به حساب مهمان رو از دست می‌دی. خارج می‌شی؟'))return
  if(key.startsWith('slots:')||key.startsWith('dropSlot:')){
    const [op,game,seed]=key.split(':')
    if(op==='dropSlot'&&confirm('این ذخیره حذف بشه؟')&&!removeSlot(game,Number(seed)))notify('حذف انجام نشد')
    return modal('پنج ذخیرهٔ آخر',slots(game).map(x=>'<article>'+esc(x.config.title)+' · '+(x.savedAt?new Date(x.savedAt).toLocaleString('fa-IR'):'قدیمی')+btn('resume:'+game+':'+x.seed,'ادامه','gold')+btn('dropSlot:'+game+':'+x.seed,'حذف','danger')+'</article>').join('')||'ذخیره‌ای نداری')
  }
  if(key.startsWith('resume:')){
    const [,game,seed]=key.split(':')
    const data=slots(game).find(x=>!seed||x.seed===Number(seed))
    if(data?.group!=null)group=data.group
    if(!data)return
    picked=data.config;custom=data.custom;goal=data.goal;mode=data.mode
    return begin(data.couch,data)
  }
  if(key==='brag'){
    const m=local||state.match
    return shareWin(library().find(g=>g.game===m.game)?.title||'دوز',resultText(m),notify)
  }
  if(key.startsWith('setupGuide:')){
    const picker=!!dialog.querySelector('.variantPicker')
    await pages.act('guide',picked.game)
    const back=dialog.querySelector('[data-action=close]')
    back.dataset.action=picker?'boardVariants':'returnToSetup'
    back.textContent='برگشت به تنظیمات بازی'
    return
  }
  if(key==='returnToSetup')return settings()
  if(key.startsWith('kb:')){
    const [,k,arg]=key.split(':')
    if(k==='host'){gameMenu(arg);return action('host')}
    if(k==='stats')return showStats(modal,library,esc,fa)
    try{return await pages.act(k,arg)}catch(e){return notify(e.message)}
  }
  const phrases=['سلام! 👋','آفرین!','بازی خوبی بود','دوباره؟','خوش گذشت!','👏','😄','🤝',...(state.match?.reactions||[])]
  if(key.startsWith('table-') && state.match?.controls?.[key.slice(6)]){dialog.close();return send('CONTROL',{id:state.match.id,value:key.slice(6)})}
  if(key==='doozChat')return modal('گفتگو',Object.entries(state.match.controls||{}).map(([k,v])=>btn('table-'+k,esc(v))).join('')+state.match.chat.map(x=>'<p>'+esc(x)+'</p>').join('')+'<div class="chips">'+phrases.map((x,i)=>btn('say'+i,x)).join('')+'</div>'+btn('blockD','مسدود کردن حریف')+btn('reportD','گزارش رفتار آزاردهنده'))
  if(key==='blockD'||key==='reportD'||key.startsWith('say')){
    const m=state.match
    if(!m)return
    if(!key.startsWith('say')&&!confirm('تأیید می‌کنی؟'))return
    dialog.close()
    return key.startsWith('say')?send('QUICK',{id:m.id,value:phrases[+key.slice(3)]}):send(key==='blockD'?'BLOCK':'REPORT',{id:m.id,target:m.players[1-m.seat].username,value:key==='blockD'?'':'رفتار آزاردهنده'})
  }
  if(key==='home')return window.scrollTo({top:0,behavior:'smooth'})
  if(key==='findGame'){
    const games=catalog(modes.filter(x=>x.preferred),'all')
    modal('جست‌وجوی بازی','<input id="gameQuery" placeholder="نام بازی" autocomplete="off"><section id="gameMatches"></section>')
    const input=dialog.querySelector('#gameQuery')
    const norm=normalizeGame
    input.oninput=()=>{dialog.querySelector('#gameMatches').innerHTML=games.filter(g=>norm(g.title+' '+g.game).includes(norm(input.value))).map(g=>btn('select-'+g.game,esc(g.title))).join('')||'بازی پیدا نشد'}
    input.oninput();input.focus();return
  }
  if(key==='recent')return gameMenu(read('recent'))
  if(key==='shuffle')return gameMenu(randomGames[Math.floor(Math.random()*randomGames.length)].game)
  if(key==='season'||key==='friendsOnly'){
    const {game,lifetime,friends,overall}=state.standings
    return send('RANK',{game,overall,lifetime:key==='season'?!lifetime:lifetime,friends:key==='friendsOnly'?!friends:friends})
  }
  if(key==='group'){
    modal('چند نفرید؟','<form data-kind="group"><div class="stepper"><button type="button" aria-label="یک نفر بیشتر">+</button><output></output><button type="button" aria-label="یک نفر کمتر">−</button></div>'+
      '<input type="hidden" name="count"><input type="hidden" name="where"><div class="chips"><button type="button" value="here">کنار هم</button><button type="button" value="away">از راه دور</button></div><button class="gold">پیدا کردن بازی</button></form>'+(group?btn('resetGroup','حذف فیلتر جمع'):''))
    prepareSheet()
    const form=dialog.querySelector('form')
    let n=group||4,remote=away
    const [plus,minus,here,there]=form.querySelectorAll('[type=button]')
    function update(){
      form.elements.count.value=n
      form.elements.where.value=remote?'away':'here'
      form.querySelector('output').textContent=fa(n)+' نفر'
      plus.disabled=n>=99;minus.disabled=n<=2
      here.setAttribute('aria-pressed',String(!remote))
      there.setAttribute('aria-pressed',String(remote))
    }
    plus.onclick=()=>{n++;update()}
    minus.onclick=()=>{n--;update()}
    here.onclick=()=>{remote=false;update()}
    there.onclick=()=>{remote=true;update()}
    return update()
  }
  if(key==='resetGroup'){group=0;away=false;dialog.close();return draw()}
  if(key==='versions')return showVersions()
  if(key==='preferences')return preferences(modal,{counts:playCounts(),dialog,library,fa,esc,version:webRelease,notify})
  if(key.startsWith('tab-')){
    const nav=main.querySelector('.tabs'),pos=nav.scrollLeft
    tab=key.slice(4);if(tab==='online')away=true;if(tab==='offline')away=false
    draw()
    main.querySelector('.tabs').scrollLeft=pos
    return
  }
  if(key==='saveExit')return endSession(false)
  if(key==='reveal')return reveal?.()
  if(key==='phone'||key==='practice'){
    if(picked.game==='DOOZ'&&dialog.dataset.panel==='setup'){mode=key;return settings()}
    if(dialog.open&&dialog.dataset.panel==='modes')return dismissSheet(()=>openLocal(key))
    return openLocal(key)
  }
  if(key==='boardVariants'&&picked.game==='BACKGAMMON')return boardVariants()
  if(key==='startPhone'||key==='startPractice'){
    mode=key==='startPractice'?'practice':'phone'
    return begin(mode==='practice'?'bots':'phone')
  }
  if(local?.offline||local?.loading){
    if(key==='leave'||key==='confirm')return endSession()
    if(key==='again'){session.stop();return begin(mode==='practice'?'bots':'phone')}
    if(key==='resign')return modal('بازی رو تموم می‌کنی؟',btn('saveExit','ذخیره و خروج','gold')+btn('confirm','پایان بازی'))
    if(key==='changeSetup'&&local.result){endSession();return settings()}
    if(key==='nextBoard')return session.act(key)
    if(key.startsWith('cell'))return session.act(key.slice(4))
  }
  if(key==='reload')return boot()
  if(key.startsWith('desk:'))return cards.action(key.slice(5))
  if(key.startsWith('select-'))return gameMenu(key.slice(7))
  if(key.startsWith('partner'))return send('PARTNER',{id:state.queue.teamToken,seq:Number(key.slice(7))})
  if(key==='teams'||key==='random'){manual=key==='teams';return settings()}
  if(key.startsWith('size-')||key.startsWith('variant-')){
    const variant=key.startsWith('variant-')?key.slice(8):picked.variant
    if(key.startsWith('size-')&&picked.game==='LUDO')for(let i=0;i<4;i++)delete custom['seat'+i]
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
  if(key.startsWith('who-'))return identityMove(key.slice(4))
  if(['who','host','quick','join','rank'].includes(key)&&!ready){
    afterLogin=key
    if(!user)return account()
    stopped=false
    connect()
    return notify('در حال اتصال…')
  }
  if(key.startsWith('goal')){goal=Number(key.slice(4));return settings()}
  switch(key){
    case 'close':afterLogin='';dismissSheet();break
    case 'retry':stopped=false;connect();draw();break
    case 'help':return pages.act('guide')
    case 'intro':return modal('روش بازی','<p>بازی رو انتخاب کن و میز بساز یا وارد صف شو. برای بازی کردن کارت، یک بار انتخابش کن و دوباره لمسش کن یا به وسط میز بکش. در دوز هر نفر به نوبت یک خانهٔ خالی رو انتخاب می‌کنه. سه مهرهٔ هم‌شکل کنار هم در یک ردیف، ستون یا قطر برنده‌ست. برای بازی با دوستت میز بساز و لینک یا کدش رو بفرست.</p>')
    case 'install':return modal('نصب روی گوشی','<p>در سافاری آیفون روی اشتراک‌گذاری بزن. «افزودن به صفحهٔ اصلی» رو انتخاب کن و افزودن رو بزن.</p><p lang="en" dir="ltr">Share → Add to Home Screen → Add</p>')
    case 'account':afterLogin='';return profileMenu()
    case 'manageAccount':return account()
    case 'joinMenu':return menuSheet('ورود به میز','میز دوست‌هات رو پیدا کن',[
      ['join','key','ورود با کد','کد شش‌حرفی میز آنلاین'],
      ['nearGames','wifi','پیدا کردن میز نزدیک','روی وای‌فای مشترک یا هات‌اسپات']
    ])
    case 'nearGames':return modal('پیدا کردن میز نزدیک','<div class="shelf">'+library().filter(g=>nearby[g.game]).map(g=>
      btn('nearGame:'+g.game,'<img alt="" src="/play/'+bannerPrefix()+bannerName(g.game)+'.webp"><b>'+esc(g.title)+'</b>','tile')).join('')+'</div>')
    case 'who':return identityMenu()
    case 'guest':case 'logout':return login(key)
    case 'recoveryKey':case 'recover':{
      const issue=key==='recoveryKey'
      return modal(issue?'ساخت کد بازیابی':'تغییر رمز','<form data-kind="'+key+'">'+
        (issue?'<p>ساخت کد تازه کد قبلی رو باطل می‌کنه.</p>':'<p>کد یک‌بارمصرفی رو که از حساب گرفتی وارد کن. همهٔ نشست‌ها بسته می‌شن.</p><input name="username" autocomplete="username" placeholder="نام کاربری" required><input dir="ltr" name="code" autocomplete="off" placeholder="کد بازیابی" required>')+
        '<input type="password" dir="ltr" name="password" autocomplete="'+(issue?'current':'new')+'-password" placeholder="'+(issue?'رمز فعلی':'رمز تازه')+'" required><button>'+(issue?'ساخت کد':'تغییر رمز')+'</button></form>')
    }
    case 'login':case 'register':{
      const reg=key==='register'
      modal('حساب من','<article class="access"><div class="authIntro"><img src="/play/banner_uno.webp" alt=""><div><h3>کی بُرد؟ آنلاین</h3><small>حریف پیدا کن یا با دوستات بازی کن</small></div></div><div class="chips">'+
        btn('login','ورود',reg?'':'gold')+btn('register','ثبت‌نام',reg?'gold':'')+'</div><form data-kind="'+key+'">'+
        (reg?'<input name="displayName" aria-label="نام نمایشی" placeholder="نام نمایشی (اختیاری)">':'')+
        '<input name="username" autocomplete="username" dir="ltr" autocapitalize="none" placeholder="نام کاربری" aria-label="نام کاربری" required>'+
        (reg?'<small id="avail" role="status">۳ تا ۲۴ نویسه از حروف انگلیسی، رقم یا زیرخط</small>':'')+'<input name="password" dir="ltr" type="password" autocomplete="'+(reg?'new':'current')+'-password" aria-label="رمز عبور" placeholder="رمز عبور" required>'+(reg?'<small>اطلاعات شخصی‌ات رو توی نام نمایشی نذار.</small>':'')+'<details class="rules"><summary>قوانین و حریم خصوصی</summary><p>نام نمایشی و عکس پروفایلت رو بقیه می‌بینن. اطلاعات شخصی رو در نام و پاسخ‌ها ننویس. اطلاعات حساب، امتیازها و دوستی‌ها روی سرور ذخیره می‌شن. خروج از حساب با حذف حساب فرق داره. برای حذف دائمی حساب از کارنامه اقدام کن.</p></details><button class="gold">'+(reg?'ساخت حساب':'ورود به حساب')+'</button></form>'+(!user?btn('guest','ورود به‌عنوان مهمان')+'<small>مهمان بدون رمز وارد می‌شه. بعد از خروج نمی‌تونی به همون حساب برگردی.</small>':'')+btn('recover','رمز رو فراموش کردی؟','plain')+'</article>')
      dialog.dataset.panel='auth'
      const field=dialog.querySelector('[name=password]')
      const eye=document.createElement('button')
      eye.type='button'
      eye.className='showPassword'
      eye.setAttribute('aria-label','نمایش رمز عبور')
      eye.setAttribute('aria-pressed','false')
      eye.innerHTML='<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M2 12Q12 -3 22 12Q12 27 2 12Z"/><circle cx="12" cy="12" r="3"/></svg>'
      eye.onclick=()=>{
        field.type=field.type==='password'?'text':'password'
        eye.setAttribute('aria-pressed',String(field.type==='text'))
      }
      const wrap=document.createElement('div')
      wrap.style.position='relative'
      field.before(wrap)
      wrap.append(field,eye)
      return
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
      dialog.close();return send('QUEUE',{game:picked.game,variant:picked.variant,size:picked.size,goal,ranked:true})
    case 'listed':
      if(!confirm('نام و میزت برای بقیه دیده می‌شه و همه می‌تونن وارد بشن. میز عمومی بسازم؟'))return
      dialog.close();return send('HOST',{game:picked.game,variant:picked.variant,size:picked.size,goal,turnSeconds,listed:true,value:picked.teams&&manual?'teams':''})
    case 'queue':case 'create':dialog.close();return send(key==='create'?'HOST':'QUEUE',{game:picked.game,variant:picked.variant,size:picked.size,goal,turnSeconds:key==='create'?turnSeconds:30,ranked:false,value:key==='create'&&picked.teams&&manual?'teams':''})
    case 'join':return modal('ورود به میز','<form data-kind="join"><input id="code" name="code" aria-label="کد شش‌حرفی" autocomplete="off" placeholder="ABCDEF" required value="'+invite+'"><button class="gold">پیوستن</button></form>'+(invite?'<a href="kibord://join/'+invite+'">باز کردن در اپ اندروید</a>':''))
    case 'rank':return (dialog.close(),send('RANK',{game:picked.game,lifetime:true}))
    case 'back':return send('OPEN')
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
    case 'again':case 'leave':return send(key.toUpperCase(),{id:state.match.id})
  }
}
document.addEventListener('click',e=>{
  const button=e.target.closest('[data-action]')
  if(button)action(button.dataset.action)
})
dialog.addEventListener('cancel',event=>{
  afterLogin=''
  if(dialog.dataset.panel==='modes'){event.preventDefault();dismissSheet()}
})
dialog.addEventListener('submit',e=>{
  // The nearby desk owns its answer form. It must not reach account submission.
  if(e.defaultPrevented||dialog.classList.contains('lanTable'))return
  e.preventDefault()
  const kind=e.target.dataset.kind,data=Object.fromEntries(new FormData(e.target))
  if(kind==='group'){group=+data.count;away=data.where==='away';tab=away?'online':'offline';dialog.close();return draw()}
  if(['search','teams','bank','delete','cup'].includes(kind))return pages.submit(kind,data)
  if(kind==='recoveryKey'||kind==='recover'){
    const button=e.target.querySelector('button')
    if(button.disabled)return
    button.disabled=true
    const issue=kind==='recoveryKey'
    request(issue?'me/recovery':'auth/recover',data).then(result=>{
      if(!button.isConnected)return
      modal(issue?'کد بازیابی':'رمز تغییر کرد',issue?'<p>این کد یک‌بارمصرف رو جای امن نگه دار. تا ۱۸۰ روز اعتبار داره و دوباره نمایش داده نمی‌شه.</p><code dir="ltr" style="user-select:all;overflow-wrap:anywhere">'+esc(result.code)+'</code>':'<p>با رمز جدید وارد شو و کد تازه بگیر.</p>'+btn('login','ورود'))
    }).catch(err=>{button.disabled=false;notify(err.message)})
    return
  }
  if(kind==='register'&&!data.displayName?.trim())data.displayName=data.username.trim()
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
  bankOwner(user)
  if(local)return
  draw()
  if(user){afterLogin=invite?'join':valid(identityInvite)||identityInvite==='NEW'?'who':'';connect()}
  else if(valid(identityInvite)||identityInvite==='NEW')action('who')
  else if(invite)action('join')
  if(new URLSearchParams(location.search).get('version')==='1'&&!invite&&!identityInvite&&!state.match&&!state.queue)showVersions()
}
boot()
if('serviceWorker' in navigator){
  let controlled=!!navigator.serviceWorker.controller
  navigator.serviceWorker.addEventListener('controllerchange',()=>{
    document.body.classList.add('cached')
    if(controlled){updateAvailable=true;offerUpdate()}
    controlled=true
  })
  navigator.serviceWorker.register('/play/sw.js').then(reg=>{
    const report=()=>{if(!local&&!state.match&&reg.active?.state==='activated')document.body.classList.add('cached')}
    navigator.serviceWorker.ready.then(report)
    const worker=reg.installing
    worker?.addEventListener('statechange',()=>{
      if(worker.state==='redundant'&&!local)notify('دانلود کامل نشد. برای بازی آفلاین دوباره با اینترنت وارد شو.')
      if(worker.state==='activated')document.body.classList.add('cached')
    })
  }).catch(()=>notify('ذخیرهٔ آفلاین انجام نشد'))
}
