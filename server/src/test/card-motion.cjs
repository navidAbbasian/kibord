const {chromium,webkit}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 try{
  const p=await b.newPage({viewport:{width:412,height:840},isMobile:true,hasTouch:true})
  const errors=[]
  p.on('pageerror',e=>errors.push(e.message))
  p.setDefaultTimeout(9000)
  const tap=key=>p.locator('[data-action="'+key+'"]').last().click()
  // Sample the real Web Animation before the element can be removed on a busy runner.
  await p.addInitScript(()=>{
   const original=Element.prototype.animate
   window.samples=[]
   Element.prototype.animate=function(frames,options){
    const a=original.call(this,frames,options)
    if(!this.matches('.flying:not(.back)'))return a
    const {delay,duration}=a.effect.getTiming()
    const old=a.currentTime
    const points=[.08,.72,.999].map(t=>{
     a.currentTime=delay+t*duration
     const r=this.getBoundingClientRect()
     return {x:r.x+r.width/2,y:r.y+r.height/2,w:r.width,opacity:Number(getComputedStyle(this).opacity)}
    })
    a.currentTime=old||0
    window.samples.push({duration,points})
    return a
   }
  })
  await p.goto('http://127.0.0.1:18462/play/')
  await tap('select-JARIME');await tap('phone');assert.equal(await p.locator('.seatCounter b').innerText(),'۴ نفر');await tap('goal1');await tap('startPhone')
  await tap('desk:draw')
  await p.waitForFunction(()=>window.samples.length>0)
  const draw=await p.evaluate(()=>window.samples.at(-1))
  assert.equal(draw.duration,750)
  assert.ok(draw.points[1].w>0&&draw.points[1].opacity>.95)
  await p.locator('.flying').first().waitFor({state:'detached'})
  await p.waitForFunction(()=>!document.querySelector('.turnline time')?.textContent.includes('مکث'))
  const slot=p.locator('.lanes .slot').first()
  const dest=await slot.boundingBox()
  await slot.click()
  await p.waitForFunction(()=>window.samples.length>=2)
  const play=await p.evaluate(()=>window.samples.at(-1))
  assert.equal(play.duration,750)
  const [start,mid,end]=play.points
  assert.ok(mid.w>0&&mid.opacity>.95&&Math.hypot(start.x-end.x,start.y-end.y)>40)
  assert.ok(Math.hypot(end.x-dest.x-dest.width/2,end.y-dest.y-dest.height/2)<4,JSON.stringify({end,dest}))
  await p.locator('.flying').first().waitFor({state:'detached'})
  assert.deepEqual(errors,[])
  console.log('Draw, flip, placement, destination and cleanup passed')
 }finally{await b.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
