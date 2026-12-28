"""Publiceer uitsluitend structuur uit de lokale POC. Geen rijen, defaults of opmerkingen."""
import html
import json
import sqlite3
import subprocess
import sys
from pathlib import Path

OUT = Path("docs/schema")
OWNERS = {"source", "archive", "extraction", "ontology"}


def postgres(database, trial=False):
    sql = """
    SELECT json_build_array(n.nspname, c.relname, c.relkind,
        (SELECT json_agg(json_build_array(a.attname, format_type(a.atttypid,a.atttypmod),
          a.attnotnull) ORDER BY a.attnum)
         FROM pg_attribute a WHERE a.attrelid=c.oid AND a.attnum>0 AND NOT a.attisdropped),
        (SELECT json_agg(json_build_array(k.contype, k.conkey, t.relname, k.confkey)
                         ORDER BY k.conname)
         FROM pg_constraint k LEFT JOIN pg_class t ON t.oid=k.confrelid
         WHERE k.conrelid=c.oid AND k.contype IN ('p','f')),
        (SELECT json_agg(table_name ORDER BY table_name)
         FROM information_schema.view_table_usage
         WHERE view_schema=n.nspname AND view_name=c.relname))
    FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
    WHERE n.nspname IN ('source','archive','extraction','ontology') AND c.relkind IN ('r','v')
    ORDER BY c.relname
    """
    if trial:
        sql = sql.replace("c.relname, c.relkind", "n.nspname||'_'||c.relname, c.relkind")
        sql = sql.replace("t.relname,", "(SELECT nspname FROM pg_namespace WHERE oid=t.relnamespace)||'_'||t.relname,")
        sql = sql.replace("'archive'", "'graph','summary','vector','ingestion'").replace("IN ('r','v')", "= 'r'")
    cmd = ["docker", "compose", "exec", "-T", "database", "psql", "-XAt",
           "-U", "proeftuin", "-d", database, "-v", "ON_ERROR_STOP=1", "-c", sql]
    rows = subprocess.check_output(cmd, text=True).splitlines()
    result = {}
    for row in rows:
        owner, name, kind, columns, keys, views = json.loads(row)
        result[name] = (owner, kind, columns, keys or [], views or [])
    if trial:
        if len(result) != 20 or "graph_fact" not in result or "summary_run" not in result:
            raise ValueError("Verwacht de 20 proeftabellen vanaf V12")
        return result
    if {r[0] for r in result.values()} != OWNERS or "article_reading" not in result:
        raise ValueError("Gebruik een database met alle modules vanaf Flyway V20")
    return result


def snapshot():
    db = sqlite3.connect("file:prive/p18/archief.sqlite?mode=ro", uri=True)
    tables = {}
    for name in ("sources", "runs", "entities", "facts", "evidence", "inspect"):
        fields = list(db.execute(f"pragma table_info({name})"))
        cols = [(c[1], c[2].lower(), c[3]) for c in fields]
        keys = [("p", [c[0]+1 for c in fields if c[5]], None, [])]
        for fk in db.execute(f"pragma foreign_key_list({name})"):
            if fk[1] == 0:
                keys.append(("f", [], fk[2], []))
            keys[-1][1].append(next(c[0]+1 for c in fields if c[1] == fk[3]))
            keys[-1][3].append(fk[1]+1)  # Deze export verwijst naar de PK in kolomvolgorde.
        deps = ["facts", "entities", "evidence", "runs"] if name == "inspect" else []
        tables[name] = ("sqlite", "v" if deps else "r", cols, keys, deps)
    db.close()
    return tables


