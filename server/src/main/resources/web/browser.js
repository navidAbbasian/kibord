// Keep browser-only controls out of the peer table bundled in Android.
// MatchRecap.kt orders by outcome, preserving the original seats within each group.
export function resultBanner(m,avatar,esc){
  const r=m.result,absent=r.inactive!=null
  const title=absent?'بازی بدون برنده تموم شد':!r.winners.length?'مساوی شد!':r.winners.includes(m.seat)?'بردی!':'باختی'
  const order=i=>i===r.inactive?-1:r.winners.includes(i)?0:1
  const rows=m.players.map((_,i)=>i).sort((a,b)=>order(a)-order(b)).map(i=>{
    const p=m.players[i]
    const [style,label]=i===r.inactive?['lost','غایب · ۲۰−']:absent?['','بدون تغییر']:
      !r.winners.length?['','مساوی']:r.winners.includes(i)?['partyWinner','برنده']:['lost','بازنده']
    return '<div class="standing '+style+'">'+avatar(p.avatar,['fox','owl','frog','lion','bear'][i%5])+
      '<b>'+esc((p.frame||'')+p.name)+(m.seat===i?' (تو)':'')+'</b><strong>'+label+'</strong></div>'
  }).join('')
  const gold=r.winners.some(i=>m.players[i]?.winx==='winxGold')
  return '<div class="recap" role="status">'+(gold?'<span class="winGold">✨ 🏆 ✨</span>':'')+'<h2>'+title+'</h2>'+rows+'</div>'
}

// The shared desk skips unchanged renders. Do not replay an animation on a clock tick.
export function decorateDesk(root,m,title,{btn,fa,avatar,esc}){
  const desk=root.querySelector('.desk')
  if(!desk||desk.dataset.browserDesk)return
  desk.dataset.browserDesk='1'
  const s=m.scene,bar=desk.querySelector('.bar')
  const score=bar?.querySelector('small')?.innerHTML||''
  function result(r){
    const win=r.winners.includes(m.seat)
    const buttons=(r.inactive==null&&(win||m.shared)?btn('brag','پز بده!'):'')+
      (r.replay&&!r.proposal?r.requested.includes(m.seat)?'<p>منتظر پاسخ بقیه</p>':btn('again',m.offline?'دوباره بازی کنیم!':'بازی دوباره','gold'):'')+
      (m.offline&&!m.nearby?btn('changeSetup','تغییر تنظیمات','plain'):'')+btn('leave',m.offline?'بازگشت به خانه':'بازگشت')
    const details='<p>'+fa(r.reason)+'</p>'+(r.receipt?'<p>'+fa(r.receipt)+'</p>':'')+
      (r.delta!=null?'<p>تغییر رتبه '+fa(r.delta)+'</p>':'')
    if(!m.offline)return '<article class="resultPanel">'+resultBanner(m,avatar,esc)+details+buttons+'</article>'
    if(s.seven||s.fineTable){
      const label=r.winners.length?'برنده • نفر '+fa(r.winners[0]+1):'مساوی'
      const penalties=(s.fineTable?.penalties||[]).map((n,i)=>'<p>نفر '+fa(i+1)+' • '+fa(n)+' جریمه</p>').join('')
      return '<article class="resultPanel localFinish traditionalEnd"><h2>'+label+'</h2><p>'+fa(s.text)+'</p>'+penalties+
        btn('again','دوباره','gold')+btn('changeSetup','تغییر نفرات','plain')+btn('leave','خروج','plain')+'</article>'
    }
    if(s.khaj){
      const title=m.players.length===4?(win?'تیم شما برد!':'تیم حریف برد'):(win?'بردی!':'ربات برد')
      const report=root.querySelector('.handReport')
      return '<article class="resultPanel localFinish khajEnd"><h2>'+(r.winners.length?title:'مساوی')+'</h2><p>'+score+'</p>'+(report?.innerHTML||'')+
        btn('again','دوباره بازی کنیم','gold')+btn('leave','خروج','plain')+'</article>'
    }
    const winners=r.winners.map(i=>m.players[i].name).join(' و ')
    const tied=!r.winners.length
    const heading=tied?'مساوی شد!':m.game==='UNO'&&win&&!m.shared?'قهرمان اونو شدی!':
      m.game==='SHELEM'&&!m.shared?(win?'تیم ما برد!':'حریف‌ها بردن!'):
      m.game==='HOKM'&&m.players.length===3?winners+' قهرمان مردابادی شد!':winners+' برد!'
    const icon=tied?'🤝':win||m.shared?'🏆':({UNO:'🌈',HOKM:'🃏',SHELEM:'🫠'})[m.game]||'🏆'
    const note=m.game==='UNO'&&!m.shared?(win?'همه رو رنگ به رنگ جا گذاشتی 😎':'دفعه‌ی بعد مچشو بگیر!'):
      m.game==='LUDO'?'هر چهار مهره رو رسوند خونه — دمش گرم! 🎯':score
    const history=s.shelem?.history
    const stats=history?'<div class="matchStats"><span>دست '+fa(history.length)+'</span><span>تعهد موفق '+fa(history.filter(h=>h.made).length)+
      '</span><span>شلم '+fa(history.filter(h=>h.shelem).length)+'</span><span>تا '+fa(m.goal)+'</span></div>':''
    const teamScores=history?[0,1].map(i=>history.reduce((sum,h)=>sum+h.teamGain[i],0)):s.hokm?.scores
    const points=s.cube?[s.cube.scoreWhite,s.cube.scoreBlack]:s.top?s.unoScores:null
    const rows=teamScores?.length===2&&m.players.length===4?[0,1].map(i=>({
      i,p:{name:m.players[i].name+' و '+m.players[i+2].name},points:teamScores[i]
    })):m.players.map((p,i)=>({i,p,points:points?.[i]}))
    rows.sort((a,b)=>Number(r.winners.includes(b.i))-Number(r.winners.includes(a.i))||(b.points??0)-(a.points??0))
    return '<article class="resultPanel localFinish"><div class="winnerIcon">'+icon+'</div><h2>'+fa(heading)+'</h2>'+
      (note?'<p>'+note+'</p>':'')+stats+'<div class="finalRanks">'+rows.map(({i,p,points})=>
        '<div><b>'+(r.winners.includes(i)?'🥇 ':'')+fa(p.name)+'</b><strong>'+
        (points!=null?fa(points)+' امتیاز':tied?'مساوی':r.winners.includes(i)?'برنده':'بازنده')+'</strong></div>').join('')+'</div>'+
      buttons+'</article>'
  }

  if(m.result&&desk.querySelector('.recap')&&m.result.winners.some(i=>m.players[i]?.winx==='winxGold')){
    desk.querySelector('.recap').insertAdjacentHTML('afterbegin','<span class="winGold">✨ 🏆 ✨</span>')
  }
  const panel=desk.querySelector('.resultPanel')
  if(panel){
    panel.outerHTML=result(m.result)
    if(s.khaj&&m.offline)desk.querySelector('.handReport')?.remove()
    return
  }
  if(m.offline&&bar&&['BACKGAMMON','LUDO'].includes(m.game)){
    const seats=desk.querySelector('.boardSeats')
    const back=bar.querySelector('.arrow')
    if(back&&seats){
      back.textContent=m.game==='BACKGAMMON'?'→':'↗'
      back.setAttribute('aria-label',m.game==='BACKGAMMON'?'ذخیره و خروج':'خروج')
      seats.prepend(back)
      bar.remove()
    }
  }
  if(m.offline&&m.game==='LUDO'&&bar){
    const footer=desk.querySelector('.boardFooter')
    const buttons=footer?.querySelector('.boardButtons')
    if(buttons){
      const hint=document.createElement('small')
      hint.textContent='نوبت '+m.players[m.turn].name+' — '+(s.moves.some(x=>x.key==='roll')?'تاس بریز':'مهرهٔ روشن رو لمس کن')
      buttons.before(hint)
    }
  }
  if(m.offline&&bar&&['HOKM','KHAJ','SHELEM','UNO','HAFT','JARIME'].includes(m.game)){
    const [game,model]=title.split(' · ')
    const summary=m.game==='UNO'?[model,m.goal?'تا '+fa(m.goal)+' امتیاز':'تک‌دست'].filter(Boolean).join(' · '):
      m.game==='SHELEM'?score+' · تا '+fa(m.goal):score
    bar.classList.add('localHeading')
    if(s.seven||s.fineTable){
      bar.classList.add('simpleHeading')
      bar.innerHTML='<b>'+(s.seven?'هفت خبیث':'جریمه')+'</b>'+btn('resign','خروج','plain localExit')
    }else bar.innerHTML=btn('kb:guide:'+m.game,'؟','deskHelp')+'<b>'+game+'</b><small>'+summary+'</small>'+
      btn('resign','<span aria-label="بازگشت">→</span>','plain localExit')
    desk.querySelector('.bottom')?.remove()
  }
  const rack=desk.querySelector('.hint [data-action="desk:arrange"]')
  if(rack){
    const tools=rack.previousElementSibling
    if(tools){
      if(rack.textContent==='چیدمان')rack.textContent='دست تو ⇄'
      tools.className='rackTools'
      const reset=rack.nextElementSibling
      tools.replaceChildren(rack)
      if(reset?.dataset.action==='desk:defaultOrder')tools.append(reset)
    }
  }
  const bid=desk.querySelector('[data-action="desk:raise"]')?.parentElement
  if(bid){
    bid.classList.add('bidBar')
    if(bid.firstElementChild.textContent==='پاس')bid.append(bid.firstElementChild)
  }
}

