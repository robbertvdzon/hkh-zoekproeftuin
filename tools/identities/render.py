"""Bouw een offline leesbestand met lokale bronfragmenten uit de proef."""
import json
from pathlib import Path


def render(groups):
    template = Path(__file__).with_name("review.html").read_text()
    # Bronfragmenten mogen ook de letterlijke afsluiting van een script bevatten.
    data = json.dumps(groups, ensure_ascii=False, separators=(",", ":")).replace("<", r"\u003c")
    return template.replace("/*DATA*/[]", data)


if __name__ == "__main__":
    folder = Path(__file__).resolve().parents[2] / "prive" / "p57"
    groups = json.loads((folder / "groepen.json").read_text())
    (folder / "identiteiten.html").write_text(render(groups))
