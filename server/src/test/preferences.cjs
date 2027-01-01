const {chromium,webkit}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const base=process.env.TEST_URL||'http://127.0.0.1:18462/play/'
 for(const engine of [chromium,webkit]){
  const browser=await engine.launch()
  try{
   const p=await browser.newPage({viewport:{width:411,height:841},isMobile:true,hasTouch:true,colorScheme:'light',serviceWorkers:'block'})
   const errors=[]
   p.on('pageerror',e=>errors.push(e.message))
   p.setDefaultTimeout(7500)
   const tap=k=>p.locator('[data-action="'+k+'"]').last().click()
   const open=async()=>{await tap('account');await tap('preferences');await p.locator('.prefsPage').waitFor()}
   const shot=async n=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+engine.name()+'-'+n+'.png',animations:'disabled'})}
   await p.goto(base)
   await open()
   await p.evaluate(()=>document.fonts.ready)
   const sheet=p.locator('dialog[open]')
   await shot('top')
   const version=sheet.locator('.pVersion bdi')
   assert.match(await version.innerText(),/^[۰-۹]+[.][۰-۹]+[.][۰-۹]+$/)
   assert.equal(await version.innerText(),await sheet.locator('.pAbout bdi').innerText())
   assert.ok((await version.boundingBox()).y<210)
   assert.equal(await p.locator('[data-action=local]').count(),0)
   assert.equal(await sheet.locator('[role=switch]').count(),9)
   assert.equal(await sheet.locator('.pBadges>div').count(),6)
   assert.deepEqual(await sheet.locator('[data-option=style]').evaluateAll(x=>x.map(b=>b.value)),['patogh','clay','comic','retro','classic'])
   await sheet.evaluate(el=>el.scrollTop=685)
   await shot('styles')
   await sheet.evaluate(el=>el.scrollTop=el.scrollHeight)
   await shot('end')
   const text=sheet.locator('#feedback')
   assert.ok(await sheet.locator('#sendNote').isDisabled())
   await text.fill('نمونه')
   await sheet.locator('[data-kind=idea]').click()
   assert.equal(await sheet.locator('#sendNote').innerText(),'ارسال پیشنهاد ✉️')
   assert.ok(await sheet.locator('#sendNote').isEnabled())
   await sheet.locator('[data-option=sound]').click()
   assert.equal(await text.inputValue(),'نمونه')
   for(const width of [320,411,1280]){
    await p.setViewportSize({width,height:800})
    for(const style of ['classic','clay','comic','retro','patogh']){
     await sheet.locator('[value='+style+']').click()
     assert.ok(await sheet.evaluate(el=>el.scrollWidth<=el.clientWidth+1),style+' '+width)
    }
   }
   await sheet.locator('[value=dark]').click()
   await sheet.evaluate(el=>el.scrollTop=0)
   await shot('desktop')
   await tap('close')
   await p.reload()
   await open()
   assert.equal(await sheet.locator('[data-option=sound]').getAttribute('aria-checked'),'false')
   assert.equal(await sheet.locator('[value=dark]').getAttribute('aria-pressed'),'true')
   await tap('close')
   const totals=await p.evaluate(async()=>{
     const {remember,playCounts}=await import('./history.js')
     for(let i=0;i<205;i++)remember('test'+i,i<2?'DOOZ':'HOKM','برد')
     remember('test204','HOKM','برد')
     return Object.fromEntries(playCounts())
   })
   assert.deepEqual(totals,{DOOZ:2,HOKM:203})
   await open()
   assert.equal(await sheet.locator('.pBadges .locked').count(),2)
   await sheet.locator('.pVersion').click()
   await sheet.locator('.versions .syncState[data-synced=true]').waitFor()
   assert.deepEqual(errors,[])
   console.log(engine.name(),'settings passed')
  }finally{await browser.close()}
 }
})().catch(err=>{console.error(err);process.exitCode=1})