export function celebrate(){
  if(document.hidden||matchMedia('(prefers-reduced-motion: reduce)').matches||document.querySelector('.confetti'))return
  const layer=document.createElement('div')
  layer.className='confetti'
  layer.setAttribute('aria-hidden','true')
  document.body.append(layer)
  const palette=['#ffce58','#ff8591','#35d4bc','#a6afff','#ff9249']
  for(let i=0;i<42;i++){
    const bit=document.createElement('i')
    bit.style.backgroundColor=palette[i%5]
    bit.style.left=(i*37%100)+'%'
    layer.append(bit)
    const frames=Array.from({length:25},(_,j)=>{
      const t=j/24,x=(9+i%13)*Math.sin(t*12+i*6)
      return {opacity:Math.min(1,t*10,(1-t)*10),transform:'translate('+x+'px,'+(t*106-3)+'dvh) rotate('+(t*(360+i*19))+'deg)'}
    })
    bit.animate(frames,{duration:3800,delay:-(i*131%3800),easing:'linear',iterations:Infinity})
  }
  // The overlay belongs to the result, even if the player leaves immediately.
  requestAnimationFrame(()=>{
    const owner=document.querySelector('.localFinish,.recap,.roomBody:has(.standings),.room-forehead .roomBody')
    if(!owner){setTimeout(()=>layer.remove(),3800);return}
    const watcher=new MutationObserver(()=>{
      if(!owner.isConnected){watcher.disconnect();layer.remove()}
    })
    watcher.observe(document.body,{childList:true,subtree:true})
  })
}
