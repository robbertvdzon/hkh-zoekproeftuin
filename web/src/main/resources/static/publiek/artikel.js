// De gecontroleerde versie vervangt de tekst op dezelfde plek. Herstel blijft lokaal.
function scrollToArticle() {
  el('article').scrollIntoView({block:'start',behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'})
}

function articleEditor({text, photos, fill, facts, charge, sources, register, sourceLink}) {
  const panel=el('editor'), input=el('instruction'), status=el('editStatus')
  const history=[], undo=el('undoEdit'), restore=el('restoreEdit'), draft=el('draft')
  const bar=el('editProgress'), meter=el('editMeter'), clock=el('editClock')
  const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
  const logEdit=editLog()
  let record
  let current, busy=false
  const chat=el('chat'), chatInput=el('chatInput'), messages=el('messages'), chatStatus=el('chatStatus')
  chat.hidden=true
  messages.replaceChildren()
  chatInput.value=chatStatus.textContent=''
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
    chatInput.disabled=el('chatSubmit').disabled=value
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
    for(const {source,index,figure} of images) rows[index].after((figure||photos.get(source)).cloneNode(true))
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
    showReviews(version.changes,!!version.changes[0]?.dataset.edit)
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
    showReviews(version.changes,!!version.changes[0]?.dataset.edit)
    el('stage').textContent=version.stage
    input.value=''
    bar.dataset.state='done'
    message('Artikel aangepast · '+changes.length+(changes.length===1?' wijziging':' wijzigingen'))
  }

  async function submit(adjustment, pending=null) {
    const resume=el('resumeAudit')
    resume.hidden=true
    if(!current || busy) return
    if(!adjustment) return input.focus()
    const list=/\b(lijst(je)?|opsomming|opsommen|op een rij)\b/i.test(adjustment)
    record=pending?.record || {time:Date.now(),question:text,request:adjustment,changes:[],review:[],issues:[]}
    el('editOutcome').hidden=true
    const previous=current
    el('editRequest').textContent='Je verzoek · '+adjustment
    bar.dataset.state='busy'
    lock(true)
    bar.hidden=meter.hidden=false
    const start=performance.now()
    const tick=()=>{clock.textContent=Math.floor((performance.now()-start)/1000)+' s'}
    tick()
    const timer=setInterval(tick,1000)
    message('Stap 1 van 3 · Artikel en bronnen opnieuw lezen…')
    scroll(el('article'))
    try {
      await editText(adjustment,list,pending)
    } catch {
      display(current)
      message('Wijzigen is niet gelukt. Je artikel is bewaard. Probeer het opnieuw.')
    } finally {
      if(bar.dataset.state==='busy') bar.dataset.state='warning'
      clearInterval(timer)
      meter.hidden=true
      clock.textContent=''
      lock(false)
      const updated=current!==previous
      const parts=(record.textResults || []).map(part=>editOutcome(part,updated && current.edition!==previous.edition))
      if(!parts.length && (!record.imagePlan || record.imagePlan.text)) {
        const changed=updated && current.edition!==previous.edition
        parts.push({label:'Tekst',status:changed?'Aangepast':'Niet gelukt',
          detail:changed?'Zie de verschillen in het log.':'Geen gecontroleerde tekstwijziging.'})
      }
      if(record.imagePlan) {
        const plan=record.imagePlan
        const n=Math.abs(current.images.length-previous.images.length)
        parts.push({label:plan.image==='*'?'Foto’s':'Foto’s van '+plan.image,
          status:!n?'Niet gelukt':n<plan.amount && !(plan.remove && !current.images.length)?'Deels gelukt':'Gelukt',
          detail:n?n+(n===1?' foto':' foto’s')+(plan.remove?' verwijderd':' toegevoegd'):'Geen passende foto gewijzigd.'})
      }
      record.parts=parts
      if(updated) {
        const partial=parts.some(part=>!['Gelukt','Aangepast'].includes(part.status)) || record.issues.length
        bar.dataset.state=partial?'warning':'done'
        message(partial?'Artikel gedeeltelijk aangepast':'Artikel aangepast')
      }
      logEdit({...record,result:status.textContent})
      scrollToArticle()
    }
  }

  async function editText(adjustment,list,pending) {
    // Dezelfde versie en dezelfde bronnen. Geef elk lijstpunt zijn eigen bewijs.
    const guidance=' Zet elk punt in een aparte nieuwe alinea die begint met • en een eigen bronverwijzing heeft. Geef ook een gedeeltelijke lijst als alleen die aantoonbaar is. Benoem de beperking.'
    const instruction=list && adjustment.length+guidance.length<=600?adjustment+guidance:adjustment
    let references=current.references
    let imagePlan=pending?.imagePlan
    const illustrations=pending?.illustrations || []
    let edition, done=false, failure='', changes=pending?.changes || [], count=0
    await stream(text,{receive({event,data}) {
      if(event==='imagePlan') {
        imagePlan=record.imagePlan=data
        message((data.remove?'Foto’s verwijderen · ':'Beeldbank doorzoeken · ')+(data.image==='*'?'passende foto’s':data.image))
      }
      if(event==='editResults') record.textResults=data
      if(event==='illustration') illustrations.push(data)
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
        const saved={key:data,changes,imagePlan,illustrations,record:structuredClone(record)}
        resume.onclick=()=>submit(adjustment,saved)
        resume.hidden=false
        failure='Controle gestopt · '+changes.length+' van '+count+' alinea’s gecontroleerd. De vorige versie blijft staan.'
      }
      if(event==='retry') message('Ontbrekende alinea’s opnieuw controleren…')
      if(event==='revision') {
        if(!data.replacement) record.issues.push('Alinea '+data.paragraph+' · '+data.reason)
        record.review.push(data)
        const row=node('div','')
        row.dataset.edit='true'
        row.append(node('strong','Alinea '+data.paragraph),node('span',data.reason))
        changes.push(row)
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
    if (imagePlan && done && (!failure || failure.startsWith('Geen onderbouwde') || failure.startsWith('Na de broncontrole'))) {
      return applyIllustrated(edition,references,changes,imagePlan,illustrations)
    }
    if(failure) return message(failure)
    if(!done || !edition?.paragraphs?.length) throw Error()
    if(list) {
      const additions=edition.paragraphs.filter(p=>!current.edition.paragraphs.some(old=>old.text===p.text))
      if(!additions.some(p=>/^\s*(?:•|[-*] |\d+[.)] )/m.test(p.text)))
        return message('Geen herkenbare lijst ontvangen. De vorige versie is bewaard. Probeer een kortere lijst of een andere vraag.')
    }
    const requested=current.requested
    await apply({edition,references,images:photoPlan(edition,photos,requested,current.images.filter(item=>item.figure && item.index<edition.paragraphs.length)),requested,changes,stage:'Aangepast · AI-controle afgerond'})
  }

  async function applyIllustrated(edition,references,changes,plan,illustrations) {
    const target=edition || current.edition
    const rows=target.paragraphs
    const keep=current.images.map(item=>({...item,index:Math.min(item.index,rows.length-1)}))
    let removed=0
    const images=plan.remove ? keep.filter(item=>{
      const caption=(item.figure||photos.get(item.source))?.textContent || ''
      if(removed>=plan.amount || (plan.image!=='*' && !caption.toLowerCase().includes(plan.image.toLowerCase()))) return true
      removed++
      return false
    }) : plan.image==='*'?photoPlan(target,photos,keep.length+plan.amount,keep):keep.slice()
    for (const {url,reference} of illustrations) {
      if(images.length-keep.length>=plan.amount) break
      if(images.some(item=>item.url===url)) continue
      const available=rows.map((p,index)=>({index,text:p.heading+' '+p.text}))
        .filter(row=>!images.some(item=>item.index===row.index))
      const match=available.find(row=>row.text.toLowerCase().includes(plan.image.toLowerCase())) || available[0]
      if(!match) break
      const figure=node('figure',''), image=document.createElement('img')
      image.alt=reference.title||plan.image
      image.src=url
      try { await image.decode() } catch { continue }
      const caption=node('figcaption','')
      caption.append(sourceLink(reference,'Beeldbank '+reference.record+' · '+image.alt))
      figure.append(image,caption)
      images.push({index:match.index,url,figure})
    }
    const added=images.length-keep.length
    if(edition || added) {
      await apply({edition:target,references,images,requested:images.length,
        changes:edition?changes:current.changes,stage:edition?'Aangepast · AI-controle afgerond':current.stage})
    }
    if(!edition && !added) message('Geen passende wijziging beschikbaar.')

  }

  el('editSubmit').onclick=event=>submit(typeof event==='string'?event:input.value.trim())
  restore.onclick=undo.onclick=()=>{
    if(!busy && history.length) {
      el('resumeAudit').hidden=true
      rememberUndo()
      display(history.pop())
      undo.hidden=restore.hidden=!history.length
      bar.dataset.state='done'
      message('Vorige versie hersteld.')
      scroll(el('article'))
    }
  }
  function start(edition) {
    current={edition,references:sources.slice(),images:[],changes:[...el('changes').childNodes],stage:el('stage').textContent}
    panel.hidden=chat.hidden=false
    refreshPhotos()
  }
  async function discuss(message) {
    if(!current || busy || !message) return
    lock(true)
    const row=node('div','')
    row.append(node('strong',message))
    messages.append(row)
    chatInput.value=''
    chatStatus.textContent='Bronnen zoeken…'
    let replies, key, refs=current.references, expired=false
    try {
      await stream(text,{receive({event,data}){
        if(event==='additional') chatStatus.textContent=data>0?data+' extra bronnen lezen…':'Artikel en bronnen vergelijken…'
        if(event==='audit') chatStatus.textContent='Citaten controleren…'
        if(event==='references') refs=data
        if(event==='conversation') key=data
        if(event==='reply') replies=data
        if(event==='cost') charge(data)
        if(event==='expired') expired=true
      },finishStream(){}},false,current.chatKey||current.edition.key,undefined,message)
      if(expired) return row.append(node('p','Deze versie is verlopen. Zoek het artikel opnieuw.'))
      if(!key || !replies) throw Error()
      current.chatKey=key
      if(!replies.length) row.append(node('p','Ik kan dit met de gevonden bronnen niet onderbouwen.'))
      for(const {text:answer,proof} of replies) {
        const source=refs[proof.source-1]
        const citation=details('Bekijk het citaat · '+source.collection+' '+source.record)
        citation.append(node('blockquote',proof.quote),sourceLink(source,source.title||'Open bron'))
        row.append(node('p',answer),citation)
      }
    } catch {
      row.append(node('p','De controle is onderbroken. Probeer je vraag opnieuw.'))
      chatInput.value=message
    } finally {
      chatStatus.textContent=''
      lock(false)
      row.scrollIntoView({block:'nearest'})
    }
  }
  el('chatSubmit').onclick=event=>discuss(typeof event==='string'?event:chatInput.value.trim())
  return {start,refreshPhotos,submit,discuss}
}
