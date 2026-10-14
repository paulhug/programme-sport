# Checkpoint L-CL-19 — Complément Santé (photos de la bêta réelle) et Forme et capacités (14 octobre 2026)

## Mission et périmètre

Intégrer au diagnostic existant les 14 photos (prises avec un second appareil) des écrans Santé et Progrès que
`FLAG_SECURE` empêche de capturer, sans refaire L-CL-18. Corriger ce qui relève du code Claude ; spécifier le reste à
Cursor. Aucun lecteur, connecteur, stockage ni branche d'autrui n'est modifié.

## Photos examinées et limites

- **Montrées** :
  - Santé : « Toutes mes données », « État de mes données », bilan Health Connect, mode diagnostic, feuille
    d'import Health Connect, synchronisation, « Données et sources » ;
  - Réglages ;
  - Progrès : Forme et capacités, Corps, graphe du poids.
- **Pas montré** : l'accueil de l'onglet Santé (`Health2027`). La photo titrée « Santé » est la page « Toutes mes
  données ». Le constat sur l'accueil reste ouvert.
- Photos de biais, en partie masquées par un doigt : les textes ont été lus quand ils étaient lisibles, sans rien
  supposer au-delà.
- Une photo ne prouve aucun comportement.
- Aucune photo n'est versionnée (données de santé).

## État réel ↔ cible

[DIAGNOSTIC-BETA-046-REEL §5 bis](../../design/DIAGNOSTIC-BETA-046-REEL.md) : S1 à S10.

**Découverte principale (S1)** :
- Le lecteur automatique ne relit rien tant qu'un aperçu attend confirmation (`HealthAutoReader`, `NEEDS_REVIEW`).
- Rien ne le disait : « Lecture … pas encore aboutie » alors que l'étape était verte, Progrès « aucun repère cardio
  récent », et quatre « dernières lectures » différentes selon l'écran (S2).

## Travail produit (implémentation Experience ; **pas** d'intégration Android)

| Correctif | Fichiers |
| --- | --- |
| S1 aperçu en attente : « aperçu lu », lectures automatiques dites suspendues | `experience-2027/…/health/HealthSync.kt` |
| S6 cardio : « Aucune fréquence cardiaque reçue depuis 24 h » | `app-ui/…/CapacitiesScreen.kt` |
| S8 noms d'applications au lieu des paquets | `app-ui/…/CapacitiesScreen.kt` (`sourceAppFr`) |
| S9 Forme et capacités : héros vide retiré ; dimensions avec repères d'abord ; vides en lignes compactes | `app-ui/…/CapacitiesScreen.kt` |
| S10 « 1 mesure », pas d'heure sur un jour | `app-ui/…/ObservationProgressPanel.kt` |
| Contrats S2 (vocabulaire unique lue / confirmée / tentée, source unique), S3, S4, S5, S7 | `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 bis |

## Tests et validations exécutés

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| `HealthSyncTest` (8, dont le cas exact de la photo P7) | JVM | 8 / 8 |
| `SourceNames2027Test` | JVM (app-ui) | 1 / 1 |
| `CapacitiesJourneyTest` (360 dp, police 130 % ; les cinq dimensions ouvrent ; vides groupés) ; `ObservationProgressJourneyTest` (libellés mis à jour) | Robolectric SDK 34 | 3 / 3 ; 6 / 6 |
| Non-régression `*2027*`, `*Today*`, `*Sync*`, `*Health*`, `*Observation*`, `:experience-2027:test` | JVM, Robolectric | 427 cas, 1 échec : `ProductChartGapsTest`, **déjà en échec sur `d843a02`** (préexistant, non lié) |
| `harness.sh test` ; banc desktop (sur le code final) | JVM ; Compose desktop | 382 / 382 ; 60 / 60 |

## Non exécuté, et pourquoi

- Galaxy, TalkBack, la reprise des lectures après confirmation : à vérifier sur l'appareil (Cursor, recette).
- L'accueil Santé : pas de photo.

## Risques et dépendances

- S2 demande à Cursor d'unifier les registres de lecture.
- Tant que ce n'est pas fait, les écrans hôtes gardent leurs propres mots.

## Réutilisable par Cursor

`HANDOFF-CLAUDE-BETA-REELLE.md` §2 bis : report tel quel, puis spécifications S2 à S7 avec critères.
