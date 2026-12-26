"""Controleer de vorm en de letterlijke vindbaarheid in de aangeboden compressed_text."""
import json


def decode(text):
    result = json.loads(text)
    if not isinstance(result, dict) or result.get('label') not in ('direct', 'context', 'nee'):
        raise ValueError('Ongeldig label')
    quotes = result.get('quotes')
    if not isinstance(quotes, list) or not all(isinstance(q, str) for q in quotes):
        raise ValueError('Ongeldige citatenlijst')
    return result


def literal_label(result, source):
    quotes = result['quotes']
    if not quotes:
        return 'nee'
    if any(not quote.strip() or quote not in source for quote in quotes):
        return 'nee'
    return result['label']


def verified_label(result, source):
    """Afzonderlijke gevoeligheidsanalyse met ook de gevraagde lengte en het aantal."""
    quotes = result['quotes']
    if len(quotes) > 3 or sum(map(len, quotes)) > 450:
        return 'nee'
    return literal_label(result, source)
