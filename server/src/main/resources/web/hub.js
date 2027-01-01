import {slots} from './history.js'
import {guides} from './guides.js'
import {studio,read,save} from './studio.js'
import {card} from './cards.js'

export function hub({icon,bannerPrefix,btn,avatar,esc,fa,modal,notify,request,library,status,send,dialog,draw,setUser,rank,guideKey}){
  const bank=studio({bannerPrefix,guideKey,dialog,btn,modal,notify,request,library,esc,fa})
  let panel='',picker=read('teamNames',''),pickedTeams='',photo
  const b=(key,label,style)=>btn('kb:'+key,label,style)
  const chips=items=>'<div class="chips">'+items.join('')+'</div>'
  const name=game=>esc(library().find(x=>x.game===game)?.title||game)
  function show(key,title,html){panel=key;modal(title,html);dialog.dataset.panel=key}
  function person(p,options){
    return '<article><div class="contact">'+avatar(p.avatar)+'<b>'+esc((p.frame||'')+p.name)+'</b><small>'+esc(p.status)+'</small></div>'+(p.duelWins||p.duelLosses?'<p>رودررو در دوز و تخته · '+fa(p.duelWins)+' برد · '+fa(p.duelLosses)+' باخت</p>':'')+chips(options.map(([op,t])=>b(op+':'+p.username,t)))+'</article>'
  }
  function friends(){
    const {state,user}=status()
    if(!user)return profile()
    const c=state.contacts||{}
    show('people','دوستان','<form data-kind="search"><input dir="ltr" name="target" minlength="3" maxlength="24" placeholder="نام کاربری دوستت" required><button>جست‌وجو</button></form>'+
      (state.watching?.length?'<article>'+state.watching.map(x=>'<p>'+esc(x)+'</p>').join('')+b('watch','خروج از تماشا')+'</article>':(state.watchable||[]).map(x=>b('watch:'+x,'تماشای میز • '+esc(x))).join(''))+
      b('privacy',c.hidden?'نمایش وضعیت آنلاین':'مخفی کردن وضعیت آنلاین')+
      (c.recent?.length?'<h3>هم‌بازی‌های اخیر</h3>'+chips(c.recent.map(p=>b('lookup:'+p.username,esc((p.frame||'')+p.name)))):'')+
      (state.cup||[]).map(x=>'<p>'+esc(x)+'</p>').join('')+
      (state.cupOptions?.accept?'<p>جام آنلاین • ۳، ۷ یا ۱۵ دوست آماده را به جمع ثابت اضافه کن</p>':'')+
      Object.entries(state.cupOptions||{}).map(([key,title])=>b('onlineCup:'+key,esc(title))).join('')+
      (state.found?person(state.found,[['FRIEND','درخواست دوستی']]):'')+
      (c.requests||[]).map(x=>person(x,[['ACCEPT','قبول'],['REMOVE','رد']])).join('')+
      (c.outgoing||[]).map(x=>b('REMOVE:'+x,'لغو درخواست · '+esc(x))).join('')+
      (state.queue?.host&&c.friends?.some(x=>x.grouped&&x.status==='آنلاین')?b('inviteGroup','دعوت جمع ثابت'):'')+
      '<h3>هم‌بازی‌ها</h3>'+(c.friends||[]).map(x=>person(x,[...(state.queue?.host?[['INVITE','دعوت به میز']]:[]),[x.grouped?'ungroup':'groupFriend',x.grouped?'حذف از جمع ثابت':'افزودن به جمع ثابت'],['REMOVE','حذف دوستی'],['BLOCK','مسدود کردن']])).join('')+
      (c.friends?.length?'':'<p>با نام کاربری دوستت رو پیدا کن. بعد از ساخت میز می‌تونی دعوتش کنی.</p>')+
      (c.blocked||[]).map(x=>person(x,[['UNBLOCK','رفع مسدودی']])).join(''))
  }
  function profile(){
    const {user}=status()
    show('account','حساب من',(user?b('avatar',avatar(user.avatar)+' '+esc((status().state.wallet?.wearing||'')+user.displayName)+' · تغییر عکس'):'')+
      (!user?btn('guest','ادامه به‌عنوان مهمان','gold'):'')+
      (!user||user.isGuest?btn('login','ورود با حساب قبلی')+btn('register','ساخت حساب'):'')+
      '<p>نام، تصویر و وضعیت حضورت برای هم‌بازی‌ها دیده می‌شه. نام کاربری و اطلاعات خصوصی رو در پاسخ‌های بازی ننویس.</p>'+
      (user?btn('logout','خروج از حساب')+b('delete','حذف حساب و داده‌ها','danger'):''))
  }
  function career(){
    const {state}=status(),w=state.wallet||{}
    show('career','کارنامه','<article>مجموع · '+fa(w.played||0)+' بازی، '+fa(w.won||0)+' برد</article>'+
      '<article>سطح '+fa(1+Math.floor((w.xp||0)/100))+' · '+fa(w.xp||0)+' تجربه<progress max="100" value="'+((w.xp||0)%100)+'"></progress><p>هفت روز اخیر · '+fa(w.weeklyPlayed||0)+' بازی انسانی · '+fa(w.weeklyWins||0)+' برد</p>'+(w.weeklyWins>=3?'چالش سه برد کامل شد':'تا سه برد هفتگی · '+fa(3-(w.weeklyWins||0))+' برد دیگه')+'</article>'+
      (w.highlights||[]).map(x=>'<p>'+fa(esc(x))+'</p>').join('')+
      Object.entries(state.ratings||{}).map(([game,r])=>b('rank:'+game,name(game)+' · '+fa(r.games)+' بازی · امتیاز '+fa(r.elo))).join('')+b('stats','سابقه و نشان‌های این دستگاه'))
  }
  function shop(){
    const w=status().state.wallet||{}
    show('shop','فروشگاه · '+fa(w.coins||0)+' سکه','<article><h3>جایزهٔ روزانه</h3><p>'+fa(w.streak||0)+' روز پیاپی · هر سه روز ۵۰ سکهٔ اضافه</p>'+(w.claimed?'<p>جایزهٔ امروز رو گرفتی</p>':b('DAILY','دریافت ۲۰ سکهٔ روزانه','gold'))+
      '</article><article><h3>مأموریت‌های امروز</h3>'+(w.missions||[]).map(x=>'<div>'+esc(x.title)+' · '+fa(Math.min(x.done,x.goal))+' از '+fa(x.goal)+' · '+fa(x.reward)+' سکه<progress value="'+x.done+'" max="'+x.goal+'"></progress></div>').join('')+
      '<p>جایزه‌ها خودکار ثبت می‌شن. سقف روزانهٔ بازی انسانی ۱۵۰ و تمرین با ربات ۵ سکه است.</p></article><article><h3>نشان کنار نام</h3><p>این نشان فقط ظاهر اسم تو روی میز رو عوض می‌کنه.</p>'+Object.entries({'🌿':25,'🎯':50,'🦊':75,'⚡':120,'👑':200,'🏆':0}).map(([item,cost])=>{
        const mine=w.items?.includes(item),on=w.wearing===item
        if(!mine&&!cost)return ''
        return '<div class="badgeLine"><span>'+item+'</span>'+ (mine?b('WEAR:'+(on?'':item),on?'برداشتن نشان':'استفاده'):b('BUY:'+item,'خرید و استفاده · '+fa(cost)+' سکه'))+'</div>'
      }).join('')+'</article><article><h3>ظاهر میز و بازیکن</h3><p>وقتی نوبت توئه، همه طرح انتخابی تو رو می‌بینن.</p>'+
      [['rareNova','🐉 آواتار اژدها',150],['clapFire','🔥 چه بازی‌ای!',20],['decoStar','🌟 👏 🌟 برچسب',30],['winxGold','✨ 🏆 ✨ جلوهٔ پیروزی',90],['feltRuby','میز یاقوت',85],['feltIris','میز زنبق',120],['backRuby','پشت کارت یاقوت',40],['backIris','پشت کارت زنبق',65],['feltSpring','میز نوروز',95],['backSpring','پشت کارت نوروز',55],['feltYalda','میز یلدا',105],['backYalda','پشت کارت یلدا',60],['trimAmber','کهربا • صفحه، مهره، تاس، قاب و دوز',70],['trimIce','یخی • صفحه، مهره، تاس، قاب و دوز',70]].map(([item,label,cost])=>{
        const slot=item.slice(0,4),mine=w.items?.includes(item),on=w[slot]===item
        return '<div class="badgeLine"><i class="swatch '+item+'"></i><span>'+label+'</span>'+
          (mine?b('WEAR:'+(on?slot:item),on?'برداشتن':'استفاده'):b('BUY:'+item,'خرید و استفاده · '+fa(cost)+' سکه'))+'</div>'
      }).join('')+'</article>')
  }
  function tables(){
    const {state}=status()
    const entry=(action,symbol,title,hint)=>btn(action,'<i>'+icon(symbol)+'</i><span>'+title+'<small>'+hint+'</small></span><b>‹</b>','tableEntry')
    show('tables','میزهای من',slots('BACKGAMMON').map(x=>btn('resume:BACKGAMMON:'+x.seed,'ادامهٔ '+esc(x.config.title)+' · آفلاین','gold')).join('')+Object.entries(state.openGames||{}).map(([id,label])=>btn('reopen:'+id,esc(label),'gold')).join('')+entry('joinMenu','key','ورود به میز','با کد میز یا لینک دعوت')+entry('privateGames','people','ساخت میز خصوصی','بازی رو انتخاب کن و دوستات رو دعوت کن')+(state.invitations||[]).map(i=>'<article>'+avatar(i.avatar)+esc(i.host)+' · '+name(i.game)+btn('invite'+i.code,'پیوستن')+b('DECLINE:'+i.code,'رد دعوت')+'</article>').join('')+
      (status().user?b('refreshTables','به‌روزرسانی میزهای عمومی')+(state.publicTables||[]).map(r=>'<article>'+avatar(r.avatar)+esc(r.host)+' · '+name(r.game)+' · '+fa(r.size)+' نفر'+btn('invite'+r.code,'ورود به میز عمومی')+'</article>').join(''):'')+
      '<h3>بازی‌های اخیر</h3><div class="shelf">'+read('recentSix',[]).map(id=>library().find(g=>g.game===id)).filter(Boolean).map(g=>
        btn('select-'+g.game,'<img alt="" src="/play/'+bannerPrefix()+guideKey(g.game)+'.webp"><b>'+esc(g.title)+'</b>','tile')).join('')+'</div>')
  }
  function guide(id,step=0){
    if(!id)return show('guides','راهنما','<div class="pageBadge">📖<strong>آموزش بازی‌ها</strong></div><p>هر بازی چطوری بازی می‌شه؟</p>'+library().map(x=>b('guide:'+x.game,
      '<img alt="" src="/play/'+bannerPrefix()+guideKey(x.game)+'.webp">'+esc(x.title)+'<span>⌄</span>','guideRow')).join(''))
    const words=guides[guideKey(id)]||[]
    const clean=words.filter(w=>!/(وای.?فای|هات.?اسپات)/.test(w))
    const count=Math.ceil(clean.length/2)
    const page=(i,t)=>b('lesson:'+id+'@'+i,t)
    const slides=count&&step>=0?'<article><small>مرحلهٔ '+fa(step+1)+' از '+fa(count)+'</small><progress max="'+count+'" value="'+(step+1)+'"></progress><h3>'+esc(clean[step*2])+'</h3><p>'+esc(clean[step*2+1]||'')+'</p><div class="chips">'+(step?page(step-1,'قبلی'):'')+(step+1<count?page(step+1,'بعدی'):btn('select-'+id,'شروع بازی','gold'))+page(-1,'همهٔ قوانین')+'</div></article>':clean.map(w=>w.length<36?'<b>'+esc(w)+'</b>':'<p>'+esc(w)+'</p>').join('')+(count?page(0,'آموزش مرحله‌ای'):'')
    const local=['NAMES','INFILTRATOR','MAFIA','who_am_i'].includes(id)
    const wallet=status().state.wallet||{}
    const preview=['UNO','HOKM','KHAJ','SHELEM','HAFT','JARIME'].includes(id)?
      '<details><summary>پیش‌نمایش میز و پشت کارت</summary><div class="guideTable swatch '+esc(wallet.felt||'')+(id==='SHELEM'?' blue':'')+'"><div class="swatch '+esc(wallet.back||'')+'">'+card()+'</div></div></details>':''
    show('guide',name(id),preview+slides+(local?'<article>در نسخهٔ آفلاین وب گوشی رو نوبتی به نفر بعد بده. برای مشاهدهٔ نقش‌ها حریم همدیگه رو رعایت کنید.</article>':'')+
      (id==='UNO'?[
        ['DRAW_TWO','RED',null,'مثبت دو · نفر بعد خودکار ۲ کارت می‌گیره و نوبتش رد می‌شه.'],
        ['WILD_DRAW_FOUR',null,null,'مثبت چهار و تغییر رنگ · فقط وقتی رنگ فعال رو نداری می‌تونی بازیش کنی. رنگ بعدی رو انتخاب کن. نفر بعد ۴ کارت می‌گیره و نوبتش رد می‌شه.'],
        ['SKIP','BLUE',null,'رد نوبت · نفر بعد یک نوبت بازی نمی‌کنه. توی بازی دونفره دوباره نوبت خودته.'],
        ['REVERSE','GREEN',null,'برعکس · جهت گردش میز عوض می‌شه. اگه دو نفر باشید، دوباره خودت بازی می‌کنی.'],
        ['WILD',null,null,'تغییر رنگ · روی هر رنگی می‌تونی بندازیش و رنگی رو که نفر بعد باید باهاش بازی کنه انتخاب کنی.'],
        ['NUMBER','YELLOW',7,'هفت · تعویض دست · فقط در حالت هفت‌صفر، یک نفر رو انتخاب کن تا همهٔ کارت‌های دستتون با هم عوض بشن.'],
        ['SHIFT','BLUE',null,'ماه • دو رو · رو و پشت همه عوض می‌شن. قرمز و سبز، زرد و آبی جابه‌جا می‌شن. شب مثبت دو سه کارت جریمه داره.'],
        ['BATTERY','YELLOW',null,'صاعقه • جرقه · عددها شارژ می‌دن. صاعقه شارژت رو مصرف می‌کنه و با شارژ کامل روی هر رنگی سه کارت جریمه داره.'],
        ['ASSIST','GREEN',null,'پل • هم‌یار · نوبت مستقیم به هم‌تیمی روبه‌رو می‌رسه.'],
        ['NUMBER','RED',0,'صفر · گردش دست‌ها · فقط در حالت هفت‌صفر، دست هر نفر در جهت فلش میز به نفر بعد می‌رسه.']
      ].map(([kind,color,number,t])=>'<div class="row sample">'+card({kind,color,number})+'<span>'+t+'</span></div>').join(''):'')+
      btn('select-'+id,'انتخاب حالت بازی','gold'))
  }
  function cup(){
    const rounds=read('friendCup',[])
    if(!rounds.length)return show('cup','جام دوستان','<p>۴، ۸ یا ۱۶ نفر یا تیم رو با ویرگول یا خط جدید جدا کن. بعد از هر مسابقه برنده رو روی همین دستگاه انتخاب کن.</p><form data-kind="cup"><textarea name="names" rows="5" required></textarea><button>قرعه‌کشی</button></form>')
    const last=rounds.at(-1),winner=last.length===1
    show('cup','جام دوستان',(winner?'<article>قهرمان · '+esc(last[0])+'</article>':'<p>روی نام برندهٔ هر مسابقه بزن. نتیجه روی همین دستگاه ذخیره می‌شه.</p>')+
      rounds.map((r,j)=>r.length===1?'':'<article><h3>'+(r.length===2?'فینال':'مرحلهٔ '+fa(j+1))+'</h3>'+
      Array.from({length:r.length/2},(_,i)=>{
        const won=rounds[j+1]?.[i]
        return !r[i*2]||!r[i*2+1]?'<p>منتظر نتیجه</p>':chips([0,1].map(n=>won?'<span>'+esc(r[i*2+n])+(won===r[i*2+n]?' ✓':'')+'</span>':b('advance:'+j+'-'+(i*2+n),esc(r[i*2+n]))))
      }).join('')+'</article>').join('')+b('newCup','حذف جام و شروع دوباره','danger'))
  }
  function saveCup(rounds){
    if(!save('friendCup',rounds))return notify('جام ذخیره نشد')
    cup()
  }
  function teams(count=2){
    count=Number(count)||2
    show('teams','تیم‌کشی','<div class="pageBadge">🎰<strong>تیم‌چین</strong></div><p>اسم‌ها رو بنویس، قرعه بزن — بدون بحث و دعوا تیم شید!</p>'+
      '<form data-kind="teams"><input type="hidden" name="names"><input type="hidden" name="count">'+
      '<div class="chips">'+[2,3,4].map(n=>'<button type="button" value="'+n+'">'+fa(n)+' تیم</button>').join('')+'</div>'+
      '<div class="teamFields"></div><button type="button" class="extraName">＋ یه نفر دیگه</button><button type="submit" class="gold"></button></form><section class="drawResult">'+pickedTeams+'</section>')
    const form=dialog.querySelector('form'),fields=form.querySelector('.teamFields'),submit=form.querySelector('[type=submit]')
    const choices=form.querySelectorAll('.chips button')
    function refresh(){
      const names=Array.from(fields.querySelectorAll('input'),el=>el.value.trim()).filter(Boolean)
      form.elements.names.value=names.join('،')
      form.elements.count.value=count
      for(const b of choices)b.setAttribute('aria-pressed',String(+b.value===count))
      submit.disabled=names.length<count
      submit.textContent=submit.disabled?'حداقل '+fa(count)+' اسم لازمه':'قرعه بزن! 🎲'
    }
    function add(value){
      const n=fields.childElementCount+1
      fields.insertAdjacentHTML('beforeend','<label><b>'+fa(n)+'</b><input maxlength="32" placeholder="نفر '+fa(n)+'" aria-label="نفر '+fa(n)+'"></label>')
      fields.lastElementChild.querySelector('input').value=value
    }
    for(const text of picker.split(/[،,\n]/).filter(Boolean))add(text)
    while(fields.childElementCount<4)add('')
    for(const b of choices)b.onclick=()=>{count=+b.value;refresh()}
    form.querySelector('.extraName').onclick=()=>{add('');fields.lastElementChild.querySelector('input').focus()}
    form.oninput=refresh
    refresh()
    if(pickedTeams)dialog.querySelector('.drawResult').scrollIntoView({block:'nearest'})
  }
  async function changePhoto(key){
    const headers={'X-KiBord-Web':'1'}
    let body
    if(key==='photo'){
      headers['Content-Type']='image/jpeg'
      body=await new Promise(resolve=>dialog.querySelector('canvas').toBlob(resolve,'image/jpeg',.84))
    }
    const res=await fetch('/api/v1/me/avatar/'+key,{method:'POST',headers,body})
    if(!res.ok)throw Error('ذخیرهٔ آواتار انجام نشد')
    setUser(await res.json());draw();profile()
  }
  async function crop(file){
    if(!file||!file.type.startsWith('image/')||file.size>16000000)return notify('یک عکس زیر ۱۶ مگابایت انتخاب کن')
    const url=URL.createObjectURL(file)
    photo=new Image()
    try{photo.src=url;await photo.decode()}finally{URL.revokeObjectURL(url)}
    show('crop','برش عکس','<canvas width="256" height="256"></canvas>'+['بزرگ‌نمایی','افقی','عمودی'].map((t,i)=>'<label>'+t+'<input type="range" min="0" max="100" value="'+(i?50:0)+'"></label>').join('')+b('pic:photo','ثبت تصویر','gold'))
    const sliders=[...dialog.querySelectorAll('input')]
    function paint(){
      const [z,x,y]=sliders.map(x=>+x.value/100),w=photo.naturalWidth,h=photo.naturalHeight,a=Math.min(w,h)/(1+z*3)
      dialog.querySelector('canvas').getContext('2d').drawImage(photo,(w-a)*x,(h-a)*y,a,a,0,0,256,256)
    }
    sliders.forEach(s=>s.oninput=paint);paint()
  }
  dialog.addEventListener('change',e=>{if(e.target.type==='file')crop(e.target.files[0]).catch(()=>notify('عکس باز نشد'))})
  let check
  dialog.addEventListener('input',e=>{
    if(e.target.name!=='username'||!dialog.querySelector('#avail'))return
    clearTimeout(check)
    const value=e.target.value.trim(),el=dialog.querySelector('#avail')
    el.textContent=value.length<3?'۳ تا ۲۴ نویسه از حروف انگلیسی، رقم یا زیرخط':''
    if(value.length>=3)check=setTimeout(async()=>{
      try{const r=await request('auth/username-available?u='+encodeURIComponent(value));if(value===e.target.value.trim())el.textContent=r.available?'نام کاربری آزاده':'نام کاربری معتبر یا آزاد نیست'}catch{}
    },600)
  })
  function submit(k,d){
    if(k==='cup'){
      const names=d.names.split(/[،,\n]/).map(s=>s.trim()).filter(Boolean)
      if(![4,8,16].includes(names.length)||new Set(names).size!==names.length||names.some(n=>n.length>32))return notify('۴، ۸ یا ۱۶ نام متفاوت و حداکثر ۳۲ حرفی بنویس')
      for(let i=names.length-1;i>0;i--){
        const j=Math.floor(Math.random()*(i+1))
        ;[names[i],names[j]]=[names[j],names[i]]
      }
      return saveCup([names])
    }
    if(k==='bank')return bank.submit(d)
    if(k==='search')return send('SEARCH',{target:d.target.trim()})
    if(k==='delete'){send('DELETE',{value:d.password||''});dialog.close();return}
    if(k==='teams'){
      const n=+d.count,people=d.names.split(/[،,\n]/).map(s=>s.trim()).filter(Boolean)
      if(new Set(people).size!==people.length||people.length<n)return notify('برای هر تیم حداقل یک اسم متفاوت بنویس')
      for(let i=people.length-1;i;i--){const j=Math.floor(Math.random()*(i+1));[people[i],people[j]]=[people[j],people[i]]}
      picker=d.names;save('teamNames',picker)
      pickedTeams=Array.from({length:n},(_,i)=>'<article>تیم '+fa(i+1)+' · '+people.filter((_,j)=>j%n===i).map(esc).join('، ')+'</article>').join('')
      teams(n)
    }
  }
  const pages={people:friends,career,shop,tables,teams,profile,guide}
  async function act(k,arg){
    const {user,state}=status()
    if(k==='lesson'){const [game,i]=arg.split('@');return guide(game,Number(i))}
    if(k==='watch')return send('WATCH',{target:arg||''})
    if(k==='privacy')return send('PRIVACY',{value:state.contacts?.hidden?'show':'hide'})
    if(k==='lookup')return send('SEARCH',{target:arg})
    if(k==='onlineCup')return send('CUP',{value:arg})
    if(k==='groupFriend'||k==='ungroup')return send('GROUP',{target:arg,value:k==='groupFriend'?'add':'remove'})
    if(k==='inviteGroup'&&state.queue?.host){
      const q=state.queue
      for(const x of state.contacts.friends.filter(x=>x.grouped&&x.status==='آنلاین').slice(0,q.size-q.ready))send('INVITE',{target:x.username})
      return
    }
    if(k==='refreshTables')return send('OPEN')
    if(k==='cup')return cup()
    if(k==='newCup')return confirm('جام فعلی حذف بشه؟')&&saveCup([])
    if(k==='advance'){
      const rounds=read('friendCup',[]),[j,i]=arg.split('-').map(Number),r=rounds[j],pos=Math.floor(i/2)
      if(!r?.[i]||!r[i^1]||rounds[j+1]?.[pos]||!confirm('برد '+r[i]+' ثبت بشه؟'))return
      rounds[j+1]??=Array(r.length/2).fill(null)
      rounds[j+1][pos]=r[i]
      return saveCup(rounds)
    }
    if(k==='tables'&&user)send('OPEN')
    if(pages[k])return pages[k](arg)
    if(k==='avatar')return show('avatar','آواتار',chips('fox panda owl cat lion frog husky duck bear'.split(' ').map(x=>b('pic:'+x,avatar(x))))+'<label>عکس دلخواه<input type="file" accept="image/*"></label>'+b('pic:default','حذف تصویر'))
    if(k==='pic')return changePhoto(arg)
    if(k==='delete')return show('delete','حذف دائمی حساب','<p>حساب، آمار، دوستان و موجودی برای همیشه حذف می‌شن.</p><form data-kind="delete">'+(user.isGuest?'':'<input type="password" required name="password" placeholder="رمز حساب">')+'<label><input type="checkbox" required> حذف دائمی را تأیید می‌کنم</label><button>حذف دائمی</button></form>')
    if(k==='rank')return rank(arg)
    if(k==='ranks')return show('ranks','رتبه‌بندی',b('rank:overall','رتبه‌بندی کلی')+chips(library().filter(x=>!x.party).map(x=>b('rank:'+x.game,esc(x.title)))))
    if(['REMOVE','BLOCK','BUY'].includes(k)&&!confirm(k==='BUY'?'این مورد با سکه‌های بازی خریداری بشه؟':'مطمئنی؟'))return
    if(k==='DECLINE'||k==='DAILY'||k==='BUY'||k==='WEAR')return send(k,{value:arg||''})
    if(['INVITE','ACCEPT','REMOVE','BLOCK','UNBLOCK','FRIEND'].includes(k))return send(k,{target:arg})
    if(k==='offer'&&!user)return notify('برای ارسال پیشنهاد اول وارد شو')
    return bank.act(k,arg)
  }
  return {act,submit,refresh(){
    if(!dialog.open||panel!==dialog.dataset.panel)return
    if(['people','tables','shop'].includes(panel))pages[panel]()
  }}
}