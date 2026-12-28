"""Lokale leesgids voor hkh_full. Start vanuit de repository, zonder extra packages."""
import json
import search_sessions
import re
import subprocess
from textwrap import dedent
from html import escape
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit, parse_qsl, urlencode

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
HOST = '127.0.0.1:8876'
TABLES = """ingestion.job source.record source.document ontology.type ontology.alias
extraction.run summary.run summary.summary extraction.entity extraction.claim
extraction.participant extraction.anecdote extraction.adjustment extraction.assessment
graph.node graph.match graph.fact graph.connection vector.chunk vector.embedding""".split()
FK = dict(extraction_run_id='extraction.run', record_id='source.record', document_id='source.document', type_id='ontology.type',
          claim_id='extraction.claim', entity_id='extraction.entity', node_id='graph.node',
          from_node='graph.node', to_node='graph.node', chunk_id='vector.chunk')
COLLECTIONS = 'artikelen archief beeldbank bidprent library objecten transcripties'.split()
PAGE = 15


def query(sql):
    # Alleen vaste query's met vooraf gevalideerde waarden. Geen SQL uit de browser.
    cmd = ['docker','compose','exec','-T','database','psql','-XAtq','-U','proeftuin',
           '-d','hkh_full','-v','ON_ERROR_STOP=1','-c',
           "BEGIN READ ONLY; SET LOCAL statement_timeout='8s'; SET LOCAL TIME ZONE 'Europe/Amsterdam'; "
           f"SELECT row_to_json(t) FROM ({sql}) t; ROLLBACK"]
    result = subprocess.run(cmd, cwd=ROOT, capture_output=True, timeout=15, check=True)
    return [json.loads(line) for line in result.stdout.splitlines()]


def link(label, **params):
    return f'<a href="/?{escape(urlencode(params))}">{escape(str(label))}</a>'


def fold(title, body):
    return f'<details><summary>{escape(title)}</summary>{body}</details>'


def pre(data):
    text = data if isinstance(data,str) else json.dumps(data, ensure_ascii=False, indent=2)
    return '<pre>' + escape(text) + '</pre>'


def source_path(name):
    paths = [p for base in ('beheer/src/main','core/src/main','tools','zoekserver/src/main','web/src/main') for p in (ROOT/base).rglob(name)]
    if len(paths) != 1:
        raise ValueError(name)
    path, = paths
    return path


def source(match):
    name = match[1]
    path = source_path(name)
    return fold(name, f'<small>{path.relative_to(ROOT)}</small>'+pre(path.read_text()))


def fragment(match):
    """Zoek het fragment op tekst zodat regelnummers mee veranderen met de code."""
    name, start, end, *focus = match[1].split('|')
    path = source_path(name)
    lines = path.read_text().splitlines()
    try:
        first, = [i for i, line in enumerate(lines) if line.strip().startswith(start)]
        last = next(i for i in range(first, len(lines)) if lines[i].strip().startswith(end))
        snippet = dedent('\n'.join(lines[first:last+1]))
        if not focus or not all(item in snippet for item in focus):
            raise ValueError
    except (ValueError, StopIteration):
        return f'<p class="missing">Fragment van {escape(name)} is gewijzigd. Zie het volledige bestand.</p>'

    pattern = re.compile('(' + '|'.join(map(re.escape, focus)) + ')')
    rows = []
    for number, line in enumerate(snippet.splitlines(), first + 1):
        parts = pattern.split(line)
        code = ''.join(f'<mark>{escape(part)}</mark>' if i % 2 else escape(part)
                       for i, part in enumerate(parts))
        rows.append(f'<span data-line="{number}">{code}</span>')
    module = path.relative_to(ROOT).parts[0]
    return (f'<figure class="snippet"><figcaption>{escape(module)} / {escape(name)} · '
            f'regels {first+1}–{last+1}</figcaption><pre>{"".join(rows)}</pre></figure>')


def guide(name='gids.html'):
    html = (HERE/name).read_text()
    html = re.sub(r'\{\{code:([^\n]+?)\}\}', fragment, html)
    html = re.sub(r'\{\{([\w.-]+)\}\}',source,html)
    return html.replace('<!--tables-->', ' · '.join(link(t,table=t) for t in TABLES))


def number(value):
    if not re.fullmatch('[0-9]{1,14}',value):
        raise ValueError()
    return int(value)


