const form = document.querySelector('form')
const question = form.querySelector('input')
const statusText = document.querySelector('[role=status]')
const el = id => document.getElementById(id)
const node = (tag,text) => Object.assign(document.createElement(tag),{textContent:text})
const delay = ms => new Promise(resolve=>setTimeout(resolve,ms))

let literal=false
function ask(text,exact=false) {
  literal=exact
  question.value=text
  form.requestSubmit()
}
for (const button of el('examples').children) button.onclick=()=>ask(button.textContent)

function details(label) {
  const box=document.createElement('details')
  box.append(node('summary',label))
  return box
}

function showReviews(rows, editing=false) {
  const panel=el('reviewSummary')
  if(rows) {
    panel.open=false
    el('changes').replaceChildren(...rows)
  }
  const count=el('changes').childElementCount
  panel.hidden=!count
  const corrected=el('changes').querySelectorAll('[data-corrected]').length
  const checked=count+(count===1?' alinea':' alinea’s')+' gecontroleerd'
  el('reviewCount').textContent=editing?checked+' bij deze wijziging':
    checked+' · '+(corrected?corrected+' aangepast':'geen aanpassingen')
}

// Toon één feit per seconde. Alleen de lezer pauzeert, het onderzoek loopt door.
function progress(facts,openCitation) {
  const started=performance.now()
  const pause=el('pause'), meter=el('meter'), dialog=el('proof')
  let next=0, paused=false, phase=-1
  dialog.close()
  el('progress').hidden=false
  el('live').hidden=true
  pause.textContent='Pauzeren'
  pause.onclick=()=>{
    paused=!paused
    pause.textContent=paused?'Doorgaan':'Pauzeren'
  }
  function show() {
    if (paused || dialog.open || !facts.length) return
    const index=next++ % facts.length
    const fact=facts[index]
    el('position').textContent='Uit het archief · bron '+fact.proof.source
    el('currentFact').textContent=fact.text
    el('currentFact').onclick=()=>openCitation(index+1)
  }
  function advance(step,label,checked=0,total=0) {
    if (step<phase) return
    phase=step
    Array.from(el('phases').children).forEach((item,i)=>{
      item.classList.toggle('done',i<step)
      if(i===step) item.setAttribute('aria-current','step')
      else item.removeAttribute('aria-current')
    })
    el('phase').textContent=label
    if(total) {meter.max=total;meter.value=checked}
    else meter.removeAttribute('value')
  }
  function time(){
    const seconds=Math.floor((performance.now()-started)/1000)
    el('elapsed').textContent=Math.floor(seconds/60)+':'+String(seconds%60).padStart(2,'0')
  }
  advance(0,'Zoeken in het archief…')
  time()
  const clock=setInterval(time,1000)
  let ticker, rotation, closed=false
  const pictures=[]
  function rotate(){
    if (paused || dialog.open || pictures.length<2 || el('gallery').contains(document.activeElement)) return
    pictures.push(pictures.shift())
    el('gallery').replaceChildren(pictures[0])
  }
  function hidePreview(){
    closed=true
    clearInterval(ticker)
    clearInterval(rotation)
    pictures.length=0
    el('live').hidden=el('gallery').hidden=true
    el('gallery').replaceChildren()
  }
  return {
    advance,
    hidePreview,
    picture(figure){
      if (closed) return
      pictures.push(figure)
      if (pictures.length===1) {
        el('gallery').replaceChildren(figure)
        el('gallery').hidden=false
        rotation=setInterval(rotate,5000)
      }
    },
    start(){
      if (closed) return
      el('live').hidden=false
      show()
      ticker=setInterval(show,1000)
    },
    stop(){
      clearInterval(clock)
      hidePreview()
      el('progress').hidden=true
    }
  }
}

