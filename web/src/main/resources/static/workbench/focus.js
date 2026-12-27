const focus = [
  ['Collecties','collecties.html','Leg de bron naast de samenvatting, compacte tekst en feiten. Beoordeel zelf of vraag Astra om advies.'],
  ['Entiteiten','kwaliteit.html','Bekijk typen, deel onbekende entiteiten in en corrigeer beweringen.'],
  ['Graph','meten.html?mode=graph','Test verbindingen met een controlevraag en vergelijk een nieuwe opbouw met de actieve graph.'],
  ['Vectorindex','meten.html?mode=vector','Controleer de dekking en zoek vergelijkbare fragmenten vanuit één of drie treffers.'],
  ['Gecombineerd zoeken','meten.html?mode=combined','Vergelijk de gezamenlijke top tien met de resultaten van elke zoekmethode.']
]
const collections = ['archief','artikelen','beeldbank','bidprent','library','objecten','transcripties']
const byId = id => document.getElementById(id)
const make = (tag,text='') => Object.assign(document.createElement(tag),{textContent:text})
const link = (text,href) => Object.assign(make('a',text),{href})
const params = new URLSearchParams(location.search)
const localPost = {method:'POST',headers:{'X-HKH':'local'}}
async function api(path,options) {
  const response = await hkhFetch('/api/'+path,options)
  if (!response.ok) throw Error('Verzoek mislukt ('+response.status+'). Controleer de actieve lezing en de beheerlog.')
  if (response.status!==204) return response.json()
}
async function busy(action) {
  const controls = [...document.querySelectorAll('button:enabled,select:enabled,input:enabled')]
  controls.forEach(c=>c.disabled=true)
  byId('status').textContent='Bezig…'
  try { byId('status').textContent=(await action()) || '' }
  catch(e) { byId('status').textContent=e.message }
  finally { controls.forEach(c=>c.disabled=false) }
}
function metricsBar(entries) {
  byId('metrics').replaceChildren()
  for (const [title,value] of Object.entries(entries)) {
    const cell=make('article')
    cell.append(make('small',title),make('b',value))
    byId('metrics').append(cell)
  }
}
function disclosure(title,content) {
  const box=make('details')
  box.append(make('summary',title),make('pre',content))
  return box
}
const home = byId('focus')
const bar = make('header')
bar.append(link('HKH  /  Actief beheer','index.html'))
for (const [i,[title,url,description]] of focus.entries()) {
  const item=link('',url)
  if (home) item.append(make('small','0'+(i+1)+'   ↗'),make('h2',title),make('span',description))
  else item.textContent=title
  if (location.href.startsWith(item.href)) item.setAttribute('aria-current','page')
  ;(home||bar).append(item)
}
bar.append(link('Alle tabellen ↗','tabellen.html'))
document.body.prepend(bar)
if (byId('collection')) for (const name of collections) byId('collection').add(new Option(name,name))
