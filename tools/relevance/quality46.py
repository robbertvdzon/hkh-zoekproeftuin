"""Controleer antwoordstructuur en herleidbaarheid vóór inhoudelijke beoordeling."""
import json


def answer(text):
    item = json.loads(text)
    sentences = item['zinnen']
    if not isinstance(sentences, list) or len(sentences) > 4:
        raise ValueError('Ongeldige zinnen')
    if item['status'] not in ('volledig', 'deels', 'onbekend') or (item['status']=='onbekend') != (not sentences):
        raise ValueError('Status en antwoord verschillen')
    for sentence in sentences:
        if not sentence['tekst'].strip() or not isinstance(sentence['bewijs'], list) or not sentence['bewijs']:
            raise ValueError('Lege uitspraak of bewijs')
        for proof in sentence['bewijs']:
            if type(proof['id']) is not int or not proof['citaat'].strip():
                raise ValueError('Ongeldig bewijs')
    return item


def supported(item, sources):
    """Alle aangehaalde bewijsfragmenten moeten letterlijk in het juiste document staan."""
    return bool(item['zinnen']) and all(
        any(proof['citaat'] in value for value in sources.get(proof['id'], {}).values())
        for sentence in item['zinnen'] for proof in sentence['bewijs']
    )


def judgment(text):
    item = json.loads(text)
    if item['oordeel'] not in ('volledig', 'deels', 'afwijzen') or not item['reden'].strip():
        raise ValueError('Ongeldig oordeel')
    return item


def sections(fields, size=420):
    """Nummer alle openbare velden per document, zonder inhoud weg te laten."""
    parts = {}
    for key, text in fields.items():
        start = 0
        while start < len(text):
            end = min(start + size, len(text))
            if end < len(text):
                split = text.rfind(" ", start + size//2, end)
                if split >= 0:
                    end = split+1
            parts[f"{key}_{start}"] = text[start:end]
            start = end
    return parts


def resolve(text, documents):
    """Los fragmentcodes alleen binnen het opgegeven document op. Mislukking blokkeert publicatie."""
    item = json.loads(text)
    for sentence in item['zinnen']:
        for proof in sentence['bewijs']:
            source = documents[proof['id']]
            proof['citaat'] = source[proof.pop('fragment')]
    return answer(json.dumps(item))
