const group = document.querySelector('#group')
const metric = document.querySelector('#metric')
const variants = ['A · Origineel','B · Analyse','C · Beide']
const methods = {exact:'Exact',fuzzy:'Fuzzy',graph:'Graph',vector:'Vector',combined:'Gecombineerd'}
function fill(id, rows) {
  const table = document.querySelector(id)
  table.replaceChildren()
  for (const cells of rows) {
    const row = table.insertRow()
    for (const value of cells) row.insertCell().textContent = value
  }
}
function draw() {
  const rows = quality42[group.value]
  const refs = group.value==='all'?80:group.value==='leeg'?0:20
  const controls = group.value==='all'||group.value==='leeg'?20:0
  const count = v=>refs?v:'–'
  document.querySelector('#scope').textContent = refs+' vragen met een referentie en '+controls+' controlevragen.'
  fill('#mainScores',rows.map((r,i)=>[variants[i],count(r.routes.combined[0]),count(r.routes.combined[2]),count(r.passed),count(r.found),r.candidates]))
  fill('#routes',Object.entries(methods).map(([m,name])=>[name,...rows.map(r=>count(r.routes[m][metric.value]))]))
  fill('#extra',rows.map((r,i)=>[variants[i],r.direct,r.context,r.nee,controls?r.control+' / 20':'–']))
}
group.onchange=draw
metric.onchange=draw
draw()
fill('#timing',quality42.all.map((r,i)=>[variants[i],(r.ms/1000).toFixed(2).replace('.',',')+' s','$ '+r.cost.toFixed(5).replace('.',',')]))
