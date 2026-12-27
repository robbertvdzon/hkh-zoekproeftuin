const $ = id => document.getElementById(id)
const page = 12
let graph = false, offset = 0, selected, request = 0, exploration = 0, reading = 0

function element(tag, text) {
  const item = document.createElement(tag)
  item.textContent = text
  return item
}
function button(text, action) {
  const item = element('button', text)
  item.onclick = action
  return item
}
function report(error) {
  $('notice').textContent = 'Aanvraag mislukt. ' + error.message
}
async function api(path, params = {}, options = {}) {
  const result = await hkhFetch('/api/' + path + '?' + new URLSearchParams(params), options)
  $('trace').textContent = 'Query ' + result.headers.get('X-Query-Id')
  if (!result.ok) throw Error('HTTP ' + result.status + ' · Controleer het lokale log.')
  return result.json()
}
function stats(data) {
  $('stats').textContent = ['documents','entities','facts','fragments'].map((key,i) =>
    data[key].toLocaleString('nl-NL') + ' ' + ['bronnen','entiteiten','feiten','bewijsfragmenten'][i]).join('   ·   ')
}
$('sync').onclick = async () => {
  $('sync').disabled = true
  $('notice').textContent = 'Import loopt…'
  try {
    const data = await api('archive/import', {}, {method:'POST', headers:{'X-HKH':'local','Content-Type':'application/json'},body:'{}'})
    stats(data.inventory)
    await search(0)
    $('notice').textContent = data.changed + ' van ' + data.available + ' bronnen toegevoegd of bijgewerkt.'
  } catch (error) { report(error) }
  finally { $('sync').disabled = false }
}

function mode(showGraph) {
  graph = showGraph
  $('facts').setAttribute('aria-pressed', !graph)
  $('nodes').setAttribute('aria-pressed', graph)
  document.querySelectorAll('.filter').forEach(item => item.hidden = graph)
  document.querySelector('main').classList.toggle('graph', graph)
  $('hint').textContent = graph ? 'Naam, type, uitgaande relatie of bronnummer' : 'Naam, waarde, relatie, citaat of bronnummer'
}
async function search(start, focus) {
  const current = ++request
  ++exploration
  selected = null
  $('panel').hidden = true
  $('notice').textContent = ''
  $('results').replaceChildren()
  $('range').textContent = 'Zoeken…'
  $('prev').disabled = $('next').disabled = true
  const params = {q:$('q').value,collection:$('collection').value,offset:start,limit:page+1}
  if (!graph) Object.assign(params,{predicate:$('predicate').value,confidence:$('confidence').value})
  try {
    const rows = await api(graph ? 'graph/nodes' : 'archive/facts', params)
    if (current !== request) return
    offset = start
    const visible = rows.slice(0,page)
    $('range').textContent = visible.length ? (start+1)+' – '+(start+visible.length) : 'Geen resultaten'
    $('prev').disabled = !start
    $('next').disabled = rows.length <= page
    $('results').replaceChildren(...visible.map(graph ? nodeButton : factCard))
    if (graph && (focus || rows.length)) await explore(focus || rows[0])
  } catch (error) { $('range').textContent = ''; report(error) }
}
function factCard(f) {
  const card = element('article','')
  card.append(element('small',f.collection+' / '+f.number+' · '+f.status+' · zekerheid '+f.confidence),
    element('h3',[f.name,f.predicate,f.value || f.dating].join(' → ')),
    element('p',[f.value && f.dating,f.reason].filter(Boolean).join(' · ')),
    button('Bekijk bewijs',()=>proof(f.document,'f'+f.idx)),
    button('Toon in graph →',()=>{
      mode(true)
      $('q').value = f.number
      $('collection').value = f.collection
      $('direction').value = 'both'
      search(0,{document:f.document,id:'e/'+f.subject})
      $('q').scrollIntoView({block:'center'})
    }))
  return card
}
function nodeButton(n) {
  const item = button(n.name,()=>explore(n))
  item.dataset.node = n.document+'|'+n.id
  item.append(element('small',n.type+' · '+n.document+' / '+n.number))
  return item
}

async function explore(node) {
  const current = ++exploration
  $('panel').hidden = true
  try {
    const data = await api('graph/neighborhood',{document:node.document,node:node.id,depth:$('depth').value,direction:$('direction').value})
    if (current !== exploration) return
    const nodes = new Map(data.nodes.map(n=>[n.id,n]))
    selected = nodes.get(data.focus)
    document.querySelectorAll('[data-node]').forEach(item=>item.classList.toggle('active',item.dataset.node===node.document+'|'+node.id))
    $('focus').textContent = [selected.name, selected.type, data.entityTypes?.[selected.type]].filter(Boolean).join(' · ')
    $('summary').textContent = node.document+' / '+selected.number+' · '+nodes.size+' knopen · '+data.edges.length+' verbindingen'
    $('source').onclick = ()=>proof(node.document,selected.owner)
    const evidence = edge=>proof(node.document,'f'+edge.idx)
    $('edges').replaceChildren(...data.edges.map(edge=>{
      const item = button([nodes.get(edge.origin).name,edge.predicate,nodes.get(edge.destination).name].join(' → '),()=>evidence(edge))
      item.append(element('small',[data.predicateTypes?.[edge.predicate],edge.dating,'zekerheid '+edge.confidence,edge.reason,'Bekijk bewijs ↗'].filter(Boolean).join(' · ')))
      return item
    }))
    draw(nodes,data.edges,evidence)
    $('panel').hidden = false
  } catch (error) { report(error) }
}

