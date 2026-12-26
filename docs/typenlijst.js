const tabs = new Map([['#entiteiten','E'], ['#gebeurtenissen','G'], ['#relaties','R']])
const query = document.querySelector('#q')
const body = document.querySelector('tbody')

function add(cell, tag, text) {
  const el = document.createElement(tag)
  el.textContent = text
  cell.append(el)
}

function render() {
  const hash = tabs.has(location.hash) ? location.hash : '#entiteiten'
  for (const link of document.querySelectorAll('.keuze a')) {
    if (link.hash === hash) link.setAttribute('aria-current','page')
    else link.removeAttribute('aria-current')
  }
  const text = query.value.trim().toLowerCase()
  const rows = typen.filter(t => t.kind === tabs.get(hash) &&
    [t.id, t.name, ...t.aliases, ...t.inverse].some(term => term.toLowerCase().includes(text)))
  document.querySelector('#count').textContent = rows.length + (rows.length === 1 ? ' type' : ' typen')
  body.replaceChildren()
  for (const t of rows) {
    const row = body.insertRow()
    const name = row.insertCell()
    add(name, 'strong', t.name)
    add(name, 'span', t.id + ' · Proef ' + t.trial)
    const details = row.insertCell()
    if (t.direction) add(details, 'strong', t.direction)
    if (t.definition) add(details, 'div', t.definition)
    if (t.aliases.length) add(details, 'span', 'Ook zoeken op ' + t.aliases.join(', '))
    if (t.inverse.length) add(details, 'span', 'Omgekeerd · ' + t.inverse.join(', '))
    row.insertCell().textContent = t.sourceCount.toLocaleString('nl-NL')
  }
}

query.oninput = render
window.onhashchange = () => {
  query.value = ''
  render()
}
render()
