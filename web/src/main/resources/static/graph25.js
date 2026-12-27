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
  return address({ node: id, group:'' })
}

// Een buur wordt het middelpunt van hetzelfde netwerk. De hash bewaart de terugweg.
function networkUrl(label,id) {
  return address({q:label.slice(0,200),offset:0,node:'',group:id})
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
  const canvas = $('#localGraph svg')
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
  if (results[0]?.approximate) $('[role=status]').textContent='Geen exacte treffer. Bedoel je '+results[0].label+'?'
  const explicit=Number(params.get('node'))
  const focus=explicit || Number(params.get('group')) || results[0]?.id
  $('#results').replaceChildren()
  let overview=groupedResults(results.slice(0,size),focus,explicit)
    || (!explicit && q && results.find(n=>n.id===focus))
  if (!explicit && params.get('group') && !overview) {
    // De aangeklikte vermelding kan buiten de eerste pagina vallen.
    overview=(await get('/nodes/'+focus,options)).node
  }
  if (!results.length) $('#results').textContent = 'Geen resultaten. Controleer de zoekterm of bouw de graph opnieuw op.'
  $('#prev').disabled = !offset
  $('#next').disabled = results.length <= size
  $('#prev').onclick = () => { location.hash = address({offset:Math.max(0,offset-size),node:'',group:''}) }
  $('#next').onclick = () => { location.hash = address({offset:offset+size,node:'',group:''}) }
  if (!focus) return
  $('#localGraph').hidden=!!overview
  $('#network').hidden=!overview
  if (overview) {
    $('#detail').hidden=false
    $('h2').textContent=overview.label+' · '+(names[overview.typeId]||overview.typeId)
    $('#sources').replaceChildren(link('Bekijk deze knoop afzonderlijk en beoordeel koppelingen',nodeUrl(overview.id)))
    $('#networkNote').textContent='Verbindingen ophalen…'
    $('#map').replaceChildren()
    $('#events').replaceChildren()
    $('#networkProof').hidden=true
    const network=get('/groups/'+overview.id,options).then(group=>{
      if (options.signal.aborted) return
      drawGroup(overview,group)
      if (params.get('group')) $('#detail').scrollIntoView({block:'start'})
    })
    return Promise.all([network,showClaims({node:overview,sources:[]},options,true)])
  }
  const view=await get('/nodes/'+focus,options)
  render(view)
  await showClaims(view,options)
}

$('#build').onclick = () => update('/rebuild')
$('#search').onsubmit = event => {
  event.preventDefault()
  location.hash = address({q:$('#q').value.trim(),offset:0,node:'',group:''})
}
window.addEventListener('hashchange', () => load().catch(errorMessage))
get('/types').then(types => { names = types; return load() }).catch(errorMessage)

function groupedResults(nodes, focus, explicit) {
  let overview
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
      const main=link(first.label,address({node:'',group:first.id}))
      main.append(make('small',(names[first.typeId]||first.typeId)+' · '+group.length+' vermeldingen op deze pagina'))
      const selected=group.some(n=>n.id===focus)
      if (selected && !explicit) {
        main.className='selectedGroup'
        overview=group.find(n=>n.id===focus)
      }
      box=make('details','')
      box.open=selected
      box.append(make('summary','Vergelijk de vermeldingen'))
      $('#results').append(main,box)
    }
    for (const node of group) {
      const entry=link(node.label,group.length===1?networkUrl(node.label,node.id):nodeUrl(node.id))
      entry.append(make('small',(names[node.typeId]||node.typeId)+' · #'+node.id))
      if (group.length>1 && node.example) entry.append(make('span',node.example))
      if (node.id===focus && (!overview || group.length===1)) entry.setAttribute('aria-current','true')
      box.append(entry)
    }
  }
  return overview
}

function claimCard(c) {
  const card=make('article','')
  card.append(make('strong',c.name+' · '+(names[c.typeId]||c.typeId||'Zonder type')),
    make('p',c.description),make('small',c.status+' · bewijs '+c.proof),
    link('Bron '+c.documentId,'collecties.html?doc='+c.documentId),record('extraction.claim',c.id))
  return card
}

