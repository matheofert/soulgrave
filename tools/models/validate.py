"""Validateur : format commun 1.21.1 -> 26.3, UV, densité, opacité, recouvrements, références. Code retour 1 si erreur."""
import glob, json, os, sys
import numpy as np
from PIL import Image
import render as R
from mcmodel import NORMAL, UAX, VAX
err = []; A, O = R.ASSETS, R.OVERLAY
SLOTS = {"gui", "ground", "fixed", "head", "thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand", "firstperson_lefthand"}
KEYS = {"name", "from", "to", "rotation", "shade", "faces"}


def E(c, *m):
    if not c: err.append(" ".join(map(str, m)))


def overlap(P, Q):
    """Axes séparateurs : deux rectangles coplanaires se recouvrent-ils ?"""
    A, B = (np.vstack([X, X[1] + X[2] - X[0]]) for X in (P, Q))
    return all(min((A @ x).max(), (B @ x).max()) - max((A @ x).min(), (B @ x).min()) > .02 for X in (P, Q) for x in ((X[1] - X[0]) / np.linalg.norm(X[1] - X[0]), (X[2] - X[0]) / np.linalg.norm(X[2] - X[0])))


def exists(ref, d="models", ext=".json"):
    ns, p = ref.split(":"); return ns == "soulgrave" and os.path.exists(f"{A}/{d}/{p}{ext}")


def check_model(path, overlay=False):
    ref = path.split("/models/")[1][:-5]; j = json.load(open(path)); m = R.load_model(ref, overlay); block = ref.startswith("block/")
    w = ref + (" (1.21.1)" if overlay else "")
    if "parent" in j: E(exists(j["parent"]), w, "parent absent", j["parent"])
    if not m["elements"]: E("base" in ref, w, "sans elements"); return
    E("particle" in m["textures"], w, "particle manquant")
    kinds = set()
    for k, t in m["textures"].items():
        if t.startswith("#"): continue
        E(t.startswith(("soulgrave:block/", "soulgrave:item/")) and exists(t, "textures", ".png"), w, "texture", t); kinds.add(t.split(":")[1].split("/")[0])
        im = R.texture(m, t); E(im.shape[0] == im.shape[1] and im.shape[0] in (16, 32), w, t, "taille", im.shape); E((im[..., 3] == 255).all(), w, t, "non opaque")
    if ref != "item/grave": E(kinds == {"block" if block else "item"}, w, "mélange d'atlas", kinds)
    for e in m["elements"]:
        n = f'{w}/{e.get("name")}'; a, b = np.array(e["from"], float), np.array(e["to"], float)
        E(set(e) <= KEYS, n, "clé inconnue", set(e) - KEYS); E((a >= -16).all() and (b <= 32).all() and (b > a).all(), n, "bornes")
        r = e.get("rotation")
        if r: E(set(r) == {"origin", "axis", "angle"} and r["axis"] in "xyz" and r["angle"] in (-45, -22.5, 0, 22.5, 45), n, "rotation", r)
        E(e["faces"], n, "aucune face")
        for f, d in e["faces"].items():
            uv = d["uv"]; E(all(0 <= c <= 16 for c in uv) and uv[2] > uv[0] and uv[3] > uv[1], n, f, "uv", uv)
            t = R.texture(m, d["texture"]); s = b - a; k = t.shape[0] / 16
            for q, ax in ((0, UAX), (1, VAX)):
                L = abs(np.dot(s, ax[f])); E(abs((uv[q + 2] - uv[q]) * k - L) < .02, n, f, "densité", (uv[q + 2] - uv[q]) * k, L)
            i = int(np.argmax(np.abs(NORMAL[f]))); pos = sum(NORMAL[f]) > 0; pl = (b if pos else a)[i]
            if "cullface" in d: E(d["cullface"] == f and not r and pl == (16 if pos else 0), n, "cullface", f)
    fs = [(P, nn, e["name"]) for e in m["elements"] for P, nn, d, _ in R.quads({"elements": [e]})]
    for i, (P, n1, a1) in enumerate(fs):
        for Q, n2, a2 in fs[:i]:
            if a1 != a2 and np.dot(n1, n2) > .9999 and abs(np.dot(n1, P[0] - Q[0])) < 1e-3 and overlap(P, Q): E(False, w, "z-fighting", a1, "/", a2, n1.round(2).tolist())
    E(set(m["display"]) <= SLOTS, w, "display", set(m["display"]))
    if not block:
        E({"gui", "ground", "fixed", "thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand", "firstperson_lefthand"} <= set(m["display"]), w, "display incomplet")
        for s, d in m["display"].items():
            E(all(abs(c) <= 80 for c in d.get("translation", [0])) and all(0 < c <= 4 for c in d.get("scale", [1])), w, s, "display hors limites")
    for o in j.get("overrides", []): E(exists(o["model"]), w, "override", o["model"])


def models_in(o):
    if isinstance(o, dict):
        if isinstance(o.get("model"), str): yield o["model"]
        for v in o.values(): yield from models_in(v)
    elif isinstance(o, list):
        for v in o: yield from models_in(v)


def main():
    ms = sorted(glob.glob(f"{A}/models/**/*.json", recursive=True))
    for p in ms: check_model(p)
    for p in glob.glob(f"{O}/models/**/*.json", recursive=True): check_model(p, True)
    bs = json.load(open(f"{A}/blockstates/grave.json"))["variants"]
    E(set(bs) == {f"facing={d},level={l}" for d in ("north", "south", "east", "west") for l in range(1, 6)}, "blockstates incomplet")
    for k, v in bs.items(): E(exists(v["model"]) and v.get("y", 0) == {"north": 0, "east": 90, "south": 180, "west": 270}[k.split(",")[0][7:]], "blockstate", k)
    it = sorted(glob.glob(f"{A}/items/*.json"))
    for p in it:
        r = list(models_in(json.load(open(p)))); E(r, p, "vide")
        for x in r: E(exists(x), p, "modèle", x)
    # boussole : les deux formats doivent choisir la même direction
    c = f"{A}/items/death_compass.json"
    if os.path.exists(f"{A}/models/item/death_compass_00.json"):
        en = json.load(open(c))["model"]["entries"]; ov = json.load(open(f"{O}/models/item/death_compass.json"))["overrides"]
        for v in np.arange(0, 1, .001):
            want = f"soulgrave:item/death_compass_{int(v * 16 + .5) % 16:02d}"
            g1 = [x["model"]["model"] for x in en if v >= x["threshold"]][-1]; g2 = [x["model"] for x in ov if v >= x["predicate"]["angle"]][-1]
            if min(abs(v * 16 % 1 - .5), 1) > .02: E(g1 == want == g2, "boussole", v, g1, g2, want)
    used = {t.split(":")[1] for p in ms for t in json.load(open(p)).get("textures", {}).values() if ":" in t}
    for p in glob.glob(f"{A}/textures/[bi]*/*.png"): E(p.split("/textures/")[1][:-4] in used, "texture inutilisée", p)
    print(f"{len(ms)} modèles, {len(bs)} variantes, {len(it)} items : {len(err)} erreur(s)")
    for e in err[:60]: print("  -", e)
    return 1 if err else 0


if __name__ == "__main__": sys.exit(main())
