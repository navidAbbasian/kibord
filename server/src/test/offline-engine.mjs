// Run with Node 22 from the project root.
import {LocalMatch} from '../main/resources/web/offline.js'
import assert from 'node:assert/strict'
const modes=await (await fetch('http://127.0.0.1:18462/api/v1/web/modes')).json()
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
