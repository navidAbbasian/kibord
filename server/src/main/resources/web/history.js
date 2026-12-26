import {read,save} from './studio.js'
export function checkpoint(data){
  if(save('resume.'+data.config.game,data))save('lastPending',data.config.game)
}
export function clearPending(game){
  save('resume.'+game,null)
  if(read('lastPending')===game)save('lastPending',null)
}
export function remember(id,game,result,online=false){
  if(!online)clearPending(game)
  const rows=read('scores',[])
  if(rows.some(r=>r.id===id))return
  const summary={id,game,result,online,date:Date.now()}
  save('scores',[summary,...rows].slice(0,200))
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