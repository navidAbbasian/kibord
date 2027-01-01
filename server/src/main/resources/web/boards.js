function boardPaint(base,clay,comic,retro=base,classic=base){
 const style=document.documentElement.dataset.style
 return style==='clay'?clay:style==='comic'?comic:style==='retro'?retro:style==='classic'?classic:base
}
import {sound} from './feel.js'
// The server supplies absolute points and legal actions. Canvas space is always LTR.
const colors=['RED','GREEN','YELLOW','BLUE']
const paints=['#e8505b','#3fb37a','#f4b53a','#4c8df5']
const digits=v=>String(v).replace(/\d/g,d=>'۰۱۲۳۴۵۶۷۸۹'[d])
const hex=data=>Array.from(new Uint8Array(data),b=>b.toString(16).padStart(2,'0')).join('')
const sha=async value=>crypto.subtle.digest('SHA-256',new TextEncoder().encode(value))
export const rollNonce=()=>hex(crypto.getRandomValues(new Uint8Array(24)))
export async function verifyRoll(next,old,nonce){
  const scene=next?.scene,proof=scene?.proof
  if(!proof||old?.id===next.id&&old.scene.proof?.commitment===proof.commitment)return true
  if(old?.id===next.id && next.seq===old.seq+1){
    if(old.scene.commitment!==proof.commitment || nonce&&nonce!==proof.nonce)return false
  }
  if(hex(await sha(proof.reveal))!==proof.commitment)return false
  const dice=[]
  for(let n=0;dice.length<proof.dice.length;n++){
    const block=await sha('kibord-roll-v1|'+proof.reveal+'|'+proof.nonce+'|'+n)
    for(const v of new Uint8Array(block))if(v<252)dice.push(1+v%6)
  }
  return proof.dice.length===(scene.bg?2:1)&&proof.dice.every((v,i)=>dice[i]===v)
}

