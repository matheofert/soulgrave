"""Les cinq tombes. Façade au NORD (-Z). Attention : vu de face, la gauche du joueur est du côté +X."""
from mcmodel import Model

# --- marque commune : le feu follet de l'âme ------------------------------------------------
WISP = """
...c...
...cc..
..cdc..
.ccddc.
.cdedc.
.cdedc.
..cdc..""".split()
WISP_OFF = """
...-...
...--..
..-b-..
.--bb-.
.-bcb-.
.-bcb-.
..---..""".split()


def candle(m, x, z, y0, h, base="wax"):
    """Bougie de 2x2 à flamme d'âme."""
    m.box("bougie", (x, y0, z), (x + 2, y0 + h, z + 2), base, skip=("down",),
          decals={"north": [(0, 0, ["w.", "w."])], "up": [(0, 0, ["vw", "tv"])]})
    m.box("flamme", (x + .5, y0 + h, z + .5), (x + 1.5, y0 + h + 2, z + 1.5), "flame", shade=False, rows=["d", "e"], skip=("down",))


def fire(m, x, y, z, big=True):
    """Grande flamme d'âme centrée sur (x, z), posée en y : trois étages décalés, coeur clair en bas."""
    if big:
        m.box("flamme_base", (x - 1.5, y, z - 1.5), (x + 1.5, y + 2, z + 1.5), "flame", shade=False, rows=["cdc", "ded"], skip=("down",))
        m.box("flamme_milieu", (x - 1, y + 2, z - 1), (x + 1, y + 3.5, z + 1), "flame", shade=False, rows=["cc", "cd"], skip=("down",))
        m.box("flamme_pointe", (x - .5, y + 3.5, z - .5), (x + .5, y + 5, z + .5), "flame", shade=False, rows=["c", "c"], skip=("down",))
    else:
        m.box("flamme_base", (x - 1, y, z - 1), (x + 1, y + 1.5, z + 1), "flame", shade=False, rows=["d", "e"], skip=("down",))
        m.box("flamme_pointe", (x - .5, y + 1.5, z - .5), (x + .5, y + 3, z + .5), "flame", shade=False, rows=["c", "d"], skip=("down",))


# (E.rows répète chaque caractère : on accepte donc des lignes complètes)
def bud(m, x, y, z):
    """Fleur d'âme : tige, deux feuilles, bouton lumineux."""
    m.box("fleur_tige", (x, y, z), (x + 1, y + 3, z + 1), "moss", skip=("down",))
    m.box("fleur_feuille_1", (x + 1, y, z), (x + 2, y + 1, z + 1), "moss", shift=1, skip=("down",))
    m.box("fleur_feuille_2", (x - 1, y + 1, z), (x, y + 2, z + 1), "moss", shift=1)
    o = ("y", 45, (x + .5, y, z + .5))
    m.box("fleur_calice", (x - .5, y + 3, z - .5), (x + 1.5, y + 4.5, z + 1.5), "flame", shade=False, rot=o, rows=["dc", "cb"])
    m.box("fleur_coeur", (x, y + 4.5, z), (x + 1, y + 5.5, z + 1), "flame", shade=False, rot=o, rows=["e"], skip=("down",))


def level1():
    m = Model("grave_level_1")
    m.group("tertre")
    m.box("terre_bas", (1, 0, 0), (15, 1, 16), "soil")
    m.box("terre_bas_est", (15, 0, 2), (16, 1, 14), "soil")
    m.box("terre_bas_ouest", (0, 0, 3), (1, 1, 15), "soil")
    m.box("terre_milieu", (2, 1, 1), (14, 2, 14), "soil")
    m.box("terre_haut", (4, 2, 3), (12, 3, 12), "soil")
    m.box("terre_haut_est", (12, 2, 5), (13, 3, 10), "soil")
    m.group("pierres")
    m.box("caillou_1", (13, 1, 1.5), (15, 2.5, 3.5), "stone", rot=("y", 22.5, (14, 1, 2.5)))
    m.box("caillou_2", (1, 1, 3), (3, 2.5, 6), "stone", rot=("y", -22.5, (2, 1, 4)))
    m.box("caillou_3", (13, 1, 11), (15, 2.5, 13), "stone", rot=("y", 45, (14, 1, 12)))
    m.group("croix")
    r = ("z", 22.5, (8, 2, 12.5))
    m.box("montant", (7, 1, 11.5), (9, 16, 13.5), "wood", rot=r, mats={"up": "woodend"}, skip=("down",))
    m.box("traverse", (3, 10, 11), (13, 12, 13), "woodh", rot=r, mats={"east": "woodend", "west": "woodend"},
          decals={"north": [(1, 0, ["0"]), (8, 1, ["0"])]})
    m.box("corde", (6.5, 9.5, 10.5), (9.5, 12.5, 14), "rope", rot=r, decals={"north": [(0, 0, ["wvt", "vtv", "tvu"])]})
    m.group("ame")
    bud(m, 5, 3, 5)
    return m


