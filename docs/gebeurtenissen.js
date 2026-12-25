// De rubrieken zijn alleen voor het bladeren. Elke regel is één voorgesteld type.
// Naam, afbakening, eventuele andere zoektermen.
const events = {
    'Levensloop': [
        ['Geboorte','Een persoon wordt geboren. De geboorteplaats kan apart worden vastgelegd.'],
        ['Huwelijk','Twee personen trouwen. Een vermelding van een echtgenoot bewijst op zichzelf geen huwelijksdatum.',['huwelijkssluiting']],
        ['Overlijden','Een persoon sterft. Houd overlijden en begraven uit elkaar.',['sterfte']],
        ['Verhuizing','Een persoon of organisatie verandert van adres of vestigingsplaats.']
    ],
    'Gebouwen en landschap': [
        ['Aanleg','Een weg, park, watergang of andere voorziening wordt aangelegd.'],
        ['Bouw','Een nieuw bouwwerk ontstaat.',['woningbouw']],
        ['Verbouwing','Een bestaand gebouw verandert van vorm of indeling.'],
        ['Restauratie','Een gebouw of voorwerp wordt in een eerdere staat teruggebracht.'],
        ['Sloop','Een bestaand bouwwerk wordt geheel of gedeeltelijk afgebroken.',['afbraak','slopen']],
        ['Brand','Een plek, voorwerp of gebouw wordt door vuur getroffen.'],
        ['Naamswijziging','Een bestaande plek of instelling krijgt een andere naam.',['straatnaamwijziging']]
    ],
    'Bezit en geld': [
        ['Verkoop','Eén transactie met koper, verkoper en het verkochte goed.',['koop','aankoop','grondverkoop']],
        ['Schenking','Een goed of bedrag wordt zonder tegenprestatie overgedragen.'],
        ['Lening','Iemand verstrekt of ontvangt een lening. Alleen een geldbedrag is onvoldoende bewijs.',['geldlening']],
        ['Hypotheekvestiging','Een hypotheekrecht wordt gevestigd. De bron moet het onderpand of het recht duidelijk maken.']
    ],
    'Organisatie en samenleving': [
        ['Oprichting','Een organisatie wordt in het leven geroepen.'],
        ['Opening','Een gebouw of voorziening gaat voor het eerst open.',['schoolopening']],
        ['Jubileum','Een bestaansduur of jaarlijkse mijlpaal staat centraal.',['jubileumviering']],
        ['Bezoek','Een persoon of groep bezoekt een plek of instelling.'],
        ['Tentoonstelling','Werk of voorwerpen worden tijdens een expositie getoond.',['tentoonstelling houden','expositie']],
        ['Bezetting','Een gebied komt onder controle van een bezettingsmacht.'],
        ['Bevrijding','Een plaats of gebied wordt van een bezettingsmacht bevrijd.']
    ],
    'Werk en erfgoed': [
        ['Vervaardiging','Een voorwerp of kunstwerk wordt gemaakt.'],
        ['Vondst','Een voorwerp of spoor wordt aangetroffen.'],
        ['Oogst','Een gewas wordt binnengehaald.'],
        ['Publicatie','Een werk verschijnt. Het boek of artikel zelf is een entiteit.']
    ]
}
