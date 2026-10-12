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

Réserves (n'empêchent pas la validation) : R22 carte anatomique 2D dans la fiche — reprise et livrée par Claude après la révision d'audit ([HANDOFF post-audit](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md#r22--carte-des-muscles-dans-la-fiche-dexercice-reprise-par-claude)), à assembler par Cursor ;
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
| RV-06 | `NativeMap.kt:611`, `OutdoorPositionDiagnostic.kt` | bouton « Diagnostic de position local » visible sur la carte Outdoor dès que la position est active ; le panneau parle de « renderer », GPU, âge monotone en ms, pixels de projection | **Majeur** | n'afficher le bouton que si `settings.developerDiagnosticsEnabled` (interrupteur « Diagnostics bêta » existant) ; outil conservé tel quel pour la recette — **CW-DESIGN-006**. Correction proposée par Grok (`grok/ui-2027-outdoor-cursor` `60e1e7b`, « masque le diagnostic hors du mode développeur ») : à auditer, puis à intégrer par Cursor |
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

## Protocole des passages suivants (à partir de la v1.2 du kit)

**Ordre.** (1) Mistral Audit contrôle techniquement un lot ; (2) le développeur corrige les anomalies confirmées ;
(3) Claude fait la revue esthétique du lot **stabilisé** (SHA cité par l'audit). Un lot non audité peut recevoir une
réponse à une question précise (comme A1 à A3), pas une revue complète.

**En attente d'audit au 2026-10-12** (non revus ici, conformément à l'ordre) :
- Mistral Lab : onze tâches R en patchs isolés dans `programme-sport-lab`, `mistral/sport-hardening-2027` `325a322`
  (`docs/ui-deliverables/`), scènes et tests dans le lab ;
- Grok : `grok/ui-2027-outdoor-cursor` `60e1e7b` (R10 à R12 sur la base Cursor, fiche RV-06) et
  `grok/ui-2027-outdoor` `49b50bb`.

**Grille d'examen** (chaque point noté conforme / écart) : fidélité à Experience 2027 (un objet principal, profondeur à
un geste, vérité) ; composants du kit réutilisés ; typographie (§3) ; espacements (§4) ; hiérarchie visuelle (overline
→ titre → résumé → sections) ; navigation (retour au même endroit, une action principale) ; ergonomie (cibles, zone du
pouce en séance) ; accessibilité visuelle (contraste, couleur jamais seule) ; lisibilité à 360 dp × 200 % ; thème
sombre ; transitions et interactions (§10, mouvement réduit) ; **harmonie entre familles** (mêmes couleurs de bloc,
mêmes états, mêmes en-têtes, mêmes reçus).

**Format d'un écart transmis** : identifiant `RV-nn`, fichier et ligne sur le SHA revu, constat, gravité, **instruction
de correction précise** (ce qu'il faut voir à la fin, le composant ou le jeton à utiliser), responsable. Claude ne
modifie pas la branche du développeur. Un écart purement technique repéré en revue est transmis à Mistral Audit, pas
traité comme un arbitrage.

## Audit esthétique final après assemblage (Cursor)

Les composants conformes un par un peuvent être incohérents une fois réunis : ce passage examine **le produit
assemblé** et la continuité entre écrans.

**Matière demandée à Cursor** — liste détaillée par famille : [GRILLE-REVUE-2027 §4](GRILLE-REVUE-2027.md) (le banc desktop ne remplace pas le rendu Android) : captures Robolectric ou appareil de
chaque écran ci-dessous, en clair et en sombre, à 360 dp et police 200 %, avec le SHA assemblé ; une courte vidéo des
passages (ouvrir / revenir) pour les transitions.

**Écrans** : Aujourd'hui · navigation globale (cinq destinations, barre de reprise) · Programmes et objectifs · aperçu,
séance vivante, bilan · fiche exercice et pédagogie · Outdoor (carte, parcours, profil, sortie, hors ligne) · Santé
(accueil, métrique, historique, synchronisation) · Progrès / statistiques · Journal · citations et bibliothèque ·
réglages, sauvegarde, consentements · douleur · calendrier · séances enchaînées.

**Continuité vérifiée** : une même donnée garde sa couleur, son unité et son mot d'un écran à l'autre (blocs, familles,
provenance) ; le retour ramène au même endroit ; un état d'attente, d'échec ou d'absence se dit partout de la même
façon ; une seule action principale par écran ; les reçus arrivent après l'effet ; aucune rupture de rythme entre un
écran Claude et un écran Mistral Lab ou Grok voisin.

**Sortie** : un passage « final » dans ce fichier, écarts par responsable (Claude, Mistral Lab, Grok, Cursor) ; Mistral
Audit vérifie ensuite les régressions techniques des corrections.
