// Proef 05 en 06 gebruiken dezelfde, alfabetisch gesorteerde nummering per lijst.
const judges = ['Opus','GPT-5.4','Luna','Terra','Sol']
const categories = {...types,A:'Eigenschap',F:'Rol',X:'Weglaten','?':'Controle'}
const evaluation = proposals.map(([kind,name,,opus,gpt],i) =>
    ({kind,name,answers:[opus,gpt,...groups[i]]}))

function counts(model,index) {
    const answers = evaluation.map(row=>row.answers[index])
    const all = answers.flat()
    const names = (kind,column=2) => new Set(all.filter(x=>x[0]===kind).map(x=>x[column])).size
    const total = kind => all.filter(x=>x[0]===kind).length
    return [model,names('E',1),names('E'),names('G'),names('R'),total('A'),total('F'),
        all.filter(x=>x[3]).length,total('X'),total('?'),answers.filter(a=>!a.length).length,
        answers.filter(a=>a.length>1).length]
}

function orderDetails() {
    const row = evaluation[Number(byId('label').value)]
    const list = byId('answers')
    list.replaceChildren()
    if (!row) return
    row.answers.forEach((items,i)=>{
        const card = document.createElement('article')
        card.append(cell('small',judges[i]))
        if (!items.length) card.append(cell('p','Geen voorstel'))
        for (const [kind,parent,name,inverse,reason] of items) {
            const title = [categories[kind],parent,name].join(' → ').replaceAll('_',' ')
            card.append(cell('h3',title),cell('p',(inverse?'Richting omkeren. ':'')+reason))
        }
        list.append(card)
    })
}

function filterLabels() {
    const menu = byId('label')
    menu.replaceChildren()
    const k = byId('category').value
    evaluation.forEach(({kind,name,answers},i)=>{
        if (kind!==k) return
        if (byId('missing').checked && answers.every(a=>a.length===1)) return
        menu.add(new Option(name.replaceAll('_',' '),i))
    })
    menu.disabled = !menu.length
    if (!menu.length) menu.add(new Option('Geen resultaten','-1'))
    orderDetails()
}

drawTable('speed','Model',['Seconden per 10','Lijsten boven zes'],models.map((m,i)=>
    [m.name,formatNumber(seconds[i]),m.overLimit]))
const metrics = ['Hoofdtypen','Entiteiten','Gebeurtenissen','Relaties','Eigenschappen',
    'Rollen','Omkeren','Weglaten','Controle','Ontbreekt','Dubbel']
const measurements = judges.map(counts)
drawTable('cleaned','Kenmerk',judges,metrics.map((name,i)=>[name,...measurements.map(row=>row[i+1])]))
drawTable('usage','Model',['Invoer','Uitvoer','Kosten','Seconden¹'],orderUsage.map(([i,o,c,t],n)=>
    [judges[n],i,o,money(c,4),formatNumber(t,1)]))
byId('category').onchange = byId('missing').onchange = filterLabels
byId('label').onchange = orderDetails
filterLabels()
byId('label').value = evaluation.findIndex(r=>r.name==='vakbond')
orderDetails()
