"""Planche de présentation rendue depuis les vrais fichiers. Usage : python3 tools/models/preview.py sortie.png"""
import sys
from PIL import Image, ImageDraw, ImageFont
import render as R

BG, PANEL, TXT, SUB = (30, 32, 38), (40, 43, 51), (232, 236, 234), (150, 158, 165)
F = "/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf"
font = lambda s, b=False: ImageFont.truetype(F % ("-Bold" if b else ""), s)
GRAVES = [("Niveau 1", "Tertre et croix de bois"), ("Niveau 2", "Stèle ébréchée"), ("Niveau 3", "Stèle voûtée et bougies"),
          ("Niveau 4", "Monument aux flammes d'âme"), ("Niveau 5", "Mausolée au cristal")]
ITEMS = [("grave_key", "Clé de tombe"), ("master_key", "Clé maîtresse"), ("recall_tablet", "Tablette de rappel"),
         ("soul_fragment", "Fragment d'âme"), ("death_compass", "Boussole de mort")]


def main(out):
    W, M, G = 1600, 32, 16; cw = (W - 2 * M - 4 * G) // 5
    H1, H2, H3 = 500, 320, 170
    im = Image.new("RGBA", (W, M + H1 + G + H2 + G + H3 + M), BG + (255,)); d = ImageDraw.Draw(im)

    def label(x, y, t, s=None):
        d.text((x + cw / 2, y), t, TXT, font(18, True), "ma")
        if s: d.text((x + cw / 2, y + 25), s, SUB, font(14), "ma")
    for i, (t, s) in enumerate(GRAVES):
        x = M + i * (cw + G); d.rounded_rectangle((x, M, x + cw, M + H1), 10, PANEL)
        a = R.render_block(f"block/grave_level_{i + 1}", 148, 26, px=cw // 4 * 4, scale=12, target=(8, 7.6, 8))
        b = R.render_block(f"block/grave_level_{i + 1}", -38, 26, px=160, scale=6, target=(8, 8.5, 8))
        im.alpha_composite(a, (x, M + 6)); im.alpha_composite(b, (x + (cw - 160) // 2, M + 272)); label(x, M + H1 - 60, t, s)
    y = M + H1 + G
    for i, (n, t) in enumerate(ITEMS):
        x = M + i * (cw + G); d.rounded_rectangle((x, y, x + cw, y + H2), 10, PANEL)
        im.alpha_composite(R.render_gui("item/" + n, 208), (x + 16, y + 28))
        d.rounded_rectangle((x + cw - 64, y + 172, x + cw - 16, y + 220), 4, (139, 139, 139))      # case d'inventaire, 48 px
        im.alpha_composite(R.render_gui("item/" + n, 48), (x + cw - 64, y + 172)); label(x, y + H2 - 44, t)
    y += H2 + G; d.rounded_rectangle((M, y, W - M, y + H3), 10, PANEL)
    names = ["devant", "", "à droite", "", "derrière", "", "à gauche", ""]
    for i in range(8):
        x = M + 24 + i * 187; im.alpha_composite(R.render_gui(f"item/death_compass_{i * 2:02d}", 112), (x + 37, y + 14))
        d.text((x + 93, y + 136), "Cible " + names[i] if names[i] else f"{i * 45}°", SUB, font(14), "ma")
    im.convert("RGB").save(out)


if __name__ == "__main__": main(sys.argv[1] if len(sys.argv) > 1 else "soulgrave_preview.png")
