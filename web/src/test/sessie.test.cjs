const {test}=require('node:test')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const path=require('node:path')
const vm=require('node:vm')
const script=fs.readFileSync(path.join(__dirname,'../main/resources/static/publiek/sessie.js'),'utf8')

test('Bij een verbroken verbinding blijft de opdracht gelijk en verschijnt elk feit eenmaal',async()=>{
  const requests=[],received=[],storage=new Map()
  const sessionStorage={setItem:(k,v)=>storage.set(k,v),removeItem:k=>storage.delete(k)}
  const fetch=async (url,{body})=>{
    requests.push(JSON.parse(body))
    const events=[{event:'start',data:true},{event:'fact',data:'De zaal ging open.'}]
    if(requests.length>1) events.push({event:'done',data:true})
    return new Response(events.map(e=>JSON.stringify(e)).join('\n')+'\n')
  }
  const stream=vm.runInNewContext(script+'\nstream',{fetch,sessionStorage,crypto:require('node:crypto'),
    searchUrl:'test',el:()=>({}),delay:async()=>{},TextDecoderStream})
  await stream('Zaal',{receive:e=>received.push(e.event),finishStream:async()=>{}},false,'artikel',undefined,'Klopt dit?')
  assert.equal(requests.length,2)
  assert.deepEqual(requests[0],requests[1])
  assert.equal(requests[1].chat,'Klopt dit?')
  assert.deepEqual(received,['start','fact','done'])
  assert.equal(storage.size,0)
})
