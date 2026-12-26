# Werkafspraken voor de HKH-zoekproeftuin

## Samenwerken

- Robbert bepaalt de onderzoeksvraag en beoordeelt het resultaat. Jij schrijft, test en documenteert de code. Leg in het Nederlands uit hoe een stap werkt en hoe Robbert die zelf kan onderzoeken.
- Werk per experiment met een concrete vraag, hypothese, kleine proef en meetbare uitkomst. Maak aannames en beperkingen zichtbaar. Bouw alleen de modules die de huidige stap nodig heeft.
- Commit afgerond werk altijd. Controleer eerst de diff en neem geen los werk van anderen mee. Bij wijzigingen aan GitHub Pages in `docs/` ook pushen naar de Pages-bron en de gepubliceerde pagina controleren. Push ander werk op verzoek.
- De repository is openbaar. Houd bronmateriaal, lokale exports, prompts met echte gegevens, kasboeken, logs en secrets buiten Git en Pages. Wijzig geen productiegegevens. Robbert heeft voor deze POC toestemming gegeven om openbare HKH-archiefteksten naar OpenAI en OpenRouter te sturen. Selecteer uitsluitend publieke tekstvelden. Houd beheervelden, interne opmerkingen en volledige ruwe exports lokaal. Bewaak het afgesproken budget, beperk de uitvoer, hergebruik eerdere antwoorden en rapporteer tokens en kosten. Start geen betaalde bulkproef zonder afgesproken limiet.

## Leesbaarheid is een oplevercriterium

- Maak voor iedere repository een interface met gedocumenteerde lees- en schrijfbewerkingen en een aparte implementatie. Houd SQL binnen de eigen module in de implementatie. Gebruik Kotlin-dataklassen voor de invoer en uitvoer. De workflow beschrijft de stappen zonder SQL.

- Schrijf eerst het contract. Iemand die alleen de interface en domeintypen leest moet de operatie kunnen gebruiken. Beschrijf in Nederlandse KDoc doel, invoer, resultaat, volgorde, eenheden, ontbrekende waarden, fouten en neveneffecten waar relevant. Voeg bij zoekgedrag een klein voorbeeld toe met de betekenis van de score.
- Gebruik precieze Engelse namen. Laat de hoofdmethodes de stappen in leesvolgorde tonen. Elke korte functie doet één herkenbaar ding. Splits lange ketens, geneste voorwaarden en verborgen bijwerkingen uit in benoemde stappen.
- Licht lastige keuzes, algoritmes en aannames toe bij de code. Houd SQL en gewichten inspecteerbaar. Gebruik aparte resourcebestanden voor prompts en een kleine eigen LlmClient zodra modelaanroepen nodig zijn. Maak alternatieven verwisselbaar waar we ze vergelijken.
- Beschrijf in de README hoe je de stap uitvoert, de data inspecteert en het resultaat controleert. Gebruik fictieve voorbeelden in tests en publieke documentatie.

## Spring Modulith

- Kotlin, JDK 21, Maven, Spring Boot 4, Spring Modulith, Jackson 3, Spring JDBC, Flyway en PostgreSQL met pgvector.
- Elk direct subpackage van `nl.vdzon.hkh.zoekproeftuin` is een functionele module. Alleen de applicatiestart staat erboven. De moduleroot bevat uitsluitend kleine publieke interfaces. Plaats dataklassen in een model-package per module. Gebruik model voor contracttypen, internal.model voor interne gegevens en api.model voor REST-berichten. Deel alleen noodzakelijke contracttypen via een expliciete NamedInterface zoals source::model.
- Zet implementaties, repositories, clients en configuratie standaard in `internal`. REST-controllers en hun request/response-DTO's horen in `api`. Vertaal aan de grens naar domeintypen. Gebruik alleen de publieke contracten van andere modules.
- Declareer per module expliciete `allowedDependencies` in `src/main/java/.../package-info.java`, zonder wildcards. Werk de verwachte modules en toegestane domeintypen bij in `ModulithArchitectureTest` en `ModuleApiConventionTest`. Bewaak ook de werkelijk gecompileerde metadata.
- Voeg tests toe voor gedrag en foutgevallen. Voer `mvn clean verify` uit en controleer database- en UI-wijzigingen ook met een lokale proef. Behoud de tag `module-3-baseline` als referentie.

## Modulegrenzen

