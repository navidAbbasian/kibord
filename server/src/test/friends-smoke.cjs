// Run against the disposable play server only.
const {chromium}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await chromium.launch()
 try{
  const open=async suffix=>{
    const p=await b.newPage({viewport:process.env.PARITY_VIEW?{width:412,height:840}:{width:375,height:760},hasTouch:true,isMobile:true})
    p.setDefaultTimeout(7500)
    p.tapKey=k=>p.locator('[data-action="'+k+'"]').last().click()
    await p.goto('http://127.0.0.1:18462/play/')
    await p.tapKey('account');await p.tapKey('manageAccount');await p.tapKey('register')
    p.user='social'+Date.now()+suffix
    await p.fill('[name=username]',p.user);await p.fill('[name=displayName]','آزمون '+suffix)
    await p.fill('[name=password]','testing-123');await p.click('form button:not(.showPassword)')
    await p.locator('.presence.live').waitFor()
    return p
  }
  const a=await open('a'),c=await open('b')
  // Only seed the isolated CI database, never accept a remote host.
  if(process.env.KIBORD_LOCAL_ARENA==='true' && process.env.DB_URL){
    const db=new URL(process.env.DB_URL.slice(5))
    assert.equal(db.hostname,'127.0.0.1')
    assert.match(a.user,/^social[0-9]+a$/)
    require('node:child_process').execFileSync('psql',['-X','-v','ON_ERROR_STOP=1','-h',db.hostname,'-p',db.port,
      '-U',process.env.DB_USER,'-d',db.pathname.slice(1),'-c',
      `insert into coin_ledger select id,'test','wardrobe',3000,current_date from users where username='${a.user}'`],
      {env:{...process.env,PGPASSWORD:process.env.DB_PASSWORD}})
    await a.tapKey('account');await a.tapKey('manageAccount');await a.tapKey('logout')
    await a.locator('.presence.live').waitFor({state:'hidden'})
    await a.tapKey('account');await a.tapKey('manageAccount');await a.tapKey('login')
    await a.fill('[name=username]',a.user);await a.fill('[name=password]','testing-123');await a.click('form button:not(.showPassword)')
    await a.locator('.presence.live').waitFor()
    await a.tapKey('account');await a.tapKey('kb:shop')
    for(const badge of ['🌿','🎯']){
      a.once('dialog',d=>d.accept())
      await a.tapKey('kb:BUY:'+badge)
      await a.locator('[data-action="kb:WEAR:"]').filter({hasText:'برداشتن نشان'}).waitFor()
      await a.locator('.badgeLine').filter({hasText:badge}).getByText('برداشتن نشان').waitFor()
    }
    for(const item of ['🦊','⚡','👑','rareNova','clapFire','decoStar','winxGold','trimAmber','trimIce','feltRuby','backRuby','feltIris','backIris','feltSpring','backSpring','feltYalda','backYalda']){
      a.once('dialog',d=>d.accept())
      await a.tapKey('kb:BUY:'+item)
      await a.locator('[data-action="kb:BUY:'+item+'"]').waitFor({state:'detached'})
      const row=a.locator('.badgeLine').filter({has:a.locator('.swatch.'+(item.match(/^[a-z]/)?item:'none'))})
      if(/^(felt|back|trim)/.test(item)){
        await row.getByText('برداشتن',{exact:true}).waitFor()
        const paint=await row.locator('.swatch').evaluate(el=>getComputedStyle(el).background)
        assert.match(paint,/gradient|rgb\(/)
      }
    }
    await a.tapKey('kb:WEAR:🎯')
    await a.locator('.badgeLine').filter({hasText:'🎯'}).getByText('برداشتن نشان').waitFor()
    await a.tapKey('close')
    await a.reload({waitUntil:'domcontentloaded'})
    await a.locator('.presence.live').waitFor()
    await a.tapKey('account')
    await a.locator('dialog').getByText(/🎯آزمون/).first().waitFor()
    await a.tapKey('kb:ranks');await a.tapKey('kb:rank:overall')
    await a.locator('.myRank').filter({hasText:'🎯آزمون'}).waitFor()
    await a.tapKey('back')
    console.log('badge switch, reconnect and unranked profile passed')
  }
  await a.tapKey('select-who_am_i');await a.tapKey('lan');await a.tapKey('who');await a.tapKey('who-create')
  await a.locator('[data-action=who-share]').waitFor()
  const pin=(await a.locator('dialog h2').innerText()).match(/[A-Z]{6}/)[0]
  await c.goto('http://127.0.0.1:18462/play/?who='+pin)
  await c.tapKey('who-join');await a.tapKey('who-start')
  await a.locator('#who-word').waitFor()
  assert.ok(await a.locator('[data-action=who-word]').isDisabled())
  if(process.env.SHOTS)await a.screenshot({path:process.env.SHOTS+'whoStart.png'})
  await a.tapKey('who-suggest')
  await a.waitForFunction(()=>document.querySelector('#who-word')?.value.length>0)
  if(process.env.SHOTS)await a.screenshot({path:process.env.SHOTS+'whoWrite.png'})
  await a.fill('#who-word','پنجره');await a.tapKey('who-word')
  await c.fill('#who-word','باران');await c.tapKey('who-word')
  await a.getByText(/پنجره/).first().waitFor()
  assert(!(await a.locator('dialog').innerText()).includes('باران'))
  await a.tapKey('who-solved');await c.tapKey('who-pass')
  await a.locator('[data-action=who-start]').waitFor()
  await a.tapKey('close');await c.tapKey('close')
  console.log('identity room invitation and privacy passed')
  await a.tapKey('kb:people');await a.fill('[name=target]',c.user);await a.click('form button')
  await a.tapKey('kb:FRIEND:'+c.user)
  await c.tapKey('kb:people');await c.tapKey('kb:ACCEPT:'+a.user)
  await c.locator('[data-action^="kb:BLOCK:"]').waitFor()
  if(process.env.KIBORD_LOCAL_ARENA==='true' && process.env.DB_URL)
    await c.locator('.contact').filter({hasText:'🎯آزمون'}).first().waitFor()
  await a.tapKey('kb:groupFriend:'+c.user)
  await a.locator('[data-action^="kb:ungroup:"]').waitFor()
  await a.tapKey('close');await c.tapKey('close')
  await a.tapKey('select-DOOZ');await a.tapKey('host');await a.tapKey('create')
  const code=await a.locator('output').innerText()
  await a.tapKey('kb:people');await a.tapKey('kb:inviteGroup')
  await c.tapKey('invite'+code);await c.click('form button')
  await Promise.all([a,c].map(p=>p.locator('.board').waitFor()))
  await a.tapKey('doozChat');await a.tapKey('table-pause')
  await c.tapKey('table-yes')
  await a.tapKey('table-resume')
  await c.locator('[data-action=table-resume]').waitFor({state:'hidden'})
  await a.tapKey('doozChat');await a.tapKey('say1')
  await c.getByText(/آفرین/).first().waitFor()
  await c.tapKey('resign');await c.tapKey('confirm')
  await a.tapKey('leave');await c.tapKey('leave')
  await a.tapKey('select-DOOZ');await a.tapKey('host')
  a.once('dialog',d=>d.accept());await a.tapKey('listed')
  const publicCode=await a.locator('output').innerText()
  await c.tapKey('kb:tables')
  await c.tapKey('invite'+publicCode);await c.click('form button')
  await Promise.all([a,c].map(p=>p.locator('.board').waitFor()))
  const check=await a.evaluate(async()=>{
    const r=await fetch('/api/v1/me/avatar/default',{method:'POST'})
    return r.status
  })
  assert.equal(check,401)
  console.log('friends, invite, chat, session guard passed')
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
