# Revue esthétique et UX des livraisons — Programme Sport 2027

Relecture **Claude** (autorité design / UX) des interfaces produites par les autres agents, selon les critères du kit
[§15](DESIGN-UX-HANDOFF-2027.md#15-critères-dacceptation-ux-relecture-claude). Gravité : **Bloquant** (vérité, donnée,
accessibilité, action inaccessible) · **Majeur** (grammaire incohérente, composant recréé, état manquant, jargon
technique en surface produit) · **Mineur** (détail) — un écart mineur ne bloque jamais une famille.

« Validé esthétiquement » (vocabulaire du registre UI de Cursor, `docs/cursor/REGISTRE-UI-2027.md`) = Claude a relu
les écrans **assemblés**. Ce n'est ni un test Android, ni une recette Galaxy, ni TalkBack réel : ces preuves restent à
Cursor.

## Passage 1 — 2026-10-12

HEAD lus : Cursor `cursor/android-convergence-2027` `cd806d6` · Work `chatgpt/samsung-health-android-043` `66f0d04`
(mandat clos, base de Cursor) · Grok `grokbot/android-integration-pilot-2027` `198a8e7` · référence UI
`claude/youthful-faraday-jfif52`.

**Périmètre réel.** Aucune branche d'écran `mistral/ui-2027-*` ou `grok/ui-2027-*` n'existe encore. Le pilote Grok
`198a8e7` ne contient aucun code Compose (module isolé, GPS simulé, CI émulateur). Le lab Mistral n'a pas d'`app-ui`.
Les interfaces produites par d'autres agents sont donc : la **famille 12 assemblée par Cursor** (`cd806d6`) et les
**adaptations des écrans par Work**, reprises par Cursor.

### Famille 12 assemblée (Cursor `cd806d6`) — **validée esthétiquement**

| Vérification | Résultat |
| --- | --- |
| Écran, scènes, test de parcours, pack, lexique | **identiques octet pour octet** à la livraison Claude `c469764` (`Pedagogy2027.kt`, `ExerciseDetails.kt`, `TrainingPages2027.kt`, `ExerciseFacts` / `GlossaryLinks` / `LearningPath` / `SessionGuide`, `Pedagogy2027JourneyTest`, `base-fr.json` + empreinte, `tools/glossary.py`) |
| Raccords d'hôte | `MainActivity` : `pack`, `sessionStep` (avec `liveOpen`), `activities` — conforme au HANDOFF §4 bis ; `TrainingPreviewHost` : guide calculé une fois par plan et passé en dernier argument — conforme |
| Banc desktop **sur la base Cursor** (worktree détaché de `cd806d6`, banc de la référence) | `types` OK ; parcours pédagogie **7/7** ; ensemble des parcours 45/46 (le 46ᵉ : voir RV-12) |
| Rendus sur la base Cursor | fiche, définition ouverte sous les mots, « Comprendre cette séance » : clair, **sombre**, **360 dp × 200 %** relus — aucun mot coupé, actions atteignables, contraste lisible |
| Non exécuté | Gradle Android, Robolectric, ART, Galaxy, TalkBack réel |

