const data = outcome
const byId = id => document.getElementById(id)
const number = n => n.toLocaleString('nl-NL')
const money = n => n.toLocaleString('nl-NL',{style:'currency',currency:'USD',currencyDisplay:'code'})
const names = {E:'Entiteiten',G:'Gebeurtenissen',R:'Relaties'}
const collections = {archief:'Archief',artikelen:'Artikelen',beeldbank:'Beeldbank',bidprent:'Bidprentjes',
    library:'Bibliotheek',objecten:'Objecten',transcripties:'Transcripties'}
function table(id,head,rows) {
    const target=byId(id)
    const titles=target.createTHead().insertRow()
    for(const text of head) {
        const th=document.createElement('th')
        th.textContent=text
        titles.append(th)
    }
    const body=target.createTBody()
    for(const values of rows) {
        const row=body.insertRow()
        for(const value of values) row.insertCell().textContent=value
    }
}
const values=key=>data.categories.map(row=>row[key])
table('totals',['Kenmerk',...values('kind').map(k=>names[k])],[
    ['Startlijst',...values('initial')],['Bronnen met treffers',...values('documents')],
    ['Bron en type samen',...values('matches')],['Nieuwe voorstellen',...values('proposed')],
    ['Daarvan in één bron',...values('once')],['Nieuw behouden',...values('accepted')],
    ['Samengevoegd',...values('merged')],['Afgewezen of eigenschap',...values('excluded')],
    ['Nog te beoordelen',...values('pending')],['Actief na controle',...values('active')]
])
table('coverage',['Collectie','Bronnen','E','G','R','Alle drie'],
    data.collections.map(r=>[collections[r.collection],r.n,r.e,r.g,r.r,r.all_three]))
table('checks',['Verwacht type','Bronnen','Type gevonden'],data.checks.map(r=>[r.label,r.n,r.found]))
table('costs',['Model','Aanroepen','Invoer','Uitvoer','Kosten'],
    data.usage.map(r=>[r.model,r.calls,number(r.input),number(r.output),money(r.micro_usd/1e6)]))
function growth(){
    const kind=byId('series').value
    const points=data.growth.map(r=>[r.n,kind==='all'?r.e+r.g+r.r:r[kind]])
    const max=points.at(-1)[1]
    byId('bars').replaceChildren()
    for(const [n,count] of points) {
        const row=document.createElement('div')
        const line=document.createElement('span')
        line.style.width=(100*count/max)+'%'
        const bar=document.createElement('div')
        bar.append(line)
        row.append(String(n),bar,String(count))
        byId('bars').append(row)
    }
}
byId('series').onchange=growth
growth()
