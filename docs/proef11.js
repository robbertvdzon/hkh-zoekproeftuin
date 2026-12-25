const el = id => document.getElementById(id)
const number = n => n.toLocaleString('nl-NL')
const money = n => 'US$ '+(n / 1e6).toFixed(2).replace('.',',')
const sum = (rows,key) => rows.reduce((total,row) => total + row[key],0)
const kinds = {E:'Entiteiten',G:'Gebeurtenissen',R:'Relaties'}
const trials = ['08','09','11']
const latest = comparison.trials[2]
const startType = (name,kind='E') => comparison.recognition.find(row => row.kind === kind && row.name === name)
const strategies = {
    alle:['Alle collecties','Alle zeven extractors gebruiken dezelfde lijst met typen. De vaste velden blijven lokaal. Terra krijgt alleen vrije tekst met instructies voor de betreffende collectie.'],
    bidprent:['Bidprentjes','De lokale regels controleren de datums, plaatsen, achternaam en beide partnervelden. Een gevulde partnernaam wijst op een huwelijksrelatie. Er is geen modelaanvraag en er zijn nog geen personen aan elkaar gekoppeld.'],
    beeldbank:['Beeldbank','De collectie geeft Afbeelding. Velden voor fotograaf, plaats, wijk en straat leveren aanvullende aanwijzingen. Terra leest wie of wat de beschrijving noemt. Het beeld zelf is niet onderzocht.'],
    artikelen:['Artikelen','De app leest auteurs, medium, uitgever en publicatiejaar afzonderlijk. Terra zoekt naar het onderwerp en de gebeurtenissen. De publicatiedatum hoeft niet de datum van een beschreven gebeurtenis te zijn.'],
    library:['Bibliotheek','Het medium helpt een boek, tijdschrift of brochure te onderscheiden. De app zoekt ook naar auteur en uitgever. Terra leest de samenvatting en onderscheidt de schrijver van de beschreven persoon.'],
    objecten:['Objecten','De collectie geeft Voorwerp. Het makerveld kan ook een persoon of organisatie opleveren. Terra zoekt een specifiek voorwerptype, functie en herkomst. Materiaal blijft een eigenschap.'],
    transcripties:['Transcripties','De akte bepaalt de rollen. Bij een koopakte zoeken we koper en verkoper. Bij een hypotheek krijgen dezelfde velden geen kooprol. Terra zoekt onder meer naar percelen en ligging.'],
    archief:['Archief','Het veld voor publicatietype levert bij een krantenartikel zowel Krantenartikel als Krant op. Dat zegt nog niet om welke krant het gaat. Terra onderzoekt beschreven gebeurtenissen en onderscheidt plannen van uitvoering.']
}

function table(id,headings,rows) {
    const target = el(id)
    target.replaceChildren()
    const header = target.createTHead().insertRow()
    for (const title of headings) {
        const cell = document.createElement('th')
        cell.textContent = title
        header.append(cell)
    }
    const body = target.createTBody()
    for (const values of rows) {
        const row = body.insertRow()
        for (const value of values) row.insertCell().textContent = value ?? '–'
    }
}

const groups = {
    all: () => true,
    initial: row => row.initial,
    new: row => !row.initial,
    stable: row => !row.initial && row.counts.every(n => n !== null),
    unique: row => row.counts[0] === null && row.counts[1] === null && row.counts[2] !== null,
    missing: row => row.counts[2] === null,
    once: row => !row.initial && row.counts[2] === 1
}

function renderInventory() {
    const category = el('kind').value
    const group = groups[el('group').value]
    const search = el('term').value.trim().toLowerCase()
    const filtered = comparison.labels.filter(row =>
        (!category || row.kind === category) && group(row) && row.name.toLowerCase().includes(search))
    el('matches').textContent = filtered.length+' van '+comparison.labels.length+' typen'
    table('labels',['Type','Categorie','Startlijst','08','09','11'],filtered.map(row =>
        [row.name,kinds[row.kind],row.initial ? 'Ja' : 'Nee',...row.counts]))
    el('labels').parentElement.scrollTop = 0
}

function overview() {
    el('active').textContent = sum(latest.categories,'active')+' typen'
    el('stable').textContent = comparison.labels.filter(groups.stable).length+' typen'
    const person = startType('Persoon')
    el('recovered').textContent = person.recovered+' van '+person.lost
    const rows = Object.entries(kinds).map(([kind,title]) => {
        const categories = comparison.trials.map(run => run.categories.find(c => c.kind === kind))
        return [title,categories[0].initial,...categories.map(c => c.active)]
    })
    for (const [title,key] of [['Totaal actief','active'],['Nieuwe voorstellen','proposed'],['Nieuw behouden','accepted'],['Nog te beoordelen','pending']]) {
        rows.push([title,key === 'active' ? 105 : null,...comparison.trials.map(run => sum(run.categories,key))])
    }
    table('growth',['Categorie','Start','08','09','11'],rows)
    const decisions = latest.actions.map(a => [a.action,a.n])
    const count = key => Object.fromEntries(decisions)[key] || 0
    el('decisions').textContent = 'In 11 gingen '+sum(latest.categories,'merged')+' voorstellen op in een ander type. '+
        sum(latest.categories,'excluded')+' werden afgewezen of als eigenschap aangemerkt. Van de '+latest.proposedAliases+
        ' voorgestelde zoekvarianten zijn er '+count('ALIAS')+' toegevoegd. Er zijn '+comparison.labels.filter(groups.once).length+
        ' nieuwe actieve typen met bewijs in slechts één bron.'
}