function surface(canvas,w,h){
  const scale=Math.min(3,devicePixelRatio||1)
  const width=Math.round(canvas.clientWidth*scale)
  if(canvas.width!==width){canvas.width=width;canvas.height=Math.round(width*h/w)}
  const ctx=canvas.getContext('2d')
  ctx.setTransform(canvas.width/w,0,0,canvas.height/h,0,0)
  ctx.clearRect(0,0,w,h)
  function paint(fill,line,stroke){
    if(fill){ctx.fillStyle=fill;ctx.fill()}
    if(line){ctx.strokeStyle=line;ctx.lineWidth=stroke;ctx.stroke()}
  }
  function box(x,y,a,b,r,...ink){
    ctx.beginPath()
    if(ctx.roundRect)ctx.roundRect(x,y,a,b,r)
    else ctx.rect(x,y,a,b)
    paint(...ink)
  }
  function dot(x,y,r,...ink){
    ctx.beginPath();ctx.arc(x,y,r,0,2*Math.PI);paint(...ink)
  }
  function path(points,...ink){
    ctx.beginPath();ctx.moveTo(...points[0]);points.slice(1).forEach(p=>ctx.lineTo(...p))
    ctx.closePath();paint(...ink)
  }
  function text(value,x,y,size,color){
    ctx.font='bold '+size+'px v,sans-serif';ctx.fillStyle=color
    ctx.textAlign='center';ctx.textBaseline='middle'
    if(canvas.classList.contains('blackView')){
      ctx.save();ctx.translate(x,y);ctx.rotate(Math.PI);ctx.fillText(digits(value),0,0);ctx.restore()
    }else ctx.fillText(digits(value),x,y)
  }
  function shade(x,y,height,...tones){
    const g=ctx.createLinearGradient(x,y,x,y+height)
    tones.forEach((v,i)=>g.addColorStop(i/(tones.length-1),v));return g
  }
  return {ctx,box,dot,path,text,shade}
}
// Compose FastOutSlowInEasing and Spring.StiffnessMedium (unit mass).
function rollProgress(t){
  if(t<=0||t>=1)return t
  let low=0,high=1
  for(let i=0;i<14;i++){
    const u=(low+high)/2
    if(u*(1.2+u*(-1.8+1.6*u))<t)low=u
    else high=u
  }
  const u=(low+high)/2
  return u*u*(3-2*u)
}
function landingScale(ms,ludo){
  if(ms<0||ms>600)return 1
  const w=Math.sqrt(1500),z=ludo?.36:.38,a=w*z,b=w*Math.sqrt(1-z*z),t=ms/1000
  return 1+(ludo?.2:.15)*Math.exp(-a*t)*(Math.cos(b*t)+a/b*Math.sin(b*t))
}
function pieceRelief(ctx,x,y,r){
  const style=document.documentElement.dataset.style
  if(style==='retro'||style==='classic'){
    ctx.save()
    ctx.beginPath();ctx.arc(x,y,r,0,Math.PI*2)
    ctx.strokeStyle=style==='retro'?'#3f2019':'#d0baff';ctx.lineWidth=r*.14;ctx.stroke()
    ctx.beginPath()
    if(style==='retro'){
      ctx.arc(x,y,r*.77,0,Math.PI*2);ctx.strokeStyle='#ffb13be6';ctx.lineWidth=r*.075;ctx.stroke()
    }else{
      ctx.ellipse(x-r*.02,y-r*.47,r*.56,r*.22,0,0,Math.PI*2);ctx.fillStyle='#ffffff6e';ctx.fill()
    }
    ctx.restore();return
  }
  if(style!=='comic'&&style!=='clay')return
  ctx.save()
  const comic=style==='comic'
  ctx.beginPath();ctx.arc(x,y,r,0,Math.PI*2)
  if(comic){
    ctx.strokeStyle='#05152b';ctx.lineWidth=r*.14;ctx.stroke()
  }else{
    const g=ctx.createRadialGradient(x,y,.5*r,x,y,r)
    g.addColorStop(0,'#51231000');g.addColorStop(.7,'#51231019');g.addColorStop(1,'#5123107a')
    ctx.fillStyle=g;ctx.fill()
  }
  ctx.beginPath();ctx.arc(x,y,r*.79,comic?.31:3.61,comic?1.45:4.45)
  ctx.strokeStyle=comic?'#05152b':'#ffffffae';ctx.lineCap='round'
  ctx.lineWidth=r*(comic?.19:.115);ctx.stroke();ctx.restore()
}
function die(d,x,y,size,value,elapsed,angle=0,used=false,ludo=false,glow=''){
  const {ctx,box,dot,text,shade}=d
  const duration=ludo?620:650
  const t=Math.min(1,elapsed/duration), p=rollProgress(t)
  const bounce=elapsed-duration
  const scale=(ludo?.74+.26*p:.72+.28*p)*landingScale(bounce,ludo)
  const flashUntil=duration*(ludo?.536:.52)
  const face=t<1?1+(Math.floor(Math.min(elapsed,flashUntil)/(ludo?65:70))*5+(angle<0?2:0))%6:value
  ctx.save()
  ctx.translate(x,y-Math.sin(p*Math.PI)*(ludo?30:20))
  ctx.rotate((angle+(angle>0?-1:1)*540*(1-p)**2)*Math.PI/180)
  ctx.scale(scale,scale*(ludo?Math.cos((1-p)*Math.PI*5/3):1))
  if(used&&t===1)ctx.globalAlpha=.42
  const r=size/2
  if(glow){ctx.shadowColor=glow;ctx.shadowBlur=14}
  box(-r,-r+size*.09,size,size,r*.32,'#0004')
  box(-r,-r,size,size,r*.32,shade(0,-r,size,'#fffefa',({trimAmber:'#ffd681',trimIce:'#91eafa'})[ctx.canvas.dataset.trim]||boardPaint(ludo?'#e1ddcd':'#f6dfb4','#ffdba8','#ffd12b','#ffe3ab','#e6d7ff')),boardPaint('#b9a784','#99532f','#05152b'),size*.022)
  ctx.shadowBlur=0
  const style=document.documentElement.dataset.style
  if(style==='clay'){
    const light=ctx.createLinearGradient(0,-r,0,r)
    light.addColorStop(0,'#ffffffcc');light.addColorStop(.26,'#ffffff00')
    light.addColorStop(.74,'#51231000');light.addColorStop(1,'#5123107a')
    box(-r,-r,size,size,r*.32,light)
    ctx.save();ctx.beginPath();ctx.arc(-.54*r,-.54*r,.32*r,3.28,4.5)
    ctx.lineWidth=size*.05;ctx.strokeStyle='#ffffffda';ctx.lineCap='round';ctx.stroke();ctx.restore()
  }else if(style==='comic'){
    box(-r,-r,size,size,r*.32,null,'#05152b',size*.058)
    ctx.save();ctx.strokeStyle='#05152b88';ctx.lineWidth=size*.023;ctx.beginPath()
    for(let i=0;i<6;i++){
      ctx.moveTo(size*(-.17+i*.09),size*.44);ctx.lineTo(size*(-.11+i*.09),size*.38)
    }
    ctx.stroke();ctx.restore()
  }
  if(style==='retro'){
    box(-r,-r,size,size,r*.32,null,'#4c281a',size*.05)
    ;['#cc4521','#ffac2b','#167466'].forEach((color,i)=>box(size*(-.26+i*.17),size*.39,size*.17,size*.05,0,color))
  }else if(style==='classic'){
    box(-r,-r,size,size,r*.32,null,shade(0,-r,size,'#fff','#b49aff','#f496ef'),size*.055)
    box(-size*.38,-size*.425,size*.70,size*.15,size*.07,'#ffffff6b')
  }
  if(!face)text('؟',0,0,size*.58,glow)
  else {
    const pip=(a,b)=>{
      const x=a*size*.26,y=b*size*.26
      if(style==='clay'){
        dot(x,y+size*.02,size*.1,'#ffffffdc')
        dot(x,y-size*.01,size*.096,'#51231075')
      }
      dot(x,y,size*.082,boardPaint(ludo?'#313744':'#472916','#542b1b','#05152b','#4c281a','#402478'))
    }
    if(face%2)pip(0,0)
    if(face>1){pip(-1,-1);pip(1,1)}
    if(face>3){pip(-1,1);pip(1,-1)}
    if(face===6){pip(-1,0);pip(1,0)}
  }
  ctx.restore()
}

