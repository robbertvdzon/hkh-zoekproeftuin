const $ = id => document.getElementById(id)
const input = document.querySelector('input')
const labels = {combined:'Gecombineerd',facts:'Feiten',compact:'Compact','compact-fuzzy':'Compact fuzzy',exact:'Exact',fuzzy:'Fuzzy',graph:'Graph',vector:'Vector'}
const help = {
  combined:'Punten per bron = gewicht / (5 + positie). Vector weegt 1,5 en de andere routes 1. Een score is geen zekerheid.',
  facts:'BM25 op claims met volledige vindplaatsen.',
  compact:'BM25 op samenvatting en compacte tekst.',
  'compact-fuzzy':'Woordgelijkenis vanaf 0,48 op beide teksten.',
  exact:'BM25 op openbare velden en OCR.',
  fuzzy:'Som van woordgelijkenissen vanaf 0,48. De genoemde termen zijn je zoekwoorden.',
  graph:'Twee punten voor een woord in een knoopnaam of één in een verbinding. Elk woord telt eenmaal.',
  vector:'De beste passage per bron op basis van cosinusgelijkenis. Ook een zwakke overeenkomst kan in de lijst staan.'
}
const headers = {'X-HKH':'local','Content-Type':'application/json'}
let data, method, count
function element(tag,text) {
  const item = document.createElement(tag)
  item.textContent = text
  return item
}
async function index(build=false) {
  $('build').disabled = true
  try {
    $('index').textContent = build ? 'Index wordt aangevuld…' : 'Index laden…'
    const response = await hkhFetch('/api/trial/vector',{method:build?'POST':'GET',headers})
    if (!response.ok) throw Error()
    const state = await response.json()
    $('index').textContent = 'Lokale vectorindex · '+state.indexed+' van '+state.documents+' bronnen · '+state.model
    $('build').hidden = !state.model || state.indexed === state.documents
  } catch {
    $('index').textContent = 'Index niet beschikbaar. Controleer de modelinstelling en de beheerapp.'
    $('build').hidden = true
  } finally { $('build').disabled = false }
}
function card(hit,position) {
  const doc = data.documents[hit.documentId]
  const article = document.createElement('article')
  article.append(element('small',position+' · '+doc.collection+' / '+doc.number+' · '+hit.score.toFixed(5)+' · '+hit.reason))
  const title = document.createElement('h2')
  const link = element('a',doc.title || 'Document '+hit.documentId)
  link.href = 'lezingen.html#id='+hit.documentId
  title.append(link)
  const ranks = document.createElement('div')
  let fragment = hit.passage
  for (const route of data.rankings.slice(1)) {
    const rank = route.hits.findIndex(h=>h.documentId===hit.documentId)
    if (rank<0) continue
    const match = route.hits[rank]
    const vote = hit.contributions.find(c=>c.method===route.method)
    const name = labels[route.method]+' #'+(rank+1)+' · '+match.score.toFixed(3)
    const badge = element('span',name+(vote?' → +'+vote.points.toFixed(5):''))
    badge.title = match.reason
    ranks.append(badge)
    if (match.nodeId) {
      const node = element('a','Bekijk knoop')
      node.href = 'graph25.html#node='+match.nodeId
      ranks.append(node)
    }
    if (route.method==='vector' && method==='combined') fragment = match.passage
  }
  article.append(title)
  const fieldNames = {photo_date:'fotodatering', publication_year:'publicatiejaar',
    document_date:'documentdatum', description:'beschrijving', title:'titel', ocr:'OCR'}
  for (const [year,fields] of Object.entries(doc.yearFields || {})) {
    const found = fields.map(key=>fieldNames[key] || key).join(', ')
    article.append(element('strong',year+' · '+(found || 'niet letterlijk gevonden')))
  }
  article.append(element('p',fragment || doc.snippet),ranks)
  if (doc.claims.length || doc.stories.length) {
    const details = document.createElement('details')
    details.append(element('summary','Selectie uit deze bron · '+doc.claims.length+' beweringen · '+doc.stories.length+' anekdotes'))
    doc.claims.forEach(text=>details.append(element('p','Bewering · '+text)))
    doc.stories.forEach(text=>details.append(element('p','Anekdote · '+text)))
    article.append(details)
  }
  return article
}
function show(selected,limit=10) {
  method = selected
  count = limit
  $('methods').replaceChildren()
  for (const route of data.rankings) {
    const total = route.method==='combined' && data.selectedIds && !$('all').checked
      ? data.selectedIds.length : route.hits.length
    const button = element('button',labels[route.method]+' · '+(route.issue?'uitgevallen':total))
    button.className = method===route.method?'':'light'
    button.setAttribute('aria-pressed',String(method===route.method))
    button.onclick = ()=>show(route.method)
    $('methods').append(button)
    if (method!==route.method) continue
    $('info').textContent = (route.issue || help[method])+' · '+route.durationMs+' ms '+(method==='combined'?'voor samenvoegen':'')
    const hits = visibleHits(route)
    $('results').replaceChildren(...hits.slice(0,count).map(hit=>card(hit,route.hits.indexOf(hit)+1)))
    if (!route.issue && !route.hits.length) $('results').append(element('p','Geen treffers.'))
    $('more').hidden = count>=hits.length
  }
}
function visibleHits(route) {
  const available = route.method==='combined' && Array.isArray(data.selectedIds)
  $('selection').hidden = !available
  if (!available) return route.hits
  const selected = route.hits.filter(hit=>data.selectedIds.includes(hit.documentId))
  $('summary').textContent = selected.length
    ? selected.length+' van de eerste '+Math.min(10,route.hits.length)+' geselecteerd. De nummers geven de oorspronkelijke plaats aan.'
    : 'Geen sterke treffer in de eerste tien. Andere bronnen kunnen alsnog bruikbaar zijn.'
  return $('all').checked ? route.hits : selected
}
$('all').onchange = ()=>show('combined')
async function search() {
  const text = input.value.trim()
  const submit = document.querySelector('form button')
  if (submit.disabled) return
  submit.disabled = true
  $('all').checked = false
  $('selection').hidden = true
  $('status').textContent = 'Vier zoekroutes vergelijken…'
  $('more').hidden = true
  for (const id of ['methods','results','issue','info']) $(id).replaceChildren()
  try {
    const response = await hkhFetch('/api/trial/search',{method:'POST',headers,body:JSON.stringify({text})})
    if (!response.ok) throw Error(response.status===400?'Geef een zoekvraag met letters of cijfers.':'Zoeken mislukt.')
    data = await response.json()
    $('status').textContent = data.terms.join(' · ')+'  /  '+data.durationMs+' ms op de server  /  log '+response.headers.get('X-Query-Id')
    const issues = data.rankings.filter(r=>r.issue).map(r=>labels[r.method])
    if (issues.length) $('issue').textContent='Niet meegenomen in de combinatie — '+issues.join(', ')
    show('combined')
  } catch (e) {
    $('status').textContent = ''
    $('issue').textContent = e.message
  } finally { submit.disabled = false }
}
$('build').onclick = ()=>index(true)
$('more').onclick = ()=>show(method,count+10)
document.querySelector('form').onsubmit = event=>{
  event.preventDefault()
  history.replaceState(null,'','#'+encodeURIComponent(input.value.trim()))
  search()
}
index()
if (location.hash) {
  input.value = decodeURIComponent(location.hash.slice(1))
  search()
}
