const el = id => document.getElementById(id)
const api = '/api/ontology'
let snapshot, signature, kind='E'
const dollars = value => 'US$ '+(value/1e6).toFixed(4).replace('.',',')
const labels = {DRAFT:'Concept · wacht op goedkeuring',RUNNING:'Bezig',PAUSED:'Gepauzeerd',ERROR:'Gestopt voor controle',DONE:'Afgerond'}
function tag(name,text=''){
    const node=document.createElement(name)
    node.textContent=text
    return node
}
function details(title){
    const row=tag('details')
    row.append(tag('summary',title))
    return row
}
async function load(path=''){
    const response=await fetch(api+path)
    if(!response.ok) throw Error(response.status)
    return response.json()
}
function expandable(title,path,render){
    const row=details(title)
    row.ontoggle=async()=>{
        if(!row.open || row.children.length>1) return
        try { render(row,await load(path)) }
        catch { row.append(tag('p','Laden mislukt. Vernieuw de pagina.')) }
    }
    return row
}
function request(id,title){
    return expandable(title,'/calls/'+id,(row,data)=>row.append(tag('pre',JSON.stringify(data[0],null,2))))
}
function evidence(row,hits,type){
    if (type.name === 'Persoon') {
        const publishers = hits.filter(h => ['9:Uitgever','24:Uitgever'].includes(h.field))
        if (publishers.length) {
            const review = details('Controleer persoonsherkenning bij uitgevers ('+publishers.length+')')
            for (const hit of publishers) {
                const other = hits.some(h => h.source_id === hit.source_id && !publishers.includes(h))
                review.append(tag('p',hit.source_id+' · '+(other?'ook ander bewijs':'alleen uitgeversveld')),
                    tag('blockquote',hit.evidence))
            }
            row.append(review)
        }
    }
    if(!hits.length) row.append(tag('p','Nog geen bewijs.'))
    for(const h of hits) {
        row.append(tag('p',h.source_id+' · '+h.title),tag('blockquote',h.evidence),
            tag('p',h.reversed?'Omgekeerde leesrichting':'Letterlijk aangetroffen term · '+h.term),
            h.field ? tag('small','Vast veld · '+h.field) : request(h.call_id,'Bekijk '+h.term+' in aanvraag '+h.call_id))
    }
}
function branch(type,term,opened){
    const children=snapshot.types.filter(t=>t.parent===type.id).map(t=>branch(t,term,opened)).filter(Boolean)
    const aliases=type.aliases.join(', ')
    const inverse=type.reverse_terms.join(', ')
    if(!children.length && !(type.name+' '+aliases+' '+inverse).toLowerCase().includes(term)) return null
    const status=type.status==='ACTIVE'?'':' · '+type.status
    const row=details(type.name+' · '+type.sources+status)
    row.dataset.id=type.id
    row.open=!!term || opened.has(String(type.id))
    row.append(tag('small',type.origin == null ? 'Startlijst' : 'Voorgesteld bij aanvraag '+type.origin),tag('p',type.definition))
    if(type.direction) row.append(tag('p','Voorbeeldrichting · '+type.direction))
    if(inverse) row.append(tag('p','Omgekeerd · '+inverse))
    if(aliases) row.append(tag('p','Ook bekend als '+aliases))
    if(type.merged_into) row.append(tag('p','Samengevoegd met type '+type.merged_into))
    row.append(expandable('Bronnen en bewijs','/types/'+type.id,(node,hits)=>evidence(node,hits,type)),...children)
    return row
}
function tree(){
    const term=el('lookup').value.trim().toLowerCase()
    const opened=new Set([...document.querySelectorAll('#tree details[open]')].map(n=>n.dataset.id))
    const selected=snapshot.types.filter(t=>t.kind===kind)
    const active=selected.filter(t=>t.status==='ACTIVE')
    el('summary').textContent=active.length+' actieve typen · '+active.filter(t=>t.sources>0).length+' met bewijs · '+(selected.length-active.length)+' overige voorstellen'
    const roots=selected.filter(t=>!t.parent).map(t=>branch(t,term,opened)).filter(Boolean)
    el('tree').replaceChildren(...roots)
    if(!roots.length) el('tree').textContent='Geen typen gevonden.'
}
function growth(rows){
    const ctx=el('chart').getContext('2d')
    ctx.clearRect(0,0,1000,130)
    const last=rows.at(-1)
    const max=Math.max(...rows.map(r=>Math.max(r.types,r.aliases)),1)
    for(const [key,color] of [['types','#00675e'],['aliases','#a03920']]){
        ctx.fillStyle=ctx.strokeStyle=color
        ctx.lineWidth=3
        ctx.beginPath()
        rows.forEach(r=>{
            const x=6+988*r.position/Math.max(1,last.position)
            const y=122-114*r[key]/max
            ctx.lineTo(x,y)
            ctx.fillRect(x-4,y-4,8,8)
        })
        ctx.stroke()
    }
    el('legend').textContent='0–'+last.position+' bronnen · groen '+last.types+' typen · rood '+last.aliases+' synoniemen'
}
function progress(p){
    el('state').textContent=labels[p.state]
    el('run').disabled=!['RUNNING','PAUSED'].includes(p.state)
    el('run').textContent=p.state==='RUNNING'?'Pauzeren':p.processed?'Hervatten':'Starten'
    el('info').textContent=p.issue || (p.state==='DRAFT'?'Nog geen bronnen ingepland. De lijst en het budget moeten eerst worden goedgekeurd.':
        'Controle na elke '+p.interval+' bronnen en aan het einde, alleen bij wijzigingen.')
    const eta=p.processed ? Math.ceil(p.elapsedMs*(p.planned-p.processed)/p.processed/60000)+' min' : 'Onbekend'
    const metrics=[['Bronnen',p.processed+' / '+p.planned],['Tokens in / uit',p.tokensIn+' / '+p.tokensOut],
        ['Verbruik',dollars(p.spent)],['Budget',dollars(p.budget)],['Gereserveerd',dollars(p.reserved)],['Resterend bij huidig tempo',eta]]
    el('stats').replaceChildren(...metrics.map(([k,v])=>{
        const box=tag('article')
        box.append(tag('small',k),tag('div',v))
        return box
    }))
}
function history(){
    el('invalidCount').textContent=snapshot.invalid.length+' afgekeurde treffers'
    el('invalid').replaceChildren(...snapshot.invalid.map(i=>request(i.call_id,
        '#'+i.call_id+' · treffer '+i.item+' · '+i.reason)))
    el('changes').textContent=snapshot.decisions.length?'':'Nog geen besluiten.'
    for(const d of snapshot.decisions){
        const row=details(d.before_value.kind+' · '+d.before_value.name+' · '+d.action)
        row.append(tag('p',d.reason),tag('pre',JSON.stringify({voor:d.before_value,na:d.after_value},null,2)),
            request(d.call_id,'Aanvraag '+d.call_id))
        el('changes').append(row)
    }
    el('calls').textContent=snapshot.calls.length?'':'Nog geen aanvragen.'
    for(const c of snapshot.calls) el('calls').append(request(c.id,
        '#'+c.id+' · '+c.model+' · '+(c.source_id||'controle')+' · '+c.status+' · '+c.duration_ms+' ms · '+dollars(c.cost)))
}
async function refresh(){
    try{
        snapshot=await load()
        progress(snapshot.progress)
        const key=JSON.stringify([snapshot.progress,snapshot.calls[0]?.status])
        if(key!==signature){
            tree()
            growth(snapshot.growth)
            history()
            signature=key
        }
    }catch{el('error').textContent='Kon de verwerking niet ophalen.'}
}
for(const button of document.querySelectorAll('#categories button')){
    button.onclick=()=>{
        kind=button.dataset.kind
        for(const other of button.parentElement.children) other.setAttribute('aria-pressed',String(other===button))
        el('lookup').value=''
        el('lookup').placeholder={E:'Woonhuis',G:'Verkoop',R:'Kind van'}[kind]
        tree()
    }
}
el('lookup').oninput=tree
el('run').onclick=async()=>{
    el('run').disabled=true
    const response=await fetch(api+'/control',{method:'POST',headers:{'Content-Type':'application/json','X-HKH':'local'},
        body:JSON.stringify({running:snapshot.progress.state!=='RUNNING'})})
    el('error').textContent=response.ok?'':'Controleer de API-sleutel, het budget en de status van de laatste aanvraag.'
    await refresh()
}
refresh()
setInterval(()=>{if(!document.hidden) refresh()},4000)
