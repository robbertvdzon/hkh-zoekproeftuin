const panel = document.querySelector('#document')
const viewport = panel.querySelector('.scroll')
const headers = [...panel.querySelectorAll('th')]
const rows = [...panel.querySelectorAll('tbody tr')]
const collection = panel.querySelector('#collection')
const jump = panel.querySelector('#jump')

function selectColumn(index) {
  headers.forEach((header, i) => {
    header.classList.toggle('selected', i === index)
    for (const row of rows) row.cells[i].classList.toggle('selected', i === index)
  })
  viewport.scrollLeft = index < 0 ? 0 : headers[index].offsetLeft - headers[0].offsetLeft - headers[0].offsetWidth
}

function showCollection() {
  const name = collection.value
  jump.replaceChildren()
  for (const row of rows) row.hidden = !!name && row.dataset.collection !== name
  headers.forEach((header, i) => {
    const scope = header.dataset.for
    header.hidden = !!name && !!scope && !scope.split(' ').includes(name)
    for (const row of rows) row.cells[i].hidden = header.hidden
    if (!header.hidden) jump.add(new Option(header.firstChild.data, i))
  })
  const total = rows.filter(row => !row.hidden).length
  panel.querySelector('output').textContent =
    (total === 1 ? '1 document' : total + ' documenten') + ' · ' + jump.length + ' kolommen'
  viewport.scrollTo(0, 0)
  selectColumn(-1)
}

// Een link naar een citaat mag ook uit een andere collectie komen.
function revealDocument() {
  const target = document.getElementById(location.hash.slice(1))
  if (!target || !viewport.contains(target)) return
  const row = target.closest('tr')
  if (row.hidden) {
    collection.value = ''
    showCollection()
  }
  jump.value = String(target.closest("td")?.cellIndex ?? 0)
  selectColumn(Number(jump.value))
  target.scrollIntoView({block: 'center', inline: 'nearest'})
}

collection.addEventListener('change', showCollection)
jump.addEventListener('change', () => selectColumn(Number(jump.value)))
window.addEventListener('hashchange', revealDocument)
panel.querySelector('.filters').hidden = false
showCollection()
revealDocument()

// De drie weergaven gebruiken dezelfde rijen en dezelfde verwijzingen.
const claims = document.querySelector('#claim table')
const claimView = document.querySelector('#claim-view')
const claimColumns = {
  main: ['id', 'document_id', 'run_id', 'type_id', 'description', 'time_text', 'kind', 'original_type', 'value_text', 'date'],
  proof: ['id', 'document_id', 'run_id', 'description', 'modality', 'confidence', 'passages', 'proof_status', 'reason', 'status']
}

function showClaimColumns() {
  const visible = claimColumns[claimView.value]
  for (const header of claims.tHead.rows[0].cells) {
    const hidden = visible && !visible.includes(header.firstChild.data)
    for (const row of claims.rows) row.cells[header.cellIndex].hidden = Boolean(hidden)
  }
  claims.parentElement.scrollLeft = 0
}

claimView.addEventListener('change', showClaimColumns)
document.querySelector('#claim-views').hidden = false
showClaimColumns()
