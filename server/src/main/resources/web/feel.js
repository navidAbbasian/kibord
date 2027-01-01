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
// Theme-aware inline artwork stays available in the offline shell.
function settingsHero(version){
  return `<div class="pHero">
    <div><strong>تنظیمات</strong><button type="button" class="pVersion" data-action="versions" aria-label="بررسی نسخهٔ وب و اندروید">نسخهٔ وب <bdi dir="ltr">${version}</bdi> ‹</button></div>
    <svg aria-hidden="true" viewBox="0 0 174 124" fill="none">
      <ellipse cx="85" cy="106" rx="68" ry="9" fill="#06162e" opacity=".18"/>
      <g transform="rotate(-16 55 60)">
        <rect x="23" y="21" width="57" height="80" rx="9" fill="#bd774d"/>
        <rect x="23" y="17" width="57" height="80" rx="9" fill="#fff9e9"/>
        <path d="M37 24l6 8-6 8-6-8zm12 15 13 17-13 17-13-17z" fill="#ec5446"/>
      </g>
      <g transform="rotate(18 119 61)">
        <rect x="94" y="20" width="54" height="77" rx="10" fill="#102442"/>
        <rect x="94" y="16" width="54" height="77" rx="10" fill="#18466a" stroke="#fff7df" stroke-width="3"/>
        <rect x="100" y="22" width="42" height="65" rx="6" stroke="#bce6ed" stroke-dasharray="3 2"/>
        <path d="M107 43l9 6 5-12 5 12 9-6-4 17h-20zm5 20h18v3h-18z" fill="#ffca59"/>
      </g>
      <g transform="translate(78 68)">
        <circle cy="4" r="37" fill="#153348"/>
        <g fill="#ffbc41" stroke="#ffdb80" stroke-width="2">
          ${Array.from({length:8},(_,i)=>'<rect transform="rotate('+45*i+')" x="-8" y="-44" width="16" height="20" rx="4"/>').join('')}
          <circle r="34"/>
        </g>
        <circle r="23" fill="#dd791b"/><circle cy="2" r="21" fill="#18466a"/>
        <path d="M-10 2l7 7 14-15" stroke="#fff5df" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>
      </g>
      <g transform="rotate(13 133 89)">
        <rect x="113" y="70" width="39" height="39" rx="9" fill="#9d322c"/>
        <rect x="113" y="65" width="39" height="39" rx="9" fill="#ff6c55" stroke="#ffb28b" stroke-width="2"/>
        <g fill="#fff7db"><circle cx="123" cy="75" r="3.5"/><circle cx="132.5" cy="84.5" r="3.5"/><circle cx="142" cy="94" r="3.5"/></g>
      </g>
      <path d="M17 7l3 8 8 3-8 3-3 8-3-8-8-3 8-3zm137 2 2 6 6 2-6 2-2 6-2-6-6-2 6-2z" fill="#ffdf81"/>
    </svg>
  </div>`
}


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
    settingsHero(fa(version))+'<div class="pGroup"><h3>صدا و لرزش</h3>'+
    switches.slice(0,3).map(row).join('')+'<h3>نمایش کارت‌ها</h3><div>'+switches.slice(3).map(row).join('')+'</div></div>'+
    '<div class="pGroup"><h3>ظاهر</h3><div class="pModes">'+modes.map(([id,emoji,label])=>'<button data-option="mode" value="'+id+'"><i>'+emoji+'</i>'+label+'</button>').join('')+'</div>'+
    '<h3>سبک طراحی</h3>'+styles.map(([id,title,sub,hex])=>'<button class="pStyle" data-option="style" value="'+id+'"><span>'+title+'<small>'+sub+'</small></span>'+colors(hex)+'</button>').join('')+
    '</div><div class="pGroup"><h3>آمار و نشان‌ها</h3><div class="pPanel">'+stats+'<h4>نشان‌ها ('+fa(badges.filter(b=>b[3]).length)+' از ۶)</h4><div class="pBadges">'+
      badges.map(([symbol,title,detail,open])=>'<div class="'+(open?'':'locked')+'">'+(open?symbol:'🔒')+'<span>'+title+'<small>'+detail+'</small></span></div>').join('')+'</div></div>'+
    '</div><div class="pGroup"><h3>صدای شما</h3><div class="pPanel"><div class="pTypes"><button data-kind="bug">🐞 گزارش خطا</button><button data-kind="idea">💡 پیشنهاد و نظر</button></div>'+
      '<textarea id="feedback" aria-label="متن پیام" maxlength="2000"></textarea><button id="sendNote"></button><small role="status"></small></div>'+
    '<small class="pReport"></small>'+
    '<div class="pPanel pAbout"><div>🏆 نام اپ <b>کی برد؟</b></div><div>🔖 نسخه <b><bdi>'+fa(version)+'</bdi></b></div><div>🎲 بازی‌ها <b>'+fa(games.length)+' بازی دورهمی</b></div></div>'+
    '</div><div class="pFoot"><div>❤️</div>ساخته شده با عشق برای شب‌نشینی‌های ایرانی</div></section>')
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
