const {webkit,chromium}=require('playwright')
const assert=require('node:assert/strict')
const base='http://127.0.0.1:18462/play/'
;(async()=>{
 const browsers=await Promise.all([chromium.launch(),webkit.launch()])
 const clients=[],errors=[]
 const wait=async test=>{
   for(let i=0;i<150;i++){if(test())return;await new Promise(r=>setTimeout(r,100))}
   throw Error('timeout '+test)
 }
 try{
   for(let i=0;i<5;i++){
     const p=await browsers[i%2].newPage({viewport:process.env.PARITY_VIEW?{width:412,height:840}:{width:375,height:760},isMobile:true,hasTouch:true})
     p.setDefaultTimeout(7500)
     p.tapKey=k=>p.locator('[data-action="'+k+'"]').last().click()
     p.on('websocket',w=>w.on('framereceived',({payload})=>{p.state=JSON.parse(payload)}))
     p.on('pageerror',e=>errors.push(e.message))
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
   const shot=async(p,id)=>{if(process.env.SHOTS)await p.screenshot({path:process.env.SHOTS+id+'.png'})}
   const modes=await (await host.request.get(base+'../api/v1/web/modes')).json()
   assert.equal(modes.filter(x=>x.party).length,29)
   const view=p=>p.state.match
   for(const [game,n] of Object.entries({NAMES:2,SPY:3,INFILTRATOR:3,MAFIA:5})){
     const group=clients.slice(0,n)
     for(const p of group){
       if(p!==host&&game!=='INFILTRATOR'){
         await p.tapKey('joinMenu');await p.tapKey('join')
         await p.fill('#code',await host.locator('output').innerText())
         await p.locator('form button').click()
       }else{
         await p.tapKey('select-'+game)
         assert.equal(await p.locator('[data-action=rank]').count(),0)
         const queue=game==='INFILTRATOR'
         await p.tapKey(queue?'quick':'host')
         assert.equal(await p.locator('[data-action=ranked]').count(),0)
         await p.tapKey('size-'+n)
         await p.tapKey(queue?'queue':'create')
       }
       await wait(()=>p.state.queue||view(p))
     }
     await wait(()=>group.every(view))
     assert.equal(new Set(group.map(p=>view(p).id)).size,1)
     const actor=()=>group.find(p=>view(p).turn===view(p).seat)
     const role=p=>view(p).scene.text.split('\n')[0]
     const spy=group.find(p=>role(p).includes('تو جاسوسی'))
     const word=game==='SPY'?role(group.find(p=>p!==spy)).split(' · ')[1]:''
     if(game==='SPY')assert(spy&&word&&!JSON.stringify(view(spy).scene).includes(word))
     if(game==='INFILTRATOR')assert.equal(new Set(group.map(role)).size,2)
     const mafia=group.find(p=>role(p).startsWith('مافیا'))
     const doctor=group.find(p=>role(p)==='پزشک')
     if(game==='MAFIA')assert(mafia&&doctor&&group.some(p=>role(p).startsWith('کارآگاه')))
     await host.locator('.participant').first().waitFor()
     if(game==='MAFIA'||game==='INFILTRATOR'){
       const secret=actor().locator('.secretSeat')
       assert.equal(await secret.locator('strong').isVisible(),false)
       await secret.locator('summary').click()
       assert.ok(await secret.locator('strong').isVisible())
       assert.ok(role(actor()).includes(await secret.locator('strong').innerText()))
       await actor().waitForTimeout(320)
       await shot(actor(),game+'Role')
       await secret.locator('summary').click()
       assert.equal(await secret.locator('strong').isVisible(),false)
     }
     await shot(actor(),game)
     let step=0
     while(!view(host).result){
       assert(++step<30)
       const p=actor(),{scene:s,seq}=view(p)
       for(const q of group)if(p!==q)assert.equal(view(q).scene.moves.length,0)
       const key=s.moves[0].key
       if(s.inputs.length){
         const fields=p.locator('.answers input')
         await fields.first().waitFor()
         assert.equal(await fields.count(),s.inputs.length)
         if(game==='NAMES')assert.equal(await p.locator('.topicInitial').count(),s.inputs.length)
         if(key==='submit'){
           const answer=s.text.match(/«(.)»/)[1]+'اب'
           if(seq===0){
             await fields.first().fill(answer+'|')
             const partner=group.find(q=>q!==p)
             await partner.tapKey('desk:chat')
             await partner.tapKey('desk:say0')
             await wait(()=>view(p).chat.length>0)
             await p.waitForTimeout(1150)
             assert.equal(await fields.first().inputValue(),answer)
             assert(await fields.first().evaluate(input=>input===document.activeElement))
             await shot(p,'fields')
           }else assert(!s.text.includes(answer))
         }else await fields.first().fill(key==='guess'?word:'بزرگ')
         await p.locator('form.answers button').click()
       }else{
         let index=0
         if(game==='NAMES')assert(s.text.includes('داوری')&&!s.text.includes('نفر'))
         else if(game==='MAFIA'&&step<=5){
           if(p===doctor)index=s.moves.findIndex(x=>+x.key===view(p).seat)
           if(p===mafia)index=s.moves.findIndex(x=>+x.key!==view(doctor).seat)
         }else{
           const target=spy||mafia||group.find(a=>group.filter(b=>role(b)===role(a)).length===1)
           if(target!==p)index=s.moves.findIndex(x=>+x.key===view(target).seat)
         }
         assert(index>=0)
         await p.locator('.choices button').nth(index).click()
       }
       await wait(()=>group.every(q=>view(q).seq>seq||view(q).result))
     }
     await wait(()=>group.every(p=>view(p).result))
     if(spy)assert.deepEqual(view(host).result.winners,[view(spy).seat])
     if(mafia)assert(!view(mafia).result.winners.includes(view(mafia).seat))
     if(game==='NAMES')assert(view(host).scene.table[0].includes('10'))
     await host.locator('.recap').waitFor()
     await host.waitForTimeout(470)
     assert.equal(await host.locator('.standing').count(),n)
     assert(await host.locator('.recap').evaluate(box=>{
       const rows=[...box.querySelectorAll('h2,.standing')]
       return rows.every((r,i)=>!i||rows[i-1].getBoundingClientRect().bottom<=r.getBoundingClientRect().top)
     }))
     await shot(host,game+'End')
     for(const p of group)await p.tapKey('leave')
     await wait(()=>group.every(p=>!view(p)))
     console.log(game,step,'actions passed')
   }
   assert.deepEqual(errors,[])
 }catch(e){for(const p of clients)console.log((await p.locator('body').innerText()).slice(0,170));throw e}
 finally{await Promise.all(browsers.map(b=>b.close()))}
})().catch(e=>{console.error(e);process.exitCode=1})
