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
export function preferences(modal,btn){
  function show(){
    const choices=(k,title,options)=>'<h3>'+title+'</h3><div class="chips">'+Object.entries(options).map(([v,t])=>'<button data-option="'+k+'" value="'+v+'" class="'+(pref[k]===v?'chosen':'')+'">'+t+'</button>').join('')+'</div>'
    modal('تنظیمات',choices('style','ظاهر بازی',{patogh:'پاتوق',classic:'کلاسیک',retro:'رترو',clay:'خمیری',comic:'کمیک'})+
      choices('mode','روشنایی',{system:'سیستم',light:'روشن',dark:'تیره'})+
      Object.entries({sound:'افکت‌ها',music:'موسیقی',vibrate:'لرزش',lightDesk:'طرح سبک میز کارت',reduceMotion:'حرکت کمتر کارت‌ها',metrics:'سنجش محلی فریم',compactHand:'کارت‌های کوچک‌تر',fastLift:'انتخاب سریع‌تر کارت',byRank:'مرتب‌سازی ورق بر اساس ارزش'}).map(([k,t])=>'<button data-option="'+k+'">'+t+' · '+(pref[k]?'روشن':'خاموش')+'</button>').join('')+
      '<p>این اجرا • '+diagnostics.errors+' خطا'+(pref.metrics?' • '+diagnostics.slow+' فاصلهٔ بالای ۳۲ میلی‌ثانیه از '+diagnostics.frames:'')+'</p>'+
      '<p>لرزش به پشتیبانی گوشی و مرورگر بستگی داره.</p>'+btn('kb:stats','آمار و نشان‌ها')+btn('intro','آشنایی با بازی')+btn('install','نصب روی گوشی')+
      '<details><summary>گزارش خطا و پیشنهاد</summary><p>نام بازی، مدل گوشی و مراحلی که طی کردی رو همراه پیامت بنویس.</p><textarea id="feedback" rows="4" placeholder="پیام شما"></textarea>'+btn('feedback','اشتراک‌گذاری پیام')+'</details>')
    document.querySelectorAll('[data-option]').forEach(b=>b.onclick=()=>{
      const k=b.dataset.option
      pref[k]=b.value||!pref[k];save('prefs',pref);paint();tune(track);sound(undefined,40);show()
    })
  }
  show()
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
