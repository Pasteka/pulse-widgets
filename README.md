# Pulse

Deux widgets d'écran d'accueil pour Android (pensés pour GrapheneOS) :

- **System Pulse** : batterie (niveau, état, puissance, tension, courbe sur 24 h), processeur, mémoire, température.
- **Météo** : heure, date, lever/coucher du soleil, conditions actuelles, courbe des 12 prochaines heures, 5 jours. Les données viennent de **Breezy Weather**, déjà installé sur le téléphone.

## Ce que l'appli peut faire, et rien d'autre

| Accès | |
|---|---|
| Internet | **Aucun** : la permission n'est pas déclarée, l'appli ne peut rien envoyer. |
| Localisation, capteurs, fichiers, contacts | Aucun |
| Données de Breezy Weather | Lecture seule, à autoriser à la main, révocable |
| Service résident + démarrage | Rafraîchir les widgets au déverrouillage |

Aucune bibliothèque externe : uniquement les API d'Android.

## Mise à jour des widgets

- **Mode A (par défaut)** : un service attend le déverrouillage et redessine les widgets à ce moment-là. Il ne fait rien entre-temps.
- **Mode B** : toutes les 15 minutes, sans service. Interrupteur dans l'appli.

## Processeur

Android interdit aux applis de lire la charge globale du processeur depuis la version 8. Pulse propose trois estimations sans permission (veille des cœurs, fréquences, API Android 16) et un écran de test pour choisir la plus fiable sur le téléphone.

## Compilation et installation

1. Chaque dépôt de fichiers sur la branche `main` lance la compilation sur GitHub (onglet **Actions**).
2. L'APK signé est publié dans **Releases**.
3. Obtainium surveille ce dépôt et propose la mise à jour.

Secrets nécessaires (Settings → Secrets and variables → Actions) : `KEYSTORE_BASE64` et `KEYSTORE_PASSWORD`.

## Modifier les icônes

Les icônes météo sont générées par `tools/icons.py` (`python3 tools/icons.py android app/src/main/res`).
