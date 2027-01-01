// Compare every supported online seat count and variant with the bundled LAN engine.
const {chromium}=require('playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await chromium.launch()
 try{
  const p=await b.newPage()
  await p.goto('http://127.0.0.1:18462/play/')
  const count=await p.evaluate(async()=>{
    const {makeMatch,nearby,settings,identity}=await import('./nearby.js')
    const {captures}=await import('./cards.js')
    const modes=await (await fetch('/api/v1/web/modes')).json()
    const check=(ok,message)=>{if(!ok)throw Error(message)}
    let count=0
    for(const [game,[,min,max]] of Object.entries(nearby)){
      if(game==='INFILTRATOR'||game==='who_am_i')continue
      for(let n=min;n<=max;n++){
        const {valid,variants,goals}=settings(game,n)
        const online=modes.filter(x=>x.game===game&&x.size===n)
        if(!valid){check(!online.length,game+' seats');continue}
        for(const m of online)check(variants[m.variant]&&m.goals.every(g=>goals.includes(g)),game+' '+m.variant)
        for(const variant of Object.keys(variants)){
          const id=game+' '+n+' '+variant
          const names=Array.from({length:n},(_,i)=>'نفر '+i)
          const match=await makeMatch(game,names,{variant,goal:goals[0],minutes:2},()=>{},id)
          try{
            match.start()
            for(let i=0;i<n;i++){
              const v=match.view(i)
              check(v.seat===i&&v.players.length===n&&v.game===game,id)
              check(JSON.stringify(v).length<131072,id+' oversized')
              if(i!==v.turn)check(!v.scene.moves.length,id+' private moves')
            }
            const m=match.view(match.view(0).turn)
            const msg={key:m.scene.moves[0]?.key,input:'',seq:m.seq}
            check(!match.act(m.turn,{...msg,key:'@bot'}),id+' automation')
            if(!m.breakMillis&&msg.key){
              check(!match.act((m.turn+1)%n,msg),id+' wrong turn')
              if(game==='KHAJ'){
                const id=c=>c.suit[0]+['A','2','3','4','5','6','7','8','9','10','J','Q','K']['ACE TWO THREE FOUR FIVE SIX SEVEN EIGHT NINE TEN JACK QUEEN KING'.split(' ').indexOf(c.rank)]
                msg.input=captures(m.scene.cards.find(c=>id(c)===msg.key),m.scene.khaj.table)[0].map(id).join(',')
              }
              if(game==='NAMES')msg.input='|||||'
              if(msg.key==='hint')msg.input='بزرگ'
              if(!m.scene.inputs.length||game==='NAMES'){
                check(match.act(m.turn,msg),id+' failed '+msg.key)
                check(!match.act(m.turn,msg),id+' duplicate')
                check(match.view(0).seq>m.seq,id+' stale state')
              }
            }
            count++
          }finally{match.stop()}
        }
      }
    }
    const a=identity(['الف','ب'],10,[0,0])
    check(a.act(0,{key:'word',remaining:10,input:'یک'}),'first')
    check(a.act(1,{key:'word',remaining:10,input:'دو'}),'second')
    check(!a.view(0).words[0]&&!a.view(1).words[1],'secret')
    return count
  })
  assert.ok(count>=60)
  console.log(count,'LAN configurations passed')
 }finally{await b.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
