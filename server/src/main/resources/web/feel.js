import {read,save} from './studio.js'
const pref=read('prefs',{style:'patogh',mode:'system',music:true,sound:true,vibrate:true})
const diagnostics={frames:0,slow:0,errors:0}
let frameId=0,previousFrame=0
function sample(time){
  if(previousFrame&&document.visibilityState==='visible'){
    diagnostics.frames++
    if(time-previousFrame>32)diagnostics.slow++
  }
  previousFrame=time
  frameId=requestAnimationFrame(sample)
}
addEventListener('visibilitychange',()=>{previousFrame=0})
addEventListener('error',()=>diagnostics.errors++)
addEventListener('unhandledrejection',()=>diagnostics.errors++)
const system=matchMedia('(prefers-color-scheme:dark)')
export function bannerPrefix(){
  return ['comic','clay','classic','retro'].includes(pref.style)?'banner_'+pref.style+'_':'banner_'
}
function paint(){
  if(pref.metrics&&!frameId)frameId=requestAnimationFrame(sample)
  if(!pref.metrics&&frameId){cancelAnimationFrame(frameId);frameId=0;previousFrame=0}
  const html=document.documentElement
  html.dataset.lightDesk=pref.lightDesk?'1':'0'
  html.dataset.reduceMotion=(pref.reduceMotion??matchMedia('(prefers-reduced-motion: reduce)').matches)?'1':'0'
  html.dataset.compactHand=pref.compactHand?'1':'0'
  html.dataset.fastLift=pref.fastLift?'1':'0'
  html.dataset.byRank=pref.byRank?'1':'0'
  html.dataset.style=pref.style
  document.querySelectorAll('img[src*="/play/banner_"]').forEach(img=>{
    const base=img.getAttribute('src').replace(/banner_(clay_|comic_|retro_|classic_)?/,'banner_')
    img.src=base.replace('banner_',bannerPrefix())
  })
  html.dataset.tone=pref.mode==='system'?system.matches?'dark':'light':pref.mode
}
paint()
system.addEventListener?.('change',paint)
const effects=new Map()
let music,track='',started=false
export function sound(file='kalamz_button_click.wav',ms=0){
  if(document.hidden||!started)return
  if(pref.vibrate&&ms)navigator.vibrate?.(ms)
  if(!pref.sound)return
  if(!effects.has(file))effects.set(file,new Audio('/play/audio/'+file))
  const el=effects.get(file)
  el.volume=.45;el.currentTime=0;el.play().catch(()=>{})
}
export function musicSwitch(show){
  let el=document.querySelector('#musicSwitch')
  if(!show){el?.remove();return}
  if(!el){
    el=document.createElement('button')
    el.id='musicSwitch'
    let start,dragged=false
    el.style.touchAction='none'
    el.onpointerdown=e=>{start=e.clientY;dragged=false;el.setPointerCapture(e.pointerId)}
    el.onpointermove=e=>{
      if(!el.hasPointerCapture(e.pointerId)||Math.abs(e.clientY-start)<5)return
      dragged=true
      el.style.top=Math.min(92,Math.max(3,100*(e.clientY-18)/innerHeight))+'%'
    }
    el.onclick=()=>{if(dragged){dragged=false;return}pref.music=!pref.music;save('prefs',pref);tune(track);musicSwitch(true)}
    document.body.append(el)
  }
  el.textContent=pref.music?'♫':'♫×'
  el.setAttribute('aria-label','موسیقی بازی')
  el.setAttribute('aria-pressed',String(pref.music))
}
export function tune(next){
  if(next!==track){music?.pause();track=next;music=null}
  if(!pref.music||!started||!track||document.hidden){music?.pause();return}
  if(!music){music=new Audio('/play/audio/'+track);music.loop=true;music.volume=.17}
  if(music.paused)music.play().catch(()=>{})
}
document.addEventListener('visibilitychange',()=>tune(track))
document.addEventListener('click',e=>{
  if(!started){started=true;tune(track)}
  const btn=e.target.closest('button')
  if(!btn)return
  if(!btn.matches('[data-option]'))sound(undefined,10)
},true)
export function preferences(modal,{counts,dialog,library,fa,esc,version,notify}){
  const switches=[
    ['sound','🔊','افکت‌های صوتی'],['music','🎵','موسیقی پس‌زمینه'],['vibrate','📳','لرزش'],
    ['reduceMotion','♧','حرکت کمتر کارت‌ها'],['metrics','♧','سنجش محلی فریم از بازگشت بعدی'],
    ['compactHand','♧','کارت‌های کوچک‌تر'],['fastLift','♧','انتخاب سریع‌تر کارت'],
    ['lightDesk','◌','طرح سبک میز کارت'],['byRank','♠','مرتب‌سازی ورق بر اساس ارزش']
  ]
  const modes=[['system','🌗','سیستم'],['light','☀️','روشن'],['dark','🌙','تیره']]
  const styles=[
    ['patogh','پاتوق','پیش‌فرض · کرم، سبزآبی و مرجانی','11645F FFDD92 BD482C'],
    ['clay','خمیری','برجسته، کاراملی و سبز کاجی','086257 FFEFDA EA7624'],
    ['comic','کمیک','چاپ نقطه‌ای، سرمه‌ای و زرد','061A35 FFCA16 EC2646'],
    ['retro','رترو','دهه‌ی ۷۰، کرم، نارنجی و سبزآبی','C13B14 E9A820 177268'],
    ['classic','کلاسیک','همان ظاهر قبلی، بنفش و حباب‌دار','A78BFA F98BA0 63D8C7']
  ]
  const games=library(),total=[...counts.values()].reduce((a,b)=>a+b,0),n=counts.size
  const badges=[['🎈','قدم اول','اولین بازی',total>=1],['🌙','شب‌نشین','۱۰ بازی',total>=10],
    ['🏠','پاتوق‌دار','۵۰ بازی',total>=50],['🎪','جشنواره','۱۰۰ بازی',total>=100],
    ['🧭','کاشف','۵ بازی متفاوت',n>=5],['🃏','همه‌فن‌حریف','همه‌ی بازی‌ها',n>=12]]
  const stats=total?'<div class="pTotals"><b>'+fa(total)+' بازی</b><b>'+fa(n)+' بازی متفاوت</b></div><strong>پُرطرفدارهای جمع</strong>'+
    [...counts].sort((a,b)=>b[1]-a[1]).slice(0,3).map(([id,count])=>'<div>'+esc(games.find(g=>g.game===id)?.title||id)+' · '+fa(count)+' بار</div>').join(''):
    '<div class="pEmpty"><div>📊</div>هنوز بازی‌ای ثبت نشده — برید بترکونید تا اینجا پر شه! 🎉</div>'
  const row=([key,symbol,title])=>'<button type="button" class="pToggle" role="switch" data-option="'+key+'"><i aria-hidden="true">'+symbol+'</i><span>'+title+'</span><b aria-hidden="true"></b></button>'
  const swatch=hex=>'<rect width="17" height="17" x=".5" y=".5" rx="4" fill="#'+hex+'" stroke="#0005"/>'
  const colors=palette=>'<span class="pColors">'+palette.split(' ').map(hex=>'<svg aria-hidden="true" viewBox="0 0 18 18">'+swatch(hex)+'</svg>').join('')+'</span>'
  modal('تنظیمات','<section class="prefsPage">'+
    '<div class="pHero"><div aria-hidden="true">⚙️</div><strong>تنظیمات</strong></div>'+
    switches.slice(0,3).map(row).join('')+'<div>'+switches.slice(3).map(row).join('')+'</div>'+
    '<h3>ظاهر</h3><div class="pModes">'+modes.map(([id,emoji,label])=>'<button data-option="mode" value="'+id+'"><i>'+emoji+'</i>'+label+'</button>').join('')+'</div>'+
    '<h3>سبک طراحی</h3>'+styles.map(([id,title,sub,hex])=>'<button class="pStyle" data-option="style" value="'+id+'"><span>'+title+'<small>'+sub+'</small></span>'+colors(hex)+'</button>').join('')+
    '<h3>آمار و نشان‌ها</h3><div class="pPanel">'+stats+'<h4>نشان‌ها ('+fa(badges.filter(b=>b[3]).length)+' از ۶)</h4><div class="pBadges">'+
      badges.map(([symbol,title,detail,open])=>'<div class="'+(open?'':'locked')+'">'+(open?symbol:'🔒')+'<span>'+title+'<small>'+detail+'</small></span></div>').join('')+'</div></div>'+
    '<h3>صدای شما</h3><div class="pPanel"><div class="pTypes"><button data-kind="bug">🐞 گزارش خطا</button><button data-kind="idea">💡 پیشنهاد و نظر</button></div>'+
      '<textarea id="feedback" aria-label="متن پیام" maxlength="2000"></textarea><button id="sendNote"></button><small role="status"></small></div>'+
    '<small class="pReport"></small>'+
    '<div class="pPanel pAbout"><div>🏆 نام اپ <b>کی برد؟</b></div><div>🔖 نسخه <b><bdi>'+fa(version)+'</bdi></b></div><div>🎲 بازی‌ها <b>'+fa(games.length)+' بازی دورهمی</b></div></div>'+
    '<div class="pFoot"><div>❤️</div>ساخته شده با عشق برای شب‌نشینی‌های ایرانی</div></section>')
  dialog.dataset.panel='preferences'
  const header=dialog.querySelector('h2'),back=dialog.querySelector('[data-action=close]')
  back.textContent='→'
  back.setAttribute('aria-label','بازگشت')
  header.prepend(back)
  dialog.scrollTop=0
  back.focus({preventScroll:true})
  const options=dialog.querySelectorAll('[data-option]')
  const field=dialog.querySelector('#feedback'),submit=dialog.querySelector('#sendNote')
  const status=dialog.querySelector('.pPanel [role=status]')
  let kind
  function select(next){
    kind=next
    dialog.querySelectorAll('[data-kind]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.kind===kind)))
    field.placeholder=kind==='bug'?'چی خراب بود؟ کجای بازی؟ چطور پیش اومد؟':'چه بازی یا امکانی دوست داری اضافه بشه؟'
    submit.textContent=kind==='bug'?'ارسال گزارش ✉️':'ارسال پیشنهاد ✉️'
    submit.disabled=!field.value.trim()
    status.textContent=''
  }
  dialog.querySelectorAll('[data-kind]').forEach(b=>b.onclick=()=>select(b.dataset.kind))
  field.oninput=()=>select(kind)
  select('bug')
  submit.onclick=()=>{
    if(!field.value.trim())return
    const subject=(kind==='bug'?'گزارش خطا':'پیشنهاد')+' — کی برد؟ نسخه '+version
    const body=field.value.trim()+'\n\nنسخهٔ وب '+version
    location.href='mailto:abbasian.navid@gmail.com?subject='+encodeURIComponent(subject)+'&body='+encodeURIComponent(body)
    status.textContent='برای ارسال، پیام رو در برنامهٔ ایمیل تأیید کن.'
  }
  function refresh(){
    options.forEach(b=>{
      const key=b.dataset.option
      if(b.value)b.setAttribute('aria-pressed',String(pref[key]===b.value))
      else b.setAttribute('aria-checked',String(key==='reduceMotion'?document.documentElement.dataset.reduceMotion==='1':!!pref[key]))
    })
    dialog.querySelector('.pReport').textContent=(pref.metrics?fa(diagnostics.slow)+' فریم بالای ۳۲ میلی‌ثانیه · ':'')+fa(diagnostics.errors)+' خطای محلی در این اجرا'
  }
  options.forEach(b=>b.onclick=()=>{
    const k=b.dataset.option
    pref[k]=b.value||b.getAttribute('aria-checked')!=='true'
    if(!save('prefs',pref))notify('تنظیمات در مرورگر ذخیره نشد')
    paint();tune(track);sound(undefined,40);refresh()
  })
  refresh()
}
tune('kalamz_music_menu.mp3')

// Decorative only: never advance the game or consume seeded game randomness.
export function celebrate(){
  if(document.hidden||matchMedia('(prefers-reduced-motion: reduce)').matches||document.querySelector('.confetti'))return
  const layer=document.createElement('div')
  layer.className='confetti'
  layer.setAttribute('aria-hidden','true')
  document.body.append(layer)
  const palette=['#ffce58','#ff8591','#35d4bc','#a6afff','#ff9249']
  for(let i=0;i<42;i++){
    const bit=document.createElement('i')
    bit.style.backgroundColor=palette[i%5]
    bit.style.left=(i*37%100)+'%'
    layer.append(bit)
    bit.animate([{transform:'translateY(-20px)'},{transform:'translate('+((i%7-3)*14)+'px,108vh) rotate('+(360+i*19)+'deg) rotateY(540deg)'}],
      {duration:1250+i%8*95,delay:i%9*70,easing:'ease-in',fill:'both'})
  }
  setTimeout(()=>layer.remove(),2600)
}
