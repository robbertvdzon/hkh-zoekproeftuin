const el = id => document.getElementById(id)
const node = (tag,text='') => Object.assign(document.createElement(tag),{textContent:text})
const type = el('kind')
const post = {method:'POST',headers:{'X-HKH':'local','Content-Type':'application/json'}}
let offset = 0

async function request(path,options) {
  const response = await hkhFetch('/api/management'+path,options)
  if (response.status === 409) throw Error('De invoer is verouderd of het type is ongeldig. Vernieuw de lijst.')
  if (!response.ok) throw Error('Actie mislukt ('+response.status+'). Controleer de invoer en de beheer-API.')
  if (response.status !== 204) return response.json()
}
async function run(action) {
  el('status').textContent = 'Bezig…'
  document.querySelector('main').inert = true
  try { el('status').textContent = (await action()) || '' }
  catch (error) {el('status').textContent = error.message}
  finally {document.querySelector('main').inert = false}
}
function details(label,body) {
  const box=node('details')
  box.append(node('summary',label),node('pre',body))
  return box
}
function metrics(documents,c) {
  const data = [['Gelezen',c.readings+' / '+documents],['Zonder type',c.untyped],['Feiten',c.claims],
    ['Te beoordelen',c.pending],['Bewijs incompleet',c.incomplete]]
  el('metrics').replaceChildren()
  for (const [label,value] of data) {
    const cell=node('div',label)
    cell.append(node('b',value))
    el('metrics').append(cell)
  }
}
function advisor(item) {
  const panel=node('div')
  const ask=node('button','Controleer met Astra · abonnement')
  panel.append(ask)
  ask.onclick=()=>run(async()=>{
    const result=await request('/claim/'+item.id+'/advice',post)
    panel.replaceChildren(node('p',result.model+' · advies zonder automatische wijziging'),
      node('pre',result.answer.text || result.answer),details('Instructies',result.instructions),
      details('Invoer',JSON.stringify(JSON.parse(result.input),null,2)),details('Antwoord',JSON.stringify(result.answer,null,2)))
  })
  return panel
}
function editor(item,types,entity) {
  const form=node('form')
  const replacement=node(entity?'select':'textarea')
  replacement.required=true
  replacement.setAttribute('aria-label',entity?'Entiteittype':'Nieuwe bewering')
  if (entity) {
    replacement.append(new Option('Kies bestaand type',''))
    for (const [id,label] of Object.entries(types)) replacement.append(new Option(label+' · '+id,id))
  } else {
    replacement.value=item.text
    replacement.maxLength=2000
    replacement.rows=3
  }
  const reason=node('input')
  reason.required=true
  reason.maxLength=500
  reason.placeholder='Reden van de correctie'
  form.append(replacement, reason, node('button',entity?'Type toekennen':'Correctie opslaan'))
  form.onsubmit=event=>{
    event.preventDefault()
    if (!entity && replacement.value.trim()===item.text) return
    const action=entity?'Dit type aan deze ene entiteit toekennen?':'Tekst corrigeren en het feit uit de graph halen voor beoordeling?'
    if (!confirm(action)) return
    run(async()=>{
      const body=JSON.stringify({previous:item.text,replacement:replacement.value,reason:reason.value})
      await request('/'+(entity?'entity':'claim')+'/'+item.id,{...post,body})
      await load()
      return 'Wijziging vastgelegd en graph bijgewerkt.'
    })
  }
  return form
}
function card(item,types) {
  const row=node('article')
  const entity=['entity','all'].includes(type.value)
  const source=node('a','Document '+item.documentId+' ↗')
  source.href='/collecties.html?doc='+item.documentId
  source.target='_blank'
  source.rel='noopener'
  row.append(source,node('span',' · #'+item.id+' · '+(item.originalType||'onbekend')+' · '+item.status+' · bewijs '+item.proof+' · zekerheid '+item.confidence),
    node('h2',item.text),details('Bewijs in de bron',JSON.stringify(JSON.parse(item.passages),null,2)))
  if (!entity) row.append(advisor(item))
  const edit=node('details')
  edit.append(node('summary',entity?'Entiteit indelen':'Bewering corrigeren'),editor(item,types,entity))
  if (!entity || item.status==='zonder type') row.append(edit)
  return row
}
async function load() {
  const result=await request('?kind='+type.value+'&offset='+offset+'&collection='+el('collection').value)
  const {documents,counts,items,types}=result
  metrics(documents,counts)
  const total={all:counts.entities,claim:counts.claims,pending:counts.pending,entity:counts.untyped}[type.value]
  if (!items.length && offset) {offset=0;return load()}
  el('position').textContent=total?(offset+1)+'–'+(offset+items.length)+' van '+total:'Geen records'
  el('prev').disabled=!offset
  el('next').disabled=offset+20>=total
  el('items').replaceChildren(...items.map(item=>card(item,types)))
}
el('collection').onchange=type.onchange=()=>{offset=0;run(load)}
el('prev').onclick=()=>{offset-=20;run(load)}
el('next').onclick=()=>{offset+=20;run(load)}
run(load)