// Vaste rekenkoers om zoekacties uit deze proef onderling te vergelijken.
function showCost({usd,complete}) {
  const dollarsPerEuro=1.0695
  const euro=usd/dollarsPerEuro
  const amount=euro.toLocaleString('nl-NL',{style:'currency',currency:'EUR',minimumFractionDigits:4,maximumFractionDigits:6})
  const box=el('cost')
  box.hidden=false
  if(!complete) {
    box.textContent='Onvolledige kostenopgave · '+amount+' gemeld. Geen betrouwbare raming per € 100.'
    return
  }
  if(!usd) {
    box.textContent='Geen API-kosten voor deze zoekopdracht.'
    return
  }
  const estimate=Math.floor(100/euro).toLocaleString('nl-NL')
  box.replaceChildren(node('strong',amount+' per zoekopdracht'),
    node('span','≈ '+estimate+' vergelijkbare vragen per € 100'),
    node('div','OpenRouter · inclusief vraagvector indien gebruikt · vaste ECB-koers van 24 december 2026 · € 1 = US$ 1,0695 · exclusief toeslagen'))
}

let activeStudy=0
function study(text) {
  const studyId=++activeStudy
  const facts=[], paragraphs=[], sources=[], photos=new Map()
  let reader=progress(facts,openCitation)
  let brief=false, continuation='', total=0, priced=true, expanding=false
  const more=el('more')
  more.hidden=true
  more.onclick=null
  const phases=el('phases')
  function setPhases(short) {
    phases.classList.toggle('brief',short)
    phases.children[1].textContent=short?'Bronnen controleren':'Artikel schrijven'
  }
  setPhases(false)
  let residents=false, scoped=false, conclusion=''
  const confirmations=new Set(), disagreements=new Set(), partials=new Set()
  let confirmed=0, disputed=0, partial=0, corrected=0, reviewed=0
  let quick='', audit=Promise.resolve(), complete=false
  for (const id of ['correction','gallery','notice','checks','draft','changes','sources','questions','hits']) el(id).replaceChildren()
  showReviews([])
  el('badge').className=el('stage').className=''
  el('next').hidden=true
  el('work').hidden=false
  el('article').hidden=el('noArticle').hidden=true
  el('article').className='concept'
  el('draftLabel').textContent='Concept · nog niet gecontroleerd'
  el('cost').hidden=true
  el('sourceList').open=false
  el('sourceList').parentElement.hidden=true

  el('title').textContent=text
  el('shortAnswer').hidden=true
  el('articleKind').textContent='Artikel'
  el('answer').textContent=''
  el('badge').textContent='Ongeverifieerd'
  el('stage').textContent='Vraag analyseren en bronnen zoeken…'

  function cite(label,proof) {
    const box=details(label)
    box.append(node('blockquote',proof.quote),sourceLink(sources[proof.source-1],'Bron '+proof.source+' · '+proof.field))
    return box
  }

  function topic(data) {
    residents=data.residents
    if (!data.alternatives.length) return
    const box=el('correction')
    if (data.alternatives.length>1) {
      el('shortAnswer').hidden=false
      el('answer').textContent='Welke straat bedoel je?'
      el('badge').textContent='Meerdere mogelijkheden'
      el('stage').textContent='Kies een straat'
      for (const name of data.alternatives) {
        const button=node('button',name)
        button.onclick=()=>ask(text.replace(data.name,name),true)
        box.append(button)
      }
    } else {
      el('title').textContent=data.question
      box.append(node('strong','Gezocht op ‘'+data.question+'’ '))
    }
    const undo=node('button','Toch letterlijk zoeken')
    undo.onclick=()=>ask(text,true)
    undo.disabled=question.disabled
    box.append(undo)
  }

  function sourceLink(source,label) {
    if (!source) return node('small',label)
    const link=node('a',label)
    link.href='https://hkh.vdzonsoftware.nl/archief/#/objecten/'+encodeURIComponent(source.collection)+'/'+encodeURIComponent(source.record)
    link.target='_blank'
    link.rel='noopener noreferrer'
    return link
  }

  function photo({source,url}) {
    const ref=sources[source-1]
    if (!ref || photos.has(source)) return
    const figure=document.createElement('figure')
    const image=document.createElement('img')
    image.alt=ref.title||'Beeldbank HKH'
    const caption=node('figcaption','')
    caption.append(sourceLink(ref,'Bron '+source+' · '+(ref.title||'Beeldbank '+ref.record)))
    figure.append(image,caption)
    image.onload=()=>{
      if(studyId!==activeStudy) return
      photos.set(source,figure)
      if (!paragraphs.length) reader.picture(figure)
      else if(edition) edit.refreshPhotos()
    }
    image.src=url
  }

  function register(list,refresh=false) {
    sources.length=0
    el('sources').replaceChildren()
    el('sourceList').parentElement.hidden=!list.length
    el('sourceCount').textContent='Geselecteerde bronnen ('+list.length+')'

    for (const source of list) {
      sources.push(source)
      const row=node('li','')
      row.append(sourceLink(source,source.collection+' / '+source.record+' · '+(source.title||'Zonder titel')))
      row.id='source-'+source.number
      el('sources').append(row)
    }
    if(refresh) return
    el('stage').textContent=list.length?list.length+' bronnen lezen…':'Geen artikel mogelijk'
    if (!list.length) {
      el('notice').textContent='Geen passende bron in het onderzochte deel van het archief.'
      el('badge').textContent='Geen bronnen gevonden'
      el('answer').textContent='Geen passende bron in het onderzochte deel van het archief.'
    }
  }

  function badge(running) {
    const parts=[]
    if (confirmed) {
      const label=disputed?'Bevestigd door ':'Geverifieerd op '
      parts.push(label+confirmed+(confirmed===1?' bron':' bronnen'))
    } else parts.push('Ongeverifieerd')
    if (disputed) parts.unshift('Tegenspraak · '+disputed+' afwijkend')
    if (partial) parts.push(partial+' gedeeltelijk')
    if (running) parts.push('controle loopt…')
    el('badge').className=confirmed && !disputed?'ok':''
    el('badge').textContent=parts.join(' · ')
  }

  function check(item) {
    const {answer,proof,verdict}=item
    if (verdict==='bevestigd') {
      confirmations.add(proof.source)
      if (!quick) {
        quick=answer
        el('answer').textContent=answer
      }
    } else if (verdict==='afwijkend') disagreements.add(proof.source)
    else partials.add(proof.source)
    for (const id of disagreements) {confirmations.delete(id);partials.delete(id)}
    for (const id of confirmations) partials.delete(id)
    confirmed=confirmations.size
    disputed=disagreements.size
    partial=partials.size
    const box=cite('Bron '+proof.source+' · '+verdict+' — '+answer,proof)
    box.open=verdict==='afwijkend'
    el('checks').append(box)
    badge(true)
  }

  function showDates(entries) {
    const dates=[...new Set(entries.map(entry=>entry.date))].sort()
    if (dates.length<2) return
    const count=new Set(entries.map(entry=>entry.proof.source)).size
    const list=new Intl.ListFormat('nl-NL').format(dates)
    const evidence=count===1?'1 bron':count+' bronnen'
    el('answer').textContent='De bouw wordt verschillend gedateerd. De vermeldingen noemen '+list+
      '. Uit deze vermeldingen alleen blijkt geen exacte opleverdatum.'
    el('badge').className=''
    el('badge').textContent='Verschillende dateringen · '+evidence
    const group=details('Vergelijk '+entries.length+' vermeldingen uit '+evidence)
    for (const {date,proof} of entries) {
      group.append(cite('Bron '+proof.source+' · '+date,proof))
    }
    el('checks').prepend(group)
  }

  function openCitation(number,entries=facts) {
    const fact=entries[number-1]
    const box=cite(fact.text,fact.proof)
    for(const [field,quote] of Object.entries(fact.proof.context||{})) {
      box.append(node('small','Uit dezelfde bron · '+field),node('blockquote',quote))
    }
    box.open=true
    el('citation').replaceChildren(box)
    el('proof').showModal()
  }

  function addFact(fact) {
    facts.push(fact)
    if (paragraphs.length) return
    if (facts.length===1) reader.start()
    reader.advance(0,'Bronnen lezen · '+facts.length+' '+(facts.length===1?'feit':'feiten')+' gevonden')
    el('stage').textContent='Feiten verzamelen…'
  }

  function fill(row,part,entries=facts) {
    row.replaceChildren(part.text+' ')
    for(const n of part.facts) {
      const link=node('button','['+n+']')
      link.setAttribute('aria-label','Open citaat bij feit '+n)
      link.title=entries[n-1].text
      link.onclick=()=>openCitation(n,entries)
      row.append(link,' ')
    }
  }

  function addParagraph(part) {
    if (!paragraphs.length) {
      reader.hidePreview()
      el('article').hidden=false
    }
    el('stage').textContent='Concept schrijven…'
    const row=document.createElement('p')
    fill(row,part)
    const heading=node('h3',part.heading||'')
    heading.hidden=!part.heading
    el('draft').append(heading,row)
    paragraphs.push({row,part,heading})
  }

  async function revise(change) {
    const {row,part,heading}=paragraphs[change.paragraph-1]
    el('stage').textContent='Broncontrole · '+(++reviewed)+' van '+paragraphs.length
    reader.advance(2,el('stage').textContent,reviewed,paragraphs.length)
    const changed=change.replacement!==part.text || String(change.facts)!==String(part.facts)
    const box=node('div','')
    box.append(node('strong','Alinea '+change.paragraph),node('span',change.reason))
    if (changed) {
      corrected++
      box.dataset.corrected=''
      const diff=details(change.replacement?'Bekijk de aanpassing':'Bekijk de geschrapte tekst')
      diff.append(node('del',part.text))
      if(change.replacement) diff.append(node('ins',change.replacement))
      box.append(diff)
      row.scrollIntoView({block:'center',behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'})
      row.className='before'
    }
    el('changes').append(box)
    showReviews()
    if (!changed) return
    await delay(1100)
    fill(row,{text:change.replacement,facts:change.facts})
    row.className='after'
    row.hidden=!change.replacement
    heading.hidden=row.hidden || !part.heading
    if(!row.hidden) {
      row.scrollIntoView({block:'center',behavior:'instant'})
      await delay(850)
    }
    part.facts=change.facts
    setTimeout(()=>row.className='',1800)
  }

  // De korte controle en het schrijven lopen parallel. Pas na beide telt de eindredactie.
  function reconcile() {
    if (!conclusion || scoped || residents || conclusion===quick) return
    if (quick && confirmed) {
      const earlier=details('Eerste lezing · '+confirmed+(confirmed===1?' bron':' bronnen'))
      earlier.append(node('p',quick))
      el('checks').prepend(earlier)
    }
    el('answer').textContent=conclusion
    el('badge').className=''
    el('badge').textContent=disputed?'Afwijkende bronnen · zie artikel':'Volgens het nagekeken artikel · zie bronnen'
  }

  function finish(questions) {
    const remains=paragraphs.some(p=>!p.row.hidden)
    el('article').className=''
    el('stage').className=remains?'ok':''
    el('stage').textContent=remains?'AI-controle afgerond · '+corrected+' aangepast':'Onvoldoende bewijs na controle'
    for(const entry of questions) {
      const button=node('button',entry)
      button.onclick=()=>{ask(entry);form.scrollIntoView()}
      el('questions').append(button)
    }
    el('next').hidden=!questions.length
    if (remains) {
      // De voortgang neemt ruimte in boven het artikel. Verwijder die vóór de eindpositie wordt bepaald.
      reader.stop()
      requestAnimationFrame(()=>{
        if (studyId===activeStudy) scrollToArticle()
      })
    }
  }

  function charge(data) {
    total+=data.usd
    priced=priced && data.complete
    showCost({usd:total,complete:priced})
  }
  let edition
  const resume=el('resumeAudit')
  resume.hidden=true
  function offerResume(key) {
    resume.hidden=false
    resume.onclick=async()=>{
      if(question.disabled) return
      const submit=form.querySelector('button')
      question.disabled=submit.disabled=resume.hidden=true
      complete=false
      try {
        await stream(text,{receive,finishStream},false,key)
      } catch {
        el('stage').textContent='Controle onderbroken. Probeer het opnieuw.'
        resume.hidden=false
      } finally {
        question.disabled=submit.disabled=false
      }
    }
  }
  const edit=articleEditor({text,photos,fill,facts,charge,sources,register,sourceLink})
  function receive({event,data}) {
    switch(event) {
      case 'topic': topic(data);break
      case 'plan':
        brief=data.concrete
        setPhases(brief)
        el('articleKind').textContent='Uitgebreid artikel'
        if (expanding) {
          reader.advance(0,'Eerdere bronnen en vondsten gebruiken…')
          break
        }
        el('stage').textContent=data.concrete?'Antwoord en bronnen zoeken…':'Bronnen voor het artikel zoeken…'
        reader.advance(0,data.concrete?'Concrete vraag · graph en bronnen doorzoeken':'Open vraag · bronnen verzamelen')
        break
      case 'photo': photo(data);break
      case 'partial': el('notice').textContent='Een deel van de bronnen kon niet volledig worden gelezen.';break
      case 'scope':
        scoped=true
        el('shortAnswer').hidden=false
        el('answer').textContent=data
        el('badge').textContent='Historische bronnen'
        break
      case 'quick':
        el('shortAnswer').hidden=false
        quick=data
        el('answer').textContent=quick||'Geen direct antwoord uit de graph. We lezen de bronnen.'
        badge(true)
        break
      case 'sources':
        register(data)
        reader.advance(brief?1:0,data.length+(brief?' bronnen controleren…':' bronnen geselecteerd'))
        break
      case 'dates': showDates(data);break
      case 'summary':
        el('answer').textContent=data
        break
      case 'more':
        continuation=data
        break
      case 'expired':
        el('notice').textContent='De bronselectie is verlopen of gewijzigd. Stel de vraag opnieuw om de nieuwste bronnen te gebruiken.'
        break
      case 'check': check(data);break
      case 'verified':
        badge(false)
        if (!quick) el('answer').textContent='Geen eenduidig antwoord in de onderzochte bronnen.'
        else if (!confirmed || disputed) {
          el('answer').textContent=disputed?'De bronnen spreken elkaar tegen. Bekijk de verschillende lezingen hieronder.':'Het voorlopige antwoord kon niet worden bevestigd.'
        }
        break
      case 'fact': addFact(data);break
      case 'writing': reader.advance(1,'Artikel opbouwen uit '+data+' vondsten…');break
      case 'paragraph': addParagraph(data);reader.advance(1,'Artikel schrijven · alinea '+paragraphs.length);break
      case 'audit': el('draftLabel').textContent='Concept · broncontrole loopt';reader.advance(2,'Tekst en citaten controleren…');el('stage').textContent='Broncontrole · '+data+' alinea’s';break
      case 'retry': audit=audit.then(()=>{el('stage').textContent='Ontbrekende alinea’s opnieuw controleren…'});break
      case 'resume': audit=audit.then(()=>offerResume(data));break
      case 'revision': audit=audit.then(()=>revise(data));break
      case 'conclusion': conclusion=data;break
      case 'reviewed': audit=audit.then(()=>finish(data));break
      case 'excerpts': el('stage').textContent='Historische citaten · controleer de bron';break
      case 'empty':
        el('stage').textContent='Onvoldoende onderbouwing voor een artikel'
        if(residents) el('draft').append(node('p','In deze selectie vonden we geen bewoners die we met een citaat aan dit adres of deze straat kunnen koppelen. Een foto van de straat bewijst op zichzelf niet wie er woonde.'))
        break
      case 'failed':
        if (data==='verification') {
          badge(false)
          el('badge').textContent+=' · controle onderbroken'
          if (!quick) el('answer').textContent='Geen kort antwoord beschikbaar.'
        } else audit=audit.then(()=>{
          el('draftLabel').textContent='Concept · controle onvolledig'
          el('stage').textContent='Controle gestopt · '+reviewed+' van '+paragraphs.length+' alinea’s gecontroleerd'
        })
        break
      case 'edition': edition=data;break
      case 'cost': charge(data);break
      case 'done': complete=true;audit=audit.then(reconcile);break
    }
  }
  async function finishStream(){
    await audit
    if (!complete) throw Error()
    if (edition) edit.start(edition)
    if (brief) {
      if (continuation) {
        more.textContent=moreLabel(text)+' →'
        more.hidden=false
        more.onclick=expand
      }
      return
    }
    if (!paragraphs.length) {
      el('noArticle').textContent=el('draft').textContent || el('notice').textContent || el('stage').textContent
      el('noArticle').hidden=false
    }
  }
  async function expand() {
    if (question.disabled || !continuation) return
    const submit=form.querySelector('button')
    more.hidden=true
    question.disabled=submit.disabled=true
    expanding=true
    brief=false
    complete=false
    reader=progress(facts,openCitation)
    setPhases(false)
    reader.advance(0,'Eerdere bronnen en vondsten gebruiken…')
    const label=moreLabel(text)
    el('title').textContent=label.startsWith('Meer over ')?label.slice('Meer over '.length):text
    el('title').textContent=el('title').textContent.replace(/^./, c=>c.toUpperCase())
    try {
      await stream(text,{receive,finishStream},false,continuation)
    } catch (error) {
      statusText.textContent='Het uitgebreide artikel kon niet worden afgerond.'
      el('draftLabel').textContent='Concept · controle onderbroken'
      if (!paragraphs.length && !facts.length) more.hidden=false
    } finally {
      reader.stop()
      question.disabled=submit.disabled=false
    }
  }
  return {receive,stop:()=>reader.stop(),finishStream}
}

function moreLabel(text) {
  const match=text.trim().match(/^(?:wanneer|in welk jaar|op welke datum) (?:is|werd) (.+?) (gebouwd|opgericht|geopend)\s*\??$/i)
  if (!match) return 'Lees het uitgebreide artikel'
  const action={gebouwd:'de bouw',opgericht:'de oprichting',geopend:'de opening'}
  return 'Meer over '+action[match[2].toLowerCase()]+' van '+match[1]
}

form.onsubmit=async event=>{
  event.preventDefault()
  const text=question.value.trim()
  const button=form.querySelector('button')
  if (button.disabled || !text) return
  const view=study(text)
  button.disabled=question.disabled=true
  el('examples').hidden=true
  statusText.textContent=''
  try {
    const exact=literal
    literal=false
    await stream(text,view,exact)
    statusText.textContent=''
  } catch(error) {
    statusText.textContent=error.message==='429'?'De zoekserver is bezet. Probeer het straks opnieuw.':
      'Zoekactie onderbroken. Eventuele tekst is nog niet volledig gecontroleerd.'
    el('badge').textContent='Controle onvolledig'
    el('stage').textContent='Onderbroken'
    el('draftLabel').textContent='Concept · controle onderbroken'
    if (!el('sources').children.length) el('answer').textContent='Geen antwoord beschikbaar.'
  } finally {
    view.stop()
    button.disabled=question.disabled=false
    for(const action of el('correction').children) action.disabled=false
  }
}

restoreSession()
