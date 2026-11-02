# #322 — deux corrections techniques, sans B5

Trois nouvelles méthodes ciblées vertes : moteur1, UI SDK34 1, vrai MainActivity SDK36 1. Zéro failure/error/skip dans les trois XML finaux. Les neuf méthodes qualifiées antérieures restent réutilisées, sans nouvelle exécution : douze distinctes au total, pas une suite générale.

Le premier défaut est reproduit par le vrai composant Atelier : trois questions inconnues précèdent le choix connu ; modifier puis « Je ne sais pas » faisait disparaître le quatrième panneau. Le mapper conserve maintenant un inventaire d’édition avant troncature ; seul le choix activement édité est priorisé dans les trois panneaux visibles. Aucune sélection automatique, pas de quatrième panneau.

Le second défaut est reproduit sur un résultat manuel qualifié : squat_bodyweight_max choisi, avec alternatives Legacy présentes, restait à clarifier. Le calcul utilise maintenant le protocole effectivement sélectionné pour la branche de mesure seule. Il ne crée aucune méthode de prescription.

Le Main réel choisit ce squat explicitement, montre sa preuve, retrouve son résumé éditable, prépare puis confirme P4, et relit le même choix dans un second lecteur Room. Aucun test, activité, séance ou observation modifié ; aucune séance candidate inventée.

Traçabilité des rouges : UI run2 reproduit le panneau absent. Les premières fixtures squat utilisaient à tort attempt=id avec les conditions d’un test manuel (warmupDose0) : ces échecs run1/3/4 ne qualifient PAS le défaut squat. La fixture a été alignée sur ManualBenchmarkController (attempt=null). Run5 vérifie explicitement D35ManualProtocols.qualified avant de reproduire needsClarification=true avec l’ancien calcul, tandis que l’UI corrigée est verte. Run6 donne moteur et Main verts après restauration du hunk de correction. Aucune garde de mesure ni production Benchmark modifiée.

Production modifiée : AmbitionProtocols.kt, AmbitionProtocolScene.kt, AmbitionAtelier2027.kt uniquement. Aucun C2, P4, DTO, source B5 ni journal. SDK34/36 exécutés dans des JVM séparés, SDK officiel strict, verrou flock commun. Limites : Robolectric et second lecteur Room du même processus ; aucune qualification native/process death/APK.
