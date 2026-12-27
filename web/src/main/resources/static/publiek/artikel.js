// De gecontroleerde versie vervangt de tekst op dezelfde plek. Herstel blijft lokaal.
function articleEditor({text, photos, fill, facts, charge, sources, register}) {
  const panel=el('editor'), input=el('instruction'), status=el('editStatus')
  const history=[], undo=el('undoEdit'), restore=el('restoreEdit'), draft=el('draft')
  const bar=el('editProgress'), meter=el('editMeter'), clock=el('editClock')
  const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
  let record
  let current, busy=false
  panel.hidden=bar.hidden=undo.hidden=restore.hidden=true
  status.textContent=input.value=''

  function message(value, count, total) {
    status.textContent=value
    if(total) { meter.max=total; meter.value=count }
    else meter.removeAttribute('value')
  }

  function scroll(target,block='start') {
    target.scrollIntoView({block,behavior:reduced?'instant':'smooth'})
  }

  function lock(value) {
    busy=value
    el('stage').hidden=value
    undo.hidden=restore.hidden=value || !history.length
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
      container.append(p)
      return p
    })
    placePhotos(rows,images)
  }

  function placePhotos(rows,images) {
    for(const {source,index} of images) rows[index].after(photos.get(source).cloneNode(true))
  }

  // Een traag geladen foto mag alleen de nog onbewerkte versie aanvullen.
  function refreshPhotos() {
    if(!current || busy || history.length || panel.hidden) return
    const rows=[...draft.querySelectorAll('p:not([hidden])')]
    if(rows.length!==current.edition.paragraphs.length) return
    current.images=photoPlan(current.edition,photos)
    draft.querySelectorAll('figure').forEach(figure=>figure.remove())
    placePhotos(rows,current.images)
  }

  function display(version) {
    current=version
    register(version.references,true)
    facts.splice(0,facts.length,...current.edition.facts)
    render(version,draft)
    el('changes').replaceChildren(...version.changes)
    el('stage').textContent=version.stage
  }

  // Zoek de eerstvolgende ongewijzigde regel. Een invoeging verschuift zo de
  // overige alinea’s zonder ze allemaal als gewijzigde tekst te markeren.
  function differences(next) {
    const old=[...draft.children], changes=[]
    let i=0, j=0
    while(i<old.length || j<next.length) {
      if(old[i] && next[j] && old[i].isEqualNode(next[j])) {i++;j++;continue}
      const insert=next[j] && (!old[i] || next.slice(j+1).some(n=>n.isEqualNode(old[i])))
      const remove=!next[j] || old.slice(i+1).some(n=>n.isEqualNode(next[j]))
      const anchor=old[i]
      const before=insert?null:old[i++]
      const after=insert || !remove?next[j++]:null
      changes.push({before,after,anchor})
    }
    return changes
  }

  async function apply(version) {
    const container=document.createDocumentFragment()
    render(version,container)
    render(current,draft)
    const changes=differences([...container.children])
    if(!changes.length) return message('Er zijn geen wijzigingen in de tekst of de foto’s.')
    for(const [index,{before,after,anchor}] of changes.entries()) {
      message('Stap 3 van 3 · Artikel bijwerken · wijziging '+(index+1)+' van '+changes.length,index+1,changes.length)
      if(before) {
        scroll(before,'center')
        before.classList.add('before')
        await delay(reduced?100:950)
      }
      if(after) {
        draft.insertBefore(after,anchor||null)
        after.classList.add('after')
        scroll(after,'center')
        setTimeout(()=>after.classList.remove('after'),3000)
      }
      before?.remove()
      await delay(reduced?100:950)
    }
    record.changes=changes.map(({before,after})=>({before:before?.textContent,after:after?.textContent}))
    history.push(current)
    current=version
    register(version.references,true)
    facts.splice(0,facts.length,...version.edition.facts)
    el('changes').replaceChildren(...version.changes)
    el('stage').textContent=version.stage
    input.value=''
    bar.dataset.state='done'
    message('Artikel aangepast · '+changes.length+(changes.length===1?' wijziging':' wijzigingen'))
  }

  function illustrate(wish) {
    const fewer=/minder|verwijder|zonder|weghalen|haal .*weg/i.test(wish)
    const amount=Number(wish.match(/\b([1-8])\b/)?.[1] || (/\been foto\b/i.test(wish)?1:3))
    const count=fewer?(/zonder|alle/i.test(wish)?0:Math.max(0,current.images.length-amount))
                     :current.images.length+amount
    const images=fewer?current.images.slice(0,count)
      :photoPlan(current.edition,photos,count,current.images)
    if(images.length===current.images.length)
      return message(fewer?'Er staan geen foto’s in de tekst.':'Geen extra foto’s beschikbaar in deze bronselectie of geen vrije alinea meer.')
    return apply({...current,images,requested:images.length})
  }

  async function submit(adjustment, pending=null) {
    const resume=el('resumeAudit')
    resume.hidden=true
    if(!current || busy) return
    if(!adjustment) return input.focus()
    const picture=/\b(foto|afbeelding|illustratie|beeldmateriaal)/i.test(adjustment) &&
        !/\b(beschrijf|vertel|uitleg|uitbreiden|schrijf|paragraaf)\b/i.test(adjustment)
    const list=/\b(lijst(je)?|opsomming|opsommen|op een rij)\b/i.test(adjustment)
    record=pending?.record || {time:Date.now(),question:text,request:adjustment,changes:[],review:[],issues:[]}
    el('editRequest').textContent='Je verzoek · '+adjustment
    bar.dataset.state='busy'
    lock(true)
    bar.hidden=meter.hidden=false
    const start=performance.now()
    const tick=()=>{clock.textContent=Math.floor((performance.now()-start)/1000)+' s'}
    tick()
    const timer=setInterval(tick,1000)
    message(picture?'Foto’s uit de beeldbank selecteren…':'Stap 1 van 3 · Artikel en bronnen opnieuw lezen…')
    scroll(el('article'))
    try {
      if(picture) {
        await delay(reduced?100:750)
        await illustrate(adjustment)
      } else await editText(adjustment,list,pending)
    } catch {
      display(current)
      message('Wijzigen is niet gelukt. Je artikel is bewaard. Probeer het opnieuw.')
    } finally {
      scroll(el('article'))
      if(bar.dataset.state==='busy') bar.dataset.state='warning'
      clearInterval(timer)
      meter.hidden=true
      clock.textContent=''
      lock(false)
      if(record.issues.length && bar.dataset.state==='done')
        message(status.textContent+' · '+record.issues.length+' overgeslagen, zie wijzigingslog')
      logEdit({...record,result:status.textContent})
    }
  }

  async function editText(adjustment,list,pending) {
    // Dezelfde versie en dezelfde bronnen. Geef elk lijstpunt zijn eigen bewijs.
    const guidance=' Zet elk punt in een aparte nieuwe alinea die begint met • en een eigen bronverwijzing heeft. Geef ook een gedeeltelijke lijst als alleen die aantoonbaar is. Benoem de beperking.'
    const instruction=list && adjustment.length+guidance.length<=600?adjustment+guidance:adjustment
    let references=current.references
    let edition, done=false, failure='', changes=pending?.changes || [], count=0
    await stream(text,{receive({event,data}) {
      if(event==='searching') message('Stap 1 van 3 · Extra bronnen zoeken naast de '+data+' eerdere bronnen…')
      if(event==='additional') {
        record.extra=data
        message(data<0?'Zoeken mislukt · eerdere bronnen lezen…':'Stap 1 van 3 · '+data+' extra bronnen · wijziging schrijven…')
      }
      if(event==='references') references=data
      if(event==='proposed') message('Stap 1 van 3 · '+data+' wijzigingen voorgesteld')
      if(event==='rejected') record.issues.push(data)
      if(event==='incomplete') record.issues.push('Controle ontbreekt voor '+data+' alinea’s')
      if(event==='audit') {
        count=data
        message('Stap 2 van 3 · Broncontrole · '+changes.length+' van '+count+' alinea’s',changes.length,count)
      }
      if(event==='resume') {
        const resume=el('resumeAudit')
        const saved={key:data,changes,record:structuredClone(record)}
        resume.onclick=()=>submit(adjustment,saved)
        resume.hidden=false
        failure='Controle gestopt · '+changes.length+' van '+count+' alinea’s gecontroleerd. De vorige versie blijft staan.'
      }
      if(event==='retry') message('Ontbrekende alinea’s opnieuw controleren…')
      if(event==='revision') {
        record.review.push(data)
        changes.push(node('p','Alinea '+data.paragraph+' · '+data.reason))
        message('Stap 2 van 3 · Broncontrole · '+changes.length+' van '+count+' alinea’s',changes.length,count)
      }
      if(event==='edition') edition=data
      if(event==='cost') charge(data)
      if(event==='expired') failure='De versie is verlopen of de bronnen zijn veranderd. Het artikel blijft staan.'
      if(event==='unchanged') failure=count
        ?'Na de broncontrole bleef geen wijziging over. Het artikel is ongewijzigd.'
        :'Geen onderbouwde wijziging gevonden in de geselecteerde bronnen. Het artikel is ongewijzigd.'
      if(event==='failed') failure=(record.issues[0] || (count?'Broncontrole mislukt':'Wijzigingsvoorstel mislukt'))+'. De vorige versie blijft staan.'
      if(event==='done') done=true
    },finishStream(){}},false,pending?.key || current.edition.key,pending?undefined:instruction)
    if(failure) return message(failure)
    if(!done || !edition?.paragraphs?.length) throw Error()
    if(list) {
      const additions=edition.paragraphs.filter(p=>!current.edition.paragraphs.some(old=>old.text===p.text))
      if(!additions.some(p=>/^\s*(?:•|[-*] |\d+[.)] )/m.test(p.text)))
        return message('Geen herkenbare lijst ontvangen. De vorige versie is bewaard. Probeer een kortere lijst of een andere vraag.')
    }
    const requested=current.requested
    await apply({edition,references,images:photoPlan(edition,photos,requested),requested,changes,stage:'Aangepast · AI-controle afgerond'})
  }

  el('editSubmit').onclick=()=>submit(input.value.trim())
  el('extraPhoto').onclick=()=>submit('Meer foto’s')
  restore.onclick=undo.onclick=()=>{
    if(!busy && history.length) {
      el('resumeAudit').hidden=true
      display(history.pop())
      undo.hidden=restore.hidden=!history.length
      bar.dataset.state='done'
      message('Vorige versie hersteld.')
      scroll(el('article'))
    }
  }
  function start(edition) {
    current={edition,references:sources.slice(),images:[],changes:[...el('changes').childNodes],stage:el('stage').textContent}
    panel.hidden=false
    refreshPhotos()
  }
  return {start,refreshPhotos}
}
