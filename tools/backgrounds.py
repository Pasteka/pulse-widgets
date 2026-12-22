"""Génère les fonds des widgets (formes vectorielles : aucun coût, nettes à toutes les tailles).

Usage : python3 tools/backgrounds.py app/src/main/res
Modifier ce script plutôt que les fichiers générés (glass_*.xml).

Styles :
  - liquid, lavande : façon « liquid glass » (arête claire, fine ligne sombre, reflets dans les coins,
    centre très transparent). Android ne permet ni flou ni réfraction derrière un widget.
  - classique, nuit : verre teinté en dégradé (versions 1 et 2).
  - contour : seulement l'arête ; transparent : rien.
"""
import os
import sys

OPACITIES = ["legere", "normale", "forte"]
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par tools/backgrounds.py : modifier le script plutôt que ce fichier. -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'


def shape(inner, inset=None):
    attrs = ""
    if inset:
        attrs = f' android:left="{inset}" android:top="{inset}" android:right="{inset}" android:bottom="{inset}"'
    return f"    <item{attrs}>\n        <shape android:shape=\"rectangle\">\n{inner}        </shape>\n    </item>\n"


def corners(r="30dp"):
    return f'            <corners android:radius="{r}" />\n'


def liquid(tint, fill_top, fill_bottom):
    layers = [
        # 1. remplissage très léger, à peine teinté
        shape(corners() + f'            <gradient android:angle="270" android:startColor="#{fill_top}FFFFFF" '
                          f'android:endColor="#{fill_bottom}{tint}" />\n'),
        # 2. reflet fin le long du bord haut
        shape(corners() + '            <gradient android:angle="270" android:startColor="#33FFFFFF" '
                          'android:centerColor="#00FFFFFF" android:centerY="0.16" android:endColor="#00FFFFFF" />\n'),
        # 3. lueur dans le coin haut gauche
        shape(corners() + '            <gradient android:type="radial" android:centerX="0" android:centerY="0" '
                          'android:gradientRadius="45%" android:startColor="#59FFFFFF" android:endColor="#00FFFFFF" />\n'),
        # 4. reflet secondaire dans le coin bas droit
        shape(corners() + '            <gradient android:type="radial" android:centerX="1" android:centerY="1" '
                          'android:gradientRadius="35%" android:startColor="#33FFFFFF" android:endColor="#00FFFFFF" />\n'),
        # 5. arête claire
        shape(corners() + '            <stroke android:width="1dp" android:color="#8CFFFFFF" />\n'),
        # 6. fine ligne sombre : l'épaisseur du verre
        shape(corners("28.5dp") + '            <stroke android:width="1.2dp" android:color="#24000000" />\n', "1.5dp"),
        # 7. liseré intérieur
        shape(corners("27dp") + '            <stroke android:width="1dp" android:color="#17FFFFFF" />\n', "3dp"),
    ]
    return f"{HEAD}<layer-list {NS}>\n" + "".join(layers) + "</layer-list>\n"


def classic(start, end, a1, a2, a3):
    return (f"{HEAD}<shape {NS} android:shape=\"rectangle\">\n{corners()}"
            f'    <gradient android:angle="315" android:startColor="#{a1}{start}" android:endColor="#{a2}{end}" />\n'
            f'    <stroke android:width="1dp" android:color="#{a3}FFFFFF" />\n</shape>\n')


def write(res, name, xml):
    with open(os.path.join(res, "drawable", name + ".xml"), "w") as f:
        f.write(xml)


if __name__ == "__main__":
    res = sys.argv[1]
    fills = {"legere": ("0A", "1F"), "normale": ("14", "2E"), "forte": ("29", "59")}
    for op in OPACITIES:
        write(res, f"glass_liquid_{op}", liquid("2A3560", *fills[op]))
        write(res, f"glass_lavande_{op}", liquid("3A2F70", *fills[op]))
    classic_alpha = {"legere": ("4D", "40", "2E"), "normale": ("73", "59", "38"), "forte": ("B3", "99", "45")}
    for op in OPACITIES:
        write(res, f"glass_classique_{op}", classic("89A0C0", "2A3550", *classic_alpha[op]))
        write(res, f"glass_nuit_{op}", classic("4A5878", "0F1424", *classic_alpha[op]))
    write(res, "glass_contour", f"{HEAD}<shape {NS} android:shape=\"rectangle\">\n{corners()}"
                                '    <stroke android:width="1.5dp" android:color="#80FFFFFF" />\n</shape>\n')
    write(res, "glass_transparent", f"{HEAD}<shape {NS} android:shape=\"rectangle\">\n{corners()}"
                                    '    <solid android:color="#00000000" />\n</shape>\n')