async function showClaims({node,sources},options,overview=false) {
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
    panel.replaceChildren()
    if (!overview) {
      panel.replaceChildren(make('h3','Beweringen bij deze knoop'),...own.map(claimCard))
      panel.append(link('Bekijk graph.fact voor deze knoop','tabellen.html#table=graph.fact&field=node_id&value='+node.id))
      if (!own.length) panel.append(make('p','Geen bewering gevonden in de getoonde selectie.'))
    }
    if (rows.length>100) panel.append(make('p','Alleen de eerste 100 vermeldingen worden getoond.'))
    const groups=new Map()
    for (const c of hits.filter(c=>!ids.has(c.entityId))) {
      const title=names[c.typeId]||c.typeId||'Zonder type'
      if (!groups.has(title)) groups.set(title,[])
      groups.get(title).push(c)
    }
    if (!groups.size) {
      if (overview) panel.textContent='Geen bijbehorende beweringen gevonden.'
      return
    }
    panel.append(make('h3',overview?'Ook in de extractie per onderwerp':'Vergelijkbare namen in de extractie'),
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

// Eén lijn per bewering. Links en rechts verdelen we de buren om de hoogte beperkt te houden.
function showSubjects({members,neighborhood,candidates}) {
  const panel=$('#events')
  const claims=new Map()
  for (const row of neighborhood) {
    if (!claims.has(row.claimId)) claims.set(row.claimId,[])
    claims.get(row.claimId).push(row)
  }
  const events=[...claims.values()].filter(rows=>rows[0].claimType?.startsWith('G'))
  const topics=new Map()
  for(const rows of events) {
    const type=rows[0].claimType
    if(!topics.has(type)) topics.set(type,[])
    topics.get(type).push(rows)
  }
  const bar=make('div','')
  bar.className='topics'
  panel.replaceChildren(bar)
  for(const [type,items] of [...topics].sort(([a],[b])=>a.localeCompare(b))) {
    const box=make('details','')
    box.append(make('summary',(names[type]||type)+' · '+items.length))
    for (const rows of items) {
      const first=rows[0]
      const entry=make('article','')
      entry.append(make('p',first.description),link('Bron '+first.documentId,'collecties.html?doc='+first.documentId),
        record('extraction.claim',first.claimId))
      for(const row of rows) entry.append(' · ',link(row.label,networkUrl(row.label,row.nodeId)))
      box.append(entry)
    }
    bar.append(box)
  }
  const pairs=Object.entries(candidates)
  if (pairs.length) {
    const compare=make('details','')
    compare.append(make('summary','Mogelijk dezelfde identiteit · naam, type en plaats komen overeen'))
    for(const [id,peers] of pairs) {
      const line=make('div','')
      for(const n of [Number(id),...peers]) {
        const node=members.find(m=>m.id===n)
        line.append(link(node.label+' #'+n,nodeUrl(n)),' ')
      }
      compare.append(line)
    }
    panel.append(compare)
  }
  return claims
}

function drawGroup(focus,group) {
  const {members,links}=group
  const claims=showSubjects(group)
  const ids=new Set(members.map(n=>n.id))
  const canvas=$('#map')
  const drawn=new Set(links.map(e=>e.claimId))
  const extra=[...claims.values()].filter(rows=>!drawn.has(rows[0].claimId))
  const count=links.length+extra.length
  const sources=new Set(group.neighborhood.map(r=>r.documentId)).size
  const amount=(n,one,many)=>n+' '+(n===1?one:many)
  $('#networkNote').textContent=[
    amount(members.length,'knoop','knopen'),
    amount(links.length,'directe verbinding','directe verbindingen'),
    amount(claims.size,'bewering','beweringen'),
    amount(sources,'bron','bronnen')
  ].join(' · ')+'.'+(members.length>1?' Naamgenoten kunnen verschillende identiteiten zijn.':'')
  canvas.toggleAttribute('hidden',!count)
  const proof=$('#networkProof')
  proof.hidden=!count
  proof.open=false
  const cards=$('#networkCards')
  cards.replaceChildren(...links.map(evidence))
  for(const rows of extra) {
    const row=rows[0]
    const entry=make('article','')
    entry.id='claim-'+row.claimId
    entry.append(make('strong',names[row.claimType]||row.claimType),make('p',row.description),
      link('Bron '+row.documentId,'collecties.html?doc='+row.documentId),record('extraction.claim',row.claimId))
    for(const person of rows) {
      if(!ids.has(person.nodeId)) entry.append(' · ',link(person.label,networkUrl(person.label,person.nodeId)))
    }
    cards.append(entry)
  }
  if (!count) return
  const height=Math.max(150,Math.ceil(count/2)*83)
  canvas.setAttribute('viewBox','0 0 1000 '+height)
  const marker=svg('marker',{id:'direction',viewBox:'0 0 10 10',refX:10,refY:5,markerWidth:6,markerHeight:6,orient:'auto-start-reverse'})
  marker.append(svg('path',{d:'M0 0 L10 5 L0 10 Z',fill:'#a03d25'}))
  canvas.replaceChildren(marker)
  const sorted=[...links,...extra.map(rows=>({rows,typeId:rows[0].claimType}))]
    .sort((a,b)=>a.typeId.localeCompare(b.typeId))
  const split=Math.ceil(count/2)
  sorted.forEach((edge,i)=>{
    const left=i<split
    const y=height*((left?i:i-split)+.5)/(left?split:count-split)
    const start=left?382:618, end=left?296:704
    const outgoing=edge.origin && ids.has(edge.origin.id)
    const path=svg('path',{d:'M'+start+' '+height/2+' C'+(left?340:660)+' '+height/2+' '+(left?340:660)+' '+y+' '+end+' '+y,
      stroke:'#a03d25','stroke-width':2,fill:'none'})
    if(edge.directed) path.setAttribute(outgoing?'marker-end':'marker-start','url(#direction)')
    if(edge.rows) {
      const row=edge.rows[0]
      const card=svg('a',{href:'collecties.html?doc='+row.documentId})
      card.addEventListener('click',event=>{
        if(event.metaKey || event.ctrlKey || event.shiftKey) return
        event.preventDefault()
        proof.open=true
        const entry=$('#claim-'+row.claimId)
        entry.scrollIntoView({block:'center'})
        entry.animate([{backgroundColor:'#ffe4b2'},{backgroundColor:'transparent'}],1800)
      })
      const x=left?2:704
      card.append(svg('title',{},row.description+' · '+edge.rows.map(r=>r.label).join(', ')),
        svg('rect',{x,y:y-35,width:294,height:70,rx:7,fill:'#fff3df',stroke:'#c99650'}),
        svg('text',{x:x+12,y:y-14,fill:'#843b17'},shortLabel(names[row.claimType]||row.claimType,30)),
        svg('text',{x:x+12,y:y+7,fill:'#132d31'},shortLabel(row.description,30)),
        svg('text',{x:x+12,y:y+26,class:'origin'},'Bron '+row.documentId+' · '+edge.rows.length+' deelnemer(s)'))
      canvas.append(path,card)
      return
    }
    path.append(svg('title',{},edge.description))
    canvas.append(path,neighbor(edge,outgoing?edge.destination:edge.origin,left?2:704,y))
  })
  const center=svg('g',{})
  center.append(svg('rect',{x:382,y:height/2-40,width:236,height:80,rx:10,fill:'#00675e'}))
  center.append(svg('title',{},focus.label))
  center.append(svg('text',{x:500,y:height/2-4,'text-anchor':'middle',fill:'white'},shortLabel(focus.label,22)),
    svg('text',{x:500,y:height/2+20,'text-anchor':'middle',fill:'white'},members.length+(members.length===1?' knoop':' knopen')))
  canvas.append(center)
}

function shortLabel(text,length) {
  return text.length>length ? text.slice(0,length-1)+'…' : text
}

function neighbor(edge,node,x,y) {
  const card=svg('a',{href:networkUrl(node.label,node.id)})
  const relation=names[edge.typeId]||edge.typeId
  card.append(svg('title',{},node.label+' · '+edge.description+' · bron '+edge.documentId))
  card.append(svg('rect',{x,y:y-35,width:294,height:70,rx:7,fill:'#f1f6ef',stroke:'#9cafaa'}))
  card.append(svg('text',{x:x+12,y:y-14,fill:'#993a1d'},shortLabel(relation,30)))
  card.append(svg('text',{x:x+12,y:y+7,fill:'#132d31'},shortLabel(node.label,29)))
  card.append(svg('text',{x:x+12,y:y+26,fill:'#50645c',class:'origin'},shortLabel((names[node.typeId]||node.typeId)+' · bron '+edge.documentId,35)))
  return card
}
