const $ = selector => document.querySelector(selector)
const labels = {
  IDLE: 'Gereed om te starten', RUNNING: 'Lezen bezig', PAUSED: 'Gepauzeerd',
  DONE: 'Lezing afgerond', ERROR: 'Lezing onderbroken'
}
const actions = {
  import: ['sources/import', 'Bronnen en OCR importeren…'],
  start: ['readings', 'Lezing starten…'],
  pause: ['readings/pause', 'Pauze aanvragen…'],
  build: ['graph/rebuild', 'Graph opbouwen…']
}
let readingState, timer, busy = false

function updateButtons() {
  const running = readingState === 'RUNNING'
  const locked = busy || !readingState
  for (const id of ['import', 'start', 'build']) $('#' + id).disabled = locked || running
  $('#pause').hidden = !running
  $('#pause').disabled = locked
  $('#start').hidden = running
  $('#start').textContent = readingState === 'PAUSED' ? 'Hervatten' : 'Lezen starten'
  $('#refresh').disabled = busy
}

function showCollection([name, counts]) {
  const row = document.createElement('li')
  const label = document.createElement('span')
  label.textContent = name
  const progress = document.createElement('progress')
  progress.setAttribute('aria-label', name)
  progress.max = counts.total || 1
  progress.value = counts.processed
  const amount = document.createElement('span')
  amount.textContent = counts.processed + ' / ' + counts.total
  row.append(label, progress, amount)
  return row
}

function showReading(status) {
  readingState = status.state
  $('#status').textContent = [labels[readingState], status.processed + ' van ' + status.total + ' bronnen',
    status.failed + ' mislukt'].join(' · ')
  $('#issue').textContent = status.issue || ''
  $('ul').replaceChildren(...Object.entries(status.collections || {}).sort().map(showCollection))
}

async function request(path, method = 'GET') {
  const response = await hkhFetch('/api/trial/' + path, {
    method, cache: 'no-store', headers: { 'X-HKH': 'local' }
  })
  if (!response.ok) {
    const id = response.headers.get('X-Query-Id')
    throw Error('Aanvraag mislukt (HTTP ' + response.status + ').' + (id ? ' Query-ID ' + id : ''))
  }
  return response.json()
}

async function run(action) {
  if (busy) return
  clearTimeout(timer)
  busy = true
  updateButtons()
  $('[role=alert]').textContent = ''
  try {
    if (!action) {
      showReading(await request('readings'))
      return
    }
    const [path, message] = actions[action]
    $('#result').textContent = message
    const response = await request(path, 'POST')
    if (action === 'import') {
      $('#result').textContent = 'Import · ' + response.total + ' bronnen · ' + response.changed +
        ' nieuw of gewijzigd · ' + response.unchanged + ' ongewijzigd'
      showReading(await request('readings'))
    } else if (action === 'build') {
      $('#result').textContent = 'Graph · ' + response.nodes + ' knopen · ' + response.connections +
        ' verbindingen · ' + response.candidates + ' kandidaat-koppelingen'
    } else {
      $('#result').textContent = ''
      showReading(response)
    }
  } catch (error) {
    if (action) $('#result').textContent = ''
    readingState = null
    $('#status').textContent = 'Status onbekend. Vernieuw om de verwerking te controleren.'
    $('[role=alert]').textContent = error.message
  } finally {
    busy = false
    updateButtons()
    if (readingState === 'RUNNING') timer = setTimeout(() => run(), 4000)
  }
}

for (const id of Object.keys(actions)) $('#' + id).onclick = () => run(id)
$('#refresh').onclick = () => run()
run()
