import {read,save} from './studio.js'
let warned=false
export function slots(game){
  const current=read('resume.'+game)
  if(!current)return []
  const {older=[],...head}=current
  return [head,...older]
}
function replaceSlots(game,entries){
  const [head,...older]=entries
  if(!save('resume.'+game,head?{...head,older}:null))return false
  if(!head&&read('lastPending')===game)save('lastPending',null)
  return true
}
export function checkpoint(data,notify){
  const game=data.config.game
  const rest=slots(game).filter(x=>x.seed!==data.seed).slice(0,4)
  if(replaceSlots(game,[{...data,savedAt:Date.now()},...rest])){
    save('lastPending',game)
    warned=false
  }else if(!warned){
    warned=true
    notify?.('بازی ذخیره نشد. فضای مرورگر رو بررسی کن.')
  }
}
export function removeSlot(game,seed){
  const all=slots(game), rest=all.filter(x=>x.seed!==seed)
  return rest.length===all.length||replaceSlots(game,rest)
}
// Keep lifetime badge totals even when the 200-entry result list rolls over.
export function playCounts(){
  const totals=new Map(read('olderPlays',[]))
  for(const row of read('scores',[]))totals.set(row.game,(totals.get(row.game)||0)+1)
  return totals
}
export function remember(id,game,result,online=false,seed){
  if(!online&&seed!=null)removeSlot(game,seed)
  const rows=read('scores',[])
  if(rows.some(r=>r.id===id))return
  const summary={id,game,result,online,date:Date.now()}
  if(save('scores',[summary,...rows].slice(0,200))&&rows.length>=200){
    const older=new Map(read('olderPlays',[]))
    for(const row of rows.slice(199))older.set(row.game,(older.get(row.game)||0)+1)
    save('olderPlays',[...older])
  }
}
export function stats(modal,library,esc,fa){
  const rows=read('scores',[])
  const games=new Set(rows.map(r=>r.game))
  const labels=[rows.length>=1&&'اولین دست',games.size>=5&&'اهل تنوع',rows.length>=25&&'پایهٔ ثابت',rows.some(r=>r.online)&&'هم‌بازی آنلاین'].filter(Boolean)
  modal('کارنامهٔ این دستگاه','<p>'+fa(rows.length)+' بازی · '+fa(games.size)+' عنوان · آخرین ۲۰۰ نتیجه</p>'+labels.map(x=>'<b>★ '+x+' </b>').join('')+rows.map(r=>'<article>'+esc(library().find(g=>g.game===r.game)?.title)+' · '+new Date(r.date).toLocaleDateString('fa-IR')+'<p>'+esc(r.result)+'</p></article>').join(''))
}
export async function shareWin(title,winner,notify){
  const text=title+' | '+winner+' · کی بُرد؟'
  try{
    const c=document.createElement('canvas'),ctx=c.getContext('2d')
    c.width=1080;c.height=720
    const bg=ctx.createLinearGradient(0,0,1080,720)
    bg.addColorStop(0,'#0e605b');bg.addColorStop(1,'#0a1c31')
    ctx.fillStyle=bg;ctx.fillRect(0,0,1080,720)
    ctx.textAlign='center';ctx.direction='rtl'
    ctx.strokeStyle='#ffda79';ctx.lineWidth=6;ctx.strokeRect(40,40,1000,640)
    ctx.fillStyle='#ffda79';ctx.font='bold 66px v';ctx.fillText('★   '+title+'   ★',540,188,960)
    ctx.fillStyle='#fff9ee';ctx.font='bold 92px v';ctx.fillText(winner,540,397,933)
    ctx.fillStyle='#71e9c2';ctx.font='54px v';ctx.fillText('کی بُرد؟',540,595)
    const file=new File([await new Promise(r=>c.toBlob(r))],'kibord.png',{type:'image/png'})
    if(navigator.canShare?.({files:[file]}))return await navigator.share({text,files:[file]})
    if(navigator.share)return await navigator.share({text})
    const link=document.createElement('a');link.download=file.name;link.href=URL.createObjectURL(file);link.click()
    setTimeout(()=>URL.revokeObjectURL(link.href),30000)
  }catch(e){if(e.name!=='AbortError')notify('اشتراک‌گذاری روی این مرورگر در دسترس نیست')}
}