const group = document.querySelector('#group')
const names = { exact:'Exact', fuzzy:'Fuzzy', graph:'Graph', vector:'Vector', combined:'Combinatie' }
const strategies = { filter:'Huidig filter', top3:'Combinatie top 3', vector3:'Vector top 3', union:'Filter + vector top 3' }
const number = (value, digits) => value.toLocaleString('nl-NL',{ maximumFractionDigits:digits })
function fill(id, rows) {
  const table = document.querySelector(id)
  table.replaceChildren()
  for (const cells of rows) {
    const row = table.insertRow()
    for (const text of cells) row.insertCell().textContent = text
  }
}
function draw() {
  const data = quality39[group.value]
  const controls = group.value==='all'||group.value==='leeg' ? 20 : 0
  document.querySelector('#scope').textContent = data.positive+' vragen met een referentie en '+controls+' controlevragen.'
  document.querySelector('#ranking').hidden = !data.positive
  fill('#routes', Object.entries(data.routes).map(([key,r])=>[
    names[key],r.first,r.top3,r.top10,key==='combined'?'–':r.without
  ]))
  fill('#selection', Object.entries(data.strategies).map(([key,s])=>[
    strategies[key],data.positive?s.candidates:'–',data.positive?s.direct:'–',data.positive?s.background:'–',
    s.extra,controls?s.false+' / '+controls:'–'
  ]))
  fill('#timing', Object.entries(data.strategies).map(([key,s])=>[
    strategies[key],s.calls,'$ '+number(s.cost,5),number(s.medianMs/1000,2)+' s',number(s.p95Ms/1000,2)+' s'
  ]))
}
group.onchange = draw
draw()
