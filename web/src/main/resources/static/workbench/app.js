const $ = id => document.getElementById(id)
const node = (tag, text = '') => Object.assign(document.createElement(tag), {textContent:text})
const statusText = text => $('status').textContent = text
const base = '/api/trial/'
let tables, collection, selected, completed, busy = false
const processed = key => completed.has(selected[key])
const title = (key,id) => key + (id ? ' · document ' + id : '')
const post = {method:'POST', headers:{'X-HKH':'local'}}

async function request(path, options) {
  const response = await hkhFetch(base + path, options)
  if (!response.ok) throw Error('Aanvraag mislukt (' + response.status + '). Controleer de lokale proef en de laatste lezing.')
  return response.status === 204 ? null : response.json()
}
async function run(action) {
  if (busy) return
  busy = true
  statusText('Bezig…')
  document.querySelectorAll('button').forEach(b => b.disabled = true)
  try {
    await action()
    if ($('status').textContent === 'Bezig…') statusText('')
  } catch (error) {statusText(error.message)}
  finally {
    busy = false
    document.querySelectorAll('button').forEach(b => b.disabled = false)
  }
}
function button(label, action) {
  const item = node('button', label)
  item.onclick = () => run(action)
  return item
}
function fold(label, value) {
  const item = node('details')
  item.append(node('summary',label))
  if (value !== undefined) item.ontoggle = () => {
    if (!item.open || item.children.length > 1) return
    const text = typeof value === 'string' ? value : JSON.stringify(value,null,2)
    item.append(node('pre',text))
  }
  return item
}
function tab(name) {
  document.querySelectorAll('section').forEach(s => s.hidden = s.id !== name)
  document.querySelectorAll('nav button').forEach(b => b.classList.toggle('active', b.dataset.tab === name))
  if (name === 'imports') return queue()
  if (name === 'calls') return calls()
}
function pages(target, offset, total, size, action) {
  const bar = node('div')
  bar.className = 'line'
  if (offset > 0) bar.append(button('←',()=>action(offset-size)))
  bar.append(node('span',total ? (offset+1)+'–'+Math.min(offset+size,total)+' van '+total : 'Geen resultaten'))
  if (offset+size < total) bar.append(button('→',()=>action(offset+size)))
  target.append(bar)
}
async function selection() {
  selected = await request('files/selected')
  completed = new Set(await request('readings/completed'))
}
async function collections() {
  await selection()
  const counts = await request('files')
  collection ||= counts[0].name
  $('collections').replaceChildren()
  for (const c of counts) {
    const b = button(c.name, async () => {
      collection = c.name
      $('q').value = ''
      await list()
    })
    b.dataset.name = c.name
    b.append(node('b', c.total.toLocaleString('nl-NL')), node('div', c.selected+' geselecteerd'),node('div',c.updates+' uit updates'))
    $('collections').append(b)
  }
  await list()
}
async function list(offset=0) {
  for (const b of $('collections').children) b.classList.toggle('active', b.dataset.name === collection)
  const {rows,total} = await request('files/'+collection+'?'+new URLSearchParams({q:$('q').value,offset}))
  $('list').replaceChildren()
  $('preview').textContent='Kies een regel om alle velden en OCR te bekijken.'
  pages($('list'),offset,total,25,list)
  for (const item of rows) {
    const key = collection+'/'+item.number
    const b = button((item.selected?'✓ ':'')+item.number+' · '+(item.title||'Zonder titel'),()=>preview(key))
    b.append(node('div',item.file+' · regel '+item.line))
    $('list').append(b)
  }
}
async function preview(key) {
  const doc = await request('files/'+key)
  const target = $('preview')
  target.replaceChildren(node('h2',key))
  if (!(key in selected)) target.append(button('Voeg toe aan proefbestanden', async () => {
    await request('files/'+key, post)
    await collections()
    await tab('imports')
    statusText(key+' staat in de selectie. Start de import wanneer je wilt.')
  }))
  else target.append(selected[key] ? button('Bekijk records',()=>show(selected[key])) : button('Naar import',()=>tab('imports')))
  target.append(fold('Originele regel · '+doc.origin+' · '+doc.line,doc.rawLine), fold('OCR · '+(doc.ocr?.length||0)+' tekens',doc.ocr??'Geen OCR'))
  const table = node('table')
  doc.labels.forEach((field,i) => {
    const row = table.insertRow()
    row.insertCell().textContent = field
    row.insertCell().textContent = doc.fields[i] || '—'
  })
  target.append(table)
}
async function queue() {
  await selection()
  const keys = Object.keys(selected)
  const pending = keys.filter(k => !processed(k))
  $('queue').replaceChildren(node('p',pending.length+' te verwerken'))
  for (const key of pending) {
    const row = node('div',title(key,selected[key]))
    row.className = 'line'
    if (selected[key]) row.append(button('Bekijk pogingen',()=>show(selected[key])))
    row.append(button('Start import',()=>importOne(key)))
    $('queue').append(row)
  }
  $('history').replaceChildren()
  for (const key of keys.filter(k=>selected[k]).sort((a,b)=>selected[b]-selected[a]).slice(0,20)) {
    $('history').append(button(title(key,selected[key]),()=>show(selected[key])))
  }
}
async function importOne(key) {
  const method = $('method').value
  if (method==='OpenAI' && !confirm('Eén betaalde OpenAI-aanroep voor '+key+' starten?')) return
  statusText('Bron opslaan · '+key)
  const {documentId} = await request('sources/import/'+key,post)
  statusText('Document '+documentId+' lezen via '+method+'…')
  const result = await request('readings/'+documentId+'?method='+method,post)
  if (!result.error) {
    statusText('Graph bijwerken…')
    await request('graph/rebuild',post)
  }
  await show(documentId)
  statusText(result.error || 'Import voltooid · '+key)
}

