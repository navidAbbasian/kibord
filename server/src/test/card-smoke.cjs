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
 // Optional visual fixture. Actual ownership and wire data are tested in PostgresIntegrationTest.
 const checkSkins=process.env.CHECK_SKINS==='1'
 if(checkSkins) await p.addInitScript(()=>{
   const W=window.WebSocket
   window.WebSocket=class extends W{
     set onmessage(fn){super.onmessage=e=>{
        const state=JSON.parse(e.data)
        if(state.match)for(const player of state.match.players){player.felt='feltRuby';player.back='backIris';player.frame='🌿'}
        fn({data:JSON.stringify(state)})
     }}
   }
 })
 await p.goto(base)
 await p.locator('.tile').first().waitFor()
 await shot('hub')
 assert.equal(await p.locator('.tile').count(),22)
 await tap('account');await tap('manageAccount');await tap('guest');await wait(()=>state)
 const modes=await (await p.request.get(base+'../api/v1/web/modes')).json()
 const tested=new Set()
 for(const x of modes){
   const {game,variant,size}=x
   if(x.party||['DOOZ','BACKGAMMON','LUDO'].includes(game))continue
   const key=game+(game==='HOKM'||game==='KHAJ'?size:variant)
   if(tested.has(key)||process.env.ONLY&&!process.env.ONLY.includes(game))continue
   tested.add(key)
   await p.waitForTimeout(730) // Keep back-to-back rooms below the live move limiter.
   await tap('select-'+game);await tap('host')
   if(variant!=='DEFAULT')await tap('variant-'+variant)
   const n=game==='JARIME'?10:game==='HAFT'?6:size
   await tap('size-'+n)
   const goal=x.goals.at(-1)
   if(x.goals.length>1)await tap('goal'+goal)
   if(x.teams)await tap('teams')
   await tap('create');await tap('fill')
   await wait(()=>state.match)
   assert.equal(state.match.variant,variant)
   assert.equal(state.match.goal,goal)
   assert.equal(state.match.players.length,n)
   await p.locator('.desk').waitFor()
   await p.waitForTimeout(100);await shot(key)
   assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'horizontal overflow '+key)
   if(checkSkins){
   const felt=p.locator('.desk [data-felt="feltRuby"]').first()
   await felt.waitFor({timeout:15000})
   const paint=await felt.evaluate(x=>getComputedStyle(x,'::before').backgroundImage)
   assert.ok(paint.includes('166, 54, 89'),key+paint)
   assert.ok(await p.locator('.desk [data-back="backIris"]').count()>0)
   }else if(['HOKM','KHAJ','UNO','HAFT','SHELEM'].includes(game)&&variant==='DEFAULT'){
     await wait(()=>state.match.scene.moves.length&&!state.match.breakMillis)
     await p.waitForTimeout(100)
     const seq=state.match.seq
     const hand=p.locator('.held.legal').first()
     if(await hand.count()){
       await hand.click();assert.equal(state.match.seq,seq);await hand.click()
       for(let j=0;j<2;j++){
         const btn=p.locator('dialog[open] [data-action^="desk:"]').first()
         if(await btn.count())await btn.click()
       }
     }else if(await p.locator('.bidBar').count()){
       await p.locator('.bidBar button[data-action^="desk:move"]').first().click()
     }else await p.locator('.trumps button,.controls button,.pot button').first().click()
     await wait(()=>state.match.seq>seq)
   }
   if(!checkSkins && game==='JARIME' && state.match.seat===0){
     await tap('desk:draw');await wait(()=>state.match.scene.fineTable.drawn&&!state.match.breakMillis)
     await tap('desk:put-1');await wait(()=>state.match.scene.fineTable.placed)
   }
   await tap('resign');await tap('confirm');await tap('leave')
   await wait(()=>!state.match)
   console.log(key,'passed')
 }
 assert.deepEqual(errors,[])
 }catch(e){if(p)console.log((await p.locator('body').innerText()).slice(0,500));throw e}
 finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})