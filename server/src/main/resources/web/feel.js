import {read,save} from './studio.js'
const pref=read('prefs',{style:'patogh',mode:'system',music:true,sound:true,vibrate:true})
const system=matchMedia('(prefers-color-scheme:dark)')
function paint(){
  const html=document.documentElement
  html.dataset.style=pref.style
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
    modal('تنظیمات',choices('style','ظاهر بازی',{patogh:'پاتوق',classic:'کلاسیک',retro:'رترو'})+
      choices('mode','روشنایی',{system:'سیستم',light:'روشن',dark:'تیره'})+
      Object.entries({sound:'افکت‌ها',music:'موسیقی',vibrate:'لرزش'}).map(([k,t])=>'<button data-option="'+k+'">'+t+' · '+(pref[k]?'روشن':'خاموش')+'</button>').join('')+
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
