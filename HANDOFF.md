La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## Reprise Claude — Experience 2027 (12 octobre 2026)

**Décision du propriétaire du 17 octobre 2026** : Work est le responsable exclusif de l'intégration Android finale, de
la qualification consolidée et des futures APK Preview ; Cursor n'est plus intégrateur final. Aucune nouvelle APK
utilisateur pour l'instant. Les mentions ci-dessous qui confient l'intégration à Cursor (chaîne du 12 octobre) sont
historiques ; les lots Claude à partir de L-CL-23 s'adressent à Work.

Chaîne du 12 octobre (historique) : développeurs (Claude, Mistral Sport, Grok) → Mistral Audit → Cursor → recette
finale.

Point d'entrée des livraisons : branche `handoff/experience-2027`, dossier `handoff/claude/` (index `HANDOFF.md`, fiches
L-CL-01 à L-CL-08, fusionnées par les PR #16 et #17). Le statut qui fait foi : `handoff/REGISTRE-GLOBAL.md`. Protocole :
`handoff/PROTOCOLE-LIVRAISON.md` (une PR documentaire par publication, uniquement dans `handoff/claude/`). L'issue #7
n'est pas lisible par Cursor : la coordination passe par `handoff/experience-2027`.

## Kit et contrats UX actifs (cette branche)

