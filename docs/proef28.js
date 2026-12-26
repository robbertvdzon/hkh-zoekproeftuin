const group = document.querySelector('#group')
const percent = value => (value * 100).toLocaleString('nl-NL',{maximumFractionDigits:1})+'%'
function compare() {
  const rows = questions28.filter(row => group.value==='all' || row[0]===group.value)
  const total = calculate => rows.reduce((sum,row)=>sum+calculate(row),0)
  const count = rows.length
  const metrics = [
    ['Gemiddeld gevonden aandeel', i=>percent(total(r=>r[i][0]/r[1])/count)],
    ['Verwachte bronnen in top 10', i=>total(r=>r[i][0])+' / '+total(r=>r[1])],
    ['Verwachte bron op één', i=>total(r=>Number(r[i][2]===1))+' / '+count],
    ['Bruikbare plekken in top 10', i=>total(r=>r[i][1])+' / '+(10*count)],
    ['Precisie op tien resultaten', i=>percent(total(r=>r[i][1])/(10*count))]
  ]
  const table = document.querySelector('#scores')
  table.replaceChildren()
  for (const [label,score] of metrics) {
    const row = table.insertRow()
    for (const value of [label,score(2),score(3)]) row.insertCell().textContent = value
  }
  document.querySelector('#scope').textContent = count+' vragen. Het gemiddelde telt elke vraag even zwaar. De precisie gebruikt de aanvullende inhoudelijke beoordeling.'
}
group.onchange = compare
compare()
