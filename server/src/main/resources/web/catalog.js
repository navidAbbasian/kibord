export const extras=[
  ['kalamz','کَلَمز','۴ تا ۲۰'],['dor','دُور','۴ تا ۱۲'],['gandegoo','گنده گو','۴ یا ۶'],
  ['esm_famil_sorati','اسم فامیل سرعتی','۲ تا ۸'],['sedasazi','صداشو درار','حداقل ۴'],
  ['taboo','کلمه ممنوعه','حداقل ۴'],['forehead','حدس روی پیشونی','حداقل ۴'],
  ['esm_ramz','اسم‌رمز','حداقل ۴'],['proverb','ضرب‌المثل نصفه','حداقل ۴'],['who_am_i','من کی‌ام؟','۲ تا ۸']
].map(([game,title,range])=>({game,title,range,party:true,onlyLocal:true}))
const order='UNO BACKGAMMON kalamz LUDO NAMES HOKM dor DOOZ MAFIA SHELEM KHAJ HAFT JARIME SPY INFILTRATOR'.split(' ')
const priority=g=>order.includes(g.game)?order.indexOf(g.game):100
export function catalog(games,tab){
  return [...games,...extras].filter(g=>tab==='online'?!g.onlyLocal:tab==='party'?g.party:
    tab==='board'?['DOOZ','BACKGAMMON','LUDO'].includes(g.game):
    tab==='cards'?['UNO','HOKM','KHAJ','SHELEM','HAFT','JARIME'].includes(g.game):true)
    .sort((a,b)=>priority(a)-priority(b))
}
export const tabs={all:'همه',online:'آنلاین',offline:'آفلاین',cards:'کارتی',board:'رومیزی',party:'دورهمی'}
