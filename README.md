# Pulse

Widgets d'écran d'accueil pour Android (pensés pour GrapheneOS et Niagara Launcher) :

- **Pulse** : en-tête fixe (horloge en Google Sans Flex, date, prochaine alarme, puis une ligne contextuelle : vigilance météo, sinon pluie dans l'heure, sinon lever ou coucher du soleil) et, en dessous, une page au choix par onglets en icônes : **Météo** (actuelle, min/max, indicateurs vent, humidité, UV et pollen, 5 prochaines heures), **Prévisions** (6 jours, jauges min/max), **Système** (batterie, autonomie, CPU, RAM, état thermique). À droite des onglets, un bouton ouvre la liste des profils Android.
- **Météo** et **System Pulse** : les mêmes pages en widgets séparés.

La météo vient de **Breezy Weather**, déjà installé sur le téléphone. Le système : batterie (niveau, état, puissance, autonomie estimée, courbe sur 24 h), processeur, mémoire, température.

Réglages façon menu Android : effet du fond (liquid glass par défaut, verre classique, contour, transparent), opacité, couleur d'accent (au choix, ou celle du fond d'écran via Material You), 8 styles d'horloge, animations facultatives (pluie, neige, soleil, reflet de charge, animées par le lanceur), seuil des vigilances, pluie dans l'heure, barres par cœur du processeur.

## Ce que l'appli peut faire, et rien d'autre

| Accès | |
|---|---|
| Internet | **Aucun** : la permission n'est pas déclarée, l'appli ne peut rien envoyer. |
| Localisation, capteurs, fichiers, contacts | Aucun |
| Données de Breezy Weather | Lecture seule, à autoriser à la main, révocable |
| Widget système des profils (« Multiuser ») | Affiché en coulisse pour le bouton de changement de profil ; autorisé une fois à la main |
| Service résident + démarrage | Rafraîchir les widgets au déverrouillage |

Couleurs des indicateurs : neutres, puis jaune, orange, rouge. Rafales 60 / 80 / 100 km/h (dès 50 pendant une vigilance vent), UV 3 / 6 / 8, pollen modéré / élevé / très élevé parmi les pollens cochés.

Aucune bibliothèque externe : uniquement les API d'Android.

## Mise à jour des widgets

- **Mode A (par défaut)** : un service attend le déverrouillage et redessine les widgets à ce moment-là ; écran allumé, il redessine aussi l'horloge à chaque minute. Écran éteint, il ne fait rien.
- **Mode B** : toutes les 15 minutes, sans service, avec l'horloge du système. Interrupteur dans l'appli.

## Processeur

Android interdit aux applis de lire la charge globale du processeur depuis la version 8. Pulse propose trois estimations sans permission (veille des cœurs, fréquences, API Android 16) et un écran de test pour choisir la plus fiable sur le téléphone.

## Compilation et installation

1. Chaque dépôt de fichiers sur la branche `main` lance la compilation sur GitHub (onglet **Actions**).
2. L'APK signé est publié dans **Releases**.
3. Obtainium surveille ce dépôt et propose la mise à jour.

Secrets nécessaires (Settings → Secrets and variables → Actions) : `KEYSTORE_BASE64` et `KEYSTORE_PASSWORD`.

## Police

L'horloge est dessinée avec **Google Sans Flex**, police libre sous licence SIL Open Font License 1.1 (texte dans `app/src/main/assets/OFL-google-sans-flex.txt`). Un widget ne pouvant pas utiliser de police personnalisée, l'heure est dessinée en image chaque minute, écran allumé.

## Modifier les icônes et les fonds

Les icônes sont générées par `tools/icons.py` (`python3 tools/icons.py android app/src/main/res`), les fonds par `tools/backgrounds.py` (`python3 tools/backgrounds.py android app/src/main/res`, fichiers `glass_*.xml` ; `preview` pour un aperçu avant / après). Les fichiers `widget_bg*.xml` des versions précédentes ne servent plus.

## Crédits

Certaines idées d'interface (fréquence par cœur, état thermique, animations lues par le lanceur, styles de fond) s'inspirent de [Nightshore](https://github.com/MahmoudUwk/nightshore) ; le code de Pulse est écrit indépendamment.
