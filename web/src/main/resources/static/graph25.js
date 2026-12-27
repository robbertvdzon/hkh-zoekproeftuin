const $ = selector => document.querySelector(selector)
const api = '/api/trial/graph'
const size = 99
const perPage = 6
let names = {}
let request
let message = ''

function make(tag, text) {
  const item = document.createElement(tag)
  item.textContent = text
  return item
}

function link(text, href) {
  const a = make('a', text)
  a.href = href
  return a
}

function record(table, id, key = 'id') {
  return link(table + ' ' + id, '/tabellen.html#' + new URLSearchParams({ table, field: key, value: id }))
}

function address(changes) {
  const params = new URLSearchParams(location.hash.slice(1))
  for (const [k,v] of Object.entries(changes)) params.set(k, v)
  return '#' + params
}

function nodeUrl(id) {
  return address({ node: id })
}

async function get(path, options) {
  const response = await hkhFetch(api + path, options)
  if (response.status === 404) throw Error('Deze knoop is niet meer actief. Kies een zoekresultaat.')
  if (response.status === 409) throw Error('Deze kandidaat is intussen vervallen. Vernieuw de pagina.')
  if (!response.ok) throw Error('De aanvraag is mislukt. Controleer het lokale log.')
  return response.json()
}

function errorMessage(e) {
  if (e.name !== 'AbortError') $('[role=status]').textContent = e.message
}

async function update(path, decision) {
  const options = { method: 'POST', headers: { 'X-HKH':'local' } }
  if (decision) {
    options.headers = { 'X-HKH':'local', 'Content-Type': 'application/json' }
    options.body = JSON.stringify(decision)
  }
  $('#build').disabled = true
  $('[role=status]').textContent = 'Graph wordt opgebouwd…'
  try {
    const result = await get(path, options)
    message = result.nodes + ' knopen · ' + result.connections + ' verbindingen · ' + result.candidates + ' kandidaten'
    history.replaceState(null, '', address({ node: '', offset: 0 }))
    await load()
  } catch (e) {
    errorMessage(e)
  } finally {
    $('#build').disabled = false
  }
}

function review(candidate) {
  const card = make('article', '')
  card.append(make('p', candidate.reason), record('extraction.entity', candidate.entityId),
    link('Lokale knoop ' + candidate.entityId, nodeUrl(candidate.entityId)),
    link('Voorgestelde knoop ' + candidate.target.id, nodeUrl(candidate.target.id)))
  const form = make('form', '')
  form.className = 'controls'
  const input = document.createElement('input')
  input.placeholder = 'Waarom hoort deze vermelding wel of niet bij de knoop?'
  input.required = true
  input.onkeydown = event => {
    if (event.key === 'Enter') event.preventDefault()
  }
  input.maxLength = 500
  input.pattern = '.*\\S.*'
  const reject = make('button', 'Afwijzen')
  const confirmMatch = make('button', 'Bevestigen')
  form.append(input, reject, confirmMatch)
  form.onsubmit = async event => {
    event.preventDefault()
    if (!event.submitter || $('#build').disabled) return
    const decision = event.submitter === confirmMatch ? 'bevestigd' : 'afgewezen'
    await update('/matches/' + candidate.id, { decision, reason: input.value.trim() })
  }
  card.append(form)
  return card
}

function svg(tag, attributes, text = '') {
  const item = document.createElementNS('http://www.w3.org/2000/svg', tag)
  for (const [key, value] of Object.entries(attributes)) item.setAttribute(key, value)
  item.textContent = text
  return item
}

function box(node, x, y, focus) {
  const item = svg(focus ? 'g' : 'a', focus ? {} : {href: nodeUrl(node.id)})
  const title = node.label + ' · ' + (names[node.typeId] || node.typeId) + ' #' + node.id
  item.append(svg('title', {}, title))
  item.append(svg('rect', { x, y:y-34, width:246, height:68, rx:8, fill:focus?'#00675e':'#f1f6ef', stroke:'#00675e' }))
  const attrs = { x:x+123, 'text-anchor':'middle', fill:focus?'white':'#132d31' }
  const lines = [node.label, (names[node.typeId] || node.typeId) + ' #' + node.id]
  lines.forEach((text, i) => item.append(svg('text', { ...attrs, y:y-4+i*23 }, text.length>23 ? text.slice(0,22)+'…' : text)))
  return item
}

