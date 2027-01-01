export const sourceFor = async () => (await fetch('./words.json')).json()

export const read=(key,fallback)=>key==='prefs'?{...fallback,style:document.documentElement.dataset.style,mode:'dark',sound:false}:fallback
export const save=()=>{}
