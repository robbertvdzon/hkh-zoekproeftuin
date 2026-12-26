const scope = document.querySelector('#scope')
const stage = document.querySelector('#stage')
const format = (n,digits) => n.toLocaleString('nl-NL',{ maximumFractionDigits:digits })
function fill(id, rows) {
  const table = document.querySelector(id)
  table.replaceChildren()
  for (const cells of rows) {
    const row = table.insertRow()
    for (const value of cells) row.insertCell().textContent = value
  }
}
function draw() {
  const full = scope.value==='full'
  const count = full ? 100 : 20
  const rows = quality41[scope.value].map(r=>({name:r.name,...r[stage.value]}))
  document.querySelector('#selection').textContent = full
    ? '100 vragen · 80 met referentie · 20 controles · 315 kandidaten per model'
    : '20 gelote vragen · 16 met referentie · 4 controles · 61 kandidaten per model'
  fill('#scores',rows.map(r=>[
    r.name,r.found+' / '+(full?80:16),r.good,r.background,r.wrong,r.falseQuestions+' / '+(full?20:4)
  ]))
  fill('#performance',rows.map(r=>[
    r.name,r.exact+' / '+r.direct,format(100*r.exact/r.direct,1)+'%',
    format(r.median/1000,2)+' s','$ '+format(r.cost,5),'$ '+format(r.cost/count,6)
  ]))
}
scope.onchange=draw
stage.onchange=draw
draw()
fill('#usage',quality41.usage.map(r=>[
  r.name,r.calls,format(r.input,0),format(r.output,0),r.unknown,'$ '+format(r.cost,6)
]))
