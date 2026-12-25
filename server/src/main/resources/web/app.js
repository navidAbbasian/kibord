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
const avatar=(id,fallback='fox')=>'<img alt="" src="/play/avatar_'+(/^(fox|cat|bear|frog|lion|owl|duck|husky|panda)$/.test(id)?id:fallback)+'.webp">'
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
  old?.close()
}
function connect(){
  if(!user || stopped || local || socket || navigator.onLine===false)return
  clearTimeout(reconnect)
  const ws=socket=new WebSocket((location.protocol==='https:'?'wss://':'ws://')+location.host+'/ws/v2?client=web&process='+processId+'&generation='+(++generation))
  ws.onmessage=e=>{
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
    attempt=0
    ready=true
    if(next.note || next.match?.seq!==state.match?.seq || next.match?.id!==state.match?.id)pending=null
    if(next.match && !state.match || next.queue && !state.queue || next.match?.result)dialog.close()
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
function lobby(){
  const invitation=invite||state.invitations?.find(i=>i.game==='DOOZ')?.code
  return '<div class="hero"><div><h1>دوز</h1><small>دو نفره · آنلاین و حضوری</small></div><b class="'+(ready?'live':'')+'">'+
    (ready?'● آنلاین':user?(stopped?'نشست بسته شد':'در حال اتصال…'):'بدون ورود')+'</b></div><section>'+
    (stopped?btn('retry','اتصال دوباره'):'')+
    (valid(invitation)?btn('invite'+invitation,'دعوت به میز '+invitation,'gold'):'')+
    '<div class="grid">'+[['quick','حریف‌یابی'],['host','ساخت میز'],['join','ورود با کد'],['local','روی یک گوشی']].map(([key,title])=>btn(key,icon(key)+title)).join('')+'</div>'+
    btn('rank',icon('rank')+'برترین‌های دوز')+'</section><footer>'+btn('help',icon('help')+'روش بازی')+btn('install',icon('install')+'نصب روی گوشی')+'</footer>'
}
function waiting(q){
  return '<article><h2>'+(q.room?'میز خصوصی':'در جست‌وجوی حریف…')+'</h2><p>تا '+fa(q.goal)+' برد · '+fa(q.elapsed)+' ثانیه</p>'+
    (q.room?'<output>'+esc(q.room)+'</output><p>لینک یا کد رو برای دوستت بفرست</p>'+btn('share','فرستادن لینک','gold')+btn('copy','کپی لینک'):'')+
    (q.fill?btn('fill','بازی با کامپیوتر'):'')+btn('cancel','انصراف','plain')+'</article>'
}
const lines=['012','345','678','036','147','258','048','246']
const winner=b=>lines.find(l=>b[l[0]]!=='.' && [...l].every(i=>b[i]===b[l[0]]))
function game(m){
  const b=m.scene.dooz, win=winner(b), r=m.result
  const status=r?(local?(!r.winners.length?'مساوی شد':m.players[r.winners[0]].name+' برد'):r.inactive!=null?'پایان بازی':!r.winners.length?'مساوی شد':r.winners.includes(m.seat)?'بردی!':'حریفت برد'):
    local?'نوبت '+m.players[m.turn].name:!ready?'اتصال مجدد…':m.paused?'منتظر بازگشت '+esc(m.paused):m.breakMillis?fa(m.scene.text):
    (m.turn===m.seat?'نوبت تو':'نوبت حریف')+' · '+fa(m.seconds)+' ثانیه'
  return '<section class="center"><div class="row">'+m.players.map((p,i)=>'<div class="player '+(!r && m.turn===i?'active':'')+'">'+avatar(p.avatar,i?'owl':'fox')+'<span class="name">'+(i===m.seat?'تو':esc(p.name))+'</span><b class="'+(i?'o':'x')+'">'+(i?'○':'×')+'</b></div>').join('')+'</div>'+
    '<p>'+m.scene.table.map(fa).join(' · ')+'</p><h2 class="turn" role="status">'+status+'</h2><div class="board">'+
    [...b].map((c,i)=>'<button aria-label="خانه '+fa(i+1)+' '+c+'" data-action="cell'+i+'" class="'+(win?.includes(String(i))?'win':'')+'" '+
      (c!=='.'||r||(!local&&(!ready||pending||m.paused||m.breakMillis||!m.scene.moves.some(x=>x.key===String(i))))?'disabled':'')+'>'+(c==='.'?'':'<i class="'+c.toLowerCase()+'"></i>')+'</button>').join('')+'</div>'+
    (r?'<p>'+fa(r.reason)+(r.delta!=null?' · تغییر رتبه '+fa(r.delta):'')+'</p>'+
      (local||r.replay?(r.requested?.includes(m.seat)?'<p>منتظر پاسخ حریف</p>':btn('again','دوباره بازی کنیم','gold')):'')+btn('leave','بازگشت'):
      btn(local?'leave':'resign',local?'پایان بازی':'تسلیم','plain'))+'</section>'
}
function draw(){
  const m=local||state.match, table=state.standings?.table
  const header='<header><img src="/play/icon-180.png" alt=""><b>کی بُرد؟</b>'+
    (m||state.queue?'':btn('account',(user?avatar(user.avatar):icon('account'))+'<span class="name">'+esc(user?.displayName||'ورود و ثبت‌نام')+'</span>'))+'</header>'
  if(m && !m.result && !local && main.dataset.key===JSON.stringify([m.id,m.seq,m.turn,m.seat,m.scene,m.paused,!!m.breakMillis,ready,pending])){
    if(ready && !m.paused && !m.breakMillis)main.querySelector('.turn').textContent=(m.turn===m.seat?'نوبت تو':'نوبت حریف')+' · '+fa(m.seconds)+' ثانیه'
    return
  }
  main.dataset.key=m&&!m.result&&!local?JSON.stringify([m.id,m.seq,m.turn,m.seat,m.scene,m.paused,!!m.breakMillis,ready,pending]):''
  const old=main.querySelectorAll('.board i')
  const prev=[...old].map(el=>[el.parentElement.dataset.action,el])
  main.innerHTML=header+(m?game(m):state.queue?waiting(state.queue):table?
    '<article><h2>برترین‌های دوز</h2><ol>'+table.rows.map(row=>'<li class="'+(row.self?'live':'')+'">'+fa(row.position)+' · '+esc(row.name)+'<b>'+fa(row.score.elo)+'</b></li>').join('')+'</ol>'+(!table.rows.length?'هنوز رتبه‌ای ثبت نشده':'')+btn('back','بازگشت')+'</article>':lobby())
  for(const [key,el] of prev){
    const piece=main.querySelector('[data-action="'+key+'"] i')
    if(piece?.className.split(' ')[0]===el.className.split(' ')[0])piece.classList.add('placed')
  }
}

function account(){
  modal(user?esc(user.displayName):'ورود به بازی',
    (!user?btn('guest','ادامه به‌عنوان مهمان','gold'):'<p>'+fa(state.ratings?.DOOZ?.games??0)+' بازی · '+fa(state.wallet?.coins??0)+' سکه</p>')+
    (!user||user.isGuest?btn('login','ورود با حساب قبلی')+btn('register','ساخت حساب'):'')+
    (user?btn('logout','خروج از حساب'):''))
}
function settings(){
  modal(mode==='host'?'میز خصوصی':'حریف‌یابی','<p>چند برد برای قهرمانی؟</p><div class="row">'+
    [1,3,5].map(n=>btn('goal'+n,fa(n),n===goal?'chosen':'')).join('')+'</div>'+
    (mode==='host'?btn('create','ساخت میز','gold'):btn('queue','بازی دوستانه','gold')+btn('ranked',user.isGuest?'ثبت‌نام برای بازی رتبه‌دار':'بازی رتبه‌دار')))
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
  if(key.startsWith('goal')){goal=Number(key.slice(-1));return settings()}
  switch(key){
    case 'close':afterLogin='';dialog.close();break
    case 'retry':stopped=false;connect();draw();break
    case 'help':return modal('روش بازی','<p>هر نفر به نوبت یک خانهٔ خالی رو انتخاب می‌کنه. سه مهرهٔ هم‌شکل کنار هم در یک ردیف، ستون یا قطر برنده‌ست. برای بازی با دوستت میز بساز و لینک یا کدش رو بفرست.</p>')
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
    case 'host':case 'quick':dialog.close();mode=key;return settings()
    case 'ranked':if(user.isGuest){afterLogin='quick';return action('register')}
    case 'queue':case 'create':dialog.close();return send(key==='create'?'HOST':'QUEUE',{goal,ranked:key==='ranked'})
    case 'join':return modal('ورود به میز','<form data-kind="join"><input id="code" name="code" aria-label="کد شش‌حرفی" autocomplete="off" placeholder="ABCDEF" required value="'+invite+'"><button class="gold">پیوستن</button></form>'+(invite?'<a href="kibord://join/'+invite+'">باز کردن در اپ اندروید</a>':''))
    case 'rank':return send('RANK',{lifetime:true})
    case 'back':return send('OPEN')
    case 'local':return startLocal()
    case 'share':case 'copy':{
      const url=location.origin+'/play/?room='+state.queue.room
      try{
        if(key==='share'&&navigator.share)return await navigator.share({title:'دوز | کی بُرد؟',url})
        await navigator.clipboard.writeText(url)
        notify('لینک کپی شد')
      }catch(e){if(e.name!=='AbortError')modal('لینک میز','<input readonly dir="ltr" value="'+url+'">')}
      break
    }
    case 'cancel':case 'fill':return send(key.toUpperCase())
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
  try{user=await request('web/session')}catch{notify('اتصال به سرور برقرار نشد')}
  draw()
  if(user){afterLogin=invite?'join':'';connect()}
  else if(invite)action('join')
}
boot()
if('serviceWorker' in navigator)navigator.serviceWorker.register('/play/sw.js').catch(()=>notify('ذخیرهٔ آفلاین انجام نشد'))
