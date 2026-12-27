// Vergelijk uitsluitend de alinea en het bronmateriaal dat al bij het artikel hoort.
function photoPlan(edition, photos, requested=null, keep=[]) {
  const {paragraphs,facts}=edition
  const automatic=requested===null
  const limit=automatic?Math.min(5,Math.ceil(paragraphs.length/3)):requested
  const ignored=new Set(('deze voor naar door over werd waren wordt worden zijn heeft hebben toen tussen tijdens vanaf achter onder naast rechts links staat ligt zien hier daar oude nieuwe eerste tweede foto beeldbank afbeelding toont afgebeeld gemaakt circa jaar heemskerk').split(' '))
  function words(value) {
    return new Set((value.toLowerCase().match(/[\p{L}\d]{4,}/gu)||[]).filter(w=>!ignored.has(w)))
  }
  const rows=paragraphs.map(p=>({
    words:words((p.heading||'')+' '+p.text),
    sources:new Set(p.facts.map(n=>facts[n-1].proof.source))
  }))
  const options=[]
  for(const [source,figure] of photos) {
    const image=figure.querySelector('img')
    const evidence=facts.filter(f=>f.proof.source===source).map(f=>f.text+' '+f.proof.quote)
    const terms=words([image.alt,...evidence].join(' '))
    rows.forEach((row,index)=>{
      const shared=[...terms].filter(w=>row.words.has(w))
      const cited=row.sources.has(source)
      const specific=shared.some(w=>/\p{L}/u.test(w))
      if(automatic && !cited && !(specific && (shared.length>=2 || shared[0].length>=8))) return
      options.push({source,index,url:image.src,score:(cited?100:0)+shared.length})
    })
  }
  const selected=keep.slice()
  while(selected.length<limit) {
    let best, highest=-Infinity
    for(const option of options) {
      if(selected.some(p=>p.url===option.url)) continue
      const gap=Math.min(4,...selected.map(p=>Math.abs(p.index-option.index)))
      if(gap<(automatic?2:1)) continue
      const score=option.score+gap/4
      if(!best || score>highest || (score===highest && option.source<best.source)) {
        best=option
        highest=score
      }
    }
    if(!best) break
    selected.push(best)
  }
  return selected
}

function onlyPhotos(adjustment) {
  return /^(?:kun je |kan je |graag )?(?:er |doe |plaats |voeg |haal |verwijder |wat |een |alle |meer |minder |geen |zonder |\d+ )*(?:foto[’']?s?|afbeeldingen|illustraties)(?: tussen de alinea’s| tussen| erbij| toevoegen| weghalen| weg| plaatsen| doen| zetten)*[.!? ]*$/i.test(adjustment)
}
