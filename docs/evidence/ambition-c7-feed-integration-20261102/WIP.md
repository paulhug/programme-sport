# Jour / Fil C7 — checkpoint WIP, non qualifié

Source assemblée en attente de son unique batch final ; aucune PR Ready, fusion ou APK ne sont revendiquées.

**Source utilisateur figée : `1c88ede1e7311ddbe15109aacf482dcf0066e6a3`**, branche `codex/ambition-c7-feed-integration-20261102`.

- Base de convergence vérifiée : `81c517784b1d69eee677d49dfa925ea463b1e561`, comprenant #297 (`088f9896af1d842d04e34a42c41f27a99c72901b`). Réception dans cette branche : `dcbae5b3d`.
- Projection, binding et composants initiaux : `ba10b8b17a71774faebfa84538ead70650aafe93`. Les dix preuves précédentes sont conservées dans `components-reused/` ; elles ne qualifient pas le nouveau raccord Main.
- Hunk propriétaire Main/AppModel : `769aad16691c8c0f459914160ffa026493904ca8`, reçu exactement en `6aa9d9fa0`. Aucun hunk D35 futur, D36, CW040 ou C2 reçu.
- Nouvelle source : raccord inline Today/Fil, repères documentaires sans volume sportif, origine de navigation depuis les vraies décisions, bornes de provenance Santé, nouveaux tests de période et parcours Main P4/retour/undo. Aucun événement sportif, stockage, consentement ou appel IA ajouté.

## Preuve rouge conservée

`origin-red/TEST-com.programmesport.experience.ambition.AmbitionPathTimelineTest.xml` : une adoption ancienne au format canonique, sur données SYNTHETIC, est inaccessible dans la fenêtre du Fil. Échec réel : « La décision canonique ancienne doit rester sélectionnable dans le Fil. » Le test reste identique après le correctif d’origine documentaire. Les frontières de Santé sont couvertes par le batch final ; aucun autre rouge n’est revendiqué.

## Commande finale déjà en file

```sh
SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh \
  :experience-2027:test --tests com.programmesport.experience.ambition.AmbitionPathTimelineTest \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.AmbitionPathTimeline2027Test \
  --tests com.programmesport.adaptive.AmbitionPathFeedApplicationJourneyTest \
  -PrequireSamsungSdk=true
```

Le wrapper utilise Java 17, Java 21 pour les tests, Gradle 9.6, la vérification stricte des dépendances, le SDK officiel et un seul worker. Trois cas purs, un Fil 360 dp / 200 %, un vrai parcours Main sont attendus. Session existante `3197`, log `/tmp/ambition-c7-feed-integration-run1.log` ; ne pas lancer un second batch pendant cette attente. Aucun résultat final disponible au checkpoint. Source de ce batch figée.

Visa d’expérience demandé à Claude : https://github.com/paulhug/programme-sport/pull/285#issuecomment-6574101075 — non acquis à ce checkpoint. HEAD Claude `7f0113c17c4d2285bff2907ca417358de228b069` lu, sans importer son code IA ; root poursuit la lecture des deltas ultérieurs.

Revue readonly C3 des hunks de présentation : aucun blocker logique identifié (décisions hors événements/totaux/récit IA, origine de navigation seulement, provenance Santé bornée, période conservée). Point de langage CW040 ouvert avant APK : raccourcir les répétitions de garanties et les termes « document/candidates/adoption automatique ». Aucun input du batch figé n’a été changé pour ce point ; cette revue n’est ni un visa Claude ni un résultat de tests.

À reprendre : lire le résultat du processus existant, conserver les XML exacts, corriger seulement les échecs constatés puis qualifier les cas touchés sous le même verrou. Publier la PR fonctionnelle vers #285 uniquement quand le parcours hôte est qualifié. Aucune suite générale ni qualification Android physique revendiquée.
