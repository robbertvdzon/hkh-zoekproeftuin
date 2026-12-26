const tabs = new Map([
    ['#entiteiten', 'E'],
    ['#gebeurtenissen', 'G'],
    ['#relaties', 'R']
])
const body = document.querySelector('tbody')

function add(cell, tag, text) {
    const element = document.createElement(tag)
    element.textContent = text
    cell.append(element)
}

function renderRow(type, kind) {
    const row = body.insertRow()
    const title = row.insertCell()
    add(title, 'strong', type.name)
    if (type.direction) add(title, 'span', type.direction)

    const info = row.insertCell()
    info.textContent = type.meaning
    const terms = kind === 'R' ? 'Andere formuleringen' : 'Synoniemen'
    if (type.terms?.length) add(info, 'span', terms + ' · ' + type.terms.join(', '))
    const extra = variants[kind][type.name]
    if (extra) add(info, 'span', 'Ook zoeken op · ' + extra.join(', '))
    if (type.reverse) add(info, 'span', 'Omgekeerd · ' + type.reverse.join(', '))
}

function render() {
    const kind = tabs.get(location.hash) || 'E'
    document.querySelectorAll('.keuze a').forEach(link => {
        if (tabs.get(link.hash) === kind) link.setAttribute('aria-current', 'page')
        else link.removeAttribute('aria-current')
    })
    body.replaceChildren()
    const types = [...candidates[kind]].sort((a,b) => a.name.localeCompare(b.name, 'nl'))
    types.forEach(type => renderRow(type, kind))
}

window.addEventListener('hashchange', () => {
    render()
    window.scrollTo(0, 0)
})
render()
