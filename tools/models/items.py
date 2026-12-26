"""Objets tenus : clef, passe-partout, tablette, éclat d'âme, boussole (16 directions). Façade au SUD (+Z)."""
import math, os
from PIL import Image
import numpy as np
from mcmodel import ASSETS, ROOT, Model, dump
import art


def T(r=(0, 0, 0), t=(0, 0, 0), s=1): return {"rotation": list(r), "translation": list(t), "scale": [s, s, s]}


def held_tool(gui, s=.85, dy=0, fp=.55):
    """Objet long, dressé selon Y, tenu par le bas comme un outil."""
    return {"gui": gui, "ground": T((0, 0, -45), (0, 2, 0), .5 * s / .85), "fixed": T((0, 180, 45), (0, 0, 0), .85 * s / .85),
            "thirdperson_righthand": T((0, -90, 10), (0, 4 + dy, .5), s), "thirdperson_lefthand": T((0, 90, -10), (0, 4 + dy, .5), s),
            # le jeu inverse lui-même Y, Z et la translation X pour la main gauche : mêmes valeurs des deux côtés
            "firstperson_righthand": T((-22, -18, 24), (-2.2, 4.2, 0), fp), "firstperson_lefthand": T((-22, -18, 24), (-2.2, 4.2, 0), fp)}


def held_flat(gui, fp=None):
    """Objet plat que le joueur regarde."""
    fp = fp or T((-20, -20, 0), (-1.5, 5, 0), .55)
    return {"gui": gui, "ground": T((0, 0, 0), (0, 2, 0), .5), "fixed": T((0, 180, 0), (0, 0, 0), 1),
            "thirdperson_righthand": T((0, 0, 0), (0, 3, 1), .55), "thirdperson_lefthand": T((0, 0, 0), (0, 3, 1), .55),
            "firstperson_righthand": fp, "firstperson_lefthand": fp}


def item(name): m = Model(name, "south", "item"); m.extra = {"gui_light": "front"}; return m


def grave_key():
    m = item("grave_key")
    m.group("anneau")
    m.box("anneau_bas", (6, -1, 7), (10, 0, 9), "gold")
    m.box("anneau_bas_2", (5, 0, 7), (11, 1, 9), "gold")
    m.box("anneau_haut_2", (5, 5, 7), (11, 6, 9), "gold")
    m.box("anneau_haut", (6, 6, 7), (10, 7, 9), "gold")
    m.box("anneau_gauche", (4, 1, 7), (6, 5, 9), "gold")
    m.box("anneau_droit", (10, 1, 7), (12, 5, 9), "gold")
    m.group("tige")
    m.box("collet", (6.5, 7, 6.5), (9.5, 8, 9.5), "gold", shift=1)
    m.box("tige", (7, 8, 7), (9, 19, 9), "iron", shift=1)
    m.box("bague", (6.5, 9, 6.5), (9.5, 10, 9.5), "iron")
    m.group("panneton")
    m.box("croix_bras", (9, 14, 7.5), (15, 16, 8.5), "iron", shift=1)
    m.box("croix_montant_haut", (11, 16, 7.5), (13, 18, 8.5), "iron", shift=1)
    m.box("croix_montant_bas", (11, 9, 7.5), (13, 14, 8.5), "iron", shift=1)
    m.box("ame", (11.5, 14.5, 7), (12.5, 15.5, 9), "flame", shade=False)
    m.display = held_tool(T((20, -25, -45), (-1, -1, 0), .86))
    return m


