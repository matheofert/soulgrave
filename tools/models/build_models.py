"""Génère modèles, textures, blockstate et items. Usage : python3 tools/models/build_models.py"""
import os
from mcmodel import ASSETS, dump
import graves
import items


def main():
    for i, f in enumerate(graves.GRAVES, 1):
        m = f().build(); m.save_sheets()
        j = m.json(); dump(f"{ASSETS}/models/block/{m.name}.json", j)
        print(m.name, len(m.els), "éléments,", sum(len(e.faces) for e in m.els), "faces, planches", [f"{k}:{o.mean():.0%}" for k, (p, o) in m.sheets.items()])
    y = {"north": 0, "east": 90, "south": 180, "west": 270}
    v = {}
    for d in ("north", "south", "east", "west"):
        for l in range(1, 6):
            v[f"facing={d},level={l}"] = {"model": f"soulgrave:block/grave_level_{l}"} | ({"y": y[d]} if y[d] else {})
    dump(f"{ASSETS}/blockstates/grave.json", {"variants": v})


if __name__ == "__main__":
    main()
    items.main()
