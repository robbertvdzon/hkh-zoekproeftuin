// De gecontroleerde versie vervangt de tekst op dezelfde plek. Herstel blijft lokaal.
function articleEditor({text, photos, fill, facts, charge}) {
  const panel=el('editor'), input=el('instruction'), status=el('editStatus')
  const history=[], undo=el('undoEdit'), restore=el('restoreEdit'), draft=el('draft')
  const bar=el('editProgress'), meter=el('editMeter'), clock=el('editClock')
  const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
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

  function display(version) {
    current=version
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
      message('Artikel bijwerken · wijziging '+(index+1)+' van '+changes.length,index+1,changes.length)
      if(before) {
        scroll(before,'center')
        before.classList.add('before')
        await delay(reduced?100:950)
      }
      if(after) {
        draft.insertBefore(after,anchor||null)
        after.classList.add('after')
        if(!before) scroll(after,'center')
        setTimeout(()=>after.classList.remove('after'),3000)
      }
      before?.remove()
      await delay(reduced?100:950)
    }
    history.push(current)
    current=version
    facts.splice(0,facts.length,...version.edition.facts)
    el('changes').replaceChildren(...version.changes)
    el('stage').textContent=version.stage
    input.value=''
    message('Artikel aangepast · '+changes.length+(changes.length===1?' wijziging':' wijzigingen'))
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
    return apply({...current,images})
  }

  async function submit(adjustment) {
    if(!current || busy) return
    if(!adjustment) return input.focus()
    const picture=/\b(foto|afbeelding|illustratie|beeldmateriaal)/i.test(adjustment) &&
        !/\b(beschrijf|vertel|uitleg|uitbreiden|schrijf|paragraaf)\b/i.test(adjustment)
    lock(true)
    bar.hidden=meter.hidden=false
    const start=performance.now()
    const tick=()=>{clock.textContent=Math.floor((performance.now()-start)/1000)+' s'}
    tick()
    const timer=setInterval(tick,1000)
    message(picture?'Foto’s uit de beeldbank selecteren…':'Artikel en bronnen opnieuw lezen…')
    scroll(el('article'))
    try {
      if(picture) {
        await delay(reduced?100:750)
        await illustrate(adjustment)
      } else await editText(adjustment)
    } catch {
      display(current)
      message('Wijzigen is niet gelukt. Je artikel is bewaard. Probeer het opnieuw.')
    } finally {
      clearInterval(timer)
      meter.hidden=true
      clock.textContent=''
      lock(false)
    }
  }

  async function editText(adjustment) {
    let edition, done=false, failure='', changes=[], count=0
    await stream(text,{receive({event,data}) {
      if(event==='audit') {
        count=data
        message('Broncontrole · 0 van '+count+' alinea’s',0,count)
      }
      if(event==='revision') {
        changes.push(node('p','Alinea '+data.paragraph+' · '+data.reason))
        message('Broncontrole · '+changes.length+' van '+count+' alinea’s',changes.length,count)
      }
      if(event==='edition') edition=data
      if(event==='cost') charge(data)
      if(event==='expired') failure='De versie is verlopen of de bronnen zijn veranderd. Het artikel blijft staan.'
      if(event==='unchanged') failure='Geen onderbouwde aanpassing gevonden. Het artikel blijft ongewijzigd.'
      if(event==='failed') failure='De aanpassing kon niet volledig worden gecontroleerd. De vorige versie blijft staan.'
      if(event==='done') done=true
    },finishStream(){}},false,current.edition.key,adjustment)
    if(failure) return message(failure)
    if(!done || !edition?.paragraphs?.length) throw Error()
    await apply({edition,images:current.images.slice(0,edition.paragraphs.length),changes,stage:'Aangepast · AI-controle afgerond'})
  }

  el('editSubmit').onclick=()=>submit(input.value.trim())
  el('extraPhoto').onclick=()=>submit('Meer foto’s')
  restore.onclick=undo.onclick=()=>{
    if(!busy && history.length) {
      display(history.pop())
      undo.hidden=restore.hidden=!history.length
      message('Vorige versie hersteld.')
      scroll(el('article'))
    }
  }
  return edition=>{
    current={edition,images:[],changes:[...el('changes').childNodes],stage:el('stage').textContent}
    panel.hidden=false
  }
}
