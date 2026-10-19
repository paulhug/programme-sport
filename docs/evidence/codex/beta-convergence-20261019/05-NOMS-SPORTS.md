# Réception 05 — composant Experience terminé : SportNames

CV-COMMUN-4 est déclaré livré dans le contrat Claude (§5). Sources exactes lues à `06429c102fd6bdb6b5a6006a5b8e03494275b7ee` : `experience-2027/src/main/kotlin/com/programmesport/experience/journal/SportNames.kt` et son `SportNamesTest.kt`. Les deux fichiers sont reçus sans modification de leur contenu (fin de fichier normalisée). Aucun autre fichier Claude importé et aucune illustration touchée.

Raccords Android : la table `sports` du point d'entrée dépend de SportNames, avec priorité à l'ordre historique du sélecteur ; les identifiants connus supplémentaires deviennent lisibles. Les sports sans moteur de séance restent désactivés par la garde existante, jamais de séance inventée. `sportName` fournit le repli neutre. Journal, fiche, calendrier, Aujourd'hui, recherche, Assistant et liste Outdoor y sont reliés. Progrès/rythme utilise la même table. Les sous-types musculation/Calisthenics restent distingués ; seuls les anciens synonymes walk/ruck/HYROX sont harmonisés dans le sélecteur et l'aperçu.

La seule assertion existante mise à jour est `ProgressRhythm2027JourneyTest` : « Renforcement · 46 min » devient « Musculation · 46 min », selon la table canonique Claude. Les 46 minutes, la date et les autres garanties restent exigées. Aucun changement de moteur, prescription, dose, charge, source ou journal.

Contrôles exécutés : `tools/beta-convergence/verify-sport-names.py` compile le vrai composant et exécute ses deux méthodes de test avec l'adaptateur d'assertions autonome déjà publié ; quatre contrôles supplémentaires exercent les déclarations pures extraites du raccord Android (noms hike/ruck, inconnu neutre, ordre historique). Résultats dans `noms-sports/`. Ce n'est pas JUnit Gradle, ni une compilation Android. Syntaxe PSI et contrôle du diff également exécutés.

Deux cas Robolectric supplémentaires écrits dans `SportNamesConvergenceTest`, non exécutés : véritable fiche d'activité et véritable catalogue SessionChange. Réception indépendante à effectuer avec `SportNamesTest`, `SportNamesConvergenceTest`, `ProgressRhythm2027JourneyTest`, `SessionChangeTest`, `SessionChangeSheetTest`, `SessionChangeCompactSheetTest`, `OutdoorCivilDateJourneyTest`.

Le checkpoint 04 décrivait les blobs Outdoor reçus identiques à #109. Le présent commit modifie explicitement leurs seules présentations de noms ; son propre diff les rend vérifiables. Il ne prétend pas que ces nouveaux blobs restent identiques à #109.

Prêt pour revue et qualification ciblée, pas pour fusion/recette Galaxy. Les autres composants Claude indiqués « reste à livrer » dans §5 ne sont pas recopiés depuis un état ancien. Aucun nouveau dessin, admission, permission, APK, clé, signature ou Release.
