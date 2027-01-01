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
 const checkTrim=()=>p.waitForFunction(()=> {
       const canvas=document.querySelector('.boardInput')
       if(!canvas?.width||!canvas.height||!canvas.dataset.trim)return false
       const rgb=canvas.dataset.trim==='trimIce'?[145,234,250]:[255,214,129]
       const pixels=canvas.getContext('2d').getImageData(0,0,canvas.width,canvas.height).data
       let count=0
       for(let i=0;i<pixels.length;i+=4){
         if(Math.abs(pixels[i]-rgb[0])<8&&Math.abs(pixels[i+1]-rgb[1])<8&&Math.abs(pixels[i+2]-rgb[2])<8&&++count>=10)return true
       }
       return false
     })
 const shot=async n=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+n+'.png',fullPage:true})}
 await p.addInitScript(()=>{
   const Native=window.WebSocket
   window.WebSocket=class extends Native{
     set onmessage(handler){
       super.onmessage=event=>{
         const next=JSON.parse(event.data),m=next.match
         if(m)for(const player of m.players)player.trim=m.game==='LUDO'?'trimAmber':'trimIce'
         handler({data:JSON.stringify(next)})
       }
     }
   }
 })
 await p.goto(base)
 await p.locator('.tile').first().waitFor()
 await shot('hub')
 assert.equal(await p.locator('.tile').count(),22)
 const modes=await (await p.request.get(base+'../api/v1/web/modes')).json()
 const boards=modes.filter(x=>['LUDO','BACKGAMMON'].includes(x.game))
 assert.equal(boards.length,16)
 const tested=new Set()
 for(const x of [...boards,...modes.filter(x=>x.preferred&&!boards.includes(x))]){
   const {game,variant,size}=x
   if(process.env.ONLY&&!process.env.ONLY.includes(game))continue
   await p.waitForTimeout(770)
   await tap('select-'+game);await tap('quick');if(await p.locator('[data-action=guest]').count())await tap('guest');await tap('bots')
   if(variant!=='DEFAULT')await tap('variant-'+variant)
   await tap('size-'+size)
   await tap('startBots')
   await wait(()=>state?.match)
   assert.equal(state.match.variant,variant)
   assert.equal(state.match.players.length,size)
   assert.equal(state.match.game,game)
   assert(!state.match.ranked)
   if(boards.includes(x)){
     await p.locator('.boardInput').waitFor()
     await checkTrim()
     if(!tested.has(game)){
       await shot(game)
       await wait(()=>state.match.turn===state.match.seat)
       await tap('desk:board-roll')
       await wait(()=>state.match.scene.proof)
       await p.waitForTimeout(1150)
       await shot(game+'Dice')
       if(game==='BACKGAMMON'){
         // Repeated ties and blocked rolls can require another throw.
         for(let tries=0;tries<15;tries++){
           await wait(()=>state.match.turn===state.match.seat)
           if(!state.match.scene.moves.some(x=>x.key==='roll'))break
           const before=state.match.seq
           await tap('desk:board-roll')
           await wait(()=>state.match.seq>before)
         }
         await tap('desk:board-list')
         const seq=state.match.seq
         await p.locator('dialog [data-action^="desk:board-"]').first().click()
         await wait(()=>state.match.seq>seq)
       }
       await p.reload()
       await p.locator('.boardInput').waitFor()
       await checkTrim()
     }
   }
   tested.add(game)
   await tap('resign');await tap('confirm');await tap('leave')
   await wait(()=>!state.match)
   console.log(game,variant,size,'passed')
 }
 assert.deepEqual(errors,[])
 }catch(e){if(p)console.log((await p.locator('body').innerText()).slice(0,500));throw e}
 finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})