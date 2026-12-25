// De vergelijking gebruikt alleen geaggregeerde typefrequenties zonder recordinhoud.
const byId = id => document.getElementById(id)
const formatNumber = (n, digits = 2) => n.toLocaleString('nl-NL', {minimumFractionDigits: digits, maximumFractionDigits: digits})
const money = (n, digits) => '$' + formatNumber(n, digits)
const types = {E:'Entiteiten', G:'Gebeurtenissen', R:'Relaties'}
const short = ['GPT-5.4','Nano','Opus','Mistral','Luna','Terra','Sol'].slice(0,models.length)
const collection = {archief:'Archief', artikelen:'Artikelen', beeldbank:'Beeldbank',bidprent:'Bidprentjes',
    library:'Bibliotheek', objecten:'Objecten',transcripties:'Transcripties'}

function cell(tag, text) {
    const node = document.createElement(tag)
    node.textContent = text
    return node
}

function drawTable(id, title, columns, rows) {
    const table = byId(id)
    table.replaceChildren()
    const head = table.createTHead().insertRow()
    for (const column of [title, ...columns]) head.append(cell('th', column))
    const body = table.createTBody()
    for (const values of rows) {
        const row = body.insertRow()
        row.append(cell('th', values[0]))
        for (const value of values.slice(1)) row.append(cell('td', value))
    }
}

function showResults() {
    drawTable('scores','Model',['Controles¹','Proef','19.985 bronnen'],
        models.map(m => [m.name, m.checks.filter(row => row[4]).length + ' / 31',money(m.sample,4),money(m.estimate)]))
    drawTable('volumes','Model',Object.values(types),models.map(m => [m.name, m.counts.E,m.counts.G,m.counts.R]))
    drawTable('tokens','Model',['Calls','Invoer','Uitvoer','Tarief in / uit'],
        models.map(m=>[m.name,m.calls,m.input.toLocaleString('nl-NL'),m.output.toLocaleString('nl-NL'),
            m.rates.map(n=>n.toLocaleString('nl-NL')).join(' / ')]))
    drawTable('costs','Collectie', short, Object.entries(collection).map(([key,title])=>
        [title,...models.map(m=>money(m.costs[key],3))]))
    drawTable('anchors','Verwacht type',short,models[0].checks.map(([c,n,k,t],i)=>
        [collection[c]+' '+n+' · '+t,...models.map(m=>m.checks[i][4]?'Ja':'—')]))
    drawTable('fields','Kenmerk',short,Object.keys(models[0].fields).map(key=>
        [key,...models.map(m=>m.fields[key].join(' / '))]))
}

function compare() {
    const kind = byId('kind').value
    const filter = byId('term').value.trim().toLowerCase().replaceAll(' ','_')
    const who = byId('who').value
    const columns = models.map(m=>m.labels[kind])
    const names = new Set(columns.flatMap(c=>Object.keys(c)))
    const rows = []
    for (const name of names) {
        const values = columns.map(c=>c[name] || 0)
        if (!name.includes(filter)) continue
        if (who === 'all' && values.includes(0)) continue
        if (who !== 'all' && who !== 'any' && !values[Number(who)]) continue
        rows.push([name,...values])
    }
    const total = row => row.slice(1).reduce((a,b)=>a+b,0)
    const score = row => who === 'all' || who === 'any' ? total(row) : row[Number(who)+1]
    rows.sort((a,b)=>score(b)-score(a) || a[0].localeCompare(b[0],'nl'))
    drawTable('labels','Label',short,rows.map(([name,...counts])=>[name.replaceAll('_',' '),...counts.map(n=>n || '—')]))
    byId('count').textContent = rows.length + ' van ' + names.size + ' labels'
    byId('scroll').scrollTop = 0
}

showResults()
for (const id of ['kind','term','who']) byId(id).addEventListener('input', compare)
compare()
