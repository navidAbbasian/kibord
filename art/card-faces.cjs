// Run from the repository root with Node and Playwright Chromium.
// 13 columns. Spades, hearts, diamonds, clubs.
const {chromium}=require('playwright')
const fs=require('node:fs')
;(async()=>{
 const b=await chromium.launch()
 try{
  const p=await b.newPage()
  const data=await p.evaluate(()=>{
   const sheet=document.createElement('canvas')
   sheet.width=13*120;sheet.height=4*168
   const c=sheet.getContext('2d')
   const suits=[
    'M60 49 C47 62 25 79 25 94 C25 113 48 118 57 103 Q56 115 43 118 L43 121 H77 V118 Q64 115 63 103 C72 118 95 113 95 94 C95 79 73 62 60 49Z',
    'M60 119 C51 111 24 93 24 75 C24 53 48 47 60 63 C72 47 96 53 96 75 C96 93 69 111 60 119Z',
    'M60 48 L87 85 L60 122 L33 85Z',
    'M45 79 C34 65 44 48 60 48 C76 48 86 65 75 79 C100 71 104 111 81 110 Q70 111 63 101 Q64 115 77 118 V121 H43 V118 Q56 115 57 101 Q50 111 39 110 C16 111 20 71 45 79Z'
   ]
   function label(value,x,y,size,color,align='left'){
    c.fillStyle=color;c.textAlign=align;c.font='900 '+size+'px Arial, sans-serif'
    c.fillText(value,x,y,align==='center'?56:48)
   }
   for(let i=0;i<52;i++){
    c.save();c.translate(i%13*120,Math.floor(i/13)*168)
    c.fillStyle='#fffcf6';c.fillRect(0,0,120,168)
     const s=Math.floor(i/13),red=s===1||s===2
     const value='A 2 3 4 5 6 7 8 9 10 J Q K'.split(' ')[i%13]
     const ink=red?'#ff424e':'#33343c'
     c.fillStyle=red?'#ff424e':'#666b6d'
     c.fill(new Path2D(suits[s]))
    label(value,9,42,36,ink)
    c.translate(120,168);c.rotate(Math.PI);label(value,8,33,26,ink)
    c.restore()
   }
   return sheet.toDataURL().split(',')[1]
  })
  fs.writeFileSync('app/src/main/res/drawable-nodpi/card_faces.png',Buffer.from(data,'base64'))
 }finally{await b.close()}
})()
