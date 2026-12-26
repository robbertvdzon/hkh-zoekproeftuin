const element = id => document.getElementById(id)
const number = n => n.toLocaleString('nl-NL')
const percent = (part, total) => (part / total).toLocaleString('nl-NL', {style:'percent', maximumFractionDigits:2})
const decision = {K:'Kandidaat', T:'Bespreken', V:'Variant', D:'Dubbeling', F:'Ongeschikt'}
const unnecessary = ['V','D','F']
let phase = 'proef'

function addRow(body, cells) {
  const row = element(body).insertRow()
  for (const cell of cells) row.insertCell().textContent = cell
}

function showProposals() {
  const query = element('query').value.toLowerCase().trim()
  const status = element('status').value
  const column = phase === 'proef' ? 3 : 4
  const matches = proef16.table.filter(([name, code, reason, pilot, rest]) => {
    if (!(phase === 'proef' ? pilot : rest)) return false
    if (status === 'bad' && !unnecessary.includes(code)) return false
    if (!['bad','all',code].includes(status)) return false
    return (name + ' ' + reason).toLowerCase().includes(query)
  })
  matches.sort((a,b) => b[column] - a[column] || a[0].localeCompare(b[0],'nl'))
  element('results').replaceChildren()
  for (const item of matches) addRow('results',[item[0],decision[item[1]],item[2],number(item[column])])
  element('summary').textContent = matches.length + ' van ' + proef16[phase].labels.N + ' namen'
}

function showPhase(key) {
  phase = key
  const {sources, labels, total, groups, pairs} = proef16[key]
  for (const button of element('round').children) button.setAttribute('aria-pressed',button.value === key)
  element('verdict').textContent = 'Bij ' + number(sources.bad) + ' van de ' + number(total) +
    ' bronnen (' + percent(sources.bad,total) + ') stelde Terra minstens één overbodig type voor.'
  element('breakdown').textContent = 'Bij ' + number(sources.N) + ' bronnen kwam een nieuw voorstel. Van de ' +
    number(labels.N) + ' verschillende namen zijn er ' + labels.K + ' kandidaat, ' + labels.bad +
    ' overbodig en ' + labels.T + ' te bespreken. Tel je herhalingen in andere bronnen mee, dan zijn ' +
    number(pairs.bad) + ' van de ' + number(pairs.N) + ' voorstellen overbodig.'
  element('aliases').textContent = 'Daarnaast stelde Terra ' + labels.Z + ' verschillende zoektermen voor bij ' +
    number(sources.Z) + ' bronnen. Die tellen apart.'
  element('groups').replaceChildren()
  element('check').hidden = key !== 'proef'
  for (const [title,total,active,proposals,bad,aliases,hits] of groups) {
    const cells = [title,...[total,active,proposals,bad,aliases].map(number)]
    if (key === 'proef') cells.push(hits + ' / 10')
    addRow('groups',cells)
  }
  showProposals()
}

for (const [key,label] of [['proef','Steekproef'],['rest','Overige bronnen']]) {
  if (!proef16[key]) continue
  const button = document.createElement('button')
  button.textContent = label + ' · ' + number(proef16[key].total)
  button.value = key
  button.onclick = () => showPhase(key)
  element('round').append(button)
}
const hits = proef16.proef.groups.reduce((sum,row) => sum + row[6],0)
element('anchors').textContent = 'In 70 proefbronnen koos ik per bron één verwacht type. Terra vond dat ' +
  hits + ' keer terug. In de beeldbank ontbraken bijvoorbeeld Weg, Woning en Bos.'
element('follow').textContent = proef16.rest
  ? 'De overige 23.404 bronnen zijn apart geteld. Hieronder vallen ook lege of summier beschreven records. De percentages van beide rondes zijn daardoor niet rechtstreeks vergelijkbaar.'
  : 'De controle van de overige 23.404 bronnen loopt. De cijfers hierboven gaan alleen over de steekproef.'
element('status').onchange = showProposals
element('query').oninput = showProposals
showPhase(phase)
