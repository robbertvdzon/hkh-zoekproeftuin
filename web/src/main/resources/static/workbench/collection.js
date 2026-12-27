const picker=byId('doc'), selector=byId('collection')
let tables
async function rows(name,keys) {
  const table=tables.find(t=>t.name===name)
  const first=await records.page(table,keys)
  for(let page=2;first.rows.length<first.total;page++) {
    const next=await records.page(table,keys,page)
    if (!next.rows.length) break
    first.rows.push(...next.rows)
  }
  return first.rows
}
function judgment(subject,claim,context) {
  const {id,run,history}=context
  const area=make('div')
  const previous=history.filter(h=>h.subject===subject && Number(h.claim_id||0)===(claim||0))
  function show(entry) {
    area.prepend(disclosure(entry.reviewer+' · '+entry.verdict+' · '+entry.created_at,entry.note))
  }
  previous.forEach(show)
  const form=make('form'), choice=make('select'), note=make('input')
  choice.required=true
  choice.add(new Option('Oordeel…',''))
  for (const value of ['goed','twijfel','fout']) choice.add(new Option(value,value))
  note.placeholder='Toelichting'
  note.maxLength=2000
  form.append(choice,note,make('button','Opslaan'))
  form.onsubmit=e=>{
    e.preventDefault()
    busy(async()=>{
      const record={run,subject,claim,verdict:choice.value,note:note.value}
      await api('management/documents/'+id+'/review',{method:'POST',
        headers:{'X-HKH':'local','Content-Type':'application/json'},body:JSON.stringify(record)})
      show({...record,reviewer:'handmatig',created_at:'zojuist'})
      form.reset()
      return 'Oordeel bewaard bij lezing '+run
    })
  }
  area.append(form)
  return area
}
function original(source,raw) {
  const left=byId('source')
  left.replaceChildren(make('small',source.collection+' / '+source.number),make('h2',source.title||'Document '+source.id))
  const fields=make('table')
  for(const [key,value] of Object.entries(raw)) {
    if (['ocr','raw_header','raw_line','description'].includes(key) || !value) continue
    const row=fields.insertRow()
    row.insertCell().textContent=key
    row.insertCell().textContent=value
  }
  const metadata=disclosure('Alle ingevulde velden · lokaal','')
  metadata.append(fields,disclosure('Oorspronkelijke export',raw.raw_header+'\n'+raw.raw_line))
  left.append(metadata)
  for (const [label,text] of [['Beschrijving',raw.description],['OCR',raw.ocr]]) {
    if (text) left.append(make('h2',label),make('p',text))
  }
  if (!raw.ocr && !raw.description) metadata.open=true
  left.scrollTop=0
}
function assess({digest,claims},context) {
  const target=byId('review')
  const ask=make('button','Hele document controleren met Astra')
  ask.onclick=()=>busy(async()=>{
    byId('status').textContent='Astra beoordeelt de openbare velden, teksten en feiten via je abonnement…'
    await api('management/documents/'+context.id+'/advice?run='+context.run,localPost)
    await openDocument()
    return 'Advies opgeslagen. De gegevens zijn ongewijzigd.'
  })
  target.append(ask,make('p','Via Codex · alleen openbare bronvelden. Het advies wijzigt geen feiten.'))
  for (const a of context.history.filter(h=>h.subject==='document').reverse()) {
    const box=disclosure(a.reviewer+' · '+a.created_at,a.note)
    box.append(disclosure('Invoer en tokengebruik',a.input_snapshot))
    target.append(box)
  }
  for(const [topic,label,text] of [['summary','Samenvatting',digest?.summary],['compressed','Compacte tekst',digest?.compressedText]]) {
    const card=make('article')
    card.append(make('small',label),make('p',text||'Ontbreekt'),judgment(topic,null,context))
    target.append(card)
  }
  target.append(make('h2','Feiten en anekdotes · '+claims.length))
  for (const c of claims) {
    const card=make('article')
    card.append(make('small',c.kind+' · '+c.status+' · zekerheid '+c.confidence),make('p',c.description),
      disclosure('Bronpassages · '+c.proofStatus,c.passages))
    if (c.claimId && c.kind!=='anekdote') card.append(judgment('claim',c.claimId,context))
    target.append(card)
  }
}
async function openDocument() {
  const id=Number(picker.value)
  byId('source').replaceChildren()
  byId('review').replaceChildren()
  byId('review').scrollTop=0
  byId('rows').href='werkbank.html?doc='+id
  if (!id) return 'Geen documenten'
  const [data,[raw],runs]=await Promise.all([api('trial/readings/document/'+id),
    rows('source.document',{id}),rows('extraction.run',{document_id:id})])
  original(data.source,raw)
  history.replaceState(null,'','?doc='+id)
  const run=Number(runs.find(r=>r.status==='gekozen')?.id)
  if (!run) return 'Nog geen gekozen lezing.'
  const assessments=await rows('extraction.assessment',{run_id:run})
  assess(data,{id,run,history:assessments.sort((a,b)=>a.id-b.id)})
}
async function loadCollection(id) {
  const name=selector.value
  const [ids,{counts}]=await Promise.all([api('management/documents?collection='+name),api('management?kind=pending&collection='+name)])
  metricsBar({'Documenten':ids.length,'Gelezen':counts.readings,'Feiten':counts.claims,'Te beoordelen':counts.pending,'Onvolledig bewijs':counts.incomplete})
  picker.replaceChildren(...ids.map((n,i)=>new Option((i+1)+' / '+ids.length+' · document '+n,n)))
  if(id && ids.includes(id)) picker.value=id
  return openDocument()
}
selector.onchange=()=>busy(()=>loadCollection())
picker.onchange=()=>busy(openDocument)
function move(n) {
  if (picker.options[picker.selectedIndex+n]) {picker.selectedIndex+=n;picker.onchange()}
}
byId('prev').onclick=()=>move(-1)
byId('next').onclick=()=>move(1)
busy(async()=>{
  tables=(await api('inspection/data')).tables
  const id=Number(params.get('doc'))
  if(id) selector.value=(await api('trial/readings/document/'+id)).source.collection
  return loadCollection(id)
})
