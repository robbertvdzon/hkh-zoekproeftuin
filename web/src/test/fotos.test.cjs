const {test}=require('node:test')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const path=require('node:path')
const plan=require('node:vm').runInNewContext(fs.readFileSync(
  path.join(__dirname,'../main/resources/static/publiek/fotos.js'),'utf8')+'\nphotoPlan')
const picture=(alt,src)=>({querySelector:()=>({alt,src})})
const edition=n=>({paragraphs:Array.from({length:n},()=>({text:'De Lentekerk',facts:[]})),facts:[]})
test('Een geciteerde foto wint en een algemene titel alleen is onvoldoende',()=>{
  const article=edition(3)
  article.facts=[{proof:{source:2,quote:'De pastorie'},text:'Pastorie'}]
  article.paragraphs[1].facts=[1]
  const photos=new Map([[1,picture('Lentekerk','a')],[2,picture('Pastorie','b')]])
  const [first]=plan(article,photos)
  assert.equal(first.source,2)
  assert.equal(first.index,1)
  assert.equal(plan(edition(3),new Map([[3,picture('Foto Heemskerk','c')]])).length,0)
})
test('Spreid passende foto’s en begrens het aantal unieke afbeeldingen',()=>{
  const photos=new Map(Array.from({length:9},(_,i)=>[i,picture('Lentekerk',String(i))]))
  for(const [n,count] of [[1,1],[6,2],[11,4],[24,5]]) {
    const picks=plan(edition(n),photos)
    assert.equal(picks.length,count)
    assert(picks.every(a=>picks.every(b=>a===b||Math.abs(a.index-b.index)>1)))
  }
  assert.equal(plan(edition(9),new Map([[1,picture('Lentekerk','a')],[2,picture('Lentekerk','a')]])).length,1)
})
test('Alleen een eenvoudige fotowens blijft lokaal',()=>{
  const onlyPhotos=require('node:vm').runInNewContext(fs.readFileSync(
    path.join(__dirname,'../main/resources/static/publiek/fotos.js'),'utf8')+'\nonlyPhotos')
  assert.equal(onlyPhotos('Kun je er wat meer foto’s tussen doen?'),true)
  assert.equal(onlyPhotos('Meer foto’s van de toren'),false)
  assert.equal(onlyPhotos('Meer over de opening. En foto’s van de toren.'),false)
})
