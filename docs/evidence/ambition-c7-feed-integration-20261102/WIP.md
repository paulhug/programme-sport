# Jour / Fil C7 — checkpoint WIP, non qualifié

> Historique avant qualification. Le statut courant et les dix résultats verts sont dans [RECEPTION.md](RECEPTION.md).

Source assemblée en attente de son unique batch final ; aucune PR Ready, fusion ou APK ne sont revendiquées.

**Branche : `codex/ambition-c7-feed-integration-20261102`.** Source avant CW045 : `1c88ede1e7311ddbe15109aacf482dcf0066e6a3`. Source CW045 : `fb61ea3402e96a5db54b6797f6f9cf4854ef5243`. Les textes et la présentation approuvés sont appliqués ; cette source reste non qualifiée.

- Base de convergence vérifiée : `81c517784b1d69eee677d49dfa925ea463b1e561`, comprenant #297 (`088f9896af1d842d04e34a42c41f27a99c72901b`). Réception dans cette branche : `dcbae5b3d`.
- Projection, binding et composants initiaux : `ba10b8b17a71774faebfa84538ead70650aafe93`. Les dix preuves précédentes sont conservées dans `components-reused/` comme historique ; elles ne qualifient pas le nouveau raccord Main. Les trois cas de scènes et les deux cas de présentation dont les textes changent sont inclus dans la nouvelle qualification ciblée.
- Hunk propriétaire Main/AppModel : `769aad16691c8c0f459914160ffa026493904ca8`, reçu exactement en `6aa9d9fa0`. Aucun hunk D35 futur, D36, CW040 ou C2 reçu.
- Nouvelle source : raccord inline Today/Fil, repères documentaires sans volume sportif, origine de navigation depuis les vraies décisions, bornes de provenance Santé, nouveaux tests de période et parcours Main P4/retour/undo. Aucun événement sportif, stockage, consentement ou appel IA ajouté.

## Preuve rouge conservée

`origin-red/TEST-com.programmesport.experience.ambition.AmbitionPathTimelineTest.xml` : une adoption ancienne au format canonique, sur données SYNTHETIC, est inaccessible dans la fenêtre du Fil. Échec réel : « La décision canonique ancienne doit rester sélectionnable dans le Fil. » Le test reste identique après le correctif d’origine documentaire. Les frontières de Santé sont couvertes par le batch final ; aucun autre rouge n’est revendiqué.

## Commande ciblée — configuration bloquée, aucun test exécuté

```sh
SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh \
  :experience-2027:test --tests com.programmesport.experience.ambition.AmbitionPathTimelineTest \
  --tests com.programmesport.experience.ambition.AmbitionPathFeedScenesTest \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.AmbitionPathTimeline2027Test \
  --tests com.programmesport.adaptive.AmbitionPathFeed2027Test \
  --tests com.programmesport.adaptive.AmbitionPathFeedApplicationJourneyTest \
  -PrequireSamsungSdk=true
```

Le wrapper utilise Java 17, Java 21 pour les tests, Gradle 9.6, la vérification stricte des dépendances, le SDK officiel et un seul worker. Dix cas sont attendus : les cinq cas du raccord utilisateur et les cinq cas de scènes/présentation directement touchés par les textes. L’ancien waiter `3197` a été annulé alors que son log était vide et son flock sans enfant JVM ; aucun test ni banc natif n’a été interrompu.

Le nouveau batch (session `18094`) a terminé avec le code 1 en six secondes, avant toute compilation ou exécution de test : `javaLauncher` ne pouvait pas créer le répertoire `.tmp/tmp-jvm...probe` dans le cache Gradle. Log exact conservé dans `cw045-configuration-failure/terminal.txt`. Aucun nouveau XML, aucun rouge produit ni vert nouveau. Le verrou a été libéré. Au diagnostic : `/workspace` 144 Mo libres, inodes disponibles et `.tmp` accessible en écriture lors d’un petit probe réversible. La cause environnement doit être levée avant une nouvelle tentative ; aucune relance automatique n’est active.

Visa d’expérience **accordé avec les treize reformulations CW045**, source Claude `0e42f4da7f5a669484ad4641b308868f2f261a89`, section finale de [la revue C6](https://github.com/paulhug/programme-sport/blob/0e42f4da7f5a669484ad4641b308868f2f261a89/docs/REVUE-C6-CLAUDE-20261102.md), lue intégralement. Les treize points sont appliqués aux seuls textes et à la visibilité : libellés courts, date seule, état de source manquante conservé en interne mais sans ligne affichée. Les états et sources internes restent présents. Aucun appel à CheminVoice ni architecture IA importés. Le lot documentaire CW044/CW045 sera reçu séparément par root.

Revue readonly C3 antérieure : aucun blocker logique identifié (décisions hors événements/totaux/récit IA, origine de navigation seulement, provenance Santé bornée, période conservée). Cette revue et le visa ne sont pas des résultats de tests.

À reprendre : résoudre le blocage de configuration, puis lancer uniquement la commande ciblée sous verrou et conserver ses XML exacts. Corriger seulement les échecs constatés et qualifier les cas touchés. Publier la PR fonctionnelle vers #285 uniquement quand le parcours hôte est qualifié. Aucune suite générale ni qualification Android physique revendiquée.
