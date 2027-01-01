const {chromium,webkit}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 try{
  for(const [style,mode] of [['clay','light'],['comic','dark'],['retro','light'],['classic','dark']]){
   const p=await b.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true})
   const errors=[]
   p.on('pageerror',e=>errors.push(e.message))
   p.setDefaultTimeout(10000)
   const tap=k=>p.locator('[data-action="'+k+'"]').last().click()
   const shot=async n=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+style+'-'+n+'.png'})}
   await p.goto('http://127.0.0.1:18462/play/')
   await p.waitForFunction(()=>navigator.serviceWorker?.controller,null,{timeout:30000})
   await tap('account')
   await tap('preferences')
   await p.locator('[data-option=style][value='+style+']').click()
   await p.locator('[data-option=mode][value='+mode+']').click()
   assert.equal(await p.locator('html').getAttribute('data-style'),style)
   await p.context().setOffline(true)
   await p.reload()
   await tap('tab-offline')
   const images=p.locator('.tile img')
   assert.equal(await images.count(),22)
   await images.evaluateAll(nodes=>Promise.all(nodes.map(img=>img.decode())))
   assert.ok(await images.evaluateAll((nodes,key)=>nodes.every(img=>img.src.includes('banner_'+key+'_')),style))
   await p.waitForTimeout(500)
   await shot('hub')
   const cells=await p.evaluate(async()=>{
    const {card}=await import('./cards.js')
    const samples=[]
    for(const suit of ['SPADES','HEARTS','DIAMONDS','CLUBS']){
     for(const rank of 'ACE TWO THREE FOUR FIVE SIX SEVEN EIGHT NINE TEN JACK QUEEN KING'.split(' '))samples.push({suit,rank})
    }
    for(const color of ['RED','YELLOW','GREEN','BLUE']){
     for(let number=0;number<10;number++)samples.push({color,kind:'NUMBER',number})
     for(const kind of ['SKIP','REVERSE','DRAW_TWO','SHIFT','BATTERY','ASSIST'])samples.push({color,kind})
    }
    samples.push({kind:'WILD'},{kind:'WILD_DRAW_FOUR'})
    const host=document.createElement('div')
    host.innerHTML=samples.map(c=>card(c)).join('')
    document.body.append(host)
    const result=[...host.children].map(node=>{
     const css=getComputedStyle(node)
     return [css.backgroundImage,css.backgroundPosition]
    })
    host.remove()
    return result
   })
   assert.equal(cells.length,118)
   assert.ok(cells.every(([url])=>url.includes('theme_'+style+'.webp')))
   assert.equal(new Set(cells.map(([,pos])=>pos)).size,118)
   for(const game of ['UNO','HAFT']){
    await tap('select-'+game)
    await tap('practice')
    await tap('startPractice')
    const face=p.locator('.desk .illustratedFace').first()
    await face.waitFor()
    await p.waitForTimeout(1900)
    const src=await face.evaluate(e=>getComputedStyle(e).backgroundImage)
    assert.ok(src.includes('theme_'+style+'.webp'),src)
    await p.evaluate(async url=>{
     const image=new Image()
     image.src=url
     await image.decode()
     if(image.width!==1560||image.height!==1680)throw Error('Incorrect atlas dimensions')
    },'theme_'+style+'.webp')
    await shot(game)
    await p.reload()
    await tap('tab-offline')
   }
   assert.deepEqual(errors,[])
   console.log(style,'OK')
   await p.close()
  }
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
