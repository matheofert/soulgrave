"""Rendu hors ligne des vrais JSON/PNG : parents, textures, UV, rotations, display, ombrage Minecraft, z-buffer."""
import json, math, os, sys
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/soulgrave")
OVERLAY = os.path.join(ROOT, "versions/1.21.1/src/main/resources/assets/soulgrave")
_tex = {}


def load_model(ref, overlay=False):
    ref = ref.split(":")[-1]; chain = []
    while ref:
        p = os.path.join(ASSETS, "models", ref + ".json")
        if overlay and os.path.exists(os.path.join(OVERLAY, "models", ref + ".json")): p = os.path.join(OVERLAY, "models", ref + ".json")
        j = json.load(open(p)); chain.append(j)
        ref = j["parent"].split(":")[-1] if "parent" in j else None
    m = {"textures": {}, "display": {}, "elements": None, "gui_light": None}
    for j in chain:
        for k, v in j.get("textures", {}).items(): m["textures"].setdefault(k, v)
        for k, v in j.get("display", {}).items(): m["display"].setdefault(k, v)
        if m["elements"] is None: m["elements"] = j.get("elements")
        m["gui_light"] = m["gui_light"] or j.get("gui_light")
    m["gui_light"] = m["gui_light"] or "side"
    return m


def texture(m, ref):
    while ref.startswith("#"): ref = m["textures"][ref[1:]]
    if ref not in _tex:
        _tex[ref] = np.array(Image.open(os.path.join(ASSETS, "textures", ref.split(":")[1] + ".png")).convert("RGBA"))
    return _tex[ref]


def rot(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis], float)


def quads(m):
    for e in m["elements"]:
        a, b = np.array(e["from"], float), np.array(e["to"], float)
        x1, y1, z1 = a; x2, y2, z2 = b
        C = {"north": [(x2, y2, z1), (x1, y2, z1), (x2, y1, z1)], "south": [(x1, y2, z2), (x2, y2, z2), (x1, y1, z2)],
             "west": [(x1, y2, z1), (x1, y2, z2), (x1, y1, z1)], "east": [(x2, y2, z2), (x2, y2, z1), (x2, y1, z2)],
             "up": [(x1, y2, z1), (x2, y2, z1), (x1, y2, z2)], "down": [(x1, y1, z2), (x2, y1, z2), (x1, y1, z1)]}
        r = e.get("rotation"); R = rot(r["axis"], r["angle"]) if r else np.eye(3); o = np.array(r["origin"] if r else (0, 0, 0), float)
        for f, d in e["faces"].items():
            P = np.array(C[f], float); P = (P - o) @ R.T + o
            n = np.cross(P[2] - P[0], P[1] - P[0]); n /= np.linalg.norm(n)
            yield P, n, d, e.get("shade", True)


