const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
const base='http://127.0.0.1:18462/play/'
;(async()=>{
 const browsers=await Promise.all([chromium.launch(),webkit.launch()])
 const clients=[]
 const wait=async test=>{
   for(let i=0;i<150;i++){if(test())return;await new Promise(r=>setTimeout(r,100))}
   throw Error('timeout '+test)
 }
 try{
   for(let i=0;i<4;i++){
     const p=await browsers[i%2].newPage({viewport:{width:375,height:760},isMobile:true,hasTouch:true})
     p.setDefaultTimeout(7500)
     p.tapKey=k=>p.locator('[data-action="'+k+'"]').last().click()
     p.on('websocket',w=>w.on('framereceived',({payload})=>{p.state=JSON.parse(payload)}))
     p.on('pageerror',e=>console.log(e.message))
     await p.goto(base)
     await p.tapKey('account');await p.tapKey('manageAccount');await p.tapKey('register')
     await p.fill('[name=username]','mix'+Date.now()+i)
     await p.fill('[name=password]','test-only')
     await p.fill('[name=displayName]','نفر '+i)
     await p.locator('form button:not(.showPassword)').click()
     await wait(()=>p.state)
     clients.push(p)
   }
   const host=clients[0]
   async function start(kind){
     await host.tapKey('select-'+kind);await host.tapKey('host')
     await host.tapKey('size-4')
     if(kind==='KHAJ')await host.tapKey('teams')
     await host.tapKey('create')
     const code=await host.locator('output').innerText()
     for(const p of clients.slice(1)){
       await p.tapKey('joinMenu');await p.tapKey('join')
       await p.fill('#code',code)
       await p.locator('form button').click()
       await wait(()=>p.state.queue||p.state.match)
     }
     if(kind==='KHAJ'){
       await host.tapKey('partner2')
       await wait(()=>host.state.queue.partner===2)
       await host.tapKey('fill')
     }
     await wait(()=>clients.every(p=>p.state.match))
     assert.equal(new Set(clients.map(p=>p.state.match.id)).size,1)
   }
   async function finish(){
     await host.tapKey('resign');await host.tapKey('confirm')
     for(const p of clients)await p.tapKey('leave')
     await wait(()=>clients.every(p=>!p.state.match))
   }
   await start('KHAJ')
   assert.equal(clients[2].state.match.seat,2)
   assert.equal(new Set(clients.flatMap(p=>p.state.match.scene.cards.map(c=>c.rank+c.suit))).size,16)
   for(let i=0;i<4;i++){
     const p=clients.find(c=>c.state.match.turn===c.state.match.seat)
     await p.tapKey('desk:hand0');await p.tapKey('desk:hand0')
     if(await p.locator('dialog[open] .take').count())await p.locator('dialog[open] .take').first().click()
     await wait(()=>clients.every(c=>c.state.match.seq===i+1))
   }
   await finish()
   console.log('team selection and four private hands passed')
   await start('JARIME')
   const player=clients.find(c=>c.state.match.turn===c.state.match.seat)
   await player.tapKey('desk:draw')
   await wait(()=>clients.every(c=>c.state.match.scene.fineTable.drawn&&!c.state.match.breakMillis))
   const source=player.locator('.stack.active .deck'), destination=player.locator('[data-action="desk:put-1"]')
   await source.dragTo(destination)
   await wait(()=>player.state.match.scene.fineTable.placed)
   const voters=clients.filter(p=>p!==player)
   await voters[0].tapKey('desk:fine:0')
   await wait(()=>clients.every(p=>p.state.match.scene.fineTable.ballot))
   for(const p of voters.slice(0,2))await p.tapKey('desk:yes:0')
   await wait(()=>clients.every(p=>!p.state.match.scene.fineTable.ballot))
   assert.ok(player.state.match.scene.fineTable.penalties.some(v=>v>0))
   await finish()
   console.log('draw, placement and vote passed')
 }finally{await Promise.all(browsers.map(b=>b.close()))}
})().catch(e=>{console.error(e);process.exitCode=1})