const W=360,H=W/.847,top=H*.082,bottom=H-top,col=W*.894/12
const column=i=>W*.018+i*col+(i>=6?W*.07:0)
function cubeY(c){return c.cubeOwner==='WHITE'?bottom-22:c.cubeOwner==='BLACK'?top+22:H/2}
function bgHit(x,y,s){
  if(s.bg.rules.usesCube&&Math.abs(x-180)<21&&Math.abs(y-cubeY(s.cube))<21&&s.moves.some(a=>a.key==='double'))return 'double'
  if(y<top||y>bottom)return x>255?(s.moves.some(a=>a.from===25)?25:0):null
  if(Math.abs(x-180)<=12.6)return 25
  for(let i=0;i<12;i++)if(x>=column(i)&&x<column(i)+col)return y<H/2?13+i:12-i
  return null
}
function boardTone(canvas){
  return ({trimAmber:'#ffd681',trimIce:'#91eafa'})[canvas.dataset.trim]
}
function backgammon(canvas,s,selected,elapsed,showRoll){
  const b=s.bg,c=s.cube
  const d=surface(canvas,W,H),{box,dot,text,shade,path,ctx}=d
  const gold=boardPaint('#ffda8b','#ffbd62','#ffcf17','#d8b060','#ffcd9e'),glow='#00e6ff'
  box(1,1,W-2,H-2,6,boardPaint('#193f3b','#8e4a25','#05152b','#4a3427','#50387a'),boardTone(canvas)||boardPaint('#457d72','#e6a869','#ffcf17','#6a4c39','#a086ca'),1.5)
  box(6.48,top,W-12.96,bottom-top,1,shade(0,top,bottom-top,boardPaint('#c5975b','#e8ae69','#f69d38','#c98a45','#b695c8'),boardPaint('#e2b779','#f9d099','#ffd15c','#d9a35d','#ddc1db')))
  box(167.4,top,25.2,bottom-top,0,boardPaint('#133531','#794223','#05152b','#3e2b1f','#382453'))
  function piece(x,y,white,n=0,ring=0){
    const r=col*.42
    const g=ctx.createRadialGradient(x-4,y-5,0,x,y,r)
    g.addColorStop(0,white?'#fff':'#484848');g.addColorStop(1,white?'#dedede':'#181818')
    dot(x,y+1.6,r,'#0005');dot(x,y,r,g,white?'#ccc':'#444',.8)
    dot(x,y,r*.62,null,boardTone(canvas)||(white?'#cfcfcf':'#444'),1.2)
    pieceRelief(ctx,x,y,r)
    if(n>0)text(n,x,y,12,white?'#222':'white')
    if(ring)dot(x,y,r+2,null,glow,ring)
  }
  const sources=new Set(s.moves.map(a=>a.from))
  const dest=new Set(s.moves.filter(a=>a.from===selected).map(a=>a.to))
  for(let i=0;i<24;i++){
    const upper=i>=12,j=upper?i-12:11-i,x=column(j),y=upper?top:bottom,dir=upper?1:-1
    const end=y+dir*(bottom-top)*.44, shadePoint=(j%2===0)===upper?boardPaint('#155e58','#146354','#e51d3f','#8e5a2b','#624289'):boardPaint('#f6e1b8','#fff0cd','#fff3d5','#e9c98f','#f8e3e5')
    path([[x,y],[x+col,y],[x+col/2,end]],dest.has(i+1)?glow:shadePoint)
    if(document.documentElement.dataset.style==='clay'){
      const side=ctx.createLinearGradient(x,0,x+col,0)
      side.addColorStop(0,'#ffffff80');side.addColorStop(.42,'#ffffff00')
      side.addColorStop(.65,'#51240e00');side.addColorStop(1,'#51240e77')
      path([[x,y],[x+col,y],[x+col/2,end]],side)
    }else if(['comic','retro','classic'].includes(document.documentElement.dataset.style)){
      path([[x,y],[x+col,y],[x+col/2,end]],null,boardPaint(null,null,'#05152b','#502817','#fff4ffa0'),col*.05)
    }
    dot(x+col/2,end,2.7,dest.has(i+1)?glow:shadePoint)
    if(dest.has(i+1))dot(x+col/2,end-dir*13,6,glow,'#09284a',2)
  }
  b.points.forEach(({owner,count},i)=>{
    const up=i>=12,x=column(up?i-12:11-i)+col/2
    for(let n=0;n<Math.min(count,5);n++){
      const last=n===Math.min(count,5)-1
      piece(x,(up?top:bottom)+(up?1:-1)*col*.42*(1+n*1.84),owner==='WHITE',last&&count>5?count:0,
        last?(selected===i+1?3.5:sources.has(i+1)?2.4:0):0)
    }
  })
  for(const white of [false,true]){
    const side=white?'White':'Black',y=white?H-top/2:top/2,turn=side.toUpperCase()===b.turn
    const bar=b['bar'+side],outside=b['offBoard'+side],tray=outside+b['borneOff'+side]
    const pip=b.points.reduce((v,p,i)=>v+(p.owner===side.toUpperCase()?p.count*(white?i+1:24-i):0),25*(bar+outside))
    box(18,y-11,42,22,11,boardPaint('#10282b','#513529','#071c38','#1c1816','#2d2141'));text(pip,39,y,13,'white')
    const highlight=turn&&(dest.has(0)||outside&&sources.has(25))
    box(267,y-12,84,24,3,boardPaint('#082123','#48271b','#030e24','#1e1714','#291b43'),highlight?glow:null,2)
    if(tray){
      for(let j=0;j<tray;j++)box(270+j*4,y-9,3,18,1,white?'#eee':'#545454')
      text(tray,340,y,12,'white')
    }
    const hy=H*(white?.765:.235)
    box(175,hy-12,10,24,2,shade(0,hy-12,24,gold,'#a88338'))
    dot(180,hy-7,1.3,'#73551f');dot(180,hy+7,1.3,'#73551f')
    for(let i=0;i<Math.min(bar,3);i++)piece(180,H/2+(white?1:-1)*(29+i*21),white,i===2&&bar>3?bar:0,turn&&selected===25?2:0)
  }
  if(b.rules.usesCube){
    const y=cubeY(c),can=s.moves.some(a=>a.key==='double')
    box(169,y-11,22,22,4,'#1a1512',can||c.crawford?gold:'#846346',can?2:1)
    text(c.cubeValue===1?64:c.cubeValue,180,y,12,gold)
    if(c.crawford)text('کرافورد',180,y+20,10,gold)
  }
  const tied=b.openingDieWhite&&b.openingDieBlack
  const values=tied?[b.openingDieWhite,b.openingDieBlack]:b.dice.length?b.dice:b.phase==='ROLLING'?s.proof?.dice||[]:[]
  const faces=showRoll?[]:values.slice(0,2)
  const right=(b.turn==='WHITE')===!!b.dice.length
  const pool=[...b.remainingDice]
  faces.forEach((v,i)=>{
    const idx=pool.indexOf(v)
    if(idx>=0)pool.splice(idx,1)
    const x=tied?(i?87:273):(right?273:87)+(i%2?1:-1)*W*.058
    const y=H*(tied?.5+(i?-1:1)*(.07+.31*(1-rollProgress(Math.min(1,elapsed/650)))):[.482,.544][i])
    die(d,x,y,35,v,elapsed,i%2?12:-8,b.phase==='MOVING'&&idx<0)
  })
}

