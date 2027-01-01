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
   for(let i=0;i<2;i++){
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
     await host.tapKey('size-2')
     await host.tapKey('create')
     const code=await host.locator('output').innerText()
     for(const p of clients.slice(1)){
       await p.tapKey('joinMenu');await p.tapKey('join')
       await p.fill('#code',code)
       await p.locator('form button').click()
       await wait(()=>p.state.queue||p.state.match)
     }
     await wait(()=>clients.every(p=>p.state.match))
     assert.equal(new Set(clients.map(p=>p.state.match.id)).size,1)
   }
   async function finish(){
     await host.tapKey('resign');await host.tapKey('confirm')
     for(const p of clients)await p.tapKey('leave')
     await wait(()=>clients.every(p=>!p.state.match))
   }
   for(const game of ['BACKGAMMON','LUDO']){
     await start(game)
     for(let turn=0;turn<10;turn++){
       const p=clients.find(p=>p.state.match.turn===p.state.match.seat)
       const {scene,seq}=p.state.match
       if(scene.moves.some(a=>a.key==='roll'))await p.tapKey('desk:board-roll')
       else if(scene.bg){
         const {from,to}=scene.moves[0]
         const canvas=p.locator('.boardInput')
         const {width,height}=await canvas.boundingBox()
         for(const point of [from,to]){
           const i=point>12?point-13:12-point
           const x=point===25?.5:point===0?.85:.018+(i+.5)*.894/12+(i>=6?.07:0)
           await canvas.tap({position:{x:x*width,y:(point===0?.97:point>12?.2:.8)*height}})
         }
       }else await p.tapKey('desk:board-'+scene.moves[0].key)
       await wait(()=>clients.every(p=>p.state.match.seq>seq))
       const [a,b]=clients.map(p=>p.state.match.scene)
       assert.deepEqual(a.proof,b.proof)
       assert.deepEqual(a.bg||a.ludo,b.bg||b.ludo)
       await p.waitForTimeout(850)
       if(!scene.moves.some(a=>a.key==='roll'))break
     }
     await finish()
     console.log(game,'synchronized')
   }
 }finally{await Promise.all(browsers.map(b=>b.close()))}
})().catch(e=>{console.error(e);process.exitCode=1})
