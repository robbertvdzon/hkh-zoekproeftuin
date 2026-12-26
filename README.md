# HKH-zoekproeftuin

[Onderzoeksverslag](https://robbertvdzon.github.io/hkh-zoekproeftuin/) · [Experimenten](https://robbertvdzon.github.io/hkh-zoekproeftuin/#experimenten)

We onderzoeken stap voor stap hoe de Historische Kring Heemskerk bronnen en historische relaties doorzoekbaar kan maken. De Spring Modulith-app bevat bronimport, extractie, ontologiebeheer, database-inspectie, feitimport en een graphviewer. [DatabaseCatalog](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/DatabaseCatalog.kt) beschrijft wat je al kunt opvragen.

De [interactieve vergelijking](https://robbertvdzon.github.io/hkh-zoekproeftuin/#module-3) en [meetresultaten](ARCHITECTUUR.md) horen bij [module 3](https://github.com/robbertvdzon/hkh-zoekproeftuin/tree/module-3-baseline). De [overdracht](POC-OVERDRACHT.md) bevat de onderzoeksvragen. De oorspronkelijke graph blijft apart. De nieuwe app koppelt nog geen personen tussen bronnen.

## Modules en databases

[Zoeken op de huidige site en in de POC](docs/zoeken.html) · [Negen modules](docs/code.html) · [Databaseschema’s](docs/databases.html)

Flyway V14–V17 verplaatst de bestaande tabellen en views naar vier eigen schema’s.
Stop oude applicatieversies op dezelfde database vóór de eerste start. Die versies
verwachten de tabellen nog in public. Maak vooraf een lokale back-up. De migratie
verwerkt geen nieuwe bronnen. Gebruik `tools/sql nieuw` of kwalificeer tabellen
met hun schema. De oude experimentdatabases blijven onafhankelijk.

| Eigenaar | Publiek zoekcontract | Resultaat |
| --- | --- | --- |
| source | PublicSources.search(SourceQuery) | Bronsleutel en titel |
| extraction | Claims.search(ClaimQuery) | Beweringen uit eerdere proeven met hun lokale context |
| ontology | Types.search(TypeQuery) | Actieve en voorlopige typen, inclusief aliassen |
| archive | FactArchive.search(Search) | Feiten met vindplaats uit de SQLite-import |

De graph gebruikt de views van archive via FactArchive. Inspection leest alleen de
catalogus. Elke eigenaar heeft zijn eigen `internal.database` met contracten,
`impl` voor JDBC en indien nodig `model` voor opslagtypen.

Genereer na een schemawijziging de diagrammen uit de gemigreerde lokale
Compose-database en de SQLite-invoer van proef 18. De generator leest alleen structuur.

```sh
npm install --ignore-scripts --prefix prive/schema @viz-js/viz@3.32.0
NODE_PATH="$PWD/prive/schema/node_modules" python3 tools/schema.py proeftuin
```

### Eén openbare catalogustekst proberen

Start de app expliciet met `--hkh.preview.enabled=true`. Stuur naar
`POST /api/extraction/preview` een JSON-object met `sourceId`, `model` en
`route`. Gebruik `CODEX` met een model uit je ChatGPT-login. Bij pauze geeft de
app HTTP 503. Er volgt geen automatische herhaling. De routes `OPENAI` en
`OPENROUTER` vragen daarnaast `--hkh.preview.paid=true` en respectievelijk
`OPENAI_API_KEY` of `OPENROUTER_TOKEN`. Die instelling geldt alleen voor deze preview.

De preview controleert maximaal drie voorstellen in de samengestelde openbare
tekst (veld 0), rapporteert tokens indien beschikbaar en bewaart niets.
Dit is geen import van volledige documenten met OCR. De oude typenproef gebruikt
de directe OpenAI-route met haar bestaande budgetbewaking. De losse historische
Python-proeven in tools blijven buiten de Spring-app.

## Praktijkvraag en bewijzen

De knowledge graph helpt bij een snel, voorlopig antwoord en bij het vinden van bronnen. Definitieve antwoorden en artikelen baseren we op de oorspronkelijke bronnen, met een vindplaats per historische uitspraak.

[De geschiedenis van ADO’20](ARTIKELEN.md) is de vaste praktijkvraag voor bronselectie en artikelgeneratie. We willen zowel overzichtsbronnen als losse, verrassende details terugvinden.

[Proef 17](https://robbertvdzon.github.io/hkh-zoekproeftuin/proef17.html) is een eenmalige proef buiten de app. Op de onderzoeksmachine staat de lokale viewer in `prive/p17/feiten.html`. Kies de lezing en de bron, bekijk de bewijsfragmenten en open de oorspronkelijke invoer. De bestanden bevatten brongegevens en blijven buiten Git. De app op poort 8097 gebruikt deze bestanden nog niet.

De lokale `feiten.jsonl` bevat één zelfstandig record per bron met beide lezingen. In `feiten.sqlite` bevat `source.json` het volledige record. De view `evidence_view` geeft één rij per koppeling van bewering en bewijs. Tel bij meerdere fragmenten de afzonderlijke beweringen via hun unieke ID.

```sh
sqlite3 -readonly prive/p17/feiten.sqlite "select collection, support, count(distinct id) from evidence_view where round=2 group by collection, support"
```

## Starten

Gebruik JDK 21, Maven en Docker Compose. De tests werken zonder draaiende database.

```sh
mvn clean verify
docker compose up -d --wait
java -jar target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --logging.level.nl.vdzon.hkh.zoekproeftuin=DEBUG
```

Open [Beweringen en bewijs](http://localhost:8097/) voor de lokale viewer. De gegevens blijven op deze machine. Bekijk ook [de tabelcatalogus](http://127.0.0.1:8097/api/inspection/tables) of voer in een tweede terminal de volgende opdracht uit.

```sh
curl -i http://127.0.0.1:8097/api/inspection/tables
```

Na de migraties zie je de tabellen voor de bronrecords, analyses, beweringen en migratiehistorie. Kopieer de waarde van de responseheader `X-Query-Id` en zoek die terug in het log.

```sh
grep -F 'query=PLAK-HIER-HET-ID' target/logs/zoekproeftuin.log
```

Volg de aanvraag van [filter](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/QueryTraceFilter.kt) via [controller](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/DatabaseController.kt) naar [SQL](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/internal/database/impl/PostgresDatabaseCatalog.kt). DEBUG toont ook de query. De laatste regel bevat de HTTP-status en totale duur in milliseconden. Maven clean verwijdert deze lokale logs.

Stop met Ctrl+C en `docker compose stop`. Het volume blijft bewaard.

## Bronnen en beweringen importeren

Start één webapp. De oude opstartprofielen zijn vervangen door REST-calls.
[proeftuin.http](proeftuin.http) bevat de verzoeken voor IntelliJ. Standaard luistert
de app op 8097. Het HTTP-bestand wijst naar proef 11 op 8101. Proef 08 draait op 8099 en proef 09 op 8100. Pas @base aan voor de standaardpoort.
De twee onderstaande shellscripts zijn kleine REST-clients en gebruiken HKH_PORT.

De zeven Windows-1252-bestanden blijven buiten Git. [ExportLayout](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/internal/ExportLayout.kt)
beschrijft de kolommen. Stel bij het starten van de server HKH_ARCHIVE in als de map
afwijkt van bronmateriaal. HKH_ANALYSES verwijst standaard naar prive/analyses.jsonl.
De HTTP-client kan geen willekeurig bestand op de server aanwijzen.

```sh
# POST /api/extraction/import
tools/import

# Optioneel de huidige lokale momentopname van module 3 hergebruiken
tools/cache-analyses
tools/import --cached

# POST /api/extraction/local-trial met lokale Ollama en qwen3.5:9b-q4_K_M
tools/trial
tools/sql nieuw < tools/quality.sql
```

[ExtractionController](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/extraction/api/ExtractionController.kt)
wacht bij import en de oude lokale proef tot de opdracht klaar is. De app blijft daarna draaien.

[Archive](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/Archive.kt) bewaart de kopregel, de regel zonder regeleinde, het regelnummer en de leesversie. Het oorspronkelijke bestand blijft lokaal nodig. De combinatie van collectie en nummer identificeert de bron. De import accepteert één vaste momentopname en draait bij een afwijking de transactie terug.

[ClaimExtractor](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/extraction/ClaimExtractor.kt) leest de twee datumvelden van bidprentjes. De oude modelanalyses worden alleen overgenomen bij een identieke teksthash. Eerder afgekeurde voorstellen blijven in het oorspronkelijke JSON-antwoord. De nieuwe lokale proef voert twee [prompts](src/main/resources/prompts) uit op veld 6 van de eerste twaalf geschikte artikelen, maximaal drie beweringen per antwoord. Wijzig bij aanpassingen ook de methodeversie. Een herhaling slaat bestaande lokale antwoorden over. Er is geen externe terugval.

In de viewer zoek je op een bronnummer, tekst of relatie zoals `geboren_op`. Filter op model en status. Klap het veld open om de vindplaats te zien. Onderwerp en object zijn lokale vermeldingen. Gelijke namen worden niet samengevoegd. Verschillende methoden kunnen dezelfde bewering opleveren.

| Status | Betekenis |
|---|---|
| FIELD | Volledig en kalendertechnisch geldig datumveld zonder gesignaleerd conflict in levensduur. |
| QUOTED | Uniek citaat in één geselecteerd veld. Onderwerp en object komen als tekst in het citaat voor, net als het eventuele jaar. Dit toetst geen betekenis of historische juistheid. |
| REVIEW | Controleer de reden. Ook een juiste parafrase kan hier terechtkomen. Zonder unieke vindplaats toont de viewer de leesversie. |

De kolom en positie in het veld tellen vanaf nul. Voor de ruwe analyse van één bewering vervang je 1 door het nummer uit de viewer. Deze gegevens zijn privé.

```sql
SELECT r.method, r.version, r.response
FROM extraction.extraction_run r JOIN extraction.claim c ON c.run_id = r.id WHERE c.id = 1;
```

## Zelf SQL uitvoeren

`tools/sql nieuw` opent psql in de nieuwe container op localhost poort 54330. `tools/sql oud` gebruikt de bestaande module 3-container `hkh-zoekproeftuin-db` op poort 54329. De sessies beginnen met alleen-lezen transacties en een tijdslimiet van 15 seconden. Dit is een sessie-instelling, geen beperking van de databasegebruiker.

```sh
tools/sql nieuw -c '\dt'
tools/sql oud -c '\dn'
tools/sql oud -c '\dt graaf.*'
tools/sql oud -c '\d graaf.relations'
tools/sql oud -c 'SELECT relation_type_id, count(*) FROM graaf.relations GROUP BY 1 ORDER BY 2 DESC'
```

Gebruik in psql `\x auto` voor brede resultaten, `\timing on` voor de looptijd en `\q` om te stoppen. Deze rechtstreekse queries lopen buiten de HTTP-logging.

## Proef 19 · Feiten en verbanden

Open [Feiten en verbanden](http://127.0.0.1:8097/feiten.html) na het starten. Kies **Nieuwe bronnen importeren**. De lokale invoer is het bestand `prive/p18/archief.sqlite` van proef 18. Stel een ander pad bij het starten in met `--hkh.archive.path=/pad/archief.sqlite`. De REST-call accepteert geen bestandspad.

De module [archive](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/archive/FactArchive.kt) leest een consistente momentopname van de beschikbare lezingen. Elke groep van maximaal 40 bronnen wordt in één transactie opgeslagen. Bij een fout blijven eerdere groepen behouden. Opnieuw importeren verwerkt alleen nieuwe of gewijzigde versies op basis van versie, tijdstempel en selectie. Een ontbrekende bron wordt niet verwijderd. Er zijn geen modelaanroepen.

1. Zoek bij **Feiten in de database** op een woord uit een citaat, een naam of een bronnummer. Filter eventueel op relatie en modelzekerheid. De letterlijke zoekopdracht negeert hoofdletters. Resultaten staan op bronsleutel en feitnummer.
2. Kies **Toon in graph** om het onderwerp te verkennen. Je kunt ook direct een naam, type, bronnummer of uitgaande relatie zoeken in **Knowledge graph**. Exacte namen staan bovenaan. Geen van beide zoekmethoden kent een relevantiescore toe.
3. [graph](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/graph/KnowledgeGraph.kt) volgt ingaande of uitgaande verbindingen tot drie stappen binnen één document. Een klik op een knoop verplaatst het startpunt. Een klik op een relatie opent het bewijs. Lees de passage in context. De modelzekerheid is geen verificatie van de historische juistheid.

Bekijk [REST-voorbeelden](proeftuin.http) en [de tabellen en views](src/main/resources/db/migration/V12__archive_graph.sql). De graph is direct actueel na de import. Dezelfde lokale sleutel kan in verschillende documenten voorkomen. Gebruik daarom altijd beide delen van de sleutel in joins.

```sql
select e.document, a.name, e.predicate, b.name, e.confidence, p.quote
from archive_edge e
join archive_node a on (a.document,a.node)=(e.document,e.origin)
join archive_node b on (b.document,b.node)=(e.document,e.destination)
join archive_evidence p on p.document=e.document and p.owner='f'||e.idx
order by e.document,e.idx,p.seq limit 20;
```

Met de lokale Compose-database voert `HKH_ARCHIVE_TEST=true mvn clean verify` ook de integratietest uit. Die gebruikt fictieve gegevens in de afzonderlijke testdatabase hkh_modules_test en draait de transactie terug.

## De bestaande graph verkennen

Met Python 3 en de draaiende module 3-container maak je een offline momentopname van het schema `graaf`.

```sh
tools/graph
open prive/graph.html
```

Zoek op naam, type of ID. Kies een entiteit, volg een pijl door op de andere entiteit te klikken en open **Relatie en bewijs** voor de velden en bronfragmenten. Gebruik de terugknop om je pad terug te volgen. Een relatie is een te controleren bewering. De viewer toont steeds één stap rond de gekozen entiteit.

[De exportquery](tools/graph.sql) leest entiteiten, relaties en bewijsstukken. Voer het commando opnieuw uit om te verversen. Het bestand bevat lokale brongegevens en mag niet worden gedeeld. De viewer heeft geen externe scripts of netwerkverbinding nodig.

## Verder ontwikkelen

Lees [de werkafspraken](AGENTS.md). De architectuurtests controleren de modulegrenzen en publieke typen. De [oude handleiding](https://github.com/robbertvdzon/hkh-zoekproeftuin/blob/module-3-baseline/README.md) blijft beschikbaar bij de tag.

## Proef 04 · Typen vergelijken

[Vergelijk de modellen op GitHub Pages](https://robbertvdzon.github.io/hkh-zoekproeftuin/ontologie.html). Dit verkennende experiment gebruikt Python 3.11+ naast de Kotlin-app. Het verandert geen brontabel. Gebruik de projectroot. Ruwe antwoorden staan lokaal in `prive/o4/call-*.json`. In `prive/o4/full.json` vind je ook de eenmalige typen.

- `python3 tools/ontology/sample.py` maakt de selectie met seed 42026 uit de beschreven records. Alleen draaien voor een nieuwe proef met lege uitvoermap.
- `python3 tools/ontology/run.py --budget 5 --batches 35` is de betaalde opdracht van deze proef. Die gebruikt OpenAI en OpenRouter. Kopieer deze opdracht alleen met passend budget en na controle van velden, tarieven en modelnamen. Standaard wordt één groep getest. De lokale reservering telt ook lopende of onzekere pogingen mee. Voor de twee afgebroken groepen is eenmalig `--attempts 2 --output-limit 3000` toegevoegd.
- `python3 tools/ontology/report.py` berekent de uitkomsten uit de opgeslagen responses zonder netwerk. Controleer `prive/o4/summary.json` op onbedoelde namen of brongegevens voordat je de gegevens als `const models` in `docs/typen.js` opneemt. De 31 verwachtingen staan in `checks.txt`. De synoniemenlijst in `report.py` is achteraf samengesteld.
- Houd de steekproef, configuratie, controles en antwoorden van een meetronde bij elkaar. Kies voor een andere proef een eigen map. De gepubliceerde kosten zijn een extrapolatie voor type-inventarisatie, exclusief extractie van individuele beweringen.

## Proef 05 — typen handmatig beoordelen

Open [de vergelijking](https://robbertvdzon.github.io/hkh-zoekproeftuin/indeling.html#review).
Begin met ‘Controle of onvolledig’. Zoek daarna op een voorgestelde naam om de
samengevoegde labels te bekijken. Notities blijven lokaal in de browser. Download
ze als JSON voordat je van apparaat wisselt. Er is geen automatische import.

Met de lokale bestanden van proef 04 en de zes opgeslagen antwoorden in
`prive/o5` maakt `python3 tools/ontology/compare.py` de vergelijking offline opnieuw.
Controleer de groeicijfers en ontbrekende of dubbele toewijzingen in de uitvoer.
Vergelijk daarna met `diff prive/o5/voorstellen.js docs/voorstellen.js`. Elke regel
bevat categorie, oorspronkelijk label, aantal bronnen en beide lijsten met voorstellen.
Een voorstel bevat categorie, hoofdtype, voorkeursnaam, omkering en motivatie.
Controleer vóór publicatie dat alleen generieke termen en veilige toelichtingen overblijven.

Alleen met afgesproken budget voert `python3 tools/ontology/cleanup.py --paid`
ontbrekende aanvragen uit met PNF_ANTHROPIC_API_KEY en OPENAI_API_KEY. Per lijst
en model wordt één bestand gereserveerd. Inspecteer daarin lokaal de prompt,
het antwoord, de duur, tokens en kosten. Bij een onderbreking blijft de reservering
staan om dubbele kosten te voorkomen. De eerste meting gebruikte 14.955 invoer-
en 42.930 uitvoertokens voor naar schatting US$ 0,85. Het aantal typen volgt uit
inhoudelijke beoordeling. Meet op nieuwe bronnen welke vragen onbeantwoord blijven.

## Proef 06 — Luna, Terra en Sol

[Vergelijk de resultaten](https://robbertvdzon.github.io/hkh-zoekproeftuin/generatie.html).
De inventarisatie gebruikt exact de lokale invoer en prompt van proef 04.
De opschoning gebruikt dezelfde 586 Opus-labels als proef 05. Dit is een afzonderlijke
taak, zodat elk model dezelfde keuzes voorgelegd krijgt. De zes instructies staan
in `tools/ontology/cleanup.txt`. Sol accepteerde bij inventarisatie geen `none`,
dus gebruikt het `low`. Bij opschoning gebruiken alle drie `low`.

- Offline maakt `python3 tools/ontology/results.py` uit de lokale bestanden van
  proef 04–06 opnieuw `prive/o6/extra.js` en `prive/o6/groepen.js`. Controleer
  de labels en redenen voor je de bestanden naar docs kopieert. De volgorde
  van de groepen volgt de oorspronkelijke labels in `voorstellen.js`.
- Alleen met budget en OPENAI_API_KEY voert `python3 tools/ontology/generation.py pilot`
  één groep per model uit. Gebruik daarna afzonderlijk de argumenten `sample`
  voor 35 groepen per model en `cleanup` voor drie lijsten per model.
  `retry` staat één inhoudelijke herkansing per mislukte inventarisatie toe.
  Een reservering vóór het verzoek en een bestandslock begrenzen proef 06
  tot US$ 2,80 binnen de gezamenlijke US$ 5. Bestaande resultaten blijven staan.
- De veldcontrole gebruikt de oude synoniemenlijst. Bij Terra komt in drie
  extra hypotheekakten de gebeurtenis hypotheekverstrekking voor. De primaire
  score blijft ongewijzigd. Controleer dit lokaal in de transcriptieantwoorden.

## Proef 13 — twintig teksten per aanroep

**Gestopt op 25 december 2026.** De app op 8103 is afgesloten na 140 bronnen,
zes Terra-aanroepen en circa US$ 0,185. Geen Fable-controle of eindvergelijking.
De lokale database ontology_13 bewaart de tussenstand. Niet automatisch hervatten.
Onderzoek eerst gebruik via het abonnement en de beschikbaarheid van de volledige
documenten per collectie. Gebruik de volledige brontekst waar die bestaat en markeer
ontbrekende documenten expliciet. De catalogusbeschrijving is geen vervanging.
De scripts voor de eindvergelijking zijn voorbereidend en vereisen een complete proef.

De 350 bronnen, volgorde en startlijst zijn overgenomen uit proef 12. De REST-aanvraag
in [proeftuin.http](proeftuin.http) kiest met `batchReview` voor groepen en één eindcontrole.
`BatchProcessing.next` doorloopt de wachtrij tot twintig vrije teksten zijn gevonden.
Bidprentjes houden hun positie, maar worden uitsluitend lokaal verwerkt. Terra ontvangt
de collectie-instructies, de actuele lijst en per tekst een positie en collectienaam.
De volgende groep ziet ook de voorlopige typen. Fable krijgt aan het eind de lijst en
per voorstel een voorbeeld uit een openbare tekst. De veldwaarden blijven lokaal.

`BatchProcessing.apply` controleert eerst of elke verzonden positie precies één keer
terugkomt. Daarna controleert `Classification` elk citaat binnen de eigen brontekst.
De database onderscheidt treffers op aanvraag, bron, type en term. Eén aanvraag
kan dus meerdere bronnen onderbouwen. Bij een onvolledige groep stopt de verwerking
zonder gedeeltelijke opslag van treffers. Het verbruik blijft geboekt.

### Lokaal reproduceren

1. Gebruik een aparte lege database ontology_13 en importeer dezelfde archiefversie als
   bij proef 12. Start de jar met `--server.port=8103 --spring.datasource.url=jdbc:postgresql://127.0.0.1:54330/ontology_13`.
   De applicatie leest OPENAI_API_KEY voor Terra en PNF_ANTHROPIC_API_KEY voor Fable.
2. Schrijf de lokale aanvraag met de afgesproken limiet in dollars. Voor de oorspronkelijke
   proef was dit maximaal US$ 10 voor beide aanbieders samen. Een herhaling vraagt een eigen limiet.

   ```sh
   mkdir -p prive/o13
   tools/sql proef12 -Atq -v budget="$BUDGET_USD" <tools/ontology/plan13.sql >prive/o13/plan.json
   ```

3. Gebruik de REST-aanvragen onder Proef 13. Controleer na de voorbereiding de status PAUSED
   en de 119 starttypen met nul bronnen. Pas de afzonderlijke startaanvraag activeert de betaalde verwerking.
4. Via `tools/sql proef13` zijn dezelfde lokale views als bij proef 12 te inspecteren. De positie
   bij een Terra-aanroep is de laatste positie van de groep. De JSON van de aanvraag bevat alle
   meegestuurde posities. De eindcontrole heeft dezelfde eindpositie en een eigen aanvraag-ID.

## Proef 12 — groei van de platte startlijst

[Lokale inspectie op 8102](http://127.0.0.1:8102/ontologie.html) · [Voorstel op Pages](https://robbertvdzon.github.io/hkh-zoekproeftuin/startvoorstel.html)

Het verzoek in [proeftuin.http](proeftuin.http) kiest met `flatList` de 119 beoordeelde
typen. In een vergrendelde conceptproef vervangt JdbcRunRepository de oude startlijst.
De bestaande proeven blijven intact. Controleer of de ingepakte lijst gelijk is aan Pages
met `node tools/ontology/startlist.cjs | diff -u src/main/resources/startlist.jsonl -`.
Synoniemen en ruimere zoekwoorden delen de kolom aliases. De veldregels herkennen
daardoor ook Straat als Weg, Krantenartikel als Artikel en de gebeurtenis Publicatie als
Verschijning. De prompt bevat de actuele lijst zonder tellingen of bovenliggende typen.
Nieuwe voorstellen met een bovenliggend type worden geweigerd. Astra kan samenvoegen,
hernoemen of afwijzen. Een verplaatsing blijft ter beoordeling staan.

### Opzet reproduceren

1. Gebruik de volledige lokale import, de selectie van proef 04 en de wachtrij van
   proef 11. Maak de map `prive/o12` en voer `python3 -B tools/ontology/sample12.py`
   één keer uit. De loting sluit de eerdere 450 bronnen uit. De zeven collecties
   wisselen elkaar af, elk met 50 verschillende bronnen. Het plan blijft lokaal.
2. Gebruik een aparte, lege database ontology_12 en start de app op poort 8102.
   Importeer de bronnen via REST of kopieer de 350 geselecteerde source_record-rijen
   uit de lokale import. Alleen de geselecteerde openbare tekstvelden gaan naar Terra.
3. Gebruik de voorbereiding onder Proef 12 in het HTTP-bestand. Controleer de status
   PAUSED, 350 bronnen, interval 25 en het budget. Pas voor de start- of pauzeaanvraag
   de basispoort aan naar 8102. Alleen de startaanvraag zet de betaalde verwerking aan.
   De grens van US$ 10 geldt uitsluitend voor de oorspronkelijke proef.
4. Met `tools/sql proef12 -c "select kind,name,sources from ontology_counts where status='ACTIVE' order by sources desc"`
   controleer je de tellingen. Open lokaal per type **Bronnen en bewijs** voor de onderbouwing.

### Rapport reproduceren

Voer na de laatste controle onderstaande opdrachten uit. De export vergelijkt de verzonden
tekst met de toegestane velden en controleert de lokale loting. Nieuwe namen, hernoemingen
en toegevoegde zoektermen moeten vooraf als generieke woorden zijn beoordeeld in
`tools/ontology/reviewed12.txt`. Ruwe antwoorden, citaten, bron-ID’s en motivaties blijven lokaal.

```sh
python3 -B tools/ontology/test_report12.py
python3 -B tools/ontology/report12.py > prive/o12/result.js
diff -u docs/uitkomst12.js prive/o12/result.js
```

[Het verslag](https://robbertvdzon.github.io/hkh-zoekproeftuin/proef12.html) vergelijkt
twee scenario’s voor sequentiële verwerking. De ene raming gebruikt alle 350 bronnen, de
andere de laatste vier rondes met de langere lijst. Beide houden de gemeten omvang van
de invoer gemiddeld gelijk en tellen de tijd tussen modelaanvragen mee. Dit zijn geen
bovengrenzen bij verdere groei.

## Proef 11 — zeven extractors met één ontologie

[Vergelijk proeven 08, 09 en 11](https://robbertvdzon.github.io/hkh-zoekproeftuin/proef11.html).
De lijst met actieve typen na Astra beantwoordt een andere vraag dan het aantal bronnen
dat vóór de controle bij een bestaand type werd gevonden. Daarom tonen we beide metingen.

### Lees de code in deze volgorde

1. [CollectionExtractor](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/collections/CollectionExtractor.kt)
   kiest op collectienaam één van zeven implementaties. Iedere implementatie beschrijft de regels
   voor die collectie. Bekijk bijvoorbeeld de [transcripties](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/collections/TranscriptieExtractor.kt).
2. [PostgresSourceRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/internal/database/impl/PostgresSourceRepository.kt)
   levert de vrije tekst en de vaste velden apart aan. De aanvullende velden voor de zeven regels
   staan in localFields. De titel en omschrijving vormen samen het enige tekstveld voor Terra.
3. [Metadata](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/collections/Metadata.kt)
   bewaart bij elk kandidaat-type de onderbouwende kolom en waarde. De broncollectie kan zelf
   het type Afbeelding of Voorwerp onderbouwen. Namen zijn voorlopige aanwijzingen.
4. [Workflow.planNextSource](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/Workflow.kt)
   slaat bronnen zonder vrije tekst direct op. Anders krijgt Terra de lijst, de vrije tekst en
   [de instructie van die collectie](src/main/resources/prompts/collections). De instructie voor
   bidprentjes wordt in deze proef nooit verzonden. Voorstellen komen uit de tekstverwerking.
   De vaste regels selecteren uitsluitend bestaande starttypen.

### Lokaal bekijken

De afzonderlijke PostgreSQL-database ontology_11 bevat dezelfde 100 bronnen. De wachtrij
is voorbereid via [proeftuin.http](proeftuin.http) met collectionRules op true. De server
zet dan automatisch separateFields aan en bewaart de strategie in ontology_run.
De optie staat standaard uit voor de oudere varianten. Een bestaande proef wordt niet opnieuw
ingepland. Start een nieuwe betaalde proef alleen met een nieuw afgesproken maximumbudget.

```sh
java -jar target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --server.port=8101 \
  --spring.datasource.url=jdbc:postgresql://127.0.0.1:54330/ontology_11
```

Open [Typen en bronnen](http://127.0.0.1:8101/ontologie.html). Zoek Persoon, open Bronnen
en bewijs en klap de uitgeverscontrole uit. De originele kolomwaarde is alleen lokaal zichtbaar.
De controle zoekt treffers die mogelijk een organisatienaam of een krant betreffen.

```sh
tools/sql proef11 -c "select kind,name,sources from ontology_counts where status='ACTIVE' and origin is not null order by sources desc"
tools/sql proef11 -Atq <tools/ontology/audit_input.sql
tools/sql proef11 -Atq <tools/ontology/audit_people.sql
python3 -B tools/ontology/compare_collections.py > prive/vergelijking11.js
diff -u docs/uitkomst11.js prive/vergelijking11.js
```

De meetcode controleert bronvolgorde, oorspronkelijke regels, velden, starttypen en prompts.
De actieve typen worden vergeleken op categorie en naam. Een nieuwe naam moet vóór publicatie
handmatig zijn goedgekeurd in tools/ontology/reviewed_labels.txt. Alleen generieke labels,
aantallen en verbruik staan op Pages. De oorspronkelijke antwoorden blijven lokaal.

## Proef 10 — veldanalyse per collectie

[Open de zeven tabbladen](https://robbertvdzon.github.io/hkh-zoekproeftuin/collecties.html).
De analyse leest uitsluitend de oorspronkelijke lokale database met alle zeven collecties.
Er zijn geen modelaanroepen of wijzigingen aan de extractie. Voer vanuit de projectmap uit met Python 3.11+.

```sh
python3 tools/ontology/collection_report.py > prive/velden.js
diff -u docs/uitkomst10.js prive/velden.js
```

[De veldtelling](tools/ontology/collection_fields.sql) scheidt de vulling van alle rijen en de beschreven selectie.
[De combinaties](tools/ontology/collection_pairs.sql) tellen beschreven rijen waarin alle gekozen velden zijn ingevuld.
Het script controleert de export tegen [de beoordeelde kolomnamen](tools/ontology/field_names.json).
Kolom 34 krijgt een vaste naam zonder exportstempel. Wijzigingen in de bronindeling vragen herbeoordeling.
Controleer de tellingen en begeleidende teksten voor publicatie. [De voorstellen](docs/voorstellen10.js)
gebruiken fictieve voorbeelden. Ze configureren geen model of import.

## Proef 09 — vaste velden en vrije tekst

[Vergelijk de uitkomsten](https://robbertvdzon.github.io/hkh-zoekproeftuin/proef09.html).
De [herhaling op 8100](http://127.0.0.1:8100/ontologie.html) gebruikt de aparte database
`ontology_09`. De [eerste proef op 8099](http://127.0.0.1:8099/ontologie.html) gebruikt
`proeftuin`. Kies Gebeurtenissen, zoek Overlijden en open Bronnen en bewijs.
Bij een vast veld zie je de kolomnaam. Bij een modeltreffer kun je de aanvraag openen.

1. De herhaling start met de 105 oorspronkelijke typen. In een nieuwe lokale database
   maakt Flyway de tabellen. De 100 originele rijen uit source_record zijn lokaal gekopieerd
   met de volgorde uit ontology_queue van proef 08. De eerdere modelantwoorden en voorstellen
   zijn niet meegenomen. Voor het starten van deze tweede app gebruik je de volgende opdracht.

   ```sh
   java -jar target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --server.port=8100 \
     --spring.datasource.url=jdbc:postgresql://127.0.0.1:54330/ontology_09
   ```

2. Gebruik [proeftuin.http](proeftuin.http) voor de REST-calls. Een lege proef accepteert
   `POST /api/ontology/prepare`. Met `replayIds` krijgt de app een geordende lijst van
   lokale bronsleutels. De lengte moet overeenkomen met `size`. Dubbele, ontbrekende en
   niet-openbare bronnen worden geweigerd. Met `separateFields` op true verwerkt de app
   vaste velden zelf. De oorspronkelijk uitgevoerde versie koppelde deze keuze aan replayIds.
   De opties zijn nu onafhankelijk. Start alleen met een nieuw afgesproken budget.
3. [PostgresSourceRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/internal/database/impl/PostgresSourceRepository.kt)
   splitst de toegestane kolommen. [FieldRules](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/FieldRules.kt)
   koppelt eenduidige veldwaarden aan starttypen. Zonder vrije tekst volstaan lokale regels.
   Anders bewaart de app de veldtreffers en modeltreffers in dezelfde transactie.
4. De view ontology_evidence combineert beide kanalen. Een veldtreffer heeft een negatieve
   view-ID, een veldnaam en geen call_id. De onderliggende tabel ontology_field_hit heeft
   eigen positieve ID’s. Eén type telt per bron eenmaal, ook bij dubbel bewijs.

Controleer de herhaling lokaal zonder extra modelkosten.

```sh
tools/sql proef09 -c "select field,count(*) from ontology_field_hit group by field"
tools/sql proef09 -c "select source_id,field,evidence,call_id from ontology_evidence where field is not null limit 10"
tools/sql proef09 -Atq <tools/ontology/audit_input.sql
python3 tools/ontology/compare_fields.py >prive/o9/vergelijking.js
```

De meetcode vergelijkt de bronregels en posities, controleert de werkelijk verzonden tekst
en gebruikt dezelfde zes controles als proef 08. Alleen aggregaten en vooraf gekozen
generieke typen gaan na controle naar docs/uitkomst09.js.

## Proef 07 en 08 — de groeiende ontologie

[Resultaten van de 100 bronnen](https://robbertvdzon.github.io/hkh-zoekproeftuin/proef08.html) · 214 actieve typen na controle. De ontbrekende veldnamen vragen aandacht vóór een grotere proef.

Bekijk [de conceptlijst](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html)
of na het starten van de app [de lokale verwerking](http://127.0.0.1:8097/ontologie.html).
Flyway maakt 51 entiteittypen, 26 gebeurtenistypen en 28 relatietypen aan.
Alle tellingen beginnen op nul. Nieuwe afspraken verwerken we in een volgende migratie
met dezelfde ID’s en in de publieke lijst. De eerste versie van de app beheert één proef.

### Van concept naar verwerking

1. Beoordeel eerst de lijst en spreek het budget in USD af. Bij installatie is er geen
   wachtrij en kan de browser geen betaalde proef starten.
2. Start één app met OPENAI_API_KEY in de omgeving. Alleen na goedkeuring plant `python3 tools/ontology/prepare.py --approved --usd BEDRAG`
   vanuit de projectroot de proef in. De lokale import en `prive/o4/sample.json`
   zijn nodig. Het script wisselt de zeven collecties af, sluit de eerdere 350 uit
   en zet de status op PAUSED. Met `--size` en `--interval` zijn omvang en
   controlefrequentie apart instelbaar. Beide zijn standaard 100.
3. Klik lokaal op Starten.
   Pauzeren laat een lopende aanvraag afronden. De wachtrij, het verbruik en de
   voortgang blijven in PostgreSQL. RUNNING gaat na een herstart door als er geen
   onbevestigde aanvraag is. De tijdschatting loopt achter bij een volgende controle.
4. De [publieke interface](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/Ontology.kt)
   geeft de voortgang en bediening. De module source geeft Terra alleen openbare
   tekstvelden. Terra ziet één bron en de actuele lijst, inclusief voorlopige typen.
   Een letterlijk fragment moet de term bevatten. Dit bewijst de betekenis nog niet.
5. Bij wijzigingen ontvangt Astra na elk interval en na een restgroep de lijst,
   frequenties en één voorbeeld per nieuw type of alias. Alleen nieuwe typen kunnen
   worden hernoemd, verplaatst, samengevoegd, afgewezen of als eigenschap gemarkeerd.
   Terra mag ook bij de eerste vermelding van een type een zoekvariant voorstellen.
   Zo hoort voorhamer bij Hamer. De alias verwijst naar de groep, terwijl de
   oorspronkelijke term in ontology_hit blijft staan. Astra beoordeelt het type
   vóór de bijbehorende varianten. Alleen actieve typen krijgen een alias.
   Synoniemen vereisen een voorstel van Terra. REVIEW en CHECK vragen handmatige
   beoordeling via de besluitenlijst. Er is geen automatische correctie van oude bronnen.

### De route van één bron door de code

Het voorbeeldbestand [proeftuin.http](proeftuin.http) volgt de lokale REST API.
Het proces van de echte proef begint bij de controller. De integratietest
[OntologyDatabaseTest](src/test/kotlin/nl/vdzon/hkh/zoekproeftuin/OntologyDatabaseTest.kt)
gebruikt een afzonderlijke database met fictieve berichten.

1. [OntologyController](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/api/OntologyController.kt)
   accepteert `POST /api/ontology/prepare`. [QueuePreparation](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/QueuePreparation.kt)
   vraagt via de publieke interface [PublicSources](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/PublicSources.kt)
   de geschikte bron-ID’s op. De eerste echte wachtrij van proef 08 werd al vóór de
   REST-omzetting via het Python-script geloot. De Kotlin-loting gebruikt een andere
   toevalsgenerator. De opgeslagen volgorde in ontology_queue is leidend.
2. De startknop stuurt `POST /api/ontology/control` met `{"running":true}`.
   [Workflow.setRunning](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/Workflow.kt)
   zet de status op RUNNING. De HTTP-call keert meteen terug. Met false pauzeer je.
3. Spring roept `Workflow.tick()` steeds opnieuw aan. `plan()` haalt de volgende tekst
   bij source op en reserveert de maximale kosten in ontology_call. Daarna pas
   verstuurt [ModelClient](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/ModelClient.kt)
   één bericht met tekst, types en de [Terra-opdracht](src/main/resources/prompts/terra.txt).
   Het antwoord en de kosten worden vóór de inhoudelijke verwerking vastgelegd.
4. [Classification.apply](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/Classification.kt)
   bewaart de bronkoppelingen in ontology_hit. Eén foutieve treffer gaat met zijn
   volgnummer naar ontology_invalid. Het ontbreken van de hele lijst stopt de proef.
   Het type Publicatie kan zowel een document (E) als een gebeurtenis (G) zijn.
   Relaties (R) bewaren de leesrichting. Dit zijn typeringen per bron, geen koppelingen
   tussen geïdentificeerde individuele personen of voorwerpen.
5. [Review.apply](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/Review.kt)
   beoordeelt het [Astra-antwoord](src/main/resources/prompts/astra.txt) tegen de
   toegestane wijzigingen. Een samenvoeging tussen categorieën mag nooit.
   Ontbrekende of onveilige besluiten gaan naar handmatige controle.
   [Inspection](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/database/Inspection.kt)
   levert het dashboard, de bronfragmenten en de besluiten met oude en nieuwe waarden.
   De module ontology gebruikt alleen source. Spring Modulith controleert deze grens.

De kostenanalyse en veldcontrole zijn offline te herhalen met
`tools/sql nieuw -Atq < tools/ontology/outcome.sql`. Deze query retourneert
alleen samenvattingen. De gepubliceerde resultaten zijn een vaste momentopname.

### Controle en herstel

Open `tools/sql nieuw` voor de alleen-lezen lokale SQL-console. De lokale API
biedt `GET /api/ontology`, `/api/ontology/types/{id}` en `/api/ontology/calls/{id}`.
Het laatste adres bevat volledige berichten. Houd deze lokaal. Zoek het query_id
van de modelaanvraag op in `target/logs/zoekproeftuin.log`.

```sql
select id,kind,parent,name,aliases,status,sources from ontology_counts order by id;
select source_id,term,evidence,call_id from ontology_evidence where effective_id=23;
select type_id,action,reason,before_value,after_value from ontology_change order by id;
select id,query_id,status,model,tokens_in,tokens_out,cost,reserved from ontology_call;
```

Een bron telt per type één keer. Na MERGE blijft het origineel bewaard en gebruikt
de telling de doel-ID. Een boventype erft geen tellingen. Kosten en reserveringen
zijn microdollars op basis van de standaardtarieven bij implementatie, zonder
korting. Controleer de tarieven voor een volgende proef. Bij onvoldoende ruimte
voor de maximale aanvraag pauzeert de app. Bij ERROR of een achtergebleven BUSY
controleer je eerst de lokale aanvraag, het providerverbruik en de laatst voltooide
positie. Er is bewust geen automatische betaalde herkansing. Herstel van een
mislukte aanvraag en het terugdraaien van besluiten vereisen handmatige databasecontrole.

### Waar staat de SQL van de ontologie?

Begin bij [Workflow.plan](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/Workflow.kt).
Daar zie je wanneer de proef wacht, voorstellen laat beoordelen, stopt of de volgende bron leest.
De links hieronder openen de interfaces. Elke methode beschrijft één lees- of schrijfbewerking.
De SQL staat in het bijbehorende bestand met het voorvoegsel Jdbc, bijvoorbeeld
[JdbcRunRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/database/impl/JdbcRunRepository.kt).

Opslagtypen staan in `internal.database.model`. Kijk voor het proces in
[internal.model](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/model),
voor REST-berichten in [api.model](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/api/model)
en voor het publieke contract in [model](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/model).
De module source deelt PublicSource en SourceRecord via de expliciete Modulith-interface `source::model`.

| Repository | Verantwoordelijkheid | Dataklassen |
| --- | --- | --- |
| [RunRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/database/RunRepository.kt) | Wachtrij, voortgang, controlemoment en budget | QueuePlan, Run, OntologyProgress |
| [CallRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/database/CallRepository.kt) | Aanvraag, reservering, antwoord en kosten | Reservation, Usage |
| [TypeRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/database/TypeRepository.kt) | Typen, treffers en bewijs | ArchiveType, Hit |
| [ReviewRepository](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/internal/database/ReviewRepository.kt) | Voorstellen en vastgelegde wijzigingen | Proposal, Decision |

De leesweergave voor de lokale viewer staat in Inspection. Alleen de module source leest de archieftekst.
Een voorbeeld met vijf bronnen en een controle na elke drie staat in [RunTest](src/test/kotlin/nl/vdzon/hkh/zoekproeftuin/RunTest.kt).

### Testen zonder provider

De integratietest draait uitsluitend in een aparte lokale testdatabase met fictieve
bronnen en modelantwoorden. Maak die database eenmalig en voer daarna de tests uit.

```sh
docker compose exec -T database createdb -U proeftuin hkh_modules_test
HKH_TEST_DB=hkh_modules_test HKH_ARCHIVE_TEST=true mvn clean verify
```

### Drie startlijsten

De [entiteiten](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html#entiteiten),
[gebeurtenissen](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html#gebeurtenissen)
en [relaties](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html#relaties)
hebben ieder een eigen tabblad. Terra ontvangt alle drie de lijsten in dezelfde aanvraag per bron.

De selectie in `docs/gebeurtenissen.js` en `docs/relaties.js` gebruikt de
inventarisatie en de indelingsvoorstellen uit proef 04–06. We behouden onderscheid
dat de beantwoording verandert, zoals koper en verkoper. Formuleringen van dezelfde
gebeurtenis staan bij elkaar. De rubrieken zijn navigatiehulp. Richtingen zijn
voorbeelden van het gewenste gebruik. Voor tellingen per formulering leest
`docs/boom.js` de bestaande geaggregeerde labels van Opus, Terra en Sol.

## Lokale bronprofielen uit proef 18

De [proef met naamgenoten](https://robbertvdzon.github.io/hkh-zoekproeftuin/proef18.html) draait los van de Spring-app. Open op de onderzoeksmachine `prive/p18/profielen.html` voor de 14 proefbronnen. Kies een bron en klap de vermeldingen of een bewering uit. Een bewering kan bij beide betrokkenen zichtbaar zijn. Het nummer blijft binnen die bron hetzelfde.

De privéwerkmap bevat ook `archief.sqlite`. De combinatie van bron en lokaal nummer identificeert een entiteit. Iedere rij in `inspect` toont één bewijsverwijzing. Tel beweringen in `facts`. De database bevat kandidaatbeweringen. Bronoverschrijdende identiteit en historische juistheid zijn onbekend.

```sh
sqlite3 -readonly prive/p18/archief.sqlite "select collection,count(r.key),count(*) from sources left join runs r using(key) group by collection"
sqlite3 -readonly prive/p18/archief.sqlite "select key,subject,predicate,object,whenText,confidence,reason,quote,locations from inspect where predicate='Ouder van' limit 10"
```

De tekenposities gelden voor `sources.source` en tellen Unicode-codepunten vanaf nul, exclusief de eindpositie. `sources.header` verklaart de velden. De mappen bij `runs.original`, `selection` en `review` bevatten de invoer en modeluitvoer. Houd daarom de privéwerkmap bij elkaar. De onbewerkte gegevens en lokale hulpmiddelen staan buiten Git.

### Voortgang per collectie

De lokale verwerking van proef 18 gebruikt maximaal zeven gelijktijdige Terra-lezers, één per collectie. Ieder heeft een eigen werkvoorraad en kan doorgaan als een andere collectie een lang artikel verwerkt. De lezers delen hetzelfde abonnement. Bij een herstart blijven opgeslagen bronnen en voorstellen die op beoordeling door Astra wachten buiten de werkvoorraad.

Deze query toont per collectie het aantal opgeslagen bronnen en hoeveel er nog ontbreken, inclusief de bronnen die op een beoordeling wachten. Een opgeslagen bron kan ook een gemotiveerde onthouding bevatten.

```sh
sqlite3 -readonly prive/p18/archief.sqlite "select collection, count(r.key) as opgeslagen, count(*)-count(r.key) as open, max(r.stamp) as laatste_opslag from sources left join runs r using(key) group by collection order by collection"
```

## Verwerkte bronnen

Open [de bronviewer](http://127.0.0.1:8097/bronnen.html) na het starten van de app.
[DocumentIndex](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/archive/DocumentIndex.kt)
zoekt in de bestaande import van proef 18. De lijst bevat ook bronnen zonder beweringen.
Klik op een feit voor de gemarkeerde passages in de volledige beschikbare brontekst.
De tab Andere bronnen zoekt op gedeelde knoopnamen van minimaal drie tekens binnen
hetzelfde type. Voor verenigingen negeren we ook spaties en leestekens. Elke naam draagt
eenmaal per type bij aan de rangschikking. Een naam die in twee bronnen voorkomt telt
voor 1/2 mee en een naam in honderd bronnen voor 1/100. Controleer de identiteit in beide
bronnen. Deze suggesties voegen geen knopen samen.

De zeven oorspronkelijke exports bevatten catalogusvelden. Aanvullende documenttekst is
voor de proef apart aangeleverd. De bewaarde tekst in `archive_document.body` is de
samengestelde invoer waarop de bewijsposities betrekking hebben. De kolom
`source_record.document_text` bevat een selectie exportvelden.