def grid(rows, table=''):
    if not rows:
        return '<p>Geen rijen voor deze selectie.</p>'
    def cell(key, value):
        if value is None:
            return '<small>NULL</small>'
        if key == 'bekijken':
            return link('Bekijk', searches=value)
        if key == 'zoekdocument':
            return f'<a href="http://localhost:8600/tabellen.html#table=source.document&amp;field=id&amp;value={int(value)}">{int(value)}</a>'
        target = FK.get(key)
        if key == 'run_id':
            target = 'summary.run' if table.startswith('summary.') else 'extraction.run'
        if key == 'id' and table:
            target = table
        if key == 'document_id' or (key == 'id' and table == 'source.document'):
            return link(value,doc=value)
        if target:
            return link(value,table=target,field='id',value=value)
        if key == 'collection' and table != 'search-references' and value in COLLECTIONS:
            return link(value,quality=value)
        if key == 'call':
            return link(f'Poging {value}',call=value)
        if isinstance(value,(dict,list)) or len(str(value))>140:
            return fold('Hele inhoud' if not isinstance(value,str) else value[:85]+'…',pre(value))
        return escape(str(value))
    head = ''.join(f'<th>{escape(k)}</th>' for k in rows[0])
    body = ''.join('<tr>'+''.join(f'<td>{cell(k,v)}</td>' for k,v in row.items())+'</tr>' for row in rows)
    return f'<div class="scroll"><table><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table></div>'


def paged(params, sql, table=''):
    page = number(params.get('page','1'))
    if not 1 <= page <= 100000:
        raise ValueError()
    sql += f' LIMIT {PAGE+1} OFFSET {(page-1)*PAGE}'
    rows = query(sql)
    def jump(title, dest):
        return link(title,**dict(params,page=dest))
    return (grid(rows[:PAGE],table) + (jump('← Vorige',page-1) if page>1 else '') +
            f' &nbsp; Pagina {page} &nbsp; ' + (jump('Volgende →',page+1) if len(rows)>PAGE else '') +
            fold('SQL van deze weergave',pre(sql)))


def browse(params):
    table = params['table']
    if table not in TABLES:
        raise ValueError()
    schema, name = table.split('.')
    fields = [r['column_name'] for r in query(f"""SELECT column_name FROM information_schema.columns
        WHERE table_schema='{schema}' AND table_name='{name}' ORDER BY ordinal_position""")
              if r['column_name'] in {'id','run_id','status','proof_status','kind','collection','number','model','prompt_version',*FK}]
    field, val = params.get('field','id'), params.get('value','').strip()
    if field not in fields or (val and not re.fullmatch(r'[\w .-]{1,60}',val)):
        raise ValueError()
    options = ''.join(f'<option {"selected" if k==field else ""}>{k}</option>' for k in fields)
    form = f"""<h1>{table}</h1><form><input type=hidden name=table value="{table}">
    <select name=field>{options}</select> = <input name=value value="{escape(val)}" placeholder="Exacte waarde">
    <button>Filter</button> {link('Alles',table=table)}</form>"""
    cols = 'id as call, *' if table=='extraction.run' else '*'
    where = f" WHERE {field}::text='{val}'" if val else ''
    return form+paged(params,f"SELECT {cols} FROM {table}{where} ORDER BY id DESC",table)


CALLS = """SELECT x.id AS call,x.document_id,r.collection,r.number,x.status,x.model,x.method,
x.prompt_version,x.created_at AS opgeslagen,x.duration_ms,x.input_tokens,x.output_tokens,x.error
FROM extraction.run x JOIN source.document d ON d.id=x.document_id
JOIN source.record r ON r.id=d.record_id"""


def calls(params):
    filters = []
    coll = params.get('collection','')
    if coll:
        if coll not in COLLECTIONS:
            raise ValueError()
        filters.append(f"r.collection='{coll}'")
    if params.get('docid'):
        filters.append('x.document_id='+str(number(params['docid'])))
    if params.get('bad'):
        filters.append("x.status IN ('ongeldig','gepauzeerd')")
    options = ''.join(f'<option {"selected" if k==coll else ""}>{k}</option>' for k in COLLECTIONS)
    return f"""<h1>AI-pogingen</h1><p>Kies een poging voor instructies, invoer en antwoord. De tijd is de opslagtijd in Nederland.
    Codex valt onder het abonnement. Er is geen bedrag per aanroep vastgelegd. Een poging kan ook vóór verzending zijn gestopt.</p>
    <form><input type=hidden name=calls value=1><select name=collection><option value="">Alle collecties</option>{options}</select>
    <input name=docid placeholder="Document-ID" value="{escape(params.get('docid',''))}">
    <label><input type=checkbox name=bad {"checked" if params.get('bad') else ""}> Alleen ongeldig of gepauzeerd</label>
    <button>Toon</button></form>""" + paged(params,CALLS+(' WHERE '+' AND '.join(filters) if filters else '')+' ORDER BY x.id DESC')


