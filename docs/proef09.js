const el = id => document.getElementById(id)
const number = n => n.toLocaleString('nl-NL')
const money = micro => 'US$ ' + (micro / 1e6).toFixed(2).replace('.', ',')
const sum = (rows, key) => rows.reduce((total,row) => total + row[key], 0)
const names = {E:'Entiteiten', G:'Gebeurtenissen', R:'Relaties'}
const labels = {
    alle:'Alle collecties', archief:'Archief', artikelen:'Artikelen', beeldbank:'Beeldbank',
    bidprent:'Bidprentjes', library:'Bibliotheek', objecten:'Objecten', transcripties:'Transcripties'
}

function table(id, headings, rows) {
    const header = el(id).createTHead().insertRow()
    for (const title of headings) {
        const cell = document.createElement('th')
        cell.textContent = title
        header.append(cell)
    }
    const body = el(id).createTBody()
    for (const values of rows) {
        const row = body.insertRow()
        for (const value of values) row.insertCell().textContent = value
    }
}

function checks() {
    el('before').textContent = sum(outcome.checks,'found')+' van '+sum(outcome.checks,'n')
    el('after').textContent = sum(repeat.checks,'found')+' van '+sum(repeat.checks,'n')
    el('local').textContent = repeat.localOnly+' bronnen'
    const rows = repeat.checks.map(check => {
        const old = outcome.checks.find(item => item.label === check.label)
        return [check.label, check.n, old.found, check.fields, check.text, check.found]
    })
    table('checks',['Verwacht type','Controles','Proef 08','Veld','Terra','Samen'],rows)
}

function drawCoverage() {
    const data = repeat.coverage[el('collection').value]
    el('subset').textContent = 'Aantal bronnen met een treffer, op een totaal van '+data.n
    el('chart').replaceChildren()
    const channels = {before:'Proef 08', fields:'Alleen veldregels', text:'Alleen Terra', combined:'Proef 09 samen'}
    for (const [kind, title] of Object.entries({...names, all:'Alle drie de categorieën'})) {
        const heading = document.createElement('h3')
        heading.textContent = title
        const grid = document.createElement('div')
        grid.className = 'tracks'
        for (const [key,label] of Object.entries(channels)) {
            const count = data[key][kind]
            const track = document.createElement('div')
            const bar = document.createElement('span')
            bar.className = key
            bar.style.width = count / data.n * 100 + '%'
            track.append(bar)
            const total = document.createElement('b')
            total.textContent = count
            grid.append(label,track,total)
        }
        el('chart').append(heading,grid)
    }
}

function types() {
    const c = repeat.channels
    el('origins').textContent = 'Over alle collecties samen vonden we '+c.combined+
        ' combinaties van bron en type, tegenover '+c.before+' eerder. Daarvan kwamen er '+c.fieldsOnly+
        ' uitsluitend uit vaste velden en '+c.textOnly+' uitsluitend uit Terra. Bij '+c.both+
        ' gaven beide dezelfde treffer. We tellen hier vóór de beoordeling door Astra.'
    table('retention',['Categorie','Behoud','Verdwenen','Erbij'],Object.entries(repeat.retention)
        .map(([kind,r]) => [names[kind],r.kept,r.lost,r.gained]))
    table('examples',['Type','Bronnen 08','Bronnen 09','Verdwenen','Erbij'],
        repeat.examples.map(t => [t.name,t.old,t.new,t.lost,t.gained]))
    table('types',['Categorie','Start','Actief 08','Voorstellen 09','Actief 09','Open 09'],repeat.categories.map(r => {
        const old = outcome.categories.find(item => item.kind === r.kind)
        return [names[r.kind],r.initial,old.active,r.proposed,r.active,r.pending]
    }))
    el('review').textContent = 'Na de controle zijn er '+sum(repeat.categories,'active')+
        ' actieve typen. De app hield '+repeat.invalid+
        ' individuele treffers buiten de telling na controle van de modeluitvoer. In proef 08 waren dat er '+outcome.invalid+'.'
}

function duration(seconds) {
    return Math.floor(seconds/60)+' min '+seconds%60+' s'
}

function costs() {
    const rows = []
    for (const [label,run] of [['08',outcome],['09',repeat]]) {
        for (const model of run.usage) {
            rows.push([label, model.model, model.calls, number(model.input), number(model.output), money(model.micro_usd)])
        }
    }
    table('usage',['Proef','Model','Aanroepen','Invoer','Uitvoer','Kosten'],rows)
    const previous = sum(outcome.usage,'micro_usd')
    const current = sum(repeat.usage,'micro_usd')
    el('cost').textContent = 'De totale kosten daalden van '+money(previous)+' naar '+money(current)+
        ' ('+Math.round(100*(1-current/previous))+'% lager). De doorlooptijd was '+duration(outcome.elapsed)+
        ' voor proef 08 en '+duration(repeat.elapsed)+' voor proef 09.'
}

for (const [key,title] of Object.entries(labels)) el('collection').add(new Option(title,key))
el('collection').onchange = drawCoverage
checks()
drawCoverage()
types()
costs()
