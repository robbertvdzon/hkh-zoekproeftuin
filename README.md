# HKH-zoekproeftuin

[Onderzoeksverslag](https://robbertvdzon.github.io/hkh-zoekproeftuin/) · [Experimenten](https://robbertvdzon.github.io/hkh-zoekproeftuin/#experimenten)

We onderzoeken stap voor stap hoe de Historische Kring Heemskerk bronnen en historische relaties doorzoekbaar kan maken. De Spring Modulith-app bevat bronimport, extractie, ontologiebeheer en database-inspectie. [DatabaseCatalog](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/DatabaseCatalog.kt) beschrijft wat je al kunt opvragen.

De [interactieve vergelijking](https://robbertvdzon.github.io/hkh-zoekproeftuin/#module-3) en [meetresultaten](ARCHITECTUUR.md) horen bij [module 3](https://github.com/robbertvdzon/hkh-zoekproeftuin/tree/module-3-baseline). De [overdracht](POC-OVERDRACHT.md) bevat de onderzoeksvragen. De oorspronkelijke graph blijft apart. De nieuwe app koppelt nog geen personen tussen bronnen.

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

Volg de aanvraag van [filter](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/QueryTraceFilter.kt) via [controller](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/DatabaseController.kt) naar [SQL](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/internal/PostgresDatabaseCatalog.kt). DEBUG toont ook de query. De laatste regel bevat de HTTP-status en totale duur in milliseconden. Maven clean verwijdert deze lokale logs.

Stop met Ctrl+C en `docker compose stop`. Het volume blijft bewaard.

## Bronnen en beweringen importeren

De webapp start geen extractie. Voer na het bouwen in de projectmap de gewenste stappen uit. Gebruik de zeven oorspronkelijke Windows-1252-bestanden in een lokale map buiten Git. De bestandsnamen en kolommen staan in [ExportLayout](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/source/internal/ExportLayout.kt).

```sh
# Alle records inlezen en de ingevulde geboorte- en overlijdensdatums beoordelen
tools/import --archive=bronmateriaal

# Optioneel, met de bestaande lokale module 3-container
tools/cache-analyses
tools/import --archive=bronmateriaal --analyses=prive/analyses.jsonl

# Optioneel, met een draaiende Ollama en lokaal model qwen3.5:9b-q4_K_M
tools/trial
tools/sql nieuw < tools/quality.sql
```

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
FROM extraction_run r JOIN claim c ON c.run_id = r.id WHERE c.id = 1;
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

## Proef 07 — een groeiende lijst met entiteittypen

Bekijk [de conceptlijst](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html)
of na het starten van de app [de lokale verwerking](http://127.0.0.1:8097/ontologie.html).
De Flyway-migratie maakt 51 typen en vijf voorgestelde synoniemen aan.
Alle tellingen beginnen op nul. Nieuwe afspraken verwerken we in een volgende migratie
met dezelfde ID’s en in de publieke lijst. De eerste versie van de app beheert één proef.

### Van concept naar verwerking

1. Beoordeel eerst de lijst en spreek het budget in USD af. Bij installatie is er geen
   wachtrij en kan de browser geen betaalde proef starten.
2. Alleen na goedkeuring plant `python3 tools/ontology/prepare.py --approved --usd BEDRAG`
   vanuit de projectroot de proef in. De lokale import en `prive/o4/sample.json`
   zijn nodig. Het script wisselt de zeven collecties af, sluit de eerdere 350 uit
   en zet de status op PAUSED. Met `--size` en `--interval` zijn omvang en
   controlefrequentie apart instelbaar. Beide zijn standaard 100.
3. Start één app met OPENAI_API_KEY in de omgeving. Klik lokaal op Starten.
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

### Controle en herstel

Open `tools/sql nieuw` voor de alleen-lezen lokale SQL-console. De lokale API
biedt `GET /api/ontology`, `/api/ontology/types/{id}` en `/api/ontology/calls/{id}`.
Het laatste adres bevat volledige berichten. Houd deze lokaal. Zoek het query_id
van de modelaanvraag op in `target/logs/zoekproeftuin.log`.

```sql
select id,parent,name,aliases,status,sources from ontology_counts order by id;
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

### Testen zonder provider

De integratietest draait uitsluitend in een aparte lokale testdatabase met fictieve
bronnen en modelantwoorden. Maak die database eenmalig en voer daarna de tests uit.

```sh
docker compose exec -T database createdb -U proeftuin ontology_test_07
HKH_TEST_DB=ontology_test_07 mvn clean verify
```

### Drie startlijsten beoordelen

De [entiteiten](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html#entiteiten),
[gebeurtenissen](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html#gebeurtenissen)
en [relaties](https://robbertvdzon.github.io/hkh-zoekproeftuin/startlijst.html#relaties)
hebben ieder een eigen tabblad. De laatste twee zijn concepten voor bespreking.
De lokale verwerking blijft beperkt tot entiteittypen.

De selectie in `docs/gebeurtenissen.js` en `docs/relaties.js` gebruikt de
inventarisatie en de indelingsvoorstellen uit proef 04–06. We behouden onderscheid
dat de beantwoording verandert, zoals koper en verkoper. Formuleringen van dezelfde
gebeurtenis staan bij elkaar. De rubrieken zijn navigatiehulp. Richtingen zijn
voorbeelden van het gewenste gebruik. Voor tellingen per formulering leest
`docs/boom.js` de bestaande geaggregeerde labels van Opus, Terra en Sol.
