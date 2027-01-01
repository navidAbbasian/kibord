const {chromium,webkit}=require('playwright')
const assert=require('node:assert/strict')
const base='http://127.0.0.1:18462/play/'
;(async()=>{
 const b=await (process.argv.includes('--webkit')?webkit:chromium).launch()
 const errors=[]
 try{
  const p=await b.newPage({viewport:{width:412,height:840},isMobile:true,hasTouch:true,serviceWorkers:'block'})
  p.on('pageerror',e=>errors.push(String(e)))
  // Only the intercepted test response exposes closures. Exercise the production renderers.
  await p.route('**/play/app.js',async route=>{
   const response=await route.fetch()
   await route.fulfill({response,body:await response.text()+'\nwindow.showMatch=m=>{local=m;draw()}\n'})
  })
  await p.route('**/play/sofa.js',async route=>{
   const response=await route.fetch()
   await route.fulfill({response,body:(await response.text()).replace('return {get seed()',`return {finishTest(){
    names=['آبی','نارنجی'];scores=[10,20];end([1],id==='MAFIA'?'مافیا شهر رو گرفت!':'',{roles:['شهروند 🧑','مافیا 😈'],alive:[1],correct:[3,5],rounds:[[4,4],[6,6],[0,10]]})
   },get seed()`)})
  })
  await p.goto(base)
  await p.locator('.tile').first().waitFor({timeout:15000})
  const shot=async n=>{
   await p.waitForTimeout(460)
   assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),n+' overflow')
   if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+n+'.png'})
  }
  if(process.env.SHOTS)await p.waitForTimeout(4600)
  for(const game of ['DOOZ','UNO','SHELEM','KHAJ','HOKM','HAFT','JARIME','BACKGAMMON','LUDO']){
   if(process.env.SHOTS)await p.emulateMedia({colorScheme:game==='DOOZ'?'light':'dark'})
   const count=await p.evaluate(async game=>{
    const {configureLocal,LocalMatch}=await import('/play/offline.js')
    const modes=await (await fetch('/api/v1/web/modes')).json()
    const mode=modes.find(x=>x.game===game&&(game!=='HOKM'||x.size===4))
    const players=Array.from({length:mode.size},(_,i)=>({name:'بازیکن '+(i+1),avatar:'fox'}))
    configureLocal(17,'MEDIUM','')
    const core=new LocalMatch(game,mode.variant,mode.defaultGoal,players.map(p=>p.name).join('|'))
    let seq=0
    const tally={wins:[0,0],draws:0}
    const frame=()=>({game,players,seq,scene:JSON.parse(core.view(0,0)),id:'test-'+game,seat:0,turn:core.turn,goal:mode.defaultGoal,variant:mode.variant,chat:[],offline:true,tally,clocks:[]})
    const play=()=>{
     if(core.pending)core.act(0,'@settle','',false)
     else core.act(core.turn,'@bot','',true)
     seq++
    }
    while(seq<3&&core.winners()==null)play()
    window.showMatch(frame())
    window.finishBoard=()=>{
     while(core.winners()==null&&seq<4000)play()
     if(core.winners()==null)throw Error('unfinished '+game)
     const winners=core.winners().split(',').filter(Boolean).map(Number)
     if(game==='DOOZ')tally.wins[winners[0]]=mode.defaultGoal
     window.showMatch({...frame(),result:{winners,reason:'پایان بازی',requested:[],replay:true}})
    }
    return players.length
   },game)
   await shot('mid'+game)
   await p.evaluate(()=>window.finishBoard())
   await shot('end'+game)
   assert.equal(await p.locator('.localFinish [data-action=again]').count(),1,game)
   assert.equal(await p.locator('.localFinish [data-action=leave]').count(),1,game)
   if(game==='KHAJ'){
    assert.equal(await p.locator('.khajEnd tbody tr').count(),7)
    assert.equal(await p.locator('.handReport').count(),0)
   }
   if(game==='BACKGAMMON')assert.match(await p.locator('.podium p').innerText(),/نتیجه/)
   if(['HAFT','JARIME'].includes(game))assert.equal(await p.locator('.traditionalEnd header button').count(),1)
   if(['UNO','SHELEM','LUDO','HOKM'].includes(game))assert.equal(await p.locator('.finalRanks>div:not(.matchStats)').count(),['SHELEM','HOKM'].includes(game)?2:count,game)
   console.log(game,'engine result passed')
  }
  await p.reload()
  if(process.env.SHOTS)await p.waitForTimeout(4600)
  await p.locator('.tile').first().waitFor()
  for(const game of ['dor','kalamz','esm_famil_sorati','forehead','sedasazi','gandegoo','taboo','who_am_i','MAFIA','NAMES','INFILTRATOR']){
   if(process.env.SHOTS)await p.emulateMedia({colorScheme:['MAFIA','NAMES','INFILTRATOR'].includes(game)?'dark':'light'})
   await p.evaluate(async game=>{
    const {gather}=await import('/play/sofa.js')
    window.sessionTest?.stop()
    document.body.classList.remove('home')
    const main=document.querySelector('main')
    main.className='sofa'
    window.sessionTest=await gather({main,config:{game,title:game},esc:String,fa:String,notify:()=>{},exit:()=>{}})
    window.sessionTest.finishTest()
   },game)
   await shot('end'+game)
   if(game==='MAFIA'){
    assert.equal(await p.locator('.roleRecap>div').count(),2)
    assert.match(await p.locator('.roleRecap').innerText(),/مافیا/)
   }else if(['dor','esm_famil_sorati'].includes(game)){
    assert.match(await p.locator('.clockResult').innerText(),/0:20/)
    assert.equal(await p.locator('.standings').count(),0)
   }else{
    assert.equal(await p.locator('.standings>div').count(),2)
    assert.match(await p.locator('.standings>.champion').innerText(),/نارنجی/)
    if(game==='kalamz')assert.match(await p.locator('.standings>.champion small').innerText(),/راند 3/)
   }
  }
  assert.deepEqual(errors,[])
  console.log('11 local party result fixtures passed')
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