function recognition() {
    const types = [startType('Persoon'),startType('Organisatie'),startType('Akte'),startType('Krant'),
        startType('Krantenartikel'),startType('Plaats'),startType('Gehuwd met','R'),startType('Koopt','R'),
        startType('Verkoopt','R'),startType('Publicatie','G')]
    table('recognition',['Starttype','08','09','11','Weg in 09','Terug in 11','Nieuw t.o.v. 08'],
        types.map(r => [r.name,...r.counts,r.lost,r.recovered,r.added]))
    const people = comparison.people
    el('publishers').textContent = 'Bij '+people.publisher+' van de '+people.total+
        ' bronnen met Persoon leverde het uitgeversveld een treffer op. Bij '+people.suspicious+
        ' daarvan bevatte dat veld een mogelijk signaal voor een publicatie of organisatie.'
    el('without').textContent = 'Laten we het uitgeversveld weg bij de persoonsherkenning, dan vallen '+
        people.publisherOnly+' bronnen af en blijven er '+people.otherProof+' over. Van de 26 eerder verdwenen treffers komen er dan '+
        people.recoveredWithoutPublisher+' terug. Dit is een nacontrole op dezelfde resultaten.'
    const rows = latest.checks.map(check => [check.label,check.n,...comparison.trials.map(run =>
        run.checks.find(c => c.label === check.label).found)])
    rows.push(['Totaal',sum(latest.checks,'n'),...comparison.trials.map(run => sum(run.checks,'found'))])
    table('checks',['Verwacht type','Controles','08','09','11'],rows)
}

function renderCollection() {
    const id = el('subset').value
    const data = comparison.collections[id]
    el('analysis').href = 'collecties.html'+(id === 'alle' ? '' : '#'+id)
    el('strategy').textContent = strategies[id][1]
    el('chartTitle').textContent = 'Alle drie de categorieën in één bron · '+data.n+' bronnen'
    el('chart').replaceChildren()
    data.runs.forEach((run,i) => {
        const row = document.createElement('div')
        row.className = 'trackrow'
        const track = document.createElement('div')
        const bar = document.createElement('span')
        bar.style.width = 100 * run.all / data.n + '%'
        track.append(bar)
        const count = document.createElement('b')
        count.textContent = run.all
        row.append('Proef '+trials[i],track,count)
        el('chart').append(row)
    })
    table('coverage',['Bronnen met','08','09','11 · Regels','11 · Terra','11 · Samen'],
        Object.entries({...kinds,all:'Alle drie'}).map(([key,title]) =>
            [title,data.runs[0][key],data.runs[1][key],data.fields[key],data.text[key],data.runs[2][key]]))
}

function costs() {
    const rows = comparison.trials.map((trial,i) => {
        const calls = model => trial.usage.find(item => item.model.endsWith(model)).calls
        const elapsed = Math.floor(trial.elapsed/60)+' min '+trial.elapsed%60+' s'
        return [trials[i],calls('terra'),calls('astra'),number(sum(trial.usage,'input')),
            number(sum(trial.usage,'output')),elapsed,money(sum(trial.usage,'micro_usd'))]
    })
    table('usage',['Proef','Terra','Astra','Invoertokens','Uitvoertokens','Tijd','Kosten'],rows)
    el('budget').textContent = 'De limiet voor proef 11 was US$ 10. De app hield '+latest.invalid+
        ' losse treffers buiten de telling na controle van de modeluitvoer.'
}

for (const [key,[title]] of Object.entries(strategies)) el('subset').add(new Option(title,key))
el('kind').onchange = el('group').onchange = el('term').oninput = renderInventory
el('subset').onchange = renderCollection
for (const button of document.querySelectorAll('[data-term]')) {
    button.onclick = () => {
        el('term').value = button.dataset.term
        el('kind').value = ''
        el('group').value = 'all'
        renderInventory()
    }
}
el('channels').textContent = 'Over alle collecties samen leverde proef 11 vóór de beoordeling '+comparison.onlyFields+
    ' combinaties van bron en type uitsluitend via de veldregels op, '+comparison.onlyText+
    ' uitsluitend via Terra en '+comparison.both+' via beide.'
overview()
renderInventory()
recognition()
renderCollection()
costs()