def box(name, table, trial=False):
    owner, kind, columns, keys, _ = table
    color = "#00675e" if kind == "r" else "#a04025"
    title = name
    if name.startswith(owner + "_") and trial:
        title = name[len(owner)+1:]
        color = {"ingestion":"#4d546e","vector":"#695188","graph":"#a03d25","summary":"#913660","extraction":"#314e85","ontology":"#785419"}.get(owner,color)
    label = "VIEW" if kind == "v" else owner
    rows = [f'<TR><TD COLSPAN="3" BGCOLOR="{color}"><FONT COLOR="white"><B>{title}</B> - {label}</FONT></TD></TR>']
    for i, (field, datatype, required) in enumerate(columns, 1):
        flags = {key[0] for key in keys if i in key[1]}
        mark = " ".join(tag for key, tag in [("p","PK"), ("f","FK")] if key in flags)
        short = datatype.replace("timestamp with time zone","timestamptz").replace("character varying","varchar")
        rows.append(f'<TR><TD PORT="left{i}"><FONT COLOR="#a04025" POINT-SIZE="10">{mark or " "}</FONT></TD>'
                    f'<TD ALIGN="LEFT">{html.escape(field)}</TD>'
                    f'<TD ALIGN="LEFT" PORT="right{i}"><FONT COLOR="#496662">{html.escape(short or "any")}{" *" if required else ""}</FONT></TD></TR>')
    return f'{name} [label=<<TABLE BGCOLOR="#fffdf8" BORDER="1" COLOR="#cbd5cd" CELLBORDER="0" CELLSPACING="0" CELLPADDING="5">{"".join(rows)}</TABLE>>]'


def diagram(group, tables, names, views=False):
    direction = 'TB' if group == 'ontology' else 'LR'
    lines = ['digraph G {', f'graph [rankdir={direction} bgcolor="transparent" nodesep=0.36 ranksep=0.8 pad=0.18]',
             'node [shape=plain fontname="Helvetica" fontsize=13 fontcolor="#132d31"]',
             'edge [color="#00675e" penwidth=1.4 arrowsize=0.8]']
    links = []
    for name in sorted(names):
        table = tables[name]
        lines.append(box(name, table, group.startswith("trial-")))
        for kind, fields, target, refs in table[3]:
            if kind != "f" or views:
                continue
            if group.startswith("trial-") and target not in names:
                continue
            assert target in names
            left = ", ".join(table[2][i-1][0] for i in fields)
            right = ", ".join(tables[target][2][i-1][0] for i in refs)
            text = f"{name} ({left}) → {target} ({right})"
            links.append(text)
            side = "e" if name == target else "w"
            port = "right" if name == target else "left"
            lines.append(f'{name}:right{fields[-1]}:e -> {target}:{port}{refs[-1]}:{side} [tooltip="{text}"]')
        for target in table[4]:
            assert target in names
            links.append(f"{name} leest {target}")
            lines.append(f'{name} -> {target} [style=dashed color="#b64022"]')
    lines.append("}")
    script = """require('@viz-js/viz').instance().then(viz => {
      process.stdout.write(JSON.stringify(viz.render(require("fs").readFileSync(0,"utf8"),{format:"svg"})))
    })"""
    svg = subprocess.check_output(["node", "-e", script], input="\n".join(lines), text=True)
    rendered = json.loads(svg)
    assert not rendered["errors"], rendered["errors"][:2]
    svg = rendered["output"]
    assert "<table" not in svg and "<text" in svg
    (OUT / f"{group}.svg").write_text(svg)
    return links


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    if sys.argv[1:2] == ["--trial"]:
        pg = postgres(sys.argv[2], trial=True)
        links = {}
        for owner in sorted({table[0] for table in pg.values()}):
            links["trial-" + owner] = diagram("trial-" + owner, pg, {key for key, table in pg.items() if table[0] == owner})
        links["trial-all"] = diagram("trial-all", pg, set(pg))
        (OUT / "trial.js").write_text("Object.assign(relaties, " + json.dumps(links, ensure_ascii=False, indent=2) + ")\n")
        sys.exit(0)
    pg = postgres(sys.argv[1] if len(sys.argv)>1 else "proeftuin")
    sq = snapshot()
    groups = {}
    for owner in sorted(OWNERS):
        names = {name for name, table in pg.items() if table[0] == owner}
        if owner == "extraction":
            names.update(("source_record", "zcbs_version"))
        if owner == "archive":
            groups["graph"] = diagram("graph", pg, names - {"archive_evidence"}, views=True)
            names = {name for name in names if pg[name][1] == "r"}
        groups[owner] = diagram(owner, pg, names)
    groups["sqlite"] = diagram("sqlite", sq, set(sq))
    (OUT / "links.js").write_text("const relaties = " + json.dumps(groups, ensure_ascii=False, indent=2) + ";\n")
