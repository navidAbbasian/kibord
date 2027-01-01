// Start the test server on 18462 before running. Only the initial cache fill may use HTTP.
const {chromium}=require('playwright')
const assert=require('node:assert/strict')
const games={DOOZ:2,UNO:2,who_am_i:2,LUDO:2,BACKGAMMON:2,HOKM:3,KHAJ:4,HAFT:2,JARIME:2,SHELEM:4,NAMES:2,MAFIA:5,SPY:3}
const tap=(p,k)=>p.locator('[data-action="'+k+'"]').last().click()
const lan=(p,k)=>tap(p,'lan-'+k)
const url=process.env.TEST_URL||'http://127.0.0.1:18462/play/'
async function link(host,p){
  await lan(p,'request')
  const offer=await p.inputValue('#lan-out')
  await lan(host,'invite')
  await host.fill('#lan-data',offer)
  await lan(host,'answer')
  const answer=await host.inputValue('#lan-out')
  await lan(host,'back')
  await p.fill('#lan-data',answer)
  await lan(p,'accept')
  await p.locator('.lanPlayers').waitFor({timeout:18000})
}
;(async()=>{
 const android=process.env.ANDROID_SEAT
 const b=await chromium.launch(android?{args:['--disable-features=WebRtcHideLocalIpsWithMdns']}:{})
 const errors=[],pages=[]
 let device
 try{
  for(const [game,n] of Object.entries(games)){
   if(process.env.ONLY&&!process.env.ONLY.split(' ').includes(game))continue
   console.log('Opening',game)
   for(let i=0;i<n;i++){
     const native=String(i)===android
     if(!pages[i]){
       const p=pages[i]=native?(device=await chromium.connectOverCDP('http://127.0.0.1:19841')).contexts()[0].pages()[0]:await b.newPage({viewport:{width:412,height:840},isMobile:true,hasTouch:true,colorScheme:'dark'})
       p.setDefaultTimeout(9000)
       p.on('pageerror',e=>{errors.push(e.message);console.error(e.stack)})
       p.on('dialog',d=>d.accept())
       if(!native){
         await p.goto(url)
         await p.waitForFunction(()=>navigator.serviceWorker?.controller,null,{timeout:45000})
         await p.context().setOffline(true)
         await p.reload()
         await p.context().setOffline(false)
         await p.context().route('**/*',r=>r.abort())
       }
     }
     const p=pages[i]
     if(!native){
       await tap(p,'select-'+game)
       if(game==='UNO'){
         assert.deepEqual(await p.locator('.modeRow').evaluateAll(nodes=>nodes.map(e=>e.dataset.action)),['practice','lan','host','quick'])
         if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+'sheet.png',animations:'disabled'})
       }
       await tap(p,'lan')
     }
     await lan(p,'manual')
     await p.fill('#lan-name','بازیکن '+i)
     if(!i)await lan(p,'offline')
     else await link(pages[0],p)
   }
   const all=pages.slice(0,n),[host,guest]=all
   for(const [index,p] of all.entries()){
     if(String(index)===android)continue
     const panel=p.locator('dialog[open] .lanRoom')
     await panel.waitFor()
     await p.waitForTimeout(350)
     assert.ok((await panel.boundingBox()).y<160,'nearby room should open at the top')
     assert.equal(await p.locator('dialog h2 [data-action=lan-exit]').count(),1)
   }
   if(game==='UNO')await host.selectOption('#lan-variant','SPARK')
   await lan(host,'start')
   if(game==='who_am_i'){
     for(const [i,p] of all.entries()){await p.fill('#lan-word','مخفی'+i);await lan(p,'word')}
     for(const [i,p] of all.entries()){
       await p.waitForSelector('[data-action=lan-solved]')
       assert.ok(!(await p.innerText('.lanRoom')).includes('مخفی'+(1-i)))
       await lan(p,'solved')
     }
     await host.waitForSelector('[data-action=lan-again]')
   }else if(game==='DOOZ'){
     for(const [i,x] of [0,3,1,4,2].entries())await tap(all[i%2],'cell'+x)
     for(const p of all)await p.getByText(/برنده شد/).first().waitFor()
   }else{
     for(const p of all)await p.locator('.lanTable .desk').waitFor()
     if(game==='NAMES'){
       for(const p of all){
         await p.locator('.answers input').first().fill('آزمایش')
         await p.locator('.answers button').click()
       }
       for(const p of all)await p.locator('.lanTable .recap').waitFor()
     }
     if(game==='MAFIA'){
       for(const p of all){
         const role=p.locator('.secretSeat')
         assert.equal(await role.locator('strong').isVisible(),false)
         await role.locator('summary').click()
         assert.ok(await role.locator('strong').isVisible())
         await role.locator('summary').click()
       }
     }
     if(game==='UNO')for(const p of all){
       await p.waitForTimeout(500)
       assert.ok(await p.locator('.rack').evaluate(el=>el.clientHeight>45),'hand clipped')
     }
     if(process.env.SHOTS)await host.screenshot({path:process.env.SHOTS+game+'.png',animations:'disabled'})
   }
   assert.deepEqual(errors,[])
   if(android===undefined){
     for(const p of all.reverse()){
       await p.evaluate(()=>document.querySelector('dialog').close())
       await p.waitForTimeout(70)
     }
   }
   console.log(game,'PASS',n)
  }
 }finally{await device?.close();await b.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
