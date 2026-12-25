const el = id => document.getElementById(id)
const number = n => n.toLocaleString('nl-NL')
const money = usd => 'US$ ' + usd.toFixed(2).replace('.', ',')
const time = ms => Math.floor(ms/60000) + ' min ' + Math.floor(ms/1000)%60 + ' s'
const categories = {E:'Entiteit', G:'Gebeurtenis', R:'Relatie'}
const collections = {archief:'Archief', artikelen:'Artikelen', beeldbank:'Beeldbank', bidprent:'Bidprentjes',
    library:'Bibliotheek', objecten:'Objecten', transcripties:'Transcripties'}
const active = trial12.labels.filter(row => row.status === 'ACTIVE')
const added = active.filter(row => row.position)
const rounds = trial12.batches

function appendRow(id, values) {
    const row = el(id).tBodies[0].insertRow()
    for (const value of values) row.insertCell().textContent = value
    return row
}

function showGrowth() {
    const growth = rounds.map((r,i) => r.types - (rounds[i-1]?.types ?? 119))
    const peak = Math.max(1, ...growth)
    rounds.forEach((round,i) => {
        const bar = document.createElement('div')
        const fill = document.createElement('span')
        fill.style.height = (135 * growth[i] / peak) + 'px'
        bar.append(String(growth[i]), fill, String(round.position))
        el('bars').append(bar)
    })
    const last = active.length - rounds.at(-5).types
    const once = added.filter(r => r.sources === 1).length
    el('answer').textContent = 'De eerste 100 bronnen leverden ' + (rounds[3].types - 119)
        + ' nieuwe actieve typen op, de laatste 100 nog ' + last + '.'
    el('size').textContent = active.length + ' (+' + added.length + ')'
    el('interpretation').textContent = 'Van de ' + added.length + ' nieuwe actieve typen komen er '
        + once + ' in één bron voor. Een zeldzaam type kan nuttig zijn, maar vraagt wel om een eigen zoekvraag.'
}

function showCategory(kind) {
    for (const button of document.querySelectorAll('[data-kind]')) {
        button.setAttribute('aria-pressed', String(button.dataset.kind === kind))
    }
    const rows = active.filter(row => row.kind === kind)
    rows.sort((a,b) => b.sources - a.sources || a.name.localeCompare(b.name, 'nl'))
    const count = rows.filter(r => r.position).length
    el('summary').textContent = rows.length + ' actieve typen · ' + (rows.length-count)
        + ' uit de startlijst · ' + count + ' nieuw'
    el('types').tBodies[0].replaceChildren()
    el('types').parentElement.scrollTop = 0
    for (const item of rows) {
        const row = appendRow('types', [item.name, item.aliases.join(', ') || '–', item.sources])
        if (item.position) {
            const badge = document.createElement('b')
            badge.textContent = ' · nieuw'
            row.cells[0].append(badge)
        }
    }
}

function showDecisions() {
    const proposed = trial12.labels.filter(r => r.position)
    const aliases = active.reduce((sum,r) => sum + r.aliases.length,0)
    const actions = {REJECT:'Afgewezen', ATTRIBUTE:'Kenmerk of rol', REVIEW:'Handmatig beoordelen'}
    el('audit').textContent = 'Van de ' + proposed.length + ' voorstellen voor nieuwe typen bleven er '
        + added.length + ' actief, inclusief hernoemingen. Astra voegde ' + aliases + ' zoektermen toe.'
    const count = status => proposed.filter(row => row.status === status).length
    el('audit').textContent += ' Samengevoegd ' + count('MERGED') + ' · kenmerk of rol ' + count('ATTRIBUTE')
        + ' · afgewezen ' + count('REJECTED') + ' · nog te beoordelen ' + count('REVIEW') + '.'
    for (const row of proposed) {
        if (row.action === 'ACCEPT') continue
        let result = actions[row.action]
        if (row.action === 'RENAME') result = 'Hernoemd naar ' + row.name
        if (row.action === 'MERGE') result = 'Samengevoegd met ' + row.target
        appendRow('decisions', [categories[row.kind], row.original || row.name, result, row.direct])
    }
}

function showCosts() {
    const data = trial12
    el('duration').textContent = time(data.elapsedMs)
    el('cost').textContent = money(data.usage.reduce((sum,m) => sum + m.cost,0)/1e6)
    const eligible = data.eligible
    const projection = value => number(value.hours) + ' uur · ' + money(value.usd)
    el('estimate').textContent = 'De gemiddelde invoer per Terra-aanvraag groeide van ' + number(rounds[0].input)
        + ' naar ' + number(rounds.at(-1).input) + ' tokens tussen de eerste en laatste ronde. Wat betekent dit als we alle bronnen na elkaar verwerken?'
    appendRow('projections', [number(eligible.n) + ' door de selectie', projection(eligible), projection(data.recent)])
    appendRow('projections', [number(data.described.n) + ' met beschrijving', projection(data.described), projection(data.recentDescribed)])
    el('scope').textContent = 'De selectie vereist onder meer een geldig internetnummer en sluit tekst met e-mailadressen en webadressen uit. De tweede rij veronderstelt dat de overige beschreven bronnen vergelijkbaar zijn. De 4.305 records zonder beschrijving zijn in beide gevallen buiten beschouwing gelaten.'
    for (const m of data.usage) appendRow('usage', [m.model,m.calls,number(m.input),number(m.output),time(m.ms),money(m.cost/1e6)])
    for (const r of rounds) appendRow('rounds', [(r.position-24)+'–'+r.position,r.types,r.aliases,number(r.input),time(r.ms),money(r.cost/1e6)])
    for (const g of data.collections) appendRow('collections', [collections[g.collection],number(g.eligible),g.n,g.n-g.calls,g.matched,g.introduced])
    el('quality').textContent = 'De applicatie bewaarde ' + number(data.fields) + ' treffers uit vaste velden en '
        + number(data.hits) + ' uit vrije tekst. De lokale validatie verwierp ' + data.invalid + ' treffers uit '
        + data.invalidSources + ' bronnen, bijvoorbeeld doordat een citaat afweek van de brontekst.'
}

for (const button of document.querySelectorAll('[data-kind]')) {
    button.onclick = () => showCategory(button.dataset.kind)
}
showGrowth()
showCategory('E')
showDecisions()
showCosts()