def level2():
    m = Model("grave_level_2")
    m.group("tertre")
    m.box("terre", (2, 0, 2), (14, 2, 10), "soil")
    m.box("terre_haut", (4, 2, 3), (12, 3, 9), "soil")
    m.group("bordure")
    m.box("bord_avant_1", (9, 0, 0), (15, 2.5, 2), "stone", skip=())
    m.box("bord_avant_2", (3, 0, 0), (8, 3, 2), "stone")
    m.box("bord_est_1", (14, 0, 2), (16, 3, 6), "stone")
    m.box("bord_est_2", (14, 0, 6.5), (16, 2.5, 10), "stone")
    m.box("bord_ouest_1", (0, 0, 1), (2, 2.5, 4), "stone")
    m.box("bord_ouest_2", (0, 0, 4.5), (2, 3, 10), "stone")
    m.group("stele")
    m.box("socle", (1, 0, 10), (15, 3, 15.5), "stone", decals={"north": [(0, 0, ["qr.q......q...", "p..........pp."])], "up": [(0, 0, ["....rq........", "............rq", "rqq..........q"])]})
    m.box("stele_bas", (3, 3, 11), (13, 11, 14), "stone", decals={
        "north": [(1, 0, WISP_OFF), (7, 0, ["..", "0.", "0+", ".0", "..", ".."]), (0, 6, ["q.........", "pq.......q"])],
        "west": [(0, 5, ["..q", ".qp", "qpp"])]})
    m.box("stele_milieu", (5, 11, 11), (13, 13, 14), "stone", decals={"north": [(5, 0, [".0+", "0+."])]})
    m.box("stele_epaule", (6, 13, 11), (13, 14, 14), "stone")
    m.box("stele_sommet", (7, 14, 11), (12, 15, 14), "stone", decals={"up": [(0, 0, ["..rqq", "...pq", "....."])], "north": [(3, 0, ["qr"])]})
    m.group("eclat")
    m.box("eclat", (3, 2, 2.5), (6, 4, 5.5), "stone", rot=("y", 22.5, (4.5, 3, 4)), skip=("down",))
    return m


def level3():
    m = Model("grave_level_3")
    m.group("dalle")
    m.box("marche_basse", (0, 0, 0), (16, 1, 16), "slab", shift=-1)
    m.box("marche_haute", (1, 1, 1), (15, 2, 15.5), "slab")
    m.box("couvercle", (4, 2, 2), (12, 3, 9), "slab", decals={"up": [(1, 1, ["------", "-....-", "-.cb.-", "-.....", "------"])]})
    m.group("stele")
    m.box("socle", (2, 2, 10), (14, 4, 15), "slab")
    m.box("corps", (3, 4, 11), (13, 12, 14.5), "slab", shift=0, decals={"north": [(1, 1, WISP_L3)], "south": [(2, 1, [r.replace("b", "-").replace("c", "=") for r in WISP_OFF])]})
    m.box("arche_1", (4, 12, 11), (12, 13, 14.5), "slab", decals={"north": [(0, 0, ["..------"])]})
    m.box("arche_2", (5, 13, 11), (11, 14, 14.5), "slab")
    m.group("encadrement")
    m.box("cadre_gauche", (12, 4, 10), (14, 12, 15), "slab", shift=1)
    m.box("cadre_droit", (2, 4, 10), (4, 12, 15), "slab", shift=1)
    m.box("cintre_gauche", (11, 12, 10), (13, 14, 15), "slab", shift=1)
    m.box("cintre_droit", (3, 12, 10), (5, 14, 15), "slab", shift=1)
    m.box("cintre_haut", (5, 14, 10), (11, 15, 15), "slab", shift=1)
    m.box("clef", (7, 13.5, 9.5), (9, 16, 15.25), "slab", shift=1, decals={"north": [(0, 1, ["cd", "bc"])]})
    m.group("bougies")
    candle(m, 13, 3, 2, 3)
    candle(m, 12.5, 6, 2, 2)
    candle(m, 1.5, 4, 2, 2)
    return m