def master_key():
    m = item("master_key")
    m.group("anneau")
    m.box("anneau_bas", (6, -2, 6.5), (10, 0, 9.5), "gold")
    m.box("anneau_haut", (6, 6, 6.5), (10, 8, 9.5), "gold")
    m.box("anneau_gauche", (3, 0, 6.5), (5, 6, 9.5), "gold")
    m.box("anneau_droit", (11, 0, 6.5), (13, 6, 9.5), "gold")
    for n, x, y in (("bg", 4, -1), ("bd", 10, -1), ("hg", 4, 6), ("hd", 10, 6)):
        m.box("angle_" + n, (x, y, 7), (x + 2, y + 1, 9), "night", shift=1)
    m.box("pointe_gauche", (2, 2, 7), (3, 4, 9), "gold", shift=1)
    m.box("pointe_droite", (13, 2, 7), (14, 4, 9), "gold", shift=1)
    m.box("pointe_bas", (7, -3, 7), (9, -2, 9), "gold", shift=1)
    r = ("z", 45, (8, 3, 8))
    m.box("gemme", (6, 1, 6), (10, 5, 10), "flame", rot=r, shade=False, decals={"south": [(0, 0, ["eedd", "eddc", "ddcc", "dccb"])], "north": [(0, 0, ["eedd", "eddc", "ddcc", "dccb"])]})
    m.group("tige")
    m.box("collet", (6, 8, 6), (10, 9, 10), "gold", shift=1)
    m.box("tige", (7, 9, 7), (9, 18.5, 9), "night", shift=2)
    m.box("bague_1", (6.5, 10, 6.5), (9.5, 11, 9.5), "gold")
    m.box("bague_2", (6.5, 18, 6.5), (9.5, 19, 9.5), "gold")
    m.box("couronne_g", (6.5, 19, 7), (7.5, 21, 9), "gold", shift=1)
    m.box("couronne_d", (8.5, 19, 7), (9.5, 21, 9), "gold", shift=1)
    m.group("panneton")
    m.box("stele", (10, 12, 7), (15, 17, 9), "night", shift=1, decals={"south": [(0, 0, [".hhh.", "h.c.h", "hcdch", "hdedh", "hhhhh"])], "north": [(0, 0, [".hhh.", "h.c.h", "hcdch", "hdedh", "hhhhh"])]})
    m.box("stele_sommet", (11, 17, 7), (14, 18, 9), "gold")
    m.box("attache", (9, 13, 7.5), (10, 16, 8.5), "gold")
    m.display = held_tool(T((20, -25, -45), (-.9, -.9, 0), .76), .78, .5, .5)
    return m


SPIRAL = """
..cccccc..
..c....c..
..c.dd.c..
..d.e..d..
..d.dddd..
..d.......
..........
.d.d.dd.d.
.dd...d.d.
..d.dd..dd
..........""".split()


def recall_tablet():
    m = item("recall_tablet")
    m.group("pierre")
    m.box("corps", (3, 3, 6.5), (13, 12, 9.5), "slab", decals={"south": [(0, 0, SPIRAL[:9])], "north": [(3, 2, ["-..-", ".--.", ".--.", "-..-"])]})
    m.box("pied", (3, 1, 6.5), (11, 3, 9.5), "slab", decals={"south": [(0, 0, SPIRAL[9:])]})
    m.box("epaule", (4, 12, 6.5), (12, 14, 9.5), "slab", decals={"south": [(1, 0, ["......", "......"])]})
    m.box("sommet", (6, 14, 6.5), (11, 15, 9.5), "slab")
    m.group("eclat")
    m.box("eclat", (11.5, .5, 7), (13.5, 2.5, 9), "slab", rot=("z", 22.5, (12.5, 1.5, 8)))
    m.display = held_flat(T((12, -22, 0), (-.2, .1, 0), .98))
    return m


def shard(m, n, x, y, th, w, L, z=8, lit="edcc", tip=("ee", "ec"), sh=0):
    """Éclat pointu incliné de th degrés vers la droite : prisme + losange (dont la moitié basse est noyée)."""
    o = ("z", -th, (x, y, z)); d = w / 2
    m.box(n, (x - d, y, z - d), (x + d, y + L, z + d), "flame", rot=o, shade=False, rows=[lit[:w]], skip=() ,
          mats={}, decals={"west": [(0, 0, ["d" * w] * 12)], "east": [(0, 0, ["b" * w] * 12)], "down": [(0, 0, ["b" * w] * w)]})
    a = math.radians(th); cx, cy = x + math.sin(a) * L, y + math.cos(a) * L; q = w / math.sqrt(2) / 2
    t = 45 - th
    while t > 45: t -= 90
    k = round(cx - q, 3), round(cy - q, 3)
    half = {"south": [(0, 0, list(tip))], "north": [(0, 0, list(tip))]}
    m.box(n + "_pointe", (k[0], k[1], z - d + .25), (round(k[0] + 2 * q, 3), round(k[1] + 2 * q, 3), z + d - .25), "flame",
          rot=("z", t, (round(cx, 3), round(cy, 3), z)), shade=False, bevel=False, decals=half)


