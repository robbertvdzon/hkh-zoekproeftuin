// Redactioneel voorstel. De oorspronkelijke lijsten en metingen blijven intact.
const entities = seed.map(([, , name, alias, meaning]) => ({
    name, meaning, terms: alias ? [alias] : []
}))
const occurrences = Object.values(events).flat().map(([name, meaning, terms]) =>
    ({ name, meaning, terms: terms?.filter(term => !['woningbouw','straatnaamwijziging','grondverkoop','schoolopening'].includes(term)) }))
const links = Object.values(relations).flat().map(([name, direction, meaning, terms, reverse]) =>
    ({ name, direction, meaning, terms, reverse }))

const candidates = {
    E: [
        ...entities.filter(type => !['Dorp', 'Stad', 'Straat', 'Krantenartikel'].includes(type.name)),
        { name: 'Gemeente', meaning: 'Bestuurlijk gebied met grenzen die door de tijd veranderen. Gebruik Bestuursorgaan voor het bestuur zelf.' },
        { name: 'Duin', meaning: 'Herkenbaar duin of duingebied. Zo kun je locaties in het duinlandschap terugvinden.' },
        { name: 'Raadhuis', terms: ['gemeentehuis'], meaning: 'Het gebouw waar het gemeentebestuur zetelt of zetelde.' },
        { name: 'Fabrieksgebouw', terms: ['Fabriekspand'], meaning: 'Het pand voor industriële productie. De onderneming zelf is een Bedrijf.' },
        { name: 'Ruimtelijk plan', meaning: 'Een concreet plan voor de inrichting van een gebied. Een plan bewijst geen uitvoering.' },
        { name: 'Brief', meaning: 'Afzonderlijk bericht dat een afzender aan een geadresseerde richt.' },
        { name: 'Bezwaarschrift', meaning: 'Document waarmee bezwaar wordt gemaakt. Het indienen is een aparte gebeurtenis.' },
        { name: 'Hamer', meaning: 'Proefvoorbeeld voor gereedschap. Bewaar de precieze soort in de beschrijving.', example: true }
    ],
    G: [
        ...occurrences.filter(type => type.name !== 'Publicatie'),
        { name: 'Verschijning', previous: 'Publicatie', terms: ['publicatie'], meaning: 'Een werk verschijnt. Zo blijft het moment te onderscheiden van de uitgave zelf.' },
        { name: 'Opgraving', meaning: 'Archeologisch graafonderzoek. Ook zonder vondst kan er een opgraving zijn.' },
        { name: 'Besluitvorming', meaning: 'Een instantie behandelt of neemt een besluit. Leg vast of het besluit daadwerkelijk is genomen.' },
        { name: 'Bezwaarindiening', terms: ['Bezwaar indienen'], meaning: 'Iemand dient formeel bezwaar in. Alleen onvrede uitspreken is onvoldoende.' },
        { name: 'Herdenking', meaning: 'Bijeenkomst ter herinnering aan personen of gebeurtenissen.' },
        { name: 'Oorlog', meaning: 'Een benoemd gewapend conflict. Een bezetting of bevrijding heeft een eigen verloop.' }
    ],
    R: [
        ...links,
        { name: 'Broer of zus van', direction: 'Persoon ↔ Persoon', meaning: 'De bron noemt een broer of zus. Bewaar de precieze aanduiding bij de bron.' },
        { name: 'Organiseert', direction: 'Organisatie → Gebeurtenis', reverse: ['georganiseerd door'], meaning: 'De eerste organiseert de gebeurtenis. Deelname alleen zegt daar niets over.' },
        { name: 'Gevonden op', direction: 'Voorwerp → Locatie', terms: ['aangetroffen op'], meaning: 'Verbindt een voorwerp met de vindplaats. De huidige bewaarplaats kan elders zijn.' },
        { name: 'Reproductie van', direction: 'Afbeelding → Afbeelding', meaning: 'Verbindt een kopie met een herkenbaar origineel.' },
        { name: 'Volgt onderwijs aan', direction: 'Persoon → School', terms: ['was leerling van'], meaning: 'De persoon was leerling aan deze school. Bewaar de periode als die bekend is.' }
    ]
}

