const {test}=require('node:test')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const path=require('node:path')
const outcome=require('node:vm').runInNewContext(fs.readFileSync(
  path.join(__dirname,'../main/resources/static/publiek/wijzigingen.js'),'utf8')+'\neditOutcome')
test('Een beperking en een afgewezen tekst zijn geen volledige uitvoering',()=>{
  const part={label:'meer informatie',status:'Gelukt',detail:'De bron noemt geen uitslag.'}
  assert.equal(outcome(part,true).status,'Niet aangetoond')
  assert.equal(outcome({...part,detail:'Er waren twee teams. '+part.detail},true).status,'Deels gelukt')
  assert.equal(outcome({...part,detail:'Er waren twee teams.'},true).status,'Gelukt')
  assert.equal(outcome(part,false).status,'Niet gelukt')
})