- Kit design / UX `docs/design/` : **v2.6** (guides tractions, squat arrière et soulevé de terre corrigés et admis par revue, CL-24 ; v2.5 retour Galaxy 0.47, [diagnostic](docs/design/DIAGNOSTIC-BETA-047-REEL.md), illustrations admises par revue et Outdoor « la carte d'abord » ; v2.4 bêta réelle, [diagnostic](docs/design/DIAGNOSTIC-BETA-046-REEL.md) ; v2.3 illustrations `cdcdf59`, v2.2 « Changer ma séance » `353ceab`, v2.1 synchronisation Santé `edaed81`, v2.0 coque Outdoor `40d4f8a`). Synthèse : [REDRESSEMENT-BETA-046](docs/design/REDRESSEMENT-BETA-046.md). Version auditée : v1.1 `637c6d5`. v1.2 `936ed4d` soumise à
  l'audit, sans verdict.
- Arbitrages D1 à D7 et réponses A1 à A3 : `docs/design/ARBITRAGES-UX-2027.md`. Grille : `docs/design/GRILLE-REVUE-2027.md`.
  Revues : `docs/design/REVUE-ESTHETIQUE-2027.md`. Dossier d'audit : `docs/design/AUDIT-CLAUDE-2027.md`.
- Instructions Cursor : `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md`, `docs/cursor/HANDOFF-CLAUDE-FAMILLE-12.md`.
- Contrats Experience : `docs/contracts/` (notamment `PEDAGOGY-2027.md`, `ASSISTANT-2027.md`, `EXERCISE-VISUALS-2027.md`).
- Arbitrages Claude toujours actifs sur les préparations plateforme (détail et mesures :
  [EXPLORER-HOST](docs/PLATFORM-2027-EXPLORER-HOST.md)) : Host 7c90 **REJETÉ / SUPERSEDED comme écran** ; Saver sans
  scène, validation worker, Editorial durable/binding et dessin natif **ADOPTÉS PAR CLAUDE** ; runtime Explorer et patch
  Today **ADAPTÉS PAR CLAUDE** ; bridge accessible, selection policy et compensation viewport **REJETÉS / SUPERSEDED**,
  remplacés par SelectTarget et le cadre stable de Claude. Toute préparation externe reste candidate et non normative
  jusqu'à adoption explicite par Claude, sans considération du coût engagé.

## Chantier illustrations : EN PAUSE

Décision du propriétaire du 18 octobre 2026 : création et amélioration des illustrations suspendues jusqu'à nouvel ordre
explicite (aucune reprise spontanée). Dernier état, reste à faire, travail interrompu et outillage :
[atelier-pause](docs/evidence/claude-l-cl-24/atelier-pause/README.md). Les tests qui protègent les images admises restent
actifs. Priorité : le reste de l'Experience 2027, d'après [CONVERGENCE-EXPERIENCE-20261018](docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md).

## Lots non audités ou non intégrés

| Lot | Dernière livrée | Audit | Intégration |
| --- | --- | --- | --- |
| L-CL-02 Famille 12 | `c469764` | `c4415e1` EN ATTENTE DE PREUVES (rejeu non fait) | assemblé par Cursor (L-CU-03), Robolectric non exécuté |
| L-CL-04 Kit v1.2–v1.3, R17, D1 | `d254d00` | aucun | aucune |
| L-CL-05 D6, D3, R22, kit v1.4 | `f7f9720` | aucun | aucune ; fichier R22 non compilé Android |
| L-CL-06 CL-11 « Poids du corps » | `1118c20` | aucun | aucune |
| L-CL-07 CL-12 `ListRow` | `2dbbe2a` | PRÊT À INTÉGRER (cycle 6) | reporté par Cursor en `49fba88` |
| L-CL-08 Revue R10–R12, kit v1.5 | `cf031a0` | revue, hors qualification | aucune |
| L-CL-09 Preuves Android L-CL-05, deux correctifs de compilation | `102f828` | aucun | aucune ; Gradle + Robolectric exécutés par Claude |
| L-CL-10 Revue passage 3 (R10–R12 validés esthétiquement), CL-13, kit v1.6 | `89524b4` + doc | aucun | aucune |
| L-CL-11 R21 première utilisation (indication, Santé vide), kit v1.7 | `ae7b4e7` | aucun | aucune ; raccords [HANDOFF-CLAUDE-R21](docs/cursor/HANDOFF-CLAUDE-R21.md) |
| L-CL-12 Santé longitudinale (historique : trop dense, incomplet, écart ; CL-15), kit v1.8 | `d13e573` | aucun | aucune ; contrat [HANDOFF-CLAUDE-SANTE-LONGITUDINALE](docs/cursor/HANDOFF-CLAUDE-SANTE-LONGITUDINALE.md) |
| L-CL-13 Fidélité du journal (7 états, compteurs, CL-16), kit v1.9 | `b688db1` | aucun | aucune ; contrat [HANDOFF-CLAUDE-JOURNAL-FIDELITE](docs/cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md) |
| L-CL-14 Coque Outdoor (carte dominante, panneau à crans, couches, modes), kit v2.0 | `40d4f8a` | aucun | aucune ; contrat [HANDOFF-CLAUDE-OUTDOOR-SHELL](docs/cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md) |
| L-CL-15 Synchronisation Santé d'un coup d'œil (« à jour » périmé, CL-17), kit v2.1 | `edaed81` | aucun | aucune ; contrat [HANDOFF-CLAUDE-SANTE-SYNC](docs/cursor/HANDOFF-CLAUDE-SANTE-SYNC.md) |
| L-CL-16 « Changer ma séance » sans assistant, kit v2.2 | `353ceab` | aucun | aucune ; contrat [HANDOFF-CLAUDE-CHANGER-SEANCE](docs/cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md) ; capacité moteur demandée à Mistral Sport |
| L-CL-17 Illustrations : planches redessinées avec le personnage 2027 (35 exercices, CL-18), kit v2.3 | `cdcdf59` | aucun | aucune ; méthode [HANDOFF-CLAUDE-ILLUSTRATIONS](docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md) |
| L-CL-18 Bêta réelle : diagnostic des captures Galaxy, correctifs P0 (CL-19), kit v2.4 | `43c204c` | aucun | aucune ; [HANDOFF-CLAUDE-BETA-REELLE](docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md) (N1 à N7) |
| L-CL-19 Complément Santé (photos) : aperçu en attente dit, sources nommées, Forme et capacités (CL-20) | `91192f5` | aucun | aucune ; [HANDOFF-CLAUDE-BETA-REELLE §2 bis](docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md) |
| L-CL-20 Accueil Santé réel : tête qui nomme l'attente, valeur la plus récente, silences en jours, manques dépliables (CL-21) | `3bacf32` | aucun | aucune ; [HANDOFF-CLAUDE-BETA-REELLE §2 ter](docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md) |
| L-CL-21 Accueil Santé terminé : cause de lecture typée, source dite une fois, courbe arrêtée et dite, « Tout voir », mention unique (CL-22) | `acc0df0` | aucun | aucune ; [HANDOFF-CLAUDE-BETA-REELLE §2 quater](docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md) |
| L-CL-22 Retour Galaxy 0.47 : illustrations admises par revue (36 postures rédigées, 2 guides, 41 planches, 122 retraits honnêtes), Outdoor « la carte d'abord » (CL-23), kit v2.5 | `f4f9141` | aucun | aucune ; [illustrations](docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md), [Outdoor](docs/cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md), [checkpoint](docs/evidence/claude-l-cl-22/README.md) ; contrôle visuel Galaxy exigé avant d'annoncer l'intégration |
| L-CL-23 Guides corrigés et admis par revue : tractions, squat arrière, soulevé de terre (5 `GUIDE`, 120 retraits), 3D réservée aux guides admis, phases dans l'ordre du geste (CL-24), kit v2.6 | `1f8eab6` | aucun | aucune ; destinataire **Work** ; [illustrations §5](docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md), [checkpoint](docs/evidence/claude-l-cl-23/README.md) ; test Work `f1d8e327` à adapter, contrôle visuel Galaxy exigé avant d'annoncer l'intégration |
| L-CL-24 Atelier d'illustration : 44 démonstrations rédigées admises par relecture contradictoire (80 `AUTHORED`, 76 sans démonstration), kits matériel et machines, loupes de prise et d'appui, fantôme par étape, verrou de rendu | `0cbe3338` | aucun | aucune ; destinataire **Work** ; [illustrations §6](docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md), [checkpoint](docs/evidence/claude-l-cl-24/README.md), CW-PEDAGOGY-006 ; ≈ 65 exercices en relecture ou en production (lots 2 à 4), contrôle visuel Galaxy exigé avant d'annoncer l'intégration ; **état final avant la pause** : 144 `AUTHORED`, 36 sans démonstration (`ee1e2e3b`, CW-PEDAGOGY-009) |
| L-CL-26 Convergence Experience : « Changer ma séance » complet, lecture unique aperçu/séance/bilan, actions du jour, Assistant, page sortie Outdoor et entrée, batteries Sport 54, Santé (rattrapage), journal « Sortie et sources », planning × objectifs, fiches (textes seulement) | `4a091c2d` | aucun | réception continue par Codex (#112) ; contrats [CONVERGENCE](docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md), [CHANGER-SEANCE-PORTAGE](docs/contracts/CHANGER-SEANCE-PORTAGE-20261019.md), [BATTERIES](docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md), [PLANNING A.7](docs/contracts/PLANNING-GUIDANCE-EXPERIENCE-20261018.md) ; JVM 392/392, Robolectric ciblés verts ; `CalibrationJourneyTest` 3 échecs antérieurs au lot ; Galaxy non exécuté |
| L-CL-27 « Temps disponible pour mes séances » : budget par jour (Non renseigné ou 10–180 min) dans le planning existant, brouillon/confirmation/annulation sans écriture, reçu avec annulation, séance qui tient dans le budget, occurrences contradictoires (PR #116) ; PedagogyTest lié au pack chargé | `4c20c4b8`, voir commit suivant | aucun | Codex écrit `Settings.weeklyMinutes` (modèle Planning1) sur `WeeklyBudgetIntent.Save` ; JVM 400/400, `WeeklyBudget2027JourneyTest` 6/6, `Planning2027JourneyTest` 9/9 ; Family12Test #112 (crawl sans muscles) bloqué par le gel des illustrations (`ExerciseAnatomyCatalogV2` alimente `MuscleZones3D`) ; Galaxy non exécuté |
| L-CL-29 Finition : « Changer ma séance » (parcours déjà reçu par Codex ; trois constats ciblés sur l'hôte réel : durée refusée reproposée, matériel de l'Assistant perdu, départ refusé qui masque la proposition), planning multi-objectifs (#127 : pour cet objectif / utile aussi / refus typés), sortie en cours alignée sur la notification #126, continuité des batteries vérifiée | voir commit | aucun | correctif ciblé vérifié sur `6a7994da` et `da826ee6` (`docs/convergence/l-cl-29/`), contrat [L-CL-29-RECEPTION](docs/contracts/L-CL-29-RECEPTION.md) ; JVM 412/412 (branche) ; Robolectric `*SessionSwitch*` 9/9 sur `6a7994da` + correctif, 3/3 rouges sans lui ; Galaxy non exécuté |

Un descendant n'hérite d'aucun verdict.

## Dépendances

- **Mistral Audit** : cycle 5 : L-CL-04 à L-CL-08 EN ATTENTE DE PREUVES (`ListRow` conforme, aucun conflit avec
  Mistral Sport) ; preuves Android livrées en L-CL-09 ; verdict à rendre sur L-CL-09 et décision sur les 4 comparaisons
  de journal qui voient les `editorial_shown` ([preuves](docs/evidence/claude-l-cl-09/README.md)).
- **Grok** : RV-13, RV-15, RV-16 levés au passage 3 (L-GK-10 `5720ba9b`, assemblé en `49fba88`) ; adaptateur `LiveGuidance.Update` →
  `GuidanceLine` (D3).
- **Mistral Lab** : constats M1 à M6 (compteur de séances qui inclut les partielles, écran Journal R23 qui ne compile
  pas contre le kit et cache « corrigée ») — [HANDOFF-CLAUDE-JOURNAL-FIDELITE §4](docs/cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md) ;
  adaptateurs `HyroxPrograms` / `MultisportSession` → `ChainedPlan` (D1) ; écrans R2, R3 (D7), R5, R14,
  R19 employant le kit.
- **Cursor** : report des lots qualifiés (dont CL-13 `89524b4` après qualification) ; mémoire des indications fermées
  (R21, contrat `FirstUseMemory`) ; `HistoryRead.TooDense` dans `readHealthHistory2027` (Santé longitudinale) ; prédicats `ActivityFacts` des
  consommateurs hôte à l'intégration de `525746d` (fidélité du journal) ; service de guidage,
  notification écran verrouillé, alertes (D3) ; « Annuler » par correction au journal (D6) ; captures appareil (grille §4) ;
  Robolectric et Galaxy.

## Redressement visuel après la bêta 0.46 (14 octobre 2026)

Direction propriétaire : garder Aujourd'hui ; Outdoor à carte dominante (fait : L-CL-14) ; état de synchronisation
Santé (fait : L-CL-15 ; la cause des lectures qui n'aboutissent pas reste à Cursor) ; « Changer ma séance »
(fait côté écran : L-CL-16 ; moteur Mistral, raccord Cursor) ; illustrations (premier lot : L-CL-17, 35 exercices) ;
restent : cartes de mesures Santé, finition (profondeur, moins de texte permanent, transitions). Les images Samsung Health et AllTrails reçues sont des **références**, pas des captures de la
bêta. Captures réelles reçues et analysées : [DIAGNOSTIC-BETA-046-REEL](docs/design/DIAGNOSTIC-BETA-046-REEL.md) (L-CL-18).

## Tâches de reprise

1. Suivre les verdicts de Mistral Audit et corriger ce qui est demandé, avec nouveau SHA et nouvelle fiche.
2. R10–R12 validés esthétiquement au passage 3 (desktop, pas Galaxy) ; revoir Journal et Sources de Mistral Lab avec le
   nouveau `ListRow` quand ils sont assemblés.
3. Revue esthétique des écrans Mistral Lab et Grok à mesure que l'audit les qualifie.
4. Audit esthétique final des 16 familles après assemblage par Cursor.

## Validations Android / Galaxy manquantes

Aucun lot Claude n'est validé Android ni Galaxy. Compilation Gradle et Robolectric Experience exécutés par Claude
(L-CL-09) ; ouvert : 55 parcours anciens `MainActivity` à converger (Cursor) ; ART, émulateur ; typographie, TalkBack réel, GPU sur Galaxy ; captures appareil de la
grille §4. Les retours physiques P46-01 à P46-10 restent ouverts ([KNOWN_ISSUES](KNOWN_ISSUES.md)). Un rendu desktop ne
vaut pas validation Android.

## Dernière APK réelle

0.46.0/code56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests),
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
[Preuves](docs/GATE-V2-RUN53.md). Version/signature inchangées.

## Preuves historiques Work

Benchmarks, journal de passation et mesures plateforme restent dans leurs documents d'origine —
[autonome](docs/PLATFORM-2027-AUTONOMOUS.md), [persistance](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md),
[pause](docs/PLATFORM-2027-CLAUDE-PAUSE.md), [lot2](docs/PLATFORM-2027-LOT2-VALIDATION.md),
[lot3](docs/PLATFORM-2027-LOT3-VALIDATION.md), [validation](docs/PLATFORM-2027-VALIDATION.md) — et dans la version
précédente de ce fichier (`git show 9d3c894:HANDOFF.md`).
