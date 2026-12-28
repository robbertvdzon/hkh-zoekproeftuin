"""Controleer de draaiende lokale gids. Schrijf uitsluitend tellingen naar stdout."""
from html import unescape
import re
from urllib.error import HTTPError
from urllib.request import urlopen
from server import HOST, COLLECTIONS, TABLES

def page(path):
    with urlopen('http://' + HOST + path, timeout=20) as response:
        assert response.headers['Cache-Control']=='no-store'
        return response.read().decode()

def check():
    home = page('/')
    assert '{{' not in home and 'PostgresExtractionRepository.kt' in home
    assert 'beheer/src/main/kotlin/' in home and 'core/src/main/kotlin/' in home
    steps = re.findall(r'<section class="step" id="(\w+)">',home)
    links = re.findall(r'<li><a href="#(\w+)"><small>',home)
    assert len(set(steps)) == 12 and steps == links
    assert '<base target="_blank">' in home
    for step in steps:
        section = home.split(f'<section class="step" id="{step}">')[1].split('</section>')[0]
        assert re.findall(r'<h3>(.*?)</h3>', section) == ['Invoer en herkomst', 'Logica', 'Uitvoer en wijzigingen'], step
        walk = section.split('<details class="walk">')[1].split('</details>')[0]
        assert '<mark>' in walk and 'data-line=' in walk and 'class="missing"' not in walk, step
    assert 'source.document.record_id' in home and 'source.record.id' in home
    assert '<mark>latestRows(layout, number)</mark>' in home
    assert '<mark>documents::store</mark>' in home
    assert home.count('href="#overzicht"') == len(steps) + 1
    assert home.count('href="#dagelijks"') == 2
    daily = home.split('<section id="dagelijks">')[1].split('</section>')[0]
    assert 'Geen automatische planning actief' in daily
    assert all(f'href="#{step}"' in daily for step in ('invoer','ocr','versie','lezers','selectie','graph'))
    assert set(re.findall(r'href="#([\w-]+)"',home)) <= set(re.findall(r' id="([\w-]+)"',home))
    guide = page('/?zoeken=1')
    assert '{{' not in guide and 'SourceSelection.kt' in guide and 'GraphRows.kt' in guide
    assert 'zoekserver/src/main/kotlin/' in guide and 'core/src/main/kotlin/' in guide
    assert 'id="importgrenzen"' in home and 'id="grenzen"' in guide
    assert 'class="missing"' not in guide
    for limit in ('120000', 'length &gt; remaining', 'readers.coerceIn(1,4)'):
        assert f'<mark>{limit}</mark>' in guide, limit
    history = page('/?searches=')
    for job in re.findall(r'href="/\?searches=([a-f0-9-]+)"',history):
        detail = page('/?searches='+job)
        assert 'Opgeslagen modelantwoorden' in detail
    paths = {unescape(p) for p in re.findall('href="(/[^"]*)"',home)}
    for path in sorted(paths):
        page(path)
    for name in TABLES:
        assert '/?table='+name in paths
    for collection in COLLECTIONS:
        html = page('/?quality='+collection)
        doc = re.search(r'href="/\?doc=(\d+)"',html)[1]
        call = re.search(r'href="/\?call=(\d+)"',html)[1]
        assert 'Compacte tekst' in page('/?doc='+doc)
        answer = page('/?call='+call)
        assert f'href="/?doc={doc}"' in answer and 'Ruw modelantwoord' in answer
        assert 'Poging ' in page('/?calls=1&docid='+doc)
        assert 'Hele inhoud' in page('/?table=extraction.run&field=document_id&value='+doc)
    for invalid in ['/?searches=..','/?table=pg_roles','/?doc=-1','/?table=source.document&field=unknown','/?quality=unknown']:
        try:
            page(invalid)
        except HTTPError as exc:
            assert exc.code==400
        else:
            raise AssertionError(invalid)
    print(len(paths),'lokale links,',len(TABLES),'tabellen,',len(COLLECTIONS),'documentroutes en 5 foutgevallen gecontroleerd')

if __name__ == '__main__':
    check()
