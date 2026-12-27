const form = document.querySelector('form')
const statusText = document.querySelector('[role=status]')
const results = document.querySelector('#hits')
function add(parent, tag, text) {
  const item = document.createElement(tag)
  item.textContent = text
  parent.append(item)
  return item
}
form.onsubmit = async event => {
  event.preventDefault()
  const button = form.querySelector('button')
  button.disabled = true
  results.replaceChildren()
  statusText.textContent = 'Zoeken…'
  try {
    const response = await fetch(searchUrl, {method:'POST',headers:{'Content-Type':'application/json'},
      body:JSON.stringify({text:form.querySelector('input').value.trim()})})
    if (!response.ok) throw Error()
    const {hits} = await response.json()
    statusText.textContent = hits.length ? hits.length+' beste resultaten' : 'Geen resultaten gevonden.'
    for (const hit of hits) {
      const row = add(results,'article','')
      add(row,'small',hit.collection+' · '+hit.number)
      add(row,'h2',hit.title || 'Zonder titel')
      add(row,'div',hit.snippet)
    }
  } catch { statusText.textContent = 'De zoekdienst is niet bereikbaar of de vraag is ongeldig.' }
  finally {button.disabled=false}
}
