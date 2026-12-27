# Van een historische vraag naar een leesbaar artikel

**Vaste praktijkvraag van Robbert** — Kun je een mooi artikel schrijven over de geschiedenis van ADO’20?

De gebruiker kan ook *ado20*, *ADO 20* of *ADO'20* typen. Controleer in de bron of de verwijzing inderdaad bij de Heemskerkse vereniging hoort. Een vermelding van alleen ADO kan dubbelzinnig zijn.

## Van eerste antwoord naar onderbouwd verhaal

De knowledge graph helpt om snel een voorlopig antwoord te geven en relevante bronnen te vinden. Lees daarna de oorspronkelijke passages in hun context. Baseer het definitieve antwoord of artikel op wat die bronnen ondersteunen en verwijs naar de vindplaatsen. Blijft een bewering uit de graph zonder onderbouwing, laat die dan weg of benoem wat nog onbekend is.

**Fictieve controle.** De graph noemt 1935 als openingsjaar van een clubgebouw. De krant uit 1935 kondigt alleen een bouwplan aan. Het definitieve antwoord mag het plan vermelden. De openingsdatum blijft onbekend totdat een bron die bevestigt.

## Wat de selectie moet opleveren

1. **De grote lijn.** Geef voorrang aan bronnen die veel verschillende, onderbouwde feiten over de club bevatten. Orden die feiten in de tijd en bekijk welke perioden en onderwerpen nog onderbelicht zijn.
2. **Het bijzondere detail.** Geef ook een bron met één verrassend, aansprekend of typerend feit een kans. Een kort fotobijschrift kan iets vertellen wat in geen enkel jubileumboek staat. Bewaar ook het originele taalgebruik en de context van zo'n passage.
3. **Controle en tegenspraak.** Zoek gericht naar onafhankelijke bevestiging en afwijkende lezingen. Een overgenomen bericht is geen onafhankelijke bevestiging. Zeldzaamheid alleen maakt een bewering niet betrouwbaar of interessant.

Gebruik de graph voor verbanden en zoek daarnaast met tekst en vectoren. De graph bevat bewust een selectie. Ook een bron zonder geëxtraheerde feiten moet vindbaar blijven.

## Wat we nu moeten bewaren

- Bewaar per bron een stabiele collectiecode en bronnummer, versie, titel, auteur, medium, publicatiedatum, vindplaats, beschikbare metadata en integrale beschikbare tekst. Leg hiaten en de herkomst van OCR vast voor zover bekend.
- Bewaar per bewering de afzonderlijke deelnemers, hun rollen, gebeurtenissen, plaats, tijd zoals vermeld en eventuele normalisatie. Onderscheid gebeurtenisdatum en verschijningsdatum. Houd een bronvermelding gescheiden van een later gekoppelde identiteit.
- Bewaar per bewijs de letterlijke passage, positie en context, de reden voor de beoordeling, twijfel, modelversie en correcties. Meerdere passages kunnen samen één bewering dragen. Eén passage kan meerdere beweringen dragen.
- Houd koppelingen naar andere bronnen en naar dezelfde gebeurtenis apart. Tel dezelfde inhoud maar één keer mee voor de breedte, ook als zowel een gebeurtenis als een relatie hetzelfde vertellen. Bewaar alle vindplaatsen voor de controle.
- Bepaal wat verrassend is **bij de vraag**. Een detail kan nieuw zijn ten opzichte van de al gekozen bronnen. Een vaste score tijdens de extractie zou de vraag en de andere bronnen nog niet kennen.

## Wat het schrijvende model ontvangt

Geef het model een gerichte selectie met een korte reden per gekozen bron, originele passages met context, bewijs-ID’s, bronverwijzingen, datering, onzekerheden en eventuele tegenstrijdigheden. Laat het model per passage in het artikel aangeven welk bewijs de historische uitspraken draagt. Het moet de volledige bron kunnen raadplegen. Bij onvoldoende bewijs blijft een vraag open.

## Hoe we dit straks toetsen

Vergelijk bij dezelfde ruimte voor brontekst een selectie op alleen het aantal unieke feiten met een selectie die ook nieuwe details en ontbrekende perioden zoekt. Laat een lezer beide artikelen beoordelen op samenhang, relevante verrassingen en herleidbaarheid. Controleer of een korte bron met één goed onderbouwd detail de selectie kan halen, of tien kopieën van een bericht de rangorde onterecht bepalen en of iedere historische uitspraak naar de juiste passage terugleidt.

De publieke zoekserver heeft een eerste implementatie van bronselectie en artikelgeneratie. De systematische vergelijking van selectiemethoden en de herkenning van herdrukken blijven onderzoeksvragen.
