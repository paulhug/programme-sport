# D41 — préparation du prolongement ultra, non reçue

Base : `ab7a23337f735506c44f54d7b3269be2c2fb9320`. Décision lue : Claude `4b6565944b9ee3e404952b84cc15d9508ea2519c`, `DECISION-CLAUDE-C5-V5-ULTRA.md`. Aucun changement de données, de pack, d’interface ou d’écriture canonique.

`RunningPrograms.buildUltra` prolonge uniquement le plan facile existant : prérequis réel de 90 min dans six semaines, +900 s cumulées de sorties longues par semaine, plafond 4 h, semaine allégée −30 %, douleur active bloquante, deux déclarations de fatigue forte, sorties enchaînées après un vrai J1 de 3 h et espacées de 21 jours. Les sorties prévues consomment les marges ; elles ne démontrent jamais le prérequis. Le sceau ne dépasse jamais Adapté, ou Accompagné au-delà de 100 km/24 h. Aucun test d’ultra ni cible chronométrique n’est créé.

## Réserve normative, sans règle inventée

Le code actuel de `RunningPrograms` ne porte aucune règle de croissance du **volume total hebdomadaire**. Le facteur ×1,25 d’un autre moteur est une borne par sortie. La question a été transmise à Claude dans la PR #285, commentaire `6586557550`.

Le calcul isolé exige donc un `WeeklyVolumeLimit` explicite, daté, sourcé et accompagné de son autorité. Les valeurs des tests sont identifiées **SYNTHETIC** ; elles ne constituent pas une règle de production. L’adaptateur canonique ne fabrique pas cette autorité et refuse toute progression ultra sans elle. Si le prérequis de 90 min manque, il conserve exactement la base aérobie existante. Aucun protocole de configuration ultra n’est ajouté au sélecteur Android : la fonctionnalité complète n’est pas déclarée livrée.

## Vérifications réellement exécutées

- `:engine-core:test --tests com.programmesport.UltraRunningProgramsTest --tests com.programmesport.RunningProgramsTest --tests com.programmesport.chemin.c4.PathMethodsTest` : **22 tests réussis**, 58 s ; résultats réutilisés, production inchangée depuis cette exécution.
- `:engine-core:test --tests com.programmesport.chemin.c5.D41UltraMethodsTest` : **3 tests réussis**, 37 s ; déclaration courante/tombstone/révision, activités adossées à leurs têtes canoniques, refus de la politique absente et repli exact vers la base.
- Vérification Gradle stricte conservée, un worker. Compilation Kotlin des classes concernées réussie. Aucune suite générale ni qualification Android native.

Le premier passage des trois tests canoniques échouait avant D41 : la fixture déclarait 360 min par jour, hors contrat canonique `WeeklyBudgets` (10–180). Seule la fixture a été corrigée à 180 min et son passage dans `Journal.validate` est désormais vérifié. Aucun garde produit n’a été assoupli. Les XML verts sont joints ; le rouge original est conservé dans `/tmp/d41-ultra-canonical-red` dans la session cloud.

Verdict : **proposition partielle, sans réception automatique**, dans l’attente de la politique hebdomadaire autorisée et du raccord déclaratif Android. Aucun résultat Galaxy/S21+/S25+ revendiqué.
