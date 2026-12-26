const group = document.querySelector('#group')
const strategy = document.querySelector('#strategy')
const stages = ['39 · Alleen oordeel', '40 · Citaat gevraagd', '+ Letterlijke controle', '+ Vormcontrole']
const number = (value, digits) => value.toLocaleString('nl-NL', {maximumFractionDigits:digits})

function fill(id, rows) {
  const table = document.querySelector(id)
  table.replaceChildren()
  rows.forEach((cells, i) => {
    const row = table.insertRow()
    for (const cell of [stages[i], ...cells]) row.insertCell().textContent = cell
  })
}

function draw() {
  const data = quality40[group.value][strategy.value]
  const targets = group.value==='all' ? 80 : group.value==='leeg' ? 0 : 20
  const controls = ['all','leeg'].includes(group.value)
  document.querySelector('#scope').textContent =
    data[0].calls+' kandidaten, waarvan '+data[0].candidates+' van de '+targets+' verwachte bronnen.'
  fill('#scores',data.map(row=>[
    targets ? row.direct+' / '+targets : '–',row.extra,controls ? row.false+' / 20' : '–',
    number(row.medianMs/1000,2)+' s','$ '+number(row.cost,5)
  ]))
}

fill('#audit',quality40.audit.map((row,i)=>[
  quality40.all.union[i].direct+' / 80',row.direct,row.context,row.nee
]))
group.onchange = draw
strategy.onchange = draw
draw()
