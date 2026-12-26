// Run with Node 22 from the project root.
import {LocalMatch,configureLocal,openingAces} from '../main/resources/web/offline.js'
import assert from 'node:assert/strict'
const modes=await (await fetch('http://127.0.0.1:18462/api/v1/web/modes')).json()
// The public ace animation must agree with the match and leave its shuffle untouched.
for(const {size,variant,defaultGoal} of modes.filter(x=>x.game==='HOKM'&&[2,4].includes(x.size))){
 for(const seed of [-2147483648,-1,0,1,7,23,2147483647]){
   const players=Array.from({length:size},(_,i)=>'p'+i).join('|')
   const deal=()=>{
     configureLocal(seed,'MEDIUM','')
     return new LocalMatch('HOKM',variant,defaultGoal,players)
   }
   const match=deal()
   const cards=openingAces(seed,size).split('|').map(v=>v.split(':'))
   const scene=JSON.parse(match.view(0,0))
   assert.equal(+cards.at(-1)[0],scene.hokm.hakem)
   assert.equal(cards.at(-1)[2],'ACE')
   assert.ok(cards.slice(0,-1).every(c=>c[2]!=='ACE'))
   assert.equal(new Set(cards.map(c=>c.slice(1).join(':'))).size,cards.length)
   const play=core=>{
     core.act(core.turn,'@bot','',true)
     return core.view(0,0)
   }
   assert.equal(play(match),play(deal()))
 }
}
let count=0
for(const x of modes.filter(x=>!x.party)){
 const {game,size,variant,defaultGoal}=x
 const match=new LocalMatch(game,variant,defaultGoal,Array.from({length:size},(_,i)=>'p'+i).join('|'))
 let step=0
 try{
   while(match.winners()==null&&step++<4000){
     if(match.pending){match.act(0,'@settle','',false);continue}
     const seat=match.turn
     if(match.pause>0)JSON.parse(match.view(seat,match.pause))
     const scene=JSON.parse(match.view(seat,0))
     assert(scene.moves.length>0,scene.text)
     match.act(seat,'@bot','',true)
   }
   assert.notEqual(match.winners(),null)
   JSON.parse(match.view(0,0))
   count++
 }catch(error){console.error(game,size,variant,step,error);process.exit(1)}
}
console.log(count,'offline model/seat combinations completed')
