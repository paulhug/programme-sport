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

## Passage 2 — 2026-10-12 : R10, R11, R12 assemblés

**Matière revue** : écrans de Grok (lot PR #10, `c25aff043400d45114fa038cbccb8932fb9f67bb`, qualifié **PRÊT À INTÉGRER** par
Mistral Audit au cycle 4) assemblés par Cursor (`b51a5998db864155b4aab536bdaf74df1363c4d8`). Vingt rendus du **banc
desktop** (Compose desktop, pas Android) à 360 dp × police 200 %, clair et sombre : `docs/cursor/revue-outdoor-r10-r12/`
sur la branche Cursor ; demande `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md`. Sources des trois écrans lues sur la même
branche. Grille : [GRILLE-REVUE-2027](GRILLE-REVUE-2027.md) famille 06.

**Ce que ce passage ne juge pas** : l'application Android tournant sur un appareil, TalkBack réel, Galaxy, la page hôte
`RoutePlanner` autour des trois écrans, la largeur 411 dp à 100 % (non fournie). Une revue de rendus de composants
raccordés n'est pas une validation de l'application assemblée.

| ID | Écran | Constat | Règle citée | Nature | Gravité | Correction | Responsable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| RV-13 | R11 `LongRoutes2027` | « Descendre » coupé en « Descen / dre » dans les deux parties, clair et sombre ; « Monter » et « Descendre » sont une `Row` sans repli | kit §8 : aucun mot coupé à 360 dp × 200 % ; outil `ActionPair` | conformité objective | **Bloquant** | remplacer la `Row` par `ActionPair(start = { Monter }, end = { Descendre })` (`LargeText2027.kt`) : côte à côte si les deux mots tiennent, l'un sous l'autre sinon ; cibles 48 dp et étiquettes inchangées | Grok, puis Mistral Audit, puis Cursor |
| RV-14 | R10 `PlaceSearch2027`, R12 `OfflineZones2027` | sous-titres coupés par « … » ; texte caché : « Même nom ailleurs » (premier Annecy), « Canada · Même nom ailleurs » (second Annecy), « l'ancien fond, s'il existe, est conservé » (Vercors en échec) | §1.3 vérité avant décoration ; §7 un échec dit ce qui reste vrai ; §8 grand texte | conformité objective | **Bloquant** | **défaut du composant du kit `ListRow`** (Claude), pas des écrans de Grok : corrigé, CL-12 `2dbbe2a` (`ListRow` ne tronque plus ; test qui échoue sur l'ancien composant). Aucun écran de Grok à modifier | Claude (fait) ; Cursor : report du hunk de `DesignSystem.kt` |
| RV-15 | R10, lecture | « Recherche de « Annecy » » : le guillemet fermant part seul à la ligne | typographie française : règle ajoutée au kit v1.5 (§3) | décision esthétique | Mineur | espaces insécables à l'intérieur des guillemets quand le texte cité est dynamique : `"Recherche de « $query »."` | Grok, au passage suivant |
| RV-16 | R10 | une loupe (`SportIcons.Search`) en tête de chaque résultat : elle dit « chercher », pas « un lieu » | §5 : l'icône d'une ligne dit ce qu'est la ligne | décision esthétique | Mineur | `SportIcons.Routes` (icône de l'univers Outdoor) | Grok, au passage suivant |

**Conforme sur ces rendus** : titres `FitText` sans mot coupé ; états §7 (lecture `Reading2027` avec la phrase de ce qui se
lit, échec `Unavailable2027` qui dit ce qui reste et « Réessayer », vides avec une phrase d'absence) ; thème sombre lisible ;
cibles 48 dp ; honnêteté des faits (distance inconnue jamais remplacée par une somme, aucune zone « prête » décidée par
l'écran, rien n'est écrit par ces écrans, donc aucun reçu D6 à prévoir) ; grammaire de liste commune (`ListRow`).

**À vérifier sur l'application assemblée** (non jugeable ici) : R11 vide (« Ajoutez une liaison, une boucle ou un
aller-retour ») n'a pas d'action dans le composant ; la première action réelle (D6 §7) doit être visible juste au-dessus,
dans `RoutePlanner` ; retour au même endroit ; 411 dp × 100 %.

**Verdict esthétique du passage 2** : R10, R11 et R12 **ne sont pas validés esthétiquement — corrections demandées**
(RV-13 chez Grok ; RV-14 corrigé côté kit, à reporter par Cursor). Validation au passage suivant sur : un SHA Grok qui
corrige RV-13 et que l'audit a qualifié, le report de CL-12 par Cursor, de nouvelles captures R10 et R12 (360 dp × 200 %,
clair et sombre) et 411 dp × 100 %. RV-15 et RV-16 ne bloquent pas. Ce verdict esthétique n'est ni Validé Android ni
Validé Galaxy.

## Passage 3 — préparation (2026-10-13), verdict non rendu

**Pas de verdict.** Le passage 3 se rend sur l'assemblage Cursor qui contient à la fois le correctif Grok et le
`ListRow` de L-CL-07. Au 2026-10-13, l'assemblage `b51a5998` contient encore `c25aff04` (avant correctif) et
L-CL-07 n'est pas reporté. Ce qui suit est une lecture de code, pas une revue de rendu.

**Pré-lecture de `grok/ui-2027-outdoor-cursor` `5720ba9b` (L-GK-10, non audité)**, diff contre `c25aff04` :

| Écart | Remède demandé au passage 2 | Lu dans le code | Reste à voir sur le rendu assemblé |
| --- | --- | --- | --- |
| RV-13 | « Monter » / « Descendre » dans `ActionPair` | `LongRoutes2027.kt` : `Row` remplacé par `ActionPair(start, end)`, cibles 48 dp et étiquettes inchangées | « Descendre » entier à 360 dp × 200 %, empilement propre, aucun bouton plus haut que l'autre sans raison |
| RV-15 | guillemets français insécables | `OutdoorPlanning.kt` : `« … »` pour la recherche en cours et le vide | « Recherche de « Annecy » » sans guillemet orphelin en fin de ligne |
| RV-16 | icône de l'univers Outdoor pour un lieu | `PlaceSearch2027.kt` : `SportIcons.Routes` | même icône et même couleur que les autres lignes Outdoor |
| RV-14 | `ListRow` sans troncature (Claude, L-CL-07 `2dbbe2a0`) | non concerné par ce SHA | sous-titres entiers dans R10 et R12, hauteur de ligne accrue voulue (kit v1.5 §3) |

Les remèdes sont ceux du passage 2, sans écart de méthode. Aucun écart nouveau n'est lu dans ce diff.

**Matière attendue de Cursor pour rendre le verdict** : SHA assemblé contenant `5720ba9b` (ou un descendant audité)
et L-CL-07 ; captures Robolectric ou appareil de R10, R11, R12, clair et sombre, 360 dp × 200 % et 411 dp × 100 % ;
pour R11, une étape au milieu de la liste (les deux boutons actifs) et la première (« Monter » inactif). Vigilance
signalée par l'audit (P3) : les écrans Journal et Sources de Mistral Lab emploient aussi `ListRow` ; leurs captures
après report de L-CL-07 entrent dans le même passage.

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
