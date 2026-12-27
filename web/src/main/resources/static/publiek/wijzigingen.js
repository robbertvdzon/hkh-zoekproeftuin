// Alleen leesbare tekst en uitkomsten. Geen versiesleutels of volledige modelinvoer.
function editLog() {
  const panel=document.getElementById('editHistory')
  const entries=panel.querySelector('ol')
  const key='hkh.article.edits.v1'
  let records=[]
  try { records=JSON.parse(sessionStorage.getItem(key)||'[]') } catch {}
  function line(tag,text) {
    const element=document.createElement(tag)
    element.textContent=text
    return element
  }
  function show() {
    entries.replaceChildren()
    panel.hidden=!records.length
    for(const record of records) {
      const item=line('li','')
      const detail=line('details','')
      const date=new Date(record.time).toLocaleString('nl-NL')
      detail.append(line('summary',date+' · '+record.request),line('strong',record.question),line('p',record.result))
      if(record.extra!==undefined) detail.append(line('p',record.extra<0?'Aanvullende zoekactie mislukt':record.extra+' aanvullende bronnen gelezen'))
      for(const issue of record.issues||[]) detail.append(line('p','Overgeslagen · '+issue))
      for(const change of record.changes) {
        if(change.before) detail.append(line('del',change.before))
        if(change.after) detail.append(line('ins',change.after))
      }
      if(record.review.length) {
        const audit=line('details','')
        audit.append(line('summary','Broncontrole per alinea'))
        for(const row of record.review) {
          audit.append(line('strong','Alinea '+row.paragraph+' · '+row.reason),line('p',row.replacement||'Geschrapt'))
        }
        detail.append(audit)
      }
      item.append(detail)
      entries.append(item)
    }
  }
  function save() {
    show()
    try {
      if(records.length) sessionStorage.setItem(key,JSON.stringify(records))
      else sessionStorage.removeItem(key)
    } catch { panel.querySelector('small').textContent='Opslag niet beschikbaar. Alleen zichtbaar tot het herladen.' }
  }
  panel.querySelector('button').onclick=()=>{records=[];save()}
  show()
  return record=>{
    records=[record,...records].slice(0,20)
    save()
  }
}
const logEdit=editLog()
