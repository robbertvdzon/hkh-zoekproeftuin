const $ = selector => document.querySelector(selector)
function el(tag, text) {
  const item = document.createElement(tag)
  item.textContent = text
  return item
}
function link(text, href) {
  const a = el('a', text)
  a.href = href
  return a
}
function fold(title, body) {
  const box = el('details','')
  box.append(el('summary',title),body)
  return box
}
async function get(path, signal) {
  const response = await hkhFetch('/api/trial/'+path, {signal,cache:'no-store'})
  if (!response.ok) throw Error('Ophalen mislukt. Controleer het documentnummer en de lokale app.')
  return response.json()
}
function flagForm(hit) {
  const form = el('form','')
  const input = el('input','')
  input.required = true
  input.maxLength = 500
  input.placeholder = 'Waarom ondersteunt de bron dit verband onvoldoende?'
  const save = el('button','Markeren')
  form.append(input,save)
  form.onsubmit = async event => {
    event.preventDefault()
    if (!input.value.trim()) return
    save.disabled = true
    try {
      const response = await hkhFetch('/api/trial/readings/claims/'+hit.claimId+'/flag',{
        method:'POST', headers:{'X-HKH':'local','Content-Type':'text/plain;charset=UTF-8'},body:input.value
      })
      if (!response.ok) throw Error()
      form.replaceChildren(el('strong','Gemarkeerd. Bouw de graph opnieuw op om de wijziging te zien.'))
      const card = form.closest('article')
      card.querySelector('small').textContent = 'Te beoordelen · '+input.value
    } catch {
      save.disabled = false
      form.append(el('em','Opslaan mislukt. Ververs de pagina.'))
    }
  }
  return fold('Buiten de volgende graph houden',form)
}
function renderClaim(hit) {
  const card = el('article','')
  card.append(el('small',[hit.kind,hit.modality,hit.status,'modelzekerheid '+hit.confidence,'citaten '+hit.proofStatus].filter(Boolean).join(' · ')),el('p',hit.description))
  const passages = JSON.parse(hit.passages)
  for (const p of passages) {
    card.append(el('small',p.column_name+' · '+p.start+'–'+p.end), el('blockquote',p.quote))
  }
  if (!passages.length) card.append(el('em','Geen eenduidige vindplaats'))
  if (hit.claimId) card.append(link('Deelnemers','tabellen.html#table=extraction.participant&field=claim_id&value='+hit.claimId))
  if (hit.reason) card.append(el('p',hit.reason))
  if (hit.status==='proef') card.append(flagForm(hit))
  return card
}
async function detail(id, signal) {
  const {source,digest,claims} = await get('readings/document/'+id,signal)
  const fields = el('dl','')
  for (const [field,text] of Object.entries(source.fields)) fields.append(el('dt',field),el('dd',text))
  const box = $('#detail')
  box.replaceChildren(el('small',source.collection+' / '+source.number),el('h2',source.title || 'Document '+id),
    link('Alle kolommen','tabellen.html#table=source.document&field=id&value='+id),' · ',
    link('Entiteiten','tabellen.html#table=extraction.entity&field=document_id&value='+id),' · ',
    link('Koppelingen in de graph','tabellen.html#table=graph.match&field=document_id&value='+id),
    el('p',digest?.summary || 'Nog geen gekozen lezing.'),fold('Volledige openbare bron en OCR',fields))
  if (digest) box.append(fold('Ingekorte tekst',el('p',digest.compressedText)))
  const related = await get('graph/related/'+id,signal)
  if (related.length) {
    const links = el('div','')
    for (const match of related) {
      const row = el('p','')
      row.append(link('Document '+match.documentId,'#id='+match.documentId),
        match.confirmed ? ' · gedeelde knoop ' : ' · mogelijke overeenkomst ',
        link(match.label,'graph25.html#node='+match.nodeId))
      links.append(row)
    }
    box.append(fold('Andere bronnen via de graph ('+related.length+' koppelingen)',links))
  }
  box.append(el('h2','Beweringen en anekdotes ('+claims.length+')'),...claims.map(renderClaim))
}
let active
async function load() {
  active?.abort()
  active = new AbortController()
  const signal = active.signal
  const params = new URLSearchParams(location.hash.slice(1))
  const q = params.get('q') || ''
  const offset = Math.max(0,Number(params.get('offset'))||0)
  $('input').value = q
  $('p[role]').textContent = 'Zoeken…'
  $('#detail').replaceChildren()
  const [sources, hits] = await Promise.all([get('sources?'+new URLSearchParams({q,offset}),signal),
    q && !offset ? get('readings/search?'+new URLSearchParams({q}),signal) : null])
  const items = new Map()
  for (const source of sources) items.set(source.id,{label:source.title || source.number,tag:source.collection+' / '+source.number})
  for (const hit of [...(hits?.claims || []),...(hits?.summaries || [])]) {
    if (!items.has(hit.documentId)) items.set(hit.documentId,{label:hit.description || hit.summary,tag:'Lezing '+hit.documentId})
  }
  const id = Number(params.get('id')) || items.keys().next().value
  const nav = $('#results')
  nav.replaceChildren()
  for (const [key,item] of items) {
    const a = link(item.label.slice(0,110),'#'+new URLSearchParams({q,offset,id:key}))
    a.prepend(el('small',item.tag))
    if (key===id) a.setAttribute('aria-current','page')
    nav.append(a)
  }
  $('#pages').replaceChildren()
  for (const step of [-100,100]) {
    if (step<0 ? offset>0 : sources.length===100)
      $('#pages').append(link(step<0?'Vorige':'Volgende','#'+new URLSearchParams({q,offset:offset+step})))
  }
  $('p[role]').textContent = items.size+' documenten op deze pagina · 100 bronnen per pagina · bij zoeken ook de eerste 100 treffers per lezingsoort op pagina 1'
  if (id) await detail(id,signal)
}
function refresh() {
  load().catch(error => { if (error.name!=='AbortError') $('p[role]').textContent=error.message })
}
$('form').onsubmit = event => {
  event.preventDefault()
  location.hash = new URLSearchParams({q:$('input').value.trim()})
}
window.onhashchange = refresh
refresh()
