const group = document.querySelector('#group')
const metric = document.querySelector('#metric')
const names = {combined:'Gecombineerd',exact:'Exact',fuzzy:'Fuzzy',graph:'Graph',vector:'Vector'}
const definitions = {
  recall:'Welk deel van de verwachte bronnen staat gemiddeld per vraag bij de eerste tien? Hoger is beter.',
  top:'Bij hoeveel vragen staat een verwachte bron direct bovenaan? Hoger is beter.',
  mrr:'Plek één geeft 1 punt, plek twee ½, plek drie ⅓. Buiten de eerste tien telt als nul. Hoger is beter.',
  miss:'Hoeveel vragen leveren in de eerste tien geen enkele verwachte bron op? Lager is beter.',
  missing:'Elke ontbrekende bron telt per vraag één keer mee. Lager is beter.',
  ms:'Tijd per parallelle route. Lager is sneller. Samenvoegen voegt minder dan 1 ms toe in de mediaan over alle vragen.'
}
function draw() {
  const key = metric.value
  const rows = Object.entries(measurement[group.value]).filter(([name])=>key!=='ms'||name!=='combined')
  const direction = ['ms','missing','miss'].includes(key)?1:-1
  rows.sort((a,b)=>direction*(a[1][key]-b[1][key]))
  const max = {recall:100,mrr:1,top:group.value==='all'?30:6}[key] || Math.max(1,...rows.map(row=>row[1][key]))
  document.querySelector('#explain').textContent = definitions[key]
  const bars = document.querySelector('#bars')
  bars.replaceChildren()
  for (const [name,stats] of rows) {
    const row = document.createElement('p')
    const value = document.createElement('b')
    value.style.float = 'right'
    value.textContent = stats[key].toLocaleString('nl-NL')+({ms:' ms',recall:'%'}[key]||'')
    const bar = document.createElement('span')
    const fraction = stats[key]/max*100
    const color = name==='combined'?'#b64022':'#00675e'
    bar.style.cssText = 'display:block;height:10px;background:linear-gradient(to right,'+color+' '+fraction+'%,#dee8e3 '+fraction+'%)'
    row.append(value,names[name],bar)
    bars.append(row)
  }
}
group.onchange = metric.onchange = draw
draw()
