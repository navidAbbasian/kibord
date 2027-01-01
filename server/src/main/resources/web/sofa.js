// A single device hosts the session. Private screens are replaced before each hand-off.
import {sound,tune} from './feel.js'
import {celebrate} from './browser.js'
import {banks,sourceFor,read,save} from './studio.js'
import {checkpoint,remember,shareWin} from './history.js'
const range=n=>Array.from({length:n},(_,i)=>i)
const profiles={
  kalamz:[2,10,3,45,'تیم','سه دور با یک دسته کلمه؛ توضیح، یک کلمه، پانتومیم.'],
  dor:[2,6,0,0,'تیم','هم‌تیمی‌ها روبه‌روی هم بشینن. تا بمب نترکیده کلمه رو برسون.'],
  gandegoo:[2,3,0,0,'تیم','بیشترین ادعا رو ثبت کن و در ۳۰ ثانیه به تعدادش جواب بده.'],
  NAMES:[2,12,3,60,'نفر','به نوبت با یک حرف مشترک جواب بنویسید. بعد با هم داوری کنید.'],
  esm_famil_sorati:[2,8,0,0,'نفر','هر نفر ۶۰ ثانیه فرصت داره. جواب رو بگو و گوشی رو بده نفر بعد.'],
  sedasazi:[2,2,3,0,'تیم','بدون حرف و اشاره، فقط صدای چیزی که می‌بینی رو دربیار.'],
  taboo:[2,3,3,60,'تیم','کلمهٔ اصلی رو بدون گفتن پنج کلمهٔ ممنوعه توضیح بده.'],
  SPY:[3,8,0,300,'نفر','هر نفر مخفیانه نقش خودش رو ببینه. با سؤال و جواب جاسوس رو پیدا کنید.'],
  forehead:[2,3,3,60,'تیم','صفحه رو به جمع نشون بده. برای جواب درست به جلو و برای رد کردن به عقب خم کن.'],
  esm_ramz:[2,2,0,0,'تیم','فقط سرگروه‌ها نقشه رو ببینن. به هم‌تیمی‌ها یک رمز و یک عدد بگو.'],
  INFILTRATOR:[3,12,3,60,'نفر','واژه‌ات رو توصیف کن. یکی از شما واژهٔ متفاوت داره.'],
  MAFIA:[5,8,0,90,'نفر','شب همه به نوبت گوشی رو بگیرن. روز دربارهٔ مظنون‌ها بحث و مخفیانه رأی بدید.'],
  who_am_i:[2,8,3,0,'نفر','برای بقیه اسم بنویسید. با سؤال‌های بله و نه هویت خودت رو پیدا کن.']
}

