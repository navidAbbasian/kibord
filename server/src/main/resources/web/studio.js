export function read(k,d=null){try{return JSON.parse(localStorage.getItem('kb.'+k))??d}catch{return d}}
export function save(k,value){try{if(value==null)localStorage.removeItem('kb.'+k);else localStorage.setItem('kb.'+k,JSON.stringify(value));return true}catch{return false}}
let owner=''
export function bankOwner(user){owner=user&&!user.isGuest?user.id:''}
const bankKey=id=>owner?'personal.'+owner+'.'+id:'bank.'+id
export const banks={kalamz:'kalamz',dor:'words',gandegoo:'gandegoo',NAMES:'esmfamil',esm_famil_sorati:'esmfamilsorati',
  sedasazi:'sedasazi',taboo:'taboo',SPY:'spy',forehead:'forehead',esm_ramz:'esmramz',
  INFILTRATOR:'nofoozi',who_am_i:'whoami'}
const groupIds=['dor','gandegoo','forehead','sedasazi']
const path=id=>'/play/banks/'+banks[id]+'.json'
export function merge(id,source,items){
  for(const item of items){
    const {text,extra,level,group,title}=item
    if(!group){
      const field=id==='SPY'||id==='esm_famil_sorati'?'name':'word'
      if(!source.some(x=>x[field]===text))source.push({[field]:text,similar:extra[0],forbidden:extra})
    }else{
      let c=source.find(c=>c.id===group)
      if(!c&&title){c={id:group,name:title,words:[],questions:[]};source.push(c)}
      if(!c)continue
      const list=id==='sedasazi'?c['words'+level]:id==='gandegoo'?c.questions:c.words
      if(list&&!list.some(x=>(x.text||x)===text))list.push(id==='sedasazi'?text:{text,points:level,level})
    }
  }
  return source
}
export async function sourceFor(id){
  const res=await globalThis.caches?.match(path(id),{cacheName:'kb-approved'}).catch(()=>null)||await fetch(path(id))
  return merge(id,await res.json(),read(bankKey(id),[]))
}
export async function updateBanks(){
  const cache=await caches.open('kb-approved')
  for(const id of Object.keys(banks)){
    const res=await fetch('/api/v1/content/'+banks[id]+'.json',{cache:'no-cache'})
    if(!res.ok||!Array.isArray(await res.clone().json()))throw Error('بانک به‌روز نشد')
    await cache.put(path(id),res)
  }
  save('updated',Date.now())
}
export function studio({bannerPrefix,guideKey,dialog,btn,modal,notify,fa,esc,request,library}){
  let current,index=-1
  const list=()=>{
    modal('بانک محتوا','<h3>بانک واژه‌ها</h3><p>بازی رو انتخاب کن و محتوای خودت رو بساز. فقط پیشنهادهای منتخب برای بررسی عمومی فرستاده می‌شن.</p>'+
      btn('kb:update','↻ به‌روزرسانی بانک عمومی','plain')+'<div class="shelf">'+library().filter(g=>banks[g.game]).map(g=>
        btn('kb:bank:'+g.game,'<img alt="" src="/play/'+bannerPrefix()+guideKey(g.game)+'.webp"><b>'+esc(g.title)+'<small>'+fa(read(bankKey(g.game),[]).length)+' مورد شخصی</small></b>','tile')).join('')+'</div>')
    dialog.dataset.panel='banks'
  }
  async function editor(id,at=-1){
    current=id;index=at
    const items=read(bankKey(id),[]),item=items[index]||{},grouped=groupIds.includes(id)
    const source=grouped?await sourceFor(id):[]
    const levels={dor:[1,2,3],gandegoo:[20,40,60],sedasazi:[2,4,6]}[id]
    const extra=id==='taboo'?5:id==='INFILTRATOR'?1:0
    const options=(xs,v)=>xs.map(([n,t])=>'<option value="'+n+'" '+(n===v?'selected':'')+'>'+fa(t)+'</option>').join('')
    modal(esc(library().find(g=>g.game===id).title),' <form data-kind="bank">'+
      (grouped?'<label>دسته <select name="group">'+options(source.filter(c=>c.id!=='golden'&&!c.goldenWords).map(c=>[c.id,c.name]),item.group)+'</select></label>'+(id==='sedasazi'?'':'<input name="category" maxlength="50" placeholder="یا نام دستهٔ تازه">'):'')+
      (levels?'<label>سطح یا امتیاز <select name="level">'+options(levels.map(v=>[v,v]),item.level)+'</select></label>':'')+
      '<input required name="text" maxlength="'+(id==='gandegoo'?300:['NAMES','kalamz','who_am_i'].includes(id)?30:100)+'" placeholder="متن جدید">'+
      Array.from({length:extra},(_,j)=>'<input required name="extra'+j+'" maxlength="100" placeholder="'+(extra===1?'واژهٔ مشابه':'ممنوعه '+fa(j+1))+'">').join('')+
      '<button class="gold">'+(at<0?'افزودن':'ثبت ویرایش')+'</button></form>'+
      (owner?'<div class="chips">'+btn('kb:uploadBank','ذخیره روی حساب')+btn('kb:pullBank','دریافت از حساب')+'</div>':'')+
      items.map((x,i)=>'<article>'+esc(x.text)+'<div class="chips">'+btn('kb:edit:'+i,'ویرایش')+btn('kb:del:'+i,'حذف')+btn('kb:offer:'+i,'پیشنهاد به بانک')+'</div></article>').join('')+btn('kb:banks','همهٔ بانک‌ها'))
    const form=document.querySelector('form[data-kind=bank]')
    form.elements.text.value=item.text||''
    item.extra?.forEach((x,i)=>form.elements['extra'+i].value=x)
  }
  function submit(d){
    const key=bankKey(current),items=read(key,[]),extra=Object.keys(d).filter(k=>k.startsWith('extra')).map(k=>d[k].trim())
    const text=d.text.trim(),title=d.category?.trim()||''
    if(!text||extra.includes('')||new Set([text,...extra]).size!==extra.length+1)return notify('متن کامل و واژه‌های متفاوت بنویس')
    const group=title?'custom-'+Date.now():d.group||''
    if(items.some((x,i)=>i!==index&&x.group===group&&x.text===text))return notify('این مورد قبلاً ثبت شده')
    const entry={text,extra,level:+d.level||0,group,title:title||items.find(x=>x.group===group)?.title||''}
    items[index<0?items.length:index]=entry
    if(!save(key,items))return notify('فضای ذخیره‌سازی کافی نیست')
    editor(current)
  }
  return {submit,async act(k,arg){
    const key=bankKey(current),items=read(key,[])
    if(owner&&(k==='uploadBank'||k==='pullBank')){
      const upload=k==='uploadBank',id=current,revKey=key+'.revision'
      const game=({NAMES:'esm_famil',SPY:'spy',INFILTRATOR:'nofoozi'})[id]||id
      if(upload&&!confirm('تغییرات این دستگاه با واژه‌های حساب ادغام بشه؟'))return
      const result=await request('content/personal',{game,revision:read(key+".base")?read(revKey,0):0,...(upload?{items,base:read(key+".base",[])}:{})})
      if(key!==bankKey(current))return
      if(!upload){
        if(!result.revision)return notify('هنوز روی حساب ذخیره‌ای نداری')
        if(!confirm(fa(result.items.length)+' مورد روی حساب داری. واژه‌های محلی این بازی جایگزین بشن؟'))return
      }
      if(JSON.stringify(items)!==JSON.stringify(read(key,[])))return notify('ویرایش محلی تغییر کرده. دوباره همگام کن')
      if(!save(key+'.base',result.items))return notify('فضای ذخیره‌سازی کافی نیست')
      if(!save(key,result.items.map(x=>({extra:[],level:0,title:'',group:'',...x}))))return notify('فضای ذخیره‌سازی کافی نیست')
      if(!save(revKey,result.revision))return notify('شمارهٔ نسخه ذخیره نشد')
      await editor(id);notify(upload?'روی حساب ذخیره شد':'نسخهٔ حساب دریافت شد')
      return
    }
    if(k==='banks')return list()
    if(k==='bank')return editor(arg)
    if(k==='edit')return editor(current,+arg)
    if(k==='del'){if(confirm('این مورد حذف بشه؟')){items.splice(+arg,1);save(key,items);return editor(current)}return}
    if(k==='update'){notify('در حال دریافت…');await updateBanks();return notify('بانک‌ها به‌روز شدن')}
    if(k==='offer'){
      const chosen=items[arg]
      const batch=chosen.title&&current==='gandegoo'?items.filter(x=>x.group===chosen.group):[chosen]
      if(chosen.title&&current==='gandegoo'&&![20,40,60].every(n=>batch.some(x=>x.level===n)))return notify('دستهٔ تازه باید سؤال ۲۰، ۴۰ و ۶۰ امتیازی داشته باشه')
      if(!confirm(batch.length>1?'همهٔ '+fa(batch.length)+' سؤال این دسته برای بررسی فرستاده بشه؟':'این مورد برای بررسی عمومی فرستاده بشه؟'))return
      const result=await request('content/suggestions',{game:({NAMES:'esm_famil',SPY:'spy',INFILTRATOR:'nofoozi'})[current]||current,items:batch})
      notify(result.status==='duplicate'?'قبلاً پیشنهاد شده':'برای بررسی ثبت شد')
    }
  }}
}