# Overdracht voor Claude en Codex • volledige archiefverwerking

## Actuele route sinds V12

De import is voor onderhoud stilgezet na 8.082 van 20.158 publieke documenten.
Dit is een meetpunt. Vraag de actuele stand op via [readings](http://127.0.0.1:8875/api/trial/readings).
De herstelkopie staat lokaal in prive/full/pre-ingestion-8082.dump. De testdatabase
hkh_review8082 bevat ook fictieve documenten. Gebruik deze nooit als bron voor de import.

De [importgids](http://127.0.0.1:8876/) volgt de geïnstalleerde code. Gebruik de
[wachtrij](http://127.0.0.1:8876/?table=ingestion.job) voor de actuele versies.
ArchivePlan beslist per groep op basis van de ruimte boven 40% reserve.
De Mac-bewaker meet het verbruik, vraagt via readings/advance één groep en controleert
gekozen resultaten inclusief de verwijzing vanuit summary.run. Gebruik geen losse groepsstart
naast deze bewaker. Bij onleesbare limieten tijdens de groep pauzeert hij.
De reguliere route blijft één document per opdracht met 14 lezers via het abonnement.
Geen bundels, geen API. Nieuwe lezingen gebruiken archive-1. De app herleest
oude resultaten niet vanwege alleen een promptwijziging. De teller attempts begint bij V12.
Na een crash herstelt de app RUNNING uit gekozen lezingen. Controleer REVIEW en de
[modelpogingen](http://127.0.0.1:8876/?calls=1) voordat je handmatig herstart.
Vervang een draaiend jar-bestand altijd met een nieuwe bestandsnaam en een atomaire
hernoeming. Herstart daarna de server. Houd het pauzebestand aan tot de controles slagen.


**Stand op 28 december 2026. De import is klaar. De feitextractie loopt.** Haal altijd de actuele stand op. De huidige zoeksite gebruikt nog de aparte 10%-selectie.

## Begin met deze vier controles

Werk op de Mac vanuit de map `hkh-zoekproeftuin`. Lees eerst de afspraken in [AGENTS.md](AGENTS.md) en [ARTIKELEN.md](ARTIKELEN.md). De oude [overdracht](POC-OVERDRACHT.md) geeft historische achtergrond.

```sh
git status -sb
launchctl list nl.hkh.full.server
launchctl list nl.hkh.full.watch
python3 tools/full_archive.py
```

Ook zonder Codex-login kun je de [voortgang via REST](http://127.0.0.1:8875/api/trial/readings) bekijken. Alleen de Mac kan deze poort bereiken. De status bevat het totaal en de aantallen per collectie. Een geladen launchd-taak zonder PID draait niet. Kijk bij twijfel naar de laatste tijdstempels.

```sh
tail -n 8 prive/full/progress.log
tail -n 8 prive/full/watch.err
grep -E 'stap=(lezing|deellezing|codex_exit|codex_gepauzeerd)' prive/full/server.log | tail -n 8
```

**Start geen tweede verwerking.** Bij RUNNING werkt de server al. Bij PAUSED kan de bewaker bezig zijn met een controle of wachten op de limiet. Controleer PID, progress.log, watch.err en het bestand `prive/full/pause`. De server en de bewaker zijn twee afzonderlijke processen. Een open chat is niet vereist. De huidige launchd-taken zijn alleen voor deze inlogsessie. Na uitloggen of een herstart kan handmatig hervatten nodig zijn.

## Wat Robbert wil

Verwerk alle zeven collecties met volledige openbare metadata en OCR. Gebruik alleen de ingelogde Codex CLI met het ChatGPT-abonnement. Claude mag de applicatie beheren en controleren. Wissel niet zelfstandig van modelroute of account. Start geen betaalde API, embeddings of andere bulkproef. Bij ontbrekende login wachten. Gebruik geen opgeslagen credentials in andere agents. Werk uitsluitend op de lokale kopie. Geen productiewijzigingen.

De graph is bedoeld voor snel zoeken en een voorlopig antwoord. Controleer uiteindelijke artikelen altijd tegen originele bronnen. Test de zoekkwaliteit en prestaties later op de volledige selectie. Laat de huidige zoekomgeving intussen intact.

## Wat waar staat

| Onderdeel | Locatie of betekenis |
|---|---|
| Origineel | `zcbs-archief/` met hoofdexports, updates en OCR. Laat deze bestanden intact |
| Bevroren invoer | `prive/full/invoer/` van 27 december. Wijzig deze niet tijdens de verwerking |
| Oude selectie | `zcbs-proeftuin/`, database `hkh_trial25`, beheerpoort 8598, zoekserver 8599, web 8600 |
| Nieuwe selectie | Lokale Docker Compose-service `database`, PostgreSQL op 127.0.0.1 poort 54330, database `hkh_full`, trial-app op 8875 |
| Herstelpunt | `prive/full/baseline.dump` bevat de 10% vóór uitbreiding. Terugzetten over hkh_full zou voortgang wissen |
| Actieve build | `prive/full/full.jar`. Een Maven-build vervangt deze kopie niet |
| Lokaal beheer | `prive/full/server`, `exec`, `watch` en `watch.plist` zijn lokale startbestanden op de Mac |
| Voortgang | PostgreSQL is leidend. `prive/full/verified` bevat alleen het laatste gecontroleerde run-ID. `limits.jsonl` bevat metingen van het abonnement |
| Controlecode | [full_archive.py](tools/full_archive.py) regelt groepen en controles via REST en alleen-lezen SQL. [check_trial.py](tools/check_trial.py) wijst los uitgevoerd naar de oude 10% |

Lokale bestanden, broninhoud, volledige prompts, logs en exports blijven buiten Git. Deze overdracht bevat alleen technische informatie en totalen.

## Beginstand en telregels

| Collectie | Lokaal geïmporteerd | Toegestaan voor extractie | Al gelezen bij aanvang |
|---|---:|---:|---:|
| archief | 2.043 | 1.880 | 204 |
| artikelen | 536 | 499 | 54 |
| beeldbank | 12.135 | 11.352 | 1.214 |
| bidprent | 1.342 | 1.341 | 134 |
| library | 1.662 | 1.568 | 166 |
| objecten | 1.733 | 707 | 173 |
| transcripties | 5.197 | 2.811 | 520 |
| **Totaal** | **24.648** | **20.158** | **2.465** |

De eerste import voegde 22.183 records toe. De onafhankelijke vergelijking van exportkoppen, laatste regels, tekst en checksums met PostgreSQL is geslaagd. Herhaal deze controle met `python3 tools/check_full_sources.py` zolang de invoer bevroren is. De herhaling gaf 24.648 ongewijzigd, 0 gewijzigd, 0 overgeslagen. Er zijn 7.635 passende OCR-bestanden. Voor 34 losse OCR-bestanden ontbreekt een eenduidige exportsleutel. Niet raden. Van de bronnen vallen er 4.316 buiten het publicatiecriterium en nog eens 174 onder het filter voor webadressen of een apenstaartje. Laat die filters staan. Het werkdoel is 17.693 extra openbare documenten.

Alle 2.465 bestaande documenten zijn behouden. De oorspronkelijke invoer van alle 21.760 publieke velden en 42.968 bewaarde fragmenten is gecontroleerd. Van 12.863 oudere claims hebben 501 onvolledig of ontbrekend bewijs. Die staan op ‘te beoordelen’. De oudere selectie bevat drie promptversies. Er is geen algemene herextractie uitgevoerd.

## Controlepunt na de eerste honderd nieuwe bronnen

Op 27 december om 16.46 uur waren 2.565 documenten gekozen. De honderd nieuwe documenten leverden 710 claims op, waarvan 680 met volledig gelokaliseerd bewijs. Alle 45.221 bewaarde fragmenten van de totale selectie zijn gecontroleerd. De groep gebruikte 2.039.762 invoertokens en 149.305 uitvoertokens via het abonnement. Het account meldde bij hervatting 32% weekverbruik. De app is na de groep herstart met de correctie voor bidprentjes. De bewaker startte de volgende groep met zeven lezers. Gebruik voor verdere voortgang de live controles bovenaan.

## Werking en kwaliteitsbewaking

1. De bronmodule neemt per collectie en nummer de recentste regel uit hoofdbestand en updates. Bij gelijke tijd wint de laatste update. De hashes van metadata en OCR bepalen de versie. Herhaalde invoer is veilig. Oudere metadata of onverwacht verdwenen OCR verschijnt als `skipped` of HTTP 409 bij losse invoer. Controleer zulke gevallen. Verwijdering uit een bestand is geen automatische intrekking.
2. De app kiest standaard zeven lezers. Met veertien lezers starten er twee per collectie. Elke lezer begint bij een eigen collectie en helpt daarna de langste rij. De route is Codex met Terra. Een gekozen lezing plus samenvatting en compressed text worden transactioneel bewaard. Een geslaagde documentversie wordt bij hervatten overgeslagen.
3. De eerste nieuwe bron en de proef met zeven parallelle lezers waren succesvol. Daarna volgden 92 documenten om de eerste honderd te bereiken. De bewaker vraagt vervolgens maximaal 100 per groep aan. Technische afkeur kan een nieuwe poging krijgen. Bij een CLI-storing, kwaliteitsfout of uitblijvende voortgang eerst de oorzaak onderzoeken.
4. De bewaker controleert na de groep de publieke invoer, samenvattingen, letterlijke UTF-16-tekstposities, aanwezigheid van deelnemers en de markering van claims zonder volledig bewijs. Bij minstens 100 claims en minder dan 80% volledig bewijs stopt hij voor onderzoek. Dit is een lokale alarmgrens. Letterlijk bewijs garandeert geen historische juistheid. Bekijk bij 25%, 50%, 75% en afronding ook steekproeven uit de zeven collecties. Let op verwisselde personen, onjuiste rollen, weggevallen jaartallen, anekdotes en te korte compressed text.
5. Bij OCR boven 100.000 tekens gebruikt Codex overlappende delen met alle publieke metadata. De grootste transcriptie vraagt 29 delen. Een tussenstand is een gepauzeerde run met melding `Codex tussenstand`. De volgende poging hergebruikt geldige delen. De uiteindelijke lezing controleert citaten tegen het hele document. Getest met nagebootste antwoorden. Verifieer de echte eindrun afzonderlijk.
6. Nieuwe `mention_count`-waarden zijn een ondergrens uit letterlijke naamvermeldingen in uniek gelokaliseerde bewijsfragmenten. NULL betekent onbekend. Oude tellingen blijven ongewijzigd. Na de eerste honderd nieuwe documenten is een correctie geactiveerd voor bidprentjes met dezelfde geboorte- en overlijdensplaats. Alleen een passende gebeurteniscode én een letterlijk bewezen datum uit het juiste veld lossen de dubbelzinnigheid op. Bestaande beoordelingen blijven behouden. Controleer bij beoordeling ook de reden en alle deelnemende entiteiten.
7. Na DONE voert de bewaker een volledige controle uit en vraagt hij een graph-herbouw aan op 8875. Controleer in progress.log zowel `final` als `graph=rebuilt`. Controleer daarna zelf de graph. Er is geen automatische omschakeling van de zoeksite en geen uitbreiding van de vectorindex.

## Resterende collecties vanaf 28 december 2026

Artikelen, Archief en Objecten zijn klaar. Startstand 7.802 van 20.158.
Verwerk Beeldbank, Bibliotheek, Bidprentjes en Transcripties afzonderlijk per
document met maximaal 14 lezers. De selectiefile `prive/full/collection`
is opzijgezet zodat alle resterende collecties de wachtrij delen.
Bij 60% gemeten verbruik stopt de bewaker met een reserve van 40%.
Laat de pauzemarkering dan staan. Geen automatische hervatting of bundelproef.

Bij de omschakeling waren 241 van de 499 artikelen verwerkt en 633 van de
1.880 archiefstukken. Bij de start met 14 lezers op Java 21 bleef de
databasepool wachten. De lokale startregel in `prive/full/server` gebruikt
daarom `-Djdk.virtualThreadScheduler.parallelism=32`. Controleer na opstarten
zowel de REST-status als de groei van het aantal verwerkte artikelen.

## Bundelproef

De eerste bundelproef bij foto's verloor te veel beweringen. De taken pilot,
guided en follow en de extra proefserver zijn uitgeschakeld.

De onderstaande beschrijving is alleen bedoeld om de proef te begrijpen.
Start geen bundelverwerking zonder nieuw besluit.

- Bekijk `prive/full/pilot.log` en `prive/full/bundles/<collectie>/scores.json`.
  Het bestand bevat per variant de metingen. De tijd per document omvat de
  gemeten individuele tijden voor bronnen die een herlezing zouden vereisen.
  De ideale uren zijn resterend aantal maal seconden gedeeld door 14 en 3600.
  Wachttijd tussen groepen en kwaliteitscontroles komen erbij.
- De proef vergelijkt 5, 10 en 20 documenten. Bij onvoldoende kwaliteit volgen
  5 en 2 met expliciete controle per ID en eventueel een aparte proef op korte
  records. Iedere invoer blijft volledig. Een pilotresultaat met dezelfde ID's en
  instelling wordt uit de lokale map hergebruikt. Verplaats die map bij een
  gewijzigde prompt of populatie eerst naar een aparte lokale bewaarmap.
- De keuze vereist minimaal 85% direct bruikbaar, 90% van het aantal claims
  op die bronnen, volledig gelokaliseerde claimcitaten, 80% naamwoorddekking,
  70% woorddekking in de compacte tekst en 50% in de samenvatting. Het zijn
  technische indicatoren, geen inhoudelijke factcheck. De relatieve kosten
  wegen uitvoer vijfmaal zo zwaar als invoer en rekenen zonder cachekorting.
- `follow` controleert de eindstatus van de eerste selectie en wacht op de
  proeven als deze taak weer wordt ingesteld. Zie `prive/full/bundle.log` en `prive/full/bundle.err`. De opdracht
  `python3 tools/bundle_trial.py --run` controleert ook zelf de actuele aantallen,
  het slot, de pauzemarkering en het abonnement. Bij geen geschikte variant
  blijft de betreffende collectie staan. Resultaten worden per document
  gevalideerd en opgeslagen. Een afgekeurde bron gaat los terug naar de lezer.
  Controleer per groep de deelnemers, bewijsplaatsen en volledige invoer.
  Bij hervatten worden gekozen documentversies overgeslagen.
- Gebruik voor een handmatige stop `touch prive/full/pause`. Laat lopende
  aanroepen uitlopen. De status van /readings alleen toont geen losse
  bundelaanroepen. Controleer ook de taken en logs. Bij tijdelijk falen
  van een taak eerst de oorzaak onderzoeken en nooit dezelfde taak dubbel starten.

## Aantal parallelle lezers

De bewaker leest vóór elke nieuwe groep `prive/full/readers.json`. Zonder bestand
starten zeven lezers. Met `{"readers":14}` starten er veertien. Een optioneel veld
`until` met Unix-tijd in seconden laat de instelling automatisch terugvallen naar
zeven bij de eerste groep na dat tijdstip. Een lopende groep maakt haar werk af.
Controleer de regel met `readers` in progress.log en `stap=lezers_starten` in server.log.
Tegen het einde van een groep zijn er tijdelijk minder actieve lezers.

Op 27 december 2026 is de lopende import op 14 lezers gezet zonder eindtijd.
In twee meetperioden van een halfuur verwerkten 7 lezers 365 documenten en
14 lezers 556 documenten. De documenten verschilden per periode. Controleer
het actuele tempo en het weekverbruik bij overdracht.

## Abonnement en stoppen

`usedPercent` is het verbruik. Trek het af van 100. `resetsAt` is Unix-tijd. Bekijk op de Mac met `date -r GETAL`. De eerste meting liet alleen een weekvenster zien. Na ten minste 200 extra documenten en twee procentpunten verschil geeft de bewaker een grove prognose voor het resterende werk. Ook ander accountgebruik telt mee. Bij 40% of minder resterend budget in een van de vensters schrijft de bewaker `prive/full/pause` en stopt hij de import. Ook tijdens een groep controleert hij ongeveer elke tien seconden. Lopende aanroepen kunnen nog verbruik opleveren. Na een reset is handmatig hervatten nodig. Bij een eerdere CLI-fout kan hij gestopt zijn. Controleer de echte toestand voordat je hervat.

Voor een bewuste pauze eerst de volgende groep blokkeren en daarna de huidige groep laten uitlopen.

```sh
touch prive/full/pause
curl -fsS -X POST -H 'X-HKH: local' http://127.0.0.1:8875/api/trial/readings/pause
```

Wacht totdat de status geen RUNNING meer is. Stop de server bij voorkeur pas daarna. De lokale bewaker gebruikt caffeinate tegen inactiviteit. Een dichtgeklapte laptop, uitloggen of stroomuitval kan de verwerking onderbreken.

## Veilig hervatten op dezelfde Mac

Controleer eerst de twee launchd-taken, de REST-status, de laatste logregels, Docker en de login. Bij een bewuste pauze eerst de wens van Robbert respecteren.

```sh
docker compose exec -T database psql -X -U proeftuin -d hkh_full -c 'BEGIN READ ONLY; SELECT current_database(),count(*) FROM source.record; ROLLBACK;'
codex login status
```

Bij een draaiende server sla je het starten van Java over. Bij een geladen taak zonder PID kun je `launchctl kickstart gui/$(id -u)/nl.hkh.full.server` gebruiken. Alleen als de taak ontbreekt én 8875 vrij is, start je de bestaande lokale serverkopie vanuit de repository.

```sh
launchctl submit -l nl.hkh.full.server -e "$PWD/prive/full/start.err" -- /bin/bash "$PWD/prive/full/exec" /bin/bash prive/full/server full
```

Controleer daarna opnieuw de REST-status en het totaal van 20.158. Start geen nieuwe import om een lezing te hervatten. Verwijder een eigen pauzemarkering pas als je wilt hervatten. Als de bewaker nog draait, wacht je. Als alleen de bewaker ontbreekt, kies één van de volgende opties.

- Taak geladen zonder PID na opgeloste storing. Gebruik `launchctl kickstart gui/$(id -u)/nl.hkh.full.watch`.
- Taak ontbreekt. Gebruik `launchctl bootstrap gui/$(id -u) "$PWD/prive/full/watch.plist"`.
- Geen lokale plist. Gebruik in een blijvende terminal `caffeinate -i python3 tools/full_archive.py --run`.

De bewaker kan aan een lopende groep koppelen. Een bestandsslot voorkomt een tweede bewaker. Bij een aanhoudende fout eerst die fout onderzoeken. Wijzig nooit handmatig de status van een mislukte lezing naar gekozen. Voor een onderbroken groep bouwt de app bij de volgende start de wachtrij opnieuw op. Na een technische fout kan een serverherstart nodig zijn om de foutstatus in het geheugen op te heffen.

## Technische verificatie

```sh
HKH_TRIAL_SOURCE_TEST=true HKH_TRIAL_GRAPH_TEST=true mvn clean verify
PYTHONPATH=tools python3 -m unittest test_full_archive
node --test web/src/test/*.cjs
```

De twee extra Maven-testprofielen gebruiken uitsluitend de aparte lokale databases hkh_trial_source_test en hkh_trial_graph_test. Behoud de actieve JAR buiten target. Controleer bij wijzigingen ook het hervatten van een onderbreking. Een nieuwe, betaalde API-route vereist een aparte afspraak.
