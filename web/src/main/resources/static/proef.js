const el = selector => document.querySelector(selector)
const form = el("form")
const result = el("#result")
const source = el("#source")
const statusLine = el("[role=status]")

function add(parent, tag, text = "") {
  const item = document.createElement(tag)
  item.textContent = text
  parent.append(item)
  return item
}

async function request(path, data) {
  const headers = {"X-HKH": "local", "Content-Type": "application/json"}
  const response = await hkhFetch("/api/" + path, {headers, method: data ? "POST" : "GET", body: JSON.stringify(data)})
  if (!response.ok) throw Error(({404:"Bron niet gevonden.",409:"Controleer de export en de OCR."})[response.status] || "Fout " + response.status)
  return response.json()
}

function showClaim(c, lines) {
  const card = add(result, "article")
  add(card, "small", c.status + " · " + c.certainty)
  add(card, "p", [c.subject, c.predicate, c.objectValue].join(" → "))
  add(card, "blockquote", c.evidence)
  add(card, "p", c.reason)
  const line = lines[c.fieldIndex]
  const start = c.startOffset
  if (!line || start == null) return
  const text = line.textContent
  if (text.slice(start, start + c.evidence.length) !== c.evidence) return
  add(card, "button", "Toon in bron ↗").onclick = () => {
    source.querySelectorAll("mark").forEach(mark => mark.replaceWith(mark.textContent))
    el("details").open = c.fieldIndex !== 35
    line.textContent = text.slice(0, start)
    const mark = add(line, "mark", c.evidence)
    line.append(text.slice(start + c.evidence.length))
    mark.scrollIntoView({block:"center"})
  }
}

function show(sample, version) {
  result.replaceChildren()
  source.replaceChildren()
  const {reading, claims} = sample
  statusLine.textContent = [version.collection + "/" + version.number, "versie " + version.id, version.origin + " regel " + version.line,
    (sample.ocrCharacters ?? 0) + " OCR-tekens", sample.analysis.replaceAll("_"," ")].join(" · ")
  add(source, "h2", "Originele bron")
  const fields = add(source, "details")
  add(fields, "summary", "Alle 35 velden")
  fields.open = !version.ocr
  const lines = version.fields.map((text, i) => {
    add(fields, "small", version.labels[i])
    return add(fields, "pre", text)
  })
  lines.push(add(source, "pre", version.ocr || "Geen OCR beschikbaar."))
  if (reading) {
    add(result, "h2", "Samenvatting")
    add(result, "small", reading.model + " · voor bronselectie · ongecontroleerd")
    add(result, "p", reading.summary)
    add(result, "h2", "Proefbeweringen")
    const names = reading.proposals.map(c => c.subject)
    if (new Set(names).size < names.length) add(result, "strong", "Een naam komt vaker voor. Controleer of het dezelfde persoon is.")
    reading.proposals.forEach(c => showClaim(c, lines))
  }
  add(result, "h2", "Lokale regels · " + claims.length)
  claims.forEach(c => showClaim(c, lines))
  el("main").hidden = false
  source.scrollTop = result.scrollTop = 0
}

async function load(data) {
  el("main").hidden = true
  form.querySelector("button").disabled = true
  statusLine.textContent = "Bron ophalen…"
  try {
    const sample = await request("extraction/sample" + (typeof data === "string" ? "/" + data : ""),
      typeof data === "string" ? undefined : data)
    show(sample, await request("sources/versions/" + sample.version))
    history.replaceState(null, "", "?versie=" + sample.version)
  } catch (error) {
    statusLine.textContent = error.message
  } finally {
    form.querySelector("button").disabled = false
  }
}

form.onsubmit = event => {
  event.preventDefault()
  load({collection: el("select").value, number: form.elements.number.value, analyze: el("[type=checkbox]").checked})
}
const saved = new URLSearchParams(location.search).get("versie")
if (/^\d+$/.test(saved)) load(saved)
