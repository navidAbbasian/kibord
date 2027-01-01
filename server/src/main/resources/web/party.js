// Mirrors ArenaCardsAndGrid. Only render the server's view for this seat.
import {celebrate} from './feel.js'
export function partyDesk({avatar,btn,esc,fa,move,notify}){
  let last,desk,active,match,draft=[]
  function reset(){
    last=desk=match=null
    active=false
    draft=[]
  }
  function panel(m){
    const s=m.scene
    const people=m.players.map((p,i)=>
      '<div class="participant'+(!m.result&&i===m.turn?' acting':'')+'">'+
      (p.avatar?avatar(p.avatar):'')+'<span><bdi>'+fa(i+1)+'</bdi> '+esc(p.frame)+
      '<bdi>'+esc(p.name)+'</bdi>'+(i===m.seat?' (تو)':'')+'</span></div>').join('')
    const privateSeat=!m.result&&['MAFIA','INFILTRATOR'].includes(m.game)
    const [role,...rest]=s.text.split('\n')
    const word=m.game==='INFILTRATOR'
    const [label,...extra]=role.split(' · ')
    const secret=word?extra.join(' · '):label
    const hint=word?'شاید کلمهٔ بقیه همین باشه، شاید هم تو نفوذی باشی.':extra.join(' · ')
    const card=privateSeat?'<details class="secretSeat"><summary>'+(word?'واژهٔ تو':'نقش تو')+' · فقط خودت ببین 🤫</summary>'+
      '<strong>'+fa(secret)+'</strong><p>'+fa(hint)+'</p></details>':''
    return '<article class="partyPanel"><div class="people">'+people+'</div>'+
      card+'<div class="brief">'+fa(privateSeat?rest.join('\n'):s.text)+'</div>'+
      (s.table.length?'<div class="discussion">'+fa(s.table.join('   ·   '))+'</div>':'')+'</article>'
  }
  function controls(m){
    const s=m.scene
    if(!s.moves.length||m.result||m.turn!==m.seat)return ''
    if(s.inputs.length){
      const max=m.game==='NAMES'?24:30
      return '<form class="answers" autocomplete="off">'+s.inputs.map((label,i)=>
        '<label>'+(m.game==='NAMES'?'<i class="topicInitial" aria-hidden="true">'+esc(label.slice(0,1))+'</i>':'')+'<input placeholder=" " enterkeyhint="'+(i===s.inputs.length-1?'done':'next')+
        '" maxlength="'+max+'" spellcheck="false" autocorrect="off" autocomplete="off"><span>'+
        esc(label)+'</span></label>').join('')+
        '<button type="submit" class="primary">'+esc(s.moves[0].label)+'</button></form>'
    }
    return '<div class="choices">'+s.moves.map(a=>'<button type="button" class="'+(s.moves.length===1?'primary':'')+'">'+fa(a.label)+'</button>').join('')+'</div>'
  }
  function recap(m){
    const r=m.result,absent=r.inactive!=null
    const won=!absent&&r.winners.includes(m.seat)
    const headline=absent?'بازی بدون برنده تموم شد':!r.winners.length?'مساوی شد!':won?'بردی!':'باختی'
    const order=i=>i===r.inactive?-1:r.winners.includes(i)?0:1
    const rows=m.players.map((_,i)=>i).sort((a,b)=>order(a)-order(b)).map(i=>{
      const p=m.players[i]
      const [style,label]=i===r.inactive?['lost','غایب · ۲۰−']:absent?['','بدون تغییر']:
        !r.winners.length?['','مساوی']:r.winners.includes(i)?['partyWinner','برنده']:['lost','بازنده']
      return '<div class="standing '+style+'">'+avatar(p.avatar,['fox','owl','frog','lion','bear'][i%5])+
        '<b>'+esc((p.frame||'')+p.name)+(m.seat===i?' (تو)':'')+'</b><strong>'+label+'</strong></div>'
    }).join('')
    const waiting=r.requested.includes(m.seat)
    return '<article class="partyPanel"><div class="recap"><h2>'+headline+'</h2>'+rows+
      (won?'<button type="button" class="brag">پز بده!</button>':'')+'</div>'+
      '<div>'+fa(r.reason)+'</div><div>'+(absent?'جریمهٔ غیبت فقط برای همین بازی ثبت شد':'بدون تغییر رتبه · '+fa(r.coins)+' سکه')+'</div>'+
      (r.replay?(waiting?'<div>منتظر بقیه…</div>':btn('again',r.requested.length?'قبول بازی دوستانه':'بازی دوباره · دوستانه','primary')):'')+
      btn('leave','برگشت به بازی‌ها')+'</article>'
  }
  async function shareWin(m,title){
    const text=title+' آنلاین · برنده‌ها '+m.result.winners.map(i=>m.players[i].name).join(' و ')
    try{
      if(navigator.share)return await navigator.share({title:'کی بُرد؟',text})
      await navigator.clipboard.writeText(text)
      notify('نتیجه کپی شد')
    }catch(e){if(e.name!=='AbortError')notify('اشتراک‌گذاری در دسترس نیست')}
  }
  function render(el,m,ready,busy,header,caption,title){
    if(match?.id!==m.id||match.seq!==m.seq||m.result)draft=[]
    match=m
    const s=m.scene
    active=ready&&!busy&&!m.result&&!m.paused&&!m.breakMillis&&m.turn===m.seat&&(m.nearby||m.seconds>0)
    // Keep the keyboard, caret and scroll position stable across chat and timer updates.
    const key=JSON.stringify([m.id,m.seq,m.turn,m.players,m.result,s,m.paused,m.automatic])
    if(last!==key||!desk?.isConnected){
      last=key
      if(m.result?.winners.includes(m.seat)&&!desk?.querySelector('.recap'))celebrate()
      el.innerHTML='<section class="desk party '+m.game+'">'+header+
        (m.result?'':'<div class="turnline"><b></b><time></time></div>'+
          (m.automatic==null?'':'<div class="auto">کامپیوتر به‌جای '+esc(m.players[m.automatic].name)+' بازی کرد</div>')+
          '<progress max="'+(m.paused?60:m.missed?20:30)+'"></progress>')+
        '<div class="partyScroll">'+(m.result?recap(m):'')+panel(m)+controls(m)+'</div>'+
        '<div class="bottom">'+btn('desk:chat','','plain')+(m.result?'':btn('resign','تسلیم','plain'))+'</div></section>'
      desk=el.querySelector('.party')
      const share=desk.querySelector('.brag')
      if(share)share.onclick=()=>shareWin(m,title)
      const form=desk.querySelector('form')
      if(form){
        const fields=[...form.querySelectorAll('input')]
        fields.forEach((field,i)=>{
          field.value=draft[i]||''
          field.oninput=()=>{
            field.value=field.value.replaceAll('|','')
            draft[i]=field.value
          }
          field.onkeydown=e=>{
            if(e.key==='Enter'&&!e.isComposing&&fields[i+1]){
              e.preventDefault()
              fields[i+1].focus()
            }
          }
        })
        form.onsubmit=e=>{
          e.preventDefault()
          if(!active||!form.isConnected)return
          const words=fields.map(f=>f.value.trim())
          if(m.game!=='NAMES'&&!words[0])return notify('اول '+s.inputs[0]+' رو بنویس')
          move(s.moves[0].key,words.join('|'))
        }
      }
      desk.querySelectorAll('.choices button').forEach((b,i)=>{
        b.onclick=()=>{if(active&&b.isConnected)move(s.moves[i].key)}
      })
    }
    desk.querySelector('.bottom button').textContent=m.chat.at(-1)||'یه چیزی بگو…'
    if(m.result)return
    if(m.nearby){
      desk.querySelector('time').hidden=true
      desk.querySelector('progress').hidden=true
      desk.querySelector('.bottom button').textContent='بازیکن‌ها'
    }
    desk.querySelector('.turnline b').innerHTML=caption
    desk.querySelector('time').textContent=fa(m.seconds)+' ثانیه'
    desk.querySelector('progress').value=m.seconds
    desk.classList.toggle('urgent',!m.nearby&&m.seconds<=5)
    desk.querySelectorAll('.partyScroll button,.answers input').forEach(node=>node.disabled=!active)
  }
  return {render,reset}
}
