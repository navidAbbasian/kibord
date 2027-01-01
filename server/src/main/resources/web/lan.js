import {nearby,settings,setup,makeMatch,nearbyDesk,identity} from './nearby.js'
import {sourceFor} from './studio.js'

// Only host ICE candidates. No STUN/TURN server, media or game traffic through the rendezvous.
const sleep=ms=>new Promise(resolve=>setTimeout(resolve,ms))
const secret=()=>Array.from(crypto.getRandomValues(new Uint8Array(20)),b=>b.toString(16).padStart(2,'0')).join('')
function shuffled(items){
  const copy=items.slice()
  for(let i=copy.length-1;i>0;i--){
    const j=Math.floor(Math.random()*(i+1))
    ;[copy[i],copy[j]]=[copy[j],copy[i]]
  }
  return copy
}
function description(type,sdp){
  if(typeof sdp!=='string'||sdp.length>8192||!sdp.startsWith('v=0')||
    !/^m=application /m.test(sdp)||/^m=(?!application )/m.test(sdp)||
    /^a=candidate:(?!.* typ host)/m.test(sdp))throw Error('اطلاعات اتصال معتبر نیست')
  return {type,sdp}
}
async function gather(pc){
  await pc.setLocalDescription(pc.remoteDescription?await pc.createAnswer():await pc.createOffer())
  for(let i=0;i<60&&pc.iceGatheringState!=='complete';i++)await sleep(100)
  const sdp=pc.localDescription?.sdp||''
  if(!/^a=candidate:/m.test(sdp))throw Error('دسترسی مرورگر به شبکهٔ محلی رو بررسی کن')
  return sdp
}
export function lanParty({dialog,modal,btn,esc,fa,notify,record=()=>{},other=()=>"",initialRounds=3}){
  const desk=nearbyDesk({dialog,btn,esc,fa})
  let active
  const button=(key,label,cls='')=>btn('lan-'+key,label,cls)
  const input=(key,label)=>'<label>'+label+'<input autocomplete="off" id="lan-'+key+'" maxlength="'+(key==='name'?20:7)+'"></label>'
  const field=id=>dialog.querySelector('#lan-'+id)?.value.trim()||''
  function signal(op,data={}){
    const controller=new AbortController(),timeout=setTimeout(()=>controller.abort(),6500)
    return fetch('/api/v1/web/lan-invite',{method:'POST',signal:controller.signal,cache:'no-store',
      headers:{'X-KiBord-Web':'1','Content-Type':'application/json'},body:JSON.stringify({op,...data})})
      .then(r=>{if(!r.ok)throw Error('اتاق پیدا نشد یا کد منقضی شده');return r.json()})
      .finally(()=>clearTimeout(timeout))
  }
  function stop(){
    const a=active
    active=null
    if(!a)return
    desk.reset();a.core?.stop?.()
    if(a.room)signal('close',a.room).catch(()=>{})
    for(const pc of a.peers)pc.close()
  }
  dialog.addEventListener('close',()=>{if(!dialog.open||dialog.dataset.panel!=='lan')stop()})
  function open(game='INFILTRATOR'){
    const [title,min,max]=nearby[game]
    const nf=game==='INFILTRATOR',who=game==='who_am_i'
    const selection={variant:'DEFAULT',goal:settings(game,0).goals[0],minutes:3}
    stop()
    const a=active={peers:new Set(),players:[],phase:'lobby',round:0,rounds:initialRounds,bag:[],ticket:secret()}
    const alive=()=>a===active&&dialog.open&&dialog.dataset.panel==='lan'
    const show=body=>{
      if(a!==active)return
      desk.reset()
      modal(title+' · چند گوشی','<section class="lanRoom">'+body+'</section>')
      dialog.dataset.panel='lan'
      if(a.name){
        const exit=dialog.querySelector('[data-action=close]')
        exit.dataset.action='lan-exit'
        exit.textContent=a.host?'بستن میز':'خروج از میز'
      }
    }
    const fail=e=>{if(alive())notify(e instanceof TypeError?'اتصال برقرار نشد. وای‌فای و دسترسی شبکهٔ محلی رو بررسی کن.':e.message)}
    const manualField='<textarea id="lan-data" dir="ltr" maxlength="12500" placeholder="متن اتصال رو اینجا بچسبون"></textarea>'
    const transfer=sdp=>'<textarea dir="ltr" id="lan-out" readonly>'+btoa(sdp)+'</textarea>'+button('copy','کپی متن اتصال')+(navigator.share?button('share','فرستادن متن اتصال'):'')
    function menu(){
      show('<p>به یک وای‌فای یا هات‌اسپات وصل بشید. در هر دو دستگاه همین بازی و «چند گوشی نزدیک» رو انتخاب کنید. '+(game==='KHAJ'?'۲ یا ۴':min===max?fa(min):fa(min)+' تا '+fa(max))+' نفر، هر نفر با گوشی خودش.</p>'+
        input('name','اسم تو')+button('host','ساخت میز','gold')+input('code','کد میز دوستت')+button('join','ورود با کد')+
        '<small>کد کوتاه برای اتصال اولیه اینترنت می‌خواد. بازی روی شبکهٔ محلی ادامه پیدا می‌کنه.</small>'+
        button('manual','اتصال دستی بدون اینترنت','plain')+other(game))
    }
    function view(me){
      const result=a.phase==='result'
      return {game,selection,frame:a.core?.view(me),phase:a.phase,round:a.round,rounds:a.rounds,me,
        players:a.players.map(p=>({name:p.name,score:p.score,online:p.online,bridge:!!p.channel?.bridge,done:a.phase==='vote'?p.vote!=null:p.seen})),
        word:a.phase==='deal'&&!a.players[me].seen?a.players[me].word:undefined,
        result:result?a.result:undefined}
    }
    function render(v){
      if(!alive())return
      if((v.phase==='result'||v.frame?.result||v.frame?.end)&&a.recorded!==v.round){
        a.recorded=v.round
        record('nearby-'+secret(),game,'بازی روی شبکهٔ محلی')
      }
      a.view=v
      if(a.manualOpen)return
      if(v.phase==='playing'){
        if(v.players.some(p=>!p.online))return show('<p>منتظر اتصال دوبارهٔ '+v.players.filter(p=>!p.online).map(p=>esc(p.name)).join('، ')+'</p>'+(a.host?button('invite','اتصال دستی مهمان'):''))
        if(who){
          const f=v.frame,draft=field('word')
          const list=v.players.map((p,i)=>'<p>'+esc(p.name)+' · '+fa(f.scores[i])+(f.words[i]?' · '+esc(f.words[i]):'')+'</p>').join('')
          show(f.write?(f.target?'<label>یک اسم برای '+esc(f.target)+'<input id="lan-word" maxlength="30"></label>'+button('word','ثبت'):'منتظر بقیه') :
            list+(f.end?'<b>پایان دور</b>'+(a.host?button('again','دور بعد'):''):f.done?'منتظر بقیه':
            '<p>'+fa(f.left)+' سؤال باقی مونده</p>'+button('ask','یک سؤال پرسیدم')+button('solved','حدس زدم','gold')+button('pass','رد می‌کنم')))
          if(f.target)dialog.querySelector('#lan-word').value=draft
          return
        }
        if(v.frame.game!==game||v.frame.seat!==v.me)return
        return desk.render(v.frame,(key,data)=>a.act(key,data).catch(fail))
      }
      const mine=v.players[v.me]
      const rows=v.players.map((p,i)=>'<div><b>'+esc(p.name)+(i===v.me?' (تو)':'')+'</b><small>'+
        (!p.online?'قطع شده':v.phase==='lobby'?i===0?'میزبان':p.bridge?'اینترنتی':'محلی':v.phase==='result'?fa(p.score)+' امتیاز':p.done?'آماده':'در انتظار')+'</small>'+
        (a.host&&v.phase==='lobby'&&i?button('kick-'+i,'حذف','plain'):'')+'</div>').join('')
      const list='<div class="lanPlayers">'+rows+'</div>'
      const head='<p>دور '+fa(v.round)+' از '+fa(v.rounds)+'</p>'
      if(v.phase==='lobby'){
        if(!nf){
          const n=v.players.length,ok=settings(game,n).valid&&v.players.every(p=>p.online)
          const code=a.room?.code||a.code
          show((code?'<strong dir="ltr" class="lanCode">'+esc(code)+'</strong>':'')+list+
            setup(game,n,v.selection,a.host,fa)+(a.host?
              (ok?button('start','شروع بازی','gold'):'<p>منتظر بازیکن‌ها · '+(game==='KHAJ'?'۲ یا ۴':min===max?fa(min):fa(min)+' تا '+fa(max))+' نفر</p>')+
              button('invite','اتصال دستی مهمان','plain'):'<p>منتظر شروع بازی توسط میزبان</p>'))
          if(a.host)dialog.querySelectorAll('select').forEach(el=>el.onchange=()=>{
            selection[el.id.slice(4)]=el.id==='lan-variant'?el.value:+el.value
            publish()
          })
          return
        }
        const code=a.room?.code||a.code
        return show((code?'<strong dir="ltr" class="lanCode">'+esc(code)+'</strong><small>کد رو فقط به دوستات بده. مهمان اینترنتی با برچسب مشخص می‌شه.</small>':'')+
          list+(a.host?'<div class="chips">'+button('minus','−')+'<b>'+fa(v.rounds)+' دور</b>'+button('plus','+')+'</div>'+
          (v.players.filter(p=>p.online).length>=3?button('start','شروع بازی','gold'):'<p>منتظر حداقل ۳ بازیکن</p>')+
          button('invite','اتصال دستی مهمان','plain'):'<p>منتظر شروع بازی توسط میزبان</p>'))
      }
      const shortage=v.players.filter(p=>p.online).length<3
      const reconnect=(shortage?'<p>برای ادامه منتظر اتصال دوبارهٔ بازیکن‌ها هستیم.</p>':'')+(a.host&&v.players.some(p=>!p.online)?button('invite','اتصال دوبارهٔ مهمان','plain'):'')
      if(v.phase==='deal')return show(head+(mine.done?'<p>منتظر بقیهٔ بازیکن‌ها</p>'+list:
        '<p>گوشی رو فقط خودت ببین</p>'+(a.reveal===v.round?'<strong class="lanWord">'+esc(v.word)+'</strong>'+button('seen','دیدم، مخفی کن','gold'):button('reveal','دیدن کلمهٔ من','gold')))+reconnect)
      if(v.phase==='talk')return show(head+'<p>به نوبت سرنخ بدین. واژه رو مستقیم نگین.</p>'+list+
        (a.host?button('vote','شروع رأی‌گیری','gold'):'منتظر رأی‌گیری')+reconnect)
      if(v.phase==='vote')return show(head+(mine.done?'<p>رأی تو ثبت شد</p>'+list:'<p>به کی شک داری؟</p>'+
        v.players.map((p,i)=>i===v.me?'':button('pick-'+i,esc(p.name))).join(''))+reconnect)
      const r=v.result
      const high=Math.max(...v.players.map(p=>p.score))
      show(head+'<h3>'+(r.caught?'نفوذی پیدا شد':'نفوذی برنده شد')+'</h3><p>'+
        (r.accused<0?'رأی‌ها مساوی شد':'بیشترین رأی برای '+esc(v.players[r.accused].name))+'</p>'+
        '<p>نفوذی‌ها · '+r.hidden.map(i=>esc(v.players[i].name)).join('، ')+' · '+esc(r.other)+'</p><p>واژهٔ جمع · '+esc(r.word)+'</p>'+
        (v.round===v.rounds?'<h3>برنده · '+v.players.filter(p=>p.score===high).map(p=>esc(p.name)).join('، ')+'</h3>':'')+
        list+(a.host?button('next',v.round===v.rounds?'بازی دوباره':'دور بعد','gold'):'')+reconnect)
    }
    function publish(){
      if(!alive())return
      const online=a.players.filter(p=>p.online)
      const config=settings(game,a.players.length)
      if(!config.goals.includes(selection.goal))selection.goal=config.goals[0]
      if(!Object.prototype.hasOwnProperty.call(config.variants,selection.variant))selection.variant='DEFAULT'
      if(online.length>=3){
        if(a.phase==='deal'&&online.every(p=>p.seen))a.phase='talk'
        if(a.phase==='vote'&&online.every(p=>p.vote!=null)){
          const counts=a.players.map((_,i)=>online.filter(p=>p.vote===i).length)
          const leaders=counts.flatMap((n,i)=>n===Math.max(...counts)?[i]:[])
          const accused=leaders.length===1?leaders[0]:-1
          const caught=a.result.hidden.includes(accused)
          a.players.forEach((p,i)=>{const hidden=a.result.hidden.includes(i);if(caught!==hidden)p.score+=hidden?20:10})
          Object.assign(a.result,{caught,accused});a.phase='result'
        }
      }
      a.players.forEach((p,i)=>{if(!i)render(view(0));else if(p.channel?.readyState==='open')p.channel.send(JSON.stringify(view(i)))})
    }
    function deal(){
      if(a.players.filter(p=>p.online).length<3)return notify('حداقل ۳ نفر باید وصل باشن')
      if(a.phase==='lobby')a.players=a.players.filter(p=>p.online)
      if(a.phase==='result'&&a.players.some(p=>!p.online))return notify('اول منتظر اتصال دوبارهٔ بازیکن‌ها بمون')
      if(a.round===a.rounds){a.round=0;a.players.forEach(p=>p.score=0)}
      a.round++;a.phase='deal'
      if(!a.bag.length)a.bag=shuffled(a.words)
      const pair=a.bag.pop(),[word,other]=shuffled([pair.word,pair.similar])
      const hidden=shuffled(a.players.map((_,i)=>i)).slice(0,a.players.length>=9?2:1)
      a.result={hidden,word,other}
      a.players.forEach((p,i)=>Object.assign(p,{word:hidden.includes(i)?other:word,seen:false,vote:null}))
      publish()
    }
    function command(p,msg){
      if(!p.online||msg.round!==a.round)return
      if(msg.op==='play'&&a.phase==='playing'){
        const seat=a.players.indexOf(p)
        if(seat<0||a.players.some(p=>!p.online))return
        if(!a.core.act(seat,msg)){
          if(!seat)desk.notify('این حرکت مجاز نیست')
          else p.channel?.send(JSON.stringify({invalid:true}))
        }else if(who)publish()
        return
      }
      if(msg.op==='seen'&&a.phase==='deal'&&!p.seen)p.seen=true
      else if(msg.op==='pick'&&a.phase==='vote'&&p.vote==null&&Number.isInteger(msg.target)&&a.players[msg.target]&&a.players[msg.target]!==p)p.vote=msg.target
      else return
      publish()
    }
    const alternative=()=>a.code?button('bridge','ورود از طریق اینترنت با همین کد'):''
    function bridgeSocket(auth){
      const ws=new WebSocket((location.protocol==='https:'?'wss://':'ws://')+location.host+'/ws/lan-bridge')
      // The relay caps each frame at 4096 bytes. Bound both the chunks and their assembly.
      let partial=''
      const channel={readyState:'connecting',bridge:true,send:data=>{
        if(game==='INFILTRATOR')return ws.send(data)
        for(let i=0;i<data.length;i+=1000)ws.send((i+1000<data.length?'+':'=')+data.slice(i,i+1000))
      },close:()=>ws.close()}
      ws.onopen=()=>ws.send([auth.code,auth.id,auth.token].join(':'))
      ws.onmessage=e=>{
        if(e.data==='ready'){channel.readyState='open';channel.onopen();return}
        if(typeof e.data!=='string')return
        if(!['+','='].includes(e.data[0]))return channel.onmessage(e)
        partial+=e.data.slice(1)
        if(partial.length>(a.host?8192:131072))return ws.close()
        if(e.data[0]==='='){channel.onmessage({data:partial});partial=''}
      }
      ws.onclose=()=>{channel.readyState='closed';channel.onclose()}
      return channel
    }
    function peer(host,auth=null){
      if(a.peers.size>=24)throw Error('کمی صبر کن و دوباره امتحان کن')
      const pc=auth?bridgeSocket(auth):new RTCPeerConnection({iceServers:[]})
      a.peers.add(pc)
      const close=()=>{pc.close();a.peers.delete(pc)}
      const timer=setTimeout(()=>{if(pc.connectionState!=='connected'&&pc.readyState!=='open'){close();if(!host&&alive()&&pc===a.client)lost()}},90000)
      pc.onconnectionstatechange=()=>{if(pc.connectionState==='failed')close()}
      function lost(){
        show('<p>ارتباط با میز قطع شد. وای‌فای رو بررسی کن.</p>'+(a.code?button('retry','اتصال دوباره','gold')+alternative():'')+button('request','اتصال دستی'))
      }
      function bind(ch){
        let player
        ch.onopen=()=>{
          clearTimeout(timer)
          if(!host)ch.send(JSON.stringify({game,name:a.name,ticket:a.ticket}))
        }
        ch.onclose=()=>{
          clearTimeout(timer)
          close()
          if(!alive())return
          if(host&&player?.channel===ch){player.online=false;publish()}
          if(!host&&pc===a.client&&!a.denied)lost()
        }
        ch.onmessage=event=>{
          if(!alive()||typeof event.data!=='string'||event.data.length>(host?8192:131072))return
          let msg
          try{msg=JSON.parse(event.data)}catch{return}
          if(!msg||typeof msg!=='object')return
          if(!host){
            if(pc!==a.client)return
            if(msg.invalid)return desk.notify('این حرکت مجاز نیست')
            if(msg.denied){a.denied=true;show('<p>ورود ممکن نشد. اسم تکراری، میز پر یا بازی در جریانه.</p>');return}
            if((msg.game||'INFILTRATOR')===game&&Array.isArray(msg.players)&&msg.players[msg.me]){
              a.channel=ch;a.manualOpen=false;render(msg)
            }
            return
          }
          if(player){if(player.channel===ch)command(player,msg);return}
          const name=typeof msg.name==='string'?msg.name.trim():''
          if((msg.game||'INFILTRATOR')!==game||/[|<>&"]/.test(name)||a.starting){ch.send(JSON.stringify({denied:true}));setTimeout(close,300);return}
          player=a.players.find(p=>p.ticket===msg.ticket&&p.ticket)
          if(!player&&a.phase==='lobby'&&a.players.length<max&&typeof msg.ticket==='string'&&name&&name.length<=20&&
            /^[a-f0-9]{40}$/.test(msg.ticket)&&!a.players.some(p=>p.name.toLowerCase()===name.toLowerCase())){
            player={name,ticket:msg.ticket,score:0};a.players.push(player)
          }
          if(!player){ch.send(JSON.stringify({denied:true}));setTimeout(close,300);return}
          const old=player.channel
          Object.assign(player,{online:true,channel:ch})
          old?.close()
          publish()
        }
      }
      if(host&&auth)bind(pc)
      else if(host)pc.ondatachannel=e=>{if(e.channel.label==='nf')bind(e.channel);else e.channel.close()}
      else{
        const old=a.client
        a.client=pc;a.denied=false
        old?.close()
        bind(auth?pc:pc.createDataChannel('nf'))
      }
      return pc
    }
    async function answer(sdp){
      const offer=description('offer',sdp)
      const pc=peer(true)
      await pc.setRemoteDescription(offer)
      return gather(pc)
    }
    async function listen(){
      try{
        const room=await signal('create')
        if(!alive()){signal('close',room).catch(()=>{});return}
        a.room=room
        publish()
        while(alive()){
          if(a.phase!=='lobby'&&a.players.every(p=>p.online)){
            for(let i=0;i<25&&alive()&&a.players.every(p=>p.online);i++)await sleep(1000)
            if(!alive())break
          }
          try{
            const m=await signal('poll',room)
            if(!alive())break
            if(m.id){
              let sdp
              if(m.sdp==='bridge'){
                peer(true,{...room,id:m.id})
                sdp='bridge'
              }else{
                try{sdp=await answer(m.sdp)}catch{sdp='bridge'}
              }
              await signal('answer',{...room,id:m.id,sdp})
            }else await sleep(1100)
          }catch{
            if(alive()&&a.phase==='lobby')notify('ارتباط کد قطع شد. می‌تونی از اتصال دستی استفاده کنی.')
            await sleep(5000)
          }
        }
      }catch{if(alive())notify('کد در دسترس نیست. از اتصال دستی استفاده کن.')}
    }
    async function join(manual){
      show('<p>در حال اتصال به میز…</p>')
      if(!window.RTCPeerConnection)return show('<p>این مرورگر از اتصال مستقیم پشتیبانی نمی‌کنه.</p>'+alternative())
      const pc=peer(false)
      try{
        const sdp=await gather(pc)
        if(!alive()||a.client!==pc)return
        if(manual)return show('<p>۱. این درخواست رو به میزبان بده.</p>'+transfer(sdp)+'<p>۲. پاسخ میزبان رو وارد کن.</p>'+manualField+button('accept','تکمیل اتصال','gold'))
        const guest=await signal('offer',{code:a.code,sdp})
        for(let i=0;i<30&&alive()&&a.client===pc;i++){
          await sleep(1000)
          const res=await signal('read',{code:a.code,...guest})
          if(res.sdp==='bridge')throw Error('مرورگر میزبان به شبکهٔ محلی دسترسی نداره')
          if(res.sdp){
            await pc.setRemoteDescription(description('answer',res.sdp))
            return waitForLink(pc)
          }
        }
        throw Error('مهلت اتصال تمام شد')
      }catch(e){
        if(!alive()||a.client!==pc)return
        a.client=null;pc.close();a.peers.delete(pc)
        show('<p>کد و اتصال به شبکهٔ مشترک رو بررسی کن.</p>'+button('retry','تلاش دوباره')+alternative()+button('request','اتصال دستی'));fail(e)
      }
    }
    async function waitForLink(pc){
      await sleep(14000)
      if(alive()&&pc===a.client&&a.channel?.readyState!=='open'&&!a.denied){
        show('<p>گوشی‌ها به هم دسترسی ندارن. اجازهٔ شبکهٔ محلی مرورگر و تنظیمات وای‌فای رو بررسی کن.</p>'+button('retry','تلاش دوباره')+alternative())
      }
    }
    a.act=async (key,data)=>{
      const v=a.view
      if(key==='exit'){
        if(!v||confirm(a.host?'میز برای همه بسته بشه؟':'از میز خارج بشی؟')){stop();dialog.close()}
        return
      }
      if(key==='play'||who&&['word','ask','pass','solved'].includes(key)){
        if(v?.phase!=='playing'||key==='word'&&!field('word'))return
        const msg={op:'play',round:v.round,...(data||{key,input:field('word'),remaining:v.frame.left})}
        if(a.host)command(a.players[0],msg)
        else if(a.channel?.readyState==='open')a.channel.send(JSON.stringify(msg))
        return
      }
      if(key==='share'){
        try{await navigator.share({text:field('out')})}catch(e){if(e.name!=='AbortError')notify('متن رو کپی کن')}
        return
      }
      if(key==='copy'){
        const el=dialog.querySelector('#lan-out')
        el.select()
        try{await navigator.clipboard.writeText(el.value);notify('کپی شد')}catch{notify('متن انتخاب شد، کپی کن')}
        return
      }
      if(key==='manual'){const name=field('name');show('<p>متن اتصال رو با اشتراک‌گذاری محلی بین دو گوشی جابه‌جا کنید. برای هر مهمان جدا تکرار بشه.</p>'+input('name','اسم تو')+button('offline','میزبان می‌شم')+button('request','ساخت درخواست ورود'));dialog.querySelector('#lan-name').value=name;return}
      if(['host','offline','join','request'].includes(key)){
        const name=field('name')||a.name
        if(!name||/[|<>&"]/.test(name))return notify('اسمت رو بنویس')
        if(key==='join'&&!/^[A-Z2-9]{7}$/.test(field('code').toUpperCase()))return notify('کد ۷ کاراکتری رو وارد کن')
        a.name=name
        if(key==='join'){a.code=field('code').toUpperCase();return join(false)}
        if(key==='request')return join(true)
        if(a.loading)return
        a.loading=true
        try{
          if(nf)a.words=(await sourceFor('INFILTRATOR')).filter(p=>p.word&&p.similar)
          if(nf&&!a.words.length)throw Error('بانک کلمات نفوذی در دسترس نیست')
          if(!alive())return
          a.host=true;a.players=[{name,online:true,score:0}]
          publish()
          if(key==='host')listen()
        }finally{a.loading=false}
        return
      }
      if(key==='bridge'&&a.code){
        show('<p>در حال اتصال اینترنتی به میز…</p>')
        try{
          const guest=await signal('offer',{code:a.code,sdp:'bridge'})
          if(alive())peer(false,{...guest,code:a.code})
        }catch(e){if(alive())show('<p>کد معتبر نیست یا میز بسته شده.</p>'+alternative())}
        return
      }
      if(key==='retry')return join(!a.code)
      if(key==='accept'){
        await a.client.setRemoteDescription(description('answer',atob(field('data'))))
        show('<p>در حال اتصال…</p>');return waitForLink(a.client)
      }
      if(key==='reveal'){a.reveal=v.round;return render(v)}
      if(key==='seen'||key.startsWith('pick-')){
        const msg={op:key==='seen'?'seen':'pick',target:Number(key.slice(5)),round:v.round}
        if(a.host)command(a.players[0],msg)
        else if(a.channel?.readyState==='open')a.channel.send(JSON.stringify(msg))
        else notify('ارتباط قطع شده')
        return
      }
      if(!a.host)return
      if(key==='invite'){
        a.manualOpen=true
        return show('<p>درخواست مهمان رو اینجا وارد کن.</p>'+manualField+button('answer','ساخت پاسخ','gold')+button('back','برگشت به میز'))
      }
      if(key==='answer'){
        const sdp=await answer(atob(field('data')))
        if(alive()&&a.manualOpen)show('<p>پاسخ رو به همین مهمان بده و به میز برگرد.</p>'+transfer(sdp)+button('back','برگشت به میز'))
        return
      }
      if(key==='back'){a.manualOpen=false;return publish()}
      if(key==='vote'&&a.phase==='talk'){if(a.players.filter(p=>p.online).length<3)return notify('حداقل ۳ نفر باید وصل باشن');a.phase='vote';return publish()}
      if(key==='next'&&a.phase==='result')return deal()
      if(who&&key==='again'&&a.view.frame.end){
        a.round++;a.core=identity(a.players.map(p=>p.name),selection.goal,a.view.frame.scores)
        return publish()
      }
      if(a.phase!=='lobby'||a.starting)return
      if(!nf&&key==='start'){
        const names=a.players.map(p=>p.name)
        if(!settings(game,names.length).valid||a.players.some(p=>!p.online))return
        a.starting=true
        try{
          const core=who?identity(names,selection.goal,names.map(()=>0)):await makeMatch(game,names,selection,publish,secret())
          if(!alive())return
          a.core=core;a.round++;a.phase='playing'
          return who?publish():core.start()
        }finally{a.starting=false}
      }
      if(key==='start')return deal()
      if(key==='plus'||key==='minus')a.rounds=Math.max(1,Math.min(10,a.rounds+(key==='plus'?1:-1)))
      if(key.startsWith('kick-')){
        const i=Number(key.slice(5))
        if(i>0)a.players.splice(i,1)[0]?.channel?.close()
      }
      publish()
    }
    a.fail=fail

    menu()
  }
  dialog.addEventListener('cancel',e=>{
    if(dialog.dataset.panel==='lan'&&active?.name){e.preventDefault();active.act('exit')}
  })
  return (key,game)=>{
    if(key==='lan')return open(game)
    const session=active
    if(session)session.act(key.slice(4)).catch(session.fail)
  }
}
