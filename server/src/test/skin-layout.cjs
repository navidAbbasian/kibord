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
 await p.addInitScript(()=>{
   const W=window.WebSocket
   window.WebSocket=class extends W{
     set onmessage(fn){super.onmessage=e=>{
        const state=JSON.parse(e.data)
        if(state.match)for(const player of state.match.players){player.felt='feltRuby';player.back='backIris';player.trim='trimIce';player.frame='🌿'}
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
   await p.waitForTimeout(100)
   assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'horizontal overflow '+key)
   const felt=p.locator('.desk [data-felt="feltRuby"]').first()
   await felt.waitFor({timeout:15000})
   await p.locator('.desk [data-trim="trimIce"]').first().waitFor()
   const paint=await felt.evaluate(x=>getComputedStyle(x,'::before').backgroundImage)
   await shot(key)
   // Sample actual painted pixels, including overlapping layers. The felt should
   // remain visible across the desk even during the deal.
   const png=await p.locator('.desk').first().screenshot({animations:'disabled',timeout:8000})
   const ratio=await p.evaluate(async data=>{
     const image=await createImageBitmap(new Blob([Uint8Array.from(atob(data),c=>c.charCodeAt(0))],{type:'image/png'}))
     const canvas=document.createElement('canvas')
     canvas.width=100;canvas.height=160
     const ctx=canvas.getContext('2d')
     ctx.drawImage(image,0,0,100,160)
     const pixels=ctx.getImageData(0,0,100,160).data
     let ruby=0
     for(let i=0;i<pixels.length;i+=4){
       const [r,g,b]=pixels.subarray(i,i+3)
       if(r>60&&r>g*1.6&&b>g*1.12&&r>b*1.15)ruby++
     }
     return ruby/16000
   },png.toString('base64'))
   assert.ok(ratio>.015,key+' felt visibility '+ratio)
   assert.ok(paint.includes('166, 54, 89'),key+paint)
   assert.ok(await p.locator('.desk [data-back="backIris"]').count()>0)
   // Exercise every stylesheet variant against the actual game markup, including
   // the personal stock in Jarime and the shared stock in trick-taking games.
   const testedStyles=await felt.evaluate(el=>{
     const back=el.querySelector('[data-back] .back,.back')
     if(!back)return []
     const owner=back.closest('[data-back]')
     if(!owner)return []
     const old=[el.dataset.felt,owner.dataset.back]
     try{
       return ['Ruby','Iris','Spring','Yalda'].map(key=>{
         el.dataset.felt='felt'+key
         owner.dataset.back='back'+key
         return [getComputedStyle(el,'::before').backgroundImage,getComputedStyle(back).background]
       })
     }finally{
       el.dataset.felt=old[0]
       owner.dataset.back=old[1]
     }
   })
   assert.equal(new Set(testedStyles.map(x=>x[0])).size,4,key+' felt palette')
   assert.equal(new Set(testedStyles.map(x=>x[1])).size,4,key+' card back palette')
   await tap('resign');await tap('confirm');await tap('leave')
   await wait(()=>!state.match)
   console.log(key,'passed')
 }
 assert.deepEqual(errors,[])
 }catch(e){if(p)console.log((await p.locator('body').innerText()).slice(0,500));throw e}
 finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})