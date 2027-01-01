const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 const p=await b.newPage({viewport:{width:375,height:760},isMobile:true,hasTouch:true})
 p.setDefaultTimeout(6000)
 const errors=[]
 p.on('pageerror',e=>{errors.push(e.message);console.log(String(e))})
 p.on('console',e=>{if(e.type()==='error')console.log(e.text().slice(0,170))})
 p.on('response',r=>{if(r.status()>=400)console.log(r.status(),r.url())})
 const tap=k=>p.locator('[data-action="'+k+'"]').last().click()
 const text=t=>p.getByRole('button',{name:t,exact:true}).last().click()
 const shot=async n=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+n+'.png'})}
 try{
 await p.goto('http://127.0.0.1:18462/play/')
 console.log('service worker support',await p.evaluate(()=>!!navigator.serviceWorker))
 await p.waitForFunction(()=>navigator.serviceWorker?.controller,null,{timeout:20000})
 await p.context().setOffline(true)
 await p.reload()
 await tap('tab-offline')
 await shot('offline')
 const games=await p.locator('.tile').evaluateAll(nodes=>nodes.map(x=>x.dataset.action.slice(7)))
 assert.equal(games.length,22)
 for(const game of games){
   if(process.env.ONLY&&!process.env.ONLY.split(' ').includes(game))continue
   await tap('select-'+game)
   if(game==='BACKGAMMON'||await p.locator('[data-action=practice]').count()){
     await tap(game==='BACKGAMMON'?'phone':'practice')
     await p.locator('.tableSetup').waitFor()
     if(game==='UNO'){
       assert.ok(await p.locator('[data-action="size-4"].chosen').isVisible())
       assert.ok(await p.locator('[data-action="goal200"].chosen').isVisible())
     }
     if(['HAFT','JARIME'].includes(game)){
       assert.equal(await p.locator('.seatCounter b').innerText(),'۴ نفر')
       assert.ok(await p.locator('.quickRules h4').count()>2)
     }
     if(game==='BACKGAMMON'){
       assert.equal(await p.locator('.boardChoice').count(),4)
       for(const variant of ['DUTCH','HYPER','IRANI']){
         await tap('variant-'+variant)
         assert.ok(await p.locator('[data-action=startPractice]').isVisible())
         await tap('boardVariants')
       }
       await tap('variant-DEFAULT')
     }
     await tap('startPractice')
     await p.locator('.desk,.board').waitFor()
     if(game==='LUDO')await tap('desk:board-roll')
     if(game==='DOOZ'){await tap('cell0');await p.waitForFunction(()=>document.querySelectorAll('.board i').length===2)}
     if(game==='JARIME')await tap('desk:draw')
     if(game==='UNO')await shot('offUNO')
     if(game==='DOOZ')await tap('leave')
     else {await tap('resign');await tap('confirm')}
   }else{
     if(!await p.locator('[data-action=phone]').count())await tap('lan')
     await tap('phone')
     await p.locator('.setupIntro').waitFor()
     if(await p.locator('.countGrid').count())await p.locator('.countGrid button').first().click()
     assert.ok(await p.locator('.setupIntro h2').isVisible(),game+' setup title')
     if(game==='dor'){
       await p.locator('.entries input:visible').first().fill('آبی')
       await p.locator('.advance').click()
       await p.locator('.setupOption').nth(1).click()
       await p.locator('.editCount').click()
       assert.equal(await p.locator('.entries input:visible').first().inputValue(),'آبی')
       await p.locator('.advance').click()
       assert.equal(await p.locator('.setupOption').nth(1).getAttribute('aria-pressed'),'true')
     }
     for(let i=0;i<3&&await p.locator('.advance').isVisible();i++)await p.locator('.advance').click()
     await text('بزن بریم!')
     await p.waitForTimeout(300)
     await shot('off'+game)
     if(['taboo','forehead'].includes(game)){
       if(game==='forehead'){
         await text('۹۰ ثانیه')
         assert.equal(await p.locator('.chosenTime').textContent(),'۹۰ ثانیه')
       }
       await text('شروع نوبت')
       if(game!=='forehead')assert.equal(await p.locator('.dial .sweep').evaluate(el=>getComputedStyle(el).transitionDuration),'0.3s')
       await text(game==='taboo'?'درست گفت! ✅':'درست');await text('پایان نوبت');await text('ثبت امتیاز')
     }
     if(game==='kalamz'){await text('نوشتن کلمه‌ها');await text('پیشنهاد از بانک');await text('ثبت و ادامه')}
     if(game==='esm_ramz'){
       assert.equal(await p.locator('.cipher').count(),0)
       await text('نمایش نقشه')
       const at=await p.locator('.cipher .side3').evaluate(el=>Array.from(el.parentElement.children).indexOf(el))
       await text('حفظ شدیم — قایم کن و شروع!')
       await text('پایان نوبت')
       for(let n=0;n<2;n++)await p.locator('.cipher button').nth(at).click()
       assert.equal(await p.locator('.finalMap span').count(),25)
       await p.waitForTimeout(500)
       await shot('end'+game)
       await text('دست بعد — تخته‌ی تازه!')
       assert.equal(await p.locator('.cipher').count(),0)
       await text('نمایش نقشه')
     }
     if(game==='gandegoo'){
       const tags=p.locator('.categoryChoices label')
       const start=p.locator('.roomBody .primary')
       assert(await start.isDisabled())
       await tags.nth(0).click()
       assert(await start.isDisabled())
       await tags.nth(1).click()
       await text('شروع بازی')
       await p.locator('.tier button').first().click();await text('شروع شمارش');await text('پایان');await text('ثبت نتیجه')}
     if(game==='sedasazi'){await p.locator('.tier button').first().click();await text('آماده‌ام');await text('شروع اجرا');await text('درست گفتن')}
     if(game==='NAMES'){await text('ب');await text('آماده‌ام');await text('استپ و ثبت پاسخ‌ها')}
     if(game==='SPY'||game==='MAFIA'||game==='INFILTRATOR'){await text('نمایش نقش');await text('دیدم، مخفی کن')}
     if(game==='SPY'){
       for(let i=1;i<8&&await p.getByRole('button',{name:'نمایش نقش'}).count();i++){
         await text('نمایش نقش')
         await text('دیدم، مخفی کن')
       }
       await text('جاسوس رو پیدا کردیم!')
       assert.match(await p.locator('.spyPlace').innerText(),/مکان/)
       await p.waitForTimeout(500)
       await shot('end'+game)
       await text('دوباره بازی کنیم!')
     }
     if(game==='who_am_i'){await text('آماده‌ام');await text('پیشنهاد');await text('ثبت')}
     if(game==='dor'||game==='esm_famil_sorati'){await text('شروع');await p.locator('.orb').click();await p.locator('.skip').click()}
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
