const search = document.getElementById('term')
const expand = document.getElementById('expand')
const tree = document.getElementById('tree')
let openAll = false
function node(tag,text) {
    const element = document.createElement(tag)
    element.textContent = text
    return element
}
function branch([id,,name,alias,definition,opus],term) {
    const children = seed.filter(r=>r[1]===id).map(r=>branch(r,term)).filter(Boolean)
    if (!children.length && !(name+' '+alias).toLowerCase().includes(term)) return null
    const details = document.createElement('details')
    const count = index => models[index].labels.E[name.toLowerCase()] ?? '–'
    const title = name + (children.length ? ' · '+children.length+' onderliggend' : '')
    details.append(node('summary',title),node('p',definition))
    if (alias) details.append(node('p','Synoniem · '+alias))
    details.append(node('small','Opus '+opus+'  ·  Terra '+count(5)+'  ·  Sol '+count(6)),...children)
    details.open = openAll || !!term
    return details
}
const tabs = [...document.querySelectorAll('[role=tab]')]
const lists = [
    {heading:'Acht hoofdtypen en 43 subtypen', example:'Woonhuis of school',
        intro:'Elk subtype staat direct onder een hoofdtype. Plaats, Dorp en Stad staan bijvoorbeeld naast elkaar onder Locatie. Klap een type open voor de betekenis en eventuele synoniemen. De nieuwe telling begint voor alle typen op nul.'},
    {heading:'Gebeurtenissen',example:'Koop of brand',kind:'G',items:events,
        intro:'Wat gebeurde er? We combineren formuleringen die dezelfde gebeurtenis beschrijven. De rubrieken helpen bij het bladeren en zijn zelf geen typen.'},
    {heading:'Relaties',example:'Kind van of schrijft',kind:'R',items:relations,
        intro:'Wie of wat is met wie of wat verbonden? De pijl toont de leesrichting met voorbeeldtypen. Bij ↔ maakt de volgorde niet uit. Zoek ook op de omgekeerde formulering.'}
]
let current = 0

// Houd tellingen per formulering apart. Een bron kan meerdere varianten bevatten.
function frequencies(kind,terms) {
    const table = node('table','')
    const head = table.createTHead().insertRow()
    for (const title of ['Label','Opus','Terra','Sol']) head.append(node('th',title))
    const body = table.createTBody()
    for (const term of terms) {
        const key = term.toLowerCase().replaceAll(' ','_')
        const values = [2,5,6].map(i=>models[i].labels[kind][key])
        if (!values.some(Boolean)) continue
        const row = body.insertRow()
        row.append(node('th',term),...values.map(n=>node('td',n??'–')))
    }
    return body.rows.length ? table : node('small','Geen van deze labels kwam bij één model minstens twee keer voor.')
}

function proposal(kind,row,term) {
    const [name,direction,definition,aliases=[],inverse=[]] = kind==='R' ? row : [row[0],null,...row.slice(1)]
    const terms = [name,...aliases,...inverse]
    if (!terms.some(value=>value.toLowerCase().includes(term))) return null
    const details = node('details','')
    details.append(node('summary',name))
    if (direction) {
        const line = node('p',direction)
        line.className='direction'
        details.append(line)
    }
    details.append(node('p',definition))
    if (aliases.length) details.append(node('p','Ook zoeken op '+aliases.join(', ')))
    if (inverse.length) details.append(node('p','Omgekeerde richting · '+inverse.join(', ')))
    details.append(frequencies(kind,terms))
    details.open = openAll || !!term
    return details
}

function grouped(list,term) {
    const result = []
    for (const [title,rows] of Object.entries(list.items)) {
        const matches = rows.map(row=>proposal(list.kind,row,term)).filter(Boolean)
        if (matches.length) result.push(node('h3',title),...matches)
    }
    return result
}

function render() {
    const term = search.value.trim().toLowerCase().replaceAll('_',' ')
    const list = lists[current]
    const rows = list.items ? grouped(list,term) : seed.filter(r=>!r[1]).map(r=>branch(r,term)).filter(Boolean)
    tree.replaceChildren(...rows)
    if (!rows.length) tree.textContent='Geen typen gevonden.'
    const count = tree.querySelectorAll('details').length
    document.getElementById('total').textContent = term && !list.items ? '' : count+(count===1?' type':' typen')
    expand.textContent=openAll?'Alles inklappen':'Alles uitklappen'
    expand.hidden=!!term
}

function select(index) {
    current=index
    tabs.forEach((tab,i)=>{
        tab.setAttribute('aria-selected',String(index===i))
        tab.tabIndex=index===i?0:-1
    })
    document.getElementById('panel').setAttribute('aria-labelledby',tabs[index].id)
    document.getElementById('entityNotes').hidden=index!==0
    ;['entityQuestions','eventQuestions','relationQuestions'].forEach((id,i)=>{
        document.getElementById(id).hidden=index!==i
    })
    const list=lists[index]
    document.getElementById('heading').textContent=list.heading
    document.getElementById('intro').textContent=list.intro
    document.getElementById('method').textContent='De cijfers tellen bronnen met precies dit label in de eerdere 350 bronnen. '+
        (index===0?'Een streepje bij Terra of Sol betekent nul of één keer.':'De tabellen tonen labels die minstens één model twee keer gebruikte. Een streepje betekent nul of één keer. Tel varianten niet bij elkaar op, want één bron kan meerdere labels hebben.')
    search.placeholder=list.example
    search.value=''
    openAll=false
    render()
}

function activate(index) {
    select(index)
    const tab=tabs[index]
    history.pushState(null,'','#'+tab.id)
    tab.focus({preventScroll:true})
}
tabs.forEach((tab,i)=>{
    tab.onclick=()=>activate(i)
    tab.onkeydown=event=>{
        const target={ArrowRight:(i+1)%tabs.length,ArrowLeft:(i+tabs.length-1)%tabs.length,Home:0,End:tabs.length-1}[event.key]
        if (target===undefined) return
        event.preventDefault()
        activate(target)
    }
})
function syncTab(){
    const index=tabs.findIndex(tab=>'#'+tab.id===location.hash)
    if(index>=0) select(index)
    else if(!location.hash) select(0)
}
window.addEventListener('hashchange',syncTab)
search.oninput=render
expand.onclick=()=>{openAll=!openAll;render()}
select(0)
syncTab()
