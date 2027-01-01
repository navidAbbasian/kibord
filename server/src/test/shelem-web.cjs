const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
const base='http://127.0.0.1:18462/play/'
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 const errors=[]
 let p
 try{
 p=await b.newPage({viewport:{width:375,height:760},hasTouch:true,isMobile:true})
 p.setDefaultTimeout(7500)
 p.on('pageerror',m=>{console.log(m.message);errors.push(m.message)})
 let state
 p.on('websocket',ws=>ws.on('framereceived',({payload})=>{state=JSON.parse(payload);if(state.note)console.log(state.note)}))
 const tap=key=>p.locator('[data-action="'+key+'"]').last().click()
 const wait=async fn=>{for(let i=0;i<200;i++){if(fn())return;await p.waitForTimeout(100)}throw Error('timeout '+fn)}
 const shot=async n=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+n+'.png',fullPage:true})}
 await p.goto(base)
 await p.locator('.tile').first().waitFor()
 await shot('hub')
 assert.equal(await p.locator('.tile').count(),22)
 await tap('select-SHELEM');await tap('quick');if(await p.locator('[data-action=guest]').count())await tap('guest');await tap('bots');await tap('startBots')
 const current=()=>state?.match
 const mine=()=>current()&&current().seat===current().turn
 for(let n=0;n<14;n++){
   await wait(()=>mine()||current()?.scene.played.length>0)
   if(current().scene.played.length)break
   const seq=current().seq
   if(current().scene.text.includes('خواندن')){
     const pass=p.locator('.controls button').filter({hasText:'پاس'})
     if(await pass.count())await pass.click()
     else await p.getByText('می‌بندم',{exact:true}).click()
   }else{
     const c=p.locator('.held.legal').first()
     await c.click();await c.click()
   }
   await wait(()=>current().seq!==seq)
 }
 await wait(()=>current()?.scene.played.length)
 const scene=current().scene
 const suit={SPADES:'پیک',HEARTS:'دل',CLUBS:'گشنیز',DIAMONDS:'خشت'}[scene.played[0].suit]
 console.log(scene.played[0],scene.text)
 assert(scene.text.includes('حکم '+suit))
 await p.locator('.place .paper b').first().waitFor()
 const bg=await p.locator('.place .paper b').first().evaluate(el=>getComputedStyle(el).backgroundColor)
 assert.equal(bg,'rgba(0, 0, 0, 0)')
 await shot('shOpening')
 await tap('resign');await tap('confirm');await tap('leave')
 assert.deepEqual(errors,[])
 }catch(e){if(p)console.log((await p.locator('body').innerText()).slice(0,500));throw e}
 finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})