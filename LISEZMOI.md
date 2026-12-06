# MISSION 2160 — Jeu J2ME pour itel IT2160

Jeu d'arcade vue de dessus, 128×160 pixels, Java ME (MIDP 2.0 / CLDC 1.1).
Fichier : `Mission2160.jar` (13 Ko) + `Mission2160.jad` (optionnel).

## Installation sur l'IT2160

1. Copier `Mission2160.jar` (et `Mission2160.jad` s'il est utilisé) à la
   racine de la carte microSD depuis un PC (lecteur de carte).
2. Insérer la carte dans le téléphone.
3. Sur le téléphone : menu **Applications** / **Java** / **File manager** →
   parcourir la carte SD → ouvrir `Mission2160.jar` (ou `.jad`) → **Installer**.
4. Le jeu apparaît ensuite dans le menu **Java** / **Applications** /
   **Games**.

Si le téléphone demande le `.jad`, garder les deux fichiers dans le même
dossier avec le même nom de base.

## Commandes

| Touche | Action |
|---|---|
| Croix directionnelle | Déplacer le vaisseau |
| OK / touche 5 / # | Tirer |
| * | Pause / retour |

## Contenu

- Menu principal + écran d'aide
- 3 vies, invincibilité temporaire après impact
- Drones ennemis (chasse + tirs), drones rapides à partir du niveau 2
- Obstacles (caisse) différents à chaque niveau, difficulté croissante
- Bonus (+25 points) et particules d'explosion
- Score, niveau, record sauvegardé en mémoire persistance (RecordStore) —
  conservé même après redémarrage et réinstallation

## Recompiler (PC)

Prérequis : JDK 8+ et les jars d'API dans `lib/`
(microemu-cldc / microemu-midp, téléchargeables sur Maven Central).

```
javac -encoding UTF-8 -cp "lib/microemu-cldc-2.0.1.jar;lib/microemu-midp-2.0.1.jar" -d classes src/mission2160/*.java
jar cfm Mission2160.jar manifest.txt -C classes .
```

## Tests à faire sur l'appareil réel

- [ ] Le .jar s'installe depuis la microSD
- [ ] Le jeu apparaît dans le menu et se lance
- [ ] Les 4 directions + tir répondent correctement
- [ ] `*` met en pause et reprend
- [ ] Le record survit à un redémarrage du téléphone
- [ ] Fluidité correcte (pas de ralentissement après plusieurs niveaux)