function draw(node, links) {
  const canvas = $('svg')
  const height = Math.max(100, 92 * links.length)
  canvas.setAttribute('viewBox', '0 0 820 ' + height)
  const arrow = svg('marker', {id:'arrow', viewBox:'0 0 10 10', refX:10, refY:5, markerWidth:6, markerHeight:6, orient:'auto-start-reverse'})
  arrow.append(svg('path', {d:'M0 0 L10 5 L0 10 Z', fill:'#a03d25'}))
  canvas.replaceChildren(arrow)
  links.forEach((edge,i) => {
    const outgoing = edge.origin.id === node.id
    const y = 46 + 92*i
    const line = svg('path', {d:'M248 ' + height/2 + ' C300 ' + height/2 + ' 302 ' + y + ' 348 ' + y + ' H572', fill:'none',stroke:'#a03d25','stroke-width':2})
    if (edge.directed) line.setAttribute(outgoing?'marker-end':'marker-start','url(#arrow)')
    const label = names[edge.typeId] || edge.typeId
    canvas.append(line, svg('text', {x:460,y:y-8,fill:'#a03d25','text-anchor':'middle'}, label.length>21?edge.typeId:label),
      box(outgoing?edge.destination:edge.origin,572,y,false))
  })
  canvas.append(box(node,2,height/2,true))
}

function evidence(edge) {
  const card = make('article','')
  const relation = names[edge.typeId] || edge.typeId
  const arrow = edge.directed ? ' → ' : ' — '
  card.append(make('strong',edge.origin.label + arrow + relation + arrow + edge.destination.label),
    make('p', edge.description), record('extraction.claim', edge.claimId),
    record('source.document', edge.documentId), record('extraction.participant', edge.claimId, 'claim_id'))
  return card
}

function showPage(view, start) {
  const links = view.links.slice(start, start + perPage)
  draw(view.node, links)
  $('#proof').replaceChildren(...links.map(evidence))
  $('#count').textContent = links.length
    ? (start+1)+'–'+(start+links.length)+' van '+view.links.length+'. Klik op een buur. Een lijn zonder pijl geeft geen richting aan.'
    : 'Geen lijn tussen twee knopen. Beweringen met één of meer dan twee deelnemers blijven doorzoekbaar.'
  $('#pager').hidden = view.links.length <= perPage
  $('#earlier').disabled = start === 0
  $('#later').disabled = start + perPage >= view.links.length
  $('#earlier').onclick = () => showPage(view,start-perPage)
  $('#later').onclick = () => showPage(view,start+perPage)
}

function render(view) {
  $('#detail').hidden = false
  $('h2').textContent = view.node.label + ' · #' + view.node.id
  $('#sources').replaceChildren()
  for (const source of view.sources) {
    const line = make('p', '')
    line.append(link('Lees bron '+source.documentId,'/lezingen.html#id='+source.documentId),' · ',record('source.document',source.documentId),' · ',record('extraction.entity',source.entityId),
      ' · ',record('extraction.claim',source.claimId),' · ', record('extraction.participant',source.entityId,'entity_id'),
      make('small',source.reason))
    $('#sources').append(line)
  }
  showPage(view, 0)
  $('#review').hidden = !view.candidates.length
  $('#candidates').replaceChildren(...view.candidates.map(review))
}

async function load() {
  request?.abort()
  request = new AbortController()
  const options = {signal:request.signal}
  const params = new URLSearchParams(location.hash.slice(1))
  const q = params.get('q') || ''
  const offset = Math.max(0, parseInt(params.get('offset')) || 0)
  $('#q').value = q
  $('#detail').hidden = true
  $('[role=status]').textContent = message
  message = ''
  const results = await get('?' + new URLSearchParams({q,offset,limit:size+1}), options)
  const focus = Number(params.get('node')) || results[0]?.id
  $('#results').replaceChildren()
  groupedResults(results.slice(0,size),focus)
  if (!results.length) $('#results').textContent = 'Geen resultaten. Controleer de zoekterm of bouw de graph opnieuw op.'
  $('#prev').disabled = !offset
  $('#next').disabled = results.length <= size
  $('#prev').onclick = () => { location.hash = address({offset:Math.max(0,offset-size),node:''}) }
  $('#next').onclick = () => { location.hash = address({offset:offset+size,node:''}) }
  if (!focus) return
  const view=await get('/nodes/'+focus,options)
  render(view)
  await showClaims(view,options)
}

