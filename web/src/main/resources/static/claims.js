const form = document.querySelector('form')
const results = document.querySelector('main')
const message = document.querySelector('[role=status]')
const previous = document.querySelector('#prev')
const next = document.querySelector('#next')
const states = {FIELD: 'Bronveld', QUOTED: 'Letterlijk citaat', REVIEW: 'Nakijken'}
let offset = 0
let request

function element(tag, value) {
    const node = document.createElement(tag)
    node.textContent = value
    return node
}

function showContext(row) {
    const details = document.createElement('details')
    details.append(element('summary', row.field ? row.field + ' · positie ' + row.start : 'Lees de brontekst'))
    const text = element('p', row.context)
    if (row.start !== null && row.context.startsWith(row.evidence, row.start)) {
        text.replaceChildren(row.context.slice(0, row.start), element('mark', row.evidence),
            row.context.slice(row.start + row.evidence.length))
    }
    details.append(text)
    return details
}

function showClaim(row) {
    const card = document.createElement('article')
    card.dataset.state = row.status
    const header = document.createElement('header')
    header.append(element('strong', states[row.status]), element('small', row.source + ' · regel ' + row.line))
    const statement = [row.subject, row.relation.replaceAll('_', ' '), row.value].map(v => v || '…')
    card.append(header, element('h2', statement.join(' → ')), element('p', row.reason),
        element('blockquote', row.evidence || 'Geen citaat'), showContext(row))
    const origin = ['#' + row.id, row.method, row.version, row.certainty, row.year].filter(Boolean)
    card.append(element('small', origin.join(' · ')))
    return card
}

async function search(start) {
    request?.abort()
    request = new AbortController()
    previous.disabled = next.disabled = true
    message.textContent = 'Zoeken…'
    results.replaceChildren()
    const filters = Object.fromEntries(new FormData(form))
    try {
        const response = await hkhFetch('/api/claims/search', {
            method: 'POST', headers: {'Content-Type': 'application/json'}, signal: request.signal,
            body: JSON.stringify({...filters, offset: start})
        })
        if (!response.ok) throw new Error()
        const page = await response.json()
        results.replaceChildren(...page.results.map(showClaim))
        offset = start
        previous.disabled = offset === 0
        next.disabled = !page.more
        const range = page.results.length ? (start + 1) + '–' + (start + page.results.length) : 'Geen resultaten'
        message.textContent = range + ' · Query-ID ' + response.headers.get('X-Query-Id')
    } catch (error) {
        if (error.name !== 'AbortError') message.textContent = 'Zoeken mislukt. Controleer het lokale applicatielog.'
    }
}

form.onsubmit = event => { event.preventDefault(); search(0) }
form.onchange = event => { if (event.target.tagName === 'SELECT') search(0) }
previous.onclick = () => search(offset - 20)
next.onclick = () => search(offset + 20)
search(0)
