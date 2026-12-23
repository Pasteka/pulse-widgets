"""Single source for the weather / UI icons: previews them as PNG and writes Android VectorDrawables.

Usage: python3 icons.py preview OUT.png | python3 icons.py android RES_DIR
"""
import sys, os

CLOUD = "M7 18.5h10a4 4 0 0 0 0.6-7.95A6 6 0 0 0 6.1 12.1A3.25 3.25 0 0 0 7 18.5z"
CLOUD_UP = "M7 15h10a4 4 0 0 0 0.6-7.95A6 6 0 0 0 6.1 8.6A3.25 3.25 0 0 0 7 15z"
CLOUD_SMALL = "M9.5 20h8.5a3.5 3.5 0 0 0 0.5-6.96A5 5 0 0 0 8.9 14.3A2.85 2.85 0 0 0 9.5 20z"
SUN_BEHIND = ("M7.44 12.15A3.2 3.2 0 1 1 11.15 9.56"
              "M3.4 9H1.9M4.75 5.75L3.69 4.69M8 4.4V2.9M11.25 5.75l1.06-1.06")
MOON_BEHIND = "M12.2 9.6A4.6 4.6 0 0 1 6.4 3.8A4.8 4.8 0 1 0 12.2 9.6z"

# name -> list of (path, mode) ; mode "s" = stroked, "d" = dots (thicker stroke)
ICONS = {
    "ic_wx_clear_day": [("M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8z"
                         "M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2"
                         "M5.3 5.3l1.55 1.55M17.15 17.15l1.55 1.55M5.3 18.7l1.55-1.55M17.15 6.85l1.55-1.55", "s")],
    "ic_wx_clear_night": [("M19.5 14.6A8 8 0 0 1 9.4 4.5A8 8 0 1 0 19.5 14.6z", "s")],
    "ic_wx_partly_day": [(SUN_BEHIND, "s"), (CLOUD_SMALL, "s")],
    "ic_wx_partly_night": [(MOON_BEHIND, "s"), (CLOUD_SMALL, "s")],
    "ic_wx_cloudy": [(CLOUD, "s")],
    "ic_wx_rain": [(CLOUD_UP, "s"), ("M8.6 18l-1.1 2.6M12.6 18l-1.1 2.6M16.6 18l-1.1 2.6", "s")],
    "ic_wx_snow": [(CLOUD_UP, "s"), ("M8 18.6h.01M12 20.8h.01M16 18.6h.01", "d")],
    "ic_wx_sleet": [(CLOUD_UP, "s"), ("M8.6 18l-1.1 2.6M16.6 18l-1.1 2.6", "s"), ("M12 19.6h.01", "d")],
    "ic_wx_thunder": [(CLOUD_UP, "s"), ("M12.8 16.2l-2.1 3.4h3l-2.1 3.4", "s")],
    "ic_wx_fog": [("M4 8.5h16M6 12.5h12M4 16.5h16", "s")],
    "ic_wx_wind": [("M3 9h10.5a2.5 2.5 0 1 0-2.5-2.5M3 13h14.5a2.5 2.5 0 1 1-2.5 2.5M3 17h6.5", "s")],
    "ic_alarm": [("M12 4.6a7.9 7.9 0 1 0 0 15.8a7.9 7.9 0 1 0 0-15.8zM12 8.6v4l2.6 1.8M3.6 6.4l2.8-2.4M20.4 6.4l-2.8-2.4", "s")],
    # Réglages et onglets
    "ic_palette": [("M12 3.2a8.8 8.8 0 1 0 0 17.6c1.1 0 1.8-.8 1.8-1.8c0-.5-.2-.9-.5-1.2c-.3-.4-.5-.8-.5-1.3"
                    "c0-1 .8-1.8 1.8-1.8h2.2a4 4 0 0 0 4-4c0-4.2-3.9-7.5-8.8-7.5z", "s"),
                   ("M7.6 11.2h.01M9.9 7.6h.01M14.3 7.6h.01", "d")],
    "ic_clock": [("M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17zM12 7.6V12l2.9 1.9", "s")],
    "ic_activity": [("M3 12h4l2.5-6.2l5 12.4l2.5-6.2h4", "s")],
    "ic_forecast": [("M8 7h9M4 12h12M10 17h10", "s"), ("M5 7h.01M19.5 12h.01M6.5 17h.01", "d")],
    "ic_drop": [("M12 3.6c3 3.5 5.6 6.6 5.6 9.9a5.6 5.6 0 0 1-11.2 0c0-3.3 2.6-6.4 5.6-9.9z", "s")],
    "ic_battery": [("M8.5 5.5h7a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2v-11a2 2 0 0 1 2-2zM10.5 3h3M9.5 14.5h5M9.5 17.5h5", "s")],
    "ic_shield": [("M12 3.2l7 2.9v5.4c0 4.4-2.9 8-7 9.4c-4.1-1.4-7-5-7-9.4V6.1zM9 12.2l2.1 2.1l4-4.1", "s")],
    "ic_chevron": [("M9.5 6l6 6l-6 6", "s")],
    "ic_uv": [("M12 8.2a3.8 3.8 0 1 0 0 7.6a3.8 3.8 0 1 0 0-7.6zM12 3v1.8M12 19.2V21M3 12h1.8M19.2 12H21"
               "M5.6 5.6l1.3 1.3M17.1 17.1l1.3 1.3M5.6 18.4l1.3-1.3M17.1 6.9l1.3-1.3", "s")],
    "ic_pollen": [("M12 9.6a2.4 2.4 0 1 0 0 4.8a2.4 2.4 0 1 0 0-4.8zM12 9.6c-2.6-1.6-2.6-5.4 0-6.4c2.6 1 2.6 4.8 0 6.4z"
                   "M12 14.4c-2.6 1.6-2.6 5.4 0 6.4c2.6-1 2.6-4.8 0-6.4zM9.6 12c-1.6-2.6-5.4-2.6-6.4 0c1 2.6 4.8 2.6 6.4 0z"
                   "M14.4 12c1.6-2.6 5.4-2.6 6.4 0c-1 2.6-4.8 2.6-6.4 0z", "s")],
    "ic_user": [("M12 4.2a3.9 3.9 0 1 0 0 7.8a3.9 3.9 0 1 0 0-7.8zM4.6 20c.5-3.700 3.500-5.600 7.400-5.600s6.900 1.900 7.400 5.600", "s")],
    "ic_umbrella": [("M3.6 11.6a8.4 8.4 0 0 1 16.8 0zM12 11.6v6.3a2 2 0 0 1-4 0M12 3.2v-0.4", "s")],
    "ic_warning": [("M10.4 4.9a1.85 1.85 0 0 1 3.2 0l7.1 12.4a1.85 1.85 0 0 1-1.6 2.75H4.9a1.85 1.85 0 0 1-1.6-2.75zM12 9.6v4", "s"),
                   ("M12 16.9h.01", "d")],
    "ic_refresh": [("M18.6 12.9A6.7 6.7 0 1 1 16.75 7.25M17.5 3.8v3.9h-3.9", "s")],
}

