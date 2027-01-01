import {cardDesk} from './cards.js'

export const nearby={
  DOOZ:['دوز',2,2,{},[1,3,5]],
  BACKGAMMON:['تخته‌نرد',2,2,{DUTCH:'هلندی',HYPER:'هایپرگامون',IRANI:'ایرانی'},[3,1,5,7]],
  LUDO:['منچ',2,4,{SAFE_START:'شروع امن',UNLIMITED_SIX:'شش آزاد',SAFE_UNLIMITED:'امن و آزاد'}],
  UNO:['اونو',2,4,{SEVEN_ZERO:'هفت‌صفر',MERCILESS:'بی‌رحم',DRAW_UNTIL:'تا کارت مناسب',FORCED_PLAY:'بازی اجباری',MIXED_STACK:'جریمهٔ ترکیبی',ECLIPSE:'گرفتگی',SPARK:'جرقه',RELAY:'امدادی تیمی'},[0,200,500]],
  HOKM:['حکم',2,4,{},[3,5,7]],
  SHELEM:['شلم',4,4,{NO_BONUS:'بدون پاداش'},[500,1000,1165]],
  KHAJ:['هفت خاج',2,4],HAFT:['هفت خبیث',2,6],
  JARIME:['جریمه',2,10,{DOUBLE_FINE:'دو کارت',TRIPLE_FINE:'سه کارت'},[0,1,2,3,4]],
  NAMES:['اسم‌فامیل',2,12],MAFIA:['مافیا',5,10],SPY:['جاسوس',3,10],
  INFILTRATOR:['نفوذی',3,12],who_am_i:['من کی‌ام؟',2,8,{},[10,20]]
}
export function settings(game,n){
  const [,min,max,extra,defaults]=nearby[game]
  const variants={DEFAULT:({JARIME:'یک کارت',SHELEM:'با پاداش'})[game]||'کلاسیک',...extra}
  if(n!==4)delete variants.RELAY
  const goals=game==='HOKM'&&n===3?[17,11,21]:defaults||[0]
  return {valid:n>=min&&n<=max&&!(game==='KHAJ'&&n===3),variants,goals}
}
export function setup(game,n,selection,host,fa){
  const {variants,goals}=settings(game,n)
  function field(key,title,items){
    if(Object.keys(items).length<2)return ''
    return '<label>'+title+' '+(host?'<select id="lan-'+key+'">'+Object.entries(items).map(([v,label])=>
      '<option value="'+v+'"'+(String(selection[key])===v?' selected':'')+'>'+fa(label)+'</option>').join('')+'</select>':fa(items[selection[key]]))+'</label>'
  }
  const label={JARIME:'تعداد دسته',who_am_i:'سؤال',HOKM:n===3?'سقف بدهی':'هدف'}
  return field('variant','مدل',variants)+field('goal',label[game]||'هدف',Object.fromEntries(goals.map(x=>[x,x||(game==='JARIME'?'خودکار':'یک دست')])))+
    (game==='BACKGAMMON'?field('minutes','زمان هر نفر',{2:'۲ دقیقه',3:'۳ دقیقه'}):'')+
    (n===4&&(['KHAJ','HOKM','SHELEM'].includes(game)||selection.variant==='RELAY')?'<p>نفرات ۱ و ۳ در برابر ۲ و ۴</p>':'')
}

// The host keeps the engine and seed. Each peer receives only its own seat projection.
export async function makeMatch(game,names,{variant,goal,minutes},publish,id){
  const {LocalMatch,configureLocal}=await import('./offline.js')
  configureLocal(crypto.getRandomValues(new Int32Array(1))[0],'MEDIUM','')
  const core=new LocalMatch(game,variant,goal,names.join('|'))
  const players=names.map((name,i)=>({name,avatar:'fox owl frog lion husky cat panda bear duck'.split(' ')[i%9],frame:'',username:''}))
  const clocks=game==='BACKGAMMON'?[minutes*60000,minutes*60000]:[]
  let seq=0,job,stamp,ms=0,result=null,dead=false
  const now=()=>performance.now()
  function charge(){
    if(!clocks.length||ms||result||stamp==null)return
    const i=core.turn
    clocks[i]=Math.max(0,clocks[i]-(now()-stamp))
    stamp=now()
    if(!clocks[i])finish([1-i],'زمان '+names[i]+' تمام شد')
  }
  function finish(winners,reason){
    result={winners,reason,requested:[],replay:false,coins:0}
  }
  function show(){
    clearTimeout(job)
    if(dead)return
    if(!result&&!ms){
      if(core.pending&&!core.voting){
        core.act(core.turn,'@settle','',false)
        seq++
        ms=core.pause
      }
      const won=core.winners()
      if(won!=null&&!ms){
        const winners=won?won.split(',').map(Number):[]
        finish(winners,winners.length?winners.map(i=>names[i]).join(' و ')+' برنده شد':'مساوی')
      }
    }
    stamp=now()
    publish()
    if(result)return
    if(ms)job=setTimeout(()=>{ms=0;show()},ms)
    else if(clocks.length)job=setTimeout(()=>{charge();show()},clocks[core.turn]+5)
  }
  function act(seat,msg){
    if(dead||result||msg.seq!==seq||typeof msg.key!=='string'||msg.key.startsWith('@')||typeof msg.input!=='string'||msg.input.length>512)return false
    const social=game==='JARIME'&&/^(fine|yes|no):[0-9]+$/.test(msg.key)
    if(!social&&(ms||seat!==core.turn))return false
    charge()
    if(result){show();return false}
    try{core.act(seat,msg.key,msg.input,false)}catch{return false}
    seq++;ms=core.pause;show()
    return true
  }
  function view(seat){
    const pause=ms?Math.max(1,Math.ceil(ms-now()+stamp)):0
    return {game,id,seat,players,seq,variant,goal,turn:core.turn,scene:JSON.parse(core.view(seat,pause)),offline:true,nearby:true,
      chat:[],ranked:false,result,seconds:0,breakMillis:pause,clocks:clocks.map((v,i)=>Math.max(0,Math.ceil((v-(!ms&&i===core.turn&&!result?now()-stamp:0))/1000)))}
  }
  return {act,view,start(){ms=core.pause;show()},stop(){dead=true;clearTimeout(job)}}
}

