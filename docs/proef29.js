// Alleen geaggregeerde beoordelingen van de lokale toetsset.
const groups = {
  naam: {questions:5, expected:5, context:0, kept:5, empty:0},
  fout: {questions:5, expected:5, context:0, kept:5, empty:0},
  feit: {questions:5, expected:6, context:4, kept:15, empty:0},
  vrij: {questions:5, expected:5, context:0, kept:5, empty:0},
  leeg: {questions:10, expected:0, context:0, kept:11, empty:6}
}
const group = document.querySelector('#group')
function compare() {
  const rows = group.value==='all' ? Object.values(groups) : [groups[group.value]]
  const total = key => rows.reduce((sum,row)=>sum+row[key],0)
  const count = total('questions')
  const expected = total('expected')
  const useful = expected + total('context')
  const kept = total('kept')
  const percent = ratio => ratio.toLocaleString('nl-NL',{style:'percent',maximumFractionDigits:1})
  // In deze meting bleven alle referenties en geen van de vier extra contextbronnen over.
  const metrics = [
    ['Getoonde resultaten',count*10,kept],
    ['Vooraf aangewezen bronnen',expected,expected],
    ['Aanvullende context',total('context'),0],
    ['Bruikbaar aandeel',percent(useful/(count*10)),percent(expected/kept)],
    ['Vragen zonder treffers',0,total('empty')]
  ]
  const table = document.querySelector('#scores')
  table.replaceChildren()
  for (const values of metrics) {
    const row = table.insertRow()
    for (const value of values) row.insertCell().textContent = value
  }
  document.querySelector('#scope').textContent = count+' vragen. Het bruikbare aandeel telt alle vooraf gekozen bronnen en aanvullende context mee.'
}
group.onchange = compare
compare()