const unit=24
function rotate([x,y],n){
  for(let i=0;i<n;i++)[x,y]=[15-y,x]
  return [x,y]
}
const quarter=[[1,6],[2,6],[3,6],[4,6],[5,6],[6,5],[6,4],[6,3],[6,2],[6,1],[6,0],[7,0],[8,0]]
const track=colors.flatMap((_,i)=>quarter.map(([x,y])=>rotate([x+.5,y+.5],i)))
function position(i,k,step){
  if(step<0)return [(i===1||i===2?9:0)+2+2*(k%2),(i>=2?9:0)+2+2*Math.floor(k/2)]
  if(step<=50)return track[(step+i*13)%52]
  if(step<56)return rotate([1.5+step-51,7.5],i)
  const offset=(k-1.5)*.4
  return rotate([6.6,7.5+(i===1||i===2?-offset:offset)],i)
}
function ludoSurface(canvas,g){
  const d=surface(canvas,360,360),{ctx,box,dot,path,shade}=d
  ctx.save();ctx.scale(unit,unit)
  box(.06,.06,14.88,14.88,.65,shade(0,0,15,boardPaint('#fffdf6','#fff7e7','#fff3d8','#fbf5e8','#fff9ff'),boardPaint('#f4eedc','#f3d9ba','#ffda75','#efe5d0','#ede4ff')),boardPaint('#135553','#086257','#05152b','#5b4636','#5a3f85'),.12)
  const cell=([x,y],color)=>{
    box(x-.46,y-.46,.92,.92,.18,color,boardPaint('#8ea9a48c','#b387608c','#0b2b4d8c','#723a20','#beadff'),.045)
    if(document.documentElement.dataset.style==='clay'){
      const glaze=ctx.createLinearGradient(0,y-.46,0,y+.46)
      glaze.addColorStop(0,'#ffffffaa');glaze.addColorStop(.22,'#ffffff00')
      glaze.addColorStop(.66,'#5c301400');glaze.addColorStop(1,'#5c301466')
      box(x-.46,y-.46,.92,.92,.18,glaze)
    }
    if(color!=='white')box(x-.46,y-.46,.92,.92,.18,'#ffffff25')
  }
  track.forEach((p,i)=>{
    const start=i%13===0
    cell(p,start?paints[i/13]:'white')
    if(!start)return
    const [x,y]=p
    ctx.save();ctx.translate(x,y);ctx.rotate(i/13*Math.PI/2)
    if(g.rules.safeStartSquares)path(Array.from({length:10},(_,k)=>{
      const r=k%2?.14:.32,t=k*Math.PI/5
      return [r*Math.sin(t),-r*Math.cos(t)]
    }),'white')
    else path([[-.24,-.26],[.26,0],[-.24,.26]],'white')
    ctx.restore()
  })
  paints.forEach((color,i)=>{
    const x=i===1||i===2?9:0,y=i>=2?9:0
    const active=g.seats[i].kind!=='EMPTY'
    ctx.save()
    if(!active)ctx.globalAlpha=.31
    box(x+.1,y+.1,5.8,5.8,.7,color)
    box(x+.1,y+.1,5.8,5.8,.7,shade(0,y,6,'#ffffff22','#00000019'))
    box(x+1,y+1,4,4,.55,'#ffffffeb')
    for(let k=0;k<4;k++)dot(...position(i,k,-1),.5,color+'70',color+'aa',.06)
    ctx.restore()
    for(let k=51;k<=55;k++)cell(position(i,0,k),color)
    path([[6,6],[6,9],[7.5,7.5]].map(p=>rotate(p,i)),color,'#ffffffa0',.045)
  })
  dot(7.5,7.5,.3,'white');dot(7.5,7.5,.2,'#ffd98e')
  ctx.restore()
}
function pieces(canvas,s,elapsed,legal,now){
  const {ctx,dot}=surface(canvas,360,360),g=s.ludo
  const {move,captured}=g.lastMove||{}
  const duration=move?(move.to-move.from)*130:0
  const moving=elapsed<duration,hit=captured&&elapsed<duration+480
  const groups=new Map(),taps=[]
  ctx.save();ctx.scale(unit,unit)
  const trim=boardTone(canvas)
  if(trim){ctx.strokeStyle=trim;ctx.lineWidth=.18;ctx.strokeRect(0,0,360/unit,360/unit)}
  function token(i,x,y,r){
    const paint=paints[i]
    dot(x,y+r*.18,r,'#0003')
    const grad=ctx.createRadialGradient(x-.3*r,y-.35*r,0,x-.3*r,y-.35*r,1.4*r)
    grad.addColorStop(0,'#fff');grad.addColorStop(.4,paint);grad.addColorStop(1,'#0009')
    dot(x,y,r,paint);dot(x,y,r,grad,trim||'#ffffffdc',r*.16)
    dot(x-r*.32,y-r*.36,r*.22,'#ffffffb0')
    pieceRelief(ctx,x,y,r)
  }
  g.tokens.forEach((steps,i)=>{
    if(g.seats[i].kind==='EMPTY')return
    steps.forEach((step,k)=>{
      if(moving&&move.color===colors[i]&&move.token===k||hit&&captured.color===colors[i]&&captured.token===k)return
      const p=position(i,k,step),key=p.join(',')
      if(!groups.has(key))groups.set(key,[])
      groups.get(key).push({i,k,p,step})
    })
  })
  for(const list of groups.values())list.forEach(({i,k,p,step},j)=>{
    const n=list.length,t=-Math.PI/2+j*2*Math.PI/n
    const [dx,dy]=n===1?[0,0]:n===2?[[-.2,.08],[.2,-.08]][j]:n===3?[[-.22,.14],[.22,.14],[0,-.2]][j]:[.24*Math.cos(t),.24*Math.sin(t)]
    const x=p[0]+dx,y=p[1]+dy,scale=step===56?.62:[0,1,.8,.72][n]||.62
    if(g.turn===colors[i]&&legal.has(String(k))){
      const r=(.48+.1*Math.abs(now%1800-900)/900)*scale
      dot(x,y,r*1.15,paints[i]+'65');dot(x,y,r,null,'#ffffffcd',.07)
      taps.push({x,y,key:String(k)})
    }
    token(i,x,y,.38*scale)
  })
  if(hit){
    const [x,y]=track[captured.trackIndex],i=colors.indexOf(captured.color)
    if(moving)token(i,x,y,.38)
    else{
      const p=(elapsed-duration)/480
      ctx.globalAlpha=1-p
      dot(x,y,.25+.65*p,null,paints[i],.09)
      for(let j=0;j<10;j++)dot(x+p*Math.sin(.628*j),y+p*Math.cos(.628*j),.08*(1-.6*p),paints[i])
      ctx.globalAlpha=1
    }
  }
  if(moving){
    const i=colors.indexOf(move.color),step=move.from+Math.floor(elapsed/130),t=elapsed%130/130
    const a=position(i,move.token,step),b=position(i,move.token,step+1),hop=Math.sin(t*Math.PI)
    const x=a[0]+(b[0]-a[0])*t,y=a[1]+(b[1]-a[1])*t
    dot(x,y+.08,.3*(1-.3*hop),'#0003');token(i,x,y-.45*hop,.38*(1+.25*hop))
  }
  ctx.restore()
  return {taps,active:moving||hit||legal.size>0}
}