export function identity(names,limit,scores){
  const n=names.length,rotation=1+Math.floor(Math.random()*(n-1))
  const words=Array(n).fill(''),left=Array(n).fill(limit),done=Array(n).fill(false)
  const target=i=>(i+rotation)%n
  return {
    view(i){
      return {write:words.includes(''),target:words[target(i)]?'':names[target(i)],left:left[i],done:done[i],scores,
        words:words.includes('')?[]:words.map((w,j)=>i===j&&!done[i]?'':w),end:done.every(Boolean)}
    },
    act(i,{key,input,remaining}){
      if(done[i]||remaining!==left[i])return false
      if(words.includes('')){
        if(key!=='word'||words[target(i)]||typeof input!=='string'||!input.trim()||input.length>30)return false
        words[target(i)]=input.trim()
      }else if(key==='ask')done[i]=--left[i]===0
      else if(key==='solved'||key==='pass'){
        if(key==='solved')scores[i]+=left[i]
        done[i]=true
      }else return false
      return true
    }
  }
}

// One renderer per document. The lobby dialog stays open for the entire connection.
export function nearbyDesk({dialog,btn,esc,fa}){
  let main,popup,desk,frame,clock,toast,act,wasHome
  const avatar=id=>'<img alt="" src="/play/avatar_'+(/^(fox|owl|frog|lion|husky|cat|panda|bear|duck)$/.test(id)?id:'fox')+'.webp">'
  function notify(message){
    const el=dialog.querySelector('.nearNotice')
    if(!el)return
    el.textContent=message
    clearTimeout(toast)
    toast=setTimeout(()=>el.textContent='',3000)
  }
  function modal(title,body){
    popup.innerHTML='<h2>'+esc(title)+'</h2>'+body+btn('dismiss','بستن','plain')
    popup.showModal()
  }
  function move(key,input=''){
    popup.close()
    act('play',{key,input,seq:frame.seq})
  }
  function click(e){
    e.stopPropagation()
    const key=e.target.closest('[data-action]')?.dataset.action
    if(!key)return
    if(key.startsWith('desk:'))return desk.action(key.slice(5))
    if(key.startsWith('cell'))return move(key.slice(4))
    if(key==='dismiss')return popup.close()
    if(key==='brag')return navigator.share?.({text:nearby[frame.game][0]+' · '+frame.result.reason})?.catch(()=>{})
    if(['resign','saveExit','leave','minimize'].includes(key))return act('exit')
  }
  function draw(){
    const m=frame
    if(!m)return
    if(m.game==='DOOZ'){
      main.innerHTML='<article><h2>دوز</h2><p>'+fa(m.scene.text)+'</p><p>'+fa(m.scene.table.join(' · '))+'</p><strong>'+
        fa(m.result?.reason||(m.turn===m.seat?'نوبت توئه':'نوبت '+m.players[m.turn].name))+'</strong><div class="nearGrid" dir="ltr">'+
        [...m.scene.dooz].map((x,i)=>'<button data-action="cell'+i+'" '+(m.result||m.breakMillis||!m.scene.moves.some(t=>t.key===String(i))?'disabled':'')+'>'+(x==='.'?'':x)+'</button>').join('')+
        '</div>'+btn('resign','بازگشت')+'</article>'
    }else desk.render(main,m,nearby[m.game][0],true,false)
  }
  function render(m,callback){
    act=callback
    if(!main){
      wasHome=document.body.classList.contains('home')
      document.body.classList.remove('home')
      dialog.classList.add('lanTable')
      dialog.innerHTML='<main></main><dialog></dialog><div class="nearNotice" role="status"></div>'
      dialog.addEventListener('click',click)
      main=dialog.querySelector('main')
      popup=dialog.querySelector('dialog')
      desk??=cardDesk({btn,esc,fa,avatar,modal,notify,draw,move,close:()=>popup.close(),send:()=>{}})
    }
    if(frame?.seq!==m.seq)popup.close()
    frame=m
    draw()
    clearInterval(clock)
    if(m.clocks.length&&!m.result&&!m.breakMillis){
      const start=performance.now()
      clock=setInterval(()=>main.querySelectorAll('[data-clock]').forEach((el,i)=>{
        const sec=Math.max(0,m.clocks[i]-(m.turn===i?Math.floor((performance.now()-start)/1000):0))
        el.textContent=fa(Math.floor(sec/60)+':'+String(sec%60).padStart(2,'0'))
      }),250)
    }
  }
  function reset(){
    if(!main)return
    clearInterval(clock);clearTimeout(toast)
    desk.reset();popup.close()
    dialog.removeEventListener('click',click)
    dialog.classList.remove('lanTable')
    document.body.classList.toggle('home',wasHome)
    main=frame=popup=act=null
  }
  return {render,reset,notify}
}
