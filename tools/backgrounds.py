"""Génère les fonds « verre » des widgets : 4 teintes x 3 opacités.

Usage : python3 tools/backgrounds.py app/src/main/res
Modifier ce script plutôt que les fichiers générés (widget_bg_*.xml).
"""
import os
import sys

# teinte -> (couleur claire en haut à gauche, couleur sombre en bas à droite)
TINTS = {
    "bleu": ("89A0C0", "2A3550"),
    "lavande": ("A99BD9", "3A2F66"),
    "graphite": ("9AA0A8", "2B2E33"),
    "nuit": ("4A5878", "0F1424"),
}
# opacité -> (alpha haut, alpha bas, alpha du liseré)
OPACITIES = {
    "legere": ("4D", "40", "2E"),
    "normale": ("73", "59", "38"),
    "forte": ("B3", "99", "45"),
}

TEMPLATE = """<?xml version="1.0" encoding="utf-8"?>
<!-- Généré par tools/backgrounds.py : modifier le script plutôt que ce fichier. -->
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <corners android:radius="30dp" />
    <gradient
        android:angle="315"
        android:endColor="#{a2}{end}"
        android:startColor="#{a1}{start}"
        android:type="linear" />
    <stroke
        android:width="1dp"
        android:color="#{a3}FFFFFF" />
</shape>
"""

if __name__ == "__main__":
    out = os.path.join(sys.argv[1], "drawable")
    for tint, (start, end) in TINTS.items():
        for op, (a1, a2, a3) in OPACITIES.items():
            with open(os.path.join(out, f"widget_bg_{tint}_{op}.xml"), "w") as f:
                f.write(TEMPLATE.format(a1=a1, a2=a2, a3=a3, start=start, end=end))
