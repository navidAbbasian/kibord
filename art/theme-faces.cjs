// Build the same atlas for Compose and the browser. Run from the repository root.
const { chromium } = require('playwright')
const fs = require('node:fs')
;(async()=>{
 const b=await chromium.launch()
 try{
  const p=await b.newPage()
  for(const style of ['clay','comic','retro','classic']){
   const webp=await p.evaluate(style=>{
    const sheet=document.createElement('canvas'), c=sheet.getContext('2d')
    sheet.width=13*120;sheet.height=10*168
    const comic=style==='comic',ink='#05152b',cream=comic?'#fff1cb':'#fff4df'
    const colors=comic?['#ec2337','#ffca16','#0d996e','#1873db']:['#d93225','#eca920','#09845c','#116ecd']
   const suits=[
    'M60 49 C47 62 25 79 25 94 C25 113 48 118 57 103 Q56 115 43 118 L43 121 H77 V118 Q64 115 63 103 C72 118 95 113 95 94 C95 79 73 62 60 49Z',
    'M60 119 C51 111 24 93 24 75 C24 53 48 47 60 63 C72 47 96 53 96 75 C96 93 69 111 60 119Z',
    'M60 48 L87 85 L60 122 L33 85Z',
    'M45 79 C34 65 44 48 60 48 C76 48 86 65 75 79 C100 71 104 111 81 110 Q70 111 63 101 Q64 115 77 118 V121 H43 V118 Q56 115 57 101 Q50 111 39 110 C16 111 20 71 45 79Z'
   ]
    function rect(x,y,w,h,r,fill,line=0){
     c.beginPath();c.roundRect(x,y,w,h,r);c.fillStyle=fill;c.fill()
     if(line){c.lineWidth=line;c.strokeStyle=ink;c.stroke()}
    }
    function bevel(fill){
     if(comic)return fill
     const g=c.createLinearGradient(10,0,85,157)
     g.addColorStop(0,'#ffffff');g.addColorStop(.18,fill);g.addColorStop(.73,fill);g.addColorStop(1,'#441d1738')
     return g
    }
    function softEdge(x,y,w,h,r){
     c.save()
     const rim=c.createLinearGradient(x,y,x+w*.25,y+h)
     rim.addColorStop(0,'#ffffffea');rim.addColorStop(.46,'#fff5d730')
     rim.addColorStop(.68,'#542d1818');rim.addColorStop(1,'#481c0ba8')
     c.beginPath();c.roundRect(x+4,y+4,w-8,h-8,r)
     c.lineWidth=8;c.strokeStyle=rim;c.stroke()
     c.beginPath();c.roundRect(x+8,y+8,w-16,h-16,r-4)
     c.lineWidth=2;c.strokeStyle='#fff5db52';c.stroke()
     c.lineCap='round';c.beginPath();c.moveTo(x+14,y+7);c.lineTo(x+36,y+7)
     c.lineWidth=3;c.strokeStyle='#fffdf8b0';c.stroke()
     c.restore()
    }
    function emboss(){
     c.shadowColor=comic?ink:'#42170388';c.shadowOffsetY=comic?3:4;c.shadowOffsetX=1;c.shadowBlur=comic?0:4
    }
    function label(value,x,y,n,color,large=false){
     c.save();c.fillStyle=color;c.textAlign=large?'center':'left';c.lineJoin='round'
     c.font='900 '+n+'px Arial, sans-serif'
     if(large&&!comic){
      c.save();c.fillStyle='#4518076b'
      for(let j=5;j>0;j--)c.fillText(value,x+1,y+j,93)
      c.restore()
      const g=c.createLinearGradient(0,y-n*.78,0,y+3)
      g.addColorStop(0,'#fff9e8');g.addColorStop(.28,color);g.addColorStop(.84,color)
      g.addColorStop(1,color===ink?'#031128':'#d7ad79');c.fillStyle=g
     }
     if(large){emboss();if(comic){c.lineWidth=7;c.strokeStyle=ink;c.strokeText(value,x,y,93);c.shadowColor='transparent'}}
     c.fillText(value,x,y,large?93:54);c.restore()
    }
    function dots(){
     if(!comic)return
     c.fillStyle='#06132d35'
     for(let y=8;y<166;y+=7)for(let x=6;x<120;x+=7){
      const r=1.6*Math.abs(x-60)/60
      c.beginPath();c.arc(x,y,r,0,7);c.fill()
     }
    }
    function rays(){
     c.fillStyle='#00163935'
     for(let j=0;j<20;j++){
      c.save();c.translate(60,84);c.rotate(j*Math.PI/10)
      c.beginPath();c.moveTo(20,0);c.lineTo(115,3);c.lineTo(115,14);c.fill();c.restore()
     }
    }
    function decorativeCard(i){
     const retro=style==='retro'
     const frame=retro?'#492718':'#442779',paper=retro?'#fff0c8':'#faf7ff'
     const palette=retro?['#c13420','#ffbd32','#047766','#23558b']:['#e72651','#ffce46','#00926d','#2854dc']
     const wild=i===116||i===117,back=i===118
     const suit=Math.floor(i/13),col=(i-52)%16,row=Math.floor((i-52)/16)
     const color=i<52?(suit===1||suit===2?(retro?'#bf3217':'#d81751'):frame):row<4?palette[row]:frame
     const base=i<52?paper:color
     c.fillStyle=paper;c.fillRect(0,0,120,168)
     rect(3,3,114,162,retro?9:16,base)
     c.save();c.clip()
     if(retro){
      for(let y=5;y<168;y+=5)for(let x=4;x<120;x+=5){
       c.fillStyle=i<52?'#5c240b15':'#ffeebd23';c.fillRect(x+(y%2)*2,y,1.8,1.8)
      }
      c.save();c.translate(60,84);c.rotate(-.63)
      ;['#de592d','#f6ad36','#168679'].forEach((a,j)=>{
       c.globalAlpha=back?1:.24;c.fillStyle=a;c.fillRect(-120,-27+j*18,240,18)
      });c.restore()
     }else{
      const gloss=c.createLinearGradient(0,0,90,168)
      gloss.addColorStop(0,'#ffffffcd');gloss.addColorStop(.38,'#ffffff00')
      gloss.addColorStop(.74,'#b999ff22');gloss.addColorStop(1,'#5632a965')
      c.fillStyle=gloss;c.fillRect(0,0,120,168)
      for(const [x,y,r] of [[95,24,12],[80,40,5],[21,126,11],[32,141,5],[111,111,17]]){
       c.beginPath();c.arc(x,y,r,0,7);c.fillStyle='#ab8af533';c.fill()
       c.strokeStyle='#ffffffb0';c.lineWidth=2;c.stroke()
       c.beginPath();c.arc(x-r*.32,y-r*.45,r*.16,0,7);c.fillStyle='#fff';c.fill()
      }
     }
     c.restore()
     c.strokeStyle=retro?frame:'#b9a2ff';c.lineWidth=4;c.stroke()
     rect(8,8,104,152,retro?5:12,'transparent')
     c.strokeStyle=retro?(i<52?'#a56b31':'#ffeba0'):'#ffffffbb';c.lineWidth=2;c.stroke()
     const value=i<52?'A 2 3 4 5 6 7 8 9 10 J Q K'.split(' ')[i%13]:wild?(i===117?'+۴':'✦'):Array.from('۰۱۲۳۴۵۶۷۸۹')[col]||['⊘','⇄','+۲','◐','ϟ','⇉'][col-10]
     const fg=i<52?color:row===1?frame:paper
     if(!back){
      label(value,12,39,30,fg)
      c.save();c.translate(120,168);c.rotate(Math.PI);label(value,12,36,26,fg);c.restore()
     }
     c.save()
     c.shadowColor=retro?'#5e230990':'#250d7877';c.shadowOffsetY=retro?3:5;c.shadowBlur=retro?0:6
     c.shadowOffsetX=retro?2:0
     if(back||wild){
      c.save();c.translate(60,84);c.rotate(-.42)
      for(let j=0;j<4;j++){
       c.beginPath();c.moveTo(0,0);c.arc(0,0,42,0,Math.PI/2);c.closePath()
       c.fillStyle=back?(retro?'#113f41':'#6d52c0'):palette[j];c.fill();c.shadowColor='transparent';c.rotate(Math.PI/2)
      }
      c.beginPath();c.arc(0,0,42,0,7);c.strokeStyle=paper;c.lineWidth=4;c.stroke();c.restore()
      if(back){
       c.fillStyle=retro?'#ffc249':'#ffdf86';c.fill(new Path2D('M26 64L45 77L60 51L75 77L94 64L83 101H37Z M37 107H83V114H37Z'))
      }
     }
     if(i<52){
      const path=new Path2D(suits[suit]);c.fillStyle=color;c.fill(path)
      c.clip(path);c.shadowColor='transparent'
      if(!retro){c.fillStyle='#ffffff40';c.beginPath();c.ellipse(45,52,61,29,-.45,0,7);c.fill()}
      else{c.strokeStyle='#fff0c892';c.lineWidth=7;c.stroke(path)}
     }else if(!back&&i!==116){
      c.fillStyle=fg;c.textAlign='center';c.textBaseline='middle'
      c.font='900 '+(wild?48:col<10?87:65)+'px Arial, sans-serif'
      c.lineJoin='round';c.lineWidth=retro?5:3;c.strokeStyle=row===1?paper:frame
      c.strokeText(value,60,88,89);c.shadowColor='transparent';c.fillText(value,60,88,89)
     }
     c.restore()
    }
    // 0..51 regular, 52..115 four colors x 16, 116..117 wild, 118 back
    for(let i=0;i<119;i++){
     c.save();c.translate(i%13*120,Math.floor(i/13)*168);c.beginPath();c.rect(0,0,120,168);c.clip()
     if(style==='retro'||style==='classic'){decorativeCard(i);c.restore();continue}
     c.fillStyle=cream;c.fillRect(0,0,120,168)
     if(!comic)rect(1,1,118,166,15,bevel('#fff1dc'))
     if(i<52){
      if(!comic)softEdge(1,1,118,166,13)
      else {
       c.save();c.translate(60,84);c.scale(.48,.49);c.translate(-60,-84);rays();c.restore()
      }
      dots()
      const s=Math.floor(i/13),color=s===1||s===2?'#dc1c34':ink
      const value='A 2 3 4 5 6 7 8 9 10 J Q K'.split(' ')[i%13]
      const path=new Path2D(suits[s])
      c.save();emboss();c.fillStyle=color;c.fill(path)
      c.shadowColor='transparent'
      if(comic){
       c.strokeStyle=ink;c.lineWidth=3;c.stroke(path)
       c.clip(path);c.lineWidth=4;c.strokeStyle='#ffffffa3';c.translate(3,4);c.stroke(path)
      }else{
       c.clip(path);const edge=c.createLinearGradient(36,51,60,117)
       edge.addColorStop(0,'#ffffffab');edge.addColorStop(.45,'#ffffff12');edge.addColorStop(1,'#320b06a1')
       c.lineWidth=13;c.strokeStyle=edge;c.stroke(path)
      }
      c.restore()
      if(!comic){c.save();c.clip(path);const g=c.createLinearGradient(20,55,50,106)
       g.addColorStop(0,'#ffffff66');g.addColorStop(1,'#ffffff00');c.fillStyle=g;c.fillRect(0,0,120,168);c.restore()}
      label(value,9,38,34,color)
      c.save();c.translate(20,46);c.scale(.26,.26);c.translate(-60,-65);c.fillStyle=color;c.fill(path)
      c.shadowColor='transparent'
      if(comic){
       c.strokeStyle=ink;c.lineWidth=3;c.stroke(path)
       c.clip(path);c.lineWidth=4;c.strokeStyle='#ffffffa3';c.translate(3,4);c.stroke(path)
      }else{
       c.clip(path);const edge=c.createLinearGradient(36,51,60,117)
       edge.addColorStop(0,'#ffffffab');edge.addColorStop(.45,'#ffffff12');edge.addColorStop(1,'#320b06a1')
       c.lineWidth=13;c.strokeStyle=edge;c.stroke(path)
      }
      c.restore()
      c.save();c.translate(120,168);c.rotate(Math.PI);label(value,10,33,27,color);c.restore()
     }else{
      const k=i-52,row=Math.floor(k/16),col=k%16
      const base=colors[row]||(comic?'#112953':'#0a594e')
      rect(7,7,106,154,11,base)
      c.save();c.clip()
      if(comic){rays();dots()}else rect(7,7,106,154,11,bevel(base))
      c.restore()
      if(!comic)softEdge(7,7,106,154,10)
      if(i===118){
       c.save();c.translate(60,85);c.rotate(Math.PI/4)
       rect(-39,-39,78,78,12,comic?'#052047':'#0b433d')
       c.strokeStyle=comic?'#ffcb25':'#ffce8080';c.lineWidth=3;c.stroke();c.restore()
       c.save();emboss();c.fillStyle='#ffc532';c.fill(new Path2D('M22 61L44 77L60 46L76 77L98 61L88 102H32Z M33 108H87V116H33Z'));c.restore()
       for(const x of [19,101])for(const y of [20,148])rect(x-4,y-4,8,8,4,'#ffcb55')
      }else if(row===4){
       c.save();c.translate(60,84);c.rotate(.42);emboss()
       for(let j=0;j<4;j++){c.beginPath();c.moveTo(0,0);c.arc(0,0,44,0,Math.PI/2);c.closePath();c.fillStyle=colors[j];c.fill();c.shadowColor='transparent';c.rotate(Math.PI/2)}
       c.restore()
       if(col===1){label('+۴',12,34,26,cream);label('+۴',60,102,56,cream,true)}
      }else{
       const value=Array.from('۰۱۲۳۴۵۶۷۸۹')[col]||['⊘','⇄','+۲','◐','ϟ','⇉'][col-10]
       const fg=row===1&&!comic?ink:cream
       label(value,12,35,25,row===1?ink:cream)
       label(value,60,col<10?113:106,col<10?93:70,fg,true)
       c.save();c.translate(120,168);c.rotate(Math.PI);label(value,12,35,25,row===1?ink:cream);c.restore()
      }
     }
     rect(2,2,116,164,14,'transparent',comic?4:0)
     c.restore()
    }
    return sheet.toDataURL('image/webp',.93).split(',')[1]
   },style)
   fs.writeFileSync('app/src/main/res/drawable-nodpi/theme_'+style+'.webp',Buffer.from(webp,'base64'))
  }
 }finally{await b.close()}
})()