def soul_fragment():
    m = item("soul_fragment")
    m.group("eclats")
    shard(m, "eclat_gauche", 6.5, 2.5, -45, 2, 4, 9.5, "db", ("dc", "cb"))
    shard(m, "eclat_droit", 11, 1.75, 45, 2, 2.5, 8.25, "db", ("dc", "cb"))
    shard(m, "eclat_moyen", 6.5, 2.5, -22.5, 3, 7, 7.7, "dcb", ("ded", "ddc", "dcb"))
    shard(m, "eclat_grand", 8.5, 1.5, 22.5, 4, 11, 8, "eddc", ("eed", "edd", "ddc"))
    m.group("gangue")
    m.box("gangue_1", (6, 1, 5.5), (10, 3, 11), "gemdark", rot=("z", 22.5, (8, 2, 8)))
    m.box("gangue_2", (9, .5, 6.5), (11.5, 2.5, 10.75), "gemdark", rot=("z", -22.5, (10, 1.5, 8)))
    m.display = held_flat(T((10, -20, 0), (-.4, .9, 0), .99))
    return m


# --- boussole ------------------------------------------------------------------------------
STRIPS = [(1, 2, 5, 11), (2, 3, 3, 13), (3, 5, 2, 14), (5, 11, 1, 15), (11, 13, 2, 14), (13, 14, 3, 13), (14, 15, 5, 11)]
RING = [(1, 2, 5, 11), (2, 3, 3, 13), (3, 4, 2, 5), (3, 4, 11, 14), (4, 5, 2, 4), (4, 5, 12, 14), (5, 11, 1, 3), (5, 11, 13, 15),
        (11, 12, 2, 4), (11, 12, 12, 14), (12, 13, 2, 5), (12, 13, 11, 14), (13, 14, 3, 13), (14, 15, 5, 11)]


def compass(k):
    m = item("death_compass")
    m.group("boitier")
    for i, (y0, y1, x0, x1) in enumerate(STRIPS):
        d = {}
        if i == 3: d = {"south": [(3, 2, ["b", "b"]), (10, 2, ["b", "b"])]}
        if i == 4: d = {"south": [(5, 1, ["bb"])]}
        if i == 2: d = {"south": [(5, 0, ["bb"])]}
        m.box(f"fond_{i}", (x0, y0, 6.5), (x1, y1, 8), "iron", mats={"south": "dial"}, decals=d)
    for i, (y0, y1, x0, x1) in enumerate(RING):
        m.box(f"lunette_{i}", (x0, y0, 8), (x1, y1, 9.5), "iron", shift=1 if y0 > 7 else 0)
    for n, a, b in (("n", (7, 13, 9.5), (9, 14, 10)), ("s", (7, 2, 9.5), (9, 3, 10)), ("o", (2, 7, 9.5), (3, 9, 10)), ("e", (13, 7, 9.5), (14, 9, 10))):
        m.box("clou_" + n, a, b, "gold", shift=1)
    m.box("beliere", (6.5, 15, 7), (9.5, 16.5, 9), "gold")
    m.group("aiguille")
    s = (k + 1) % 4 - 1; q = (k - s) // 4 % 4; r = ("z", -22.5 * s, (8, 8, 8)) if s else None

    def part(n, x0, y0, x1, y1, z0, z1, c):
        pts = [(x0 - 8, y0 - 8), (x1 - 8, y1 - 8)]
        for _ in range(q): pts = [(y, -x) for x, y in pts]           # quart de tour horaire
        xs, ys = sorted(p[0] + 8 for p in pts), sorted(p[1] + 8 for p in pts)
        m.box(n, (xs[0], ys[0], z0), (xs[1], ys[1], z1), "flame", rot=r, shade=False, bevel=False, rows=[c], skip=("north",))
    part("aiguille_corps", 7, 8, 9, 11, 8, 9, "d")
    part("aiguille_pointe", 7.5, 11, 8.5, 12.5, 8, 9, "e")
    part("aiguille_queue", 7.5, 4.5, 8.5, 8, 8, 8.75, "h")
    m.box("pivot", (7.25, 7.25, 8), (8.75, 8.75, 9.5), "gold", shift=1, rot=("z", 45, (8, 8, 8)), skip=("north",))
    m.display = held_flat(T((15, -18, 0), (0, -.5, 0), .93), T((-35, -12, 0), (-1.5, 5, 0), .55))
    return m