def attempt(key):
    row, = query(CALLS.replace('SELECT ', 'SELECT x.input_snapshot,x.raw_result, ')+f' WHERE x.id={key}')
    data, raw = row.pop('input_snapshot'),row.pop('raw_result')
    snapshot = dict(data)
    snapshot.pop('instructions', None)
    if isinstance(snapshot.get('input'), str):
        try:
            snapshot['input'] = json.loads(snapshot['input'])
        except json.JSONDecodeError:
            pass
    formatted = ''
    if raw:
        try:
            formatted = fold('Antwoord als leesbare JSON',pre(json.loads(raw)))
        except json.JSONDecodeError:
            pass
    return (f'<h1>AI-poging {key}</h1>'+grid([row])+
            '<p>Kosten · '+('abonnement, geen afzonderlijke API-prijs' if row['method']=='Codex' else 'niet geregistreerd')+
            '. Duur in milliseconden. '+link('Alle pogingen bij deze bron',calls=1,docid=row['document_id'])+'</p>'+
            fold('Opgeslagen instructies en typenlijst',pre(data.get('instructions')))+
            fold('Invoer inclusief eventuele deelgrenzen',pre(snapshot))+formatted+
            '<h2>Ruw modelantwoord</h2>'+pre(raw or 'Geen antwoord opgeslagen'))


def document(key):
    doc, = query(f"""SELECT r.collection,r.number,d.* FROM source.document d
        JOIN source.record r ON r.id=d.record_id WHERE d.id={key}""")
    title = escape(doc.get('title') or doc['collection']+' '+doc['number'])
    result = f'<h1>{title}</h1>Document {key} · <a href="http://127.0.0.1:8875/api/trial/readings/document/{key}">Publieke lezing via REST indien beschikbaar</a> · '+link('Alle versies',table='source.document',field='record_id',value=doc['record_id'])
    result += ' · '+link('Alle AI-pogingen',calls=1,docid=key)
    text = doc.pop('ocr')
    raw = [doc.pop(k) for k in ('raw_header','raw_line')]
    result += fold('Alle metadatavelden',pre(doc))+fold('Originele kop en exportregel',pre('\n'.join(raw)))
    result += '<h2>Pogingen en modelgebruik</h2>'+grid(query(CALLS+f' WHERE x.document_id={key} ORDER BY x.id DESC'))
    result += '<h2>Vergelijk met het origineel</h2><div class="pair"><div><b>OCR</b>'+pre(text or 'Geen OCR')+'</div><div>'
    for s in query(f"""SELECT s.* FROM summary.summary s JOIN summary.run r ON s.run_id=r.id
        WHERE s.document_id={key} AND r.status='gekozen'"""):
        result += '<b>Samenvatting</b>'+pre(s['summary'])+'<b>Compacte tekst</b>'+pre(s['compressed_text'])
    result += '</div></div>'
    for name in ('claim','participant','entity','anecdote'):
        table='extraction.'+name
        result += '<h2>'+link(table,table=table,field='document_id',value=key)+'</h2>'
        result += grid(query(f"""SELECT a.* FROM {table} a JOIN extraction.run x ON x.id=a.run_id
            WHERE x.status='gekozen' AND a.document_id={key} ORDER BY a.id"""),table)
    return result


