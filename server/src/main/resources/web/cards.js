import {celebrate,sound} from './feel.js'
import {partyDesk} from './party.js'
import {boardDesk} from './boards.js'
const ranks='ACE TWO THREE FOUR FIVE SIX SEVEN EIGHT NINE TEN JACK QUEEN KING'.split(' ')
const labels='A 2 3 4 5 6 7 8 9 10 J Q K'.split(' ')
const suits={SPADES:'♠︎',HEARTS:'♥︎',DIAMONDS:'♦︎',CLUBS:'♣︎'}
const colors={RED:'قرمز',BLUE:'آبی',GREEN:'سبز',YELLOW:'زرد'}
const actions=['SKIP','REVERSE','DRAW_TWO','SHIFT','BATTERY','ASSIST','WILD','WILD_DRAW_FOUR']
const actionLabels=['رد نوبت','برعکس','مثبت دو','ماه','صاعقه','پل','تغییر رنگ','مثبت چهار و تغییر رنگ']
const digits=value=>String(value).replace(/\d/g,d=>'۰۱۲۳۴۵۶۷۸۹'[d])
const rank=c=>ranks.indexOf(c.rank)+1
const id=c=>c.kind?String(c.id):c.suit[0]+labels[rank(c)-1]
// Same 13-column sheet and logical indices as Android DeskCard.
function illustratedTile(i){
  return ' illustratedFace tileX'+i%13+' artRow'+Math.floor(i/13)
}
export function card(c){
  if(!c)return '<span class="paper back" aria-label="پشت کارت"><svg viewBox="0 0 40 56" aria-hidden="true"><path fill="#ffce77" d="M7 20l8 5 5-11 5 11 8-5-4 14H11zM12 36h16v3H12z"/></svg></span>'
  if(!c.kind){
    const tile=Object.keys(suits).indexOf(c.suit)*13+rank(c)-1
    const label=labels[rank(c)-1]+suits[c.suit]
    return '<span dir="ltr" role="img" aria-label="'+label+'" class="paper face tileY'+Math.floor(tile/13)+illustratedTile(tile)+'"><b aria-hidden="true"></b></span>'
  }
  if(c.kind!=='NUMBER'){
    // Exported by ActionFaceTest from the unmodified Android action renderer.
    const action=actions.indexOf(c.kind)
    const x=action>=6?action-6:action
    const y=action>=6?4:['RED','YELLOW','GREEN','BLUE'].indexOf(c.color)
    const label=actionLabels[action]+' '+(colors[c.color]||'')
    return '<span role="img" aria-label="'+label+'" class="paper actionFace ax'+x+' ay'+y+illustratedTile(action>=6?116+x:52+y*16+10+x)+'"></span>'
  }
  const glyph=digits(c.number)
  const ink='paint '+(c.color||'wild')+illustratedTile(52+['RED','YELLOW','GREEN','BLUE'].indexOf(c.color)*16+Number(c.number))
  const shape=({RED:'●',GREEN:'■',BLUE:'◆',YELLOW:'▲'})[c.color]||'✣'
  const content='<b>'+shape+'</b><strong>'+glyph+'</strong><b>'+shape+'</b>'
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

export function cardDesk({btn,esc,fa,avatar,modal,notify,draw,send,close,move}){
  const party=partyDesk({avatar,btn,esc,fa,move,notify})
  const boards=boardDesk({btn,esc,fa,avatar,modal,move})
  const cleanMotion=()=>document.querySelectorAll('.flying').forEach(el=>el.remove())
  let displayedSeat, targetSeat
  const flights=new Set()
  function settleSkin(){
    if(!m||flights.size||displayedSeat===targetSeat)return
    displayedSeat=targetSeat
    const desk=root.querySelector('.felt,.fine')
    if(!desk)return
    const owner=m.players[displayedSeat]
    desk.dataset.felt=owner?.felt||''
    if(desk.classList.contains('felt'))desk.dataset.back=owner?.back||''
  }
  let arranging=false,manualOrder=[]
  let root,m,s,hand,selected,signature,lastTurn,enabled,connected,options=[],lastMotion,drag,bid=0,filter="",page=0
  const name=i=>esc(m.players[i]?.frame||'')+(i===m.seat&&!m.shared&&!m.offline?'تو':fa(m.players[i]?.name||'نفر '+(i+1)))
  const act=(key,text,cls='')=>btn('desk:'+key,text,cls)
  const legal=c=>s.moves.filter(x=>x.key.split(':')[0]===id(c))
  const row=items=>'<div class="chips">'+items.join('')+'</div>'
  const pair=items=>(items||[]).map(fa).join(' / ')
  const team=i=>m.players.length===4?name(i)+' و '+name(i+2):name(i)
  const reasons=['نام نامناسب','عکس نامناسب','رفتار آزاردهنده','تبانی','تقلب','ترک عمدی']
  const phrases=['سلام! 👋','آفرین!','بازی خوبی بود','دوباره؟','خوش گذشت!','👏','😄','🤝']
  const suitNames={SPADES:'پیک',HEARTS:'دل',CLUBS:'گشنیز',DIAMONDS:'خشت'}
  const trump=()=>s.hokm?.trump||Object.keys(suits).find(key=>s.text.includes('حکم '+suitNames[key]))
  const paired=()=>m.players.length===4&&(s.shelem||s.hokm||s.khaj||m.variant==='RELAY')
  const side=i=>(i-m.seat+m.players.length)%m.players.length
  function score(){
    const h=s.hokm,k=s.khaj,sh=s.shelem
    if(h?.seats.length===3)return 'بدهی '+fa(h.debts[h.seats.indexOf(m.seat)])+' از '+fa(m.goal)
    if(s.top)return m.goal?fa(s.unoScores[m.seat])+' از '+fa(m.goal):''
    if(h&&!h.seats.includes(m.seat))return 'تماشای دوئل'
    const values=h?.scores||k?.scores||(sh&&s.text.split('امتیاز تیم‌ها ')[1]?.split('\n')[0].split(' و '))
    const mine=(h?h.seats.indexOf(m.seat):m.seat)%2
    return values?.length===2?'ما '+fa(values[mine])+' · اونا '+fa(values[1-mine]):''
  }
  function headline(){
    const h=s.hokm,sh=s.shelem
    if(s.khaj)return 'دور '+fa(s.khaj.round)+' · تا ۶۲ امتیاز'
    if(s.top)return esc(s.ability)||(s.pendingDraw?fa(s.pendingDraw)+' جریمه · جواب بده یا قبول کن':'')
    if(s.fineTable||s.seven)return fa(s.text)
    if(h?.draft)return 'انتخاب برگ'
    if(h?.phase==='COLLECTION')return 'وصول طلب'
    if(h?.phase==='CHOOSE_TRUMP'||s.text.includes('انتخاب حکم'))return 'انتخاب حکم'
    if(sh&&s.text.includes('خواندن'))return 'مزایده'
    if(sh&&s.text.includes('خواباندن'))return 'ویدو · تعهد '+fa(sh.contract)
    const points=sh?.live||h?.tricks
    const me=h?h.seats.indexOf(m.seat):m.seat
    const suit=trump()
    const label=(suit?suits[suit]+' '+suitNames[suit]+' · ':'')+(sh?'تعهد '+fa(sh.contract):h?.seats.length===3?'مردابادی':m.players.length===3?'دوئل نهایی':'تا ۷ دست')
    return points?.length===2&&me>=0?'<span class="scoreline"><b>ما '+fa(points[me%2])+'</b>'+label+'<b>اونا '+fa(points[1-me%2])+'</b></span>':label
  }
  function caption(){
    if(!connected)return 'در حال اتصال…'
    if(m.holding)return 'مکث توافقی · '+fa(m.seconds)
    if(m.paused)return 'فرصت برگشت '+esc(m.paused)
    if(s.seven?.gift)return name(s.seven.gift.from)+' به '+name(s.seven.gift.to)+' هدیه داد'
    if(s.fineTable?.ballot)return 'رأی‌گیری'
    if(s.fineTable&&m.breakMillis)return fa(s.text)
    if(s.unoPenalty)return name(s.unoPenalty.seat)+' · '+fa(s.unoPenalty.count)+' کارت جریمه'
    if(s.transition)return (s.trickWinner!=null?'دست برای '+name(s.trickWinner)+' · ':'')+esc(s.transition)
    if(m.breakMillis)return s.khaj?.points.length?'امتیازهای دست قبل':'پخش کارت‌های تازه'
    if(s.shelem&&s.text.includes('خال اولین کارت'))return m.turn===m.seat?'خال اولین کارتت حکم می‌شه':'خال اولین کارت '+name(m.turn)+' حکم می‌شه'
    if(m.missed===2)return 'آخرین فرصت '+name(m.turn)+' · غیبت بعدی یعنی پایان بازی'
    if(s.fineTable?.previous===m.turn&&!s.fineTable.drawn)return 'جایزه · '+name(m.turn)+' دوباره کارت بکش'
    return (m.turn===m.seat&&!m.shared?'نوبت توئه':'نوبت '+name(m.turn))+(m.missed?' · یک غیبت':'')
  }
  function banner(title){
    const t=m.result?'leave':m.game==='BACKGAMMON'?(m.offline?'saveExit':'minimize'):'resign'
    return '<div class="bar">'+btn(t,'→','plain arrow')+'<b>'+(m.game==='HOKM'?'حکم':title)+'</b><small>'+score()+'</small><small>'+(m.nearby?'شبکهٔ محلی':m.offline?'آفلاین':m.ranked?'رتبه‌دار':'دوستانه')+'</small>'+
      act('chat','<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-label="گفتگو"><path d="M3 4h18v17l-5-5H3zM7 8h10M7 12h8"/></svg>','plain')+'</div>'
  }
  function chat(){
    modal('گفتگو و بازیکن‌ها',Object.entries(m.controls||{}).map(([k,v])=>btn('table-'+k,esc(v))).join('')+m.chat.map(x=>'<p>'+esc(x)+'</p>').join('')+
      (!m.result?row(phrases.concat(m.reactions||[]).map((p,i)=>act('say'+i,p))):'')+
      m.players.map((p,i)=>'<div class="contact">'+avatar(p.avatar)+'<b>'+esc((p.frame||'')+p.name)+'</b>'+
        (p.username&&i!==m.seat?act('safety'+i,'گزارش یا مسدود کردن'):'')+'</div>').join(''))
  }
  function trick(){
    const seats=s.hokm?.seats||[0,1,2,3],me=Math.max(0,seats.indexOf(m.seat))
    return '<div class="trick">'+seats.map((seat,index)=>{
      const offset=(index-me+seats.length)%seats.length
      const pos=seats.length===2?offset*2:seats.length===3&&offset===2?3:offset
      const cardIndex=s.table.findIndex(t=>Number(t.split(' ')[0])===seat+1)
      const c=s.played[cardIndex]
      const gain=c&&s.shelem?({ACE:10,TEN:10,FIVE:5}[c.rank]||0):0
      return '<div data-play="'+cardIndex+'" class="place pos'+pos+(seat===m.turn?' next':'')+'">'+(c?card(c):'')+
        (gain?'<b>‎+'+fa(gain)+'</b>':'')+'</div>'
    }).join('')+(s.shelem&&s.trickWinner!=null?'<b class="bonus">‎+۵</b>':'')+'</div>'
  }
  function dealCenter(){
    const h=s.hokm
    if(h?.draft){
      const d=h.draft
      const index=s.moves.findIndex(x=>x.key===(d.first?'keep':'peek'))
      const face='<span class="draftFace">'+card(d.first||d.received)+'</span>'
      return row(['<div>'+card()+'<small>'+fa(d.left)+' برگ</small></div>','<div>'+(enabled&&index>=0?act('move'+index,face,'deck'):face)+'<small>'+(d.second?'کارت دوم':'کارت اول')+'</small></div>'])
    }
    if(enabled&&s.moves.some(x=>suits[x.key]))return 'حکم چیه؟<div class="trumps">'+['SPADES','HEARTS','CLUBS','DIAMONDS'].map(key=>
      act('move'+s.moves.findIndex(x=>x.key===key),'<b class="'+key+'">'+suits[key]+'</b>'+suitNames[key])).join('')+'</div>'
    if(s.shelem&&(s.text.includes('خواندن')||s.text.includes('خواباندن'))){
      const bid=s.text.includes('خواندن')
      return (bid?'چهار کارت زمین':'خواباندن ۴ برگ')+'<div class="kitty">'+card().repeat(bid?4:Math.max(0,Math.min(4,16-hand.length)))+'</div>'+
        (bid?'بالاترین پیشنهاد '+fa(s.text.split('پیشنهاد ')[1]||0):enabled?fa(16-hand.length)+' از ۴ کارت':'')
    }
    return ''
  }
  function badge(i){
    const h=s.hokm,k=s.khaj,sh=s.shelem
    if(h){
      const j=h.seats.indexOf(i)
      if(j<0)return 'تماشاگر'
      return h.seats.length===3?'دست '+fa(h.tricks[j])+' از '+fa(h.quotas[j])+'<br>بدهی '+fa(h.debts[j]):''
    }
    if(sh&&s.text.includes('خواندن'))return fa(s.table[i]?.split('·')[1]?.trim())
    if(k)return fa(k.surs[i%2])+' سور'
    return ''
  }
  function seat(i){
    const p=m.players[i]
    const dealer=s.hokm?s.hokm.seats[s.hokm.hakem]:s.shelem?.declarer
    return '<div data-trim="'+esc(p.trim||'')+'" data-seat="'+i+'" class="chair '+(i===m.turn?'active':'')+'">'+avatar(p.avatar,['fox','owl','bear','cat'][i%4])+
      '<div><b>'+(dealer===i?'♛ ':'')+(i===m.seat?esc(p.frame||'')+caption():name(i)+(paired()&&side(i)===2?' · یار':''))+'</b><small>'+badge(i)+'</small></div>'+
      (i===m.seat?'':'<div class="fan" data-back="'+esc(p.back||'')+'" aria-hidden="true">'+card().repeat(4)+'</div>')+'</div>'
  }
  function summary(){
    const report=s.hokmReport, sh=s.shelem?.history.at(-1), k=s.khaj
    if(report){
      const r=report.result
      return 'پایان دست '+fa(report.number)+(r.hakemKot?' · حاکم‌کُت':r.kot?' · کُت':'')+
        r.teamTricks.map((n,i)=>'<p>'+(report.seats.length===4?team(i):name(report.seats[i]))+' · '+fa(n)+' دست · '+
          (r.deltas.length?'تراز '+fa(r.deltas[i])+' · بدهی ':'امتیاز '+fa(r.winnerTeam===i?r.points:0)+' · مجموع ')+fa(report.totals[i])+'</p>').join('')
    }
    if(sh){
      const totals=[0,0]
      const rows=s.shelem.history.map((h,i)=>'<tr><td>'+fa(i+1)+'</td><td>'+fa(h.bid)+(h.made?' ✓':' ×')+'</td>'+h.teamGain.map((n,j)=>'<td dir="ltr">'+fa(n)+' ← '+fa(totals[j]+=n)+'</td>').join('')+'</tr>')
      return 'تعهد '+fa(sh.bid)+(sh.made?' · موفق':' · ناموفق')+' · ویدو '+fa(sh.kittyPoints)+
      sh.breakdown.map((x,i)=>'<p>'+team(i)+' · دسته '+fa(x.stacks*5)+'، آس '+fa(x.aces*10)+'، ده '+fa(x.tens*10)+'، پنج '+fa(x.fives*5)+'<br>تغییر امتیاز '+fa(sh.teamGain[i])+'</p>').join('')+
        '<details class="scoreHistory"><summary>جدول دست‌ها · '+fa(totals[0])+' / '+fa(totals[1])+'</summary><table><tr><th>دست</th><th>تعهد</th><th>'+team(0)+'</th><th>'+team(1)+'</th></tr>'+rows.reverse().join('')+'</table></details>'
    }
    if(k?.points.length)return k.summary.map((x,i)=>'<p>'+team(i)+' · امتیاز برگ '+fa(x.cards)+'<br>تعداد خاج '+fa(k.clubs[i])+' · امتیاز '+fa(x.clubs)+'<br>تعداد سور '+fa(x.surs/5)+' · امتیاز '+fa(x.surs)+'<br>دست '+fa(k.points[i])+' · مجموع '+fa(k.scores[i])+'</p>').join('')
    if(s.unoGain.length)return 'امتیاز دست '+pair(s.unoGain)+'<br>مجموع '+pair(s.unoScores)
    return ''
  }
  function center(){
    const h=s.hokm,k=s.khaj,v=s.seven
    const stage=dealCenter()
    if(stage)return stage
    if(h?.exchange){
      const x=h.exchange
      return name(h.seats[x.collector])+' ⇄ '+name(h.seats[x.debtor])+row([card(x.gave),card(x.took)])
    }
    if(k){
      const deal=(k.counts.length===4?3:6)-k.stock/(4*k.counts.length)
      return '<b class="deal">دست '+fa(deal)+' از '+fa(k.counts.length===4?3:6)+(k.stock?'':' · دست آخره، سور نداره')+'</b>'+
        '<div class="khaj">'+row(k.table.map(card))+'</div>'+(k.last?'<small>آخرین برگ '+labels[rank(k.last)-1]+suits[k.last.suit]+(k.sur?' · سور!':'')+'</small>':'')
    }
    if(v||s.top){
      const gift=v?.gift, penalty=s.unoPenalty
      const color=v?suits[v.suit]+' '+suitNames[v.suit]:s.text.split('رنگ ')[1]?.split(' ')[0]
      const drawing=s.moves.some(x=>x.key==='draw')&&enabled
      const arrow=(v?v.step===1:s.text.includes('↻'))?'↺':'↻'
      return '<b class="direction">'+arrow+'</b><div class="piles">'+row([
        '<div><span class="discard">'+card(v?.top||s.top).repeat(3)+'</span><small>'+esc(color)+'</small></div>',
        '<div class="stock">'+(drawing?act('draw',card(),'deck'):card())+'<small>'+(penalty||v?.debt?'جریمه':m.variant==='DRAW_UNTIL'?'تا جور بشه':'کارت بکش')+'</small></div>'])+'</div>'+
        (v?.debt||s.pendingDraw?' جریمه '+fa(v?.debt||s.pendingDraw):'')+
        (gift?row([name(gift.from),card(gift.card),name(gift.to)]):'')+
        (penalty?'<p>'+name(penalty.seat)+' · '+fa(penalty.count)+' کارت جریمه</p>':'')
    }
    if(h?.phase==='CHOOSE_TRUMP'||s.text.includes('انتخاب حکم'))return 'انتخاب حکم · '+name(m.turn)
    if(h?.phase==='COLLECTION')return 'وصول طلب'
    if(h||s.shelem)return trick()
    return ''
  }
  function piles(){
    const counts=s.shelem?.tricks||s.hokm?.tricks||[]
    return counts.map((n,i)=>{
      if(!n)return ''
      const j=counts.length===2?(s.hokm?s.hokm.seats.indexOf(m.seat):m.seat)%2===i?0:1:side(i)
      return '<div class="won pile'+j+'">'+card().repeat(3)+'<b>'+fa(n)+'</b></div>'
    }).join('')
  }
  function table(){
    const order=m.players.map((_,i)=>(i+m.seat)%m.players.length)
    const n=order.length
    const top=n===2?[order[1]]:order.slice(2,-1).reverse()
    return '<div class="felt" data-felt="'+esc(m.players[displayedSeat]?.felt||'')+'" data-back="'+esc(m.players[displayedSeat]?.back||'')+'"><div class="chairs">'+top.map(seat).join('')+
      '</div><div class="middle"><div>'+(n>2?seat(order.at(-1)):'')+'</div><div class="pot">'+center()+
      '</div><div>'+(n>2?seat(order[1]):'')+'</div></div>'+seat(m.seat)+piles()+'</div>'
  }
  // Match PenaltyBoard.kt's physical coordinates even under an RTL document.
  function fineTable(f){
    const n=f.shown.length,sides=Math.floor((n-1)/2)
    const stacks=f.shown.map((_,j)=>{
      const i=(j+(m.shared?0:m.seat))%n
      const pos=j===0?'south':j<=sides?'west':j<n-sides?'north':'east'
      const top=f.drawn&&f.turn===i?f.drawn:null
      return '<div data-trim="'+esc(m.players[i]?.trim||'')+'" data-back="'+esc(m.players[i]?.back||'')+'" class="stack '+pos+(m.turn===i?' active':'')+'" data-seat="'+i+'"><b>'+name(i)+'</b><div>'+
        (enabled&&f.turn===i&&!f.drawn?act('draw',card(),'deck'):'<span class="deck">'+card()+(top?'<span class="reveal">'+card(top)+'</span>':'')+'</span>')+
        act('put'+i,f.shown[i]?card(f.shown[i]):'＋','slot')+'</div></div>'
    }).join('')
    return '<div class="fine" data-felt="'+esc(m.players[displayedSeat]?.felt||'')+'">'+stacks+'<div class="lanes">'+f.center.map((_,i)=>act('put'+(-1-i),f.tops[i]?card(f.tops[i]):'<span class="suitMark">'+['♠️','♥️','♦️','♣️'][i%4]+'</span>','slot')).join('')+'</div></div>'
  }
  function fitFine(el){
    const w=el.clientWidth,h=el.clientHeight
    const seats=el.querySelectorAll('.stack'),n=seats.length,sides=Math.floor((n-1)/2)
    const space=h/Math.max(3,sides),label=27,vertical=space>=label+93
    const end=Math.min(44,w*.11,Math.max(14,(h*.24-label)/1.42))
    const side=vertical?Math.min(41,w*.115,(space-label-10)/2.84):Math.min(34,w*.09,Math.max(12,(space-label-6)/1.42))
    const sideWidth=sides===0?0:vertical?side+14:2*side+12
    const width=Math.max(1,w-2*sideWidth-22),height=Math.max(1,Math.min(h-2*(end*1.42+label+14),width*1.62))
    const rows=el.querySelectorAll('.lanes .slot').length/4
    let low=0,high=rows===1?57:46
    for(let i=0;i<14;i++){
      const c=(low+high)/2
      if(Math.hypot((4*c+12)/width,(rows*c*1.42+4*(rows-1))/height)<=.82)low=c
      else high=c
    }
    for(const [key,val] of Object.entries({width,height,end,side,sideWidth,slot:low}))el.style.setProperty('--'+key,val+'px')
    el.classList.toggle('vertical',vertical)
    seats.forEach((seat,i)=>{
      const row=i<=sides?(sides-1)/2-(i-1):i-(n-sides)-(sides-1)/2
      seat.style.setProperty('--dy',row*space+'px')
    })
  }
  const fineObserver=new ResizeObserver(entries=>entries.forEach(e=>e.target.fitFloor?e.target.fitFloor():fitFine(e.target)))
  function votes(f){
    const b=f.ballot
    if(b)return 'جریمهٔ '+name(b.target)+'؟ · '+fa(b.yes.length)+' موافق · '+fa(b.no.length)+' مخالف'+
      (b.voters.includes(m.seat)&&![...b.yes,...b.no].includes(m.seat)?row([act('yes:'+b.id,'موافق','gold'),act('no:'+b.id,'مخالف')]):'')
    return row([f.number,f.number-1].map(n=>{
      const who=n===f.number?f.turn:f.previous
      if(n<0||who<0||who===m.seat&&!m.shared||f.challenged.includes(n)||m.breakMillis&&(!f.placed||m.breakMillis>2000))return ''
      return act('fine:'+n,'جریمهٔ '+name(who)+(n===f.number?'':' (قبلی)'))
    }))
  }
  function controls(){
    if(!connected||m.paused||m.result)return ''
    if(s.fineTable){
      const f=s.fineTable
      const drawButton=enabled&&!f.drawn&&!f.ballot&&s.moves.some(x=>x.key==='draw')
      return '<div class="fineActions">'+(drawButton?act('takeStock','کارت بکش','gold'):'')+votes(f)+'</div>'
    }
    if(!enabled)return ''
    if(s.moves.some(x=>suits[x.key]))return ''
    if(s.shelem&&s.text.includes('خواندن')){
      const bids=s.moves.filter(x=>/^\d+$/.test(x.key)), pass=s.moves.findIndex(x=>x.key==='pass')
      return row([pass>=0?act('move'+pass,'پاس'):'',...(bids.length?[act('raise','+'),fa(bids[bid].key),act('lower','−'),act('move'+s.moves.indexOf(bids[bid]),'می‌بندم','gold')]:[])])
    }
    const extra=s.moves.filter(x=>x.key!=='draw'&&!hand.some(c=>id(c)===x.key.split(':')[0]))
    return (s.hokm?.giving?'یک کارت برای پس دادن انتخاب کن':'')+row(extra.map(x=>{
      const label=x.key.startsWith('take/')?'از '+name(s.hokm.seats[x.from])+' '+esc(x.label):
        x.key.startsWith('swap/')?'تعویض با '+name(x.to):fa(x.label)
      return act('move'+s.moves.indexOf(x),label,colors[x.key]?x.key:'')
    }))
  }
  function result(r){
    const win=r.winners.includes(m.seat)
    return '<article class="resultPanel"><h2>'+(r.inactive!=null?'پایان بازی':!r.winners.length?'مساوی':m.shared?'پایان بازی':win?'بردی!':'باختی')+'</h2>'+
      m.players.map((p,i)=>'<div class="finishSeat">'+avatar(p.avatar,'fox')+'<b>'+fa((p.frame||'')+p.name)+(i===m.seat&&!m.shared?' (تو)':'')+'</b><span>'+(r.inactive===i?'غایب':r.inactive!=null?'بدون تغییر':!r.winners.length?'مساوی':r.winners.includes(i)?'برنده':'بازنده')+'</span></div>').join('')+
      '<p>'+esc(r.reason)+'</p>'+(r.receipt?'<p>'+fa(esc(r.receipt))+'</p>':'')+
      (r.delta!=null?'<p>تغییر رتبه '+fa(r.delta)+'</p>':'')+
      (win||m.shared?btn('brag','پز بده!'):'')+(r.replay&&!r.proposal?r.requested.includes(m.seat)?'<p>منتظر پاسخ بقیه</p>':btn('again','بازی دوباره','gold'):'')+btn('leave','بازگشت')+'</article>'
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
    if(key==='takeStock')key='draw'
    if(key.startsWith('board-'))return boards.action(key.slice(6))
    if(!m)return
    if(key==='chat'&&m.offline)return modal('بازیکن‌ها',m.players.map((p,i)=>'<div class="contact">'+avatar(p.avatar)+'<b>'+fa((p.frame||'')+p.name)+'</b></div>').join(''))
    if(key==='chat')return chat()
    if(key.startsWith('safety')){
      const i=Number(key.slice(6))
      return modal('گزارش '+name(i),row(reasons.map((r,j)=>act('report:'+i+':'+j,r)))+act('block:'+i,'مسدود کردن'))
    }
    if(/^(report|block):/.test(key)){
      const [op,i,j]=key.split(':')
      close()
      return send(op.toUpperCase(),{id:m.id,target:m.players[i].username,value:reasons[j]||''})
    }
    if(key.startsWith('say')){close();return send('QUICK',{id:m.id,value:phrases.concat(m.reactions||[])[Number(key.slice(3))]})}
    if(key==='arrange'||key==='defaultOrder'||(arranging&&key.startsWith('hand'))){
      if(key==='arrange'){arranging=!arranging;selected=null}
      else if(key==='defaultOrder'){manualOrder=[];selected=null}
      else {
        const i=Number(key.slice(4))
        if(selected==null)selected=i
        else {
          manualOrder=hand.map(id)
          ;[manualOrder[i],manualOrder[selected]]=[manualOrder[selected],manualOrder[i]]
          selected=null
        }
      }
      signature=null;draw();return
    }
    if(key.startsWith('filter')||key.startsWith('page')){
      if(key.startsWith('filter')){filter=key.slice(6);page=0}else page=Number(key.slice(4))
      selected=null;signature=null;draw();return
    }
    if(m.result||!connected||m.paused)return
    if(key==='raise'||key==='lower'){
      bid=Math.max(0,Math.min(s.moves.filter(x=>/^\d+$/.test(x.key)).length-1,bid+(key==='raise'?1:-1)))
      signature=null;draw();return
    }
    if(/^(yes|no|fine):/.test(key))return move(key)
    if(!enabled)return
    if(key.startsWith('hand')){
      const index=Number(key.slice(4))
      if(index===selected)return choose(index)
      selected=index
      root.querySelectorAll('.rack button').forEach(el=>lift(el,el.dataset.action==='desk:hand'+index))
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
  let release,previous=[],underlay=''
  function fly(from,to,c,delay=0,duration=310,flip=false,shrink=false,released=false){
    if(!from||!to||matchMedia('(prefers-reduced-motion: reduce)').matches)return
    const a=from.getBoundingClientRect?.()||from,b=to.getBoundingClientRect()
    const wrap=document.createElement('div')
    wrap.innerHTML=card(c)
    const el=wrap.firstChild
    el.classList.add('flying')
    const fine=!!s.fineTable
    const width=r=>Math.min(60,r.width||60)
    const start=fine&&!c?30:width(a),end=shrink?20:fine&&!c?30:width(b)
    el.style.setProperty('--w',start+'px')
    const origin=from.closest?.('[data-back]')
    el.dataset.back=origin?.dataset.back??m.players[displayedSeat]?.back??''
    document.body.append(el)
    const back=flip?el.cloneNode(false):null
    if(back){
      wrap.innerHTML=card()
      back.className=wrap.firstChild.className+' flying'
      back.innerHTML=wrap.firstChild.innerHTML
      document.body.append(back)
    }
    const x=r=>r.left+r.width/2,y=r=>r.top+r.height/2
    const frames=Array.from({length:25},(_,i)=>{
      const p=i/24,wave=document.documentElement.dataset.reduceMotion==="1"?0:Math.sin(p*Math.PI)
      const dx=x(a)+(x(b)-x(a))*p-start/2
      const dy=y(a)+(y(b)-y(a))*p-start*.71-wave*(fine?(released?0:flip?14:32):22)
      const size=(start+(end-start)*p+(fine?12*wave:0))/start*(fine?1:1+.09*wave)
      return {transform:'translate('+dx+'px,'+dy+'px) rotate('+wave*(fine?9:8)+'deg) scale('+size*(flip?Math.abs(1-2*p):1)+','+size+')',opacity:flip&&i<12?0:1}
    })
    const landing=to.matches('.held')?to:to.matches('.discard')?to.lastElementChild:to.matches('.held,.slot,.place,.reveal')&&to.querySelector('.paper')
    if(landing)landing.animate([{opacity:0},{opacity:0}],{duration:delay+duration})
    const options={duration,delay,fill:'backwards',easing:'cubic-bezier(.4,0,.2,1)'}
    function travel(node,steps){
      const animation=node.animate(steps,options)
      flights.add(animation)
      const finish=()=>{
        node.remove()
        if(flights.delete(animation))settleSkin()
      }
      animation.finished.then(finish,finish)
    }
    if(back)travel(back,frames.map(f=>({...f,opacity:1-f.opacity})))
    travel(el,frames)
  }
  function motion(old){
    const seatEl=i=>root.querySelector('[data-seat="'+i+'"]')
    const f=s.fineTable,t=f?.motion,mid=root.querySelector('.pot')
    const dropped=release&&release.id===m.id&&release.seq+1===m.seq&&performance.now()-release.time<3500?release.rect:null
    if(dropped)release=null
    if(t&&t.id!==lastMotion){
      sound(t.to!=null?'desk_play.wav':'desk_draw.wav')
      lastMotion=t.id
      const source=seatEl(t.actor)
      if(t.payers.length)t.payers.forEach((i,j)=>fly(seatEl(i)?.querySelector('.deck'),source?.querySelector('.deck'),null,j*822/t.payers.length,1028))
      else if(t.to!=null)fly(dropped||source?.querySelector('.deck'),root.querySelector('[data-action="desk:put'+t.to+'"]'),t.card,0,750,false,false,!!dropped)
      else if(t.card)fly(source?.querySelector('.deck'),source?.querySelector('.reveal')||source?.querySelector('.deck'),t.card,0,750,true)
    }
    const held=[...root.querySelectorAll('.held')]
    const priorHand=old?.scene.seven?.hand||(old?.scene.colors?.length?old.scene.colors:old?.scene.cards)||[]
    const deal=!old||old.aces||Boolean(s.khaj&&old.breakMillis&&!m.breakMillis&&hand.length>priorHand.length)
    const stock=root.querySelector('.stock .paper')||mid
    const discard=root.querySelector('.discard .paper:last-child')
    const last=old?.scene.seven?.top||old?.scene.top
    if(discard&&last){
      const under=id(last)!==id(s.seven?.top||s.top)?card(last).repeat(2):underlay
      if(under)discard.parentNode.innerHTML=under+card(s.seven?.top||s.top)
      underlay=under
    }else underlay=''
    const draft=root.querySelector('.draftFace')
    if(draft&&s.hokm?.draft?.first&&!old?.scene.hokm?.draft?.first&&!matchMedia('(prefers-reduced-motion: reduce)').matches){
      draft.insertAdjacentHTML('beforeend',card())
      draft.animate([{transform:'rotateY(180deg)'},{transform:'rotateY(0deg)'}],{duration:360,easing:'cubic-bezier(.4,0,.2,1)'})
    }
    if(deal&&mid){
      const counts=s.khaj?.counts||s.hokm?.counts||s.shelem?.counts||s.seven?.counts
      const delay=s.khaj&&old?(s.khaj.taken?.length?790:450):0
      held.forEach((node,i)=>fly(stock,node,hand[+node.dataset.action.slice(9)],delay+44*i,310,true))
      m.players.forEach((_,seat)=>{
        if(seat===m.seat||counts?.[seat]===0)return
        for(let i=0;i<3;i++)fly(stock,seatEl(seat),null,delay+i*130+seat*31,290,false,true)
      })
    }
    const collecting=previous.length&&!s.played.length&&old?.scene.played.length
    if(collecting)previous.forEach(({box,c})=>fly(box,seatEl(m.turn),c,0,330,false,true))
    if(!old||old.aces||old.seq===m.seq||m.result)return
    const g=s.seven?.gift,x=s.hokm?.exchange
    if(g&&g.id!==old.scene.seven?.gift?.id)fly(seatEl(g.from),seatEl(g.to),[g.to,g.from].includes(m.seat)?g.card:null,360,990)
    if(x){
      const a=seatEl(s.hokm.seats[x.collector]),b=seatEl(s.hokm.seats[x.debtor])
      fly(a,b,x.gave,0,800);fly(b,a,x.took,800,800)
      if([a,b].includes(seatEl(m.seat)))notify('وصول طلب · '+name(s.hokm.seats[x.collector])+' و '+name(s.hokm.seats[x.debtor]))
    }
    if(s.hokm?.draft?.picked!=null&&old.scene.hokm?.draft?.picked==null){
      const pick=s.hokm.seats[s.hokm.draft.picked]
      const mine=pick===m.seat
      const c=mine?s.hokm.draft.received:null
      const target=c&&root.querySelector('[data-action="desk:hand'+hand.findIndex(h=>id(h)===id(c))+'"]')
      fly(mid,target||seatEl(pick),c,170,570,!!c)
    }
    if(s.unoPenalty){
      const p=s.unoPenalty,mine=p.seat===m.seat
      for(let i=0;i<p.count;i++){
        const j=hand.length-p.count+i
        fly(stock,mine&&root.querySelector('[data-action="desk:hand'+j+'"]')||seatEl(p.seat),mine?hand[j]:null,(p.firstCardDelay||0)+i*(p.staggerMillis||100),530,mine)
      }
    }
    const top=s.top||s.seven?.top||s.khaj?.last
    const before=old.scene.top||old.scene.seven?.top||old.scene.khaj?.last
    if(top&&(!before||id(top)!==id(before)))fly(dropped||seatEl(old.turn),root.querySelector('.discard')||mid,top,0,dropped?175:310,old.turn!==m.seat)
    else if(s.played.length&&s.played.length!==old.scene.played.length)fly(dropped||seatEl(old.turn),root.querySelector('[data-play="'+(s.played.length-1)+'"]')||mid,s.played.at(-1),0,dropped?175:310)
    if(deal||!old||(!s.top&&!s.seven)||s.unoPenalty||g)return
    if(m.variant==='SEVEN_ZERO'&&top?.kind==='NUMBER'&&top.number===0&&(!before||id(top)!==id(before))){
      const step=s.text.includes('↺')?-1:1
      m.players.forEach((_,i)=>fly(seatEl(i),seatEl((i+step+m.players.length)%m.players.length),null,230,570))
      return
    }
    const debt=old.scene.seven?.debt||0
    if(debt&&!s.seven?.debt&&old.turn!==m.seat){
      for(let i=0;i<debt;i++)fly(stock,seatEl(old.turn),null,i*115,510)
      return
    }
    const added=hand.filter(c=>!priorHand.some(h=>id(h)===id(c))).slice(-12)
    added.forEach((c,i)=>fly(stock,root.querySelector('[data-action="desk:hand'+hand.indexOf(c)+'"]')||seatEl(m.seat),c,55*i,410,true))
    if(!added.length&&old.turn!==m.seat&&top&&before&&id(top)===id(before)&&!old.breakMillis&&!m.breakMillis)
      fly(stock,seatEl(old.turn),null,0,335)
  }
  // Same damped spring used by TouchCard. CSS handles the independent tilt.
  function lift(button,picked){
    if(button.classList.contains('picked')===picked)return
    const before=new DOMMatrixReadOnly(getComputedStyle(button).transform).m42
    button.classList.toggle('picked',picked)
    button.setAttribute('aria-pressed',String(picked))
    button.liftAnimation?.cancel()
    if(document.documentElement.dataset.reduceMotion==='1'||matchMedia('(prefers-reduced-motion: reduce)').matches)return
    const end=picked?-13:Number(button.dataset.rest)
    const w=Math.sqrt(document.documentElement.dataset.fastLift==='1'?1200:650)
    const z=.68,d=w*Math.sqrt(1-z*z)
    const frames=Array.from({length:25},(_,i)=>{
      const t=i/60
      const decay=Math.exp(-z*w*t)*(Math.cos(d*t)+z*w/d*Math.sin(d*t))
      return {transform:'translateY('+(end+(before-end)*decay)+'px)'}
    })
    button.liftAnimation=button.animate(frames,{duration:400})
  }
  function rack(){
    if(!hand.length)return ''
    const capacity=Math.max(2,Math.min(s.top?7:8,Math.floor((root.clientWidth-2)/(root.clientWidth<352&&!s.top?40:48))))
    const limit=s.top&&hand.length>2*capacity?Math.min(capacity,6):capacity
    const big=(s.top||s.seven)&&hand.length>limit*2
    const group=c=>c.suit||c.color||'wild'
    if(!big||!hand.some(c=>group(c)===filter))filter=''
    const pool=filter?hand.filter(c=>group(c)===filter):hand
    const last=big?Math.floor((pool.length-1)/(limit*2)):0
    page=Math.min(last,page)
    const visible=big?pool.slice(page*limit*2,(page+1)*limit*2):pool
    const columns=Math.max(1,Math.ceil(visible.length/Math.ceil(visible.length/limit))||1)
    const rows=[]
    for(let i=0;i<visible.length;i+=columns){
      rows.push('<div class="spread">'+visible.slice(i,i+columns).map(c=>
        act('hand'+hand.indexOf(c),card(c),'held '+(enabled&&legal(c).length?'legal ':'')+(selected===hand.indexOf(c)?'picked':''))).join('')+'</div>')
    }
    return '<div class="hint"><b>دست تو</b>'+act('arrange',arranging?'پایان':'چیدمان','plain')+(arranging&&manualOrder.length?act('defaultOrder','بازنشانی','plain'):'')+'<span>'+(arranging?'دو کارت رو بزن':enabled?'انتخاب کن و دوباره بزن یا بکش':'')+'</span></div>'+
      '<div class="rack cols'+columns+'">'+rows.join('')+'</div>'+
      (big?row(['',...new Set(hand.map(group))].map(x=>act('filter'+x,(x?suits[x]||colors[x]||'رنگ':'همه')+' '+fa(hand.filter(c=>!x||group(c)===x).length),filter===x?'chosen':''))):'')+
      (last?row([page?act('page'+(page-1),'قبلی'):'',fa(page+1)+' از '+fa(last+1),page<last?act('page'+(page+1),'بعدی'):'']):'')
  }
  function revealHakem(el){
    const winner=m.aces.at(-1).index
    el.innerHTML='<section class="desk HOKM opening"><strong>👑</strong><h2>کی حاکم می‌شه؟</h2>'+
      '<small>کارت‌ها رو می‌کنیم · اولین آس، حاکم</small><div class="aceRow">'+
      m.players.map((_,i)=>'<div><div class="acePile">'+card()+'</div><b>'+name(i)+'</b></div>').join('')+
      '</div><p role="status">داریم کارت می‌دیم…</p>'+btn('resign','پایان بازی','plain')+'</section>'
    const row=el.querySelector('.aceRow')
    m.aces.forEach((c,j)=>setTimeout(()=>{
      if(!row.isConnected)return
      const slot=row.children[c.index]
      const pile=slot.firstElementChild
      pile.querySelector('.back')?.remove()
      if(pile.children.length===4)pile.firstElementChild.remove()
      for(const previous of pile.children)previous.getAnimations().forEach(a=>a.cancel())
      pile.insertAdjacentHTML('beforeend',card(c))
      if(document.documentElement.dataset.reduceMotion!=='1'&&!matchMedia('(prefers-reduced-motion: reduce)').matches){
        // Compose medium-bouncy spring, damping .5, stiffness 1500, initial scale .4.
        const frames=Array.from({length:21},(_,i)=>{
          const x=Math.sqrt(1500)*i/60,y=x*Math.sqrt(.75)
          const scale=i===20?1:1-.6*Math.exp(-x/2)*(Math.cos(y)+Math.sin(y)/Math.sqrt(3))
          return {opacity:Math.min(1,scale),transform:'scale('+scale+')'}
        })
        pile.lastElementChild.animate(frames,1000/3)
      }
      if(c.rank==='ACE'){
        slot.classList.add('crowned')
        row.nextElementSibling.innerHTML=name(winner)+' آس آورد · حاکم شد 👑'
      }
    },500+j*170))
  }
  function render(el,match,title,ready,busy){
    const old=m?.id===match.id?m:null
    root=el;m=match;s=m.scene;connected=ready
    if(!old){
      flights.clear()
      displayedSeat=targetSeat=m.appearanceSeat??m.turn
    }else if(!m.breakMillis&&!m.paused&&!s.fineTable?.ballot){
      targetSeat=m.appearanceSeat??m.turn
    }
    if(m.aces){enabled=false;signature=null;return revealHakem(el)}
    if(['NAMES','MAFIA','SPY','INFILTRATOR'].includes(m.game)){
      enabled=false
      signature=null
      return party.render(el,m,ready,busy,banner(title),caption(),title)
    }
    party.reset()
    const f=s.fineTable, turn=m.id+'-'+m.seq
    if(turn!==lastTurn){selected=null;bid=0;lastTurn=turn;options=[]}
    const key=JSON.stringify([turn,m.turn,targetSeat,s,m.chat,m.result,m.paused,ready,busy,!!m.breakMillis,m.breakMillis>2000&&!!f])
    const timer=m.result||m.offline&&!m.breakMillis?'':m.breakMillis&&!m.paused?fa(Math.ceil(m.breakMillis/1000))+' ثانیه مکث':f&&!f.ballot&&!m.paused?'':fa(m.seconds)+' ثانیه'
    if(key===signature){
      if(s.bg&&m.clocks?.length)el.querySelectorAll('.boardSeats [data-clock]').forEach((node,i)=>{
        const left=m.clocks[i]
        node.textContent=fa(Math.floor(left/60)+':'+String(left%60).padStart(2,'0'))
      })
      el.querySelector('time').textContent=timer
      const bar=el.querySelector('progress')
      if(bar)bar.value=m.seconds
      return
    }
    signature=key
    enabled=ready&&!busy&&!m.result&&!m.paused&&!m.breakMillis&&m.seat===m.turn
    hand=s.seven?.hand||(s.colors.length?s.colors:s.cards)
    if(s.hokm||s.shelem){
      const order=[trump(),...Object.keys(suits)]
      const weight=c=>order.indexOf(c.suit)*15-(rank(c)===1?14:rank(c))
      hand=[...hand].sort((a,b)=>weight(a)-weight(b))
    }
    if(document.documentElement.dataset.byRank==='1'&&hand.every(c=>c.suit&&c.rank)){
      const order=Object.keys(suits)
      hand=[...hand].sort((a,b)=>rank(a)-rank(b)||order.indexOf(a.suit)-order.indexOf(b.suit))
    }
    if(!old||old.seat!==m.seat){manualOrder=[];arranging=false}
    if(old?.turn!==m.turn)arranging=false
    if(manualOrder.length)hand=[...hand].sort((a,b)=>(manualOrder.indexOf(id(a))+1||Infinity)-(manualOrder.indexOf(id(b))+1||Infinity))
    if(!old){page=0;filter=''}
    if(old&&s.top&&hand.length>old.scene.colors.length){page=Number.MAX_SAFE_INTEGER;filter=''}
    if(enabled&&s.moves.length===1&&s.moves[0].key==='penaltyDraw'){
      queueMicrotask(()=>{if(enabled&&turn===lastTurn)move('penaltyDraw')})
    }
    const isBoard=!!(s.bg||s.ludo)
    if(!isBoard&&!f&&!m.result){
      if(!old||old.aces)sound('desk_shuffle.wav')
      else if(old.seq!==m.seq)sound(hand.length>(old.scene.seven?.hand||((old.scene.colors||[]).length?old.scene.colors:old.scene.cards)||[]).length?'desk_draw.wav':'desk_play.wav')
    }
    const report=summary()
    if(!old?.result&&m.result?.winners.includes(m.seat))celebrate()
    const prior=el.querySelector('.controls')
    const previousPanel=m.game==='SHELEM'&&prior?.childElementCount?prior.cloneNode(true):null
    const firstReport=report&&!el.querySelector('.handReport')
    const scroll=el.querySelector('.rack')?.scrollTop||0
    const remaining=m.missed?Math.min(m.turnSeconds||30,20):m.turnSeconds||30
    previous=old?[...el.querySelectorAll('[data-play]')].map(e=>({c:old.scene.played[+e.dataset.play],box:e.getBoundingClientRect()})).filter(x=>x.c):[]
    el.innerHTML='<section class="desk '+m.game+(m.offline?' practice':'')+'">'+banner(title)+(isBoard&&!m.result?boards.players(m):'')+
      '<div class="turnline"><b>'+(m.result?'پایان بازی':caption())+(m.automatic!=null?'<br>کامپیوتر به‌جای '+name(m.automatic)+' بازی کرد':'')+'</b><time>'+timer+'</time></div>'+
      (!m.offline&&!m.result&&(!f||m.paused)?'<progress value="'+m.seconds+'" max="'+(m.paused?60:remaining)+'"></progress>':'')+
      (m.result?result(m.result):isBoard?'':'<p>'+headline()+'</p>')+
      (report?'<article class="handReport">'+(s.khaj?'<div class="scoreFan">'+card()+card()+card({rank:'SEVEN',suit:'CLUBS'})+'</div><h2>پایان دست '+fa(Math.max(1,s.khaj.round-1))+'</h2>':'')+report+'</article>':'')+
      (m.result?'':(isBoard?boards.layout(m):(f?fineTable(f):table())+'<div class="controls">'+controls()+'</div>'+rack())+
        '<div class="bottom">'+(m.offline?'':act('chat',esc(m.chat.at(-1)||'یه چیزی بگو…'),'plain'))+btn('resign',m.offline?'پایان بازی':'تسلیم','plain')+'</div>')+'</section>'
    const rows=el.querySelectorAll('.spread')
    for(const row of rows){
      const buttons=[...row.querySelectorAll('.held')]
      buttons.forEach((button,i)=>{
        const offset=rows.length===1?i-(buttons.length-1)/2:0
        button.dataset.rest=String(offset*offset*.68)
        button.style.setProperty('--rest',button.dataset.rest+'px')
        button.style.setProperty('--tilt',offset*1.6+'deg')
        button.setAttribute('aria-pressed',String(button.classList.contains('picked')))
        button.classList.toggle('dim',enabled&&!button.classList.contains('legal')&&!arranging)
      })
    }
    const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
    const panel=el.querySelector('.controls')
    if(!reduced&&panel&&m.game==='SHELEM'&&previousPanel?.textContent!==panel.textContent){
      panel.animate([{opacity:0},{opacity:1}],220)
      if(previousPanel){
        previousPanel.inert=true
        previousPanel.classList.add('outgoing')
        panel.after(previousPanel)
        previousPanel.animate([{opacity:1},{opacity:0}],160).finished.finally(()=>previousPanel.remove())
      }
    }
    const reportEl=el.querySelector('.handReport')
    if(reportEl&&s.khaj&&firstReport&&!reduced){
      reportEl.classList.add('counting')
      const totals=[]
      for(const row of reportEl.querySelectorAll('p')){
        for(const node of row.childNodes)if(node.nodeType===3&&/[۰-۹]/.test(node.data))totals.push([node,node.data])
      }
      const start=performance.now()
      const count=now=>{
        if(!reportEl.isConnected)return
        const progress=Math.min(1,Math.max(0,((now-start)/1450-.38)/.62))
        for(const [node,value] of totals)node.data=progress===1?value:value.replace(/[۰-۹]+/g,n=>fa(Math.round(progress*Number(n.replace(/[۰-۹]/g,c=>c.charCodeAt(0)-1776)))))
        if(progress<1)requestAnimationFrame(count)
      }
      count(start)
    }
    fineObserver.disconnect()
    const floor=el.querySelector('.khaj .chips')
    if(floor){
      const n=floor.children.length
      if(!n)floor.textContent=s.khaj.sur?'سور! ‎+۵':'زمین خالیه'
      const fit=()=>{
        const felt=floor.closest('.felt'),team=m.players.length===4
        const feltStyle=getComputedStyle(felt,'::before')
        const w=Math.min(floor.parentNode.clientWidth,felt.clientWidth*(team?.55:.85),parseFloat(feltStyle.width)*.78)
        const h=Math.max(72,Math.min(parseFloat(feltStyle.height)*.54,
          felt.clientHeight-felt.querySelector('.chairs').offsetHeight-felt.querySelector(':scope > .chair').offsetHeight-58))
        let columns=1,best=0
        for(let i=1;i<=Math.min(n,7);i++){
          const size=Math.min(w/i,h/(Math.ceil(n/i)*1.42))
          if(size>best){columns=i;best=size}
        }
        const rows=Math.max(1,Math.ceil(n/columns))
        const size=Math.max(14,Math.min(61,(w-4*(columns-1))/columns,(h-4*(rows-1))/(1.42*rows)))
        floor.style.setProperty('--w',size+'px')
        floor.style.width=(size*columns+4*(columns-1)+.1)+'px'
      }
      fit()
      fineObserver.observe(floor.closest('.felt'))
      floor.closest('.felt').fitFloor=fit
    }
    const fine=el.querySelector('.fine')
    if(fine){fitFine(fine);fineObserver.observe(fine)}
    const rackEl=el.querySelector('.rack')
    if(rackEl){
      const cols=rackEl.querySelector('.spread')?.children.length||1
      rackEl.style.setProperty('--cols',cols)
      rackEl.scrollTop=scroll
    }
    const dealLabel=el.querySelector('.deal')
    if(dealLabel){
      const k=s.khaj
      el.querySelector('.felt>.chair>div').append(dealLabel)
      if(!reduced&&(!old||old.scene.khaj?.stock!==k.stock||old.scene.khaj?.round!==k.round)){
        const last=k.stock===0,duration=last?3400:1500
        const notice=dealLabel.cloneNode(true)
        notice.className='dealNotice'
        el.querySelector('.felt').append(notice)
        const hidden={opacity:0,transform:'translateY(-80%) scale(.8)'}
        const visible={opacity:1,transform:'none'}
        notice.animate([hidden,{...visible,offset:(last?480:210)/duration},
          ...(last?[{transform:'scale(1.09)',offset:700/duration},{...visible,offset:920/duration}]:[]),
          {...visible,offset:1-240/duration},hidden],
          {duration,easing:'linear'}).finished.then(()=>notice.remove(),()=>notice.remove())
      }
    }
    if(isBoard&&!m.result)boards.mount(el,m,old,enabled)
    else {boards.reset();if(!m.result)motion(old);settleSkin()}
  }
  document.addEventListener('pointerdown',e=>{
    if(arranging || !enabled || !e.isPrimary || e.button!==0)return
    const source=e.target.closest('.held.legal,.stack.active .deck')
    if(!source || (s.fineTable&&!s.fineTable.drawn))return
    drag={source,x:e.clientX,y:e.clientY,turn:lastTurn}
  })
  document.addEventListener('pointermove',e=>{
    if(!drag||!e.isPrimary)return
    if(!drag.el&&Math.hypot(e.clientX-drag.x,e.clientY-drag.y)<10)return
    if(!drag.el){
      root.querySelector('.pot')?.classList.add('drop')
      drag.face=drag.source.querySelector('.reveal .paper')||drag.source.querySelector('.paper:last-child')
      if(!drag.face){drag=null;return}
      drag.el=drag.face.cloneNode(true)
      drag.face.style.visibility='hidden'
      drag.el.classList.add('flying')
      document.body.append(drag.el)
    }
    const width=s.fineTable?60:drag.source.offsetWidth
    drag.el.style.setProperty('--w',width+'px')
    drag.el.style.transform='translate('+(e.clientX-width/2)+'px,'+(e.clientY-width*.71)+'px)'+(s.fineTable?'':' rotate(5deg) scale(1.09)')
    if(s.fineTable){
      const target=document.elementFromPoint(e.clientX,e.clientY)?.closest('.slot')
      root.querySelector('.slot.hovering')?.classList.remove('hovering')
      target?.classList.add('hovering')
    }
  })
  function end(e){
    const d=drag
    drag=null
    if(!d?.el)return
    root.querySelector('.pot')?.classList.remove('drop')
    root.querySelector('.slot.hovering')?.classList.remove('hovering')
    const rect=d.el.getBoundingClientRect()
    d.face.style.removeProperty('visibility')
    d.el.remove()
    if(!enabled||lastTurn!==d.turn)return
    if(e.type==='pointercancel'){
      if(!s.fineTable)fly(rect,d.source,hand[+d.source.dataset.action.slice(9)],0,210)
      return
    }
    document.addEventListener('click',ev=>ev.stopImmediatePropagation(),{capture:true,once:true,signal:clickGuard()})
    release={id:m.id,seq:m.seq,time:performance.now(),rect}
    const dest=document.elementFromPoint(e.clientX,e.clientY)
    if(s.fineTable){
      const slot=dest?.closest('.slot')
      if(slot)action(slot.dataset.action.slice(5))
      else release=null
    }else if(dest?.closest('.felt')){
      selected=Number(d.source.dataset.action.slice(9))
      choose(selected)
    }else{
      release=null
      fly(rect,d.source,hand[+d.source.dataset.action.slice(9)],0,210)
    }
  }
  function clickGuard(){
    const controller=new AbortController()
    setTimeout(()=>controller.abort(),150)
    return controller.signal
  }
  document.addEventListener('pointerup',end)
  document.addEventListener('pointercancel',end)
  return {render,action,reset(){flights.clear();fineObserver.disconnect();party.reset();boards.reset();if(m){cleanMotion();drag=null;hand=null;s=null;options=[]}m=null;enabled=false;signature=lastMotion=null}}
}
