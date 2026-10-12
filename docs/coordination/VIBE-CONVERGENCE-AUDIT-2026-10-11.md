# Vibe — Audit global, coordination technique et préparation de l'intégration Android

**Auteur : Vibe (agent technique). Date : 11 octobre 2026 (session unique).**
**Branche de publication : `vibe/android-convergence-pilot-2027` (base : `b468ff3`, main du 11/10).**
Ce rapport ne décrit que des faits vérifiés dans cette session : fichiers, commits, HEAD distants, tests réellement exécutés. Aucune déclaration d'agent n'a été acceptée sans preuve. Aucune PR fusionnée, aucune Release, aucun secret touché.

## 1. État réel des trois dépôts (vérifié)

### paulhug/programme-sport (application canonique)
- `main` : `b468ff3` (docs gouvernance). **Attention : main est en retard de 457+ commits sur la branche de travail réelle.**
- **Branche intégrateur réelle : `chatgpt/samsung-health-android-043`**, HEAD `0a6c9a8` ("Work S"), version app **0.46.0/code56**, contient les modules v2 intégrés (anatomy-v2, exercise-media-v2, map-v2, navigation-v2, route-export-v2, media-factory-v2, exercise-visual-2027, route-safety-v2, editorial-2027, experience-2027). Dernière beta publiée : **v0.43.0-beta (code 53)**, Release du 02/10/2026. Work signale une APK utilisateur 0.46.0/code56 en run CI 38052466440, source `eaa99df...` — non vérifiable depuis ce sandbox, à confirmer par Work.
- PR du dépôt : #1 (bêta 0.30) fusionnée. Aucune PR ouverte.
- Grok Bot 3 pilote émulateur : `grokbot/android-integration-pilot-2027` HEAD `198a8e7`, workflows GitHub Actions exécutés (réussite run 38180819030 : GPS simulé foreground D2ter).
- Claude : `claude/v2-specialized-systems` (Experience, santé, MapLibre, 27 exécutions locales vertes revendiquées) — partiellement intégré par Work (checkpoint R : source `023b590` codée, en requalification).
- Blocants 0.32 documentés dans KNOWN_ISSUES.md (crash Assistant Gemma sur Galaxy, layout téléchargement modèle, cloud inactivable, pas de bouton sync, UX à reprendre). `release_go=false`.

### paulhug/programme-sport-lab (moteurs)
- `main` : `3cfd577` (transfert de sources vérifié, snapshots exécutables).
- **PR #4 Mistral SPORT familles 1–5** : branche `mistral/sport-2027`, HEAD `881530f`, checkpoint 39, +9 767/−17, draft, MERGEABLE, **aucun CI configuré**.
- **PR #3 Grok Outdoor famille 6** : branche `grok/outdoor-2027`, HEAD `60dc729`, +24 412/−25, draft, MERGEABLE, aucun CI.

### paulhug/programme-sport-editorial-collecte (réserve culturelle)
- `main` : `c03a2f4` (lot 739). 738 lots locaux, ~2 642 candidats cumulés, 17 tests Python verts (exécutés ce jour par Vibe). Candidats NON intégrés, non normatifs, sélection libre par Claude. Aucune PR.

## 2. Qualification exécutée par Vibe (preuves de cette session)

Environnement reconstruit from scratch (JDK 17 + JDK 21 portable via apt download, cacerts régénéré depuis les CA système, SDK Android cmdline-tools + platform-37 + build-tools 37.0.0, Gradle wrapper 9.6.0). Commandes exactes dans `docs/coordination/VIBE-ENV-REPRO.md`.

