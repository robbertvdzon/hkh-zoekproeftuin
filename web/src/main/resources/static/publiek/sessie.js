// Bewaar per tab alleen de opdrachten die nodig zijn om een lopende vraag te herstellen.
// De server levert bij hetzelfde nummer de eerdere gebeurtenissen opnieuw.
const sessionKey='hkh-active-v1'
let steps=[], replay=[], replaying=false
function saveSteps() {
  try { sessionStorage.setItem(sessionKey,JSON.stringify({steps,time:Date.now()})) } catch {}
}
function forgetSteps() {
  try { sessionStorage.removeItem(sessionKey) } catch {}
}
function pendingSteps(){
  try {
    const saved=JSON.parse(sessionStorage.getItem(sessionKey))
    if(saved && Date.now()-saved.time<86400000) return saved.steps
  } catch {}
  return []
}
function rememberUndo() {
  if(!replaying) steps.push({undo:true})
}

async function stream(text,view,exact,continuation,adjustment,chat) {
  const prior=replay.shift()
  if(!continuation) steps=[]
  const step=prior || {text,exact,continuation,adjustment,chat,job:crypto.randomUUID()}
  if(prior && (step.continuation!==continuation || step.text!==text)) throw Error('Verlopen')
  steps.push(step)
  if(!replaying) saveSteps()
  const {job}=step
  const body=JSON.stringify({text,continuation,adjustment,chat,job})
  const url=searchUrl+'/stream'+(exact?'?literal=true':'')
  const notice=el('reconnect')
  const seen=[]
  let retries=0
  while(true) {
    let count=0, finished=false
    try {
      const response=await fetch(url,{method:'POST',headers:{'Content-Type':'application/json'},body})
      if(!response.ok) {
        if([502,503,504].includes(response.status)) throw new TypeError()
        throw Error(String(response.status))
      }
      const reader=response.body.pipeThrough(new TextDecoderStream()).getReader()
      let pending=''
      while(!finished) {
        const {done,value}=await reader.read()
        if(done && !pending.trim()) throw new TypeError('Onderbroken')
        const lines=(pending+(done?'\n':value)).split('\n')
        pending=lines.pop()
        for(const line of lines) {
          if(!line.trim()) continue
          // Een nieuwe server kan parallelle vondsten in een andere volgorde leveren.
          if(count<seen.length) {
            if(seen[count++]!==line) {
              await reader.cancel().catch(()=>{})
              notice.hidden=false
              notice.textContent='Opgeslagen versie herstellen…'
              while(!await fetch(location.href,{cache:'no-store'}).then(r=>r.ok,()=>false)) await delay(1500)
              location.reload()
              return await new Promise(()=>{})
            }
            continue
          }
          notice.hidden=true
          const item=JSON.parse(line)
          seen.push(line)
          count++
          try { view.receive(item) } catch (error) { throw Error('Verwerking mislukt',{cause:error}) }
          if(item.event==='done') finished=true
        }
      }
      break
    } catch(error) {
      if(!(error instanceof TypeError || error.name==='NetworkError') || ++retries>120) {
        notice.hidden=true
        forgetSteps()
        throw error
      }
      notice.hidden=false
      notice.textContent='Verbinding onderbroken. Ik wacht op de zoekserver en ga automatisch verder…'
      await delay(Math.min(5000,800*retries))
    }
  }
  await view.finishStream()
  if(!replaying) forgetSteps()
}

async function restoreSession() {
  replay=pendingSteps()
  if(!replay.length) return
  replaying=true
  question.value=replay[0].text
  literal=replay[0].exact
  try {
    await form.onsubmit({preventDefault(){}})
    while(replay.length) {
      const step=replay[0], left=replay.length
      if(step.undo) { replay.shift(); steps.push(step); el('undoEdit').click() }
      else if(step.chat) await el('chatSubmit').onclick(step.chat)
      else if(step.adjustment) await el('editSubmit').onclick(step.adjustment)
      else if(!el('resumeAudit').hidden) await el('resumeAudit').onclick()
      else await el('more').onclick()
      if(replay.length===left) throw Error()
    }
  } catch {
    statusText.textContent='Het herstellen van de eerdere versie is niet gelukt.'
  } finally {
    replaying=false
    replay=[]
    forgetSteps()
  }
}