STROKE = 1.8
DOT = 2.6


def svg(name, color="#A8C7FA", bg="#1d2533", size=96):
    parts = []
    for path, mode in ICONS[name]:
        w = DOT if mode == "d" else STROKE
        parts.append(f'<path d="{path}" fill="none" stroke="{color}" stroke-width="{w}" '
                     f'stroke-linecap="round" stroke-linejoin="round"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 24 24">'
            f'<rect width="24" height="24" fill="{bg}"/>' + "".join(parts) + "</svg>")


def preview(out):
    import cairosvg
    names = list(ICONS)
    cell = 120
    cols = 6
    rows = (len(names) + cols - 1) // cols
    body = []
    for i, n in enumerate(names):
        x, y = (i % cols) * cell, (i // cols) * cell
        body.append(f'<g transform="translate({x+12},{y+4}) scale(4)">'
                    + svg(n).split('<rect width="24" height="24" fill="#1d2533"/>')[1].replace("</svg>", "")
                    + "</g>")
        body.append(f'<text x="{x+4}" y="{y+114}" font-size="10" fill="#ccc" font-family="sans-serif">{n[3:]}</text>')
    doc = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{cols*cell}" height="{rows*cell}">'
           f'<rect width="100%" height="100%" fill="#1d2533"/>' + "".join(body) + "</svg>")
    cairosvg.svg2png(bytestring=doc.encode(), write_to=out)


def android(res):
    d = os.path.join(res, "drawable")
    os.makedirs(d, exist_ok=True)
    for name, layers in ICONS.items():
        paths = []
        for path, mode in layers:
            w = DOT if mode == "d" else STROKE
            paths.append(
                f'    <path\n        android:pathData="{path}"\n'
                f'        android:strokeColor="@color/accent"\n'
                f'        android:strokeWidth="{w}"\n'
                f'        android:strokeLineCap="round"\n'
                f'        android:strokeLineJoin="round" />\n')
        xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
               '<!-- Généré par tools/icons.py : modifier le script plutôt que ce fichier. -->\n'
               '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
               '    android:width="24dp"\n    android:height="24dp"\n'
               '    android:viewportWidth="24"\n    android:viewportHeight="24">\n'
               + "".join(paths) + "</vector>\n")
        with open(os.path.join(d, name + ".xml"), "w") as f:
            f.write(xml)


if __name__ == "__main__":
    if sys.argv[1] == "preview":
        preview(sys.argv[2])
    else:
        android(sys.argv[2])