export async function gather({resume,saveInfo,main,config,esc,fa,notify,exit,defer}){
  const id=config.game,[min,max,defaultRounds,seconds,unit,help]=profiles[id]
  const source=banks[id]?await sourceFor(id):[]
  // Rebuild private screens from the initial seed and accepted local actions.
  let restoring=!!resume,finished=false,active=false
  const events=resume?.events||[]
  let seed=resume?.seed??crypto.getRandomValues(new Uint32Array(1))[0],state=seed
  const rand=()=>((state=(Math.imul(state,1664525)+1013904223)>>>0)/4294967296)
  const mix=list=>{
    const a=[...list]
    for(let i=a.length-1;i>0;i--){const j=Math.floor(rand()*(i+1));[a[i],a[j]]=[a[j],a[i]]}
    return a
  }
  let seenBefore=resume?.seen||read('seen.'+id,[])
  const seen=new Set(seenBefore)
  const mark=x=>{
    if(!x)return x
    const key=typeof x==='string'?x:x.text||x.word||x.name
    if(key){seen.delete(key);seen.add(key)}
    if(!restoring)save('seen.'+id,[...seen].slice(-1500))
    return x
  }
  const fresh=list=>mix(list).sort((a,b)=>Number(seen.has(a.text||a.name||a.word||a))-Number(seen.has(b.text||b.name||b.word||b)))
  function bag(items){
    let pool=[]
    return ()=>{if(!pool.length)pool=fresh(items);return mark(pool.shift())}
  }
  let names=[],members=[],scores=[],rounds=defaultRounds,duration=seconds,round=1,turn=0,category=0
  let landscape=false
  async function orient(){
    if(restoring||!window.screen.orientation?.lock)return
    try{
      await window.screen.orientation.lock('landscape')
      if(dead||!finish)window.screen.orientation.unlock()
      else landscape=true
    }catch{} // Safari and non-fullscreen browsers may require manual rotation.
  }
  function portrait(){
    if(landscape){window.screen.orientation.unlock();landscape=false}
  }
  let syncClock,interval,deadline,finish,paused=false,dead=false,tilt,lock,timeout,tick,remaining
  const screen=document.createElement('section')
  screen.className='room room-'+id
  main.replaceChildren(screen)
  const buttons=new Map()
  let serial=0
  function persist(){
    if(!restoring&&!finished&&active)checkpoint({...saveInfo,events,seed,seen:seenBefore,left:finish?remaining:null},notify)
  }
  function fields(){
    return [...screen.querySelectorAll('input,select')].map(e=>e.type==='checkbox'?e.checked:e.value)
  }
  function record(type,key){
    if(!restoring)events.push({type,key,fields:fields(),left:finish?remaining:null})
  }
  const button=(label,fn,style='')=>{
    const token=++serial
    buttons.set(token,fn)
    return '<button type="button" class="'+style+'" data-local="'+token+'">'+label+'</button>'
  }
  const go=(label,fn)=>button(label,fn,'primary')
  const row=html=>'<div class="roomRow">'+html+'</div>'
  const title=text=>'<h2>'+esc(text)+'</h2>'
  const note=text=>'<p>'+esc(text)+'</p>'
  const field=(hint,limit=24)=>'<input autocomplete="off" maxlength="'+limit+'" placeholder="'+hint+'" aria-label="'+hint+'">'
  const values=()=>[...screen.querySelectorAll('input')].map(e=>e.value.trim())
  const name=i=>esc(names[i])
  const pick=(key,items,v,caption)=>'<label>'+caption+'<select name="'+key+'">'+items.map(([k,t])=>'<option value="'+k+'" '+(k===v?'selected':'')+'>'+fa(t)+'</option>').join('')+'</select></label>'
  const num=(key,items,v,caption)=>pick(key,items.map(n=>[n,n]),v,caption)
  const value=key=>Number(screen.querySelector('[name="'+key+'"]')?.value||0)
  const timer=['dor','esm_famil_sorati','forehead'].includes(id)?
    '<div class="ticker"><time></time><progress></progress></div>':
    '<div class="ticker dial"><svg viewBox="0 0 100 100" aria-hidden="true"><circle cx="50" cy="50" r="44"/><circle class="sweep" cx="50" cy="50" r="44" pathLength="100"/></svg><time></time></div>'
  const symbol=icon=>'<div class="floatIcon" aria-hidden="true">'+esc(icon)+'</div>'
  const ticket=(icon,text,style='')=>'<div class="ticket '+style+'">'+symbol(icon)+title(text)+'</div>'
  const stop=()=>{syncClock=null;clearInterval(interval);clearTimeout(timeout);tilt=null;finish=null}
  const hide=()=>screen.querySelector('.curtain')?.remove()
  function pause(check=false){
    if(paused)return
    paused=true
    const then=performance.now()
    const resume=()=>{deadline+=performance.now()-then;paused=false;hide()}
    screen.insertAdjacentHTML('beforeend','<div class="curtain">'+title(check?'ویدیو چک':config.title)+(check?note('زمان متوقفه. جواب رو با هم بررسی کنید.'):'' )+go('ادامه بازی',resume)+(active&&!finished?button('ذخیره و خروج',defer):'')+button('پایان بازی',exit,'danger')+'</div>')
  }
  function page(content,compact=false){
    if(dead)return
    paused=false
    buttons.clear()
    const head='<header>'+button('خروج',pause,'bare')+'<b>'+esc(config.title)+'</b>'+button('توقف',pause,'bare')+'</header>'
    const table=!scores.length||compact?'':'<div class="points">'+scores.map((v,i)=>'<span class="'+(turn===i?'on':'')+'">'+name(i)+' <b>'+fa(Math.ceil(v))+'</b></span>').join('')+'</div>'
    screen.innerHTML=(finished?'':head+table)+'<div class="roomBody">'+content()+'</div>'
    if(active&&!finished){
      const header=screen.querySelector('header')
      header.classList.add('inPlay')
      const secret=screen.querySelector('.ticket')
      const prompt=screen.querySelector('.roomBody:has(>.floatIcon)>.primary')
      const captions={SPY:'نقشم رو نشون بده 👀',esm_ramz:'ما سرگروهیم — نقشه رو نشون بده 👀',kalamz:'آماده‌ام',taboo:'آماده‌ام — شروع!',forehead:'بذار رو پیشونی و شروع کن!'}
      if(prompt&&captions[id]&&['نمایش نقش','نمایش نقشه','نوشتن کلمه‌ها','شروع نوبت'].includes(prompt.textContent)){
        prompt.setAttribute('aria-label',prompt.textContent)
        prompt.textContent=captions[id]
        prompt.parentElement.classList.add('handover')
      }
      if(id==='SPY'&&secret&&secret.nextElementSibling?.tagName==='P'){
        secret.append(secret.nextElementSibling)
        const button=secret.nextElementSibling
        if(button){
          button.setAttribute('aria-label',button.textContent)
          button.textContent='قایم کن و بده نفر بعد'
        }
      }
      for(const [i,el] of header.querySelectorAll('button').entries()){
        el.setAttribute('aria-label',el.textContent)
        el.innerHTML=i?'<svg viewBox="0 0 24 24"><path d="M5 4h5v16H5zm9 0h5v16h-5z"/></svg>':'<svg viewBox="0 0 24 24"><path d="M3 3h13v4h-2V5H5v14h9v-2h2v4H3zm13 5 5 4-5 4v-3H9v-2h7z"/></svg>'
      }
    }
    if(screen.querySelector('.forehead')){
      for(const [index,el] of screen.querySelectorAll('.forehead button').entries()){
        el.insertAdjacentHTML('afterbegin','<span aria-hidden="true">'+(index?'↩':'✅')+'</span>')
      }
    }
    screen.scrollTop=0
    if(finish)tick()
  }
  function clock(n,done,each){
    const wholeSeconds=['taboo','NAMES'].includes(id)
    let lastSecond=n
    clearInterval(interval)
    deadline=performance.now()+n*1000
    syncClock=each;finish=done
    tick=()=>{
      if(dead||paused||!finish||restoring)return
      remaining=Math.max(0,(deadline-performance.now())/1000)
      const t=screen.querySelector('time'),bar=screen.querySelector('progress')
      if(t){
        const dial=t.closest('.dial')
        t.textContent=fa(Math.ceil(remaining))+(dial||screen.querySelector('.ring')?'':' ثانیه')
        t.classList.toggle('low',remaining<=(id==='kalamz'?10:5))
        if(dial)dial.querySelector('.sweep').setAttribute('stroke-dashoffset',100*(1-(wholeSeconds?Math.ceil(remaining):remaining)/n))
      }
      if(bar){bar.max=n;bar.value=remaining}
      if(Math.ceil(remaining)!==lastSecond){lastSecond=Math.ceil(remaining);if(lastSecond<=5)sound('dor_countdown_beep.mp3',20)}
      if(!remaining){record('time');const cb=finish;stop();cb();persist();return}
      each?.(remaining)
      if(Math.floor(remaining*10)%10===0)persist()
    }
    interval=setInterval(tick,100);tick()
  }
  function orientation(e){
    if(!paused&&tilt&&e.beta!=null)tilt(Math.acos(Math.max(-1,Math.min(1,Math.cos(e.beta*Math.PI/180)*Math.cos((e.gamma||0)*Math.PI/180))))*180/Math.PI)
  }
  const visibility=()=>{if(document.hidden&&!dead)pause()}
  document.addEventListener('visibilitychange',visibility)
  window.addEventListener('deviceorientation',orientation)
  screen.onclick=e=>{
    const b=e.target.closest('button[data-local]')
    if(!b||!b.isConnected||paused&&!b.closest('.curtain'))return
    const fn=buttons.get(+b.dataset.local)
    if(!fn)return
    if(paused||b.classList.contains('bare')&&['خروج','توقف'].includes(b.textContent))return fn()
    record('tap',[...buttons.keys()].indexOf(+b.dataset.local))
    fn();persist()
  }
  function motion(fn){
    let armed=false,last=0
    tilt=angle=>{
      if(angle>=65&&angle<=115)armed=true
      if(restoring||armed&&(angle<43||angle>137)&&performance.now()-last>800){
        last=performance.now();armed=false;record('tilt',angle);fn(angle>137);persist()
      }
    }
  }
  function pass(i,fn,label='آماده‌ام',person=names[i],index=i){
    stop()
    if(id==='SPY'&&label==='نمایش نقش')return page(()=>note(fa(i+1)+' از '+fa(names.length))+title('گوشی دست '+person)+symbol('🫣')+note('مطمئن شو کسی صفحه رو نمی‌بینه!')+go(label,fn),true)
    if(id==='kalamz')return page(()=>symbol('📩')+note('گوشی رو بده به')+title(person)+
      note('نفر '+fa(index+1)+' از '+fa(names.length*2))+go(label,fn),true)
    page(()=>symbol('🤫')+note('گوشی رو بده به')+title(person)+note('فقط خودت صفحه رو ببین')+go(label,fn),true)
  }
  function next(fn){
    stop()
    turn=(turn+1)%names.length
    if(!turn)round++
    if(round>rounds)return end()
    fn()
  }
  function complete(verdict){
    stop()
    finished=true
    if(!restoring){
      celebrate()
      remember(String(seed),id,verdict,false,seed)
    }
    sound('kalamz_game_over.wav',100)
  }
  function end(winners=null,detail='',summary={}){
    const best=winners??range(names.length).filter(i=>scores[i]===Math.max(...scores))
    const verdict=id==='MAFIA'?detail:best.length===names.length?'مساوی شد!':best.map(i=>names[i]).join(' و ')+' برد!'
    complete(verdict)
    const timed=['dor','esm_famil_sorati'].includes(id)
    const ranking=range(names.length).sort((a,b)=>Number(best.includes(b))-Number(best.includes(a))||scores[b]-scores[a])
    const winnerNames=best.map(i=>names[i]).join(' و ')
    const heading=id==='MAFIA'?detail:best.length>1?'مساوی! '+winnerNames:winnerNames||'هیچ‌کس!'
    const icon=id==='MAFIA'&&heading.startsWith('مافیا')?'😈':'🏆'
    const kal=id==='kalamz'
    function resultRows(){
      if(timed&&best.length){
        const i=best[0],secs=Math.max(0,Math.floor(scores[i]))
        const time=fa(Math.floor(secs/60)+':'+String(secs%60).padStart(2,'0'))
        return '<section class="clockResult">'+(id==='dor'?
          note('زمان باقی‌مانده: '+time)+note('کلمات درست: '+fa(summary.correct?.[i]??0)):
          note('با ⏱️ '+time+' ذخیره برنده شد!')+(summary.topic?note('موضوع بازی: '+summary.topic):''))+'</section>'
      }
      if(id==='MAFIA'&&summary.roles){
        return '<section class="roleRecap">'+note('نقش‌ها و سرنوشت')+
          summary.roles.map((role,i)=>'<div><b>'+(summary.alive.includes(i)?'':'💀 ')+name(i)+'</b><strong>'+esc(role)+'</strong></div>').join('')+'</section>'
      }
      const order=['taboo','sedasazi'].includes(id)?range(names.length):ranking
      return '<div class="standings">'+order.map((i,n)=>{
        const won=best.includes(i)
        const label=id==='MAFIA'?(won?'برنده':'بازنده'):fa(Math.ceil(scores[i]))
        const extra=kal?(summary.rounds||[]).map((round,k)=>'راند '+fa(k+1)+' · '+fa(round[i])).join('  |  '):''
        return '<div class="'+(won?'champion':'')+'" data-team="'+i+'"><b>'+
          (['taboo','sedasazi'].includes(id)?'':won?'🏅 ':kal?fa(n+1)+' · ':'')+name(i)+'</b><strong>'+label+'</strong>'+
          (extra?'<small>'+extra+'</small>':'')+'</div>'
      }).join('')+'</div>'
    }
    page(()=>'<div class="finalCup">'+icon+'</div>'+
      (kal?title('نتایج نهایی')+note('برنده: '+winnerNames+' 🏆'):(id==='MAFIA'?'':note('کی برد؟'))+title(heading))+
      (detail&&id!=='MAFIA'?note(detail):'')+resultRows()+button('پز بده!',()=>shareWin(config.title,verdict,notify))+
      go(kal?'بازی دوباره':'دوباره بازی کنیم!',setup)+button('بازگشت به خانه',exit),true)
  }
  const defaultName=i=>id==='esm_ramz'?['تیم قرمز','تیم آبی'][i]:(id==='SPY'?'بازیکن':unit)+' '+fa(i+1)
  function setup(){
    if(finished){active=false;finished=false;events.length=0;seed=state=crypto.getRandomValues(new Uint32Array(1))[0];seenBefore=[...seen]}
    stop();round=1;turn=0;scores=[]
    const times={SPY:[180,300,480],kalamz:range(34).map(i=>15+i*5),taboo:[60,90,120],forehead:[60,90]}
    const cats=['dor','forehead','esm_famil_sorati'].includes(id)
    const icon={dor:'💣',kalamz:'🧑‍🤝‍🧑',SPY:'🕵️',esm_famil_sorati:'⚡',forehead:'🤳',
      sedasazi:'🤫',gandegoo:'🎭',taboo:'🤐',esm_ramz:'🗝️',MAFIA:'🌙',
      INFILTRATOR:'🥸',NAMES:'✍️',who_am_i:'🏷️'}[id]
    const paired=['dor','kalamz'].includes(id)
    const heading=paired||id==='esm_famil_sorati'?'چند نفرید؟':id==='gandegoo'?'چند تیم هستید؟':id==='sedasazi'?'دو گروه بشید!':config.title
    page(()=>'<div class="setupIntro">'+symbol(icon)+title(heading)+note(paired?'تیم‌های دو نفره، روبه‌روی هم بشینید.':help)+'</div>'+
      (min===max?'':num('count',range(max-min+1).map(i=>i+min),names.length||Math.max(min,Math.min(max,Math.floor((config.group||0)/(unit==='تیم'?2:1)))),'تعداد '+(unit==='تیم'?'تیم‌ها':'بازیکن‌ها')))+
      '<div class="entries"></div>'+
      (cats?pick('category',source.map((c,i)=>[i,c.name]),category,'دسته‌بندی'):'')+
      (id==='dor'||id==='gandegoo'?pick('pro',[[0,'سریع'],[1,id==='dor'?'حرفه‌ای':'کامل']],0,'حالت بازی'):'')+
      (id==='kalamz'?num('words',range(14).map(i=>i+2),5,'تعداد کلمهٔ هر نفر'):'')+
      (id==='who_am_i'?num('limit',[10,20],10,'تعداد سؤال'):'')+
      (rounds&&id!=='kalamz'?num('rounds',range(10).map(i=>i+1),rounds,'تعداد دورها'):'')+
      (seconds?num('seconds',times[id]||[30,45,60,90,120],duration,'زمان به ثانیه'):'')+
      go('بزن بریم!',start)+button('برگشت',exit,'bare'))
    const fields=()=>{
      const old=values(),count=value('count')||min
      const box=screen.querySelector('.entries')
      const previous=Number(box.dataset.count)||count
      box.dataset.count=count
      box.innerHTML=range(count).map(i=>field(defaultName(i),18)).join('')+
        (paired?range(count*2).map(i=>field('تیم '+fa(i%count+1)+' · نفر '+fa(1+Math.floor(i/count)),16)).join(''):'')
      box.querySelectorAll('input').forEach((el,i)=>{
        const team=i%count,role=Math.floor(i/count)
        el.value=(team<previous?old[role*previous+team]:null)??(role?members[i-count]:names[i])??''
        if(paired){
          el.placeholder=role?'بازیکن '+fa(role):'نام تیم'
          el.style.gridRow=String(4*team+role+1)
          el.className='member'+role+' tone'+team%2
        }
      })
      // Keep the team-name fields for old replays. Only show seated players in Dor.
      if(id==='dor'){
        box.classList.remove('teams')
        box.querySelectorAll('input').forEach((el,i)=>{
          if(i<count){el.hidden=true;return}
          const row=document.createElement('div')
          row.className='nameRow'
          const number=document.createElement('b')
          number.textContent=fa(i-count+1)
          el.placeholder='بازیکن '+number.textContent
          el.setAttribute('aria-label',el.placeholder)
          el.replaceWith(row)
          row.append(number,el)
        })
        return
      }
      box.classList.toggle('teams',paired)
      if(paired){
        // Paint team frames without reordering fields in saved replays.
        for(let i=0;i<count;i++){
          const frame=document.createElement('b')
          frame.className='teamFrame tone'+i%2
          frame.style.gridRow=(i*4+1)+' / span 3'
          frame.textContent='تیم '+fa(i+1)
          box.append(frame)
        }
      }else box.querySelectorAll('input').forEach((el,i)=>{
        const row=document.createElement('div')
        row.className='nameRow'
        const number=document.createElement('b')
        number.textContent=fa(i+1)
        el.replaceWith(row)
        row.append(number,el)
      })
    }
    fields()
    const count=screen.querySelector('[name=count]')
    const body=screen.querySelector('.roomBody')
    const entry=body.querySelector('.entries')
    const intro=body.querySelector('.setupIntro')
    const headingEl=intro.querySelector('h2')
    const next=body.querySelector('.primary')
    // Keep controls in place: saved games replay their original field order.
    const panels={
      dor:['names','category','pro'],esm_famil_sorati:['names','category'],
      forehead:['names','category','timer'],gandegoo:['names','pro'],
      SPY:['names','seconds'],taboo:['names','timer'],kalamz:['names','words'],
      sedasazi:['names','timer'],esm_ramz:['names']
    }[id]
    if(count)count.onchange=fields
    if(!panels)return
    const defaultIcon=intro.querySelector('.floatIcon').textContent
    const captions={names:id==='dor'?'کی کجا نشسته؟':id==='esm_famil_sorati'?'کیا بازی می‌کنن؟':id==='gandegoo'?'نام تیم‌ها':paired?'تیم‌بندی':unit==='نفر'?'اسم بازیکن‌ها':'اسم تیم‌ها',
      category:id==='dor'?'دسته‌بندی کلمات':id==='esm_famil_sorati'?'موضوع بازی چی باشه؟':'دسته‌بندی',pro:'چطوری بازی کنیم؟',timer:'تنظیمات بازی',seconds:'چند دقیقه بحث؟',words:'تنظیمات بازی'}
    const labels=[...body.querySelectorAll('label')]
    const control=(cls,text,action)=>{
      const el=document.createElement('button')
      el.type='button';el.className=cls;el.textContent=text;el.onclick=action
      return el
    }
    const picker=document.createElement('div')
    picker.className='setupPicker'
    const forward=control('advance primary','ادامه',()=>step(index+1))
    next.before(picker,forward)
    let index=-1
    const back=control('editCount','برگشت',()=>step(index-1))
    intro.before(back)
    const sizes=document.createElement('div')
    if(count){sizes.className='countGrid';intro.after(sizes)}
    function numberPicker(select){
      const seconds=select.name==='seconds'
      const block=document.createElement('section')
      block.className='numberPicker'
      block.textContent=seconds?'زمان هر نوبت':select.name==='words'?'کلمات هر بازیکن':'تعداد راند'
      const row=document.createElement('div')
      if(seconds&&id!=='kalamz'){
        for(const opt of select.options){
          const button=control('',fa(opt.value)+' ثانیه',()=>{
            select.value=opt.value
            for(const b of row.children)b.setAttribute('aria-pressed',String(b===button))
          })
          button.setAttribute('aria-pressed',String(opt.selected))
          row.append(button)
        }
      }else{
        const output=document.createElement('strong')
        const less=control('','−',()=>move(-1)),more=control('','+',()=>move(1))
        less.setAttribute('aria-label','کم کن')
        more.setAttribute('aria-label','زیاد کن')
        function move(n){
          select.selectedIndex=Math.min(select.length-1,Math.max(0,select.selectedIndex+n))
          output.textContent=fa(select.value)+(seconds?' ثانیه':select.name==='words'?' کلمه':'')
          less.disabled=select.selectedIndex===0
          more.disabled=select.selectedIndex===select.length-1
        }
        row.append(less,output,more)
        move(0)
      }
      block.append(row)
      picker.append(block)
    }
    function step(i){
      index=i
      const panel=panels[i]
      const first=i<0,last=i===panels.length-1
      body.dataset.step=panel||'count'
      body.classList.toggle('choosingCount',first)
      body.classList.toggle('editingTeams',!first)
      back.hidden=first||(!count&&i===0)
      sizes.hidden=!first
      headingEl.textContent=first||(!count&&i===0)||panel==='category'&&id==='forehead'?heading:captions[panel]
      intro.querySelector('.floatIcon').textContent=({timer:'⏱️',seconds:'⏱️',pro:'🎛️'})[panel]||defaultIcon
      if(panel==='words'){
        intro.querySelector('.floatIcon').textContent='⚙'
      }
      intro.querySelector('p').textContent=first&&paired?'تیم‌های دو نفره، روبه‌روی هم بشینید.':
        (first||(!count&&i===0))?help:''
      const hints={
        kalamz:['تعداد بازیکنان را انتخاب کنید','اسم تیم‌ها و بازیکنان را وارد کنید'],
        dor:['تیم‌های دو نفره خودکار ساخته می‌شن','به ترتیبِ دورِ نشستن اسم‌ها رو وارد کنید'],
        esm_famil_sorati:['هرکی برای خودش بازی می‌کنه — آخرین بازمانده برنده‌ست','به ترتیبِ دورِ نشستن نام‌ها رو وارد کنید'],
        gandegoo:['هر تیم دو نفره است','یه اسم بامزه برای تیم‌هاتون بذارید!'],
        sedasazi:['','نام هر دو تیم را وارد کنید'],
        SPY:['همه بازیکن‌ها باشید. هر نفر مخفیانه نقش خودش رو ببینه.','']
      }
      if(panel==='names'&&id!=='taboo')intro.querySelector('.floatIcon').textContent=(!count&&i===0)?defaultIcon:''
      if(hints[id]&&(first||panel==='names'))intro.querySelector('p').textContent=hints[id][first?0:1]
      if(panel==='seconds')intro.querySelector('p').textContent='بعد از دیدن نقش‌ها، این‌قدر زمان برای بحث دارید'
      if(panel==='category'&&id==='dor')intro.querySelector('p').textContent='یک دسته انتخاب کنید'
      if(panel==='category'&&id==='esm_famil_sorati')intro.querySelector('p').textContent='نفری ۶۰ ثانیه · انتخاب موضوع'
      if(panel==='category'&&id==='forehead')intro.querySelector('p').textContent='دستهٔ این دست رو انتخاب کن'
      entry.hidden=panel!=='names'
      forward.hidden=first||last
      next.hidden=!last
      picker.replaceChildren()
      if(id==='sedasazi'&&panel==='timer'){
        headingEl.textContent='چند راند؟'
        intro.querySelector('.floatIcon').textContent='🔁'
        intro.querySelector('p').textContent='در هر راند، هر تیم یک اجرا دارد'
        const select=body.querySelector('select[name=rounds]')
        for(const [n,title] of [[3,'کوتاه'],[5,'متوسط'],[7,'طولانی']]){
          const choice=control('setupOption','',()=>{
            select.value=String(n)
            next.click()
          })
          choice.innerHTML='<b>'+fa(n)+'</b>'+title+'<br>'+fa(n*2)+' اجرا'
          picker.append(choice)
        }
      }
      for(const label of labels){
        const select=label.querySelector('select')
        const key=select.name
        const show=key===panel||(panel==='timer'&&['seconds','rounds'].includes(key))||(panel==='words'&&key==='seconds')
        label.hidden=!show||(id==='sedasazi'&&panel==='timer')
        if(show&&(panel==='words'||panel==='timer')&&['seconds','words','rounds'].includes(key)&&id!=='sedasazi'){
          label.hidden=true
          numberPicker(select)
          continue
        }
        if(!show||!['category','pro','seconds'].includes(panel))continue
        label.hidden=true
        for(const opt of select.options){
          const prefix=panel==='category'?({'حیوانات':'🦁','غذا و خوراکی':'🍔','شغل‌ها':'👷','اشیای دور و بر':'🪑','جاها و مکان‌ها':'🏠','شخصیت و مشاهیر':'⭐','فیلم و کارتون':'🎬'})[opt.text]:''
          const text=panel==='seconds'?fa(Number(opt.value)/60)+' دقیقه':(prefix?prefix+'  ':'')+opt.text
          const item=control('setupOption',text,()=>{
            select.value=opt.value
            for(const b of picker.children)b.setAttribute('aria-pressed',String(b===item))
          })
          item.setAttribute('aria-pressed',String(opt.selected))
          picker.append(item)
        }
      }
      screen.scrollTop=body.scrollTop=0
      const root=document.documentElement.dataset
      if(!restoring&&root.reduceMotion!=='1'&&!matchMedia('(prefers-reduced-motion: reduce)').matches){
        const patogh=root.style==='patogh'
        body.animate(patogh?[{opacity:0},{opacity:1}]:[{opacity:0,transform:'scale(.92)'},{opacity:1,transform:'none'}],
          {duration:patogh?170:root.style==='clay'?300:root.style==='comic'?150:260,easing:root.style==='clay'?'cubic-bezier(.2,1.35,.4,1)':'cubic-bezier(.4,0,.2,1)'})
      }
    }
    if(!count)return step(0)
    for(const option of count.options){
      const n=Number(option.value)
      const choice=document.createElement('button')
      choice.type='button'
      choice.dataset.count=n
      choice.innerHTML='<b>'+fa(paired?n*2:n)+'</b><span>'+ (paired?'نفر — '+fa(n)+' تیم':id==='gandegoo'?'تیم — '+fa(n*2)+' نفر':unit)+'</span>'
      choice.onclick=()=>{
        count.value=option.value
        fields()
        step(0)
      }
      sizes.append(choice)
    }
    step(-1)
  }
  function start(){
    const count=value('count')||min
    names=values().slice(0,count).map((n,i)=>n||defaultName(i))
    members=values().slice(count).map((n,i)=>n||'نفر '+fa(i+1))
    if(id==='dor')names=names.map((team,i)=>team.startsWith('تیم ')?members[i]+' و '+members[i+count]:team)
    if(new Set(names).size!==names.length)return notify('اسم‌ها رو متفاوت بنویس')
    active=true
    scores=names.map(()=>0)
    rounds=value('rounds')||defaultRounds;duration=value('seconds');category=value('category')
    if(id==='forehead'||id==='who_am_i'){
      try{window.DeviceOrientationEvent?.requestPermission?.().catch(()=>{})}catch{}
      navigator.wakeLock?.request('screen').then(x=>dead?x.release():lock=x).catch(()=>{})
    }
    tune(['dor','esm_famil_sorati'].includes(id)?'dor_background_music.mp3':'kalamz_music_round1.wav')
    if(id==='gandegoo'||id==='sedasazi')return grid(value('pro'))
    if(id==='dor'||id==='esm_famil_sorati')return bomb(value('pro'))
    if(id==='esm_ramz')return cipher()
    if(id==='who_am_i')return identities(value('limit'))
    if(id==='NAMES')return families()
    if(id==='SPY'||id==='INFILTRATOR'||id==='MAFIA')return roles()
    timed(value('words'))
  }

  function timed(words){
    const kal=id==='kalamz',head=id==='forehead'
    let cards=[],pool=[],history=[],gain,draw,slot=0,correct=0,fouls=0,skips=0
    const roundScores=range(3).map(()=>names.map(()=>0))
    const stages=['توضیح بده','فقط یک کلمه','پانتومیم']
    function collect(i){
      if(i===names.length*2){pool=mix(cards);return ready()}
      pass(i%names.length,()=>page(()=>title('نفر '+fa(1+Math.floor(i/names.length))+' · '+names[i%names.length])+
        note('کلمه‌هات رو مخفیانه بنویس')+range(words).map(j=>field('کلمه '+fa(j+1))).join('')+
        button('پیشنهاد از بانک',()=>{const list=fresh(source);screen.querySelectorAll('input').forEach((el,k)=>el.value=mark(list[k]).word)})+
        go('ثبت و ادامه',()=>{const list=values();if(list.includes(''))return notify('همهٔ کلمه‌ها رو بنویس')
          cards.push(...list);collect(i+1)}),true),'نوشتن کلمه‌ها',members[i],i)
    }
    function ready(){
      const lengthChoice=n=>button(fa(n)+' ثانیه',()=>{duration=n;ready()},duration===n?'chosenTime':'')
      page(()=>note('راند '+fa(round)+' از '+fa(rounds))+symbol(({kalamz:'⏳',taboo:'🤐',forehead:'🤳'})[id])+title('نوبت '+names[turn])+
        note(kal?members[slot*names.length+turn]+' · '+stages[round-1]+' · '+fa(pool.length)+' کلمه باقی مونده':head?'دسته: '+(source[category]?.name||'تصادفی'):help)+
        (head?note('یکی از تیم گوشی رو می‌ذاره رو پیشونیش، بقیه توضیحش می‌دن.')+
          note('خم به جلو یعنی درست ✅ و خم به عقب یعنی رد ⏭')+row(lengthChoice(60)+lengthChoice(90)):'')+
        go('شروع نوبت',()=>{
          history=[];gain=correct=fouls=skips=0
          if(head){orient();page(()=>title('آماده باش')+timer);clock(3,begin)}else begin()
        }))
    }
    function begin(){
      if(kal)tune("kalamz_music_round1.wav")
      show()
      clock(duration,review)
      if(head)motion(ok=>record(ok?1:0))
    }
    function record(score){
      sound(score>0?'kalamz_correct_word.wav':'kalamz_word_skip.wav',25)
      gain+=score
      if(score>0)correct++;else if(score<0)fouls++;else skips++
      if(kal){
        const word=pool.pop()
        if(score)history.push(word)
        else pool.unshift(word)
        if(!pool.length)return review()
      }
      show()
    }
    function show(){
      const entry=kal?pool.at(-1):draw()
      let text
      if(id==='taboo'){
        text=title(entry.word)+'<small>ممنوع 🚫</small><div class="forbidden">'+entry.forbidden.map(note).join('')+'</div>'
      }else text=title(kal?entry:entry.text)
      page(()=>timer+note(id==='taboo'?'✅ '+fa(correct)+' · 🚫 '+fa(fouls):(kal?stages[round-1]+' · ':'')+'امتیاز نوبت '+fa(gain))+
        (head?'<div class="forehead">'+button('درست',()=>record(1))+text+button('رد',()=>record(0))+'</div>':
        '<div class="flash">'+text+'</div>'+row(go(id==='taboo'?'درست گفت! ✅':'درست',()=>record(1))+button(id==='taboo'?'رد شد':'رد',()=>record(0))+
          (id==='taboo'?button('تخلف! 🚫',()=>record(-1),'danger'):'')))+button('پایان نوبت',review,'bare'),true)
    }
    function review(){
      stop()
      if(head)portrait()
      if(head&&gain>=5&&!restoring)celebrate()
      page(()=>note(names[turn])+(kal?title('امتیاز نوبت '+fa(gain)):
        symbol('⏰')+title('وقت تموم شد!')+note('✅ '+fa(correct)+' درست · '+(head?'':'🚫 '+fa(fouls)+' تخلف · ')+'⏭ '+fa(skips)+' رد')+
        title('امتیاز نوبت '+fa(gain)))+
        (kal?row(history.map((w,i)=>button(esc(w)+' ×',()=>{pool.unshift(history.splice(i,1)[0]);gain--;review()})).join('')):
          row(button('−',()=>{gain--;review()})+button('＋',()=>{gain++;review()})))+
        go('ثبت امتیاز',()=>{
          scores[turn]+=gain
          if(!kal)return next(ready)
          roundScores[round-1][turn]+=gain
          turn=(turn+1)%names.length
          if(!turn)slot=1-slot
          if(!pool.length){round++;pool=mix(cards)}
          if(round>3)return end(null,'',{rounds:roundScores})
          ready()
        }))
    }
    if(kal)return collect(0)
    draw=bag(head?source[category].words:source)
    ready()
  }

  function bomb(pro){
    const rapid=id==='esm_famil_sorati'
    const full=rapid?30:pro?40:25,bank=rapid?60:pro?165:90
    const letters='اآع تط ثسص حه ذزضظ غق ب پ ج چ خ د ر ژ ش ف ک گ ل م ن و ی'.split(' ')
    const passed=new Map()
    const draw=bag(rapid?letters:source[category].words.map(w=>w.text))
    const clockLabel=n=>fa(Math.floor(Math.ceil(n)/60)+':'+String(Math.ceil(n)%60).padStart(2,'0'))
    let word=draw(),bombLeft=full,last=0,cool=0,slot=0,angle=0
    const correct=names.map(()=>0)
    const seats=rapid?names:members
    scores=names.map(()=>bank)
    function advance(){
      do{turn=(turn+1)%names.length;if(!turn&&!rapid)slot=1-slot}while(scores[turn]<=0)
    }
    function changed(){
      for(let i=0;i<letters.length*2;i++){
        word=draw()
        if(!rapid||(passed.get(word)||0)<2)return
      }
      passed.clear()
    }
    function lose(){
      stop()
      scores[turn]=0
      const out=turn,alive=range(names.length).filter(i=>scores[i]>0)
      if(alive.length===1)return end(alive,'',{correct,topic:source[category]?.name})
      advance();changed();bombLeft=full
      page(()=>title(names[out]+' حذف شد')+go('ادامه',play))
    }
    function pop(){
      sound('dor_explosion.mp3',160)
      const old=turn
      scores[turn]=Math.max(0,scores[turn]-(rapid?5:15))
      bombLeft=full
      if(!scores[turn])return lose()
      page(()=>'<div class="blast">'+symbol('💥')+title('بوم!')+note(names[old]+' · '+(rapid?'۵':'۱۵')+' ثانیه جریمه')+'</div>'+go('ادامه',play))
    }
    function render(){
      const index=slot*names.length+turn
      let target=-360*index/seats.length
      while(target-angle>180)target-=360
      while(target-angle< -180)target+=360
      const old=angle
      angle=target
      page(()=>'<div class="fuse">'+timer+'</div>'+(rapid?note(source[category].name):'')+
        '<div class="ring">'+button('<small>'+esc(seats[index])+'</small><b>'+esc(rapid?word[0]:word)+'</b><small>حدس زد؟ لمس کن!</small>',()=>{
          correct[turn]++;advance();changed();render()
        },'orb')+seats.map((person,i)=>'<div class="around team'+i%names.length+(i===index?' now':'')+(scores[i%names.length]?'':' out')+'"><i></i><span>'+esc(person)+'</span></div>').join('')+'</div>'+
        button(rapid?'پاس (−۱ ثانیه)':'رد کردن',()=>{
          if(cool>0)return
          cool=rapid?2:5
          if(rapid){
            passed.set(word,(passed.get(word)||0)+1)
            scores[turn]--
            if(scores[turn]<=0)return lose()
          }
          changed();render()
        },'skip'))
      const ring=screen.querySelector('.ring')
      if(!ring)return
      positionSeats(ring,old,target)
    }
    function positionSeats(ring,old,target){
      if(!ring)return
      const radius=39.2
      ring.querySelectorAll('.around').forEach((el,i)=>{
        const at=a=>'translate(-50%,-50%) rotate('+a+'deg) translateY('+radius+'cqw) rotate('+(-a)+'deg)'
        const base=360*i/seats.length
        el.style.transform=at(base+target)
        if(old!==target&&!matchMedia('(prefers-reduced-motion: reduce)').matches)
          el.animate([{transform:at(base+old)},{transform:at(base+target)}],{duration:400,easing:'cubic-bezier(.4,0,.2,1)'})
      })
    }
    function play(){
      last=bombLeft;cool=0
      render()
      clock(bombLeft,()=>{
        scores[turn]=Math.max(0,scores[turn]-last)
        pop()
      },left=>{
        const dt=last-left
        last=bombLeft=left
        cool=Math.max(0,cool-dt)
        scores[turn]=Math.max(0,scores[turn]-dt)
        const skip=screen.querySelector('.skip')
        skip.disabled=cool>0
        skip.textContent=(rapid?'پاس (−۱ ثانیه)':'رد کردن')+(cool>0?' · '+fa(Math.ceil(cool)):'')
        screen.querySelectorAll('.points b').forEach((el,i)=>el.textContent=clockLabel(scores[i]))
        if(!scores[turn])lose()
      })
    }
    page(()=>'<div class="fuse"><time>'+fa(full)+'</time></div>'+(rapid?note(source[category].name):'')+
      '<div class="ring readyRing">'+button('<b>'+esc(seats[0])+'</b><small>برای شروع لمس کن</small>',play,'orb')+seats.map((person,i)=>
      '<div class="around team'+i%names.length+'"><i></i><span>'+esc(person)+'</span></div>').join('')+'</div>'+
      (rapid?'':'<details><summary>واژهٔ دلخواه</summary>'+field('واژهٔ دلخواه')+button('افزودن به بانک و بازی',()=>{
      const text=values()[0],group=source[category].id
      if(!text)return notify('واژه رو بنویس')
      const items=read('bank.dor',[])
      if(!restoring&&!items.some(x=>x.text===text&&x.group===group)){
        save('bank.dor',[...items,{text,group,level:1,extra:[],title:items.find(x=>x.group===group)?.title||''}])
      }
      word=text;screen.querySelector('input').value=''
      if(!restoring)notify('واژه اضافه شد')
    })+'</details>'))
    screen.querySelector('.readyRing .orb').setAttribute('aria-label','شروع')
    for(const node of screen.querySelectorAll('.points span')){
      node.querySelector('b').textContent=fa(Math.floor(bank/60)+':'+String(bank%60).padStart(2,'0'))
    }
    positionSeats(screen.querySelector('.readyRing'),0,0)

  }

  const cipherWins=[0,0]
  function cipher(){
    const words=fresh([...new Set(source.map(w=>w.word))]).slice(0,25).map(mark)
    turn=Math.floor(rand()*2)
    const startingTeam=turn
    const keys=mix([...range(9).fill(turn),...range(8).fill(1-turn),...range(7).fill(2),3])
    const opened=new Set()
    let selected=-1
    scores=[0,1].map(i=>keys.filter(x=>x===i).length)
    function revealBoard(winner,assassin){
      cipherWins[winner]++
      const verdict=names[winner]+' برد!'
      complete(verdict)
      page(()=>'<div class="finalCup">'+(assassin?'☠️':'🏆')+'</div>'+title(verdict)+
        (assassin?note(names[1-winner]+' به کلمه‌ی سیاه خورد!'):'')+
        note('نتیجه‌ی دست‌ها: '+cipherWins.map(n=>fa(n)).join(' — '))+
        '<div class="cipher finalMap" data-winner="'+winner+'">'+words.map((word,i)=>
          '<span class="side'+keys[i]+'">'+(keys[i]===3?'☠️':esc(word))+'</span>').join('')+'</div>'+
        button('پز بده!',()=>shareWin(config.title,verdict,notify))+
        go('دست بعد — تخته‌ی تازه!',()=>{finished=false;round++;cipher()})+
        button('بازگشت به خانه',exit),true)
    }
    function flip(i){
      if(selected!==i){selected=i;return board()}
      opened.add(i);selected=-1
      const side=keys[i]
      if(side===3)return revealBoard(1-turn,true)
      if(side<2&&--scores[side]===0)return revealBoard(side,false)
      if(side!==turn)turn=1-turn
      board()
    }
    function board(map=false){
      page(()=>note(map?'شروع با '+names[startingTeam]+' (۹ کلمه)':names[turn]+' · برای تأیید دوباره روی کلمه بزن')+
        '<div class="cipher">'+words.map((w,i)=>button(esc(w),()=>{if(!map&&!opened.has(i))flip(i)},
          (map||opened.has(i)?'side'+keys[i]:'')+(i===selected?' selected':''))).join('')+'</div>'+
        (map?note('⬛ کارت سیاه، قاتله. با انتخابش بازی رو می‌بازید.')+go('حفظ شدیم — قایم کن و شروع!',()=>board()):row(button('نقشهٔ مخفی',()=>page(()=>title('فقط سرگروه‌ها')+go('نمایش نقشه',()=>board(true))+button('برگشت',()=>board())))+
          go('پایان نوبت',()=>{turn=1-turn;selected=-1;board()}))),map)
    }
    page(()=>symbol('🤫')+title("نقشهٔ مخفی!")+note("فقط دو سرگروه نگاه کنن. بقیه روی خودشون رو برگردونن.")+go("نمایش نقشه",()=>board(true)),true)
  }

  function grid(full){
    const sound=id==='sedasazi',tiers=sound?[2,4,6]:full?[20,40,60]:[20],used=new Set()
    const swapsLeft=[2,2]
    let cats=source.filter(c=>!c.goldenWords&&(sound||tiers.every(n=>c.questions.some(q=>q.points===n)))),points,question,options,actor,count,claim,swaps,risk
    const gold=source.find(c=>c.goldenWords)
    function categories(){
      page(()=>symbol('🧮')+title('دسته‌ها رو انتخاب کن')+note(full?'هر دسته سه سؤال ۲۰، ۴۰ و ۶۰ امتیازی داره.':'برای بازی حداقل دو دسته انتخاب کن.')+
        field('جستجو بین دسته‌ها…')+'<output class="categoryCount"></output>'+go('شروع بازی',()=>{
        const chosen=[...screen.querySelectorAll('input:checked')].map(e=>cats[+e.value])
        if(chosen.length<2)return notify('حداقل دو دسته انتخاب کن')
        cats=chosen;board()
      })+row(cats.map((c,i)=>'<label class="tag"><input type="checkbox" value="'+i+'">'+esc(c.name)+'</label>').join('')),true)
      const choices=screen.querySelector('.roomBody .roomRow')
      choices.classList.add('categoryChoices')
      const start=screen.querySelector('.roomBody .primary')
      choices.after(start)
      choices.onchange=()=>{
        const n=choices.querySelectorAll('input:checked').length
        screen.querySelector('.categoryCount').textContent=n?fa(n)+' دسته انتخاب شده':'هنوز دسته‌ای انتخاب نشد'
        start.disabled=n<2
        start.textContent=n<2?'حداقل ۲ دسته انتخاب کن':'شروع بازی'
      }
      choices.onchange()
      const search=screen.querySelector('input:not([type=checkbox])')
      search.oninput=()=>{
        for(const label of screen.querySelectorAll('.tag'))label.hidden=!label.textContent.includes(search.value.trim())
      }
    }
    const key=(i,n)=>(sound?turn+'-':'')+i+'-'+n
    function board(){
      stop()
      if(!sound&&used.size===cats.length*tiers.length)return end()
      page(()=>(sound?'':note('انتخاب '+names[turn]))+cats.map((c,i)=>'<div class="tier"><b>'+esc(c.emoji||'')+' '+esc(c.name)+'</b>'+
        tiers.map(n=>used.has(key(i,n))?'<span>✓</span>':button(fa(n)+(sound?'':' امتیازی'),()=>select(c,i,n),'tier'+n)).join('')+'</div>').join('')+
        (sound&&!used.has('gold'+turn)?button('راند '+fa(round)+' از '+fa(rounds)+' · صدای غیرممکن · ۳۰ امتیاز',()=>select(gold,0,30),'danger'):''))
    }
    function select(c,i,n){
      risk=sound&&n===30
      used.add(risk?'gold'+turn:key(i,n))
      points=n;swaps=3;actor=turn
      options=fresh(sound?(risk?c.goldenWords:c['words'+n]):c.questions.filter(q=>q.points===n).map(q=>q.text)).reverse()
      question=mark(options.pop())
      if(!sound)return auction()
      pass(turn,soundReady)
    }
    function soundReady(){
      page(()=>title(names[turn])+note('فقط اجراکننده ببینه')+note(risk?'⭐ صدای غیرممکن ⭐':fa(points)+' امتیاز')+
        ticket('🙈',question)+note('زمان اجرا '+fa(risk?180:30+points*15)+' ثانیه')+
        (swapsLeft[turn]&&options.length&&!risk?button('تعویض · '+fa(swapsLeft[turn]),()=>{swapsLeft[turn]--;question=options.pop();soundReady()}):'')+
        note(risk?'اگر حدس نزنن تیم حذف می‌شه!':'فقط با صدا')+
        go('شروع اجرا',()=>{
          page(()=>timer+ticket('🔊','صداشو درار!')+go('درست گفتن',()=>resolve(true))+button('نتونستن',()=>resolve(false)))
          clock(risk?180:30+points*15,()=>resolve(false))
        }))
    }
    function auction(){
      page(()=>note(fa(points)+' امتیاز')+title(question)+
        (swaps&&options.length?button('تعویض سؤال · '+fa(swaps),()=>{question=options.pop();swaps--;auction()}):'')+
        pick('actor',names.map((n,i)=>[i,n]),actor,'تیم برندهٔ مزایده')+num('claim',range(50).map(i=>i+1),5,'تعداد ادعا')+
        go('شروع شمارش',()=>{
          actor=value('actor');claim=value('claim');count=0
          counting();clock(30,review)
        }))
    }
    function counting(){
      page(()=>timer+ticket('⏳',question)+title(names[actor]+' · ادعای '+fa(claim))+
        button(fa(count),()=>{if(++count>=claim)review();else counting()},'orb')+
        row(button('یکی کم کن',()=>{count=Math.max(0,count-1);counting()})+button('ویدیو چک',()=>pause(true)))+go('پایان',review))
    }
    function review(){
      stop()
      const drawReview=()=>page(()=>timer+note('بازبینی نهایی · ادعای '+fa(claim))+title(fa(count))+
        row(button('−',()=>{count=Math.max(0,count-1);drawReview()})+button('＋',()=>{count++;drawReview()}))+
        go('ثبت نتیجه',()=>resolve(count>=claim)))
      drawReview();clock(15,()=>resolve(count>=claim))
    }
    function resolve(ok){
      stop()
      if(sound&&risk&&!ok)return end([1-turn],'صدای غیرممکن حدس زده نشد')
      const gain=points+(sound&&!risk&&ok?Math.floor(remaining/30):0)
      if(ok)scores[actor]+=gain
      else if(!sound){
        const share=points/(scores.length===2?2:4)
        scores=scores.map((v,i)=>v+(i!==actor?share:2*count<claim?-share:0))
      }
      page(()=>title(ok?'موفق شدین!':'این بار نشد')+note(question)+go('ادامه',()=>{
        if(sound)next(board)
        else{turn=(turn+1)%names.length;board()}
      }))
    }
    if(sound)board();else categories()
  }

  function identities(limit){
    const draw=bag(source),targets=mix(range(names.length)),cards=[]
    function write(i){
      if(i===names.length)return ready()
      const dest=targets[(i+1)%targets.length]
      pass(targets[i],()=>page(()=>title('برای '+names[dest]+' بنویس')+field('نام شخصیت')+
        button('پیشنهاد',()=>screen.querySelector('input').value=draw().word)+
        go('ثبت',()=>{if(!values()[0])return notify('اسم رو بنویس')
          cards[dest]=values()[0];write(i+1)}),true))
    }
    function ready(){
      let left=limit
      const result=win=>{
        stop()
        if(win)scores[turn]+=left
        page(()=>title(cards[turn])+note(fa(win?left:0)+' امتیاز')+go('ادامه',()=>next(()=>turn?ready():write(0))))
      }
      const show=()=>page(()=>note(fa(left)+' سؤال باقی مونده')+ticket('🔍',cards[turn],'identity')+
        button('یک سؤال پرسیدم',ask)+go('جواب دادم',()=>result(true))+button('رد',()=>result(false)),true)
      const ask=()=>{if(--left<=0)result(false);else show()}
      pass(turn,()=>{
        page(()=>note('گوشی رو روی پیشونی بذار')+timer,true)
        clock(5,()=>{show();motion(ok=>{if(ok)ask()})})
      })
    }
    write(0)
  }

  function families(){
    let columns,letter,forms
    const alphabet=[...'ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی'].filter(c=>c!=='‌')
    function choose(){
      page(()=>note('دور '+fa(round))+title(names[(round-1)%names.length]+'، حرف رو انتخاب کن')+
        '<div class="letterBoard">'+alphabet.map(c=>button(c,()=>{letter=c;forms=[];write(0)})).join('')+'</div>'+
        note('موضوعات')+field('موضوع دلخواه')+row(source.map((x,i)=>'<label class="tag"><input type="checkbox" value="'+i+'" '+(i<6?'checked':'')+'>'+esc(x.word)+'</label>').join('')))
    }
    function write(i){
      if(!i){
        columns=[...screen.querySelectorAll('input:checked')].map(e=>source[+e.value].word)
        const custom=screen.querySelector('input:not([type=checkbox])').value.trim()
        if(custom&&!columns.includes(custom))columns.push(custom)
        if(!columns.length)return notify('حداقل یک موضوع انتخاب کن')
      }
      if(i===names.length)return judge()
      pass(i,()=>{
        function save(){
          forms.push(values().map(t=>t.replaceAll('ي','ی').replaceAll('ك','ک').replace(/[‌ ]+/g,' ')))
          write(i+1)
        }
        page(()=>timer+title('حرف «'+letter+'»')+columns.map(x=>'<div class="topicEntry"><i class="topicInitial" aria-hidden="true">'+esc(x.slice(0,1))+'</i>'+field(esc(x))+'</div>').join('')+go('استپ و ثبت پاسخ‌ها',save),true)
        clock(duration,save)
      })
    }
    function judge(){
      const answers=columns.flatMap((c,j)=>[...new Set(forms.map(x=>x[j]))].filter(Boolean).map(text=>({
        text,column:c,authors:range(names.length).filter(i=>forms[i][j]===text),only:forms.filter(x=>x[j]).length===1
      })))
      const tally=names.map(()=>0)
      function vote(){
        const a=answers.pop()
        if(!a){
          scores=scores.map((v,i)=>v+tally[i])
          return page(()=>title('نتیجهٔ دور '+fa(round))+names.map((n,i)=>note(n+' · '+fa(tally[i]))).join('')+
            go('ادامه',()=>{if(++round>rounds)end();else choose()}))
        }
        page(()=>note('داوری · '+a.column+' با '+letter)+title(a.text)+row(go('قبول',()=>{
          a.authors.forEach(i=>tally[i]+=a.only?20:a.authors.length===1?10:5)
          vote()
        })+button('رد',vote,'danger')))
      }
      vote()
    }
    choose()
  }

  function roles(){
    const mafia=id==='MAFIA',spy=id==='SPY',draw=bag(source)
    let hidden,doctor,detective,alive,intel,pair,day
    function deal(){
      alive=range(names.length)
      const order=mix(alive)
      hidden=order.slice(0,mafia&&names.length>=7?2:1)
      doctor=order.at(-1);detective=order.at(-2);intel='';day=1
      if(!mafia)pair=draw()
      reveal(0)
    }
    function role(i){
      if(spy)return hidden.includes(i)?'تو جاسوسی!':pair.name
      if(!mafia)return hidden.includes(i)?pair.similar:pair.word
      if(hidden.includes(i))return 'مافیا'+(hidden.length>1?' · یار تو '+names[hidden.find(j=>j!==i)]:'')
      if(i===doctor)return 'پزشک'
      if(i===detective)return 'کارآگاه'
      return 'شهروند'
    }
    function reveal(i){
      if(i===names.length)return mafia?night():talk()
      pass(i,()=>page(()=>note(fa(i+1)+' از '+fa(names.length))+title('گوشی دست '+names[i])+ticket(
        spy?(hidden.includes(i)?'🕵️':pair.emoji||'📍'):!mafia?'🔐':
          hidden.includes(i)?'😈':i===doctor?'🩺':i===detective?'🔎':'🏙️',
        role(i),mafia&&hidden.includes(i)?'villain':'')+(spy?note(hidden.includes(i)?'مکان رو از جواب‌ها حدس بزن و لو نرو.':'تو جاسوس نیستی. مکان رو مستقیم نگو و جاسوس رو پیدا کن.'):'')+go('دیدم، مخفی کن',()=>reveal(i+1)),true),'نمایش نقش')
    }
    function majority(ids){
      const counts=alive.map(i=>ids.filter(j=>j===i).length),max=Math.max(...counts)
      return max&&counts.filter(c=>c===max).length===1?alive[counts.indexOf(max)]:null
    }
    const target=(options,fn)=>row(options.map(i=>button(name(i),()=>fn(i))).join(''))
    function night(){
      const hits=[]
      let save
      function task(k){
        if(k===alive.length){
          const victim=majority(hits)
          return eliminate(victim===save?null:victim,true)
        }
        const i=alive[k]
        const act=()=>{
          function done(j){
            if(hidden.includes(i))hits.push(j)
            if(i===doctor)save=j
            if(i===detective)intel=names[j]+' · '+(hidden.includes(j)?'مافیا':'شهروند')
            task(k+1)
          }
          page(()=>note('شب '+fa(day)+' · '+role(i))+
            (hidden.includes(i)?title('هدف امشب')+target(alive.filter(j=>!hidden.includes(j)),done):
              i===doctor?title('نجات بده')+target(alive,done):
              i===detective?title('استعلام بگیر')+target(alive.filter(j=>j!==i),j=>{
                page(()=>title(hidden.includes(j)?'مافیا':'شهروند')+note(names[j])+go('دیدم',()=>done(j)),true)
              }):title('چشم‌هات رو ببند')+go('خوابم',()=>task(k+1))),true)
        }
        pass(i,act)
      }
      task(0)
    }
    function eliminate(i,nighttime){
      if(i!=null)alive=alive.filter(j=>j!==i)
      const left=alive.filter(j=>hidden.includes(j)).length
      const msg=i==null?(nighttime?'همه زنده موندن':'رأی مساوی شد'):names[i]+' حذف شد'
      if(!left||left*2>=alive.length){
        const winners=range(names.length).filter(j=>hidden.includes(j)===!!left)
        winners.forEach(j=>scores[j]++)
        return end(winners,left?'مافیا شهر رو گرفت!':'شهروندها بردن!',{
          roles:names.map((_,j)=>hidden.includes(j)?'مافیا 😈':j===doctor?'دکتر 🩺':j===detective?'کارآگاه 🕵️':'شهروند 🧑'),
          alive
        })
      }
      if(!nighttime)day++
      page(()=>symbol(nighttime?'🌅':'🌙')+title(msg)+go(nighttime?'شروع روز':'شروع شب',nighttime?talk:night))
    }
    function talk(){
      if(spy){
        const uncover=()=>{
          const verdict='جاسوس: '+names[hidden[0]]+' · مکان: '+pair.name
          complete(verdict)
          page(()=>'<div class="finalCup">🕵️</div>'+note('جاسوس این بود:')+title(names[hidden[0]])+
            '<strong class="spyPlace">'+esc((pair.emoji||'📍')+' مکان: '+pair.name)+'</strong>'+
            note('درست حدس زده بودید؟ اگه جاسوس لو نرفت، برنده اونه! 😏')+
            button('پز بده!',()=>shareWin(config.title,verdict,notify))+
            go('دوباره بازی کنیم!',setup)+button('بازگشت به خانه',exit),true)
        }
        page(()=>symbol('🗣️')+title('بحث و بازجویی!')+timer+
          note('نوبتی از هم سؤال بپرسید. جاسوس سعی کنه مکان رو بفهمه.')+go('جاسوس رو پیدا کردیم!',uncover),true)
        return clock(duration,uncover)
      }
      page(()=>symbol(mafia?'🌅':'🗣️')+title(mafia?'روز '+fa(day):spy?'جاسوس کیه؟':'نفوذی کیه؟')+
        note(alive.map(i=>names[i]).join(' · '))+note(mafia?'دربارهٔ مظنون‌ها بحث کنید':spy?'از هم سؤال بپرسید':'هر نفر یک سرنخ کوتاه بده')+
        timer+go('شروع رأی‌گیری',vote)+(spy?button('جاسوس مکان رو حدس زد',()=>finish(null,true)):''))
      clock(duration,vote)
    }
    function vote(){
      stop()
      const votes=[]
      function ballot(k){
        if(k===alive.length){
          const out=majority(votes)
          return mafia?eliminate(out,false):finish(out,false)
        }
        const i=alive[k]
        pass(i,()=>page(()=>title('رأی مخفی')+target(alive.filter(j=>j!==i),j=>{votes.push(j);ballot(k+1)}),true))
      }
      ballot(0)
    }
    function finish(suspect,guess){
      stop()
      const found=suspect===hidden[0]&&!guess
      const winners=alive.filter(i=>hidden.includes(i)!==found)
      winners.forEach(i=>scores[i]+=found?10:20)
      const summary=names[hidden[0]]+(spy?' جاسوس بود · '+pair.name:' نفوذی بود · '+pair.word+' / '+pair.similar)
      page(()=>note(guess?'حدس درست':suspect==null?'رأی برابر شد':'انتخاب جمع · '+names[suspect])+title(summary)+
        go('ادامه',()=>{if(spy||++round>rounds)end(spy?winners:null,summary);else deal()}))
    }
    deal()
  }

  setup()
  if(resume){
    function restoreFields(values){
      const count=screen.querySelector('[name=count]')
      if(count&&count.value!==values[0]){count.value=values[0];count.onchange?.()}
      screen.querySelectorAll('input,select').forEach((el,i)=>{
        if(el.type==='checkbox')el.checked=values[i]
        else el.value=values[i]??''
      })
    }
    try{
      for(const event of events.slice()){
        restoreFields(event.fields)
        if(event.left!=null){remaining=event.left;syncClock?.(remaining)}
        if(event.type==='time'){const f=finish;stop();f()}
        else if(event.type==='tilt')tilt(event.key)
        else [...buttons.values()][event.key]()
      }
      restoring=false
      if(finish&&resume.left!=null){remaining=resume.left;syncClock?.(remaining);deadline=performance.now()+remaining*1000}
      pause()
    }catch(error){
      stop();dead=true;document.removeEventListener('visibilitychange',visibility)
      window.removeEventListener('deviceorientation',orientation);throw error
    }
  }
  return {get seed(){return seed},stop(){
    dead=true;portrait();stop();lock?.release()
    document.removeEventListener('visibilitychange',visibility)
    window.removeEventListener('deviceorientation',orientation)
    screen.remove()
  }}
}
