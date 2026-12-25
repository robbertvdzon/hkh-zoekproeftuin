const tabs = {entiteiten: 'E', gebeurtenissen: 'G', relaties: 'R'}
const focus = {
    E: 'Dorp en Stad vallen onder Plaats. Straat vind je bij Weg. School en Schoolgebouw blijven apart zodat je de instelling kunt volgen als die verhuist.',
    G: 'Een Publicatie is een uitgave. De gebeurtenis heet Verschijning. Opgraving en Vondst blijven apart omdat een opgraving ook zonder vondst kan eindigen.',
    R: 'Ligt in beschrijft een gebied, Ligt aan een weg of water. De pijlen tonen een voorbeeld van de richting. Bij ↔ kun je beide kanten op.'
}
const field = document.querySelector('input')
const filter = document.querySelector('select')
const body = document.querySelector('tbody')
const normalize = text => text.toLowerCase().trim()

function describe(kind, type) {
    const more = variants[kind][type.name] || []
    const names = [type.previous || type.name, ...type.terms || [], ...more].map(normalize)
    const evidence = comparison.labels.filter(label =>
        label.kind === kind && names.includes(normalize(label.name)))
    const original = evidence.find(label => label.name === type.name && label.initial)
    let choice = original ? 'Behouden' : 'Nieuw'
    if (original && more.length) choice = 'Uitgebreid'
    if (type.previous) choice = 'Hernoemd'
    if (type.example) choice = 'Voorbeeld'
    if (type.later) choice = 'Wachtlijst'
    return {...type, evidence, more, choice}
}

function rows(kind) {
    const waiting = deferred[kind].flatMap(([meaning, names]) =>
        names.split('|').map(name => ({name, meaning, later: true})))
    return [...candidates[kind], ...waiting].map(type => describe(kind, type))
        .sort((a,b) => a.name.localeCompare(b.name, 'nl'))
}

function add(cell, tag, text) {
    const element = document.createElement(tag)
    element.textContent = text
    cell.append(element)
}

function renderRow(type) {
    const row = body.insertRow()
    const title = row.insertCell()
    add(title, 'strong', type.name)
    add(title, type.choice === 'Behouden' ? 'span' : 'b', type.choice)
    if (type.direction) add(title, 'span', type.direction)
    const info = row.insertCell()
    info.textContent = type.meaning
    if (type.terms?.length) add(info, 'span', 'Synoniemen of formuleringen · ' + type.terms.join(', '))
    if (type.more.length) add(info, 'span', 'Ook zoeken op · ' + type.more.join(', '))
    if (type.reverse) add(info, 'span', 'Omgekeerd · ' + type.reverse.join(', '))
    const counts = row.insertCell()
    for (const label of type.evidence) {
        const numbers = label.counts.map(n => n ?? '–').join(' / ')
        add(counts, 'span', label.name + ' · ' + numbers)
    }
    if (!type.evidence.length) add(counts, 'span', 'Geen meting')
}

function matches(type) {
    if (filter.value === 'later' && !type.later) return false
    if (filter.value === 'changed' && type.choice === 'Behouden') return false
    if (type.later && ['active','changed'].includes(filter.value)) return false
    const text = [type.name, type.meaning, type.direction, type.terms, type.reverse, type.more, type.previous]
    return normalize(text.join(' ')).includes(normalize(field.value))
}

function render() {
    const kind = tabs[location.hash.slice(1)] || 'E'
    document.querySelectorAll('nav a').forEach(link => {
        if (tabs[link.hash.slice(1)] === kind) link.setAttribute('aria-current','page')
        else link.removeAttribute('aria-current')
    })
    document.querySelector('#focus').textContent = focus[kind]
    const all = rows(kind)
    const visible = all.filter(matches)
    const count = candidates[kind].length
    document.querySelector('#total').textContent = count + ' voorgesteld · ' + (all.length - count) + ' op de wachtlijst'
    document.querySelector('#status').textContent = visible.length + ' resultaten · Tellingen per oorspronkelijk label. Een streepje betekent dat het label ontbrak.'
    body.replaceChildren()
    visible.forEach(renderRow)
}

field.addEventListener('input', render)
filter.addEventListener('change', render)
window.addEventListener('hashchange', () => {
    field.value = ''
    render()
})
render()