WISP_L3 = """
...cc...
...dc...
..cdd...
..ddec..
.cdeedc.
.cdeedc.
..cddc..""".split()


def level4():
    m = Model("grave_level_4")
    m.group("dalle")
    m.box("marche_basse", (0, 0, 0), (16, 1, 16), "dark", shift=-1)
    m.box("marche_haute", (1, 1, 1), (15, 2, 15.5), "dark")
    m.box("couvercle", (4, 2, 1.5), (12, 3, 9), "dark", shift=1, decals={"up": [(3, 1, ["bb", "cb", "cc", "bc", "b."])]})
    m.box("ferrure_1", (3.5, 2, 2.5), (12.5, 3.5, 3.5), "iron")
    m.box("ferrure_2", (3.5, 2, 7), (12.5, 3.5, 8), "iron")
    m.group("stele")
    m.box("socle", (4, 2, 10.5), (12, 5, 15), "dark", shift=1)
    m.box("corps", (4, 5, 11), (12, 14, 14.5), "dark", decals={"south": [(0, 1, [r.replace("b", "a").replace("c", "b") for r in WISP_OFF])]})
    m.box("pignon_1", (5, 14, 11), (11, 15, 14.5), "dark")
    m.box("pignon_2", (6, 15, 11), (10, 16, 14.5), "dark")
    m.box("faitage", (7, 16, 11.5), (9, 17, 14), "iron")
    m.box("epi", (7.5, 17, 12.25), (8.5, 19, 13.25), "ironlit", skip=("down",))
    m.group("medaillon")
    m.box("anneau_haut", (6, 12, 10), (10, 13, 11), "iron")
    m.box("anneau_bas", (6, 6, 10), (10, 7, 11), "iron")
    m.box("anneau_gauche", (11, 8, 10), (12, 11, 11), "iron")
    m.box("anneau_droit", (4, 8, 10), (5, 11, 11), "iron")
    for n, x, y in (("hg", 10, 11), ("hd", 5, 11), ("bg", 10, 7), ("bd", 5, 7)):
        m.box("anneau_" + n, (x, y, 10), (x + 1, y + 1, 11), "iron")
    m.box("coeur", (5, 7, 10.5), (11, 12, 11), "gemdark", shade=False, skip=("south", "east", "west", "up", "down"), decals={"north": [(0, 0, ["..c...", "..cc..", ".cddc.", ".deed.", "..dd.."])]})
    m.group("piliers")
    for n, x, f in (("gauche", 12, 13.5), ("droit", 2, 2.5)):
        m.box("pilier_" + n, (x, 2, 11.5), (x + 2, 9.5, 14), "dark", shift=1)
        m.box("bague_" + n, (x - .5, 3.5, 10.75), (x + 2.5, 4.5, 14.75), "iron")
        m.box("coupe_" + n, (f - 2, 9.5, 10.75), (f + 2, 10.5, 14.75), "iron")
        fire(m, f, 10.5, 12.75)
    m.group("grille")
    for n, x in (("est", 14), ("ouest", 1)):
        for i, z in enumerate((1, 5)):
            m.box(f"pique_{n}_{i}", (x, 2, z), (x + 1, 5.5, z + 1), "iron", skip=("down",))
            m.box(f"collier_{n}_{i}", (x - .5, 5.5, z - .5), (x + 1.5, 6.5, z + 1.5), "iron")
            m.box(f"pointe_{n}_{i}", (x, 6.5, z), (x + 1, 8, z + 1), "ironlit", skip=("down",))
        m.box("lisse_" + n, (x + .25, 3.5, 2), (x + .75, 4.5, 5), "iron", bevel=False)
        m.box("lisse2_" + n, (x + .25, 3.5, 6), (x + .75, 4.5, 10.75), "iron", bevel=False)
    return m