def quality(params):
    collection = params.get('quality')
    if not collection:
        sql = """WITH per_run AS (
          SELECT x.id,x.document_id,r.collection,count(c.id) AS claims,
            count(*) FILTER(WHERE c.status='te beoordelen') AS controle,
            count(*) FILTER(WHERE c.proof_status<>'volledig') AS bewijs
          FROM extraction.run x JOIN source.document d ON d.id=x.document_id
          JOIN source.record r ON r.id=d.record_id LEFT JOIN extraction.claim c ON c.run_id=x.id
          WHERE x.status='gekozen' AND NOT EXISTS
            (SELECT FROM source.document v WHERE v.record_id=d.record_id AND v.version>d.version)
          GROUP BY x.id,r.collection)
        SELECT collection,count(*) AS gelezen,sum(claims) AS feiten,
          sum(controle) AS nakijken,sum(bewijs) AS bewijs_niet_volledig,
          count(*) FILTER(WHERE claims=0) AS zonder_feit,
          count(*) FILTER(WHERE NOT EXISTS (SELECT FROM summary.run s JOIN summary.summary a ON a.run_id=s.id
            WHERE s.extraction_run_id=p.id AND s.status='gekozen')) AS zonder_samenvatting
        FROM per_run p GROUP BY collection ORDER BY collection"""
        return ('<h1>Kwaliteit per collectie</h1><p>Actuele versies met een gekozen lezing. Nakijken en onvolledig bewijs kunnen overlappen. '
                'Geen feit kan terecht zijn. Klik een collectie aan om door te lezen.</p>'+
                ' · '.join(link(c,quality=c) for c in COLLECTIONS)+grid(query(sql))+fold('SQL van de telling',pre(sql)))
    if collection not in COLLECTIONS:
        raise ValueError()
    items = {'recent':'Nieuwste eerst','review':'Controle nodig','proof':'Bewijs niet volledig',
             'empty':'Geen feiten','story':'Met anekdote','long':'Langste OCR','old':'Oudste eerst'}
    mode = params.get('mode','recent')
    if mode not in items:
        raise ValueError()
    filters = {'review':'nakijken>0','proof':'bewijs>0','empty':'feiten=0','story':'anekdotes>0'}
    order = {'old':'call ASC','long':'ocr_tekens DESC,call DESC'}.get(mode,'call DESC')
    sql = f"""SELECT * FROM (
      SELECT x.document_id,x.id AS call,r.number,d.title,x.prompt_version,
        coalesce(length(d.ocr),0) AS ocr_tekens,count(c.id) AS feiten,
        count(*) FILTER(WHERE c.status='te beoordelen') AS nakijken,
        count(*) FILTER(WHERE c.proof_status<>'volledig') AS bewijs,
        (SELECT count(*) FROM extraction.anecdote a WHERE a.run_id=x.id) AS anekdotes
      FROM extraction.run x JOIN source.document d ON d.id=x.document_id
      JOIN source.record r ON r.id=d.record_id LEFT JOIN extraction.claim c ON c.run_id=x.id
      WHERE x.status='gekozen' AND r.collection='{collection}'
        AND NOT EXISTS (SELECT FROM source.document v WHERE v.record_id=d.record_id AND v.version>d.version)
      GROUP BY x.id,d.id,r.number) q WHERE {filters.get(mode,'true')} ORDER BY {order}"""
    return (f'<h1>{collection} · {items[mode]}</h1><p>Kies document_id voor de vergelijking of de poging voor de prompt en het antwoord.</p>'+
            ' · '.join(link(v,quality=collection,mode=k) for k,v in items.items())+paged(params,sql))


def search_history(selected):
    jobs = sorted(search_sessions.recent(), reverse=True)
    if not selected:
        rows = [dict(tijd=t, soort=kind, vraag=req['question'], bekijken=folder.name)
                for t, folder, kind, req in jobs]
        return ('<h1>Recente zoekacties</h1><p>Lokale opdrachten van de afgelopen 24 uur. '
                'Open een vraag om de ranglijsten, gekozen bronnen en beschikbare modelantwoorden te vergelijken. '
                'Hiermee start je geen nieuwe zoekactie.</p>' + grid(rows))
    for stamp, folder, kind, request in jobs:
        if selected == folder.name:
            return search_detail(stamp, folder, kind, request)
    raise ValueError()


