const ranks='ACE TWO THREE FOUR FIVE SIX SEVEN EIGHT NINE TEN JACK QUEEN KING'.split(' ')
const labels='A 2 3 4 5 6 7 8 9 10 J Q K'.split(' ')
const suits={SPADES:'♠︎',HEARTS:'♥︎',DIAMONDS:'♦︎',CLUBS:'♣︎'}
const colors={RED:'قرمز',BLUE:'آبی',GREEN:'سبز',YELLOW:'زرد'}
const effects={WILD:'◈',WILD_DRAW_FOUR:'+4',REVERSE:'⇄',SKIP:'⊘',SHIFT:'☾',BATTERY:'ϟ',ASSIST:'⇉',DRAW_TWO:'+2'}
const digits=value=>String(value).replace(/\d/g,d=>'۰۱۲۳۴۵۶۷۸۹'[d])
const rank=c=>ranks.indexOf(c.rank)+1
const id=c=>c.kind?String(c.id):c.suit[0]+labels[rank(c)-1]
function card(c){
  if(!c)return '<span class="paper back" aria-label="پشت کارت"><svg viewBox="0 0 40 56" aria-hidden="true"><path fill="#ffce77" d="M7 20l8 5 5-11 5 11 8-5-4 14H11zM12 36h16v3H12z"/></svg></span>'
  const value=c.kind?effects[c.kind]??c.number:labels[rank(c)-1]
  const ink=c.kind?'paint '+(c.color||'wild'):c.suit
  const glyph=digits(value)
  const shape=({RED:'●',GREEN:'■',BLUE:'◆',YELLOW:'▲'})[c.color]||'✣'
  const content=c.kind?'<b>'+shape+'</b><strong>'+glyph+'</strong><b>'+shape+'</b>':
    '<b>'+glyph+'</b><em>'+suits[c.suit]+'</em><strong>'+suits[c.suit]+'</strong>'
  return '<span dir="ltr" class="paper '+ink+(glyph.length>1?' wide':'')+'">'+content+'</span>'
}
// Enumerate selectable captures. The server validates the chosen group.
export function captures(c,table){
  const n=rank(c), groups=[]
  if(n===11)return [table.filter(x=>rank(x)<=11)]
  if(n>11)table.filter(x=>rank(x)===n).forEach(x=>groups.push([x]))
  else {
    function pick(i,left,path){
      if(!left){groups.push(path);return}
      for(let j=i;j<table.length;j++)if(rank(table[j])<=left)
        pick(j+1,left-rank(table[j]),[...path,table[j]])
    }
    pick(0,11-n,[])
  }
  return groups.length?groups:[[]]
}