export function boardDesk({btn,esc,fa,avatar,modal,move}){
  let frame,observer,selected,allowed=false,m,s,rolled=-2000,moved=-2000,taps=[],paint
  const act=(k,t,style='')=>btn('desk:board-'+k,t,style)
  function players(match){
    const {cube:c,ludo:g}=match.scene
    return '<div class="boardSeats">'+match.players.map((p,i)=>{
      const j=g?colors.indexOf(g.seats.filter(a=>a.kind!=='EMPTY')[i].color):i
      const color=g?colors[j].toLowerCase():i?'black':'white'
      const left=match.clocks?.[i]
      const clock=left==null?'':'<span data-clock>'+fa(Math.floor(left/60)+':'+String(left%60).padStart(2,'0'))+'</span> · '
      const score=g?g.tokens[j].filter(t=>t===56).length+' از ۴':(c.length-(i?c.scoreBlack:c.scoreWhite))+' مانده'
      return '<div class="'+color+'Seat '+(match.turn===i?'current':'')+'">'+avatar(p.avatar,'owl')+
        '<b>'+esc((p.frame||'')+(match.offline?p.name:i===match.seat?'شما':p.name))+'</b><small><i class="'+color+'"></i>'+clock+fa(score)+'</small></div>'
    }).join('')+'</div>'
  }
  function layout(match){
    const l=!!match.scene.ludo
    return '<div class="boardCanvas">'+(l?'<canvas class="track"></canvas>':'')+
      '<canvas class="boardInput" aria-label="'+(l?'صفحهٔ منچ':'تخته نرد')+'"></canvas></div>'+
      '<div class="boardFooter">'+(l?'<canvas class="dieButton" aria-label="تاس"></canvas>':'')+
      '<div class="boardButtons"></div></div>'
  }
  function action(key){
    if(!allowed)return
    if(key==='list')return modal('حرکت‌های مجاز',s.moves.filter(x=>x.from!=null&&
      (!s.bg.rules.touchMove||selected==null||x.from===selected)).map(x=>act(x.key,fa(x.label))).join(''))
    const a=s.moves.find(x=>x.key===key)
    if(a&&(!s.bg?.rules.touchMove||selected==null||a.from===selected))move(key)
  }
  function mount(el,match,old,enabled){
    cancelAnimationFrame(frame)
    observer?.disconnect()
    m=match;s=m.scene
    const canvas=el.querySelector('.boardInput'),buttons=el.querySelector('.boardButtons')
    const dice=el.querySelector('.dieButton'),g=s.ludo
    for(const node of [canvas,dice])if(node)node.dataset.trim=m.players[m.appearanceSeat??m.turn]?.trim||''
    if(!old)rolled=moved=-2000
    if(!old||old.seq!==m.seq)selected=s.moves.some(a=>a.from===25)?25:null
    if(old&&s.proof&&old.scene.proof?.commitment!==s.proof.commitment){
      rolled=performance.now()
      sound('dor_next_turn.mp3')
    }else if(old&&old.seq!==m.seq)sound('desk_stone.wav')
    if(old&&g?.lastMove&&JSON.stringify(old.scene.ludo?.lastMove)!==JSON.stringify(g.lastMove))moved=performance.now()
    const flight=g?.lastMove?.move
    const duration=flight?(flight.to-flight.from)*130+(g.lastMove.captured?480:0):0
    const flipped=!g&&m.seat===1
    canvas.classList.toggle('blackView',flipped)
    if(dice)dice.onclick=()=>action('roll')
    canvas.onclick=e=>{
      if(!allowed)return
      const r=canvas.getBoundingClientRect(),x=(e.clientX-r.left)/r.width,y=(e.clientY-r.top)/r.height
      if(g){
        const dist=t=>Math.hypot(t.x-x*15,t.y-y*15)
        const token=taps.sort((a,b)=>dist(a)-dist(b))[0]
        if(token&&dist(token)<1)return action(token.key)
        return
      }
      const hit=bgHit((flipped?1-x:x)*W,(flipped?1-y:y)*H,s)
      if(hit==='double')return action(hit)
      const target=selected!=null&&hit!=null&&s.moves.find(a=>a.from===selected&&a.to===hit)
      if(target)return action(target.key)
      if(selected==null||!s.bg.rules.touchMove){
        selected=hit!=null&&hit!==selected&&s.moves.some(a=>a.from===hit)?hit:null
        paint()
      }
    }
    let previous
    paint=()=>{
      cancelAnimationFrame(frame)
      if(!canvas.isConnected)return
      const now=performance.now(),elapsed=now-rolled
      const busy=elapsed<(g?620:650)||now-moved<duration
      allowed=enabled&&!busy
      let animate=busy||elapsed<1250
      if(g){
        const legal=new Set(allowed?s.moves.filter(x=>x.key!=='roll').map(x=>x.key):[])
        const layer=pieces(canvas,s,now-moved,legal,now)
        taps=layer.taps
        animate ||= layer.active
        die(surface(dice,92,92),46,46,60,g.die??s.proof?.dice[0]??null,elapsed,0,false,true,paints[colors.indexOf(g.turn)])
      }else backgammon(canvas,s,selected,elapsed,allowed&&s.moves.some(a=>a.key==="roll"))
      const state=[allowed,busy,selected].join('-')
      if(previous!==state){
        previous=state
        const container=canvas.parentElement
        container.querySelector('.bgRoll')?.remove()
        if(!g&&allowed&&s.moves.some(a=>a.key==='roll')){
          container.insertAdjacentHTML('beforeend',act('roll','<canvas width="200" height="100"></canvas>','bgRoll'))
          const trigger=container.querySelector('.bgRoll')
          trigger.setAttribute('aria-label','تاس بریز')
          const surfaceDice=surface(trigger.querySelector('canvas'),100,50)
          die(surfaceDice,27,25,40,s.bg.openingDieWhite||s.proof?.dice[0]||5,1500,-8)
          die(surfaceDice,73,25,40,s.bg.openingDieBlack||s.proof?.dice[1]||3,1500,9)
        }
        const moving=s.moves.some(a=>a.from!=null)
        const opening=s.bg?.openingDieWhite&&s.bg?.openingDieBlack
        const hint=opening&&selected==null?fa('سفید '+s.bg.openingDieWhite+' · سیاه '+s.bg.openingDieBlack+' · '+(s.bg.openingTie?'مساوی':'شروع با '+(s.bg.turn==='WHITE'?'سفید':'سیاه'))):busy?'':!allowed?'':moving?(selected==null?'مهره رو انتخاب کن':'مقصد رو لمس کن'):
          g&&!s.moves.some(a=>a.key==='roll')?'مهرهٔ روشن رو لمس کن':''
        buttons.innerHTML='<small>'+fa(esc(s.text.split('\n').at(-1)))+'</small>'+
          (hint?'<b>'+hint+'</b>':'')+(!allowed?'':moving?act('list','فهرست حرکت‌ها','plain'):
            s.moves.filter(a=>g||a.key!=='roll').map(a=>act(a.key,fa(esc(a.label)),a.key==='roll'?'gold':'')).join(''))
      }
      if(animate)frame=requestAnimationFrame(paint)
    }
    observer=new ResizeObserver(()=>{
      if(g)ludoSurface(el.querySelector('.track'),g)
      paint()
    })
    observer.observe(canvas)
    if(g)ludoSurface(el.querySelector('.track'),g)
    paint()
  }
  function reset(){cancelAnimationFrame(frame);observer?.disconnect();allowed=false;m=s=paint=null}
  return {players,layout,mount,action,reset}
}
