// De oude versie blijft zichtbaar totdat de lezer het voorstel accepteert.
function articleEditor({text, photos, fill, facts, charge}) {
  const panel=el('editor'), input=el('instruction'), status=el('editStatus')
  const history=[], preview=el('preview'), undo=el('undoEdit')
  let current, pending, busy=false
  panel.hidden=true
  undo.hidden=true
  status.textContent=input.value=''
  preview.replaceChildren()
  el('decision').hidden=true
  const message=value=>{status.textContent=value}

  function lock(value) {
    busy=value
    question.disabled=form.querySelector('button').disabled=value
    for (const b of document.querySelectorAll('#questions button,#correction button')) b.disabled=value
    for (const b of panel.querySelectorAll('button,textarea')) b.disabled=value
  }

  function render(version, container) {
    const {edition,images}=version
    container.replaceChildren()
    const rows=edition.paragraphs.map(part=>{
      if(part.heading) container.append(node('h3',part.heading))
      const p=node('p','')
      fill(p,part,edition.facts)
      if (container===preview && !current.edition.paragraphs.some(old=>old.text===part.text)) p.className='newText'
      container.append(p)
      return p
    })
    const occupied=new Set()
    images.forEach((source,index)=>{
      let position=edition.paragraphs.findIndex(part=>part.facts.some(n=>edition.facts[n-1].proof.source===source))
      if(position<0 || occupied.has(position)) {
        position=Math.floor((index+1)*rows.length/(images.length+1))
        while(occupied.has(position)) position=(position+1)%rows.length
      }
      occupied.add(position)
      rows[position].after(photos.get(source).cloneNode(true))
    })
  }

  function dismiss() {
    pending=null
    preview.replaceChildren()
    el('decision').hidden=true
    el('editControls').hidden=false
  }

  function display(version) {
    current=version
    facts.splice(0,facts.length,...current.edition.facts)
    render(version,el('draft'))
    el('changes').replaceChildren(...version.changes)
    el('stage').textContent=version.stage
    undo.hidden=!history.length
    dismiss()
    el('article').scrollIntoView()
  }

  function propose(version) {
    pending=version
    render(version,preview)
    el('editControls').hidden=true
    el('decision').hidden=false
    message('Vergelijk het voorstel met het artikel hierboven.')
    panel.scrollIntoView()
  }

  function illustrate(wish) {
    const fewer=/minder|verwijder|zonder|weghalen|haal .*weg/i.test(wish)
    const amount=Number(wish.match(/\b([1-8])\b/)?.[1] || (/\been foto\b/i.test(wish)?1:3))
    const images=current.images.slice()
    if(fewer) images.splice(/zonder|alle/i.test(wish)?0:-amount)
    else {
      const room=current.edition.paragraphs.length-images.length
      const candidates=[...photos.keys()].filter(id=>!images.includes(id))
      const cited=new Set(current.edition.paragraphs.flatMap(p=>p.facts.map(n=>current.edition.facts[n-1].proof.source)))
      candidates.sort((a,b)=>Number(cited.has(b))-Number(cited.has(a))||a-b)
      images.push(...candidates.slice(0,Math.min(room,amount)))
    }
    if(images.length===current.images.length)
      return message(fewer?'Er staan geen foto’s in de tekst.':'Geen extra foto’s beschikbaar in deze bronselectie of geen vrije alinea meer.')
    propose({...current,images})
  }

  async function submit() {
    const adjustment=input.value.trim()
    if(!current || busy || pending || !adjustment) return
    if(/\b(foto|afbeelding|illustratie|beeldmateriaal)/i.test(adjustment) &&
        !/\b(tekst|beschrijf|vertel|uitleg|alinea|uitbreiden|schrijf|paragraaf)\b/i.test(adjustment))
      return illustrate(adjustment)
    lock(true)
    message('De redactie leest het artikel en de oorspronkelijke bronnen…')
    let edition, done=false, failure='', changes=[]
    try {
      await stream(text,{receive({event,data}) {
        if(event==='audit') message('De aangepaste tekst wordt gecontroleerd aan de hand van de bronnen…')
        if(event==='revision') changes.push(node('p','Alinea '+data.paragraph+' · '+data.reason))
        if(event==='edition') edition=data
        if(event==='cost') charge(data)
        if(event==='expired') failure='De versie is verlopen of de bronnen zijn veranderd. Het artikel blijft staan.'
        if(event==='unchanged') failure='Geen onderbouwde aanpassing gevonden. Het artikel blijft ongewijzigd.'
        if(event==='failed') failure='De aanpassing kon niet volledig worden gecontroleerd. De vorige versie blijft staan.'
        if(event==='done') done=true
      },finishStream(){}},false,current.edition.key,adjustment)
      if(failure) return message(failure)
      if(!done || !edition?.paragraphs?.length) throw Error()
      propose({edition,images:current.images.slice(0,edition.paragraphs.length),changes,stage:'Aangepast · AI-controle afgerond'})
    } catch {
      message('Wijzigen is niet gelukt. Je artikel is bewaard. Probeer het opnieuw.')
    } finally { lock(false) }
  }

  el('editSubmit').onclick=submit
  el('extraPhoto').onclick=()=>illustrate('Meer foto’s')
  el('acceptEdit').onclick=()=>{
    history.push(current)
    display(pending)
    input.value=''
    message('Aanpassing overgenomen.')
  }
  el('cancelEdit').onclick=()=>{dismiss();message('Vorige versie behouden.')}
  undo.onclick=()=>{if(history.length){display(history.pop());message('Vorige versie hersteld.')}}
  return edition=>{
    current={edition,images:[],changes:[...el('changes').childNodes],stage:el('stage').textContent}
    panel.hidden=false
    dismiss()
  }
}