- Houd de drie aanroeproutes apart. `openrouter` verzorgt alle aanroepen via OpenRouter, ook voor een OpenAI-model. `openai` verzorgt alle directe OpenAI-API-aanroepen, ook embeddings. `codex` verzorgt de lokale Codex CLI met ChatGPT-login via het abonnement. Elke route heeft een kleine publieke Kotlin-interface en een interne implementatie. Alleen de betreffende module kent de aanroeptechniek, authenticatie, providerfouten en verbruiksgegevens.
- De aanroepende module bepaalt de taak, prompt en inhoudelijke validatie. Selecteer de route expliciet. Begin de initiële verwerking via `codex`. Bij ontbrekende abonnementslogin of bereikte limiet pauzeren. Geen automatische overstap naar een betaalde API, aankoop van credits of reset.
- Elke module met opslag is eigenaar van haar eigen tabellen, views, migraties en lees- en schrijfoperaties. Gebruik bij een gedeelde PostgreSQL-database een eigen schema per eigenaar. Geen rechtstreekse queries, joins of repository-aanroepen over modulegrenzen. Laat de eigenaar resultaten via haar publieke interface leveren. De technische catalogus van `inspection` leest alleen structuurgegevens.
- Bied per module met opslag een publieke `search(query)` aan in een interface in de moduleroot. Gebruik eigen query- en resultaattypen in `model`. Documenteer filters, sortering, paginering, eventuele scores en het gedrag bij nul treffers. Ook een gecombineerde zoekdienst gaat uitsluitend via die contracten.
- Gebruik binnen zo'n module `internal.database` voor de repository-interfaces, `internal.database.impl` voor afzonderlijke implementaties met SQL en `internal.database.model` voor eventuele opslagtypen. Exporteer geen van deze packages als NamedInterface. De publieke zoekfunctie delegeert aan de eigen repository. Maak geen database uitsluitend om een externe dienst te kunnen aanroepen.
- Toets bij de implementatie de grenzen in de Modulith- en conventietests. Werk bij een schemawijziging de diagrammen op docs/databases.html bij via tools/schema.py. Houd de actuele code en voorstellen herkenbaar gescheiden.

## Historische antwoorden en artikelen

Gebruik de knowledge graph voor een snel, voorlopig antwoord en om bronnen te vinden. Benoem het voorlopige karakter. Lees voor elk definitief antwoord of artikel de oorspronkelijke bronpassages in context. Onderbouw iedere historische uitspraak met een herleidbare bronverwijzing. Als de graph afwijkt van de bron, volg dan de bron. Benoem onzekerheid of tegenspraak tussen bronnen.

Lees bij wijzigingen aan feitextractie, bewijsopslag, bronselectie en artikelgeneratie de [praktijkvraag over ADO’20](ARTIKELEN.md). Bewaar de mogelijkheid om naast bronnen met veel verschillende feiten ook een bron met één verrassend, goed onderbouwd detail te selecteren.

## Onderzoek en logging

- Lever bij iedere nieuwe opslagvorm meteen een manier om alle gegevens te bekijken en te bevragen. Houd SQL-voorbeelden, lokale tools en de graphviewer bruikbaar bij schemawijzigingen. Toon bij relaties richting, bron, bewijs en onzekerheid. Een afgeleide bewering is geen oorspronkelijke bron.
- Geef iedere query een ID dat terugkomt in de response en alle stappen. Log bewerking, doorlopen stappen, aantallen, duur en fouttype. Draag de context expliciet over bij parallel werk. Toon bij zoekexperimenten per methode de kandidaten, scores, selectie en redenen in een lokale inspectieweergave.
- Log geen sleutels, persoonsgegevens, vrije zoektekst, broninhoud of ruwe modelberichten. Gebruik voor DEBUG alleen veilige SQL-sjablonen zonder ingevulde waarden. Maak volledige requests en responses waar toegestaan apart lokaal inspecteerbaar.

## GitHub Pages bij ieder experiment

- Werk bij elke nieuwe proef en bij elke uitkomst in dezelfde wijziging het onderzoekslogboek in `docs/index.html#experimenten` bij. Geef de proef een vast anker en vermeld status, vraag, hypothese, opzet en meetwaarden. Noteer na uitvoering ook datum, omvang, uitkomst, beperkingen, besluit en volgende stap. Leg ook mislukte proeven en uitblijvende verbeteringen vast.
- Actualiseer de voortgang en de link op Home en de betrokken onderdelen Brondata, Knowledge graph of Architectuur. Houd de historische vergelijking van module 3 apart. Publiceer alleen veilige samenvattingen en fictieve voorbeelden.
- Controleer navigatie, interacties en weergave op laptopformaat. Besteed geen tijd aan mobiele weergave. Commit en push naar `main` (Pages publiceert `/docs`). Controleer na de publicatie het nieuwe experiment op https://robbertvdzon.github.io/hkh-zoekproeftuin/ en geef de directe link aan Robbert.
