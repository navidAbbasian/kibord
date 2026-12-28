// Run from the repository root after :server:processResources.
const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
const fs=require('node:fs')
;(async()=>{
 assert.match(fs.readFileSync('server/build/resources/main/web/sw.js','utf8'),/const version='kibord-shell-[a-f0-9]{20}'/)
 const png='app/src/main/res/drawable-nodpi/card_faces.png'
 assert.deepEqual(fs.readFileSync(png),fs.readFileSync('server/build/resources/main/web/card_faces.png'))
 for(const engine of [webkit,chromium]){
  const browser=await engine.launch()
  try{
   const p=await browser.newPage({viewport:{width:420,height:720}})
   await p.route('**/*',route=>{
    const f=new URL(route.request().url()).pathname.split('/').pop()
    if(!f)return route.fulfill({contentType:'text/html',body:'<link rel="stylesheet" href="app.css"><link rel="stylesheet" href="parity.css"><main></main>'})
    return route.fulfill({path:f==='card_faces.png'?png:'server/src/main/resources/web/'+f})
   })
   await p.goto('https://test.invalid/play/')
   const result=await p.evaluate(async()=>{
    const {card}=await import('./cards.js')
    const cards=[]
    for(const suit of ['SPADES','HEARTS','DIAMONDS','CLUBS']){
     for(const rank of 'ACE TWO THREE FOUR FIVE SIX SEVEN EIGHT NINE TEN JACK QUEEN KING'.split(' '))cards.push({suit,rank})
    }
    if(!card({kind:'NUMBER',number:7,color:'BLUE'}).includes('paint BLUE'))throw Error('UNO face changed')
    const root=document.querySelector('main')
    root.style='background:#3d3b44;display:grid;grid-template-columns:repeat(4,64px);gap:5px;width:fit-content;padding:20px;--w:64px;direction:ltr'
    root.innerHTML=cards.map(card).join('')
    const image=new Image();image.src='card_faces.png';await image.decode()
    if(image.width!==1560||image.height!==672)throw Error('wrong dimensions')
    const count=Array.from(root.children).filter((el,i)=>{
     const style=getComputedStyle(el)
     const [x,y]=style.backgroundPosition.split(' ').map(parseFloat)
     return style.backgroundImage.includes('card_faces.png')&&Math.round(x*.12)===i%13&&Math.round(y*.03)===Math.floor(i/13)
    }).length
    root.innerHTML=[15,22,19,13,44,40,27,0,9,10,37,35,40,36,26,38].map(i=>card(cards[i])).join('')
    const specials=[]
    for(const color of ['RED','YELLOW','GREEN','BLUE']){
     for(const kind of ['SKIP','REVERSE','DRAW_TWO','SHIFT','BATTERY','ASSIST'])specials.push({kind,color})
    }
    specials.push({kind:'WILD'},{kind:'WILD_DRAW_FOUR'})
    const preview=root.innerHTML
    root.innerHTML=specials.map(card).join('')
    image.src='action_faces.png';await image.decode()
    if(image.width!==720||image.height!==850)throw Error('wrong action sheet dimensions')
    Array.from(root.children).forEach((el,i)=>{
     const style=getComputedStyle(el)
     const [x,y]=style.backgroundPosition.split(' ').map(parseFloat)
     if(!style.backgroundImage.includes('action_faces.png')||x!==i%6*20||y!==Math.floor(i/6)*25)
      throw Error('wrong special '+i)
    })
    root.innerHTML=preview+[2,25,18,7,24,21,10,17].map(i=>card(specials[i])).join('')
    return count
   })
   assert.equal(result,52)
   if(process.env.SHOTS)await p.locator('main').screenshot({path:process.env.SHOTS+engine.name()+'.png'})
   console.log(engine.name(),result)
  }finally{await browser.close()}
 }
})().catch(err=>{console.error(err);process.exitCode=1})