export function cardDesk({btn,esc,fa,avatar,modal,notify,draw,move}){
  const cleanMotion=()=>document.querySelectorAll('.flying').forEach(el=>el.remove())
  let root,m,s,hand,selected,signature,lastTurn,enabled,connected,options=[],lastMotion,drag
  const name=i=>i===m.seat?'تو':esc(m.players[i]?.name||'نفر '+(i+1))
  const act=(key,text,cls='')=>btn('desk:'+key,text,cls)
  const legal=c=>s.moves.filter(x=>x.key.split(':')[0]===id(c))
  const row=items=>'<div class="chips">'+items.join('')+'</div>'
  const pair=items=>(items||[]).map(fa).join(' / ')
  const team=i=>m.players.length===4?name(i)+' و '+name(i+2):name(i)
  function badge(i){
    const h=s.hokm,k=s.khaj,sh=s.shelem
    if(h){
      const j=h.seats.indexOf(i)
      if(j<0)return 'تماشاگر'
      const t=h.seats.length===4?j%2:j
      return (h.hakem===j?'حاکم · ':'')+'▤ '+fa(h.tricks[t])+
        (h.seats.length===3?'<br>سهم '+fa(h.quotas[j])+' · بدهی '+fa(h.debts[j]):'')
    }
    if(sh)return '▤ '+fa(sh.tricks[i%2])+' · '+fa(sh.live[i%2])+' امتیاز'
    if(k)return fa(k.scores[i%2])+' امتیاز · '+fa(k.surs[i%2])+' سور'
    return s.unoScores.length?fa(s.unoScores[i])+' امتیاز':''
  }
  function seat(i){
    const p=m.players[i]
    return '<div data-seat="'+i+'" class="chair '+(i===m.turn?'active':'')+'">'+avatar(p.avatar,['fox','owl','bear','cat'][i%4])+
      '<div><b>'+name(i)+'</b><small>'+badge(i)+'</small></div>'+
      (i===m.seat?'':'<div class="fan" aria-hidden="true">'+card().repeat(4)+'</div>')+'</div>'
  }
  function summary(){
    const report=s.hokmReport, sh=s.shelem?.history.at(-1), k=s.khaj
    if(report){
      const r=report.result
      return 'دست '+fa(report.number)+(r.hakemKot?' · حاکم‌کُت':r.kot?' · کُت':'')+
        '<br>دست‌ها '+pair(r.teamTricks)+'<br>'+(r.deltas.length?'تغییر '+pair(r.deltas)+' · بدهی ': 'امتیاز دست '+fa(r.points)+' · مجموع ')+pair(report.totals)
    }
    if(sh)return 'تعهد '+fa(sh.bid)+(sh.made?' · موفق':' · ناموفق')+' · ویدو '+fa(sh.kittyPoints)+
      sh.breakdown.map((x,i)=>'<p>'+team(i)+' · دسته '+fa(x.stacks*5)+'، آس '+fa(x.aces*10)+'، ده '+fa(x.tens*10)+'، پنج '+fa(x.fives*5)+'<br>تغییر امتیاز '+fa(sh.teamGain[i])+'</p>').join('')
    if(k?.points.length)return k.summary.map((x,i)=>'<p>'+team(i)+' · برگ '+fa(x.cards)+'، خاج '+fa(x.clubs)+'، سور '+fa(x.surs)+'<br>دست '+fa(k.points[i])+' · مجموع '+fa(k.scores[i])+'</p>').join('')
    if(s.unoGain.length)return 'امتیاز دست '+pair(s.unoGain)+'<br>مجموع '+pair(s.unoScores)
    return ''
  }
  function center(){
    const h=s.hokm,k=s.khaj,v=s.seven
    if(h?.draft)return row([card(),card(h.draft.first||h.draft.received)])
    if(h?.exchange){
      const x=h.exchange
      return name(h.seats[x.collector])+' ⇄ '+name(h.seats[x.debtor])+row([card(x.gave),card(x.took)])
    }
    if(k){
      const deal=(k.counts.length===4?3:6)-k.stock/(4*k.counts.length)
      return '<b>پخش '+fa(deal)+(k.stock?'':' · دست آخر، بدون سور')+'</b>'+
        '<div class="khaj">'+row(k.table.map(card))+'</div>'+(k.last?'<small>آخرین برگ '+labels[rank(k.last)-1]+suits[k.last.suit]+(k.sur?' · سور!':'')+'</small>':'')
    }
    if(v||s.top){
      const gift=v?.gift, penalty=s.unoPenalty
      return '<div class="piles">'+row([card(v?.top||s.top),s.moves.some(x=>x.key==='draw')&&enabled?act('draw',card(),'deck'):card()])+'</div>'+
        (v?'<b>'+suits[v.suit]+' '+(v.step===1?'↻':'↺')+'</b>':'')+
        (v?.debt||s.pendingDraw?' جریمه '+fa(v?.debt||s.pendingDraw):'')+
        (gift?row([name(gift.from),card(gift.card),name(gift.to)]):'')+
        (penalty?'<p>'+name(penalty.seat)+' · '+fa(penalty.count)+' کارت جریمه</p>':'')
    }
    if(s.played.length)return row(s.played.map((c,i)=>{
      const points=s.shelem?({ACE:10,TEN:10,FIVE:5}[c.rank]||0):0
      return '<div>'+card(c)+'<small>'+name(Number(s.table[i]?.split(' ')[0])-1)+(points?' +'+fa(points):'')+'</small></div>'
    }))+(s.trickWinner!=null?name(s.trickWinner)+(s.shelem?' +۵':' · دست گرفت'):'')
    return s.shelem&&s.table.length?row(s.table.map((b,i)=>name(i)+' '+fa(b.split('·')[1]))):'<span class="stamp">کی بُرد؟</span>'
  }
  function table(){
    const order=m.players.map((_,i)=>(i+m.seat)%m.players.length)
    const split=Math.floor(order.length/2)
    return '<div class="felt"><div class="chairs">'+order.slice(split,order.length%2?split+2:split+1).map(seat).join('')+
      '</div><div class="middle"><div>'+order.slice(1,split).reverse().map(seat).join('')+'</div><div class="pot">'+center()+
      '</div><div>'+order.slice(order.length%2?split+2:split+1).map(seat).join('')+'</div></div>'+seat(m.seat)+'</div>'
  }
  function fineTable(f){
    const order=f.shown.map((_,i)=>(i+m.seat)%f.shown.length)
    const across=order.length<=4?1:order.length<=8?2:3
    const left=Math.floor((order.length-2*across)/2)
    function slots(list){
      return list.map(i=>{
        const top=f.drawn&&f.turn===i?f.drawn:null
        return '<div class="stack '+(m.turn===i?'active':'')+'" data-seat="'+i+'"><b>'+name(i)+' · '+fa(f.penalties[i])+'</b><div>'+
          (enabled&&f.turn===i&&!f.drawn?act('draw',card(),'deck'):'<span class="deck">'+card(top)+'</span>')+
          act('put'+i,f.shown[i]?card(f.shown[i]):'＋','slot')+'</div></div>'
      }).join('')
    }
    const a=across+left,b=a+across
    return '<div class="fine"><div>'+slots(order.slice(a,b))+'</div><div class="strip"><aside>'+slots(order.slice(across,a).reverse())+
      '</aside><div class="lanes">'+f.center.map((_,i)=>act('put'+(-1-i),f.tops[i]?card(f.tops[i]):Object.values(suits)[i%4],'slot')).join('')+
      '</div><aside>'+slots(order.slice(b))+'</aside></div><div>'+slots(order.slice(0,across).reverse())+'</div></div>'
  }
  function votes(f){
    const b=f.ballot
    if(b)return 'جریمهٔ '+name(b.target)+'؟ · '+fa(b.yes.length)+' موافق · '+fa(b.no.length)+' مخالف'+
      (b.voters.includes(m.seat)&&![...b.yes,...b.no].includes(m.seat)?row([act('yes:'+b.id,'موافق','gold'),act('no:'+b.id,'مخالف')]):'')
    return row([f.number,f.number-1].map(n=>{
      const who=n===f.number?f.turn:f.previous
      if(n<0||who<0||who===m.seat||f.challenged.includes(n)||m.breakMillis&&(!f.placed||m.breakMillis>2000))return ''
      return act('fine:'+n,'جریمهٔ '+name(who)+(n===f.number?'':' (قبلی)'))
    }))
  }
  function controls(){
    if(!connected||m.paused||m.result)return ''
    if(s.fineTable)return votes(s.fineTable)
    if(!enabled)return ''
    const extra=s.moves.filter(x=>!hand.some(c=>id(c)===x.key.split(':')[0]))
    return (s.hokm?.giving?'یک کارت برای پس دادن انتخاب کن':'')+row(extra.map(x=>{
      const label=x.key==='draw'?'کارت بکش':x.key.startsWith('take/')?'از '+name(s.hokm.seats[x.from])+' '+esc(x.label):
        x.key.startsWith('swap/')?'تعویض با '+name(x.to):fa(x.label)
      return act('move'+s.moves.indexOf(x),label,colors[x.key]?x.key:'')
    }))
  }
  function result(r){
    const win=r.winners.includes(m.seat)
    return '<article><h2>'+(r.inactive!=null?'پایان بازی':!r.winners.length?'مساوی':win?'بردی!':'باختی')+'</h2>'+
      '<p>'+esc(r.reason)+'</p>'+(r.winners.length?'برنده‌ · '+r.winners.map(name).join(' و '):'')+
      (r.delta!=null?'<p>تغییر رتبه '+fa(r.delta)+'</p>':'')+
      (r.replay?r.requested.includes(m.seat)?'<p>منتظر پاسخ بقیه</p>':btn('again','بازی دوباره','gold'):'')+btn('leave','بازگشت')+'</article>'
  }
  function choose(i){
    const c=hand[i], ways=legal(c)
    if(!enabled||!ways.length)return
    if(s.khaj){
      const groups=captures(c,s.khaj.table)
      if(!groups[0].length)return move(id(c))
      options=groups.map(group=>[id(c),group.map(id).join(',')])
      return modal('کدوم برگ‌ها رو می‌گیری؟',groups.map((group,j)=>act('option'+j,group.map(card).join(''),'take')).join(''))
    }
    if(ways.length===1)return move(ways[0].key)
    const parts=ways.map(x=>x.key.split(':'))
    if(parts[0].length===3){
      const seats=[...new Set(parts.map(x=>x[1]))]
      return modal('به کی کارت می‌دی؟',seats.map(n=>act('give'+n,name(Number(n)))).join(''))
    }
    return modal('انتخاب خال یا رنگ',row(ways.map((x,j)=>{
      const key=parts[j][1]
      return act('move'+s.moves.indexOf(x),colors[key]||suits[key],colors[key]?key:'')
    })))
  }
  function action(key){
    if(!m||m.result||!connected||m.paused)return
    if(/^(yes|no|fine):/.test(key))return move(key)
    if(!enabled)return
    if(key.startsWith('hand')){
      const index=Number(key.slice(4))
      if(index===selected)return choose(index)
      selected=index
      root.querySelectorAll('.rack button').forEach((el,i)=>el.classList.toggle('picked',i===index))
    }else if(key.startsWith('give')){
      const dest=key.slice(4)
      const choices=legal(hand[selected]).filter(x=>x.key.split(':')[1]===dest)
      modal('کدوم برگ رو می‌دی؟',row(choices.map(x=>act('move'+s.moves.indexOf(x),card(hand.find(c=>id(c)===x.key.split(':')[2])),'deck'))))
    }else if(key.startsWith('option'))move(...options[Number(key.slice(6))])
    else if(key.startsWith('move'))move(s.moves[Number(key.slice(4))].key)
    else {
      const value=key==='draw'?'draw':key.slice(3)
      if(s.moves.some(x=>x.key===value))move(value)
    }
  }
  function fly(from,to,c,delay=0){
    if(!from||!to||matchMedia('(prefers-reduced-motion: reduce)').matches)return
    const a=from.getBoundingClientRect(),b=to.getBoundingClientRect()
    const wrap=document.createElement('div')
    wrap.innerHTML=card(c)
    const el=wrap.firstChild
    el.classList.add('flying')
    document.body.append(el)
    const at=r=>'translate('+(r.left+r.width/2-el.offsetWidth/2)+'px,'+(r.top+r.height/2-el.offsetHeight/2)+'px)'
    el.animate([{transform:at(a)+' rotate(-15deg)'},{transform:at(b),opacity:.8}],{duration:540,delay,easing:'ease-in-out'}).finished.finally(()=>el.remove())
  }
  function motion(old){
    const seatEl=i=>root.querySelector('[data-seat="'+i+'"]')
    const f=s.fineTable,t=f?.motion,mid=root.querySelector('.pot')
    if(t&&t.id!==lastMotion){
      lastMotion=t.id
      const source=seatEl(t.actor)
      if(t.payers.length)t.payers.forEach(i=>fly(seatEl(i),source))
      else if(t.to!=null)fly(source,root.querySelector('[data-action="desk:put'+t.to+'"]'),t.card)
      else if(t.card)fly(source?.querySelector('.deck'),source?.querySelector('.slot'),t.card)
    }
    if(!old||old.seq===m.seq||m.result)return
    const g=s.seven?.gift,x=s.hokm?.exchange
    if(g)fly(seatEl(g.from),seatEl(g.to),g.card)
    if(x){
      const a=seatEl(s.hokm.seats[x.collector]),b=seatEl(s.hokm.seats[x.debtor])
      fly(a,b,x.gave);fly(b,a,x.took,350)
    }
    if(s.hokm?.draft?.picked!=null)fly(mid,seatEl(s.hokm.seats[s.hokm.draft.picked]),s.hokm.draft.received)
    if(s.unoPenalty)for(let i=0;i<Math.min(12,s.unoPenalty.count);i++)fly(mid,seatEl(s.unoPenalty.seat),null,100*i)
    const top=s.top||s.seven?.top||s.khaj?.last
    const before=old.scene.top||old.scene.seven?.top||old.scene.khaj?.last
    if(top&&(!before||id(top)!==id(before)))fly(seatEl(old.turn),mid,top)
    else if(s.played.length&&s.played.length!==old.scene.played.length)fly(seatEl(old.turn),mid,s.played.at(-1))
    else if((s.top||s.seven)&&!g&&!s.unoPenalty)fly(mid,seatEl(old.turn))
  }
  function rack(){
    if(!hand.length)return ''
    const capacity=Math.max(2,Math.min(s.top?7:8,Math.floor((root.clientWidth-14)/48)))
    const limit=s.top&&hand.length>2*capacity?Math.min(capacity,6):capacity
    const columns=Math.ceil(hand.length/Math.ceil(hand.length/limit))
    const rows=[]
    for(let i=0;i<hand.length;i+=columns){
      rows.push('<div class="spread">'+hand.slice(i,i+columns).map((c,j)=>
        act('hand'+(i+j),card(c),'held '+(enabled&&legal(c).length?'legal ':'')+(selected===i+j?'picked':''))).join('')+'</div>')
    }
    return '<div class="hint"><b>دست تو</b><span>'+(enabled?'انتخاب کن و دوباره بزن یا بکش':'')+'</span></div>'+
      '<div class="rack cols'+columns+'">'+rows.join('')+'</div>'
  }
  function render(el,match,title,ready,busy){
    const old=m?.id===match.id?m:null
    root=el;m=match;s=m.scene;connected=ready
    const f=s.fineTable, turn=m.id+'-'+m.seq
    if(turn!==lastTurn){selected=null;lastTurn=turn;options=[]}
    const key=JSON.stringify([turn,m.turn,s,m.result,m.paused,ready,busy,!!m.breakMillis,m.breakMillis>2000&&!!f])
    const timer=m.result||f&&!f.ballot&&!m.paused?'':fa(m.seconds)+' ثانیه'
    if(key===signature){el.querySelector('time').textContent=timer;return}
    signature=key
    enabled=ready&&!busy&&!m.result&&!m.paused&&!m.breakMillis&&m.seat===m.turn
    hand=s.seven?.hand||(s.colors.length?s.colors:s.cards)
    if(enabled&&s.moves.length===1&&s.moves[0].key==='penaltyDraw'){
      queueMicrotask(()=>{if(enabled&&turn===lastTurn)move('penaltyDraw')})
    }
    const status=!ready?'در حال اتصال…':m.result?'پایان بازی':m.paused?'منتظر بازگشت '+esc(m.paused):s.transition?esc(s.transition):f?.ballot?'رأی‌گیری':'نوبت '+name(m.turn)
    const report=summary()
    const info=s.hokm?s.text.split('\n')[0]+(s.hokm.trump?' · حکم '+suits[s.hokm.trump]:s.hokm.phase==='CHOOSE_TRUMP'?' · انتخاب حکم':''):s.text
    const scroll=el.querySelector('.rack')?.scrollTop||0
    el.innerHTML='<section class="desk"><div class="bar"><b>'+title+'</b><time>'+timer+'</time>'+(!m.result?btn('resign','تسلیم','plain'):'')+'</div>'+
      '<p>'+fa(info)+' '+fa(s.ability)+'</p>'+
      (m.result?result(m.result):'')+(report?'<article>'+report+'</article>':'')+
      (f?fineTable(f):table())+'<h2 class="turn">'+status+'</h2>'+
      (m.result?'':'<div class="controls">'+controls()+'</div>'+rack())+'</section>'
    const rackEl=el.querySelector('.rack')
    if(rackEl)rackEl.scrollTop=scroll
    motion(old)
  }
  document.addEventListener('pointerdown',e=>{
    if(!enabled || !e.isPrimary || e.button!==0)return
    const source=e.target.closest('.held.legal,.stack.active .deck')
    if(!source || (s.fineTable&&!s.fineTable.drawn))return
    drag={source,x:e.clientX,y:e.clientY,turn:lastTurn}
  })
  document.addEventListener('pointermove',e=>{
    if(!drag||!e.isPrimary)return
    if(!drag.el&&Math.hypot(e.clientX-drag.x,e.clientY-drag.y)<10)return
    if(!drag.el){
      drag.el=drag.source.querySelector('.paper').cloneNode(true)
      drag.el.classList.add('flying')
      document.body.append(drag.el)
    }
    drag.el.style.transform='translate('+(e.clientX-27)+'px,'+(e.clientY-45)+'px) rotate(-8deg)'
  })
  function end(e){
    const d=drag
    drag=null
    if(!d?.el)return
    d.el.remove()
    if(e.type==='pointercancel'||!enabled||lastTurn!==d.turn)return
    document.addEventListener('click',ev=>ev.stopImmediatePropagation(),{capture:true,once:true,signal:clickGuard()})
    const dest=document.elementFromPoint(e.clientX,e.clientY)
    if(s.fineTable){
      const slot=dest?.closest('.slot')
      if(slot)action(slot.dataset.action.slice(5))
    }else if(dest?.closest('.felt')){
      selected=Number(d.source.dataset.action.slice(9))
      choose(selected)
    }
  }
  function clickGuard(){
    const controller=new AbortController()
    setTimeout(()=>controller.abort(),150)
    return controller.signal
  }
  document.addEventListener('pointerup',end)
  document.addEventListener('pointercancel',end)
  return {render,action,reset(){if(m){cleanMotion();drag=null;hand=null;s=null;options=[]}m=null;enabled=false;signature=lastMotion=null}}
}
