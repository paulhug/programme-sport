# Revue esthétique et UX des livraisons — Programme Sport 2027

Relecture **Claude** (autorité design / UX) des interfaces produites par les autres agents, selon les critères du kit
[§15](DESIGN-UX-HANDOFF-2027.md#15-critères-dacceptation-ux-relecture-claude). Gravité : **Bloquant** (vérité, donnée,
accessibilité, action inaccessible) · **Majeur** (grammaire incohérente, composant recréé, état manquant, jargon
technique en surface produit) · **Mineur** (détail) — un écart mineur ne bloque jamais une famille.

La revue lit le **code** des branches ; elle n'exécute rien sur Android. Les preuves physiques (Galaxy, TalkBack réel)
restent à Cursor.

## Passage 1 — 2026-10-12

HEAD lus : Cursor `cursor/android-convergence-2027` `69b5a45` · Work `chatgpt/samsung-health-android-043` `66f0d04`
(mandat clos, base de Cursor) · Grok `grokbot/android-integration-pilot-2027` `198a8e7` · référence UI
`claude/youthful-faraday-jfif52` `0e6b449`.

**Périmètre réel.** Aucune branche d'écran `mistral/ui-2027-*` ou `grok/ui-2027-*` n'existe encore. Le pilote Grok
`198a8e7` ne contient aucun code Compose (module isolé, GPS simulé, CI émulateur). Le lab Mistral n'a pas d'`app-ui`.
Les seules interfaces produites par d'autres agents sont donc les **adaptations des écrans par Work**, reprises par
Cursor. Relues ci-dessous fichier par fichier (`app-ui/src/main/kotlin/com/programmesport/adaptive/`).

| ID | Fichier (branche Cursor) | Constat | Gravité | Suite |
| --- | --- | --- | --- | --- |
| RV-01 | `Today2027.kt` (`cba8d41`) | actions du héros en `FlowRow` (passent à la ligne au grand texte) ; feuille de citation défilable | conforme | **adopté** à l'identique dans la référence UI (ce passage) |
| RV-02 | `SessionCorrections.kt`, `PerformancePanels.kt`, `ProductActivityVisuals.kt`, `LiveSessionEditor.kt`, `RunningBenchmarkSetup.kt`, `Screens.kt` | durées et repos via `HumanDuration` au lieu de « 90 s » bruts | conforme (un seul formateur) | aucune |
| RV-03 | `Training2027.kt` | fin de minuteur annoncée à TalkBack (région « polie ») ; signal seulement si l'écran était visible | conforme | TalkBack réel : Cursor |
| RV-04 | `Screens.kt` (catalogue) | « n résultat(s) masqué(s) par la famille … » + « Voir toutes les familles » | conforme (un vide dit pourquoi) | aucune |
| RV-05 | `OutdoorLocationControls.kt` | « Rayon estimé par Android : … ; la position réelle peut être en dehors. » | conforme (vérité avant décoration) | aucune |
| RV-06 | `NativeMap.kt:611`, `OutdoorPositionDiagnostic.kt` | bouton « Diagnostic de position local » visible sur la carte Outdoor dès que la position est active ; le panneau parle de « renderer », GPU, âge monotone en ms, pixels de projection | **Majeur** | n'afficher le bouton que si `settings.developerDiagnosticsEnabled` (interrupteur « Diagnostics bêta » existant) ; outil conservé tel quel pour la recette — **CW-DESIGN-006** |
| RV-07 | `RunningProgramsScreen.kt` | attente = barre de progression nue ; échec = phrase générique sans bouton | Mineur | à l'occasion de R4 : `Reading2027("Calcul du programme…")` et `Unavailable2027(…, retry)` (§7) |
| RV-08 | `Training2027Host.kt` (`trainingRestrictions`) | le texte vient désormais de `SessionActionSafety` : « passer cette étape ou terminer la séance » (infinitif) là où l'app s'adresse à la personne (« passez ») | Mineur | propriétaire du moteur, au passage suivant ; la règle unique est la bonne décision |
| RV-09 | `Training2027Host.kt` | durée écoulée « … mesurées depuis le début », sinon formulation d'origine inconnue | conforme (mesure ≠ estimation) | aucune |
| RV-10 | `TrainingPages2027.kt`, `ExerciseDetails.kt` | écrans famille 12 absents chez Cursor | attendu | après audit de la PR #8 et arbitrage MA-06 ([PEDAGOGY-2027 §12](../contracts/PEDAGOGY-2027.md)) |

Familles en attente d'une décision Claude signalées par Cursor (`docs/cursor/ASSEMBLAGE-2027.md`, `69b5a45`) : HYROX
« niveaux d'habillage laissés à Claude » = D1 du kit (§14.2).

**Bilan du passage 1** : aucun écart bloquant ; un majeur (RV-06) transmis à Cursor ; deux mineurs notés. Prochain
passage : à la première PR d'écran Mistral Lab ou Grok, ou à un nouveau HEAD Cursor touchant `adaptive/`.
