"""Genera app/src/main/assets/body.json desde react-native-body-highlighter (MIT).

Uso: python3 tools/construir_figura.py <carpeta del repositorio>
Separa todos los números de cada trazo para que Android los lea sin ambigüedad.
"""
import json, re, shutil, sys
from pathlib import Path

src = Path(sys.argv[1])
assets = Path(__file__).parent.parent / "app/src/main/assets"
NUMBER = re.compile(r"[\s,]*([+-]?(?:\d*\.\d+|\d+\.?)(?:[eE][+-]?\d+)?)")
FLAG = re.compile(r"[\s,]*([01])")

def normalize(d):
    out = []
    for command, args in re.findall(r"([MmLlHhVvCcSsQqTtAaZz])([^MmLlHhVvCcSsQqTtAaZz]*)", d):
        out.append(command)
        pos, i = 0, 0
        while args[pos:].strip(" ,\n\t"):
            flag = command in "Aa" and i % 7 in (3, 4)
            m = (FLAG if flag else NUMBER).match(args, pos)
            assert m, (command, args[pos:])
            out.append(m[1])
            pos, i = m.end(), i + 1
    return " ".join(out)

def parts(name):
    text = (src / "assets" / name).read_text()
    return [{"slug": block.split('"')[0], "paths": [normalize(d) for d in re.findall(r'"([Mm][^"]+)"', block)]}
            for block in re.split(r'slug: "', text)[1:]]

outline = re.findall(r'\bd="([^"]+)"', (src / "components/SvgMaleWrapper.tsx").read_text())
data = {"front": {"outline": normalize(outline[0]), "parts": parts("bodyFront.ts")},
        "back": {"outline": normalize(outline[1]), "parts": parts("bodyBack.ts")}}
assets.mkdir(parents=True, exist_ok=True)
(assets / "body.json").write_text(json.dumps(data))
shutil.copy(src / "LICENSE", assets / "body-LICENSE.txt")
print({side: len(v["parts"]) for side, v in data.items()})
