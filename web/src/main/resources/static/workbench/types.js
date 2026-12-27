const kinds = {E:'Entiteiten',G:'Gebeurtenissen',R:'Relaties'}
const normalize = term => term.trim().toLowerCase().replace(/\s+/g,' ')
const terms = type => [type.name,...type.aliases].map(normalize)
let catalog, kind, selected
function button(label, action, active=false) {
  const b=make('button',label)
  b.onclick=action
  if (active) b.className='active'
  return b
}

function showCategory(key) {
  kind=key
  byId('tabs').replaceChildren()
  for (const [k,name] of Object.entries(kinds)) {
    const total=catalog.filter(t=>t.kind===k).length
    byId('tabs').append(button(name+' · '+total,()=>showCategory(k),k===key))
  }
  byId('q').value=''
  filterTypes()
}

function filterTypes() {
  const word=normalize(byId('q').value)
  const filter=byId('usage').value
  const visible=catalog.filter(t=>t.kind===kind &&
    [t.id,t.name,...t.aliases,...t.inverse].some(x=>normalize(x).includes(word)) &&
    (!filter || {used:t.records,empty:!t.records,shared:t.shared.length}[filter]))
  if (!visible.includes(selected)) selected=visible[0]
  byId('status').textContent=visible.length+' typen · Een record telt per bron mee. Dezelfde identiteit kan vaker voorkomen.'
  byId('rows').replaceChildren(...visible.map(t=>{
    const row=make('tr'), cell=make('td')
    cell.append(button(t.name,()=>{selected=t; filterTypes()},t===selected),make('small',' '+t.id))
    row.append(cell,make('td',t.aliases.join(', ')||'—'),make('td',t.records),make('td',t.documents))
    return row
  }))
  const panel=byId('detail')
  panel.replaceChildren()
  panel.scrollTop=0
  if (!selected) return
  history.replaceState(null,'','?type='+selected.id)
  panel.append(typeCard(selected),comparison(selected))
  const list=make('div')
  panel.append(list)
  examples(selected,list,0)
}

function typeCard(t) {
  const box=make('article')
  box.append(link(t.id,'tabellen.html#table=ontology.type&field=id&value='+t.id),make('h2',t.name))
  if (t.definition) box.append(make('p',t.definition))
  if (t.direction) box.append(make('p',t.direction))
  if (t.aliases.length) box.append(make('p','Ook zoeken op '+t.aliases.join(', ')))
  if (t.inverse.length) box.append(make('p','Omgekeerd · '+t.inverse.join(', ')))
  box.append(make('strong',t.records+' records in '+t.documents+' bronnen'))
  return box
}

function comparison(t) {
  const box=make('details'), select=make('select'), other=make('div')
  box.append(make('summary','Vergelijk typen · '+t.shared.length+' met een gedeelde zoekterm'),
    make('p','Controleer of de betekenis overeenkomt. Een specifiek type kan ook een bredere zoekterm hebben.'),select,other)
  select.setAttribute('aria-label','Vergelijk met')
  select.add(new Option('Kies een tweede type',''))
  for (const x of new Set([...t.shared,...catalog.filter(x=>x.kind===kind && x!==t)]))
    select.add(new Option(x.name+' · '+x.id+(t.shared.includes(x)?' · gedeelde term':''),x.id))
  select.onchange=()=>{
    other.replaceChildren()
    const x=catalog.find(x=>x.id===select.value)
    if (!x) return
    const list=make('div')
    other.append(typeCard(x),link('Open '+x.name,'?type='+x.id),list)
    examples(x,list,0)
  }
  return box
}

async function examples(t,list,offset) {
  if (!t.records) return list.textContent='Geen voorbeeld in de huidige selectie.'
  list.textContent='Voorbeelden ophalen…'
  try {
    const data=await api('management/types/'+t.id+'?offset='+offset)
    const nav=make('nav')
    if (offset) nav.append(button('Vorige',()=>examples(t,list,offset-20)))
    nav.append(make('strong',(offset+1)+'–'+(offset+data.length)+' van '+t.records))
    if (offset+20<t.records) nav.append(button('Volgende',()=>examples(t,list,offset+20)))
    list.replaceChildren(nav)
    for (const {item,source,title} of data) {
      const row=make('article')
      const table=t.kind==='E'?'entity':'claim'
      row.append(link(source,'collecties.html?doc='+item.documentId),' · ',
        link('#'+item.id,'tabellen.html#table=extraction.'+table+'&field=id&value='+item.id),
        make('p',item.label),make('small',item.confidence))
      if (title) row.prepend(make('p',title))
      if (t.kind==='E') row.append(' · ',link('Zoek in graph','graph25.html#q='+encodeURIComponent(item.label)))
      list.append(row)
    }
  } catch(e) { list.textContent=e.message }
}

api('management/types').then(({types,usage})=>{
  const counts=new Map(usage.map(u=>[u.typeId,u]))
  catalog=types.map(t=>({...t,records:0,documents:0,...counts.get(t.id),terms:terms(t)}))
  for (const t of catalog)
    t.shared=catalog.filter(x=>x!==t && x.kind===t.kind && x.terms.some(term=>t.terms.includes(term)))
  selected=catalog.find(t=>t.id===params.get('type'))
  showCategory(selected?.kind||'E')
  byId('rows').querySelector('.active')?.scrollIntoView({block:'nearest'})
  byId('q').oninput=byId('usage').onchange=filterTypes
}).catch(e=>byId('status').textContent=e.message)
