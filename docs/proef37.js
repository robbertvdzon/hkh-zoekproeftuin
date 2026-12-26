const field = document.querySelector('#field')
const format = (number, digits) => number.toLocaleString('nl-NL', {maximumFractionDigits:digits})
function draw() {
  const rows = results37.filter(row=>row.field===field.value)
  const table = document.querySelector('#scores')
  table.replaceChildren()
  for (const r of rows) {
    const cells = [r.model, r.direct+'/21', r.context, r.extra, format(r.medianMs/1000,3)+' s',
      format(r.maxMs/1000,3)+' s', '$ '+format(r.cost,6)]
    const tr = table.insertRow()
    for (const value of cells) tr.insertCell().textContent = value
  }
  document.querySelector('#usage').textContent = rows.map(r=>r.model+' · '+format(r.input,0)+' in / '+format(r.output,0)+' uit').join('   |   ')
}
field.onchange = draw
draw()
