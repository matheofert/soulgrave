"""Petit atelier de modèles Minecraft : on décrit des boîtes, il en sort un JSON `elements` + ses planches de texture.

Principes :
 * 1 pixel de texture = 1 unité de modèle, partout ;
 * chaque face visible est peinte pour elle-même : motif de matière dessiné à la main (art.py), arête éclairée
   en haut à gauche, arête sombre en bas à droite, ombre de contact là où deux volumes se touchent ;
 * faces totalement cachées supprimées, faces identiques partagées dans la planche.
"""
import json, math, os
import numpy as np
from PIL import Image
import art

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/soulgrave")
FACES = ("north", "south", "west", "east", "up", "down")
NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
UAX = {"north": (-1, 0, 0), "south": (1, 0, 0), "west": (0, 0, 1), "east": (0, 0, -1), "up": (1, 0, 0), "down": (1, 0, 0)}
VAX = {"north": (0, -1, 0), "south": (0, -1, 0), "west": (0, -1, 0), "east": (0, -1, 0), "up": (0, 0, 1), "down": (0, 0, -1)}


def corner(face, a, b):
    """Coin haut-gauche de la texture d'une face."""
    n, u, v = (np.array(t[face], float) for t in (NORMAL, UAX, VAX))
    p = np.zeros(3)
    for d in (n, ):
        p += np.where(d > 0, b, 0) + np.where(d < 0, a, 0)
    for d in (u, v):
        p += np.where(d > 0, a, 0) + np.where(d < 0, b, 0)
    return p


class El:
    def __init__(s, name, a, b, mat, rot=None, shade=True, mats=None, decals=None, skip=(), group=None, shift=0, sheet=None, bevel=True, rows=None):
        s.name, s.a, s.b, s.mat = name, np.array(a, float), np.array(b, float), mat
        assert (s.b > s.a).all(), name
        s.rot, s.shade, s.mats, s.decals = rot, shade, mats or {}, decals or {}
        s.skip, s.group, s.shift, s.sheet, s.bevel, s.rows = skip, group, shift, sheet, bevel, rows
        s.faces = {}

    def size(s, face):
        d = s.b - s.a
        return tuple(float(abs(np.dot(d, np.abs(ax[face])))) for ax in (UAX, VAX))