// Specifiekere termen verbreden een zoekvraag. Ze zijn geen exacte synoniemen.
const variants = {
    E: {
        Plaats: ['Dorp', 'Stad'], Weg: ['Straat', 'Bomenlaan', 'Oprijlaan'],
        Artikel: ['Krantenartikel'], Foto: ['Luchtfoto'], Boerderij: ['Stolpboerderij'],
        Water: ['Beek'], Hamer: ['voorhamer', 'klauwhamer', 'houten hamer'],
        Voertuig: ['Fiets', 'Bakfiets'], Vereniging: ['Voetbalclub'],
        Bedrijf: ['Bakkerij', 'Nertsenfokkerij'], Afbeelding: ['Schilderij'],
        Gebouw: ['Flatgebouw', 'Koetshuis', 'Landhuis', 'Schuur', 'Winkelpand', 'Jachthuis'],
        Bouwwerk: ['Verdedigingswerk', 'Bunker', 'Lunet'],
        Document: ['Volmacht', 'Rouwkaart'], Gereedschap: ['Naald', 'Naainaald', 'Oliespuit', 'Gietvorm']
    },
    G: { Verhuizing: ['Emigratie'], Bouw: ['Wederopbouw', 'woningbouw'], Naamswijziging: ['straatnaamwijziging'], Verkoop: ['grondverkoop'], Opening: ['schoolopening'] },
    R: { 'Broer of zus van': ['Broer van', 'zus van'], 'Volgt onderwijs aan': ['Oud-leerling van'] }
}

// Per groep één reden om deze labels voorlopig buiten de startlijst te houden.
const deferred = {
    E: [
        ['Bewaar de precieze objectnaam in de beschrijving. Bekijk bij nieuwe bronnen welke voorwerpen een eigen zoekvraag rechtvaardigen.',
            'Bel|Dop|Draad|Draadgever|Garenklos|Klok|Legpenning|Naaimachine|Naaimachineschuitje|Paal|Penning|Postzegel|Rolstoel|Scheepsbel|Spoel|Steriliseerapparaat|Tegel|Torenuurwerk|Touw|Zoeklicht'],
        ['Eerst bepalen of de bron een groep, een formele organisatie of een bestuurlijke eenheid bedoelt.',
            'Bemanning|Bestuur|Bisdom|Brandweerkorps|Hoogheemraadschap|Koor|Politieke fractie|Redactie|Werkgroep'],
        ['Dezelfde naam kan een instelling, bedrijf of fysieke locatie aanduiden. Kies op basis van de zin.',
            'Blijf-van-mijn-lijfhuis|Elektriciteitscentrale|Gasthuis|Horecagelegenheid|Opvanghuis|Pest- en dolhuis|Tankstation|Zwembad'],
        ['Voorlopig volstaat een bredere locatie of een bouwwerk. Bewaar de omschrijving voor tekstzoeken.',
            'Boomgaard|Buitenplaats|Geestgrond|Geluidswal|Groenstrook|Hellingbaan|Hofje|Kruispunt|Land|Landerij|Landschap|Polder|Provincie|Streek|Terras|Verdedigingslinie|Vinkenbaan|Winkelgalerij'],
        ['Meestal onderdeel van een gebouw. Alleen apart opnemen als we dat onderdeel onafhankelijk willen volgen.', 'Dak|Gebouwvleugel'],
        ['Onderscheid eerst vorm, inhoud en uitgave van het document. Een kopie kan via Reproductie van naar het origineel verwijzen.',
            'Bloemlezing|Ledenbulletin|Reproductie|Stripverhaal|Tijdschriftaflevering|Wet']
    ],
    G: [
        ['Voorlopig via tekst zoeken. Bij een terugkerende vraag naar lokale activiteiten opnieuw beoordelen.',
            'Brandweeroefening|Feest|Inwijding|Kermis|Loterijtrekking|Paalzitten|Publieksweekend|Sporttoernooi|Symposium|Toekenning van een loterijprijs|Vergadering|Volksfeest'],
        ['Eerst bepalen of de bron een afzonderlijke gebeurtenis beschrijft of een stap in een langer proces.',
            'Aanbieding|Archeologische waarneming|Bomenkap|Bouwrijp maken|Informatie verstrekken|Kennisgeving|Sanering van beplanting|Start van onderzoek|Terinzagelegging|Toestemming vragen|Toestemmingsverzoek|Verjonging van beplanting|Vogelvangst'],
        ['Een periode, oorzaak of gevolg vraagt extra context. Bewaar die bij de bron.', 'Herdenkingsjaar|Moord|Schade lijden|Schadegeval']
    ],
    R: [
        ['Bewaar de specifieke rol bij de gebeurtenis of organisatie. Een algemene deelname zou de rol verliezen.',
            'Aangeboden door|Bemanning van|Bezoekt evenement|Dient bezwaar in|Geschonken door|Herdenkt|Uitgevoerd door'],
        ['De betekenis of richting hangt af van de context. Nabijheid bewijst bijvoorbeeld geen gedeelde grens.',
            'Afkomstig uit|Biedt toegang tot|Gebruikt in|Ligt nabij|Toegangsweg naar|Voorloper van'],
        ['Eerst preciezer afbakenen. Voogdij en afstamming zijn geen bewijs van direct ouderschap.',
            'Gemachtigd door|Nakomeling van|Voogd van'],
        ['Lees Onderdeel van in omgekeerde richting.', 'Voorzien van onderdeel']
    ]
}
