// Test every game selection sheet and the slow/offline card renderer.
const {chromium,webkit}=require('playwright')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const reference=__dirname+'/menu-colors.json'
const update=process.argv.includes('--record')
const colors=update?{}:JSON.parse(fs.readFileSync(reference,'utf8'))
// Blur to 8 x 12 blocks to tolerate font rasterization and status indicators.
async function sample(page,png){
 return page.evaluate(async base64=>{
  const img=await createImageBitmap(new Blob([Uint8Array.from(atob(base64),c=>c.charCodeAt(0))],{type:'image/png'}))
  const canvas=document.createElement('canvas')
  canvas.width=8;canvas.height=12
  const ctx=canvas.getContext('2d')
  ctx.imageSmoothingQuality='high'
  ctx.drawImage(img,0,0,8,12)
  return Array.from(ctx.getImageData(0,0,8,12).data).filter((_,i)=>i%4!==3)
 },png.toString('base64'))
}
const engine=process.argv.includes('--webkit')?webkit:chromium
;(async()=>{
 const b=await engine.launch()
 try{
  const p=await b.newPage({viewport:{width:412,height:840},isMobile:true,hasTouch:true,serviceWorkers:'block'})
  p.setDefaultTimeout(7500)
  const errors=[]
  p.on('pageerror',e=>errors.push(e.message))
  await p.route('**/*_faces.png',r=>r.abort())
  await p.goto('http://127.0.0.1:18462/play/')
  const tap=k=>p.locator('[data-action="'+k+'"]').last().click()
  await p.locator('.tile').first().waitFor()
  const games=await p.locator('.tile').evaluateAll(nodes=>[...new Set(nodes.map(x=>x.dataset.action.slice(7)))])
  assert.ok(games.length>=22)
  for(const game of games){
   await tap('select-'+game)
   const dialog=p.locator('dialog[open]')
   await dialog.waitFor()
   const expected=[]
   const shared='DOOZ BACKGAMMON LUDO UNO HOKM SHELEM KHAJ HAFT JARIME NAMES MAFIA SPY INFILTRATOR who_am_i'.split(' ').includes(game)
   if(!'UNO HOKM SHELEM KHAJ who_am_i NAMES MAFIA INFILTRATOR'.split(' ').includes(game))expected.push('phone')
   if('DOOZ BACKGAMMON LUDO UNO HOKM SHELEM KHAJ HAFT JARIME'.split(' ').includes(game))expected.push('practice')
   if(shared)expected.push('lan')
   if(shared&&game!=='who_am_i')expected.push('host','quick')
   assert.deepEqual(await dialog.locator('.modeRow').evaluateAll(nodes=>nodes.map(el=>el.dataset.action)),expected,game)
   assert.equal(await dialog.locator('[data-action=join],[data-action=rank],[data-action=bots]').count(),0)
   const travel=await dialog.evaluate(d=>{
     const motion=d.getAnimations().find(a=>a.animationName==='modeIn')
     if(!motion)return null
     motion.pause()
     const points=[0,50,100,150,250].map(t=>{
       motion.currentTime=t
       const rect=d.getBoundingClientRect()
       return Math.round(100*(innerHeight-rect.top)/rect.height)
     })
     motion.finish()
     return points
   })
   assert.deepEqual(travel,[0,42,72,90,100],game+' sheet travel')
   await p.waitForTimeout(380)
   const fits=await dialog.evaluate(d=>d.scrollWidth<=d.clientWidth+1&&d.getBoundingClientRect().width<=innerWidth+1)
   assert.ok(fits,'overflow '+game)
   const png=await p.screenshot(process.env.SHOTS?{path:process.env.SHOTS+'modal-'+game+'.png'}:{})
   if(engine===webkit){
    const pixels=await sample(p,png)
    if(update)colors[game]=pixels
    else {
     const expected=colors[game]
     assert.equal(expected?.length,pixels.length,game+' reference')
     const delta=pixels.reduce((sum,c,i)=>sum+Math.abs(c-expected[i]),0)/pixels.length
     assert.ok(delta<18,game+' menu visual difference '+delta)
    }
   }
   if(['HOKM','KHAJ','SHELEM','HAFT','JARIME','UNO'].includes(game)){
    await tap('kb:guide:'+game)
    await dialog.locator('summary').filter({hasText:'پیش‌نمایش میز'}).click()
    await dialog.locator('.guideTable .back').waitFor()
   }
   if(await dialog.getAttribute('data-panel')==='modes'){
     await tap('close')
     await dialog.waitFor({state:'hidden'})
   }else await dialog.evaluate(d=>d.close())
  }
  const visible=await p.evaluate(async()=>{
    const {card}=await import('./cards.js')
    const box=document.createElement('div')
    box.innerHTML=card({suit:'SPADES',rank:'ACE'})+card({kind:'SKIP',color:'RED'})
    document.body.append(box)
    return [...box.children].every(c=>getComputedStyle(c,'::after').content.includes(c.getAttribute('aria-label')))
  })
  assert.ok(visible,'missing face fallback')
  assert.deepEqual(errors,[])
  if(update&&engine===webkit)fs.writeFileSync(reference,JSON.stringify(colors,null,0)+'\n')
  console.log(games.length,'menus, previews and missing sprite fallback passed')
 }finally{await b.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