$('#build').onclick = () => update('/rebuild')
$('#search').onsubmit = event => {
  event.preventDefault()
  location.hash = address({q:$('#q').value.trim(),offset:0,node:''})
}
window.addEventListener('hashchange', () => load().catch(errorMessage))
get('/types').then(types => { names = types; return load() }).catch(errorMessage)

function groupedResults(nodes, focus) {
  const groups=new Map()
  for (const node of nodes) {
    const key=node.typeId+' '+node.searchName
    if (!groups.has(key)) groups.set(key,[])
    groups.get(key).push(node)
  }
  for (const group of groups.values()) {
    let box=$('#results')
    if (group.length>1) {
      const first=group[0]
      box=make('details','')
      box.open=group.some(n=>n.id===focus)
      const variants=new Set(group.map(n=>n.label))
      box.append(make('summary',first.label+' · '+(names[first.typeId]||first.typeId)+' · '+group.length+' op deze pagina'))
      if (variants.size>1) box.append(make('small',[...variants].join(' · ')))
      $('#results').append(box)
    }
    for (const node of group) {
      const entry=link(group.length>1?'#'+node.id:node.label,nodeUrl(node.id))
      if (group.length>1 && node.label!==group[0].label) entry.append(' '+node.label)
      if (group.length===1) entry.append(make('small',(names[node.typeId]||node.typeId)+' · #'+node.id))
      if (node.id===focus) entry.setAttribute('aria-current','true')
      box.append(entry)
    }
  }
}

function claimCard(c) {
  const card=make('article','')
  card.append(make('strong',c.name+' · '+(names[c.typeId]||c.typeId||'Zonder type')),
    make('p',c.description),make('small',c.status+' · bewijs '+c.proof),
    link('Bron '+c.documentId,'collecties.html?doc='+c.documentId),record('extraction.claim',c.id))
  return card
}

async function showClaims({node,sources},options) {
  const panel=$('#claims')
  panel.textContent='Beweringen ophalen…'
  const ids=new Set(sources.map(s=>s.entityId))
  const query=new URLSearchParams({name:node.searchName.slice(0,200),selected:sources[0]?.entityId||node.id})
  try {
    const response=await hkhFetch('/api/management/types/'+node.typeId+'/claims?'+query,options)
    if (!response.ok) throw Error()
    const rows=await response.json()
    if (options.signal.aborted) return
    const hits=rows.slice(0,100)
    const own=hits.filter(c=>ids.has(c.entityId))
    panel.replaceChildren(make('h3','Beweringen bij deze knoop'),...own.map(claimCard))
    panel.append(link('Bekijk graph.fact voor deze knoop','tabellen.html#table=graph.fact&field=node_id&value='+node.id))
    if (!own.length) panel.append(make('p','Geen bewering gevonden in de getoonde selectie.'))
    if (rows.length>100) panel.append(make('p','Alleen de eerste 100 vermeldingen worden getoond.'))
    const groups=new Map()
    for (const c of hits.filter(c=>!ids.has(c.entityId))) {
      const title=names[c.typeId]||c.typeId||'Zonder type'
      if (!groups.has(title)) groups.set(title,[])
      groups.get(title).push(c)
    }
    if (!groups.size) return
    panel.append(make('h3','Vergelijkbare namen in de extractie'),
      make('p','Zelfde type met ‘'+node.searchName+'’ in de naam. Controleer per bron of het om dezelfde identiteit gaat.'))
    for (const title of [...groups.keys()].sort((a,b)=>a.localeCompare(b,'nl'))) {
      const group=groups.get(title)
      const box=make('details','')
      box.append(make('summary',title+' · '+group.length),...group.map(claimCard))
      panel.append(box)
    }
  } catch {
    if (!options.signal.aborted) panel.textContent='Beweringen konden niet worden opgehaald.'
  }
}
