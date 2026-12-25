# HKH-zoekproeftuin

[Onderzoeksverslag](https://robbertvdzon.github.io/hkh-zoekproeftuin/) · [Experimenten](https://robbertvdzon.github.io/hkh-zoekproeftuin/#experimenten)

We onderzoeken stap voor stap hoe de Historische Kring Heemskerk bronnen en historische relaties doorzoekbaar kan maken. De nieuwe Spring Modulith-app begint met één module. [DatabaseCatalog](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/DatabaseCatalog.kt) beschrijft wat je al kunt opvragen.

De [interactieve vergelijking](https://robbertvdzon.github.io/hkh-zoekproeftuin/#module-3) en [meetresultaten](ARCHITECTUUR.md) horen bij [module 3](https://github.com/robbertvdzon/hkh-zoekproeftuin/tree/module-3-baseline). De [overdracht](POC-OVERDRACHT.md) bevat de onderzoeksvragen. De nieuwe database begint leeg, met pgvector en de migratiehistorie. Er zijn nog geen zoekalgoritmes of modelaanroepen in de nieuwe app.

## Starten

Gebruik JDK 21, Maven en Docker Compose. De tests werken zonder draaiende database.

```sh
mvn clean verify
docker compose up -d --wait
java -jar target/hkh-zoekproeftuin-0.0.1-SNAPSHOT.jar --logging.level.nl.vdzon.hkh.zoekproeftuin=DEBUG
```

Open [de tabelcatalogus](http://127.0.0.1:8097/api/inspection/tables) of voer in een tweede terminal de volgende opdracht uit.

```sh
curl -i http://127.0.0.1:8097/api/inspection/tables
```

Bij de eerste start zie je `[{"schema":"public","name":"flyway_schema_history"}]`. Kopieer de waarde van de responseheader `X-Query-Id` en zoek die terug in het log.

```sh
grep -F 'query=PLAK-HIER-HET-ID' target/logs/zoekproeftuin.log
```

Volg de aanvraag van [filter](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/QueryTraceFilter.kt) via [controller](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/api/DatabaseController.kt) naar [SQL](src/main/kotlin/nl/vdzon/hkh/zoekproeftuin/inspection/internal/PostgresDatabaseCatalog.kt). DEBUG toont ook de query. De laatste regel bevat de HTTP-status en totale duur in milliseconden. Maven clean verwijdert deze lokale logs.

Stop met Ctrl+C en `docker compose stop`. Het volume blijft bewaard.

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
