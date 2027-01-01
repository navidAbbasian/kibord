// The same Kotlin engines as the server, with no socket, account or turn deadline.
import {checkpoint} from './history.js'
export async function tableSession({resume,saveInfo,mode,goal,people,robots,bots,custom,render,shield,notify}){
  const {LocalMatch,configureLocal,openingAces}=await import('./offline.js')
  const {game,variant}=mode
  const steps=resume?.steps||[]
  const seed=resume?.seed??crypto.getRandomValues(new Int32Array(1))[0]
  configureLocal(seed,custom.level||'MEDIUM',custom.colors||'')
  const core=new LocalMatch(game,variant,goal,people.join('|'))
  // Count a finished board exactly once, including steps restored after a reload.
  const tally={wins:[0,0],draws:0}
  function apply(actor,key,input){
    core.act(actor,key,input,robots)
    if(game!=='DOOZ'||!core.pause&&core.winners()==null)return
    const board=JSON.parse(core.view(0,core.pause)).dooz
    const line=['012','345','678','036','147','258','048','246'].find(([a,b,c])=>
      board[a]!=='.'&&board[a]===board[b]&&board[a]===board[c])
    if(line)tally.wins[board[line[0]]==='X'?0:1]++
    else tally.draws++
  }
  for(const [actor,key,input] of steps)apply(actor,key,input)
  const clock=game==='BACKGAMMON'?(Number(custom.minutes)===2?120000:180000):0
  let time=resume?.time?.some(x=>x>0)?resume.time:[clock,clock],stamp=performance.now(),clockJob,timeout
  function charge(){
    const now=performance.now()
    if(frame&&!blocked&&!frame.result&&clock){
      const i=frame.turn
      time[i]=Math.max(0,time[i]-now+stamp)
      if(!time[i])timeout=i
    }
    stamp=now
  }
  const privacy=!robots&&!['DOOZ','JARIME','LUDO','BACKGAMMON'].includes(game)
  const players=people.map((name,i)=>({name,avatar:['fox','owl','frog','lion','husky','cat','panda','bear','duck'][i%9],username:''}))
  let seat=robots&&!bots?0:core.turn,shown=-1,seq=0,job,dead=false,blocked=false,frame,until=0
  const id='local-'+crypto.getRandomValues(new Uint32Array(2)).join('-')
  const view=ms=>JSON.parse(core.view(seat,ms))
  function later(fn,ms){clearTimeout(job);job=setTimeout(()=>{if(!dead)fn()},ms)}
  function persist(){
    if(!dead&&!frame?.result)checkpoint({...saveInfo,time,seed,steps},notify)
  }
  function show(){
    if(dead)return
    const ms=Math.max(0,Math.ceil(until-performance.now()))
    const lastLine=game==='DOOZ'&&ms>0&&core.winners()!=null
    const won=timeout!=null?String(1-timeout):ms?null:core.winners()
    if((!robots||bots)&&!ms&&won==null)seat=bots?.[core.turn]?bots.indexOf(false):core.turn
    let scene=view(lastLine?0:ms)
    const fine=scene.fineTable,ballot=fine?.ballot
    if(ballot&&!robots){
      seat=ballot.voters.find(i=>![...ballot.yes,...ballot.no].includes(i))??seat
      scene=view(ms)
    }
    blocked=!!ms||won!=null
    if(!won)persist()
    if(!resume&&!frame&&game==='HOKM'&&people.length!==3&&!matchMedia('(prefers-reduced-motion: reduce)').matches){
      const aces=openingAces(seed,people.length).split('|').map(item=>{
        const [index,suit,rank]=item.split(':')
        return {index:+index,suit,rank}
      })
      if(aces.at(-1).index===scene.hokm?.hakem){
        blocked=true
        frame={id,game,players,seat,turn:core.turn,scene,goal,variant,seq,chat:[],offline:true,aces}
        render(frame)
        return later(show,500+170*(aces.length-1)+1600)
      }
    }
    if(privacy&&shown!==seat&&!blocked){
      blocked=true
      return shield(people[seat],()=>{shown=seat;show()})
    }
    const winners=won?won.split(',').map(Number):[]
    const result=won==null?null:{winners,reason:timeout!=null?'زمان '+people[timeout]+' تمام شد':winners.length?winners.map(i=>people[i]).join(' و ')+' برنده شد':'مساوی شد',replay:true,requested:[],coins:0}
    frame={id,game,players,seat,turn:core.turn,scene,goal,variant,seq,tally,chat:[],offline:true,shared:!robots,
      clocks:clock?time.map(x=>Math.ceil(x/1000)):[],seconds:0,breakMillis:ms,lastLine,result,ranked:false}
    stamp=performance.now()
    render(frame)
    if(result||ballot)return
    // Keep the winning line visible until the players are ready for a new board.
    if(ms&&game==='DOOZ')return lastLine?later(show,ms):undefined
    if(ms)return later(show,Math.min(ms,ms>2000?ms-2000:1000))
    if(core.pending)return act('@settle')
    if(bots?bots[core.turn]:robots&&core.turn!==0)return later(()=>act('@bot'),game==='LUDO'?1500:game==='BACKGAMMON'?1120:900)
  }
  function act(key,input=''){
    if(dead||frame?.result)return
    if(game==='DOOZ'&&key==='nextBoard'&&frame?.breakMillis&&!frame.lastLine){
      until=0
      return show()
    }
    const social=/^(fine|yes|no):/.test(key)
    if(!social&&!key.startsWith('@')&&(blocked||seat!==core.turn||!frame.scene.moves.some(x=>x.key===key)))return
    let actor=seat
    if(!robots&&key.startsWith('fine:')){
      const f=frame.scene.fineTable
      const target=+key.split(':')[1]===f.number?f.turn:f.previous
      actor=(target+1)%people.length
    }
    charge();if(timeout!=null)return show()
    try{apply(actor,key,input)}catch(error){console.error(error);notify('این حرکت مجاز نیست');return}
    clearTimeout(job)
    steps.push([actor,key,input]);seq++
    const finale=game==='DOOZ'&&core.winners()!=null
    until=performance.now()+(finale?1500:core.pause)
    show()
  }
  return {seed,start(){
    if(clock)clockJob=setInterval(()=>{
      charge()
      if(frame?.result)return clearInterval(clockJob)
      if(timeout!=null)return show()
      if(!blocked&&Math.floor(time[frame.turn]%1000)<250)persist()
      document.querySelectorAll('.boardSeats [data-clock]').forEach((el,i)=>{
        const sec=Math.ceil(time[i]/1000)
        el.textContent=(Math.floor(sec/60)+':'+String(sec%60).padStart(2,'0')).replace(/\d/g,n=>'۰۱۲۳۴۵۶۷۸۹'[n])
      })
    },250)
    until=performance.now()+core.pause;show()},act,stop(){dead=true;clearInterval(clockJob);clearTimeout(job)}}
}
