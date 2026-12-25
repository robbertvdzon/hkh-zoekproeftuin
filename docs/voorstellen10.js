// Alle voorbeelden zijn fictief. De sleutels zijn de nulgebaseerde TSV-kolommen.
const common = {
    0:['beheer','Technische sleutel voor de import.'],
    1:['beheer','Technische sleutel voor de import.'],
    2:['context','Gebruik de combinatie van collectie en nummer als bronverwijzing.','00042'],
    5:['taal','Lees de titel samen met de beschrijving. Controleer of een naam naar het onderwerp of de maker verwijst.','De molen aan de Havenweg'],
    6:['taal','Zoek alleen expliciete feiten en bewaar een letterlijk fragment per treffer.','De molen werd in 1921 verbouwd.'],
    7:['toets','Bewaar de auteursrol. Splits meerdere auteurs en onderscheid personen van redacties en organisaties.','N. Voorbeeld en de redactie'],
    19:['beheer','Interne aantekeningen blijven lokaal.'],
    21:['beheer','Gebruik voor de selectie van openbare records. Dit is geen historische datum.'],
    32:['beheer','Technische datum van de administratie.'],
    33:['beheer','Technische datum van de beschrijving.'],
    34:['beheer','Versie van de export. De technische kolomkop is ingekort.']
}
const year = ['regel','Koppel een geldig jaar aan de uitgave. Bewaar een periode of schatting apart.','1982']
const publisher = ['toets','Leg Uitgegeven door vast. Controleer of een naam een persoon of organisatie aanduidt.','Uitgeverij De Voorbeeldpers']
const topic = ['context','Gebruik als zoekfilter. Een rubriek alleen bewijst geen gebeurtenis.','Ambachten']
const medium = ['regel','Herken het medium. Koppel de uitgave pas na controle van de titel.','Tijdschrift']
const place = ['toets','Herken een plaats en bewaar de originele spelling. Controleer gelijknamige plaatsen.','Voorbeelddorp']
const street = ['toets','Herken een straat binnen de genoemde plaats. Controleer historische straatnamen.','Havenweg']
const pages = ['context','Bewaar als bibliografisch kenmerk.','48']
const size = ['context','Bewaar de oorspronkelijke maat en eenheid.','24 × 16 cm']

