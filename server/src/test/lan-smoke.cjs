const {chromium,webkit}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 const bridge=process.argv.includes('--bridge')
 const mixed=process.argv.includes('--mixed')?await webkit.launch():null
 const manual=process.argv.includes('--manual')
 const errors=[]
 const pages=[]
 const tap=(p,k)=>p.locator('[data-action="'+k+'"]').last().click()
 const btn=(p,k)=>tap(p,'lan-'+k)
 const wait=(p,k)=>p.locator('[data-action="lan-'+k+'"]').waitFor({timeout:22000})
 try{
  for(const name of ['مینا','ندا','رضا']){
   const p=await (mixed&&pages.length===2?mixed:b).newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true})
   // Exercise the fallback deterministically, even when WebKit permits host candidates.
   if(bridge&&pages.length)await p.addInitScript(()=>Object.defineProperty(window,'RTCPeerConnection',{value:undefined}))
   pages.push(p)
   p.setDefaultTimeout(7500)
   p.on('pageerror',e=>{errors.push(e.message);console.error(e.message)})
   p.on('response',r=>{if(r.status()>=400)console.log(r.status(),r.url())})
   await p.goto('http://127.0.0.1:18462/play/')
   await p.waitForFunction(()=>navigator.serviceWorker?.controller,null,{timeout:30000})
   if(manual){
    await p.context().setOffline(true)
    await p.reload()
    // Keep local interfaces enabled while preventing any new HTTP traffic.
    await p.context().setOffline(false)
    await p.context().route('**/*',r=>r.abort())
   }
   await tap(p,'tab-offline')
   await tap(p,'select-INFILTRATOR')
   await tap(p,'lan')
   if(process.env.SHOTS&&pages.length===1)await p.screenshot({animations:'disabled',path:process.env.SHOTS+'lan-party.png'})
   if(manual)await btn(p,'manual')
   await p.fill('#lan-name',name)
  }
  const [host,...guests]=pages
  await btn(host,manual?'offline':'host')
  for(const p of guests){
   if(manual){
    await btn(p,'request')
    const offer=await p.inputValue('#lan-out')
    await btn(host,'invite')
    await host.fill('#lan-data',offer)
    await btn(host,'answer')
    const answer=await host.inputValue('#lan-out')
    await btn(host,'back')
    await p.fill('#lan-data',answer)
    await btn(p,'accept')
   }else{
    await p.fill('#lan-code',await host.innerText('.lanCode'))
    await btn(p,'join')
    if(bridge||mixed){
      await p.locator('.lanPlayers,[data-action=lan-bridge]').first().waitFor({timeout:24000})
      if(await p.locator('[data-action=lan-bridge]').count())await btn(p,'bridge')
    }
   }
   await p.locator('.lanPlayers').waitFor({timeout:20000})
  }
  await wait(host,'start')
  if(mixed||bridge){
   const links=await host.locator('.lanPlayers small').allTextContents()
   if(bridge)assert.equal(links.filter(x=>x==='اینترنتی').length,2)
   if(mixed)assert.ok(links.includes('محلی'))
   console.log('links',links)
  }
  console.log('connected',manual?'manual':mixed?'mixed':bridge?'bridge':'direct')
  if(!manual&&!bridge&&!mixed)for(const p of pages)await p.context().setOffline(true)
  await btn(host,'start')
  const words=[]
  for(const p of pages){
   await wait(p,'reveal')
   await btn(p,'reveal')
   words.push(await p.innerText('.lanWord'))
   await btn(p,'seen')
  }
  assert.equal(new Set(words).size,2)
  await btn(host,'vote')
  for(const [i,p] of pages.entries()){
   assert.equal(await p.locator('[data-action="lan-pick-'+i+'"]').count(),0)
   await btn(p,'pick-'+(i===0?1:0))
  }
  await wait(host,'next')
  for(const p of pages)await p.locator('.lanRoom h3').first().waitFor()
  await btn(host,'next')
  for(const p of pages)await wait(p,'reveal')
  host.once('dialog',d=>d.accept())
  await btn(host,'exit')
  await host.locator('dialog[open]').waitFor({state:'hidden'})
  assert.deepEqual(errors,[])
  console.log('round and next passed')
 }catch(e){
  for(const p of pages)console.error((await p.locator('dialog').innerText()).slice(0,240))
  throw e
 }finally{await b.close();await mixed?.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