def main():
    d = f"{ASSETS}/models/item"
    for f in (grave_key, master_key, recall_tablet, soul_fragment):
        m = f().build(); m.save_sheets(); dump(f"{d}/{m.name}.json", m.json())
        print(m.name, len(m.els), "éléments, planches", [f"{k}:{o.mean():.0%}" for k, (p, o) in m.sheets.items()])
        dump(f"{ASSETS}/items/{m.name}.json", {"model": {"type": "minecraft:model", "model": f"soulgrave:item/{m.name}"}})
    # boussole : une seule planche partagée, un parent commun (textures + display), 16 géométries
    sheets = {}; ms = []
    for k in range(16):
        m = compass(k); m.sheets = sheets; ms.append(m.build())
    ms[0].save_sheets(); print("death_compass", len(ms[0].els), "éléments, planches", [f"{k}:{o.mean():.0%}" for k, (p, o) in sheets.items()])
    j = ms[0].json()
    dump(f"{d}/death_compass_base.json", {k: j[k] for k in ("credit", "gui_light", "textures", "display")})
    for k, m in enumerate(ms):
        j = m.json(); dump(f"{d}/death_compass_{k:02d}.json", {"parent": "soulgrave:item/death_compass_base", "elements": j["elements"], "groups": j["groups"]})
    dump(f"{d}/death_compass.json", {"parent": "soulgrave:item/death_compass_00"})
    ref = lambda k: f"soulgrave:item/death_compass_{k % 16:02d}"
    th = [(0., 0)] + [((k - .5) / 16, k) for k in range(1, 17)]
    dump(f"{ASSETS}/items/death_compass.json", {"model": {"type": "minecraft:range_dispatch", "property": "minecraft:compass", "target": "lodestone", "wobble": True,
         "fallback": {"type": "minecraft:model", "model": ref(0)}, "entries": [{"threshold": t, "model": {"type": "minecraft:model", "model": ref(k)}} for t, k in th]}})
    dump(f"{ROOT}/versions/1.21.1/src/main/resources/assets/soulgrave/models/item/death_compass.json",
         {"parent": ref(0), "overrides": [{"predicate": {"angle": t}, "model": ref(k)} for t, k in th]})
    # tombe en main / inventaire
    side = T((75, 135, 0), (0, 2.5, 0), .375)
    dump(f"{d}/grave.json", {"parent": "soulgrave:block/grave_level_1", "gui_light": "side", "display": {
        "gui": T((28, 145, 0), (0, 1, 0), .62), "ground": T((0, 0, 0), (0, 3, 0), .3), "fixed": T((0, 0, 0), (0, 0, 0), .6),
        "thirdperson_righthand": side, "thirdperson_lefthand": side,
        "firstperson_righthand": T((0, 155, 0), (-1, 4.5, 0), .4), "firstperson_lefthand": T((0, 155, 0), (-1, 4.5, 0), .4)}})
    dump(f"{ASSETS}/items/grave.json", {"model": {"type": "minecraft:model", "model": "soulgrave:item/grave"}})
    wisp()


def wisp():
    """Particule d'ambiance 8x8 (transparence permise : les particules ont leur propre atlas)."""
    rows = "...c....|...cc...|..cdc...|..cddc..|.cdedc..|.cdeedc.|..cddc..|...cc...".split("|")
    im = np.zeros((8, 8, 4), np.uint8)
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c != ".": im[y, x] = art.LETTERS[c] + (255,)
    Image.fromarray(im, "RGBA").save(f"{ASSETS}/textures/particle/grave_ambient.png")
