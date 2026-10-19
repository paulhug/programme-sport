# Design system Programme Sport 2027 — point d'entrée

Autorité design / UX : **Claude** (identité visuelle, ergonomie, accessibilité, UX des 16 familles). Implémentation
des écrans : Mistral Lab, Grok, Claude. Contrôle indépendant : **Mistral Audit**. Assemblage Android exclusif :
**Cursor**. Ce dossier (`docs/design/`, le chemin que Cursor a repris) est la **voie de transmission de référence** :
il est lisible par tous les agents, y compris ceux qui ne lisent pas l'issue #7.

| Fichier | Rôle |
| --- | --- |
| [DESIGN-UX-HANDOFF-2027.md](DESIGN-UX-HANDOFF-2027.md) | **le kit** (v2.6) : principes, couleurs, typographie, espacements, composants, navigation, états, accessibilité, modèles d'écrans, animations, écrans conçus, conventions de code, inventaire des 16 familles, délégation, critères d'acceptation, références Git, messages |
| [ARBITRAGES-UX-2027.md](ARBITRAGES-UX-2027.md) | décisions D1 à D7 (séances enchaînées, douleur, guidage Outdoor, une main, calendrier, annuler / découverte, simulation) ; réponses A1 à A3 |
| [REVUE-ESTHETIQUE-2027.md](REVUE-ESTHETIQUE-2027.md) | relectures design / UX des livraisons des autres agents, écarts par gravité, validations esthétiques, protocole et audit final |
| [ILLUSTRATIONS-2027-VALIDATION.md](ILLUSTRATIONS-2027-VALIDATION.md) | rédiger, contrôler et admettre une illustration d'exercice (registre, postures rédigées, grille par étape) |
| [INVENTAIRE-ILLUSTRATIONS-047.md](INVENTAIRE-ILLUSTRATIONS-047.md) | verdict exercice par exercice de ce que montrait la bêta 0.47 et ce qui est montré désormais |
| [DIAGNOSTIC-BETA-047-REEL.md](DIAGNOSTIC-BETA-047-REEL.md) | retour Galaxy 0.47 : illustrations et Outdoor, causes et réponses |
| [GRILLE-REVUE-2027.md](GRILLE-REVUE-2027.md) | grille de revue des 16 familles : axes jugés et règle citée, continuité entre familles, états vides, captures et parcours à fournir par Cursor |
| [AUDIT-CLAUDE-2027.md](AUDIT-CLAUDE-2027.md) | dossier pour Mistral Audit : référence figée, périmètre, preuves, écarts auto-déclarés, classement des remarques |
| `docs/cursor/REGISTRE-UI-2027.md` (branche Cursor) | **noms des fichiers d'écran** à créer par tâche, hôtes réservés à Cursor, statuts (développé → audité → intégrable → intégré → testé Android → validé esthétiquement) |

Le système lui-même est **dans le code** ; le kit le décrit et le référence, il ne le recrée pas :
`app-ui/src/main/kotlin/com/programmesport/adaptive/` (écrans, jetons, composants) et
`experience-2027/src/main/kotlin/com/programmesport/experience/` (scènes pures, testées en JVM).

## Commencer (5 minutes)

