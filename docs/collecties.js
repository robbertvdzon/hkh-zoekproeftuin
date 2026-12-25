const el = id => document.getElementById(id)
const number = n => n.toLocaleString('nl-NL')
const choices = {regel:'Regel',taal:'Terra',toets:'Controle',context:'Context',beheer:'Beheer',leeg:'Leeg'}
const keys = Object.keys(proposals)
let active

function plan(field) {
    if (!field.filled) return ['leeg','Geen waarde in de export.']
    if (/^(Empty|\d+)$/.test(field.name)) return ['toets','De kolomnaam geeft geen betekenis. Eerst de exportdefinitie controleren.']
    return proposals[active].fields[field.index] ?? common[field.index] ??
        ['beheer','Buiten de historische extractie houden. Alleen lokaal raadplegen.']
}

function append(parent, tag, text, style) {
    const node = document.createElement(tag)
    node.textContent = text
    node.className = style
    parent.append(node)
    return node
}

function showRow(field, [route, use, example], scope, denominator) {
    const row = el('rows').insertRow()
    const label = row.insertCell()
    append(label,'strong',field.index+' · '+field.name,'')
    if (field.markers) append(label,'span',number(field.markers)+'× mogelijke opvulling','hint')
    const count = field[scope]
    const fraction = count / denominator * 100
    const pct = fraction > 0 && fraction < 0.05 ? '<0,1' :
        (fraction > 99.95 && fraction < 100 ? '>99,9' : fraction.toLocaleString('nl-NL',{maximumFractionDigits:1}))
    const fill = row.insertCell()
    fill.textContent = number(count)+' · '+pct+'%'
    const bar = append(fill,'div','','bar')
    append(bar,'span','','').style.width = fraction+'%'
    row.insertCell().textContent = number(field.variants)
    append(row.insertCell(),'span',choices[route],'tag '+route)
    const description = row.insertCell()
    description.textContent = use
    if (example) append(description,'span','Bijvoorbeeld ‘'+example+'’','hint')
    if (/datum|datering|geboren op|overleden op|verschijningsjaar/i.test(field.name) && field.used) {
        append(description,'span',number(field.dates)+'× dd-mm-jjjj · '+number(field.years)+'× alleen vier cijfers','hint')
    }
}

function renderTable() {
    const collection = collections[active]
    const scope = el('scope').value
    const denominator = scope === 'used' ? collection.described : collection.total
    const term = el('term').value.trim().toLowerCase()
    const filter = el('routeFilter').value
    el('rows').replaceChildren()
    for (const field of collection.fields) {
        const strategy = plan(field)
        if (filter && strategy[0] !== filter) continue
        if (term && String(field.index) !== term && !field.name.toLowerCase().includes(term)) continue
        showRow(field,strategy,scope,denominator)
    }
    const shown = el('rows').rows.length
    el('total').textContent = shown+' van 35 velden · Vulling over '+number(denominator)+' rijen'
}

function render() {
    const hash = location.hash.slice(1)
    active = keys.includes(hash) ? hash : keys[0]
    for (const button of el('tabs').children) {
        const selected = button.id === 'tab-'+active
        button.setAttribute('aria-selected',String(selected))
        button.tabIndex = selected ? 0 : -1
    }
    el('panel').setAttribute('aria-labelledby','tab-'+active)
    const data = collections[active]
    const proposal = proposals[active]
    for (const id of ['question','finding','route','ai','ask']) el(id).textContent = proposal[id]
    el('records').textContent = number(data.total)
    el('described').textContent = number(data.described)
    el('together').textContent = number(data.together)
    el('combination').textContent = 'beschreven bronnen '+proposal.together
    el('term').value = el('routeFilter').value = ''
    renderTable()
}

for (const [key,label] of Object.entries(choices)) el('routeFilter').add(new Option(label,key))
for (const [index,key] of keys.entries()) {
    const button = append(el('tabs'),'button',proposals[key].title,'')
    button.id = 'tab-'+key
    button.setAttribute('role','tab')
    button.setAttribute('aria-controls','panel')
    button.onclick = () => { location.hash = key }
    button.onkeydown = event => {
        const next = {Home:0,End:keys.length-1,ArrowRight:(index+1)%keys.length,ArrowLeft:(index+keys.length-1)%keys.length}[event.key]
        if (next === undefined) return
        event.preventDefault()
        const target = el('tabs').children[next]
        target.focus()
        target.click()
    }
}
el('term').oninput = el('scope').onchange = el('routeFilter').onchange = renderTable
window.addEventListener('hashchange',render)
render()