class Canvas:
    def __init__(s, w, h, ss=4):
        s.w, s.h, s.ss = w * ss, h * ss, ss
        s.rgb = np.zeros((s.h, s.w, 3), np.float32); s.a = np.zeros((s.h, s.w), np.float32); s.z = np.full((s.h, s.w), -1e9, np.float32)

    def quad(s, P, uv, tex, light):
        """P : 3 coins (haut-gauche, haut-droit, bas-gauche) en (x écran, y écran, profondeur, w)."""
        P = np.asarray(P, float).copy(); P[:, 0] *= s.ss; P[:, 1] *= s.ss
        if (P[:, 3] <= .01).any(): return
        H = P * P[:, 3:4]; H[:, 3] = P[:, 3]; H[:, 2] = P[:, 2]
        M = np.array([H[1] - H[0], H[2] - H[0], H[0]])          # lignes : E1, E2, P0
        A = M[:, [0, 1, 3]].T
        if abs(np.linalg.det(A)) < 1e-9: return
        I = np.linalg.inv(A)
        c4 = np.vstack([H, H[1] + H[2] - H[0]]); X, Y = c4[:, 0] / c4[:, 3], c4[:, 1] / c4[:, 3]
        x0, x1 = max(0, int(X.min()) - 1), min(s.w, int(X.max()) + 2); y0, y1 = max(0, int(Y.min()) - 1), min(s.h, int(Y.max()) + 2)
        if x0 >= x1 or y0 >= y1: return
        gx, gy = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        q = I @ np.stack([gx.ravel(), gy.ravel(), np.ones(gx.size)])
        a, b = (q[0] / q[2]).reshape(gx.shape), (q[1] / q[2]).reshape(gx.shape)
        z = H[0, 2] + a * (H[1, 2] - H[0, 2]) + b * (H[2, 2] - H[0, 2])
        th, tw = tex.shape[:2]; u = (uv[0] + a * (uv[2] - uv[0])) / 16 * tw; v = (uv[1] + b * (uv[3] - uv[1])) / 16 * th
        t = tex[np.clip(np.floor(v), 0, th - 1).astype(int), np.clip(np.floor(u), 0, tw - 1).astype(int)]
        ok = (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1) & (z > s.z[y0:y1, x0:x1]) & (t[..., 3] > 25)
        s.rgb[y0:y1, x0:x1][ok] = t[ok][:, :3] * light; s.a[y0:y1, x0:x1][ok] = 1; s.z[y0:y1, x0:x1][ok] = z[ok]

    def image(s):
        k = s.ss; f = lambda x: x.reshape(s.h // k, k, s.w // k, k, -1).mean((1, 3))
        a = f(s.a); c = f(s.rgb * s.a[..., None]) / np.maximum(a, 1e-6)
        return Image.fromarray(np.dstack([np.clip(c, 0, 255), a * 255]).astype(np.uint8), "RGBA")


def block_shade(n, shade):
    if not shade: return 1.
    i = int(np.argmax(np.abs(n))); return (.6, 1. if n[1] > 0 else .5, .8)[i]


def _norm(v): v = np.array(v, float); return v / np.linalg.norm(v)


L0, L1 = _norm((.2, 1, -.7)), _norm((-.2, 1, .7))
_flip = np.diag([1., -1., 1.])
_ryxz = lambda y, x: rot("y", math.degrees(y)) @ rot("x", math.degrees(x))
_A = _flip @ rot("y", -22.5) @ rot("x", 135)                 # éclairage gui « front »
_B = _ryxz(1.0821041, 3.2375858) @ _ryxz(-math.pi / 8, math.pi * 3 / 4)  # éclairage gui « side »


def gui_shade(n, mode):
    """n en repère écran (y vers le haut). Reproduction approchée des deux lampes d'inventaire."""
    A = _A if mode == "front" else _B
    m = np.array([n[0], n[1], n[2]])
    return min(1., .4 + .6 * sum(max(0., float((A @ l) @ m)) for l in (L0, L1)))


def disp(m, slot):
    d = m["display"].get(slot, {}); r = d.get("rotation", (0, 0, 0))
    return rot("x", r[0]) @ rot("y", r[1]) @ rot("z", r[2]) * np.array(d.get("scale", (1, 1, 1)), float), np.array(d.get("translation", (0, 0, 0)), float), rot("x", r[0]) @ rot("y", r[1]) @ rot("z", r[2])


def render_gui(ref, px=128, overlay=False, slot="gui", ss=None):
    m = load_model(ref, overlay); S, T, R = disp(m, slot); c = Canvas(px, px, ss or max(1, 512 // px)); k = px / 16
    for P, n, f, sh in quads(m):
        n = R @ n
        if n[2] <= 1e-6: continue
        Q = (P - 8) @ S.T + T
        c.quad(np.c_[(Q[:, 0] + 8) * k, (8 - Q[:, 1]) * k, Q[:, 2], np.ones(3)], f["uv"], texture(m, f["texture"]), gui_shade(n, m["gui_light"]))
    return c.image()


class Scene:
    """Caméra perspective ou orthographique ; repère en 1/16 de bloc."""
    def __init__(s, w, h, yaw, pitch, dist=None, scale=8, target=(8, 7, 8), fov=70, ss=4):
        s.c = Canvas(w, h, ss); s.w, s.h = w, h
        s.V = rot("x", pitch) @ rot("y", yaw); s.t = np.array(target, float); s.d, s.k = dist, scale
        s.f = h / 2 / math.tan(math.radians(fov / 2))

    def add(s, m, M=np.eye(3), t=(0, 0, 0), piv=(8, 8, 8), light=None):
        piv = np.array(piv, float)
        for P, n, f, sh in quads(m):
            W = (P - piv) @ M.T + piv + np.array(t, float); nn = M @ n / np.linalg.norm(M @ n)
            Q = (W - s.t) @ s.V.T; nv = s.V @ nn
            if s.d is None:
                if nv[2] <= 1e-6: continue
                sc = np.c_[s.w / 2 + Q[:, 0] * s.k, s.h / 2 - Q[:, 1] * s.k, Q[:, 2], np.ones(3)]
            else:
                w = s.d - Q[:, 2]
                if np.dot(nv, Q[0] - np.array([0, 0, s.d])) >= 0 or (w <= .05).any(): continue
                sc = np.c_[s.w / 2 + Q[:, 0] / w * s.f, s.h / 2 - Q[:, 1] / w * s.f, Q[:, 2], w]
            s.c.quad(sc, f["uv"], texture(m, f["texture"]), (light or block_shade)(nn, sh))

    def image(s): return s.c.image()


def render_block(ref, yaw, pitch=28, px=420, scale=15, target=(8, 7.5, 8)):
    s = Scene(px, px, yaw, pitch, scale=scale, target=target); s.add(load_model(ref)); return s.image()


def on(im, bg=(43, 45, 52)):
    b = Image.new("RGBA", im.size, bg + (255,)); b.alpha_composite(im); return b


def grid(ims, cols, pad=8, bg=(43, 45, 52)):
    w, h = max(i.width for i in ims), max(i.height for i in ims); r = -(-len(ims) // cols)
    o = Image.new("RGBA", (cols * (w + pad) + pad, r * (h + pad) + pad), bg + (255,))
    for i, im in enumerate(ims): o.alpha_composite(im, (pad + i % cols * (w + pad), pad + i // cols * (h + pad)))
    return o
