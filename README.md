# HKH-zoekproeftuin

**Lopende volledige import** · [Overdracht, actuele status en veilig hervatten](OVERDRACHT-ARCHIEF.md)


[Onderzoeksverslag](https://robbertvdzon.github.io/hkh-zoekproeftuin/) · [Experimenten](https://robbertvdzon.github.io/hkh-zoekproeftuin/#experimenten)

## Volledige import beoordelen

Open de [lokale importgids](http://127.0.0.1:8876/), [kwaliteitsselectie](http://127.0.0.1:8876/?quality=),
[AI-pogingen](http://127.0.0.1:8876/?calls=1) of [tabellen](http://127.0.0.1:8876/#tabellen).
De gids leest alleen `hkh_full` via Docker Compose en toont ook interne bronvelden.
Houd de pagina op de Mac. De controle start geen AI-aanroepen. De REST-links gebruiken de trial-app op 8875.

Als de gids nog niet draait, start vanuit deze repository met `python3 tools/importgids/server.py`.
De [tekst](tools/importgids/gids.html) en de uitklapbare bestanden komen uit de werkmap.
De tabellen tonen de live stand per opvraag. Klik op document_id om de volledige OCR, samenvatting,
compacte tekst en gekozen feiten te vergelijken. Klik op een poging om ook de instructies en respons te lezen.

## Vier Maven-modules en drie applicaties

Bouw met JDK 21 en `mvn clean verify` in de hoofdmap. Start elke opdracht in een eigen terminal vanuit diezelfde map.
Voor de eerste installatie van de lokale database zie proef 25 hieronder.

| Maven-module | Lokaal | Wat zit erin? |
|---|---|---|
| [core](core) | Bibliotheek | Gedeelde zoeklogica, bronselectie, graphqueries en OpenRouter-client. |
| [web](web) | [Startpagina](http://localhost:8600/) | HTML, CSS en JavaScript. Deze server heeft geen database of modelsleutels. |
| [beheer](beheer) | 127.0.0.1:8598 | REST voor import, extractie, zoeken, inspectie en actief beheer. De bestaande jarnaam blijft behouden. |
| [zoekserver](zoekserver) | 127.0.0.1:8599 | POST /api/search en POST /api/search/stream. Geen schrijfroute, Flyway, CLI of directe OpenAI-client. |

```sh
java -jar web/target/hkh-web-0.0.1-SNAPSHOT.jar
java -jar beheer/target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --spring.profiles.active=trial
java -jar zoekserver/target/zoekserver-0.0.1-SNAPSHOT.jar
```

De laatste opdracht vereist HKH_SEARCH_URL (JDBC), HKH_SEARCH_USER en HKH_SEARCH_PASSWORD.
Gebruik voor HKH een databaseaccount met uitsluitend leesrechten op de benodigde gegevens.
De zoekserver opent verbindingen read-only. Zonder volledig geïndexeerd HKH_SEARCH_EMBEDDING_MODEL
zijn exact, fuzzy en graph beschikbaar. Alleen een bijpassende volledige index met 1024 dimensies
activeert een betaalde vraagvector via OPENROUTER_TOKEN. Er is geen terugval naar een andere aanbieder.
Open [de publieke zoekpagina](http://localhost:8600/publiek/index.html) en stel een vraag.
De pagina post bijvoorbeeld `{"text":"Wanneer opende de club haar zaal?"}` naar
`/api/search/stream`. Lees het antwoord als NDJSON met één update per regel. Schakel buffering
van de reverse proxy uit. De bestaande lijst blijft beschikbaar op `/api/search`.

De eerste kandidaat komt uit een actuele, onderbouwde lezing bij een graphknoop.
De zoekserver selecteert maximaal 28 volledige openbare documenten binnen 120.000 tekens.
Het artikel en de broncontrole kunnen dus relevante bronnen missen.
Bij concrete vragen volgt na controle een knop voor een artikel. Open vragen starten het artikel direct. De schrijver krijgt genummerde feiten met
letterlijke citaten. Daarna krijgt een nieuwe modelaanroep de alinea’s en de originele documenten.
Alleen een volledige reeks controles krijgt de status afgerond. Elke controle blijft een AI-oordeel.
Bij een vermoedelijke straatnaamfout kan de gebruiker de correctie terugdraaien met
`POST /api/search/stream?literal=true`. Een bewonersvraag toont alleen historische citaten
met een naam en een aanwijzing voor bewoning. Bekijk de gebeurtenissen in de NDJSON-respons
en open het genummerde feit bij de alinea om het citaat te controleren.
Tijdens het zoeken, schrijven en controleren toont de voortgang elke seconde één feit.
Pauzeren stopt alleen die weergave. Klik op een feit of verwijzing om het citaat te lezen.
De bronlijst is standaard ingeklapt. Het bericht `cost` bevat de som in USD van de gemelde
OpenRouter-kosten en de volledigheid van die opgave. De browser rekent met de vaste
ECB-koers van 24 december 2026 (1,0695 USD per euro). Bij onvolledige kosten vervalt de raming.
Bij een geschiedenisvraag of minstens zes geselecteerde documenten zoekt de lezer extra context.
Vanaf twintig gevonden feiten, of twaalf feiten uit minstens vier bronnen, kan de redacteur dan
een uitgebreid artikel schrijven. De opdracht staat in [chronicle.txt](zoekserver/src/main/resources/article/chronicle.txt).
De openbare HKH-beeldbank levert per zoekactie voor maximaal acht fotonummers een medialink.
De browser laadt de foto's rechtstreeks bij HKH.

Per zoekactie zijn er maximaal zeven tekstaanroepen via OpenRouter en optioneel één embedding.
`HKH_ARTICLE_MODEL` (standaard `google/gemini-2.5-flash-lite`) leest maximaal vier groepen
parallel en controleert het korte antwoord afzonderlijk. `HKH_EDITOR_MODEL` (standaard
`openai/gpt-6-luna`) schrijft en controleert het artikel in twee aparte aanroepen.
De [opdrachten](zoekserver/src/main/resources/article) staan per stap bij elkaar. De server verwerkt
hoogstens twee artikelvragen tegelijk. Regel voor internetgebruik ook authenticatie waar nodig,
aanvraaglimieten en een uitgavenplafond. Zet nooit een token in de HTML of in config.js.

De Mac en de Windows-server hebben nog geen automatische gegevensoverdracht.

Beide API’s gebruiken [de gedeelde zoekcode](core/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin) via de Maven-dependency `hkh-core`.
De [beheerapp](beheer/src/main) bevat de import, migraties en lokale hulpmiddelen.
Bouw één applicatie met `mvn -pl beheer -am verify` of `mvn -pl zoekserver -am verify`.
Met `-am` bouwt Maven ook de benodigde bibliotheek. Start de applicaties vanuit de hoofdmap.
Alle schermen staan onder web. De browser leest de lokale API’s via expliciet toegestane origins.

### Lokale zoekgids

Start indien nodig de lokale gids met <code>python3 -B tools/importgids/server.py</code>.
De [zoekgids](http://127.0.0.1:8876/?zoeken=1) volgt de publieke zoekroute en toont de
actuele SQL, promptbestanden en code. [Zoekacties](http://127.0.0.1:8876/?searches=)
leest alleen opdrachten uit de laatste 24 uur in de standaardmap ~/.hkh/search-sessions.
Bij een andere sessiemap of een zoekserver op een andere machine zie je die opdrachten hier niet.
De lokale gids toont privévragen en antwoorden. Laat hem uitsluitend op de loopbackinterface draaien.
De tabelkoppelingen in deze gids verwijzen naar de beheerapp op poort 8600.
Controleer beide gidsen met <code>python3 -B tools/importgids/check.py</code>.

### Lokale bediening en publicatie

- [Werkbank](http://localhost:8600/werkbank.html) voor import, modelinvoer en SQL.
- [Collecties](http://localhost:8600/collecties.html) toont metadata, brontekst, afgeleide teksten en feiten.
  Handmatige oordelen en Astra-adviezen komen in extraction.assessment. Alleen openbare bronvelden gaan naar Codex.
- [Graph](http://localhost:8600/meten.html?mode=graph), [vectorindex](http://localhost:8600/meten.html?mode=vector) en
  [combinatie](http://localhost:8600/meten.html?mode=combined) vergelijken ranglijsten per vraag of per vijf.
  De vorige meting blijft per scherm in deze browser staan. Gebruik alleen een lokale, vertrouwde browser.
  De optionele lokale proefbestanden zijn prive/p45/cases.json en prive/p43/{questions,qN.json,chunks.json,cN.json}.
  Alleen proef 43 heeft opgeslagen vraagvectoren. Eigen vragen gebruiken één of drie teksttreffers als uitgangspunt.
  Herstel leest de bestaande OpenRouter-vectoren voor identieke fragmenten. Er zijn geen betaalde zoekacties in deze drie schermen.
- [Entiteiten en feiten](http://localhost:8600/kwaliteit.html) voor ongetypeerde entiteiten en claims.
  Een typekeuze geldt voor één lokale entiteit. Astra leest bij een handmatige controle de volledige openbare bron via Codex.
  Advies verandert niets. Bij opslaan wordt een tekstwijziging gemarkeerd voor beoordeling.
  De vorige waarde en reden staan in extraction.adjustment. De graph wordt in dezelfde transactie vernieuwd.
- [Zoekpagina](http://localhost:8600/publiek/index.html) gebruikt de lokale zoekserver.
  Kopieer voor FTP uitsluitend de inhoud van [publiek](web/src/main/resources/static/publiek).
  Vul daar in config.js het publieke HTTPS-adres van de API in. Stel op de zoekserver HKH_WEB_ORIGIN in op de HTTPS-origin van de website.
  Regel voor publicatie HTTPS, toegangsbeleid en beperking van betaalde aanvragen. Publiceer nooit de lokale beheeromgeving.

Google-login staat nog uit. De diensten luisteren op loopback. CORS en X-HKH zijn geen login.
Bij externe toegang tot beheer moet de API eerst het Google-token valideren en daarna de gebruiker voor beheer autoriseren.
Registreer voor de lokale Google-knop http://localhost en http://localhost:8600.
De oudere pagina's voor profiel 8097 gebruiken dezelfde webserver via legacy.html.

## Proef 25 op poort 8598

Gebruik een aparte, lege database naast het eerdere profiel. Laat de originele exports in
`zcbs-archief/<collectie>/<collectie>.txt` staan, samen met eventuele `updates.txt`
en `ocr/<nummer>.txt`. Beide archiefmappen zijn lokaal en uitgesloten van Git.

```sh
docker compose up -d database
# Alleen bij de eerste installatie
docker compose exec -T database createdb -U proeftuin hkh_trial25
python3 tools/select_trial.py 7
codex login status
mvn clean verify
java -jar beheer/target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --spring.profiles.active=trial
```

Open [de proeftuin](http://localhost:8600/proeftuin.html). Importeer, start de lezing met
ChatGPT-login en bouw na afloop de graph. Alles gaat via [REST](proeftuin.http).
Er is geen planning of betaalde terugvalroute. Bij pauzeren maken lopende lezers hun
document af. Hervatten slaat alle versies met een gekozen lezing over, ook bij een nieuwe prompt.
De [lokale importgids](http://127.0.0.1:8876/) toont de echte documenten, tabellen en modelpogingen.
Start hem op de import-Mac met `python3 -B tools/importgids/server.py` als hij nog niet draait.

De route loopt van `source` via `ingestion` naar `extraction` en `summary`.
Migratie V12 voegt `ingestion.job` en `summary.run.extraction_run_id` toe.
Volg een document via de [wachtrij](http://127.0.0.1:8876/?table=ingestion.job).
Een latere OCR of gewijzigde metadata krijgt na bronimport een eigen document-ID.
De eerste statusvraag na een wijziging en iedere groepsstart synchroniseren de wachtrij.
Bij herstel telt de gekozen lezing. Een onderbroken modelaanroep kan opnieuw nodig zijn.
Controleer REVIEW handmatig voordat je via REST één document opnieuw laat lezen.

De lokale bewaker gebruikt `POST /api/trial/readings/advance` en controleert de reserve.
De handmatige route hieronder meet zelf geen abonnementsruimte.
Iedere lezer start bij de eigen collectie en helpt daarna bij de langste wachtrij.
Standaard start de app zeven lezers. Met `POST /api/trial/readings?readers=14&limit=100`
en de header `X-HKH: local` starten per collectie twee Codex-lezers die de grens van
100 documenten met elkaar delen. Een lopende groep blijft ongewijzigd.
Voeg `&collection=artikelen` toe om alle lezers tot die ene collectie te beperken.
De voortgang blijft de aantallen van alle collecties tonen.
Gebruik bij de volledige import uitsluitend de [bewaker](OVERDRACHT-ARCHIEF.md)
voor groepsgrootte, kwaliteitscontroles en de abonnementsgrens. Bij 25% of minder
resterend budget pauzeert de bewaker tot handmatige hervatting.
Met één collectienaam per regel in `prive/full/collection` werkt de bewaker
deze collecties op volgorde af en stopt na de laatste. Controleer het plan
bij de start in `prive/full/progress.log`.
Voor [proef 65](OVERDRACHT-ARCHIEF.md#bundelproef) start de lokale trial-app op
127.0.0.1 met `--hkh.trial.bundles=true`. `python3 tools/bundle_trial.py` vergelijkt
via Codex al gelezen bronnen zonder databasewijzigingen. Alleen met `--run`
worden na voltooiing van Artikelen en Archief nieuwe bronnen verwerkt.
Controleer de tests met `PYTHONPATH=tools python3 -m unittest test_bundle_trial test_full_archive`.

Draai na voltooiing `python3 tools/check_trial.py` vanuit de projectmap. Dit controleert
de modelinvoer tegen de publieke bronvelden, de twee samenvattingsteksten per
document en de UTF-16-posities van alle bewaarde citaten. In de bronviewer kun je
een te stellige bewering met reden markeren. Bouw daarna de graph opnieuw op.
Nieuwe metadata of latere OCR geeft een nieuwe versie. Genereer de selectie opnieuw
na een wijziging in de oorspronkelijke bestanden. Vergroot na controle van de kwaliteit
van 7 naar 250, 750 of 2500. Het lokale manifest behoudt de eerdere selectie.

Bekijk [bronnen](http://localhost:8600/lezingen.html), [tabellen](http://localhost:8600/tabellen.html)
en [verbanden](http://localhost:8600/graph25.html). De graph is een momentopname.
Controleer kandidaten voor samenvoeging. Vindbare citaten bewijzen op zichzelf geen
historische juistheid. De database bevat ook ruwe lokale velden. Deel de viewer niet.
Genereer de schema’s met `python3 tools/schema.py --trial hkh_trial25` met
`@viz-js/viz` op het Node-zoekpad. Zie [proef 25](docs/proef25.html).

## Eerder profiel op poort 8097

We onderzoeken stap voor stap hoe de Historische Kring Heemskerk bronnen en historische relaties doorzoekbaar kan maken. De Spring Modulith-app bevat bronimport, extractie, ontologiebeheer, database-inspectie, feitimport en een graphviewer. [DatabaseCatalog](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/DatabaseCatalog.kt) beschrijft wat je al kunt opvragen.

De [interactieve vergelijking](https://robbertvdzon.github.io/hkh-zoekproeftuin/#module-3) en [meetresultaten](ARCHITECTUUR.md) horen bij [module 3](https://github.com/robbertvdzon/hkh-zoekproeftuin/tree/module-3-baseline). De [overdracht](POC-OVERDRACHT.md) bevat de onderzoeksvragen. De oorspronkelijke graph blijft apart. De nieuwe app koppelt nog geen personen tussen bronnen.

## Modules en databases

[Zoeken op de huidige site en in de POC](docs/zoeken.html) · [Tien modules](docs/code.html) · [Databaseschema’s](docs/databases.html)

Flyway V14–V17 verplaatst de bestaande tabellen en views naar vier eigen schema’s.
Stop oude applicatieversies op dezelfde database vóór de eerste start. Die versies
verwachten de tabellen nog in public. Maak vooraf een lokale back-up. De migratie
verwerkt geen nieuwe bronnen. Gebruik `tools/sql nieuw` of kwalificeer tabellen
met hun schema. De oude experimentdatabases blijven onafhankelijk.

| Eigenaar | Publiek zoekcontract | Resultaat |
| --- | --- | --- |
| source | ZcbsSources.search(SourceQuery) | Actuele bronnen met metadata en OCR doorzoeken |
| extraction | ArticleReadings.search(String) | Artikelsamenvattingen met proefbeweringen |
| source | PublicSources.search(SourceQuery) | Bronsleutel en titel |
| extraction | Claims.search(ClaimQuery) | Beweringen uit eerdere proeven met hun lokale context |
| ontology | Ontology.search(TypeQuery) | Entiteiten, gebeurtenissen en relaties met zoektermen |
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

### Handmatig één bron importeren · proef 22

Open [de vier processen](docs/code.html#processen) of volg in de code
[SampleController](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/extraction/api/SampleController.kt).
Gebruik een eigen lokale database en de map `zcbs-archief` (instelbaar met
`--hkh.zcbs=...`). Start bijvoorbeeld na het aanmaken van de lege testdatabase met

```sh
docker compose exec -T database createdb -U proeftuin hkh_one_test
mvn clean package
java -jar beheer/target/*.jar --server.port=8398 --spring.datasource.url=jdbc:postgresql://127.0.0.1:54330/hkh_one_test --hkh.article.enabled=true
```

Ga naar [de lokale proef](http://127.0.0.1:8398/proef.html) of gebruik
[proeftuin.http](proeftuin.http). Vul het exacte nummer in. Er draait geen scheduler.
De lokale routes vereisen `X-HKH: local`. Houd de app op loopback vanwege de beheervelden.

1. `POST /api/extraction/sample` met bijvoorbeeld `{"collection":"artikelen","number":"00007"}`
   leest de overeenkomstige rij uit de collectie-export en eventuele updates.txt.
   Veld 34 (jjmmdd-uu:mm) bepaalt de laatste wijziging. Bij gelijke tijd wint de laatste update.
   V19 bewaart de kop en de hele rij (Windows-1252) en optionele ocr/00007.txt (UTF-8, anders Windows-1252).
   Bij gewijzigde inhoud komt er een nieuwe versie. Een onbekend nummer geeft 404.
   Oudere metadata of verdwenen OCR geeft 409. Eerdere versies blijven intact.
2. De lokale regels lezen enkele vaste velden en markeren periodes in OCR voor controle.
   Met de expliciete opstartoptie hierboven en een ChatGPT-login leest Terra openbare artikelen
   met OCR in één CLI-aanroep. Alleen velden 5–8 en de volledige OCR gaan mee.
   Zonder publicatiemarkering of bij een e-mailadres of webadres blijft de bron lokaal.
   Gebruik `"analyze":false` voor alleen lokale verwerking. Bij uitval blijft de bron bewaard.
   Herhaal een onvoltooide lezing handmatig. Er is geen betaalde terugvalroute.
3. V20 bewaart per gelezen versie de samenvatting, maximaal drie proefbeweringen, bewijsposities,
   model, hashes en verbruik. Een opgeslagen lezing blijft behouden bij een promptwijziging.
   Een nieuwe versie met identieke openbare invoer, model en instructies kan de eerdere lezing hergebruiken.
   Controleer naamgenoten, tijd en strekking aan de hand van de originele passages.
   De voorstellen blijven buiten de graph van proef 18.
4. Gebruik `GET /api/extraction/sample/{version}` voor teruglezen zonder model,
   `GET /api/sources/versions/{version}` voor alle oorspronkelijke velden en OCR,
   `GET /api/sources/versions?q=plein` voor de laatste versies en
   `GET /api/extraction/sample/articles?q=plein` voor samenvattingen inclusief historie.
   Controleer de tabellen in PostgreSQL met bijvoorbeeld
   `SELECT id, collection, number, length(ocr_text) FROM source.zcbs_version` en
   `SELECT version_id, model, length(summary), reused_from FROM extraction.article_reading`.

De integratietests gebruiken een afzonderlijke database `hkh_modules_test` en fictieve invoer.
Draai ze met `HKH_ARCHIVE_TEST=true mvn clean verify`. De tests gebruiken een nagebootst model.

### Eén openbare catalogustekst proberen

Start de app expliciet met `--hkh.preview.enabled=true`. Stuur naar
`POST /api/extraction/preview` een JSON-object met `sourceId`, `model` en
`route`. Gebruik `CODEX` met een model uit je ChatGPT-login. Bij pauze geeft de
app HTTP 503. Er volgt geen automatische herhaling. De routes `OPENAI` en
`OPENROUTER` vragen daarnaast `--hkh.preview.paid=true` en respectievelijk
`OPENAI_API_KEY` of `OPENROUTER_TOKEN`. Die instelling geldt alleen voor deze preview.

De preview controleert maximaal drie voorstellen in de samengestelde openbare
tekst (veld 0), rapporteert tokens indien beschikbaar en bewaart niets.
Dit is geen import van volledige documenten met OCR. De preview gebruikt de hele typenlijst. De losse historische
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
java -jar beheer/target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --logging.level.nl.vdzon.hkh.zoekproeftuin=DEBUG
```

### Lokale tabelweergave van ontwerp 11

Open [Tabellen bekijken](http://localhost:8600/tabellen.html) in een nieuw gestarte app.
Kies een tabel en filter exact op een ID of verwijzende sleutel, bijvoorbeeld
`extraction.claim` met `type_id` gelijk aan `G078`. Klik op een vreemde sleutel voor
de gekoppelde rij of op het eigen ID voor verwijzingen vanuit andere tabellen.
De URL onthoudt het filter, de paginagrootte en de pagina.

Deze weergave gebruikt een alleen-lezen kopie van de aparte onderzoeksdatabase
van proef 23. De inhoud wordt handmatig vernieuwd. Voer vanuit de projectmap
`python3 tools/inspect_snapshot.py review23_82046` uit met de naam van de lokale
proefdatabase in de Docker Compose-service database. Het script controleert de
verwijzingen en vervangt daarna pas `prive/inspectie.sqlite`. Het vereist ook de
controletabellen van die proef. Zonder kopie toont de pagina een melding.
De applicatie leest uitsluitend deze kopie, los van de actieve PostgreSQL-catalogus.
Houd de app op loopback en de kopie buiten Git. De 14 beschikbare tabellen
bevatten historische gegevens en proefverbindingen, geen vectorindex.
Ontbrekende gegevens blijven leeg. De oude toelichting staat in `reason`.

### Catalogus van de actieve database

Open [Beweringen en bewijs](http://localhost:8097/) voor de lokale viewer. De gegevens blijven op deze machine. Bekijk ook [de tabelcatalogus](http://127.0.0.1:8097/api/inspection/tables) of voer in een tweede terminal de volgende opdracht uit.

```sh
curl -i http://127.0.0.1:8097/api/inspection/tables
```

Na de migraties zie je de tabellen voor de bronrecords, analyses, beweringen en migratiehistorie. Kopieer de waarde van de responseheader `X-Query-Id` en zoek die terug in het log.

```sh
grep -F 'query=PLAK-HIER-HET-ID' target/logs/zoekproeftuin.log
```

Volg de aanvraag van [filter](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/QueryTraceFilter.kt) via [controller](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/DatabaseController.kt) naar [SQL](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/internal/database/impl/PostgresDatabaseCatalog.kt). DEBUG toont ook de query. De laatste regel bevat de HTTP-status en totale duur in milliseconden. Maven clean verwijdert deze lokale logs.

Stop met Ctrl+C en `docker compose stop`. Het volume blijft bewaard.

## Bronnen en beweringen importeren

Start één webapp. De oude opstartprofielen zijn vervangen door REST-calls.
[proeftuin.http](proeftuin.http) bevat de verzoeken voor IntelliJ. Standaard luistert
de app op 8097. De REST-voorbeelden gebruiken dezelfde poort.
De twee onderstaande shellscripts zijn kleine REST-clients en gebruiken HKH_PORT.

De zeven Windows-1252-bestanden blijven buiten Git. [ExportLayout](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/internal/ExportLayout.kt)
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

[ExtractionController](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/extraction/api/ExtractionController.kt)
wacht bij import en de oude lokale proef tot de opdracht klaar is. De app blijft daarna draaien.

[Archive](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/Archive.kt) bewaart de kopregel, de regel zonder regeleinde, het regelnummer en de leesversie. Het oorspronkelijke bestand blijft lokaal nodig. De combinatie van collectie en nummer identificeert de bron. De import accepteert één vaste momentopname en draait bij een afwijking de transactie terug.

[ClaimExtractor](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/extraction/ClaimExtractor.kt) leest de twee datumvelden van bidprentjes. De oude modelanalyses worden alleen overgenomen bij een identieke teksthash. Eerder afgekeurde voorstellen blijven in het oorspronkelijke JSON-antwoord. De nieuwe lokale proef voert twee [prompts](beheer/src/main/resources/prompts) uit op veld 6 van de eerste twaalf geschikte artikelen, maximaal drie beweringen per antwoord. Wijzig bij aanpassingen ook de methodeversie. Een herhaling slaat bestaande lokale antwoorden over. Er is geen externe terugval.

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

Open [Feiten en verbanden](http://localhost:8600/feiten.html) na het starten. Kies **Nieuwe bronnen importeren**. De lokale invoer is het bestand `prive/p18/archief.sqlite` van proef 18. Stel een ander pad bij het starten in met `--hkh.archive.path=/pad/archief.sqlite`. De REST-call accepteert geen bestandspad.

De module [archive](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/archive/FactArchive.kt) leest een consistente momentopname van de beschikbare lezingen. Elke groep van maximaal 40 bronnen wordt in één transactie opgeslagen. Bij een fout blijven eerdere groepen behouden. Opnieuw importeren verwerkt alleen nieuwe of gewijzigde versies op basis van versie, tijdstempel en selectie. Een ontbrekende bron wordt niet verwijderd. Er zijn geen modelaanroepen.

1. Zoek bij **Feiten in de database** op een woord uit een citaat, een naam of een bronnummer. Filter eventueel op relatie en modelzekerheid. De letterlijke zoekopdracht negeert hoofdletters. Resultaten staan op bronsleutel en feitnummer.
2. Kies **Toon in graph** om het onderwerp te verkennen. Je kunt ook direct een naam, type, bronnummer of uitgaande relatie zoeken in **Knowledge graph**. Exacte namen staan bovenaan. Geen van beide zoekmethoden kent een relevantiescore toe.
3. [graph](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/graph/KnowledgeGraph.kt) volgt ingaande of uitgaande verbindingen tot drie stappen binnen één document. Een klik op een knoop verplaatst het startpunt. Een klik op een relatie opent het bewijs. Lees de passage in context. De modelzekerheid is geen verificatie van de historische juistheid.

Bekijk [REST-voorbeelden](proeftuin.http) en [de tabellen en views](beheer/src/main/resources/db/migration/V12__archive_graph.sql). De graph is direct actueel na de import. Dezelfde lokale sleutel kan in verschillende documenten voorkomen. Gebruik daarom altijd beide delen van de sleutel in joins.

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

## De gedeelde typenlijst

[Typen op Pages](docs/typenlijst.html) · [Lokale viewer](http://localhost:8600/ontologie.html) · [Ontology.kt](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/ontology/Ontology.kt)

V18 bewaart de eerdere proefgegevens in `ontology_history` en installeert drie tabellen in `ontology`.
De historische code en instructies voor de typenproeven staan bij [versie d9b220c](https://github.com/robbertvdzon/hkh-zoekproeftuin/blob/d9b220c/README.md).
De actieve applicatie kan deze oude experimenten niet starten.

| Tabel | Aantal | Herkomst |
| --- | ---: | --- |
| entity_type | 580 | [Gecontroleerd in proef 15](docs/controle15.js), inclusief de 115 zoektermen van proef 16 |
| event_type | 255 | [Inventarisatie van proef 14](docs/uitkomst14.js) |
| relation_type | 40 | Proef 14, inclusief omgekeerde formuleringen |

De bronverwijzingen zelf blijven lokaal. De tellingen geven het aantal bronnen uit het oorspronkelijke onderzoek.
De oorspronkelijke 119 typen in `beheer/src/main/resources/startlist.jsonl` leveren alleen uitleg en richting bij gelijke naam en soort.
Ontbrekende definities blijven leeg. De 580 entiteitcodes volgen de volgorde van de invoer voor Terra.
Gebeurtenissen en relaties hebben geen extra controleronde uit proef 15 gehad.

```sh
curl 'http://127.0.0.1:8097/api/ontology?kind=E&q=voorhamer'
tools/sql nieuw -c 'select id,name,aliases from ontology.entity_type order by name limit 10'
```

De preview geeft de drie lijsten aan het model mee en weigert onbekende codes.
Bij het verkennen koppelt de graph alleen ondubbelzinnige namen en zoektermen, zonder de oude feiten te wijzigen.
Een omgekeerde formulering levert een zoekresultaat op maar draait nooit vanzelf een pijl om.

Met `python3 tools/ontology/catalog.py` reproduceer je V18 en de Pages-data uit de bevroren proefresultaten.
Houd de toegepaste migratie intact. Geef latere uitbreidingen een nieuwe migratie met behoud van bestaande ID’s.

### Testen zonder provider

Maak de testdatabase eenmalig. De tests controleren de import, zoektermen, de graph en de geldigheid van typecodes.

```sh
docker compose exec -T database createdb -U proeftuin hkh_modules_test
HKH_ARCHIVE_TEST=true mvn clean verify
```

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

Open [de bronviewer](http://localhost:8600/bronnen.html) na het starten van de app.
[DocumentIndex](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/archive/DocumentIndex.kt)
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

### Proef 27 · Zoeken in de lokale selectie

Start het profiel `trial` met dezelfde database als proef 25. Flyway V7 vereist
pgvector en pg_trgm. De actuele route gebruikt OpenRouter. Stel in beide apps
`HKH_SEARCH_EMBEDDING_MODEL` in op hetzelfde model met 1.024 dimensies en configureer het token.
Spreek vooraf een budget af. Zonder model blijft de vectorroute uit.
Open [de zoekproef](http://localhost:8600/zoekproef.html) en vul de index aan.
Dit is een expliciete actie. Al verwerkte documentversies worden overgeslagen.
Gebruik steeds dezelfde modelgewichten bij indexeren en zoeken.

In `proeftuin.http` staan de aanroepen voor status, indexering en zoeken.
Zoek op het log-ID uit het scherm om de tijden en aantallen per route te zien.
De combinatie telt elke bron eenmaal per route. Bij een storing
zie je welke route ontbreekt. Er is geen betaalde terugvalroute.
De [vergelijking](docs/proef27.html) bevat alleen geaggregeerde cijfers.

### Proef 28 · Gewogen rangschikking

Dezelfde zoekroute geeft vanaf proef 28 elke unieke bron per methode
`gewicht / (5 + positie)` punten. De eerste positie is 1. Vector weegt 1,5 en
de andere routes elk 1. Bekijk de bijdragen onder de passage in de zoekproef
of in `rankings[0].hits[].contributions` van de REST-response.
De gewichten staan in `search/internal/Fusion.kt`.

Voor de [vergelijking](docs/proef28.html) blijven de 43 vooraf gekozen
vraag-bronparen apart van de inhoudelijke beoordeling. Open lokaal
`prive/p28/rapport.html` voor de oude en nieuwe posities en doorklikbare
bronnen. Dit bestand bevat archiefgegevens en staat buiten Git.

### Proef 29 · Minder treffers tonen

Open de [zoekproef](http://localhost:8600/zoekproef.html). In Gecombineerd
schakelt ‘Ook zwakkere treffers tonen’ tussen de selectie en de oorspronkelijke
lijst. De vier losse routes blijven ongewijzigd. Het antwoord van
`POST /api/trial/search` bevat naast de ranglijsten `selectedIds`. Die lijst
bevat maximaal tien documentnummers, in rangorde. Leeg betekent geen sterke
treffer. Bij een uitgevallen route is de selectie niet beschikbaar (null).

De regels staan in `search/internal/Selection.kt`. Bekijk de [meting](docs/proef29.html)
of open lokaal `prive/p29/rapport.html` voor de scores en oorspronkelijke bronnen.
Het rapport en de toetsvragen blijven buiten Git.

### Proef 30–36 · Relevantie en jaartallen

De zoekapp houdt jaartallen sinds proef 31 gescheiden van het vorige woord.
De AI-beoordeling is een lokaal experiment buiten de REST-route. Ze wijzigt geen
bronnen, feiten of zoekresultaten in de database. Er is geen externe terugvalroute.

De scripts gebruiken Ollama op loopback met `qwen3.5:9b-q4_K_M` en de lokale
momentopnamen `prive/p26/docs.json` en `prive/p29/test.json`. Deze bestanden
bevatten de bronteksten, vragen en oorspronkelijke ranglijsten en blijven privé.
Voer vanuit de projectmap de volgende opdrachten uit.

```sh
python3 -B tools/relevance/test_relevance.py
python3 -B tools/relevance/judge.py
python3 -B tools/relevance/batch.py
python3 -B tools/relevance/batch.py --reverse
python3 -B tools/relevance/batch.py --years
python3 -B tools/relevance/compare.py
python3 -B tools/relevance/years.py
```

Voor de jaartalproef is ook de lokale REST-meting in `prive/p31/new.json` nodig.
De scripts hergebruiken eerdere antwoorden per identieke aanvraag. De opgeslagen
tijden zijn van de eerste uitvoering. Open voor de lokale vergelijking
`prive/p30/rapport.html` en voor de jaartalcontrole `prive/p31/rapport.html`.

Bij een zoekvraag met vier cijfers laat de app vanaf proef 36 de vindplaatsen
zien via `documents[id].yearFields`. Probeer bijvoorbeeld ‘VV 20 in 1980’.
Een jaartal in de publicatiedatum is op zichzelf geen bewijs voor het jaar
van een gebeurtenis. De vindplaats verandert de score niet.

### Proef 37 · Bronselectie via OpenRouter

De [vergelijking](docs/proef37.html) hergebruikt de 41 kandidaten uit proef 29.
Per model en per tekstvariant ging één vraag met één bron naar
`OpenRouter.complete`. De JSON-instructie vroeg uitsluitend om het veld
`label` met de waarde `direct`, `context` of `nee`. De inhoudelijke instructie
staat in `tools/relevance/prompt.txt`. De maximale uitvoer was 64 tokens.

Voor de opgeslagen resultaten geeft `python3 -B tools/relevance/openrouter_report.py`
de openbare totalen in `docs/meting37.js`. Deze stap doet geen modelaanroepen.
De scriptinvoer en het rapport per bron in `prive/p37/rapport.html` blijven lokaal.
De kosten komen uit `usage.cost` van OpenRouter. Ontbrekende kosten blijven onbekend.

### Proef 39 · Honderd zoekvragen

De [kwaliteitsmeting](docs/proef39.html) gebruikt de bestaande SearchService
met een tijdelijke VectorIndex. De opgeslagen vraagvectoren en alle 904
openbare fragmenten gebruiken hetzelfde model via OpenRouter. De gewone
zoekapp en de vectorindex in PostgreSQL blijven ongewijzigd.

De offline controle hieronder vereist de oorspronkelijke proefdatabase
op poort 54330 en de afgeschermde bestanden in `prive/p39`. De invoer bestaat
uit `questions` (groep, vraag, referentie gescheiden met |), `chunks.json`
(document-ID en fragment), vectoren per 24 fragmenten en per vraag
(`c0.json`, `c24.json`, … en `q0.json`, …) en Gemini-oordelen in `m0`.
Controleer de volgorde met de oorspronkelijke bestanden. De herhaling
gebruikt de bewaarde modelantwoorden en meet de lokale zoektijden opnieuw.

```sh
(cd prive/p39 && shasum -c frozen)
mvn -q -pl beheer -am install -DskipTests
mvn -q -pl beheer dependency:build-classpath -Dmdep.outputFile="$PWD/prive/p39/classpath"
cp39="beheer/target/classes:core/target/classes:$(cat prive/p39/classpath):prive/p39"
javac -proc:none -cp "$cp39" -d prive/p39 tools/relevance/TrialSearch.java
java -cp "$cp39" TrialSearch
python3 -B tools/relevance/quality39.py
```

Open `prive/p39/rapport.html` voor de vastgelegde ranglijsten, scores,
redenen, beoordeelde teksten en herbeoordeling van extra treffers.
De openbare totalen staan in `docs/meting39.js`. De kosten van een ongeldig
antwoord tellen mee bij het opnieuw beoordeelde paar.

### Proef 40 · Citaten bij bronselectie

[Vergelijk de resultaten met proef 39](docs/proef40.html). De 434 paren
gebruiken dezelfde vraag, uitgebreide tekst en Gemini 2.5 Flash Lite via
OpenRouter. De instructie uit `tools/relevance/prompt.txt` kreeg de aanvulling
`tools/relevance/evidence40.txt`. De uitvoerlimiet ging naar 384 tokens.
Iedere voorselectie gebruikt dezelfde beoordeling voor een gedeeld paar.

Met de bewaarde metingen van proef 39, `prive/p26/docs.json`, de antwoorden
in `prive/p40/calls` en de twee lokale bestanden `review` herbereken je de
totalen zonder modelaanroepen. De ruwe oordelen, citaten, eerdere scores en
uitgebreide teksten staan per vraag in `prive/p40/rapport.html`.

```sh
python3 -B -m unittest discover -s tools/relevance
python3 -B tools/relevance/quality40.py
```

De technische controle vergelijkt letterlijke tekst, inclusief interpunctie.
Bekijk de inhoudelijke beoordeling apart. Een citaat uit de uitgebreide
tekst bewijst geen historische uitspraak.

### Proef 41 · Modellen voor bronselectie

[Vergelijk zeven modellen](docs/proef41.html) op dezelfde voorselectie uit
proef 40. De volledige meting gebruikt 100 vragen, de gelote deelmeting vier
vragen per groep (Python Random, seed 41). Vier modellen verwerken alle
434 paren. Voor de hoofdvergelijking gebruiken we daarvan de 315 paren
van het filter met de eerste drie vectorresultaten. GPT-4.1 en Sonnet 4.6
verwerken alleen de bijbehorende 61 paren uit de deelmeting. De referentie
Gemini 2.5 Flash Lite komt uit de opgeslagen antwoorden van proef 40.

De prompt en JSON-indeling zijn gelijk aan proef 40. Voor Haiku is tijdens
de meting de uitvoerlimiet verhoogd naar 1.024 tokens en voor Luna alleen
bij herkansingen. De lokale mappen m0 t/m m5 onder `prive/p41` volgen de
modelvolgorde van `tools/relevance/quality41.py`. Bestandsnamen bevatten
vraagnummer, document-ID en poging. De lokale beoordelingen uit proef 39,
40 en 41 delen dezelfde sleutel van vraagnummer en document-ID.

```sh
python3 -B -m unittest discover -s tools/relevance
python3 -B tools/relevance/quality41.py
```

Deze offline herberekening vereist de afgeschermde proefbestanden. Bekijk
`prive/p41/rapport.html` om per vraag de citaten, oorspronkelijke scores,
kosten en redenen te inspecteren. De openbare pagina bevat alleen totalen.

### Proef 42 · Vraaganalyse met GPT-6 Luna

[Vergelijk de oorspronkelijke vraag, de analyse en beide samen](docs/proef42.html).
Luna krijgt de vraag en de volledige HKH-catalogus (namen, codes, aliassen en
inverse formuleringen) bij de instructie in `tools/relevance/query42.txt`.
De beoordelaar krijgt de oorspronkelijke vraag en dezelfde uitgebreide tekst als
in proef 41. Alleen nieuwe vraag-bronparen zijn opnieuw beoordeeld.

De offline herhaling vereist de proefdatabase van proef 39, de afgeschermde
metingen van proef 39–41 en de bestanden onder `prive/p42`. De momentopnamen
`nodes.json` en `links.json` koppelen knoop-ID en claim-ID aan de typecode
in de graph. Gebruik ze alleen bij dezelfde graph. De mappen `analysis`,
`vector` en `judge` bevatten de opgeslagen antwoorden en verbruiksgegevens.
In `review` staan de aanvullende beoordelingen van extra directe treffers.

```sh
mvn -q -pl beheer -am install -DskipTests
mvn -q -pl beheer dependency:build-classpath -Dmdep.outputFile="$PWD/prive/p42/classpath"
cp42="beheer/target/classes:core/target/classes:$(cat prive/p42/classpath):prive/p42"
javac -proc:none -cp "$cp42" -d prive/p42 tools/relevance/TrialSearch.java tools/relevance/QueryTrial.java
java -cp "$cp42" QueryTrial
python3 -B -m unittest discover -s tools/relevance
python3 -B tools/relevance/quality42.py
```

Open `prive/p42/rapport.html` voor de zoekplannen, typecodes, ranglijsten,
scores en oordelen per vraag. De losse ranglijsten zonder typebonus staan
in `plain1.json` tot en met `plain100.json`. De normale zoekapp is ongewijzigd.

### Proeven 44–46 · Van bronselectie naar controleerbaar antwoord

De proeven draaien lokaal op de afgeschermde selectie van 2.465 documenten. De openbare repository bevat alleen de meetcode, instructies en geaggregeerde uitkomsten. De opgeslagen proefbestanden blijven onder `prive/`. Voer de rapportage uit vanuit de projectmap met de lokale resultaten aanwezig.

```sh
python3 -B -m unittest discover -s tools/relevance
python3 -B tools/relevance/quality44.py
python3 -B tools/relevance/quality45.py
```

- Proef 44 gebruikt de ranglijsten van C uit proef 43. `quality44.py` maakt vier selecties, met per vraag en document één gedeeld Luna-oordeel. `Subscription.java` gebruikt de bestaande Codex-module met ChatGPT-login. De adapter ontvangt één JSON-regel per taak met de velden `prompt` en `data` en retourneert het antwoord en de duur in milliseconden.
- Proef 45 leest met `ArchiveSearch.java` de vragen uit `prive/p45/questions`. Alleen de zoektekst gaat naar de zoekroutes. De proef gebruikt de opgeslagen fragmentvectoren van proef 43 voor feedback op basis van de eerste teksttreffers. Geef bij het starten `-Dhkh.search.folder=prive/p43 -Dhkh.search.documents=2465` mee. De uitvoer per vraag staat in `prive/p45/rN.json`. Gebruik voor een andere vraagset een lege uitvoermap zonder oude ranglijsten.
- Proef 46 gebruikt `quality45.candidates` om de volledige openbare bronvelden van de geselecteerde documenten te verzamelen. `quality46.sections` splitst elk veld zonder verlies op in genummerde fragmenten. `resolve` koppelt de uitvoer van `answer46.txt` terug aan de bron. `supported` controleert de tekst. Een volgende aanroep met `check46.txt` beoordeelt ondersteunend bewijs in context. Dezelfde modelfamilie kan dezelfde interpretatiefout maken.

## Waar begin ik in de code?

| Handeling | Volg de interfaces in deze volgorde |
|---|---|
| Import | `source` leest de export en OCR. `extraction` kiest via `ontology` de typen, leest via `codex` of `openai` en levert beide teksten aan `summary`. Daarna bouwt `graph` de verbindingen. |
| Zoeken | `search` gebruikt `source`, `graph`, `vector` en `extraction`. Voor afzonderlijke stappen is er `SearchSteps`. |
| Inspectie | [Lokale werkbank](http://localhost:8600/werkbank.html) met de schermen in [web/src/main/resources/static](web/src/main/resources/static), de queryregistratie en inspectie in [werkbankcode](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/workbench). |

De [beheerapp](beheer/src/main/kotlin/nl/vdzon/hkh/zoekproeftuin) bevat de werkbank. De gedeelde bibliotheek en de publieke zoekserver hebben geen dependency op beheer.
In het proefprofiel leest de werkbank uit `zcbs-archief` en voegt ze één regel toe aan
`zcbs-proeftuin/<collectie>/updates.txt`, plus eventuele OCR en de sleutel in selectie.json.
De hoofdexport blijft intact. Onder Import start je per document handmatig één lezing.
Codex is de standaard. OpenAI gebruikt OPENAI_API_KEY met maximaal 100.000 invoerbytes en 8.192 uitvoertokens.
Er is geen automatische overstap naar betaald gebruik. Herhalen van een geslaagde lezing slaat de modelstap over.
De tabellen tonen alle huidige en eerdere pogingen per document en de gedeelde records waarnaar ze verwijzen.
Een afgewezen of afgeschermde bron mag nooit naar het model. Gebruik voor een losse herbouw van de graph de proeftuin.
Zoekstappen gebruikt drie routes zonder vectoren. SQL, parameters en gemapte resultaten staan alleen in het antwoord
op de lokale aanvraag. De optionele Luna-aanroepen blijven zichtbaar zolang de pagina open is.

### Tijdelijk meekijken via thuiswifi

Start de drie lokale diensten. Voer op een vertrouwd thuisnetwerk bijvoorbeeld
`python3 tools/wifi.py 192.168.1.20/24` uit met het eigen wifi-adres en subnet van de Mac.
Open het getoonde adres op je telefoon en voer de tijdelijke code in. Sluit af met Ctrl+C.
Na twee uur stopt de toegang automatisch. De code wijzigt bij elke start.

De tijdelijke server op de wifi-interface geeft na aanmelding leesverzoeken, de lokale zoektests
en de publieke zoekopdracht door. Een publieke zoekopdracht kan de ingestelde OpenRouter-route gebruiken.
Import, aanpassingen en AI-beoordelingen blijven op de Mac. HTTP is onversleuteld en beheer bevat
interne gegevens. Gebruik dit uitsluitend op vertrouwde wifi, zonder port forwarding.
Controleer de toegestane routes met `python3 tools/test_wifi.py`.

## Proef 56 · Van onderwerp naar gebeurtenis

Open de [graph](http://localhost:8600/graph25.html) en zoek een bouwwerk.
De knoppen boven het netwerk openen gebeurtenissen met de bron en alle betrokken knopen.
Groen toont verbindingen tussen twee knopen, geel toont beweringen zonder zo'n lijn.
Bij een naamgroep kun je via *Vergelijk de vermeldingen* één afzonderlijke knoop beoordelen.
Een naamgroep is voorlopig. Controleer de oorspronkelijke documenten voor je koppelt.

- Gebruik op poort 8598 eerst `GET /api/trial/graph?q=Lentekerk` (fictieve naam),
  daarna `GET /api/trial/graph/groups/{id}`. In `neighborhood` delen deelnemers een
  claim-ID. Eén claim kan één of meer deelnemers hebben. Deelnemers houden hun eigen ID.
- De graphroute en de beheerpagina gebruiken `SubjectIndex` op de laatst opgebouwde graph.
  De zoekroute herkent bouw, opening en restauratie voor een beperkte lijst bouwwerken.
  Vergelijk in [Meten](http://localhost:8600/meten.html?mode=graph) een naam met een bouwvraag.
  De reden per treffer laat de extra punten zien. Bij een vraag met alleen het onderwerp
  (eventueel met woorden als ‘geschiedenis’) krijgen volledige namen 0,25 extra.
- `candidateDocumentIds` geeft mogelijke overeenkomsten voor straten, kerken en kastelen
  met dezelfde zoeknaam, hetzelfde type en één overeenkomende plaats via R027.
  Deze suggesties leveren geen extra bewijs. Een afwijzing blokkeert de automatische suggesties
  voor betrokken knopen. Bevestigde koppelingen volgen de bestaande beheerroute.
- Test met `mvn clean verify` en de aparte testdatabases zoals boven beschreven.
  Herhaal de graphmeting met dezelfde lokale set van 160 vragen, dezelfde archiefstand,
  zonder tijdelijke identiteitskoppelingen. Tel per vraag maximaal één succes per grens.
  Zie [de meetuitkomsten](docs/proef56.html).

## Proef 57 · Identiteiten in een tijdelijke graph

[Resultaten en beperkingen](docs/proef57.html). De kopie gebruikt de 2.465 lokale proefdocumenten.
De identiteit van iedere bronvermelding blijft in de actieve database intact. De bestanden in
`prive/p57` horen bij deze momentopname en bevatten bronmateriaal. Houd ze lokaal.

- Open `prive/p57/identiteiten.html` rechtstreeks op de laptop. Zoek een naam en vergelijk
  de fragmenten. De links naar bronnen, claims en knopen gebruiken de applicatie op localhost.
  Bij de status ‘Dubbel gesteund’ heeft hetzelfde model twee keer ingestemd.
- Herbouw de viewer met `python3 tools/identities/render.py` vanuit het lokale `groepen.json`.
- Herhaal de telling met `python3 tools/identities/score.py prive/p57 baseline pilot full canonical`.
  Elke variant gebruikt de volgorde van `cases`. Een regel bevat de duur van de rangschikking
  in milliseconden en een lijst treffers met document-ID en gerelateerde documenten.
  De directe score telt per vraag maximaal één verwachte bron. Een extra document telt
  alleen buiten de gekozen top. Een extra treffer telt alleen als de directe lijst niets vond.
- Vergelijk het vervangen van de laatste plekken via `python3 tools/identities/shortlist.py prive/p57`.
  Het bestand `rows` bevat de bronfragmenten per knoop. `full.extra` bevat per vraagnummer en
  extra document het type, de namen en de fragmenten. De methode telt per overlappend woord
  de logaritme van (aantal knopen + 1) gedeeld door (knopen met dit woord + 1).
- Controleer de hulpmiddelen met `python3 -m unittest discover -s tools/identities`.
  Deze bewerkingen werken offline en wijzigen de database niet. Bij een gewijzigde bron of
  graph horen nieuwe metingen. Gebruik de lokale koppelingen nooit blind op een nieuwere versie.

## Proef 58 · Directe antwoorden

[Vergelijking op 100 vragen](docs/proef58.html). De proef leest de bestaande graph en vergelijkt
losse feiten, gecombineerde feiten, bewijsfragmenten en de volledige eerste bron. De lokale
beoordeling in `prive/p58/vragen.html` bevat echte bronteksten en blijft buiten Git.
De experimentele selecties zijn niet geactiveerd in de zoekserver.

## Proef 59 · Deelnemers, zoeken en optionele artikelen

[Resultaten en beperkingen](docs/proef59.html). Kies bij een bestaande proefdatabase in de
[graphviewer](http://localhost:8600/graph25.html) **Graph opnieuw opbouwen**. Dit kan ook
via `POST /api/trial/graph/rebuild` met `X-HKH: local` op de beheer-API. Bij een onvolledige
groep krijgt elke betrouwbare deelnemer een vindplaats in graph.fact. Er ontstaat geen
verbinding tussen de overgebleven deelnemers. De graphzoekactie weegt zeldzame woorden
per document en toont de bonus in de toelichting.

Stel bijvoorbeeld de fictieve vraag ‘Wanneer is de Lentekerk gebouwd?’ op de
[zoekpagina](http://localhost:8600/publiek/index.html). Controleer de citaten bij
verschillende dateringen. Het bericht `dates` bevat aangetroffen passages. Het zijn geen
onafhankelijke bevestigingen. Voor een uitgebreider artikel stuurt de browser de originele
`text` en de sleutel uit `more` als `continuation` naar hetzelfde stream-endpoint.
De server bewaart selecties op schijf. De sleutel is maximaal 24 uur bruikbaar.
Bij `expired` is een nieuwe zoekactie nodig. De vervolgaanroep gebruikt geen nieuwe
vraaganalyse of vraagvector. Het artikel gebruikt de eerder geselecteerde documentversies
en bevestigde feiten. De browser telt de kosten van beide stappen bij elkaar op.

### Proef 60 · woordzoeken en rangschikking

De zoekserver en actief beheer gebruiken BM25 op actuele openbare velden. De eerste vraag
bouwt een register in het geheugen. Bij een andere lijst van document-ID’s of rijversies
wordt dit vervangen. Bekijk in de zoekstappen de gevonden woorden en de bijdrage per route.
[Vergelijking en beperkingen op 160 vragen](docs/proef60.html).

### Proef 61 · gerichte graphvragen

Kies in de lokale bronviewer een openbaar bidprentje met een partner en een overlijdensdatum.
Stel in de publieke zoekpagina de vraag “Wanneer overleed de partner van Noor Vos?” met
de volledige naam van de partner uit dat document. De gewone zoekpagina gebruikt OpenRouter
voor de vervolgcontrole. Voor een offline test van de paden en foutgevallen volstaat
`mvn -pl zoekserver -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=GraphPathTest test`. Bekijk in beheer de relaties R012 en
G164 en controleer of dezelfde persoon de twee stappen verbindt. Bij twee exacte
bronnen geeft de gerichte functie geen voorstel. [Metingen en grenzen](docs/proef61.html).

### Een artikel aanpassen

Kies onder een gecontroleerd artikel **Artikel aanpassen**. De browser bewaart de eerdere
versies zolang deze vraag openstaat. Dezelfde invoer werkt voor tekst en beeld.
Wijzigingen sturen de oorspronkelijke vraag, de tijdelijke versiesleutel en de wijzigingswens
naar dezelfde streamingroute. De server herleest dezelfde openbare documentversies, controleert
nieuwe citaten en laat het concept nakijken. Een verlopen versie start geen nieuwe zoekactie.
Test de redactie offline met `mvn -pl zoekserver -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=ArticleTest test`.

### Foto’s en wijzigingslog in de zoekpagina

Open lokaal `/publiek/index.html`. Na de controle vergelijkt de browser elke alinea
met de titels en feiten van geladen beeldbankfoto’s. Een geciteerde foto krijgt voorrang.
Het maximum is het aantal alinea’s gedeeld door drie, naar boven afgerond, tot vijf.
Er blijft een alinea tussen foto’s. Expliciet meer foto’s vragen kan die grenzen verruimen.
De browser beoordeelt tekst en bronverwijzingen, geen pixels. Test met
`node --test web/src/test/fotos.test.cjs`.

Na redactie zie je de uitkomst per deelwens. De tekstcontrole vergelijkt de oude en
de definitieve alinea’s. Een gemelde toevoeging moet letterlijk in de gewijzigde
tekst staan. De browser telt de werkelijk geplaatste of verwijderde foto’s.
**Bekijk deze wijziging in het wijzigingslog** opent meteen het juiste verzoek.
Het log toont maximaal twintig verzoeken voor het huidige artikel, inclusief
gewijzigde passages en controlebeslissingen. Een nieuwe zoekopdracht begint met
een leeg log, ook bij dezelfde vraag. De tijdelijke serveropslag voor herstel staat hier los van.
Bij een lijst vraagt de pagina om losse punten met bewijs uit de bestaande selectie.
Ontbreekt een herkenbare opsomming, dan blijft de vorige versie staan.

Open `/graph25.html` en zoek een naam. Klik een groene buur aan om het netwerk
rond die naam en dat type te openen. Ga met de browser terug naar het vorige netwerk.
Een oranje kaart toont de hele bewering en de bron. Gelijke namen in dit overzicht
zijn geen bevestigde koppeling tussen documenten.

### Automatische locatiekoppelingen

Bij een handmatige `POST /api/trial/graph/rebuild` leest graph via `LocationIndex`
de openbare locatievelden in één keer. Een identieke weg, plein of wijk moet in
het eigen veld staan en dezelfde plaats hebben. Een begraafplaats vereist een
uitgeschreven rustplaats met plaatsnaam. De laagste entiteit-ID met voldoende
bewijs is de gezamenlijke knoop. Dubbele vermeldingen binnen een document en
redactionele keuzes blokkeren automatische verwerking van die naamgroep.
Herbouw herberekent de koppelingen. Geen planning of betaalde modelaanroep.

Controleer in de tabelviewer `graph.match` met `decided_by=locatie` en `active=true`.
De reden blijft bij de toewijzing staan. Een gekoppelde bron levert context en
is op zichzelf geen bevestiging van een bewering. Test met
`HKH_TRIAL_GRAPH_TEST=true mvn clean verify` op de aparte lokale testdatabase.
Zie [proef 62](docs/proef62.html).

Bij artikelwijzigingen zoekt de server aanvullend met onderwerp en redactiewens.
Per tekstwens zoekt hij daarnaast met een eigen trefwoord in de eerste honderd
openbare treffers. Hij wisselt de wensen af bij het aanvullen van de selectie.
Bij clubs met een jaartal kan een afkorting met punten binnen 200 tekens
van het trefwoord ook een bron opleveren. De redactie controleert het verband
in het document. Dit verandert geen identiteiten in de graph.
Eerdere bronnummers blijven gelijk. Maximaal zes extra hele documenten per
wijziging passen binnen 160.000 tekens aan bronvelden. Alleen een geslaagde
bewerking krijgt een nieuwe versie met de uitgebreide selectie. De kosten van
de extra zoekvector tellen mee. Na controle keert de browser terug naar het artikelbegin.

Probeer bij een clubartikel bijvoorbeeld “Voeg foto’s uit de beginjaren toe,
vertel meer over de wedstrijd tegen Lentewind en over het bestuur”.
De beeldselectie neemt de vroegste eenduidig gedateerde treffers uit de
beeldbank en kijkt tot tien jaar na de eerste foto. Controleer in het
wijzigingslog per onderdeel de toegevoegde informatie en vergelijk de alinea
met de gekoppelde bronnen. Iedere tekstwens houdt haar nummer bij hervatting.
Een ontbrekend oordeel blijft zichtbaar als ‘Niet aangetoond’.

### Broncontrole hervatten

Bij een artikel of een tekstwijziging controleert de zoekserver maximaal vijf alinea’s per aanroep.
Elke groep krijgt de bronvelden en feiten met de oorspronkelijke nummers. Als een antwoord
afbreekt, vraagt de server één keer alleen de ontbrekende oordelen van die groep op.
Blijft een oordeel uit, dan levert de stream een `resume`-sleutel. Stuur dezelfde vraag met
deze `continuation` zonder `adjustment` naar `POST /api/search/stream`. De webpagina doet dit
via **Controle hervatten**. De sleutel verwijst naar de tijdelijke versie op schijf en
vervalt uiterlijk na 24 uur. Een verlopen bronversie kan eerder een nieuwe zoekactie nodig maken. De controle gebruikt opnieuw modeltokens per groep.
Test dit zonder provider via `mvn -pl zoekserver -am test -Dtest=ArticleTest -Dsurefire.failIfNoSpecifiedTests=false`.

[Proef 63](docs/proef63.html) vergelijkt een geïsoleerde simulatie met de bestaande graph.
De beoordelingen van het model zijn geen redactionele beslissingen.

[Proef 64](docs/proef64.html) vergelijkt twee schrijfrondes op 30 vragen. De broncontrole krijgt de omliggende tekst en relevante openbare velden mee. Een gemengd redactieverzoek kan tekst uitbreiden en gericht extra foto’s uit de beeldbank selecteren.

### Een gesprek voeren en onderbroken werk hervatten

Onder het artikel staat **Gesprek over dit artikel**. Vraag bijvoorbeeld “Klopt het dat de zaal in mei opende?”.
De server leest de huidige versie, maximaal twaalf eerdere beurten en de oorspronkelijke bronnen.
Hij zoekt maximaal zes aanvullende documenten. Per uitspraak moet het citaat in een bronveld voorkomen
en moet een tweede modelaanroep de uitspraak goedkeuren. Dit blijft een AI-beoordeling.
De chat houdt een eigen vervolgsleutel bij. Na een tekstwijziging begint de context bij de nieuwe versie.

Gebruik voor elke actie een nieuwe willekeurige UUID in het veld `job` van `POST /api/search/stream`.
Dezelfde invoer met dezelfde UUID volgt de bestaande actie opnieuw vanaf het begin.
Stuur bij een artikelversie de sleutel in `continuation` en kies één van `adjustment` of `chat`.
De browser bewaart de lopende reeks opdrachten in sessionStorage en onderdrukt eerder getoonde berichten.
Bij gewijzigde berichtvolgorde herlaadt hij de pagina en speelt de reeks opnieuw af.

De zoekserver schrijft tijdelijke bestanden onder `HKH_SESSION_DIR` (standaard `~/.hkh/search-sessions`).
Gebruik een eigen blijvende map buiten de webroot, alleen leesbaar voor het account van die ene zoekserver.
De map bevat vragen, zoekresultaten, modelantwoorden en artikelen. De sleutels verlopen na 24 uur.
Opruimen gebeurt bij opstarten en elk uur. De archiefdatabase blijft alleen-lezen.
Bij opstarten hervat de server onafgeronde aanvragen met maximaal twee werkers.
Een afgebroken modelaanroep kan opnieuw kosten veroorzaken. De prijsweergave kan zulke kosten missen.
Gebruik geen gedeelde map voor meerdere serverprocessen.

Controleer zonder betaalde modelaanroepen met `mvn clean verify` en `node --test web/src/test/*.cjs`.
`SessionTest` heropent een opgeslagen aanvraag en controleert het hergebruik van modelantwoorden.
De browsertest voor de stream simuleert een afgebroken antwoord en controleert de UUID en berichtvolgorde.

### Dagronde en zoekproef 66

De eerste import gebruikt een vaste selectie. Start de beheerapp voor volgende rondes met
`--hkh.daily.sources=zcbs-archief` op de lokale importdatabase. Nadat de eerste import klaar is,
leest `python3 tools/full_archive.py --daily` beide exports en alle aanwezige OCR opnieuw.
Alleen gewijzigde invoer krijgt een nieuwe versie. Flyway V13 verwijdert binnen de transactie
de feiten van de vorige versie, inclusief gekoppelde controles en graphverwijzingen.
Bronversies, modelhistorie en vervangen samenvattingen blijven lokaal. De bewaker controleert
het abonnement en bouwt na de wijzigingen de graph eenmaal op. Herhaal na uitval dezelfde
opdracht. Er is geen planning actief. Voeg uitsluitend na een budgetafspraak `--vectors` toe
om de ontbrekende vectoren via OpenRouter te maken.

Zie de [zoekgids](http://127.0.0.1:8876/?zoeken=1#grenzen) voor de standaardroute en de
[importgids](http://127.0.0.1:8876/#dagelijks) voor de dagronde. De zoekgebruiker heeft ook
leesrechten nodig op summary.run, summary.summary, extraction.run en extraction.claim.

### Proef 67 · vaste velden van bidprentjes

Vergelijk de zes vaste feitsoorten met de gekozen lezingen in de lokale importdatabase.
De test leest de oorspronkelijke openbare modelinvoer. Hij wijzigt geen records en doet geen modelaanroepen.
Voer dit vanaf de projectroot uit met Java 21 en een draaiende lokale database.
De tijdelijke invoer bevat persoonsgegevens en wordt bij het verlaten van de subshell verwijderd.

```sh
(
  set -eu
  umask 077
  input=$(mktemp)
  trap 'rm -f "$input"' EXIT
  docker compose exec -T database psql -XAtq -v ON_ERROR_STOP=1 -U proeftuin -d hkh_full <tools/bidprent67.sql >"$input"
  HKH_BIDPRENT_INPUT="$input" mvn -B -pl beheer -am test -Dtest=MemorialComparisonTest -Dsurefire.failIfNoSpecifiedTests=false
)
```

De regel `proef67` bevat alleen totalen. Een overeenkomst zegt dat de ingevulde kernwaarden bij
deelnemers en waarden van één bewering terugkomen. De test controleert geen rolrichting,
historische juistheid, volledigheid van de vrije tekst of identiteiten tussen documenten.