const proposals = {
    bidprent:{
        title:'Bidprentjes', question:'Wanneer en waar overleed iemand?',
        together:'met zowel voornaam als achternaam van een partner',
        finding:'Bij 1.295 bidprentjes is de overlijdensdatum ingevuld. Daarvan volgen 1.287 de vorm dag-maand-jaar. De overige acht vragen een andere datumregel of controle.',
        route:'Maak één persoonsvermelding per kaart. Koppel geboorte en overlijden aan hun eigen datum en plaats. Bewaar een partner als afzonderlijke vermelding.',
        ai:'Begin zonder Terra. Kijk later apart naar de 507 ingevulde bijzonderheden en controleer eerst welke informatie openbaar is.',
        ask:'Wanneer is een partnernaam volledig genoeg om twee personen te verbinden?',
        fields:{
            3:['toets','Scheid begraafplaats en crematorium. De locatie bewijst op zichzelf geen begrafenisdatum.','Begraafplaats Duinrust'],
            4:['context','Kenmerk van de persoon volgens de bron.','V'],
            5:['regel','Combineer met de voornamen voor een persoonsvermelding binnen deze bron.','Voorbeeld'],
            6:['regel','Koppel de persoon via Geboren in aan de genoemde plaats.','Voorbeelddorp'],
            7:['regel','Bewaar alle voornamen in de volgorde van de bron.','Noor Maria'],
            8:['regel','Valideer datum of jaar en bewaar de nauwkeurigheid bij Geboorte.','17-05-1903'],
            9:['toets','Gebruik voor een controle op de datums. Leid er geen exacte geboortedatum uit af.','81 jaar'],
            11:['toets','Combineer uitsluitend met het partnerveld voor de achternaam.','Sam'],
            22:['regel','Valideer de datum en leg Overlijden vast.','18-06-1984'],
            23:['regel','Koppel Overleden in aan de persoon. Houd deze plaats apart van de laatste rustplaats.','Duindam'],
            24:['beheer','Gevoelig persoonskenmerk. Buiten de voorgestelde extractie houden.'],
            26:['toets','Controleer de inhoud en openbaarheid voordat vrije tekst naar een model gaat.','Herdenkingsdienst in de kapel'],
            28:['toets','Controleer samen met de voornaam de rol van de partner.','Proefstra']
        }
    },
    beeldbank:{
        title:'Beeldbank', question:'Welke straat staat er op de foto en wie maakte die?',
        together:'met zowel plaats als straatnaam',
        finding:'Van 9.166 ingevulde opnamedatums bevatten er 7.479 een reeks van vier cijfers. De export gebruikt ook losse delen en lege scheidingstekens. Een jaartal kan dus een benadering zijn.',
        route:'Maak een foto met opnamelocatie, datering en fotograaf. Houd de maker apart van personen die op de foto zijn afgebeeld.',
        ai:'Laat Terra in titel en beschrijving zoeken naar afgebeelde mensen, gebouwen en gebeurtenissen. De foto zelf is hier niet geanalyseerd.',
        ask:'Willen we een straat zonder huisnummer al aan de foto koppelen, ook als de precieze opnamelocatie onbekend is?',
        fields:{
            7:['toets','Gebruik Gefotografeerd door. Een studio en een persoon kunnen allebei maker zijn.','Fotostudio De Duinrand'],
            8:['toets','Ontleed jaar, maand, dag en eventuele periode. Bewaar onzekerheid en wijs lege delen af.','ca. 1930'],
            9:['context','Bewaar de techniek als kenmerk van de afbeelding.','Glasnegatief'],
            12:place,13:['toets','Leg de wijk apart vast en toets aan de plaats.','Duinwijk'],14:street,
            15:['context','Controleer het nummer voor een koppeling met andere records.','F-0042'],
            22:['context','Bewaar de vindplaats in een album als broncontext.','Album Dorpsfeest'],
            23:['context','Gebruik samen met de albumnaam.','12'],24:topic,
            31:['toets','Controleer of dit verwijzingen naar andere afbeeldingen zijn voordat we ze koppelen.']
        }
    },
    artikelen:{
        title:'Artikelen', question:'Wie schreef het artikel en waar verscheen het?',
        together:'met auteur, verschijningsjaar en medium',
        finding:'Alle 522 beschreven artikelen hebben een verschijningsjaar van vier cijfers. Het artikel kan over een veel oudere gebeurtenis gaan.',
        route:'Maak een artikel met auteur en publicatiejaar. Koppel het medium en de aflevering. Een redactie kan ook als auteur optreden.',
        ai:'Laat Terra de titel en beschrijving gebruiken voor het onderwerp en de gebeurtenissen. Houd het jaar uit de tekst apart van het publicatiejaar.',
        ask:'Moeten we kunnen zoeken op een specifieke aflevering of is de titel van het tijdschrift voldoende?',
        fields:{
            3:topic,4:topic,8:year,17:['toets','Controleer eerst of de bijzonderheden voor publicatie bedoeld zijn.'],
            22:medium,23:['toets','Onderscheid een datum van een nummer.','Jaargang 7, nr. 2'],
            24:publisher,25:['context','Bewaar de vindplaats in de uitgave.','12–15'],26:pages
        }
    },
    library:{
        title:'Bibliotheek', question:'Welke uitgave hoort bij een auteur of uitgever?',
        together:'met auteur, verschijningsjaar en uitgever',
        finding:'Slechts 594 van de 1.632 beschreven records hebben een ISBN of ISSN. Alleen op dat nummer koppelen zou veel uitgaven overslaan.',
        route:'Begin met een afzonderlijke uitgave per record. Gebruik auteur, titel, druk en jaar om later mogelijke dubbelen te vinden.',
        ai:'Gebruik de beschrijving voor historische onderwerpen en genoemde personen. Houd de persoon over wie het boek gaat apart van de schrijver.',
        ask:'Willen we verschillende drukken van hetzelfde boek apart kunnen vinden?',
        fields:{
            3:topic,4:['context','Behoud de lokale code bij de bron.','HIS-42'],8:year,9:publisher,11:size,
            22:medium,23:['context','Bewaar het aantal delen.','3'],24:['context','Gebruik als taalfilter.','Nederlands'],
            25:['context','Gebruik de druk bij het onderscheiden van uitgaven.','Tweede druk'],
            26:['toets','Controleer nummer en soort. Een ISSN verwijst naar een doorlopende publicatie.','ISBN 978-0-00-000000-2'],
            28:pages
        }
    },
    objecten:{
        title:'Objecten', question:'Wie maakte het voorwerp, van welk materiaal en wanneer?',
        together:'met maker, datering en materiaal',
        finding:'Materiaal is 1.145 keer ingevuld, maker 443 keer. De kolom met de naam 04 heeft 1.045 waarden. Eerst moeten we achterhalen wat die kolom betekent.',
        route:'Bewaar het voorwerp, de maker en de oorspronkelijke datering. Gebruik materiaal als eigenschap. Een verwervingsdatum zegt niets over het maakjaar.',
        ai:'Laat Terra in titel en beschrijving de functie, het gebruik en de geschiedenis herkennen. Houd een voorhamer vindbaar onder Hamer.',
        ask:'Willen we op materiaal kunnen filteren en een verwijzing naar de beeldbank direct kunnen openen?',
        fields:{
            3:topic,7:['toets','Leg Gemaakt door vast. Onderscheid een individuele maker van een werkplaats.','Werkplaats De Spaak'],
            8:['toets','Onderscheid kalenderdatum, jaartal en periode.','1920–1930'],
            9:['regel','Bewaar materialen als kenmerken. Splits alleen duidelijke opsommingen.','Hout en staal'],
            10:['toets','Controleer per nummer of de bedoelde foto bestaat.','F-0042'],11:size,
            14:['toets','Stel eerst vast op welke gebeurtenis deze datum slaat.','1965']
        }
    },
    transcripties:{
        title:'Transcripties', question:'Wie kocht, verkocht, leende of verstrekte geld?',
        together:'met transactiesoort, datum en beide partijvelden',
        finding:'Van de 5.197 rijen hebben 1.156 een bruikbare titel. Daarvan zijn er 789 aangeduid als koopakte en 264 als termijnbrief met hypotheek. Beide soorten gebruiken dezelfde kolommen voor de partijen.',
        route:'Maak eerst een akte. Bepaal de rollen uit het transactietype. Bewaar beide partijen met hun oorspronkelijke tekst en maak geen kooprelatie bij een lening.',
        ai:'Gebruik Terra voor historische omschrijvingen van ligging, percelen en leningen. Laat onduidelijke rollen open voor controle.',
        ask:'Is een termijnbrief altijd voldoende bewijs voor hypotheekvestiging of willen we die eerst apart beoordelen?',
        fields:{
            3:['regel','Herken de akte en gebruik een gecontroleerde lijst voor de transactiesoort.','Koopakte'],
            4:['regel','Controleer de transactiedatum. Bewaar een losse jaarvermelding als jaar.','04-10-1760'],
            6:['taal','Zoek het perceel, de ligging of de lening. Bewaar het bewijsfragment.','Een akker ten zuiden van de molen.'],
            7:['toets','Kies koper of geldnemer op basis van de akte. Controleer meerdere partijen.','Noor Voorbeeld'],
            8:['toets','Kies verkoper of geldgever op basis van de akte.','Sam Proefstra'],
            17:['toets','Bewaar maat en historische eenheid.','Twee morgen'],
            18:['toets','Controleer de verwijzing naar het kadastrale perceel.','Sectie B, 42'],
            25:['toets','Onderzoek het lokale nummerstelsel voor perceelkoppelingen.'],
            26:['toets','Onderzoek het lokale nummerstelsel voor perceelkoppelingen.'],
            28:['context','Gebruik voor sortering en controle van de datum.','1760'],
            31:['toets','Onderscheid koopsom van lening en bewaar de oorspronkelijke munteenheid.','120 gulden']
        }
    },
    archief:{
        title:'Archief', question:'Wat is het document en waar gaat het over?',
        together:'met zowel publicatietype als uitgever',
        finding:'Het publicatietype is 1.761 keer ingevuld, de auteur slechts 57 keer. Twee auteursvelden hebben zelfs de vorm van een datum. Controleer het soort waarde voordat we een persoon aanmaken.',
        route:'Haal de documentsoort uit het publicatietype. Bewaar een krantenartikel en de krant waarin het verscheen apart. Leg de uitgever vast als uitgever, nooit automatisch als auteur.',
        ai:'Gebruik de omschrijving om onderwerp, betrokkenen en gebeurtenis te vinden. Maak onderscheid tussen een aangekondigd plan en een uitgevoerde handeling.',
        ask:'Hoe onderscheiden we een krantenknipsel, het oorspronkelijke artikel en de krant als publicatie?',
        fields:{
            3:['regel','Koppel de oorspronkelijke benaming aan een documenttype.','Krantenartikel'],
            4:topic,8:['toets','Controleer of dit een documentdatum of publicatiedatum is.','05-05-1950'],
            9:publisher,11:pages,18:['toets','Controleer naar welk aanvullend materiaal de bron verwijst.'],
            22:['context','Bewaar de herkomst van het document.','Collectie Voorbeeld'],
            24:topic,25:place,26:street
        }
    }
}