| Banc | Branche/HEAD | Résultat réel |
|---|---|---|
| programme-sport :engine-core:test | main b468ff3 | **373 tests, 0 échec** |
| programme-sport :content:test / :domain-model | main | verts (content 3 ; domain-model sans tests) |
| programme-sort :connectors:testDebugUnitTest | main | **72 tests, 0 échec** |
| programme-sport :app-ui:testDebugUnitTest | main | **359 tests, 2 échecs** (voir §3) |
| programme-sport :app-ui:assembleDebug | main | **APK debug 100 705 488 octets** |
| programme-sport :app-ui:assembleDebugAndroidTest | main | APK de tests instrumentés assemblé |
| lab PR#4 (Mistral) test complet + probe | mistral/sport-2027 881530f | **1 396 tests, 0 échec** (engine-core 1245, domain-model 96, map-v2 15, route-safety 8, route-export 12, content 3, probe Robolectric 17) |
| lab PR#3 (Grok) test complet + probe | grok/outdoor-2027 60dc729 | **1 438 tests, 1 échec environnement-dépendant** (osm-topology-lab 244 dont 1 rouge MapStyleTest « track absent des tuiles » — le test lit `~/data/osm/andorra-z14.pmtiles` s'il existe, sinon Monaco ; sur ce sandbox sans fichier Andorre, Monaco est utilisé et ne contient pas de `track`. Pas un défaut de code ; à verrouiller côté Grok avec une fixture déterministe ou un skip explicite) ; outdoor-android-probe **24 Robolectric verts** |
| editorial tools | main | 17 tests Python OK |

**Découverte d'intégration majeure** : les bancs map-v2/route-export-v2 du lab cherchent la fixture `connectors/src/test/resources/run52-public-trek` en remontant l'arborescence — elle est livrée **dans la branche Grok Outdoor**, pas dans main du lab ni dans Mistral. Le banc Mistral ne passe au vert complet qu'avec la fixture Grok présente. Ce couplage croisé doit être documenté/normalisé avant toute fusion (sinon `main` du lab casse à l'intégration de la PR #4).

## 3. Diagnostic environnement Android de Vibe

- **Java** : OpenJDK 17.0.19 + 21.0.12.1 (portables, installés en user-land). Toolchain Gradle 17 OK ; **Robolectric SDK 36 exige Java 21** — le projet le prévoit via `SPORT_TEST_JAVA_HOME` (détecté et utilisé avec succès).
- **Gradle** : 9.6.0 via wrapper, fonctionne.
- **Android SDK** : cmdline-tools 16111833, platforms;android-37, build-tools;37.0.0, platform-tools (adb présent, aucun appareil).
- **KVM/émulation : IMPOSSIBLE** — `/dev/kvm` absent, CPU sans flags vmx/svm, RAM 5,9 Gio. Aucun émulateur ne peut démarrer. Les tests instrumentés ne peuvent pas être **exécutés** ici (compilés oui).
- **GitHub Actions** : visibles (Work : runs natifs en cours sur `chatgpt/samsung-health-android-043` ; Grok Bot 3 : runs émulateur réussis). Le lab n'a **aucun CI** sur PR #3/#4.
- **APK** : assemblage Debug prouvé. **Signature impossible** : variables `SPORT_PREVIEW_*` absentes (secrets, hors périmètre Vibe).
- **Tests exécutés ce jour par Vibe : JVM + Robolectric uniquement. Aucun test instrumenté sur émulateur, aucun test sur Galaxy.**

### Banc complet de la branche Work (exécuté par Vibe, JAVA 17 + SPORT_TEST_JAVA_HOME=21)

`chatgpt/samsung-health-android-043` 0a6c9a8 : **13 471 tests complétés, 11 échecs, 5 ignorés** en 15 min. Détail modules : engine-core 1 033/0, domain-model 96/0, connectors 139/0, data-local 35/0, experience-2027 160/0, editorial-2027 15/0, anatomy-v2 37/0, exercise-visual-2027 50/0, exercise-media-v2 10/0, media-factory-v2 9/0, navigation-v2 24/0, map-v2 15/0, route-safety-v2 9/0, route-export-v2 12/0, content 3/0 ; **app-ui 471 tests dont 11 échecs**.

