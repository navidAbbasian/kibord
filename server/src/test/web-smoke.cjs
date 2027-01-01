// Run only with an isolated local database and KIBORD_LOCAL_ARENA=true.
const {chromium,webkit}=require('playwright')
const assert=require('node:assert')
const base='http://127.0.0.1:18462/play/'
;(async()=>{
 const b=await (process.argv.includes('--webkit') ? webkit : chromium).launch()
 try{
 async function page(url){
 const p=await b.newPage({viewport:{width:375,height:740},hasTouch:true,isMobile:true})
 p.setDefaultTimeout(5800)
 p.on('console',m=>{if(m.type()==='error')console.log(m.text().slice(0,200))})
 p.on('pageerror',m=>console.log(m.message))
 await p.goto(url)
 p.tapKey=k=>p.locator('[data-action="'+k+'"]').click()
 return p}
 const a=await page(base)

 await a.tapKey('select-DOOZ');await a.tapKey('host');await a.tapKey('guest');await a.tapKey('create')
 const code=await a.locator('output').innerText()
 console.log('room',code)
 const c=await page(base+'?room='+code)
 await c.tapKey('accept');await c.tapKey('guest');await c.locator('form button').click()
 for(const i of [0,3,1,4,2]){
 await Promise.all([a,c].map(p=>p.locator('.board').waitFor()))
 const player=await Promise.any([a,c].map(async p=>{await p.locator('[data-action="cell'+i+'"]:enabled').waitFor();return p}))
 await player.tapKey('cell'+i)
 await Promise.all([a,c].map(p=>p.locator('[data-action="cell'+i+'"] i').waitFor()))
 if(i===3){
   await c.context().setOffline(true)
   await c.waitForTimeout(15000)
   await c.context().setOffline(false)
   await c.reload()
   await c.locator('.board i.x').waitFor()
   await c.locator('.board i.o').waitFor()
  }
 }
 await a.locator('[data-action=leave]').waitFor()

 assert.deepEqual(new Set([await a.locator('.turn').innerText(), await c.locator('.turn').innerText()]),new Set(['بردی!','حریفت برد']))
 for(const p of [a,c]){await p.tapKey('leave');await p.tapKey('select-DOOZ');await p.tapKey('quick');await p.tapKey('queue')}
 await c.locator('.board').waitFor()
 await c.tapKey('resign');await c.tapKey('confirm')
 for(const p of [a,c])await p.tapKey('leave')
 await a.tapKey('account');await a.tapKey('kb:ranks');await a.tapKey('kb:rank:overall');await a.tapKey('back')
 await a.tapKey('account');await a.tapKey('manageAccount');await a.tapKey('register')
 const username='user'+Date.now()
 await a.fill('[name=username]',username);await a.fill('[name=password]','test-only');await a.fill('[name=displayName]','نوید');await a.locator('form button:not(.showPassword)').click()
 await a.getByText('نوید',{exact:true}).waitFor()
 await a.tapKey('account');await a.tapKey('manageAccount');await a.tapKey('logout');await a.getByText('ورود و ثبت‌نام').waitFor()
 await a.tapKey('account');await a.tapKey('manageAccount');await a.tapKey('login');await a.fill('[name=username]',username);await a.fill('[name=password]','test-only');await a.locator('form button:not(.showPassword)').click()
 await a.getByText('نوید',{exact:true}).waitFor()
 await a.reload();await a.locator('.live').waitFor()
 await a.evaluate(()=>navigator.serviceWorker.ready.then(()=>true))
 await a.context().setOffline(true);await a.reload();await a.locator('[data-action=select-DOOZ]').first().waitFor()
 assert.equal(await a.locator('[data-action=local]').count(),0)
 await a.locator('[data-action=select-DOOZ]').first().click()
 await a.tapKey('phone');await a.tapKey('startPhone');await a.tapKey('cell0');await a.locator('.board i.x').waitFor()
 console.log('queue, resignation, ranks, accounts, offline passed')
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})