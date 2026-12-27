const $ = id => document.getElementById(id)
const pageSize = 20
let offset = 0, pageRequest = 0, selection = 0, reading = 0
let current, relatedOffset = 0

function part(tag, text) {
  const item = document.createElement(tag)
  item.textContent = text
  return item
}

async function api(path, params = {}) {
  const result = await hkhFetch('/api/'+path+'?'+new URLSearchParams(params))
  $('trace').textContent = 'Query '+result.headers.get('X-Query-Id')
  if (!result.ok) throw Error('Aanvraag mislukt (HTTP '+result.status+').')
  return result.json()
}

function error(e) { $('notice').textContent = e.message }
function reference(doc) { return doc.collection+' / '+doc.number }
function address(id) { return '/bronnen.html?id='+encodeURIComponent(id) }
function path(id) { return 'archive/documents/'+encodeURIComponent(id) }

function entry(doc, link) {
  const item = part(link ? 'a' : 'button',doc.title)
  item.prepend(part('small',reference(doc)+' · '+doc.facts+' feiten'))
  if (link) {
    item.href = address(doc.id)
    item.target = '_blank'
    item.rel = 'noopener'
  } else {
    item.dataset.id = doc.id
    item.onclick = ()=>openDocument(doc.id)
  }
  return item
}

async function browse(start, chosen) {
  const request = ++pageRequest
  $('notice').textContent = ''
  $('prev').disabled = $('next').disabled = true
  const rows = await api('archive/documents',{
    q:$('q').value,collection:$('collection').value,offset:start,limit:pageSize+1
  })
  if(request!==pageRequest) return
  offset = start
  const visible = rows.slice(0,pageSize)
  $('list').replaceChildren(...visible.map(row=>entry(row,false)))
  $('prev').disabled = !start
  $('next').disabled = rows.length<=pageSize
  $('range').textContent = visible.length ? (start+1)+' – '+(start+visible.length) : 'Geen resultaten'
  if (chosen || rows.length) return openDocument(chosen || rows[0].id)
  ++selection
  $('record').hidden = true
  history.replaceState(null,'','/bronnen.html')
}

function show(tab) {
  for (const button of document.querySelectorAll('[data-tab]')) {
    const active = tab===button.dataset.tab
    button.setAttribute('aria-pressed',active)
    $(button.dataset.tab).hidden = !active
  }
  if (tab==='related' && !relatedOffset) loadRelated().catch(error)
}

async function openDocument(id) {
  const request = ++selection
  ++reading
  $('record').hidden = true
  $('notice').textContent = ''
  try {
    const [doc,facts] = await Promise.all([api(path(id)),api(path(id)+'/facts')])
    if(request!==selection) return
    current = doc
    history.replaceState(null,'',address(id))
    const meta = JSON.parse(doc.metadata)
    $('ref').textContent = reference(doc)+' · '+doc.status
    $('title').textContent = meta['Titel artikel'] || meta.Titel ||
      [...$('list').children].find(b=>b.dataset.id===id)?.lastChild.textContent || reference(doc)
    $('meta').textContent = [doc.header,JSON.stringify(meta,null,2),doc.notes,doc.model,doc.version].join('\n')
    $('body').textContent = doc.body
    $('context').textContent = ''
    $('claims').replaceChildren(...facts.map(claim))
    document.querySelector('[data-tab="facts"]').textContent = 'Feiten ('+facts.length+')'
    for (const item of $('list').children) item.classList.toggle('active',item.dataset.id===id)
    relatedOffset = 0
    $('links').replaceChildren()
    $('more').hidden = true
    $('record').hidden = false
    show('text')
    if ($('record').getBoundingClientRect().top<0) $('record').scrollIntoView()
  } catch(e) { if(request===selection) error(e) }
}

async function loadRelated() {
  const request = selection
  const start = relatedOffset
  $('more').disabled = true
  const rows = await api('graph/related',{document:current.id,offset:start,limit:11})
  if(request!==selection || start!==relatedOffset) return
  for(const row of rows.slice(0,10)) {
    const item = entry(row.source,true)
    item.append(part('small',row.matches.join(' · ')+' ↗'))
    $('links').append(item)
  }
  relatedOffset += rows.length ? 10 : 1
  if(!rows.length) $('links').textContent = 'Geen gedeelde knoopnamen gevonden.'
  $('more').hidden = rows.length<=10
  $('more').disabled = false
}

function statement(f) {
  return [f.name,f.predicate,f.value || f.dating].join(' → ')+(f.value && f.dating ? ' · '+f.dating : '')
}

function claim(f) {
  const button = part('button',statement(f))
  button.append(part('small','Zekerheid '+f.confidence+' · '+f.reason))
  button.onclick = ()=>highlight(f).catch(error)
  return button
}

async function highlight(f) {
  const request = ++reading
  const quotes = await api(path(f.document)+'/evidence/f'+f.idx)
  if(request!==reading) return
  const chars = Array.from(current.body)
  const fragment = document.createDocumentFragment()
  let cursor = 0
  for (const p of quotes.sort((a,b)=>a.start-b.start)) {
    if(chars.slice(p.start,p.end).join('')!==p.quote) throw Error('Bron gewijzigd. Open de bron opnieuw.')
    if(p.end<=cursor) continue
    fragment.append(chars.slice(cursor,p.start).join(''),part('mark',chars.slice(Math.max(cursor,p.start),p.end).join('')))
    cursor = p.end
  }
  fragment.append(chars.slice(cursor).join(''))
  $('body').replaceChildren(fragment)
  $('context').textContent = statement(f)
  show('text')
  $('body').querySelector('mark').scrollIntoView({block:'center'})
}

document.querySelector('form').onsubmit = event=>{event.preventDefault();browse(0).catch(error)}
$('prev').onclick = ()=>browse(offset-pageSize).catch(error)
$('next').onclick = ()=>browse(offset+pageSize).catch(error)
$('more').onclick = ()=>loadRelated().catch(error)
for (const item of document.querySelectorAll('[data-tab]')) item.onclick = ()=>show(item.dataset.tab)
api('archive/stats').then(data=>{$('stats').textContent=data.documents.toLocaleString('nl-NL')+' bronnen · '+data.facts.toLocaleString('nl-NL')+' feiten'}).catch(error)
browse(0,new URLSearchParams(location.search).get('id')).catch(error)
