// Alleen leesbare tekst en uitkomsten. Geen versiesleutels of volledige modelinvoer.
function editLog() {
  const panel=document.getElementById('editHistory')
  const entries=panel.querySelector('ol')
  const outcome=document.getElementById('editOutcome')
  const link=document.getElementById('editLogLink')
  let records=[]
  panel.open=false
  outcome.hidden=true
  // De vorige pagina deelde alle artikelen via één sleutel in het tabblad.
  try { sessionStorage.removeItem('hkh.article.edits.v1') } catch {}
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
      for(const part of record.parts) {
        detail.append(line('strong',part.label+' · '+part.status),line('p',part.detail))
      }
      for(const issue of record.issues||[]) detail.append(line('p','Overgeslagen · '+issue))
      for(const change of record.changes) {
        if(change.before) detail.append(line('del',change.before))
        if(change.after) detail.append(line('ins',change.after))
      }
      if(record.review.length) {
        const audit=line('details','')
        audit.append(line('summary','Broncontrole per alinea'))
        for(const row of record.review) {
          audit.append(line('strong','Alinea '+row.paragraph+' · '+row.reason),line('p',row.replacement||'Voorstel afgewezen. Eventuele oorspronkelijke tekst blijft staan.'))
        }
        detail.append(audit)
      }
      item.append(detail)
      entries.append(item)
    }
  }
  panel.querySelector('button').onclick=()=>{
    records=[]
    show()
    outcome.hidden=true
  }
  show()
  return record=>{
    records=[record,...records].slice(0,20)
    show()
    const list=document.getElementById('editParts')
    list.replaceChildren()
    for(const part of record.parts) {
      const row=line('li','')
      row.dataset.state=part.status==='Gelukt'?'ok':'warning'
      row.append(line('strong',part.status+' · '),part.label)
      const note=part.note || (part.detail.length<=115?part.detail:'')
      if(note) row.append(line('span',' — '+note))
      list.append(row)
    }
    outcome.hidden=false
    const target=entries.querySelector('details')
    link.onclick=event=>{
      event.preventDefault()
      panel.open=target.open=true
      target.querySelector('summary').focus({preventScroll:true})
      target.scrollIntoView({block:'start',behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'})
    }
  }
}

// Alleen daadwerkelijk geplaatste tekst telt mee. Een expliciete bronbeperking
// blijft ook in het korte overzicht zichtbaar, met de hele passage in het log.
function editOutcome(part,applied) {
  if(!applied) return {...part,status:'Niet gelukt',detail:'Geen tekstwijziging toegepast.'}
  if(part.status==='Niet aangetoond') return part
  const lines=part.detail.split(/(?<=[.!?])\s+/)
  const limitations=lines.filter(line=>/\b(?:geen (?:uitslag|verdere|datum|details|gegevens)|niet bekend|onbekend|ontbreekt|niet vermeld)\b/i.test(line))
  if(!limitations.length) return part
  return {...part,status:limitations.length===lines.length?'Niet aangetoond':'Deels gelukt',note:limitations[0]}
}
