const search = document.getElementById('term')
const expand = document.getElementById('expand')
const tree = document.getElementById('tree')
let openAll = false
function node(tag,text) {
    const element = document.createElement(tag)
    element.textContent = text
    return element
}
function branch([id,,name,alias,definition,opus],term) {
    const children = seed.filter(r=>r[1]===id).map(r=>branch(r,term)).filter(Boolean)
    if (!children.length && !(name+' '+alias).toLowerCase().includes(term)) return null
    const details = document.createElement('details')
    const count = index => models[index].labels.E[name.toLowerCase()] ?? '–'
    const title = name + (children.length ? ' · '+children.length+' onderliggend' : '')
    details.append(node('summary',title),node('p',definition))
    if (alias) details.append(node('p','Synoniem · '+alias))
    details.append(node('small','Opus '+opus+'  ·  Terra '+count(5)+'  ·  Sol '+count(6)),...children)
    details.open = openAll || !!term
    return details
}
function render() {
    const term = search.value.trim().toLowerCase()
    const roots = seed.filter(r=>!r[1]).map(r=>branch(r,term)).filter(Boolean)
    tree.replaceChildren(...roots)
    if (!roots.length) tree.textContent='Geen typen gevonden.'
    expand.textContent=openAll?'Alles inklappen':'Alles uitklappen'
    expand.hidden=!!term
}
search.oninput=render
expand.onclick=()=>{openAll=!openAll;render()}
render()
