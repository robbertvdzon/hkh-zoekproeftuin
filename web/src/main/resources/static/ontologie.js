const byId = id => document.getElementById(id)
const size = 25
let request = 0

function card(type) {
  const box = document.createElement('article')
  function line(tag, text) {
    const item = document.createElement(tag)
    item.textContent = text
    box.append(item)
  }
  line('small', type.id + ' · Proef ' + type.trial + ' · ' + type.sourceCount + ' bronnen')
  line('h2', type.name)
  if (type.direction) line('b', type.direction)
  if (type.definition) line('p', type.definition)
  if (type.aliases.length) line('p', 'Ook zoeken op ' + type.aliases.join(', '))
  if (type.inverse.length) line('p', 'Omgekeerd · ' + type.inverse.join(', '))
  return box
}

async function load(offset = 0) {
  const id = ++request
  const params = new URLSearchParams({
    q: byId('q').value, kind: byId('kind').value, offset, limit: size + 1
  })
  byId('back').disabled = byId('next').disabled = true
  byId('items').replaceChildren()
  try {
    const response = await hkhFetch('/api/ontology?' + params)
    if (!response.ok) throw Error()
    const rows = await response.json()
    if (id !== request) return
    const page = rows.slice(0, size)
    byId('items').replaceChildren(...page.map(card))
    const range = page.length ? (offset + 1) + '–' + (offset + page.length) : 'Geen resultaten'
    byId('info').textContent = range + ' · Query ' + response.headers.get('X-Query-Id')
    byId('back').disabled = offset === 0
    byId('next').disabled = rows.length <= size
    byId('back').onclick = () => load(offset - size)
    byId('next').onclick = () => load(offset + size)
  } catch {
    if (id === request) byId('info').textContent = 'De typenlijst kon niet worden opgehaald.'
  }
}

document.querySelector('form').onsubmit = event => {
  event.preventDefault()
  load()
}
byId('kind').onchange = () => load()
load()
