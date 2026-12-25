const el = id => document.getElementById(id)
const kinds = {E:'Entiteit',G:'Gebeurtenis',R:'Relatie',F:'Rol',A:'Eigenschap',X:'Weglaten','?':'Controle'}
const clean = value => value.replaceAll('_',' ')
const draftKey = 'hkh-o5-voorstel-v1'
let notes = {}
try { notes = JSON.parse(localStorage.getItem(draftKey) || '{}') } catch {}
const key = row => row[0] + '/' + row[1]

function node(tag, value) {
    const n = document.createElement(tag)
    n.textContent = value
    return n
}

function compare(row) {
    const [, , ,a,b] = row
    if (a.length !== 1 || b.length !== 1) return 'check'
    const [x] = a, [y] = b
    if ([x[0],y[0]].includes('?')) return 'check'
    if (x[0] !== y[0]) return 'category'
    if (x[2] !== y[2] || x[3] !== y[3] || x[1] !== y[1]) return 'label'
    return 'same'
}

function proposal(model, items) {
    const group = node('div','')
    group.append(node('small',model))
    if (items.length !== 1) group.append(node('p',items.length ? 'Meerdere voorstellen' : 'Geen voorstel'))
    for (const [kind,parent,label,inverse,reason] of items) {
        group.append(node('p',kinds[kind] + ' · ' + clean(parent)))
        group.append(node('strong',(inverse ? 'Richting omkeren → ' : '') + clean(label)))
        group.append(node('p',reason))
    }
    return group
}

function updateNote(row, value) {
    if (value) notes[key(row)] = value
    else delete notes[key(row)]
    try {
        localStorage.setItem(draftKey, JSON.stringify(notes))
        el('saved').textContent = Object.keys(notes).length + ' lokale notities'
    } catch { el('saved').textContent = 'Opslag geblokkeerd. Download je notities voor je afsluit.' }
}

function card(row) {
    const item = node('article','')
    const [kind,label,n,opus,gpt] = row
    item.append(node('small', kinds[kind] + ' · ' + n + (n===1?' bron':' bronnen')),node('h3',clean(label)))
    const pair = node('div','')
    pair.className = 'pair'
    pair.append(proposal('Claude Opus 5.6',opus),proposal('GPT-5.4',gpt))
    const field = node('input','')
    field.placeholder = 'Eigen keuze of notitie…'
    field.setAttribute('aria-label','Notitie voor ' + label)
    field.value = notes[key(row)] || ''
    field.oninput = () => updateNote(row,field.value)
    item.append(pair, field)
    return item
}

let page = 0
function draw() {
    const term = el('term').value.toLowerCase().trim().replaceAll(' ','_')
    const rows = proposals.filter(row => {
        if (el('type').value && el('type').value !== row[0]) return false
        const action = el('action').value
        if (action === 'notes') { if (!notes[key(row)]) return false }
        else if (action === 'inverse') { if (![...row[3],...row[4]].some(x=>x[3])) return false }
        else if (action && action !== compare(row)) return false
        return [row[1], ...row[3].flatMap(x=>[x[1],x[2]]), ...row[4].flatMap(x=>[x[1],x[2]])].some(x=>x.includes(term))
    })
    const start = page * 12
    el('cards').replaceChildren(...rows.slice(start,start+12).map(card))
    el('count').textContent = rows.length ? (start+1)+'–'+Math.min(start+12,rows.length)+' van '+rows.length : 'Geen labels gevonden'
    el('prev').disabled = page===0
    el('next').disabled = start+12>=rows.length
}

for (const id of ['type','action','term']) el(id).oninput = () => { page=0; draw() }
el('prev').onclick = () => { page--; draw() }
el('next').onclick = () => { page++; draw() }
el('saved').textContent = Object.keys(notes).length + ' lokale notities'
el('download').onclick = () => {
    const a = document.createElement('a')
    a.href = URL.createObjectURL(new Blob([JSON.stringify(notes,null,2)], {type:'application/json'}))
    a.download = 'hkh-keuzes-proef-05.json'
    a.click()
    setTimeout(()=>URL.revokeObjectURL(a.href),1000)
}
draw()
