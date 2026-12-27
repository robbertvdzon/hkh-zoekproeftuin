const $ = selector => document.querySelector(selector)
const api = '/api/inspection/data'
const colors = { vector: '#695188', source: '#00675e', ontology: '#785419', graph: '#a03d25', summary: '#913660' }
let tables, state, active

function element(tag, text) {
  const item = document.createElement(tag)
  item.textContent = text
  return item
}

async function get(url, signal) {
  const response = await hkhFetch(url, { signal })
  if (response.status === 404) throw Error('De lokale inspectiekopie ontbreekt. Zie README voor het maken van de kopie.')
  if (!response.ok) throw Error('Tabel niet geladen. Controleer de sleutel of kies een andere tabel.')
  return response.json()
}

function address(table, field = 'id', value = '', page = 1) {
  return '#' + new URLSearchParams({ table, field, value, page, size: $('#size').value })
}

function link(text, table, column, value) {
  const anchor = element('a', text)
  anchor.href = address(table, column, value)
  return anchor
}

function showRelated(table, id) {
  const nav = $('#links')
  nav.replaceChildren()
  if (!id) return
  for (const other of tables) {
    for (const [field, parent] of Object.entries(other.references)) {
      if (parent === table.name) nav.append(link(other.name + ' · ' + field, other.name, field, id))
    }
  }
  if (nav.childElementCount) nav.prepend(element('strong', 'Verwijzingen naar ' + id))
}

function displayValue(text) {
  if (!['[', '{'].includes(text[0])) return text
  try { return JSON.stringify(JSON.parse(text), null, 2) }
  catch { return text }
}

function showText(cell, column, text) {
  const json = column === 'passages' && text.startsWith('[')
  if (!json && text.length <= 35 && !text.includes('\n')) {
    cell.textContent = text
    return
  }
  const short = json || text.length > 120 || text.includes('\n')
  if (!json) cell.append(element('div', short ? text.slice(0, 120).split('\n')[0] + '…' : text))
  if (!short) return
  const open = element('button', json ? 'Bekijk bewijs' : 'Hele inhoud')
  open.className = 'light'
  open.onclick = () => {
    $('dialog strong').textContent = column
    $('pre').textContent = displayValue(text)
    $('dialog').showModal()
    $('pre').scrollTop = 0
  }
  cell.append(open)
}

function renderTable(table, rows) {
  const header = element('tr', '')
  const columns = ['id', ...table.columns.filter(column => column !== 'id')]
  for (const column of columns) {
    const th = element('th', column)
    const target = table.references[column]
    if (column === 'id') th.append(element('small', 'PK'))
    if (target) th.append(element('small', '↗ ' + target + '.id'))
    header.append(th)
  }
  $('thead').replaceChildren(header)
  $('tbody').replaceChildren()
  for (const row of rows) {
    const tr = $('tbody').insertRow()
    columns.forEach(column => {
      const cell = tr.insertCell()
      const value = row[table.columns.indexOf(column)]
      const target = column === 'id' ? table.name : table.references[column]
      if (value == null || value === '') cell.textContent = '—'
      else if (target) {
        const a = link(value, target, 'id', value)
        cell.append(a)
        if (column !== 'id') records.label(a, tables, target, value)
      }
      else showText(cell, column, value)
    })
  }
  $('.scroll').scrollTo(0, 0)
}

function readSelection() {
  const params = new URLSearchParams(location.hash.slice(1))
  const table = tables.find(t => t.name === params.get('table')) || tables.find(t => t.name === 'extraction.entity') || tables[0]
  const keys = ['id', ...table.columns.filter(c => table.references[c])]
  const field = keys.includes(params.get('field')) ? params.get('field') : 'id'
  const value = (params.get('value') || '').trim()
  const page = Math.max(1, Number.parseInt(params.get('page'), 10) || 1)
  const size = [10, 25, 50, 100].includes(+params.get('size')) ? +params.get('size') : 25
  $('#table').value = table.name
  $('#field').replaceChildren(...keys.map(k => new Option(k, k)))
  $('#field').value = field
  $('#value').value = value
  $('#size').value = size
  return { table, field, value, page, size }
}

async function load() {
  active?.abort()
  active = new AbortController()
  const { signal } = active
  state = readSelection()
  const { table, field, value, page, size } = state
  const params = new URLSearchParams({ table: table.name, page, size })
  if (value) params.set(field, value)
  $('article').hidden = true
  $('[role=alert]').textContent = ''
  try {
    const { rows, total } = await get(api + '/rows?' + params, signal)
    if (signal.aborted) return
    const start = (page - 1) * size
    if (start >= total && page > 1) {
      location.replace(address(table.name, field, value, Math.max(1, Math.ceil(total / size))))
      return
    }
    $('article').hidden = false
    $('article').style.setProperty('--accent', colors[table.name.split('.')[0]] || '#314e85')
    $('h2').textContent = table.name
    $('#range').textContent = total ? (start + 1) + '–' + (start + rows.length) + ' van ' + total.toLocaleString('nl-NL') : 'Geen resultaten'
    $('#prev').disabled = page === 1
    $('#next').disabled = start + rows.length >= total
    showRelated(table, field === 'id' && rows.length === 1 ? rows[0][table.columns.indexOf('id')] : null)
    renderTable(table, rows)
  } catch (error) {
    if (!signal.aborted) $('[role=alert]').textContent = error.message
  }
}

async function start() {
  const catalog = await get(api)
  tables = catalog.tables
  if (catalog.createdAt) {
    $('#stamp').textContent = 'Momentopname · ' + new Date(catalog.createdAt).toLocaleString('nl-NL')
    $('#origin').textContent = 'De graph toont proefverbindingen uit proef 23.'
  } else {
    $('header a').href = '/proeftuin.html'
    $('#stamp').textContent = 'Actuele gegevens · PostgreSQL'
    $('#refresh').hidden = false
    $('#refresh').onclick = load
  }
  if (!tables.length) throw Error('Geen tabellen beschikbaar.')
  $('#table').replaceChildren(...tables.map(t => new Option(t.name, t.name)))
  $('main > form').hidden = false
  $('main > form').onsubmit = event => {
    event.preventDefault()
    location.hash = address($('#table').value, $('#field').value, $('#value').value.trim())
  }
  $('#clear').onclick = $('#table').onchange = () => {
    $('#value').value = ''
    $('#field').value = 'id'
    location.hash = address($('#table').value)
  }
  $('#size').onchange = () => { location.hash = address(state.table.name, state.field, state.value) }
  $('#prev').onclick = () => { location.hash = address(state.table.name, state.field, state.value, state.page - 1) }
  $('#next').onclick = () => { location.hash = address(state.table.name, state.field, state.value, state.page + 1) }
  window.addEventListener('hashchange', load)
  await load()
}

start().catch(error => { $('[role=alert]').textContent = error.message })