def search_detail(stamp, folder, kind, request):
    result = search_sessions.read(folder/'search')
    plan = search_sessions.read(folder/'classification')
    events = (search_sessions.read(folder/'done') or {}).get('events', [])
    html = link('← Recente zoekacties', searches='') + f'<h1>{escape(request["question"])}</h1>'
    html += f'<p>{stamp} · {kind} · ' + ('Afgerond' if events else 'Geen eindverslag') + '</p>'
    message = request.get('chat') or request.get('adjustment')
    if message:
        html += pre(message)
    if plan:
        html += fold('Vraaganalyse', pre(plan))
    if result:
        html += rankings(result)
    else:
        html += '<p>Geen aparte ranglijst opgeslagen. Een verdieping kan eerdere bronnen hergebruiken.</p>'
    html += '<section><h2>Bronnen en antwoord</h2>'
    for event in events:
        name, data = event['event'], event['data']
        if name in ('sources','references') and isinstance(data,list):
            html += fold('Bronnen in het antwoord · ' + str(len(data)), grid(data, 'search-references'))
        elif name == 'cost':
            html += '<p>Gemelde kosten · ' + escape(str(data.get('usd'))) + ' USD · '
            html += ('volledig' if data.get('complete') else 'onvolledig') + '</p>'
    for name, title in [('fact','Feiten'),('paragraph','Conceptalinea’s'),('revision','Broncontrole'),
                        ('editResults','Wijzigingen'),('reply','Chatantwoord')]:
        items = [e['data'] for e in events if e['event']==name]
        if items:
            html += fold(title,pre(items))
    html += '</section><section><h2>Opgeslagen modelantwoorden</h2><p>In volgorde van opslag. '
    html += 'De cache bevat het antwoord en de gemelde kosten. Modelnaam, volledige invoer en duur per '
    html += 'aanroep ontbreken. De actuele promptteksten staan in de <a href="/?zoeken=1#modellen">zoekgids</a>.</p>'
    for i, (cost, parts) in enumerate(search_sessions.calls(folder), 1):
        price = f'{cost} USD' if cost is not None else 'kostprijs onbekend'
        html += fold(f'Antwoord {i} · {price}', pre(''.join(parts)))
    return html + '</section>'


def rankings(result):
    html = '<section><h2>Van zoekwoorden naar ranglijst</h2>'
    html += '<p>' + escape(' · '.join(result['terms'])) + f' · {result["durationMs"]} ms voor het zoeken</p>'
    for route in result['rankings']:
        rows = []
        for rank, hit in enumerate(route['hits'],1):
            doc = result['documents'].get(str(hit['documentId']),{})
            points = ' · '.join(f"{c['method']} #{c['rank']} +{c['points']:.4f}" for c in hit['contributions'])
            rows.append(dict(positie=rank, zoekdocument=hit['documentId'], titel=doc.get('title',''),
                             score=round(hit['score'],5), uitleg=points or hit['reason']))
        label = f"{route['method']} · {len(rows)} treffers · {route['durationMs']} ms"
        html += fold(label, escape(route['issue']) if route.get('issue') else grid(rows))
    return html + fold('Alle scores, fragmenten en graphverwijzingen',pre(result)) + '</section>'


def render(params):
    if 'zoeken' in params:
        return guide("zoeken.html")
    if 'searches' in params:
        return search_history(params['searches'])
    if 'table' in params:
        return browse(params)
    if 'quality' in params:
        return quality(params)
    if 'calls' in params:
        return calls(params)
    if 'call' in params:
        return attempt(number(params['call']))
    if 'doc' in params:
        return document(number(params['doc']))
    return guide()


class Reader(BaseHTTPRequestHandler):
    def log_message(self,*args):
        pass

    def do_GET(self):
        external = self.headers.get('Sec-Fetch-Site') == 'cross-site'
        if self.headers.get('Host') != HOST or (external and self.headers.get('Sec-Fetch-Mode') != 'navigate'):
            return self.send_error(403)
        url = urlsplit(self.path)
        if url.path != '/':
            return self.send_error(404)
        try:
            params = dict(parse_qsl(url.query,keep_blank_values=True,max_num_fields=10))
            content = render(params)
        except FileNotFoundError:
            return self.send_error(404, "Sessie niet meer beschikbaar")
        except ValueError:
            return self.send_error(400,'Controleer de selectie of sleutel')
        except (OSError,subprocess.SubprocessError):
            return self.send_error(503,'Controleer Docker en hkh_full')
        searching = 'zoeken' in params or 'searches' in params
        title = 'Zoekgids' if searching else 'Importgids'
        # Alleen de importgids behoudt de leesplek bij doorklikken, ook voor dynamische tabellinks.
        target = '<base target="_blank">' if content.startswith('<header id="overzicht">') else ''
        layout = (HERE/'layout.html').read_text().replace('<!--title-->', title)
        page = layout.replace('<!--target-->', target).replace('<!--content-->', content).encode()
        self.send_response(200)
        self.send_header('Content-Type','text/html; charset=utf-8')
        self.send_header('Cache-Control','no-store')
        self.send_header('Referrer-Policy','no-referrer')
        self.send_header('Content-Security-Policy',"default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'")
        self.send_header('Content-Length',str(len(page)))
        self.end_headers()
        self.wfile.write(page)


if __name__ == '__main__':
    ThreadingHTTPServer(('127.0.0.1',8876),Reader).serve_forever()
