// Exercises the real local table with the network disconnected.
const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 const p=await b.newPage({viewport:{width:375,height:760},hasTouch:true,isMobile:true})
 const tap=k=>p.locator('[data-action="'+k+'"]').last().click()
 const errors=[]
 p.on('pageerror',e=>errors.push(e.message))
 try{
 await p.goto('http://127.0.0.1:18462/play/')
 await p.waitForFunction(()=>navigator.serviceWorker.controller,null,{timeout:90000})
 await p.context().setOffline(true)
 for(let n=2;n<=10;n++){
  await tap('select-JARIME');await tap('phone')
  for(let size=4;size!==n;){
   size+=Math.sign(n-size)
   await tap('size-'+size)
  }
  await tap('goal'+(n===4?1:n===6?2:n===10?3:4));await tap('startPhone')
  await p.locator('.fine').waitFor()
  for(const [width,height] of [[320,568],[375,760],[430,932]]){
   await p.setViewportSize({width,height})
   await p.waitForTimeout(140)
   const result=await p.locator('.fine').evaluate(el=>{
    const f=el.getBoundingClientRect(),c=getComputedStyle(el,'::before')
    const rx=parseFloat(c.width)/2,ry=parseFloat(c.height)/2
    const cx=f.left+f.width/2,cy=f.top+f.height/2
    const stacks=[...el.querySelectorAll('.stack')].map(e=>e.getBoundingClientRect())
    const dist=(x,y)=>Math.hypot((x-cx)/rx,(y-cy)/ry)
    const clamp=(v,l,r)=>Math.max(l,Math.min(v,r))
    return {n:stacks.length,min:Math.min(...stacks.map(r=>dist(clamp(cx,r.left,r.right),clamp(cy,r.top,r.bottom)))),
      max:Math.max(...Array.from(el.querySelectorAll('.lanes .slot'),e=>{
        const r=e.getBoundingClientRect()
        return Math.max(...[r.left,r.right].flatMap(x=>[r.top,r.bottom].map(y=>dist(x,y))))
      })),collision:stacks.some((r,i)=>r.left<3||r.right>innerWidth-3||stacks.slice(i+1).some(q=>r.bottom>q.top&&q.bottom>r.top&&r.left<q.right&&q.left<r.right)),
      edge:Math.min(...stacks.map(r=>Math.min(r.left,innerWidth-r.right)))}
   })
   assert.equal(result.n,n)
   if(process.env.SHOTS&&width===375)await p.screenshot({path:process.env.SHOTS+'penalty'+n+'.png'})
   assert.ok(result.min>=1&&result.max<=.86&&!result.collision,JSON.stringify({width,...result}))
  }
  await tap('resign');await tap('confirm')
  console.log(n,'seats passed')
 }
 assert.deepEqual(errors,[])
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
