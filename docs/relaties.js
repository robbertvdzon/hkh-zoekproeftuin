// Voorkeursrichting, voorbeeld met typen, betekenis, varianten, omgekeerde formuleringen.
const relations = {
    'Familie en levensloop': [
        ['Ouder van','Persoon → Persoon','De eerste persoon is een ouder van de tweede.',[],['kind van','is kind van']],
        ['Gehuwd met','Persoon ↔ Persoon','Beide personen zijn volgens de bron met elkaar getrouwd.',['is gehuwd met','is getrouwd met']],
        ['Erfgenaam van','Persoon → Persoon','De eerste erft van de tweede. Dit bewijst geen familieband.'],
        ['Geboren in','Persoon → Plaats','Verbindt iemand met de geboorteplaats.',['geboren te','wordt geboren in']],
        ['Overleden in','Persoon → Plaats','Verbindt iemand met de plaats van overlijden.',['overleden te','overlijdt in']]
    ],
    'Plaats en omgeving': [
        ['Woont in','Persoon → Woning','Een persoon woont op deze plek.',['woonachtig in'],['bewoond door']],
        ['Gevestigd in','Organisatie → Plaats','Een organisatie heeft hier een vestiging.',['is gevestigd in']],
        ['Ligt in','Gebouw → Wijk','De locatie ligt binnen een groter gebied.',['gelegen in','bevindt zich in']],
        ['Ligt aan','Gebouw → Straat','Een gebouw of terrein ligt direct aan een weg of water.',['gelegen aan']],
        ['Grenst aan','Perceel ↔ Perceel','Twee gebieden delen een grens. Nabijheid alleen is onvoldoende.'],
        ['Onderdeel van','Gebouw → Landgoed','Het eerste is een deel van het tweede.',['deel van','maakt deel uit van']]
    ],
    'Werk en organisatie': [
        ['Lid van','Persoon → Vereniging','De bron noemt een lidmaatschap.',['is lid van']],
        ['Werkt bij','Persoon → Bedrijf','De bron verbindt een persoon aan een werkgever.',['werkte bij']],
        ['Bestuurt','Persoon → Organisatie','De eerste heeft een bestuurlijke functie bij de tweede.']
    ],
    'Bezit en transacties': [
        ['Eigenaar van','Persoon → Perceel','De bron noemt eigendom. Bewoning alleen volstaat niet.',[],['eigendom van','behoort toe aan']],
        ['Koopt','Persoon → Perceel','De koper verwerft het goed bij een verkoop.'],
        ['Verkoopt','Persoon → Perceel','De verkoper draagt het goed bij een verkoop over.'],
        ['Leent van','Persoon → Persoon','De lener staat vooraan, de uitlener achteraan.',[],['leent aan']]
    ],
    'Publicaties en makers': [
        ['Geschreven door','Artikel → Persoon','De tweede is de auteur van het werk.',[],['schrijft','schreef']],
        ['Uitgegeven door','Boek → Organisatie','De tweede is de uitgever van de publicatie.',[],['geeft uit','gaf uit']],
        ['Gepubliceerd in','Artikel → Krant','Het artikel verscheen in deze uitgave.'],
        ['Gaat over','Document → Persoon','Het tweede is onderwerp van het eerste.',['beschrijft','heeft betrekking op']],
        ['Beeldt af','Foto → Gebouw','Het onderwerp is zichtbaar op de afbeelding.',['toont'],['afgebeeld op']],
        ['Gemaakt door','Voorwerp → Persoon','De tweede vervaardigde het eerste.',['vervaardigd door'],['maakt']],
        ['Gefotografeerd door','Foto → Persoon','De tweede maakte de opname.'],
        ['Gebouwd door','Gebouw → Bedrijf','De tweede bouwde het eerste.']
    ],
    'Betrokkenheid bij gebeurtenissen': [
        ['Vindt plaats in','Gebeurtenis → Locatie','De gebeurtenis speelt zich hier af.',['vond plaats in']],
        ['Neemt deel aan','Persoon → Gebeurtenis','De eerste was deelnemer aan de gebeurtenis.']
    ]
}
