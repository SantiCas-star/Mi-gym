"""Genera app/src/main/assets/library/ a partir de Open Exercise Illustrations.

Uso: python3 tools/construir_biblioteca.py <carpeta OEI> <carpeta RepDB>
Conserva los ids y las rutas de imagen originales. De RepDB solo toma las instrucciones.
"""
import json, re, shutil, sys
from pathlib import Path

here = Path(__file__).parent
oei, repdb = Path(sys.argv[1]), Path(sys.argv[2])
out = here.parent / "app/src/main/assets/library"

def table(name, sep):
    return dict(l.split(sep, 1) for l in (here / name).read_text("utf-8").splitlines() if l)

names, notes, manual = table("nombres.tsv", "|"), table("notas.tsv", "|"), table("equivalencias.tsv", "\t")

def norm(s):
    return re.sub("[^a-z]", "", s.lower()).rstrip("s")

rep = json.loads((repdb / "exercises.json").read_text("utf-8"))["exercises"]
rep_id = {x["id"]: x for x in rep}
rep_name = {norm(x["name_en"]): x for x in rep}

data = json.loads((oei / "exercises.json").read_text("utf-8"))
base = {x["id"]: x for x in data["exercises"]}

def match(x):
    if x["id"] in manual:
        return rep_id[manual[x["id"]]]
    for name in [x["name"], *x.get("aliases", [])]:
        if norm(name) in rep_name:
            return rep_name[norm(name)]

items = []
variants = []
for v in data["variants"]:
    x = dict(base[v["imageOf"]])
    for key in ("id", "name", "equipment", "muscles"):
        if key in v:
            x[key] = v[key]
    x["aliases"] = []
    variants.append((x, v))

for x, variant in [(x, None) for x in data["exercises"]] + variants:
    # Una variante con diferencias no hereda las instrucciones del ejercicio base
    source = match(x)
    if source is None and variant and "difference" not in variant:
        source = match(base[variant["imageOf"]])
    muscles = x["muscles"]
    items.append({
        "id": x["id"],
        "name": names[x["id"]],
        "nameEn": x["name"],
        "aliases": x.get("aliases", []),
        "category": x["category"],
        "level": x["level"],
        "unilateral": x["unilateral"],
        "equipment": x["equipment"],
        "primary": muscles["primary"] + muscles.get("alsoTargets", []),
        "secondary": muscles["secondary"],
        "note": notes.get(x["id"], ""),
        "frames": [{"type": f, "path": x["images"][f]} for f in x["frames"]],
        "width": x["width"],
        "height": x["height"],
        "description": source.get("description_es", "") if source else "",
        "instructions": source.get("instructions_es", []) if source else [],
        "tips": source.get("tips_es", []) if source else [],
    })

shutil.rmtree(out, ignore_errors=True)
shutil.copytree(oei / "images", out / "images")
(out / "exercises.json").write_text(json.dumps(items, ensure_ascii=False), "utf-8")

missing = [f["path"] for i in items for f in i["frames"] if not (out / f["path"]).is_file()]
assert not missing, missing
assert len({i["id"] for i in items}) == len(items), "ids repetidos"
print(len(items), "ejercicios,", sum(bool(i["instructions"]) for i in items), "con instrucciones")
