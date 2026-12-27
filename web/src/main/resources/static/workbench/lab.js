const modes=['graph','vector','combined']
const mode=params.get('mode')
const index=modes.indexOf(mode)+2
const version=byId('version'), seeds=byId('seeds'), cases=byId('cases')
const question=byId('question'), expected=byId('expected'), base='management/lab/'
const names={graph:'Graph',vector:'Vector',combined:'Combinatie',exact:'Exact',fuzzy:'Fuzzy'}
let questions=[]
byId('number').textContent='0'+(index+1)+' / ZOEKKWALITEIT'
byId('heading').textContent=document.title=focus[index][0]
byId('graph').hidden=mode==='vector'
byId('vector').hidden=mode==='graph'
byId('restore').hidden=byId('rebuild').hidden=mode==='combined'
async function coverage() {
  const x=await api(base+'stats?version='+version.value)
  const data={'Documenten':x.documents}
  if(mode!=='vector') Object.assign(data,{'In graph':x.covered,'Knopen':x.nodes,'Doorzoekbare claims':x.connections})
  if(mode!=='graph') Object.assign(data,{'Geïndexeerd':x.vector.indexed,'Fragmenten':x.vector.passages})
  metricsBar(data)
}
function resetResults() {
  byId('results').replaceChildren()
  byId('comparison').replaceChildren()
}
version.onchange=()=>{resetResults();busy(coverage)}
function chooseMethod() {
  resetResults()
  const cached=seeds.value==='0' && mode!=='graph'
  if (cached && cases.selectedIndex===0 && questions.length) {
    cases.selectedIndex=1
    cases.onchange()
  }
}
seeds.onchange=chooseMethod
byId('restore').onclick=()=>{
  if (!confirm('BGE-M3-vectoren van ongewijzigde documenten vervangen vanuit de lokale cache van proef 43?')) return
  busy(async()=>{
    const {restored}=await api(base+'restore',localPost)
    resetResults()
    await coverage()
    return restored+' documenten hersteld.'
  })
}
byId('rebuild').onclick=()=>{
  if (!confirm('De actieve graph vervangen met de standaardopbouw? Bestaande koppelingen blijven behouden.')) return
  busy(async()=>{
    const response=await hkhFetch('/api/trial/graph/rebuild',localPost)
    if (!response.ok) throw Error('Opbouw mislukt')
    version.value='active'
    resetResults()
    await coverage()
    return 'Graph opnieuw opgebouwd.'
  })
}
function showRanking({method,hits,durationMs},ids,target) {
  const ranks=hits.flatMap((h,i)=>ids.includes(h.documentId)?[i+1]:[])
  const label=ids.length ? ranks.length+'/'+ids.length+' gevonden · eerste op '+(ranks[0]||'—') : hits.length+' treffers'
  const box=make('details')
  box.open=method===mode && target.open
  box.append(make('summary',names[method]+' · '+label+' · '+durationMs+' ms'))
  const list=make('ol')
  for (const h of hits) {
    const row=make('li')
    if(ids.includes(h.documentId)) row.className='found'
    row.append(link('Document '+h.documentId,'collecties.html?doc='+h.documentId),' · '+h.score.toFixed(4)+' · '+h.reason)
    if(h.passage) row.append(make('p',h.passage))
    if(h.candidateDocumentIds?.length) {
      const compare=make('details')
      compare.append(make('summary','Ter vergelijking · zelfde naam, type en plaats · identiteit onzeker'))
      for(const id of h.candidateDocumentIds) compare.append(link('Document '+id,'collecties.html?doc='+id),' ')
      row.append(compare)
    }
    if(h.relatedDocumentIds?.length) {
      const related=make('details')
      related.append(make('summary','Andere bronnen bij deze knoop · '+h.relatedDocumentIds.length),
        make('p','Deze bronnen gaan over dezelfde identiteit. Controleer per bron wat er wordt bevestigd.'))
      for(const id of h.relatedDocumentIds) related.append(link('Document '+id,'collecties.html?doc='+id),' ')
      row.append(related)
    }
    for(const c of h.contributions||[]) row.append(make('div',names[c.method]+' · rang '+c.rank+' · +'+c.points.toFixed(4)))
    list.append(row)
  }
  box.append(list)
  target.append(box)
  return ranks.length
}
async function test(set) {
  resetResults()
  let found=0,total=0
  const started=performance.now()
  for (const [i,{question,ids}] of set.entries()) {
    byId('status').textContent='Vraag '+(i+1)+' van '+set.length
    const routes=await api(base+'test?'+new URLSearchParams({mode,version:version.value,seeds:seeds.value}),
      {...localPost,body:question})
    const target=make('details')
    target.open=set.length===1
    target.append(make('summary',question),make('p','Verwacht · '+(ids.join(', ')||'onbekend')))
    for (const route of routes) {
      const count=showRanking(route,ids,target)
      if(route.method===mode) { found+=count; total+=ids.length }
    }
    byId('results').append(target)
  }
  const key='hkh-test-'+mode
  const sample=JSON.stringify(set)
  const old=JSON.parse(localStorage.getItem(key)||'null')
  const report=[mode==='vector'?'':version.selectedOptions[0].text,mode==='graph'?'':seeds.selectedOptions[0].text,
    total?found+'/'+total+' in top 10':'Geen referenties',Math.round(performance.now()-started)+' ms totaal'].filter(Boolean).join(' · ')
  const panel=make('article')
  panel.append(make('b',report))
  if (old?.sample===sample) panel.append(make('div','Vorige meting · '+old.report))
  byId('comparison').append(panel)
  localStorage.setItem(key,JSON.stringify({sample,report}))
}
cases.onchange=()=>{
  const entry=questions[cases.selectedIndex-1]
  if (!entry && seeds.value==='0') seeds.value='1'
  question.value=entry?.question||''
  expected.value=entry?.ids.join(', ')||''
}
question.oninput=()=>{if(seeds.value==='0') seeds.value='1';cases.selectedIndex=0;expected.value=''}
byId('test').onsubmit=e=>{
  e.preventDefault()
  const ids=[...new Set(expected.value.split(/[, ]+/).map(Number).filter(Boolean))]
  busy(()=>test([{question:question.value.trim(),ids}]))
}
byId('batch').onclick=()=>{
  const start=Math.max(0,Math.min(questions.length-5,cases.selectedIndex-1))
  if (questions.length) busy(()=>test(questions.slice(start,start+5)))
}
async function loadQuestions() {
  const cached=byId('set').value==='43'
  questions=await api(base+'cases?cached='+cached)
  seeds.options[0].disabled=!cached
  seeds.value=mode!=='graph' && cached && questions.length?'0':'1'
  cases.replaceChildren(new Option('Eigen vraag',''))
  question.value=expected.value=''
  questions.forEach((q,i)=>cases.add(new Option((i+1)+' · '+q.question,i)))
  byId('batch').hidden=!questions.length
  chooseMethod()
}
byId('set').onchange=()=>busy(loadQuestions)
busy(async()=>{
  await loadQuestions()
  await coverage()
})
