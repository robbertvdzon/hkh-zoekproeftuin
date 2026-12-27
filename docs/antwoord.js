// Geënsceneerde tijdlijn. Geen zoekopdracht, historische data of modelverkeer.
const el=id=>document.getElementById(id)
const text=(id,value)=>{el(id).textContent=value}
const line=(tag,value)=>Object.assign(document.createElement(tag),{textContent:value})
let timer, tick, paused, events
function source(number,name,quote) {
  const panel=line('details','')
  panel.append(line('summary','['+number+'] '+name+' · bekijk fragment'),line('blockquote',quote))
  el('sources').append(panel)
}
function fact(value) {
  el('facts').append(line('p',value))
  text('count',el('facts').children.length+' gevonden')
}
function write(id,value,start) {
  const words=value.split(' ')
  words.forEach((word,i)=>events.set(start+i,()=>el(id).append(word+' ')))
}
function start() {
  clearInterval(timer)
  tick=0
  paused=false
  const mixed=el('scenario').value==='mixed'
  const none=el('scenario').value==='none'
  for(const id of ['sources','facts','intro','edit','tail','audit']) el(id).replaceChildren()
  el('edit').className=el('badge').className=''
  el('follow').hidden=true
  el('pause').disabled=false
  text('pause','Pauze')
  text('answer','De bouw begon vermoedelijk in 18X1.')
  text('badge','Ongeverifieerd · bronnen controleren…')
  text('stage','Bronnen selecteren…')
  text('count','Bronnen raadplegen…')
  el('bar').style.width='0%'
  events=new Map()
  events.set(8,()=>{
    if(none) {
      text('badge','Geen bevestiging gevonden')
      text('answer','De graph noemt 18X1. We konden dat jaartal niet staven.')
      text('stage','Onvoldoende bewijs')
      text('count','Geen onderbouwde feiten')
      text('intro','Er zijn geen geschikte passages om een artikel op te baseren.')
      return
    }
    source(1,'Bouwverslag','In 18X1 werd begonnen met de bouw. In het voorjaar legde men de eerste steen.')
    text('badge','Geverifieerd op 1 bron · controle loopt')
    el('badge').className='ok'
    text('answer','De bouw begon in 18X1. [1]')
    fact('Begin van de bouw in 18X1. [1]')
    text('stage','Concept schrijven…')
  })
  if(!none) {
    events.set(15,()=>fact('Eerste steen gelegd in het voorjaar. [1]'))
    write('intro','Het bouwverslag beschrijft hoe in het voorjaar van 18X1 de eerste steen van de kerk werd gelegd. [1]',16)
    events.set(27,()=>{
      source(2,'Dagboek',mixed?'In 18X0 begon de bouw. De deuren gingen open in 18X2.':'De bouw begon in 18X1. De deuren gingen open in 18X2.')
      text('badge',mixed?'Twijfel · 1 bevestiging en 1 afwijkende bron':'Geverifieerd op 2 bronnen')
      if(mixed) el('badge').className=''
      text('answer',mixed?'Het bouwverslag noemt 18X1, het dagboek 18X0. [1, 2]':'De bouw begon in 18X1. [1, 2]')
      fact(mixed?'Afwijkend beginjaar in het dagboek, 18X0. [2]':'Ook het dagboek noemt 18X1. [2]')
    })
    events.set(36,()=>fact('Opening in 18X2. [2]'))
    write('edit','De bouw was in 18X2 voltooid.',40)
    write('tail',mixed?'De bronnen verschillen over het beginjaar. [1, 2]':'Het dagboek bevestigt het beginjaar uit het bouwverslag. [1, 2]',48)
    events.set(64,()=>{text('stage','Broncontrole · 1 van 3');text('audit','Eerste steen gecontroleerd aan de hand van het bouwverslag. [1]')})
    events.set(76,()=>{
      text('stage','Broncontrole · 2 van 3')
      el('edit').className='before'
      text('audit','Het dagboek noemt de opening. Of de bouw toen voltooid was, staat er niet. [2]')
    })
    events.set(96,()=>{
      text('edit','Volgens het dagboek gingen de deuren in 18X2 open. [2]')
      el('edit').className='after'
      text('stage','Broncontrole · 3 van 3')
    })
    events.set(110,()=>{
      el('edit').className=''
      text('stage',mixed?'Gecontroleerd · jaartal betwist':'Gecontroleerd · 1 wijziging')
      const changes=line('details','')
      changes.append(line('summary','Bekijk de correctie'),line('del','De bouw was in 18X2 voltooid.'),line('p','De bron bevestigt alleen de opening. Daarom is de zin aangepast. [2]'))
      el('audit').replaceChildren(changes)
    })
  }
  timer=setInterval(()=>{
    if(paused) return
    tick++
    events.get(tick)?.()
    if(!none) el('bar').style.width=Math.min(100,tick/110*100)+'%'
    if(tick===(none?12:112)){
      clearInterval(timer)
      el('follow').hidden=false
      el('pause').disabled=true
    }
  },130)
}
el('pause').onclick=()=>{paused=!paused;text('pause',paused?'Verder':'Pauze')}
el('restart').onclick=el('scenario').onchange=start
start()
