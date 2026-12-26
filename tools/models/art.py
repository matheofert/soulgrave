"""Palette et motifs dessinés à la main (indices dans la rampe : 0 = sombre, 4 = clair)."""
SHEET = 32


def ramp(*h): return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) for c in h]


SOUL = ramp("0c3340", "146069", "23a39b", "5fe6c8", "d8fff0")
GOLD = ramp("55300f", "8f5519", "c98a2b", "efc04a", "fff0a6")
IRON = ramp("23262e", "3f454f", "646d78", "949fa6", "d3dbd6")
MOSS = ramp("2b3a24", "465a2c", "6c8038", "93a34d")
STONE = ramp("33363f", "4c505a", "686d75", "868b8e", "a9adaa")
SLAB = ramp("3a3c49", "565968", "747886", "959aa3", "bcc1c1")
DARK = ramp("12131b", "1f212d", "2f3242", "444960", "656c86")
NIGHT = ramp("0f0c17", "1b1626", "292139", "3d3256", "5d4d80")
WOOD = ramp("2b1a14", "46291c", "65402a", "865a3a", "a97c50")
SOIL = ramp("22160f", "35241a", "4b3426", "644836", "7f6048")
WAX = ramp("8a7152", "bfa97c", "ddcfa3", "f1e8c8", "fffbe9")

LETTERS = {}
for base, r in (("abcde", SOUL), ("fghij", GOLD), ("klmno", IRON), ("pqrs", MOSS), ("tuvwx", WAX)):
    LETTERS.update(zip(base, r))
LETTERS.update({"y": ramp("7a2f2b")[0], "z": ramp("b34a38")[0]})


def tile(t):
    rows = [[int(c) for c in r] for r in t.split()]
    assert len({len(r) for r in rows}) == 1, [len(r) for r in rows]
    return rows


soil = tile("""
2222233222221222
2122331122222222
2223112222332222
2222222223311222
2332222223112222
3311222222222212
3112222222222222
2222222122233222
2222332222331122
1223311222311222
2223112222222222
2222222222222332
2221222233222311
2222222331122112
2332222311222222
2311222221222222""")
stone = tile("""
2222222222222222
2222333222222222
2222211122222332
2222222222222112
2222222222222222
3322222223222222
2112222222122222
2222222222222222
2222222332222222
2222222211222222
2232222222222233
2221222222222221
2222222222222222
2222332222232222
2222211222221222
2222222222222222""")
slab = tile("""
2222222222222222
2222222222222222
2222222332222222
2222222212222222
2222222222222222
2222222222222332
3222222222222221
1222222222222222
2222222222222222
2222332222222222
2222211222222222
2222222222222222
2222222222232222
2222222222221222
2222222222222222
2222222222222222""")
wood = tile("""
2232122321
2232122321
2232122321
2232122221
2222122321
2212132321
2212132321
2232132221
2232122121
2232122321
2222122321
2232122322""")
woodh = [list(r) for r in zip(*wood)]
woodend = tile("""
12
21""")


def M(r, t=None, base=2, hi=1, lo=1): return dict(ramp=r, tile=t, base=base, hi=hi, lo=lo)


MATERIALS = {
    "soil": M(SOIL, soil), "stone": M(STONE, stone), "slab": M(SLAB, slab), "dark": M(DARK, slab), "night": M(NIGHT, slab),
    "nightflat": M(NIGHT, None, 1), "wood": M(WOOD, wood), "woodh": M(WOOD, woodh), "woodend": M(WOOD, woodend, 3),
    "gold": M(GOLD), "iron": M(IRON), "ironlit": M(IRON, None, 3), "soul": M(SOUL, None, 3), "souldim": M(SOUL, None, 1),
    "crystal": M(SOUL, None, 2, 2, 1), "wax": M(WAX, None, 2, 1, 0), "moss": M(MOSS, None, 1), "rope": M(WAX, None, 1),
    "flame": M(SOUL, None, 3, 0, 0), "dial": M(NIGHT, None, 1, 0, 0), "gemdark": M(SOUL, None, 1),
}