// Elke verbinding krijgt één rij. Herhaal de eindknoop bij een cyclus.
function draw(nodes, edges, evidence) {
  const root = {id:selected.id,col:0,row:0}
  const positions = new Map([[root.id,root]])
  const links = edges.map((edge,row)=>{
    const origin = positions.get(edge.origin)
    const destination = positions.get(edge.destination)
    const forward = origin && (!destination || origin.col <= destination.col)
    const from = positions.get(forward ? edge.origin : edge.destination)
    const to = {id:forward ? edge.destination : edge.origin,col:from.col+1,row}
    if (!positions.has(to.id)) positions.set(to.id,to)
    return {edge,from,to,forward}
  })
  // Houd alle afstammelingen van een knoop bij elkaar om kruisende lijnen te vermijden.
  for (const {from,to} of links) (from.children ||= []).push(to)
  let row = 0
  function place(pos) {
    if (!pos.children) { pos.row = row++; return }
    pos.children.forEach(place)
    pos.row = (pos.children[0].row + pos.children.at(-1).row) / 2
  }
  place(root)
  const width = 218 + 416 * Math.max(0,...links.map(link=>link.to.col))
  const svg = shape('svg',{width,height:row*80})
  const marker = shape('marker',{id:'arrow',markerWidth:8,markerHeight:8,refX:7,refY:4,orient:'auto'})
  marker.append(shape('path',{d:'M0 0 L8 4 L0 8 Z',fill:'#00675e'}))
  svg.append(marker)
  const x = pos=>109+416*pos.col
  const y = pos=>40+80*pos.row
  for (const {from,to,forward,edge} of links) {
    const left = x(from)+98, right = x(to)-98
    svg.append(shape('line',{x1:left,y1:y(from),x2:left+16,y2:y(to)}))
    svg.append(shape('line',{x1:forward?left+16:right,y1:y(to),x2:forward?right:left,y2:y(to),'marker-end':'url(#arrow)'}))
    svg.append(label(left+110,y(to),edge.predicate,edge.confidence,'link',()=>evidence(edge)))
  }
  for (const pos of [root,...links.map(l=>l.to)]) {
    const n = nodes.get(pos.id)
    svg.append(label(x(pos),y(pos),n.name,n.type,pos===root?'root':'node',()=>explore(n)))
  }
  $('map').replaceChildren(svg)
  $('map').scrollTo(0,Math.max(0,y(root)-220))
}
function shape(tag,attributes) {
  const item = document.createElementNS('http://www.w3.org/2000/svg',tag)
  for(const [key,value] of Object.entries(attributes)) item.setAttribute(key,value)
  return item
}
function label(x,y,name,detail,style,action) {
  const g = shape('g',{transform:'translate('+x+' '+y+')',class:style,tabindex:0,role:'button'})
  const title = shape('title',{})
  title.textContent = name+' · '+detail
  g.append(title)
  if (style!=='link') g.append(shape('rect',{x:-98,y:-29,width:196,height:58,rx:9}))
  for (const [value,dy] of [[name,-7],[detail,18]]) {
    const text = shape('text',{y:dy})
    text.textContent = value.length>22 ? value.slice(0,21)+'…' : value
    g.append(text)
  }
  g.onclick = action
  g.onkeydown = event=>{if(event.key==='Enter') action()}
  return g
}

async function proof(id,owner) {
  const current = ++reading
  try {
    const path = 'archive/documents/'+encodeURIComponent(id)
    const [doc,quotes] = await Promise.all([api(path),api(path+'/evidence/'+owner)])
    if (current !== reading) return
    $('ref').textContent = doc.collection+' / '+doc.number+' · '+owner+' · '+doc.model
    $('meta').textContent = [doc.header,doc.status,doc.notes,doc.version,JSON.stringify(JSON.parse(doc.metadata),null,2)].join('\n')
    const body = Array.from(doc.body)
    $('proof').replaceChildren()
    const content = document.createDocumentFragment()
    let cursor = 0
    for(const p of quotes.sort((a,b)=>a.start-b.start)) {
      if(body.slice(p.start,p.end).join('')!==p.quote) throw Error('Bron gewijzigd. Zoek opnieuw.')
      $('proof').append(element('blockquote',p.quote))
      if (p.end<=cursor) continue
      content.append(body.slice(cursor,p.start).join(''),element('mark',body.slice(Math.max(p.start,cursor),p.end).join('')))
      cursor = p.end
    }
    content.append(body.slice(cursor).join(''))
    $('body').replaceChildren(content)
    const dialog = document.querySelector('dialog')
    dialog.showModal()
    dialog.scrollTop = 0
    const mark = $('body').querySelector('mark')
    $('proof').append(button('Naar de passage ↓',()=>mark.scrollIntoView({block:'center'})))
  } catch(error) { report(error) }
}
$('close').onclick = ()=>document.querySelector('dialog').close()
$('facts').onclick = ()=>{mode(false);search(0)}
$('nodes').onclick = ()=>{mode(true);search(0)}
$('depth').onchange = $('direction').onchange = ()=>explore(selected)
$('prev').onclick = ()=>search(offset-page)
$('next').onclick = ()=>search(offset+page)
document.querySelector('form').onsubmit = event=>{event.preventDefault();search(0)}
api('archive/stats').then(stats).catch(report)
search(0)
