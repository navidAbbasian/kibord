// Run against the disposable play server only.
const {chromium}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await chromium.launch()
 try{
  const open=async suffix=>{
    const p=await b.newPage({viewport:{width:375,height:760},hasTouch:true,isMobile:true})
    p.setDefaultTimeout(7500)
    p.tapKey=k=>p.locator('[data-action="'+k+'"]').last().click()
    await p.goto('http://127.0.0.1:18462/play/')
    await p.tapKey('account');await p.tapKey('register')
    p.user='social'+Date.now()+suffix
    await p.fill('[name=username]',p.user);await p.fill('[name=displayName]','آزمون '+suffix)
    await p.fill('[name=password]','testing-123');await p.click('form button')
    await p.locator('.presence.live').waitFor()
    return p
  }
  const a=await open('a'),c=await open('b')
  await a.tapKey('kb:people');await a.fill('[name=target]',c.user);await a.click('form button')
  await a.tapKey('kb:FRIEND:'+c.user)
  await c.tapKey('kb:people');await c.tapKey('kb:ACCEPT:'+a.user)
  await c.locator('[data-action^="kb:BLOCK:"]').waitFor()
  await a.tapKey('close');await c.tapKey('close')
  await a.tapKey('select-DOOZ');await a.tapKey('host');await a.tapKey('create')
  const code=await a.locator('output').innerText()
  await a.tapKey('kb:people');await a.tapKey('kb:INVITE:'+c.user)
  await c.tapKey('invite'+code);await c.click('form button')
  await Promise.all([a,c].map(p=>p.locator('.board').waitFor()))
  await a.tapKey('doozChat');await a.tapKey('say1')
  await c.getByText(/آفرین/).first().waitFor()
  await c.tapKey('resign');await c.tapKey('confirm')
  await a.tapKey('leave');await c.tapKey('leave')
  const check=await a.evaluate(async()=>{
    const r=await fetch('/api/v1/me/avatar/default',{method:'POST'})
    return r.status
  })
  assert.equal(check,401)
  console.log('friends, invite, chat, session guard passed')
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