Les 11 échecs app-ui se répartissent en deux familles :
- **Robolectric lente/CPU partagé (9)** : timeouts `waitUntil`/`performScrollTo` Compose (PlanningJourney ×2, UiJourney pace[34], PerformanceReviewJourney[34], DiagnosticsJourney ×3, ExperienceConvergence today-quote-favorite) — le pattern `[34]` désigne le SDK paramétré Robolectric ; les mêmes tests passent sur d'autres SDK ([35] échoue aussi sur Diagnostics sous charge). Profil « flaky environnement », à confirmer par rejeu ciblé Work avant tout diagnostic code.
- **Défauts plausibles réels (2 + 1)** : `HealthPlatformStoreTest.bulkRecordLimitFallsBackToDaysWithoutDroppingValidDenseArchive` et `factsOutsideTheReadWindowAreUnreadAndMidReadCancellationReturnsNothing` (assertion de contenu, pas de timeout — à investiguer en priorité, zone Santé dense en cours d'intégration Claude) ; `RouteServiceTest.fiveDistinctNetworkGeometriesRemainFiveSelectableLoops` (NullPointerException — réseau simulé).

Ce banc a été exécuté avec le SDK installé en user-land et sans le cache CI habituel de Work : les 9 timeouts sont probablement environnementaux, mais **aucune excuse d'environnement ne doit masquer les 3 échecs d'assertion** — ils sont transmis à Work en priorité (zone Health en cours de convergence R).

## 4. Matrice des 16 familles (état vérifié cette session)

| # | Famille | Responsable | Preuve la plus récente vérifiée | État |
|---|---|---|---|---|
| 1 | Coach intelligent | Mistral (lab PR#4) | engine-core 1245 verts exécutés par Vibe | Livré lab, en attente qualification Work |
| 2 | Course et tests de sélection | Mistral | idem (RunSessions, zones, scénarios) | Livré lab |
| 3 | Musculation/calisthenics | Mistral | idem (GripPrograms, WeightedPullups cp38) | Livré lab ; sandbag pack = décision |
| 4 | HYROX | Mistral | HyroxPrograms cp2/4 ; niveaux nommés = habillage Claude (P3 ouvert) | Livré lab, habillage à faire |
| 5 | Multisport | Mistral | BrickPrograms, TRIATHLON/swimrun, calibrage longue distance cp34-35 | Livré lab |
| 6 | Outdoor/GPS/cartographie | Grok Bot Outdoor (lab PR#3) | 1 438 tests (1 rouge environnement), OutdoorPipeline, GPX, GNX2 offline | Livré lab, 1 test à verrouiller |
| 7 | Santé et récupération | Work (+ Claude) | Work R : graphes Santé Claude intégrés en requalification | En cours sur branche Work |
| 8 | Samsung Health et capteurs | Work | SDK non obtenu ; Health Connect = chemin réel ; runs CI natifs en cours | Ouvert, bloqué accès SDK |
| 9 | Séances en direct | Work | app-ui parcours séance existant (tests Journey verts sur main) | Fonctionnel sur main, à requalifier 0.46 |
| 10 | Calendrier et planification | Work | compositeur multi-objectifs 0.32+ | Fonctionnel |
| 11 | Experience et accessibilité | Claude→Work | claude/v2-specialized-systems `023b590` intégré Work R | En requalification Work |
| 12 | Pédagogie et anatomie | Claude/Work | anatomy-v2, exercise-media-v2 présents sur branche Work | Présents, preuves à exécuter |
| 13 | Statistiques et journal | Work | FTS4, journal chiffré | Fonctionnel |
| 14 | Bibliothèque culturelle | Grok classique + Grok Bot 2 | 738 lots, 2 642 candidats, 17 tests Python verts | Collecte active, sélection Claude en attente |
| 15 | Sécurité et données | Work | invariants locaux, gardes LLM, release_go=false | Acquis partiels, audit ouvert |
| 16 | Android/intégration/distribution | Work + Grok Bot 3 | APK 0.43 publiée ; pilote émulateur Grok Bot 3 réussi ; Work S en CI | Actif — priorité absolue |

## 5. Blocages d'intégration identifiés

1. **`main` du dépôt application est périmé** (457 commits derrière la branche Work réelle). Toute intégration pilote doit partir de `chatgpt/samsung-health-android-043` (ou d'un point figé par Work), pas de `main`.
2. **Aucun CI sur le lab** : PR #3/#4 n'ont aucun contrôle automatique. La qualification dépend entièrement de l'exécution manuelle (Vibe l'a faite une fois — non persistant).
3. **Couplage de fixture run52-public-trek** : banc Mistral ↔ ressources Grok (voir §2). À normaliser avant fusion.
4. **1 test Grok rouge** sur environnement sans tuile Andorre (MapStyleTest). Défaut de déterminisme de test, pas du moteur.
5. **Qualification Work non faite** sur PR#3/#4 : Work (checkpoint O→S) a repris les contre-exemples, 1 rouge historique expliqué (périmètre banc), correctifs douleur Mistral non retestés dans O. Les 1 396 verts de Vibe sur la branche Mistral prouvent la non-régression du candidat mais ne valident pas l'adoption.
6. **Émulation impossible** dans ce sandbox (pas de KVM) : les tests instrumentés restent compilés-non-exécutés ici. Grok Bot 3 a déjà un chemin émulateur GitHub Actions fonctionnel — à réutiliser plutôt que dupliqué.
7. **Crash Assistant Gemma sur Galaxy** (KNOWN_ISSUES 0.32+) : priorité produit, côté Work.

## 6. Parcours pilote prioritaire (raccordement recommandé)

Le parcours **Objectif → prescription coach → affichage séance → réalisation → sauvegarde → historique → progression** existe déjà de bout en bout sur la branche Work (tests Journey app-ui, engine-core, data-local). La convergence pilote ne doit donc **pas reconstruire** ce parcours mais :
1. figer une base intégration (proposition : HEAD Work `0a6c9a8` une fois ses runs CI natifs verts — en cours au moment de l'audit) ;
2. adopter les modules lab un par un derrière leurs contrats (voir `docs/contracts/` du lab : TRAINING-2027, OUTDOOR-2027, MAP-V2, ROUTE-SAFETY-V2, ROUTE-EXPORT-V2, PROGRAMS-2027, PROGRESS-2027) avec le banc de contre-exemples Work comme oracle ;
3. ordre conseillé : engine-core lab (PR#4, 1245 verts, miroir JUnit du banc Work 26/26) → map-v2/route-* (PR#3) → habillages Claude.

## 7. Proposition de répartition optimale

- **Work** : intégration/qualification exclusive, runs natifs CI, correction crash Gemma Galaxy, décision de fusion PR#3/#4, signature APK Preview.
- **Mistral** : corriger le couplage fixture run52 (auto-contenir les bancs), finir P3 restants après décisions externes (barêmes institutionnels, sandbag).
- **Grok Bot Outdoor** : verrouiller MapStyleTest (fixture déterministe/skip), contrats d'intégration RouteController/MapLibre vers Work.
- **Grok Bot 3** : conserver le pilote émulateur Actions comme seul chemin d'instrumentation (éviter la duplication locale).
- **Claude** : Experience/UX (refonte navigation exigée par KNOWN_ISSUES), sélection bibliothèque culturelle.
- **Vibe (ce rapport)** : audit + qualification exécutée + procédure d'environnement reproductible + branche pilote documentée. Vibe ne prend pas la propriété des moteurs.

## 8. Estimation des étapes restantes avant APK Preview installable

1. Work termine Q/R/S (CI natif en cours) — jours.
2. Décision Work d'adopter PR#4 (banc déjà vert 1 245/1 245 + miroir 26/26) ; couplage fixture corrigé par Mistral — court.
3. Adoption PR#3 après verrouillage du test rouge — court.
4. Correction crash Gemma + UX minimale sur branche Work — moyen (blocant bêta stable).
5. Gate CI complet (JVM+Robolectric+instrumentés sur émulateur Actions) puis build Preview signé avec la chaîne historique (secrets côté Work uniquement) — court une fois 1–4 faits.
Vibe ne donne pas de date : les étapes 1 et 4 dépendent de Work et d'essais physiques Galaxy.
