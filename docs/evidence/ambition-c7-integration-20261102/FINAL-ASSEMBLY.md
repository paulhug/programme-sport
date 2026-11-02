# Assemblage final C5 / sources / C7

La même branche et PR #293 reçoit la candidate `c6657019cce6f6cf1c438c86dddcffccc14d9f14` (C5 #291 puis sources #292) par merge `5b5226b17d8573a39ddfb48fe4a8e0c41a2bd556`. Aucun mouvement de convergence par ce sous-agent, aucune nouvelle PR.

## Résolution des trois conflits

Les conflits AppModel, MainActivity et AmbitionDetail2027 opposaient les ajouts C7 à des blocs vides du parent. Ils ont été résolus hunk par hunk, sans reprendre une ancienne version complète. Les trois blobs finaux sont exactement ceux de 9fd2e223b, qui possédaient déjà les hunks communs C5 et sources :

- MainActivity : `568adcbdea7007608118400a2e58842d9edc75b6` ; hook manuel exact D35, fuseau canonique, retour Preuves SaveableStateProvider et aperçu C7 documentaire sans route de démarrage.
- AppModel : `f41ce013a995cb690fc117219d4e23e9beec9adc` ; une DB partagée, owner sources et owner C7 distincts, reviews/permis volatils.
- AmbitionDetail2027 : `8d4f7ca16e5559ddf99b0f6c8d953b28c649e171` ; callbacks consulter/demander/réviser distincts.

LocalStore fusionne automatiquement : l’ajout reçu est uniquement appendManualTest de l’auteur C5. Le code durable C7 et ses garanties restent inchangés. Les autres composants reçus de #291/#292 restent exacts ; aucune nouvelle modification comportementale de résolution n’a été ajoutée.

## Qualification assemblée

La commande dans assembled-main3-green/command.sh sélectionne uniquement trois méthodes MainActivity, toutes @Config SDK36 ; aucun groupe SDK34 n’est mélangé. Verrou flock, SDK officiel requis, vérification stricte, un worker. **3/3 verts, zéro failure/error/skip**, BUILD SUCCESSFUL 2m47 :

- ManualBenchmarkApplicationJourneyTest : vrai protocole manuel, aperçu sans écriture puis confirmation canonique, retour C3/C4, adoption, page et second lecteur Room.
- ProofSourceApplicationJourneyTest : vraie consultation exacte/historique, amendement puis tombstone, DB unique, retour au même onglet sans écriture de consultation.
- AmbitionRevisionApplicationJourneyTest : première adoption legacy, aperçu documentaire sans Commencer/écriture, KEEP, nouveau fait, ADOPT, second lecteur et Undo.

Les XML et la console sont conservés. Les 15 tests ciblés avant assemblage restent dans final-green ; la méthode Main C7 y figure aussi, donc on n’additionne pas ces passages comme 18 méthodes distinctes. Core32/backend28 et composants purs inchangés conservent leurs preuves existantes sans nouvelle campagne.

Réserves inchangées : Robolectric API36, réouverture par seconde connexion Room dans le même processus ; ni mort de processus, ni qualification native/physique S25 ou APK propriétaire.
