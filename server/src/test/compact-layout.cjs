const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 const p=await b.newPage({viewport:{width:320,height:568},isMobile:true,hasTouch:true})
 p.setDefaultTimeout(6000)
 const errors=[]
 p.on('pageerror',e=>{errors.push(e.message);console.log(String(e))})
 p.on('console',e=>{if(e.type()==='error')console.log(e.text().slice(0,170))})
 p.on('response',r=>{if(r.status()>=400)console.log(r.status(),r.url())})
 const tap=k=>p.locator('[data-action="'+k+'"]').last().click()
 const text=t=>p.getByRole('button',{name:t,exact:true}).last().click()
 const shot=async n=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+n+'.png'})}
 async function fits(selector){
   await p.waitForTimeout(400)
   const boxes=await p.locator(selector).evaluateAll(els=>els.map(e=>{
     const {x,y,right,bottom}=e.getBoundingClientRect()
     return {x,y,right,bottom}
   }))
   assert.ok(boxes.length&&boxes.every(r=>r.x>=-1&&r.y>=-1&&r.right<=321&&r.bottom<=569),selector+JSON.stringify(boxes))
 }
 try{
 await p.goto('http://127.0.0.1:18462/play/')
 console.log('service worker support',await p.evaluate(()=>!!navigator.serviceWorker))
 await p.waitForFunction(()=>navigator.serviceWorker?.controller,null,{timeout:20000})
 await p.context().setOffline(true)
 await p.reload()
 await tap('tab-offline')
 await shot('offline')
 const games=['JARIME','BACKGAMMON','dor','esm_famil_sorati','taboo','sedasazi','MAFIA','KHAJ','UNO','DOOZ']
 for(const game of games){
   if(process.env.ONLY&&!process.env.ONLY.split(' ').includes(game))continue
   await tap('select-'+game)
   if(game==='BACKGAMMON'||await p.locator('[data-action=practice]').count()){
     await tap(game==='BACKGAMMON'?'phone':'practice')
     await p.locator('.tableSetup').waitFor()
     if(game==='BACKGAMMON'){
       assert.equal(await p.locator('.boardChoice').count(),4)
       await tap('variant-DEFAULT')
     }
     await tap('startPractice')
     await p.locator('.desk,.board').waitFor()
     await p.waitForTimeout(900)
     if(game==='JARIME'){
       await tap('desk:draw')
       await p.waitForFunction(()=>document.querySelector('.stack.active .reveal')&&!document.querySelector('.turnline time')?.textContent)
       const a=await p.locator('.stack.active .deck').boundingBox()
       const b=await p.locator('.stack.active .slot').boundingBox()
       await p.mouse.move(a.x+a.width/2,a.y+a.height/2)
       await p.mouse.down()
       await p.mouse.move(b.x+b.width/2,b.y+b.height/2,{steps:5})
       await p.mouse.up()
       await p.waitForFunction(()=>document.querySelector('.flying')?.getAnimations().some(a=>a.effect.getTiming().duration===750))
       await p.waitForTimeout(900)
     }
     if(game==='BACKGAMMON')await fits('.bottom button')
     if(game==='DOOZ')assert.equal(await p.locator('.board button').count(),9)
     if(game==='UNO')assert.equal(await p.locator('.discard .paper').count(),3)
     if(game==='KHAJ'){
       await fits('.khaj .paper')
       const inside=await p.locator('.felt').evaluate(f=>{
         const r=f.getBoundingClientRect(),style=getComputedStyle(f,'::before')
         const rx=parseFloat(style.width)/2,ry=parseFloat(style.height)/2
         return Array.from(f.querySelectorAll('.khaj .paper')).every(el=>{
           const c=el.getBoundingClientRect()
           return [c.left,c.right].every(x=>[c.top,c.bottom].every(y=>Math.hypot((x-r.x-r.width/2)/rx,(y-r.y-r.height/2)/ry)<1))
         })
       })
       assert.ok(inside,'khaj cards outside felt')
     }
     await shot(game)
     if(game==='DOOZ')await tap('leave')
     else {await tap('resign');await tap('confirm')}
   }else{
     if(!await p.locator('[data-action=phone]').count())await tap('lan')
     await tap('phone')
     await p.locator('.setupIntro').waitFor()
     if(await p.locator('.countGrid').count())await p.locator('.countGrid button').first().click()
     for(let i=0;i<3&&await p.locator('.advance').isVisible();i++)await p.locator('.advance').click()
     await text('بزن بریم!')
     await p.waitForTimeout(300)
     if(game==='MAFIA'){await text('نمایش نقش');await fits('.ticket')}
     if(game==='taboo'){
       await text('شروع نوبت')
       await fits('.roomBody button')
       assert.ok(await p.locator('.dial svg').evaluate(svg=>svg.getBoundingClientRect().width>=60))
     }
     if(game==='sedasazi')await fits('.roomBody .danger')
     if(game==='dor'||game==='esm_famil_sorati'){
       await text('شروع')
       await fits('.skip')
       const gap=await p.evaluate(()=>document.querySelector('.skip').getBoundingClientRect().top-
         Math.max(...Array.from(document.querySelectorAll('.around span'),e=>e.getBoundingClientRect().bottom)))
       assert.ok(gap>=4,'seat gap '+gap)
     }
     await shot(game)
     await text('توقف');await text('ادامه بازی')
     await text('خروج');await text('پایان بازی')
   }
   await p.locator('.tile').first().waitFor()
   console.log(game,'passed')
 }
 assert.deepEqual(errors,[])
 }catch(e){console.log((await p.locator('body').innerText()).slice(0,420));throw e}
 finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
