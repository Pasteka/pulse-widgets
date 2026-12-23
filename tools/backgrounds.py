"""Génère les fonds des widgets (formes vectorielles : aucun coût, nettes à toutes les tailles).

Usage :
  python3 tools/backgrounds.py android app/src/main/res     écrit les glass_*.xml
  python3 tools/backgrounds.py preview FOND.png SORTIE.png   aperçu (avant / après) sur un fond

Modifier ce script plutôt que les fichiers générés (glass_*.xml).

Styles :
  - liquid, lavande : façon « liquid glass » : arête claire, lueur intérieure douce (en fins
    anneaux superposés, sans ligne nette), reflets dans les coins, centre très transparent.
    Android ne permet ni flou ni réfraction derrière un widget.
  - classique, nuit : verre teinté en dégradé (versions 1 et 2).
  - contour : seulement l'arête ; transparent : rien.

Chaque style est une liste de couches ; la même liste sert à écrire le XML et à dessiner l'aperçu.
  ("linear", haut, bas, fin)        dégradé vertical, de la couleur « haut » à « bas » (fin : 0..1)
  ("diag", début, fin)              dégradé diagonal (haut gauche → bas droite)
  ("radial", cx, cy, rayon, c0)     dégradé radial vers le transparent (rayon : part du petit côté)
  ("stroke", retrait, épaisseur, c) contour, retrait depuis le bord, en dp
  ("solid", c)                      aplat
Couleurs : "AARRGGBB".
"""
import os
import sys

R = 30.0  # rayon des coins en dp
OPACITIES = ["legere", "normale", "forte"]
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par tools/backgrounds.py : modifier le script plutôt que ce fichier. -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'


def fmt(x):
    s = f"{x:.2f}".rstrip("0").rstrip(".")
    return s if s else "0"


# ---------- Styles ----------

def liquid(tint, fill_top, fill_bottom):
    glow = [  # lueur intérieure : anneaux fins qui s'estompent vers le centre
        (1.0, "16FFFFFF"), (1.5, "11FFFFFF"), (2.0, "0DFFFFFF"),
        (2.5, "09FFFFFF"), (3.0, "06FFFFFF"), (3.5, "04FFFFFF"), (4.0, "02FFFFFF"),
    ]
    return ([
        ("linear", fill_top + "FFFFFF", fill_bottom + tint, 1.0),   # remplissage à peine teinté
        ("linear", "26FFFFFF", "00FFFFFF", 0.16),                   # reflet le long du bord haut
        ("radial", 0.0, 0.0, 0.45, "4DFFFFFF"),                     # lueur du coin haut gauche
        ("radial", 1.0, 1.0, 0.35, "2BFFFFFF"),                     # reflet du coin bas droit
    ] + [("stroke", inset, 0.6, c) for inset, c in glow] + [
        ("stroke", 0.0, 1.0, "73FFFFFF"),                           # arête claire
    ])


def liquid_v3(tint, fill_top, fill_bottom):
    """Version 3, gardée pour l'aperçu avant / après."""
    return [
        ("linear", fill_top + "FFFFFF", fill_bottom + tint, 1.0),
        ("linear", "33FFFFFF", "00FFFFFF", 0.16),
        ("radial", 0.0, 0.0, 0.45, "59FFFFFF"),
        ("radial", 1.0, 1.0, 0.35, "33FFFFFF"),
        ("stroke", 0.0, 1.0, "8CFFFFFF"),
        ("stroke_raw", 1.5, 1.2, "24000000", 28.5),
        ("stroke_raw", 3.0, 1.0, "17FFFFFF", 27.0),
    ]


def classic(start, end, a1, a2, a3):
    return [("diag", a1 + start, a2 + end), ("stroke", 0.0, 1.0, a3 + "FFFFFF")]


def styles():
    out = {}
    # Bas du verre assez foncé pour que le texte reste lisible sur un fond clair.
    fills = {"legere": ("0A", "38"), "normale": ("14", "57"), "forte": ("29", "80")}
    for op in OPACITIES:
        out[f"glass_liquid_{op}"] = liquid("1A2344", *fills[op])
        out[f"glass_lavande_{op}"] = liquid("271E54", *fills[op])
    classic_alpha = {"legere": ("4D", "40", "2E"), "normale": ("73", "59", "38"), "forte": ("B3", "99", "45")}
    for op in OPACITIES:
        out[f"glass_classique_{op}"] = classic("89A0C0", "2A3550", *classic_alpha[op])
        out[f"glass_nuit_{op}"] = classic("4A5878", "0F1424", *classic_alpha[op])
    out["glass_contour"] = [("stroke", 0.0, 1.5, "80FFFFFF")]
    out["glass_transparent"] = [("solid", "00000000")]
    return out


# ---------- XML Android ----------

