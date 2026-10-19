# Checkpoint L-CL-18 — Bêta réelle 0.46 : diagnostic et correctifs P0 (14 octobre 2026)

## Mission et périmètre

Confronter la conception Experience 2027 aux **captures réelles** de la bêta 0.46 (Galaxy S25+), en se servant des
références Samsung Health (ensemble) et AllTrails (Outdoor seulement). Corriger dans le code Claude ce qui est visible
et faux. Spécifier à Cursor ce qui relève de l'hôte. Aucun moteur, stockage, routage ni branche d'autrui n'est modifié.

## Captures examinées et limites

- 30 captures réelles (B1 à B30) : Aujourd'hui, Entraînement, Outdoor, Programmes, Bibliothèque, Progrès, Santé
  « Données et sources ».
- Références : Samsung Health et AllTrails, examinées comme références, jamais comme écrans du produit.
- Non couverts par les captures : accueil Santé (mesures), fiche d'exercice ouverte, thème sombre sur l'appareil.
- Une capture ne prouve ni geste, ni fluidité, ni persistance, ni TalkBack parlé.
- **Aucune capture n'est versionnée** : elles montrent des données personnelles de santé et d'activité.

## État réel ↔ conception cible

Détail : [DIAGNOSTIC-BETA-046-REEL](../../design/DIAGNOSTIC-BETA-046-REEL.md) (P0-1 à P0-7, P1-1 à P1-8, P2).

## Travail produit (conception + implémentation Experience ; **pas** d'intégration Android)

| Correctif | Fichiers |
| --- | --- |
| P0-1 barre basse jamais tronquée | `app-ui/…/SignatureV2.kt` |
| P0-2 sigles intacts ; neuf jours sans lecture jamais masqués par une catégorie retirée | `experience-2027/…/health/HealthSync.kt` |
| P0-3 « Changer ma séance » au lieu de quatre puces ; feuille titrée | `experience-2027/…/today/TodayInteraction.kt`, `TodayComposer.kt` ; `app-ui/…/Today2027.kt` |
| P0-4 « N informations à compléter », dépliable | `app-ui/…/Programs2027.kt` |
| P0-5 dates françaises, accords | `app-ui/…/ProductActivityVisuals.kt`, `Glossary.kt` |
| Contrat hôte N1 à N7 | `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` |
| Kit v2.4, état | `docs/design/*`, `HANDOFF.md` |

## Tests et validations exécutés

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| `HealthSyncTest` (7, dont le cas exact de B28) ; `TodayInteractionTest` (7, dont « Changer ma séance ») ; `:experience-2027:test`, `:exercise-visual-2027:test` | JVM | verts |
| `NavigationLabels2027Test` (300 dp, police 110 %) ; `V2InteractionsTest` ; `*2027*`, `*Today*`, `*Sync*`, `*Glossary*`, `*Sketch*`, `DesignSystemJourneyTest` | Robolectric SDK 34 | verts |
| Lot élargi `*Program*`, `*Progress*`, `*Exercise*` : 469 cas, 10 échecs, tous dans d'anciens parcours `MainActivity` | Robolectric | **mêmes échecs sur le HEAD précédent `d843a02`** (Run52ProductShell, RunningPrograms, AssistantSavedObjects, Benchmark, UiJourney) ; `PerformanceReviewJourneyTest` instable en lot, 8 / 8 seul |
| `harness.sh test` (propre) | JVM | 381 / 381 |
| Banc desktop `compose-check.sh journeys` | Compose desktop | 60 / 60 |

## Non exécuté, et pourquoi

- APK, Galaxy, police Samsung réelle, TalkBack parlé : hors de mon rôle (Cursor, recette).
- Rendu de l'accueil Santé et des fiches réelles : pas de capture reçue.

## Risques et dépendances

- La largeur du libellé « Entraînement » dépend de la police Samsung : preuve Galaxy attendue.
- N1 à N7 et la coque Outdoor demandent l'hôte (Cursor).
- « Changer ma séance » guidé (L-CL-16) attend le moteur Mistral Sport.

## Réutilisable par Cursor

`HANDOFF-CLAUDE-BETA-REELLE` §1 (report tel quel) et §2 (spécifications N1 à N7, avec critères de validation).