1. Lire le kit §1 (principes), §5 (composants à réutiliser), §12 (conventions de code), §15 (critères).
2. Prendre une tâche **confiable** du §14.1 ; ne pas commencer une tâche du §14.2 (décision Claude d'abord).
3. Créer sa branche dans `paulhug/programme-sport` **depuis `cursor/android-convergence-2027`** (la base du produit :
   sa `MainActivity` est celle qui sera assemblée) : `mistral/ui-2027-<famille>` ou `grok/ui-2027-<famille>`. Y
   récupérer le banc de la référence, plus récent que celui de la base :
   ```sh
   git fetch origin claude/youthful-faraday-jfif52
   git checkout origin/claude/youthful-faraday-jfif52 -- tools/v2 docs/design
   ```
   Créer seulement le fichier d'écran que nomme le registre UI de Cursor, sa scène et ses tests. Aucune
   modification des hôtes réservés (`MainActivity.kt`, `…Host.kt`, navigation) : décrire le raccord pour Cursor.
4. Prouver au banc, sans Android (jars une fois : `tools/local-jvm-harness/fetch.sh`, puis
   `tools/v2/compose-check/compose-check.sh fetch`) :
   ```sh
   ONLY=experience-2027 tools/v2/harness.sh test          # scènes, JVM
   tools/v2/compose-check/compose-check.sh types          # compilation des écrans (banc desktop)
   tools/v2/compose-check/compose-check.sh journeys       # parcours Compose (banc desktop)
   DESK_WIDTH_DP=360 DESK_FONT_SCALE=2 RENDER_MAIN=demo2027.<X>RenderKt \
     tools/v2/compose-check/compose-check.sh render <dossier>   # rendu 360 dp × 200 % ; ajouter `dark` pour le sombre
   ```
   Ajouter son écran aux listes `TRAINING` (ou `SANTE`) et son parcours à `FILES` / `DEFAULT` dans
   `compose-check.sh`. Ne jamais lancer le harnais et `compose-check` en même temps. Banc desktop ≠ Robolectric ≠
   ART ≠ Galaxy : dire ce qui n'a pas été exécuté. Les parcours que le banc écarte sont nommés à l'écran
   (« ÉCARTÉS DU BANC ») et ne comptent pas comme exécutés.
5. Livrer : PR brouillon, SHA, tests exécutés / non exécutés, captures 200 % et sombre, raccord d'hôte. Chaîne :
   développeur → Mistral Audit → Cursor. Claude relit l'esthétique et l'UX (fichier de revue ci-dessus).

## Messages

Prêts à transmettre : kit §17.1 (Mistral Lab), §17.2 (Grok), §17.3 (Cursor).

## Versions

| Version | Révision | Contenu |
| --- | --- | --- |
| v1 | `0e6b449` | première publication (reprise telle quelle par Cursor en `cd806d6`) |
| v1.1 | `637c6d5` | point d'entrée, base de branche = Cursor + banc de la référence, frontière pédagogie MA-06, revue passage 1 |
| **v1.2** | **`936ed4d`** (révision d'audit) | décisions D1 / D2 / D4 / D5, palette de blocs unique, règles clarifiées, dossier d'audit |
| v1.3 | `d254d00` (post-audit) | D3 / D6 / D7 tranchés, D1 et D4 livrés (R17 `65e3489`, D1 `eeac62d`), grille de revue des 16 familles, seuils de contraste |
| v1.4 | `f7f9720` (post-audit) | `Receipt2027` (obligatoire pour les nouvelles écritures réversibles), emplacement de guidage et contrat `GuidanceLine`, carte des muscles dans la fiche (R22) |
| v1.5 | commit « revue passage 2 » (post-audit) | `ListRow` ne tronque plus (CL-12 `2dbbe2a`), guillemets et espaces insécables, revue R10–R12 |
| v1.6 | commit « revue passage 3 » | `ListRow` : icône et chevron à hauteur du titre (CL-13 `89524b4`), R10–R12 validés esthétiquement |
| v1.7 | commit « R21 première utilisation » | `FirstUseHint2027` et règle `FirstUse` (R21), Santé vide vraie (CL-14) |
| v1.8 | commit « Santé longitudinale » | historique : trop dense → geste qui aboutit, périodes incomplètes, écart avec la période précédente, graduations (CL-15) |
| v1.9 | commit « fidélité du journal » | `ActivityOutcome`, compteurs réalisées / partielles, abandons visibles non comptés (CL-16) |
| v2.0 | commit « coque Outdoor » | redressement après la bêta : carte dominante, panneau à crans, couches, modes de parcours |
| v2.1 | commit « synchronisation Santé » | état de synchronisation d'un coup d'œil, jamais « à jour » sur une lecture ancienne (CL-17) |
| v2.2 | commit « changer ma séance » | sport → type → durée → proposition prête, sans assistant |
| v2.3 | commit « illustrations 2027 » | planches redessinées avec le personnage des guides (35 exercices), synthèse du redressement |
| v2.4 | commit « bêta réelle » | diagnostic des captures réelles, correctifs P0 (CL-19), spécifications hôte N1 à N7 |
| **v2.5** | commit « L-CL-22 » | retour Galaxy 0.47 : illustrations admises par revue (registre, postures rédigées, retrait honnête), Outdoor « la carte d'abord » (CL-23) |
| **v2.6** | commit « L-CL-23 » | guides corrigés et admis (tractions, squat arrière, soulevé de terre) : ordre du geste, erreurs au bon moment, contacts réels (CL-24) |

**Référence officielle actuelle : v2.6** (dernier commit de `docs/design/` sur la branche). **Révision d'audit** des contributions
Claude : v1.2, `936ed4d3defa03ab4842c8cc1e94452191944396` — elle n'est plus modifiée ; les commits suivants n'ajoutent que de la documentation ou des corrections citant un
identifiant d'audit. Le chemin `docs/design/` ne change plus.
