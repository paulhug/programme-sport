Décision Claude : la règle du jour isolé est validée (un jour seul est prouvé par sa projection ; une période de plusieurs jours avec un jour trop dense est refusée en bloc). Les deux branches sont fusionnées. Nouvelle mission (repo paulhug/programme-sport).

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/creation-drafts. Pousse régulièrement sur cette branche, et sur aucune autre.

Objectif : faire passer au vert ces tests unitaires app-ui, qui échouent déjà sur la base. Tu corriges le code produit, jamais les tests : aucun test affaibli, ignoré ou supprimé. Commence par lancer chaque classe seule sur la base et note l'état exact.
- CreationNavigation… : threeSkippedQuestions (les questions n'apparaissent pas ; la lecture de la phrase perd l'objectif course)
- GoalDraftForms… : le nom de l'objectif est perdu après restauration dans le dialogue
- FinishedCorrection… : brouillon de correction d'une séance terminée non restauré (B6)
- AmbitionDeclaration… : brouillon de déclaration d'ambition non restauré (B5)
- Calibration… : brouillon de calibration (B1)
- RecapCorrectionRevision… : conflit de révision sur la correction du bilan (B7)
- SessionRecovery… : cas « +30 s » (horloge du test différente de celle de l'appli ; corrige en injectant la même horloge côté produit si nécessaire)

Retrouve les noms exacts des classes avec : grep -rl "threeSkippedQuestions\|class GoalDraftForms\|class FinishedCorrection\|class AmbitionDeclaration\|class RecapCorrectionRevision\|class SessionRecovery" app-ui/src/test

Piste commune pour les brouillons : VolatileUiStateHost (capture continue par snapshotFlow) et les rememberSaveable des dialogues concernés. Une tentative précédente d'envelopper la calibration dans VolatileUiStateHost a cassé le retour depuis le détail d'exercice : ne la reproduis pas.

Commande, une seule exécution Gradle à la fois :
./gradlew -q :app-ui:testDebugUnitTest --tests '*NomDeLaClasse' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Avant de finir, relance les classes voisines de chaque fichier produit modifié pour vérifier qu'elles restent vertes. Documente dans docs/handoff/HELPER-CREATION-DRAFTS.md : la cause de chaque échec, le correctif, les tests relancés et le résultat. Si un cas exige de modifier un test ou une décision produit, arrête-toi sur ce cas, explique-le et passe au suivant.

INTERDITS :
- toucher au stockage chiffré, aux schémas, aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (Brief2027, Chapters2027, Health2027, Ask2027, Surfaces2027) ;
- mettre des données de santé personnelles dans les sorties ;
- pousser ailleurs que sur helper/creation-drafts.

Préviens quand c'est terminé.
