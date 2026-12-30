// Houd één exemplaar van ieder verslag in het bestaande onderzoekslogboek.
const search = document.querySelector('#zoek')
const list = document.querySelector('#lijst')
const statusText = document.querySelector('#aantal')
const pageSize = 10
let reports = []

function revealTarget() {
  const target = document.getElementById(location.hash.slice(1))
  if (!target) return
  for (let node = target; node; node = node.parentElement) {
    if (node.tagName === 'DETAILS') node.open = true
  }
  target.scrollIntoView()
}

function showReports(limit = pageSize) {
  const query = search.value.trim().toLowerCase()
  const number = query.match(/^(?:proef\s*)?0*(\d+)$/)
  const matches = reports.filter(item => number
    ? item.number === Number(number[1])
    : query.split(/\s+/).every(word => item.text.includes(word)))
  list.replaceChildren(...matches.slice(0, limit).map(item => item.details))
  statusText.textContent = matches.length
    ? 'Toont ' + Math.min(limit, matches.length) + ' van ' + matches.length + (matches.length === 1 ? ' verslag' : ' verslagen')
    : 'Geen proef gevonden. Probeer een ander zoekwoord.'
  if (matches.length > limit) {
    const more = document.createElement('button')
    more.textContent = 'Meer proeven tonen'
    more.onclick = () => {
      showReports(limit + pageSize)
      matches[limit].details.querySelector('summary').focus()
    }
    list.append(more)
  }
}

function report(article) {
  const number = Number(article.id.slice('proef-'.length))
  // Zoek ook in de uitvoerige meting als het logboek daarvoor een verwijzing bevat.
  const context = Array.from(article.querySelectorAll('a[href^="resultaten.html#"]'))
    .map(link => document.getElementById(link.hash.slice(1))?.textContent || '')
  const text = [article.textContent, ...context].join(' ').toLowerCase()
  const details = document.createElement('details')
  const summary = document.createElement('summary')
  const label = document.createElement('small')
  label.textContent = String(number).padStart(2, '0')
  const heading = article.querySelector('h3')
  summary.append(label, heading.textContent)
  heading.remove()
  for (const link of article.querySelectorAll('a[href^="#"]')) {
    link.setAttribute('href', 'archief-index.html' + link.getAttribute('href'))
  }
  const permalink = document.createElement('a')
  permalink.href = 'archief-index.html#' + article.id
  permalink.textContent = 'Proef ' + number + ' in het logboek ↗'
  details.append(summary, ...article.childNodes, permalink)
  return {number, text, details}
}

addEventListener('hashchange', revealTarget)
revealTarget()

async function loadReports() {
  const response = await fetch('archief-index.html')
  if (!response.ok) return
  const page = new DOMParser().parseFromString(await response.text(), 'text/html')
  reports = Array.from(page.querySelectorAll('#experimenten article[id^="proef-"]'), report)
  if (!reports.length) return
  search.hidden = false
  search.oninput = () => showReports()
  showReports()
  revealTarget()
}

// Bij een netwerkfout blijft de directe link naar het logboek staan.
loadReports().catch(() => { search.hidden = true })
