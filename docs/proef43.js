const group = document.querySelector('#group')
const metric = document.querySelector('#metric')
const variants = ['A · Origineel', 'B · Analyse', 'C · Beide']
const methods = {exact:'Exact', fuzzy:'Fuzzy', graph:'Graph', vector:'Vector', combined:'Gecombineerd'}

function fill(id, rows) {
  const table = document.querySelector(id)
  table.replaceChildren()
  for (const cells of rows) {
    const row = table.insertRow()
    for (const value of cells) row.insertCell().textContent = value
  }
}

function draw() {
  const old = quality42[group.value]
  const current = quality43[group.value]
  const control = group.value === 'leeg'
  const controls = control || group.value === 'all'
  const count = group.value === 'all' ? 80 : 20
  const pair = (a,b) => control ? '–' : a + ' → ' + b
  document.querySelector('#scope').textContent = control
    ? 'De twintig controlevragen hebben geen vaste referentie. Kijk hieronder naar de extra treffers.'
    : 'Van 250 naar 2.465 documenten. Per kolom zie je proef 42 → 43 voor ' + count + ' vaste referenties.'
  fill('#mainScores', current.map((r,i) => {
    const prev = old[i]
    return [variants[i], pair(prev.routes.combined[0],r.routes.combined[0]),
      pair(prev.routes.combined[2],r.routes.combined[2]), pair(prev.passed,r.passed),
      pair(prev.found,r.found), prev.candidates+' → '+r.candidates]
  }))
  fill('#routes', Object.entries(methods).map(([m,name]) => [name,
    ...current.map((r,i) => pair(old[i].routes[m][metric.value], r.routes[m][metric.value]))]))
  fill('#extra', current.map((r,i) => [variants[i],r.direct,r.context,r.nee,controls ? r.control+' / 20' : '–']))
}
group.onchange = draw
metric.onchange = draw
draw()