const table = name => tables.find(t=>t.name===name)
async function all(name,keys) {
  const data = await records.page(table(name), keys, 1, 100)
  while (data.rows.length < data.total) {
    const next = await records.page(table(name),keys,1+data.rows.length/100,100)
    if (!next.rows.length) break
    data.rows.push(...next.rows)
  }
  return data.rows
}
async function related(name,keys) {
  const ids = [...new Set(keys.filter(Boolean))]
  const batches = await Promise.all(ids.map(id=>all(name,{id})))
  return batches.flat()
}
async function show(id) {
  tab('rows')
  records.clear()
  $('doc').value = id
  $('results').replaceChildren()
  const groups = {'source.document':await all('source.document',{id})}
  const doc = groups['source.document'][0]
  if (!doc) throw Error('Onbekend document')
  groups['source.record'] = await related('source.record',[doc.record_id])
  for (const t of tables.filter(t=>t.references.document_id)) groups[t.name] = await all(t.name,{document_id:id})
  groups['graph.node'] = await related('graph.node',groups['graph.match'].map(r=>r.node_id))
  groups['vector.embedding'] = []
  for (const chunk of groups['vector.chunk']) groups['vector.embedding'].push(...await all('vector.embedding',{chunk_id:chunk.id}))
  groups['ontology.type'] = await related('ontology.type',Object.values(groups).flat().map(r=>r.type_id))
  groups['ontology.alias'] = []
  for (const type of groups['ontology.type']) groups['ontology.alias'].push(...await all('ontology.alias',{type_id:type.id}))
  for (const [name,rows] of Object.entries(groups)) rows.forEach(row=>records.remember(name,row))
  for (const [name,rows] of Object.entries(groups)) {
    const box = fold(name+' · '+rows.length)
    box.ontoggle = () => {
      if (box.open && box.children.length===1) box.append(grid(table(name),rows))
    }
    $('results').append(box)
    box.open = name==='extraction.claim'
  }
}
function grid(t,rows) {
  const wrap = node('div')
  wrap.className = 'scroll'
  if (!rows.length) return node('p','Geen records')
  const grid = node('table')
  wrap.append(grid)
  const header = grid.insertRow()
  for (const key of t.columns) header.append(node('th',key))
  for (const row of rows) {
    const line = grid.insertRow()
    for (const key of t.columns) {
      const field = line.insertCell(), value = row[key], parent = t.references[key]
      if (!value) field.textContent='—'
      else if (parent) {
        const a = node('a',value)
        a.href = '/tabellen.html#'+new URLSearchParams({table:parent,field:'id',value})
        field.append(a)
        records.label(a,tables,parent,value)
      } else if (value.length>120) field.append(fold(value.slice(0,65)+'…',value))
      else field.textContent=value
    }
  }
  return wrap
}
function parse(text) {
  try {return JSON.parse(text)} catch {return text}
}
function callDetails(label, prompt, response) {
  const box = fold(label)
  box.append(fold('Instructies', prompt?.instructions ?? prompt),fold('Invoer',parse(prompt?.input)??'Geen invoer'),fold('Antwoord',parse(response)??'Geen antwoord'))
  return box
}
async function calls(offset) {
  const keys = $('logid').value ? {document_id:$('logid').value} : {}
  const page = n => records.page(table('extraction.run'),keys,1+n/10)
  let data = await page(offset || 0)
  if (offset===undefined && data.total>10) {
    offset = Math.floor((data.total-1)/10)*10
    data = await page(offset)
  }
  $('log').replaceChildren()
  pages($('log'),offset||0,data.total,10,calls)
  for (const r of data.rows) {
    const label = '#'+r.id+' · document '+r.document_id+' · '+r.method+' / '+r.model+' · '+r.status+' · '+r.duration_ms+' ms'
    const box = callDetails(label,parse(r.input_snapshot),r.raw_result || r.error)
    box.append(node('p','Invoer '+(r.input_tokens??'?')+' · uitvoer '+(r.output_tokens??'?')+' tokens'),button('Bekijk records',()=>show(r.document_id)))
    $('log').append(box)
  }
}
async function search() {
  const question = $('question').value.trim()
  if (!question) throw Error('Vul een vraag in')
  $('trace').replaceChildren()
  const steps = await request('trace?answer='+$('answer').checked,{...post,body:question})
  $('trace').append(node('p','Zoekactie '+steps[0].queryId+' · '+steps.reduce((n,s)=>n+s.ms,0)+' ms'))
  for (const [index,step] of steps.entries()) {
    const box = fold((index+1)+' · '+step.name+' · '+step.ms+' ms')
    box.append(node('p',step.explanation))
    const {input,output} = step
    if (input.sql) box.append(node('pre',input.sql),fold('Parameters',input.parameters))
    else if (input.instructions) {
      box.append(fold('Prompt',input.instructions),fold('Invoer',parse(input.input)))
      if (!$('session').childElementCount) $('session').replaceChildren()
      $('session').prepend(callDetails(question+' · '+step.name,input,output))
    } else box.append(fold('Invoer',input))
    box.append(fold('Uitvoer',output))
    if (step.name==='Bronselectie') for (const doc of output) box.append(button(doc.id+' · '+(doc.title||doc.number),()=>show(doc.id)))
    if (output.text) box.append(node('p',output.text))
    box.open = !index || step.name==='Bronselectie' || !!input.instructions
    $('trace').append(box)
  }
}
document.querySelectorAll('nav button').forEach(b => b.onclick = ()=>run(()=>tab(b.dataset.tab)))
$('method').onchange = () => $('price').hidden = $('method').value!=='OpenAI'
for (const [id,action] of Object.entries({filter:()=>list(),lookup:()=>show($('doc').value),logfilter:()=>calls(),ask:search})) {
  $(id).onsubmit = event => {event.preventDefault();run(action)}
}
run(async () => {
  tables = (await (await hkhFetch('/api/inspection/data')).json()).tables
  const query = new URLSearchParams(location.search)
  await tab(['search','calls','imports'].includes(query.get('tab')) ? query.get('tab') : 'files')
  await collections()
  if (query.get('doc')) await show(query.get('doc'))
})