class Model:
    def __init__(s, name, front="north", kind="block"):
        s.name, s.front, s.kind, s.els, s.grp = name, front, kind, [], None
        s.sheets, s.display, s.extra = {}, None, {}

    def group(s, g): s.grp = g; return s

    def box(s, name, a, b, mat, **k):
        k.setdefault("group", s.grp)
        e = El(name, a, b, mat, **k); s.els.append(e); return e

    # ---- volumes ----------------------------------------------------------------
    def _grids(s):
        s.grids = {}
        for e in s.els:
            e.aligned = np.allclose(np.r_[e.a, e.b] * 2, np.round(np.r_[e.a, e.b] * 2))
            e.key = e.rot if e.aligned else ("solo", id(e))
            g = s.grids.setdefault(e.key, np.zeros((98, 98, 98), bool))
            if e.aligned:
                i, j = ((e.a + 16) * 2 + 1).astype(int), ((e.b + 16) * 2 + 1).astype(int)
                g[i[0]:j[0], i[1]:j[1], i[2]:j[2]] = True

    def _solid(s, e, p):
        i = np.floor((np.asarray(p) + 16) * 2 + 1).astype(int)
        return bool(s.grids[e.key][tuple(np.clip(i, 0, 97))])

    # ---- peinture ---------------------------------------------------------------
    def _paint(s, e, face):
        n, u, v = (np.array(t[face], float) for t in (NORMAL, UAX, VAX))
        w, h = e.size(face); W, H = math.ceil(w - 1e-6), math.ceil(h - 1e-6)
        mat = art.MATERIALS[e.mats.get(face, e.mat)]
        p0 = corner(face, e.a, e.b)
        idx = np.zeros((H, W), int); vis = 0
        flip = -1 if (face in ("up", "down") and s.front == "north") else 1
        for y in range(H):
            for x in range(W):
                cx, cy = min(x + .5, (x + w) / 2 if x + 1 > w else x + .5), min(y + .5, (y + h) / 2 if y + 1 > h else y + .5)
                hx, hy = min(1, w - x) / 2, min(1, h - y) / 2
                p = p0 + u * cx + v * cy
                k = mat["base"]
                if mat["tile"] is not None:
                    q = int(math.floor(np.dot(p, np.abs(n)) + .01))
                    tu = int(math.floor(np.dot(p, u))) + 5 * q; tv = int(math.floor(np.dot(p, v))) + 3 * q
                    k = mat["tile"][tv % len(mat["tile"])][tu % len(mat["tile"][0])]
                k += e.shift
                if e.aligned:
                    for sx in (-.25, .25):
                        for sy in (-.25, .25):
                            vis += not s._solid(e, p + n * .25 + u * sx * 2 * hx + v * sy * 2 * hy)
                    if e.bevel:
                        hi = lo = con = False
                        for d, r, lit in ((-u, hx, flip > 0), (u, hx, flip < 0), (-v, hy, flip > 0), (v, hy, flip < 0)):
                            o = p + d * (r + .25)
                            t = u if abs(np.dot(d, v)) else v
                            if s._solid(e, o + n * .25 + t * .1): con = True
                            elif not s._solid(e, o - n * .25 + t * .1):
                                if lit: hi = True
                                else: lo = True
                        if con: k -= 1
                        elif hi and not lo: k += mat["hi"]
                        elif lo and not hi: k -= mat["lo"]
                else:
                    vis += 1
                    if e.bevel:
                        hi, lo = x == 0 or y == 0, x == W - 1 or y == H - 1
                        k += mat["hi"] if hi and not lo else -mat["lo"] if lo and not hi else 0
                idx[y, x] = k
        if not vis: return None
        ramp = mat["ramp"]; idx = np.clip(idx, 0, len(ramp) - 1)
        img = np.array([[ramp[i] for i in r] for r in idx], np.uint8)
        view = img[::-1, ::-1] if flip < 0 else img          # repère du joueur qui regarde la façade
        vidx = idx[::-1, ::-1] if flip < 0 else idx
        dl = list(e.decals.get(face, []))
        if e.rows: dl.insert(0, (0, 0, [r * W for r in (e.rows * H)[:H]] if face not in ("up", "down") else [e.rows[0 if face == "up" else -1] * W] * H))
        for dx, dy, rows in dl:
            for j, r in enumerate(rows):
                for i, c in enumerate(r):
                    X, Y = dx + i, dy + j
                    if c in ". " or not (0 <= X < W and 0 <= Y < H): continue
                    if c in "+-=": view[Y, X] = ramp[int(np.clip(vidx[Y, X] + {"+": 1, "-": -1, "=": -2}[c], 0, len(ramp) - 1))]
                    elif c.isdigit(): view[Y, X] = ramp[int(c)]
                    elif c == "%": view[Y, X] = art.NIGHT[1]      # incrustation sombre
                    else: view[Y, X] = art.LETTERS[c]
        return img

    # ---- planches ---------------------------------------------------------------
    def _place(s, sheet, img):
        H, W = img.shape[:2]; S = art.SHEET
        for k in range(8):
            key = sheet + ("" if k == 0 else "_" + "bcdefgh"[k - 1])
            px, occ = s.sheets.setdefault(key, (np.zeros((S, S, 3), np.uint8), np.zeros((S, S), bool)))
            for y in range(S - H + 1):
                for x in range(S - W + 1):
                    if occ[y:y + H, x:x + W].all() and (px[y:y + H, x:x + W] == img).all(): return key, x, y
            for y in range(S - H + 1):
                for x in range(S - W + 1):
                    if not occ[y:y + H, x:x + W].any():
                        px[y:y + H, x:x + W] = img; occ[y:y + H, x:x + W] = True
                        return key, x, y
        raise RuntimeError("planche pleine " + s.name)

    def build(s):
        s._grids(); jobs = []
        for e in s.els:
            for f in FACES:
                if f in e.skip: continue
                im = s._paint(e, f)
                if im is not None: jobs.append((e, f, im))
        jobs.sort(key=lambda j: (-j[2].shape[0], -j[2].shape[1]))
        for e, f, im in jobs:
            e.faces[f] = s._place(e.sheet or s.name, im)
        return s

    def tex(s, key): return f"soulgrave:{s.kind}/{key}"

    def elements(s):
        out, k = [], 16 / art.SHEET
        num = lambda c: int(c) if float(c).is_integer() else round(float(c), 4)
        for e in s.els:
            j = {"name": e.name, "from": [num(c) for c in e.a], "to": [num(c) for c in e.b]}
            if e.rot: j["rotation"] = {"angle": num(e.rot[1]), "axis": e.rot[0], "origin": [num(c) for c in e.rot[2]]}
            if not e.shade: j["shade"] = False
            j["faces"] = {}
            for f in FACES:
                if f not in e.faces: continue
                key, x, y = e.faces[f]; w, h = e.size(f)
                d = {"uv": [num(c * k) for c in (x, y, x + w, y + h)], "texture": "#" + s.ref(key)}
                if s.kind == "block" and not e.rot:
                    ax = int(np.argmax(np.abs(NORMAL[f]))); pos = NORMAL[f][ax] > 0
                    if (e.b[ax] == 16 if pos else e.a[ax] == 0): d["cullface"] = f
                j["faces"][f] = d
            out.append(j)
        return out

    def ref(s, key): return str(sorted(s.sheets).index(key))

    def json(s):
        j = {"credit": "Soulgrave - création originale", "textures": {s.ref(k): s.tex(k) for k in sorted(s.sheets)}}
        j["textures"]["particle"] = s.tex(sorted(s.sheets)[0])
        j.update(s.extra)
        j["elements"] = s.elements()
        if s.display: j["display"] = s.display
        g = {}
        for i, e in enumerate(s.els): g.setdefault(e.group or "modele", []).append(i)
        j["groups"] = [{"name": n, "origin": [8, 8, 8], "color": c % 8, "children": ch} for c, (n, ch) in enumerate(g.items())]
        return j

    def save_sheets(s, bases=None):
        for key, (px, occ) in s.sheets.items():
            im = px.copy()
            # fond uni (couleur médiane de la planche) : pas de trou transparent, pas de bavure au mip-mapping
            cols, n = np.unique(px[occ].reshape(-1, 3), axis=0, return_counts=True)
            im[~occ] = cols[n.argmax()]
            a = np.dstack([im, np.full(occ.shape, 255, np.uint8)])
            Image.fromarray(a, "RGBA").save(os.path.join(ASSETS, "textures", s.kind, key + ".png"))


def dump(path, obj):
    """JSON lisible : indentation, mais listes numériques et faces sur une ligne."""
    def f(o, d):
        t = "  " * d
        if isinstance(o, dict):
            if o and all(not isinstance(v, dict) and not (isinstance(v, list) and v and not isinstance(v[0], (int, float))) for v in o.values()) and len(json.dumps(o)) < 130:
                return json.dumps(o, ensure_ascii=False)
            return "{\n" + ",\n".join(f'{t}  {json.dumps(k, ensure_ascii=False)}: {f(v, d + 1)}' for k, v in o.items()) + f"\n{t}}}"
        if isinstance(o, list):
            if not o or isinstance(o[0], (int, float)): return json.dumps(o)
            return "[\n" + ",\n".join(t + "  " + f(v, d + 1) for v in o) + f"\n{t}]"
        return json.dumps(o, ensure_ascii=False)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh: fh.write(f(obj, 0) + "\n")
