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
        { name: 'Hamer', meaning: 'Proefvoorbeeld voor gereedschap. Bewaar de precieze soort in de beschrijving.' }
    ],
    G: [
        ...occurrences.filter(type => type.name !== 'Publicatie'),
        { name: 'Verschijning', terms: ['publicatie'], meaning: 'Een werk verschijnt. Zo blijft het moment te onderscheiden van de uitgave zelf.' },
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