Réserves (n'empêchent pas la validation) : R22 carte anatomique 2D dans la fiche reste à faire (délégable, §14.1) ;
frontière avec `TeachingEngine` à arbitrer (MA-06, [PEDAGOGY-2027 §12](../contracts/PEDAGOGY-2027.md)).

### Écrans adaptés par Work (repris par Cursor)

Relus fichier par fichier (`app-ui/src/main/kotlin/com/programmesport/adaptive/`).

| ID | Fichier (branche Cursor) | Constat | Gravité | Suite |
| --- | --- | --- | --- | --- |
| RV-01 | `Today2027.kt` (`cba8d41`) | actions du héros en `FlowRow` (passent à la ligne au grand texte) ; feuille de citation défilable | conforme | **adopté** à l'identique dans la référence UI |
| RV-02 | `SessionCorrections.kt`, `PerformancePanels.kt`, `ProductActivityVisuals.kt`, `LiveSessionEditor.kt`, `RunningBenchmarkSetup.kt`, `Screens.kt` | durées et repos via `HumanDuration` au lieu de « 90 s » bruts | conforme (un seul formateur) | aucune |
| RV-03 | `Training2027.kt` | fin de minuteur annoncée à TalkBack (région « polie ») ; signal seulement si l'écran était visible | conforme | TalkBack réel : Cursor |
| RV-04 | `Screens.kt` (catalogue) | « n résultat(s) masqué(s) par la famille … » + « Voir toutes les familles » | conforme (un vide dit pourquoi) | aucune |
| RV-05 | `OutdoorLocationControls.kt` | « Rayon estimé par Android : … ; la position réelle peut être en dehors. » | conforme (vérité avant décoration) | aucune |
| RV-06 | `NativeMap.kt:611`, `OutdoorPositionDiagnostic.kt` | bouton « Diagnostic de position local » visible sur la carte Outdoor dès que la position est active ; le panneau parle de « renderer », GPU, âge monotone en ms, pixels de projection | **Majeur** | n'afficher le bouton que si `settings.developerDiagnosticsEnabled` (interrupteur « Diagnostics bêta » existant) ; outil conservé tel quel pour la recette — **CW-DESIGN-006** |
| RV-07 | `RunningProgramsScreen.kt` | attente = barre de progression nue ; échec = phrase générique sans bouton | Mineur | à l'occasion de R4 : `Reading2027("Calcul du programme…")` et `Unavailable2027(…, retry)` (§7) |
| RV-08 | `Training2027Host.kt` (`trainingRestrictions`) | le texte vient désormais de `SessionActionSafety` : « passer cette étape ou terminer la séance » (infinitif) là où l'app s'adresse à la personne (« passez ») | Mineur | propriétaire du moteur, au passage suivant ; la règle unique est la bonne décision |
| RV-09 | `Training2027Host.kt` | durée écoulée « … mesurées depuis le début », sinon formulation d'origine inconnue | conforme (mesure ≠ estimation) | aucune |

### Outillage de preuve

| ID | Constat | Gravité | Suite |
| --- | --- | --- | --- |
| RV-11 | la base Cursor porte un **banc desktop ancien** (`tools/v2/compose-check/` sans `LargeText2027`, `States2027`, `Pedagogy2027` dans ses listes, sept rendus absents) : les agents qui partent de cette base ne pourraient pas produire les preuves du §15 | **Majeur** (bloque la délégation, pas le produit) | banc de la référence mis à niveau pour compiler **aussi** la base Cursor (stubs d'archive Work U, cycle de vie, cas Robolectric écartés et nommés) ; en attendant que Cursor le reprenne, chaque branche d'écran le récupère : `git checkout origin/claude/youthful-faraday-jfif52 -- tools/v2` — **CW-DESIGN-006** |
| RV-12 | sur la base Cursor, `Health2027JourneyTest.revisionExclusionOriginalAndExplicitAssistantContextShareTheIntegratedFacts` attend « révisé par la source », qui vient de l'index de révisions de l'archive SQLCipher ; `ExerciseSheet2027JourneyTest` charge le vrai pack (cas Robolectric de Work) | limite du banc | non comptés comme exécutés ; relèvent de Robolectric / ART chez Cursor |

Familles en attente d'une décision Claude signalées par Cursor (`docs/cursor/ASSEMBLAGE-2027.md`) : HYROX « niveaux
d'habillage laissés à Claude » = D1 du kit (§14.2).

**Bilan du passage 1** : famille 12 assemblée **validée esthétiquement** ; aucun écart bloquant ; deux majeurs
transmis à Cursor (RV-06 produit, RV-11 outillage, déjà résolu côté référence) ; deux mineurs notés. Prochain passage :
à la première PR d'écran Mistral Lab ou Grok, ou à un nouveau HEAD Cursor touchant `adaptive/`.