def xml_layer(layer):
    kind = layer[0]
    inset = 0.0
    if kind == "linear":
        _, top, bottom, end = layer
        if end >= 1.0:
            body = (f'            <gradient android:angle="270" android:startColor="#{top}" '
                    f'android:endColor="#{bottom}" />\n')
        else:
            body = (f'            <gradient android:angle="270" android:startColor="#{top}" '
                    f'android:centerColor="#{bottom}" android:centerY="{fmt(end)}" '
                    f'android:endColor="#{bottom}" />\n')
        radius = R
    elif kind == "diag":
        _, a, b = layer
        body = f'            <gradient android:angle="315" android:startColor="#{a}" android:endColor="#{b}" />\n'
        radius = R
    elif kind == "radial":
        _, cx, cy, rad, c0 = layer
        body = (f'            <gradient android:type="radial" android:centerX="{fmt(cx)}" '
                f'android:centerY="{fmt(cy)}" android:gradientRadius="{fmt(rad * 100)}%" '
                f'android:startColor="#{c0}" android:endColor="#00{c0[2:]}" />\n')
        radius = R
    elif kind == "stroke":
        _, inset, width, c = layer
        # Android trace le contour au milieu de son épaisseur : rayon calculé pour rester
        # parallèle au bord extérieur (sinon les anneaux se décalent dans les coins).
        radius = R - inset - width / 2
        body = f'            <stroke android:width="{fmt(width)}dp" android:color="#{c}" />\n'
    elif kind == "solid":
        body = f'            <solid android:color="#{layer[1]}" />\n'
        radius = R
    else:
        raise ValueError(kind)
    attrs = ""
    if inset:
        v = fmt(inset) + "dp"
        attrs = f' android:left="{v}" android:top="{v}" android:right="{v}" android:bottom="{v}"'
    return (f"    <item{attrs}>\n        <shape android:dither=\"true\" android:shape=\"rectangle\">\n"
            f"            <corners android:radius=\"{fmt(radius)}dp\" />\n{body}        </shape>\n    </item>\n")


def to_xml(layers):
    return f"{HEAD}<layer-list {NS}>\n" + "".join(xml_layer(l) for l in layers) + "</layer-list>\n"


def android(res):
    d = os.path.join(res, "drawable")
    for name, layers in styles().items():
        with open(os.path.join(d, name + ".xml"), "w") as f:
            f.write(to_xml(layers))


# ---------- Aperçu ----------

def preview(wall_path, out_path, density=2.625):
    import cairocffi as cairo
    from PIL import Image, ImageDraw

    W, H = 990, 900

    def rgba(h):
        return [int(h[i:i + 2], 16) / 255 for i in (2, 4, 6)] + [int(h[0:2], 16) / 255]

    def rrect(ctx, x, y, w, h, r):
        r = max(0.0, min(r, w / 2, h / 2))
        ctx.new_sub_path()
        ctx.arc(x + w - r, y + r, r, -1.5708, 0)
        ctx.arc(x + w - r, y + h - r, r, 0, 1.5708)
        ctx.arc(x + r, y + h - r, r, 1.5708, 3.1416)
        ctx.arc(x + r, y + r, r, 3.1416, 4.7124)
        ctx.close_path()

    def draw(layers):
        surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, W, H)
        ctx = cairo.Context(surf)
        Rp = R * density
        for l in layers:
            kind = l[0]
            if kind in ("linear", "diag", "radial", "solid"):
                if kind == "linear":
                    g = cairo.LinearGradient(0, 0, 0, H * l[3])
                    g.add_color_stop_rgba(0, *rgba(l[1]))
                    g.add_color_stop_rgba(1, *rgba(l[2]))
                elif kind == "diag":
                    g = cairo.LinearGradient(0, 0, W, H)
                    g.add_color_stop_rgba(0, *rgba(l[1]))
                    g.add_color_stop_rgba(1, *rgba(l[2]))
                elif kind == "radial":
                    cx, cy = l[1] * W, l[2] * H
                    g = cairo.RadialGradient(cx, cy, 0, cx, cy, l[3] * min(W, H))
                    g.add_color_stop_rgba(0, *rgba(l[4]))
                    g.add_color_stop_rgba(1, *rgba("00" + l[4][2:]))
                else:
                    g = cairo.SolidPattern(*rgba(l[1]))
                rrect(ctx, 0, 0, W, H, Rp)
                ctx.set_source(g)
                ctx.fill()
            else:
                inset, width, c = l[1] * density, l[2] * density, l[3]
                if kind == "stroke":
                    rad = (R - l[1] - l[2] / 2) * density
                else:
                    rad = l[4] * density
                o = inset + width / 2
                rrect(ctx, o, o, W - 2 * o, H - 2 * o, rad)
                ctx.set_source_rgba(*rgba(c))
                ctx.set_line_width(width)
                ctx.stroke()
        buf = surf.get_data()
        return Image.frombuffer("RGBA", (W, H), bytes(buf), "raw", "BGRa", 0, 1)

    wall = Image.open(wall_path).convert("RGB").resize((W, H), Image.LANCZOS)
    variants = [("Version 3", liquid_v3("2A3560", "14", "2E")),
                ("Version 4", liquid("2A3560", "14", "2E"))]
    pad, zoom_src, zoom = 40, 170, 3
    cols = []
    for title, layers in variants:
        g = draw(layers)
        # cairo donne du prémultiplié : on recompose sur le fond.
        comp = wall.copy().convert("RGBA")
        comp.alpha_composite(g)
        comp = comp.convert("RGB")
        full = comp.resize((W // 2, H // 2), Image.LANCZOS)
        corner = comp.crop((0, H - zoom_src, zoom_src, H)).resize((zoom_src * zoom, zoom_src * zoom), Image.NEAREST)
        cols.append((title, full, corner))
    cw = max(zoom_src * zoom, W // 2)
    sheet = Image.new("RGB", (pad + len(cols) * (cw + pad), pad + 40 + H // 2 + pad + zoom_src * zoom + pad), (24, 26, 32))
    d = ImageDraw.Draw(sheet)
    for i, (title, full, corner) in enumerate(cols):
        x = pad + i * (cw + pad)
        d.text((x, pad), title, fill=(230, 230, 235))
        sheet.paste(full, (x, pad + 40))
        sheet.paste(corner, (x, pad + 40 + H // 2 + pad))
    sheet.save(out_path)


if __name__ == "__main__":
    if sys.argv[1] == "preview":
        preview(sys.argv[2], sys.argv[3])
    else:
        android(sys.argv[2])