def crystal(m, x, y, z, w, h, tip, k="cristal"):
    """Cristal à facettes : prisme tourné de 45°, deux pointes. Facette gauche claire, facette droite sombre."""
    r = ("y", 45, (x, y, z)); t = w / 2 - .5
    lit, dim = ["eed", "edd", "ddd", "ddc"], ["dcc", "ccc", "ccb", "cbb"]
    def faces(a, b): return {"north": [(0, 0, a)], "west": [(0, 0, b)], "south": [(0, 0, b)], "east": [(0, 0, a)]}
    m.box(k + "_corps", (x - w / 2, y - h / 2, z - w / 2), (x + w / 2, y + h / 2, z + w / 2), "flame", rot=r, shade=False, decals=faces(lit, dim))
    m.box(k + "_haut", (x - t, y + h / 2, z - t), (x + t, y + h / 2 + tip, z + t), "flame", rot=r, shade=False, decals=faces(["ee", "ed"], ["dc", "cc"]), skip=("down",))
    m.box(k + "_bas", (x - t, y - h / 2 - tip, z - t), (x + t, y - h / 2, z + t), "flame", rot=r, shade=False, decals=faces(["dc", "cc"], ["cb", "ba"]), skip=("up",))


def level5():
    m = Model("grave_level_5")
    m.group("dalle")
    m.box("marche_basse", (0, 0, 0), (16, 1, 16), "night")
    m.box("filet_or", (.5, 1, .5), (15.5, 1.5, 15.5), "gold")
    m.box("marche_haute", (1, 1.5, 1), (15, 2, 15), "night", shift=1)
    m.group("sarcophage")
    m.box("cuve", (4, 2, 1.5), (12, 3, 8.5), "night", shift=1)
    m.box("couvercle", (3.5, 3, 1), (12.5, 3.5, 9), "gold", decals={"up": [(1, 1, ["%%%%%%%", "%%%c%%%", "%%cd%%%", "%%ded%%", "%%cdc%%", "%%%%%%%"])]})
    m.group("mausolee")
    m.box("fond", (5, 2.5, 13), (11, 12, 14.5), "night", shift=-1, skip=("up",), decals={
        "north": [(0, 0, ["b....b", "......", ".c..b.", "......", "b....c", "......", ".b..b.", "c....."])],
        "south": [(0, 1, ["gggggg", "h....g", "h.cc.g", "h.dc.g", "hcddcg", "hcedcg", "h.dc.g", "h....g", "gggggg"])]})
    m.box("seuil", (5.5, 2, 9.5), (10.5, 2.5, 15.25), "gold")
    for n, x in (("gauche", 11), ("droit", 2)):
        m.box("pilier_" + n, (x, 3.5, 10), (x + 3, 11, 15), "night", shift=1, decals={"north": [(1, 1, ["c", "d", ".", "c", ".", "d"])]})
        m.box("base_or_" + n, (x - .5, 2, 9.25), (x + 3.5, 3.5, 15.5), "gold")
        m.box("chapiteau_" + n, (x - .5, 11, 9.25), (x + 3.5, 12, 15.5), "gold")
    m.box("architrave", (2, 12, 9.75), (14, 13, 15), "night", shift=1)
    m.box("corniche", (1.5, 13, 9.25), (14.5, 13.5, 15.5), "gold")
    m.box("fronton_1", (3, 13.5, 10), (13, 14.5, 15), "night", shift=1)
    m.box("rampant_g1", (11, 14.5, 9.5), (13.5, 15, 15.5), "gold", mats={"up": "night"})
    m.box("rampant_d1", (2.5, 14.5, 9.5), (5, 15, 15.5), "gold", mats={"up": "night"})
    m.box("fronton_2", (5, 14.5, 10), (11, 16, 15), "night", shift=1)
    m.box("rampant_g2", (9, 16, 9.5), (11.5, 16.5, 15.5), "gold", mats={"up": "night"})
    m.box("rampant_d2", (4.5, 16, 9.5), (7, 16.5, 15.5), "gold", mats={"up": "night"})
    m.box("faitage", (7, 16, 11), (9, 16.5, 15.5), "night", shift=1)
    m.box("acrotere", (7, 16, 9.5), (9, 18, 11), "gold")
    m.box("oeil", (7, 14, 9.5), (9, 16, 10), "flame", shade=False, decals={"north": [(0, 0, ["ed", "dc"])]})
    m.group("cristal")
    crystal(m, 8, 7.5, 11, 3, 4, 1.5)
    m.group("obelisques")
    for n, x in (("est", 13), ("ouest", 1)):
        m.box("obelisque_" + n, (x, 2, 1.5), (x + 2, 5.5, 3.5), "night", shift=1, decals={"north": [(0, 1, ["c.", ".d"])]})
        m.box("pyramidion_" + n, (x + .5, 5.5, 2), (x + 1.5, 7, 3), "gold", shift=1)
    return m


GRAVES = [level1, level2, level3, level4, level5]
