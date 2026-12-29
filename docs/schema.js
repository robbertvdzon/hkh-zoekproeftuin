const uitleg = {
  "trial-vector": ["vector · Passages", "Chunk bewaart de tekst en volgorde per document. Embedding koppelt de 1024 waarden van BGE-M3 aan één passage."],
  "trial-ingestion": ["ingestion · Wachtrij", "Eén opdracht per documentversie. Bekijk de status, pogingen, tijdstippen en laatste technische fout. De verwijzing naar source.document staat in het totaaloverzicht."],
  "trial-all": ["Alle schema’s", "Elke pijl volgt een foreign key. Open de SVG voor het volledige overzicht op ware grootte."],
  "trial-source": ["source · Bronnen", "Een record houdt hetzelfde collectienummer. Een wijziging in metadata of OCR krijgt een nieuw document."],
  "trial-summary": ["summary · Twee teksten", "Elke gekozen run levert een korte samenvatting en een uitgebreide, ingekorte tekst voor bronselectie."],
  "trial-ontology": ["ontology · Typen", "Een code duidt een entiteit, gebeurtenis of relatie aan. Een alias geeft een andere zoekterm."],
  "trial-extraction": ["extraction · Feiten", "Adjustment bewaart de handmatige wijzigingen. Een deelnemer koppelt een lokale entiteit aan een bewering. De bewijsfragmenten verwijzen naar velden van dezelfde documentversie."],
  "trial-graph": ["graph · Koppelingen", "Revision signaleert wijzigingen voor de zoekdienst. Match legt beslissingen over identiteiten vast. Connection verbindt twee knopen via een bewering. Fact koppelt de overige beweringen aan hun knopen. Eén bewering kan meerdere rijen hebben."],
  archive: ["archive · Feiten en bewijs", "Een document bevat lokale vermeldingen en beweringen. Een bewering verwijst naar een onderwerp en eventueel een tweede vermelding. Anders staat de waarde in literal. Bij bewijs koppelt de applicatie owner aan een vermelding of feit. De database bewaakt hier alleen de verwijzing naar het document."],
  graph: ["archive · Afgeleide graph", "Knopen en pijlen komen uit dezelfde gegevens als de feitenviewer. De module graph vraagt ze via FactArchive op. De view archive_catalog geeft daarnaast het overzicht van documenten. Voor de sleutels van de onderliggende tabellen zie Feiten en bewijs."],
  source: ["source · De zeven exports", "De handmatige import bewaart elke gewijzigde rij met kopregel en bijbehorende OCR in zcbs_version. De oudere exportproef gebruikt source_record. De eerder gelezen SQLite-bronnen staan apart in archive."],
  extraction: ["extraction · Artikellezingen en eerdere proeven", "article_reading koppelt één samenvatting en proefbeweringen aan een exacte bronversie. reused_from verwijst naar de oorspronkelijke lezing bij hergebruik. In de oudere route geldt het volgende. Een verwerking hoort bij een bron en kan meerdere beweringen opleveren. De bronsleutel verwijst naar source. De zoekdienst vraagt de bijbehorende tekst op via PublicSources. Deze proefresultaten zijn gescheiden van het feitenarchief."],
  ontology: ["ontology · Typenlijst", "Drie zelfstandige tabellen voor entiteiten, gebeurtenissen en relaties. De code begint met E, G of R. De kolom trial noemt de proef en source_count het historische aantal bronnen. De graph en extractie lezen de lijst via Ontology. De oude experimenttabellen staan apart in ontology_history."],
  sqlite: ["SQLite · Lokale momentopname", "De import leest archief.sqlite alleen-lezen. Elke lezing verwijst naar een bron. Vermeldingen, feiten en citaten gaan na controle naar archive in PostgreSQL. De lokale view inspect helpt bij het nalopen van de invoer."]
}

const image = document.querySelector(".canvas img")
const zoom = document.querySelector("#zoom")
function scale(large) {
  image.classList.toggle("large", large)
  zoom.textContent = large ? "Passend maken" : "Vergroten"
}
function selectDiagram() {
  const name = Object.hasOwn(uitleg, location.hash.slice(1)) ? location.hash.slice(1) : "trial-all"
  if (!name.startsWith("trial-")) document.querySelector("#old").open = true
  const [title, description] = uitleg[name]
  document.querySelectorAll(".tabs a").forEach(a => {
    if (a.hash === "#" + name) a.setAttribute("aria-current", "page")
    else a.removeAttribute("aria-current")
  })
  document.querySelector("#schema h2").textContent = title
  document.querySelector("#info").textContent = description
  image.src = "schema/" + name + ".svg?v=69"
  image.alt = "Tabellen en kolommen van " + title
  document.querySelector("#open").href = image.src
  scale(false)
  image.parentElement.scrollTo(0, 0)
  const links = relaties[name]
  document.querySelector("#schema ul").replaceChildren(...links.map(text => {
    const item = document.createElement("li")
    item.textContent = text
    return item
  }))
  document.querySelector("#schema details").hidden = !links.length
}
zoom.onclick = () => scale(!image.classList.contains("large"))
window.addEventListener("hashchange", selectDiagram)
selectDiagram()
