# Checkpoint 49 — navigation partagée, révisions et cause inconnue

Mission : fermer les raccords concrets du lecteur Outdoor et corriger le dernier diagnostic JVM. Parent : 786a45a4df84c32898aaa8ee464d7480da97f722. Aucun nouveau moteur, ViewModel, GPS, journal, structure persistée, permission ou ressource graphique.

## Changements de produit

- Tous les lecteurs partagés de `ActivityRecordDetails` dans le Scaffold Main (Progrès, historique, recherche et fiches) reçoivent les intentions du même hôte par `LocalActivityRecordNavigation`. Les actions rejoignent les commandes et la navigation existantes ; aucun second ViewModel n'est créé. La vue se ferme après lecture réussie de la trace ou suppression réellement enregistrée, pas après une erreur d'accès. Les callbacks explicites existants restent prioritaires.
- La correction reçoit la révision canonique courante de l'association, pas la copie ancienne ouverte dans le lecteur. Un tombstone externe retire les actions de correction/retrait et ne recrée aucune activité. Une identité de trace ambiguë ne choisit toujours pas une source au hasard.
- Le retour à la carte de la trace sort de la page d'enregistrement, sans GPS supplémentaire. Les demandes répétées d'une même notification rouvrent sa page ; l'intention ancienne est effacée en quittant Outdoor ou en consultant explicitement une trace. Une nouvelle notification reprend priorité sur une consultation précédente.
- Sur une ancienne durée absente sans lecture/métadonnée, `RouteFigures` conserve une cause inconnue. Il ne propose plus de renseigner une allure sur la seule absence d'une durée, en particulier pour une marche. Les nouvelles durées avec causes `GeoCause` gardent leurs actions réelles.

## Preuve du défaut et vérification

Run 39334818163, job 118341675678, SHA **1afefeeb49b5781d68385e5334b56ebe9c8b50b1** : compilation stricte production/tous tests hôtes et compilation des sources instrumentées publiques réussies. **94 JVM exécutés, 93 réussis, un échec** à `OutdoorRouteTest.kt:43` ; les deux scénarios de réception géographique corrigés à 47 sont verts. Le fallback affichait une allure manquante sur cette absence non documentée : correction de production ci-dessus, plutôt que retrait de la garde. Résumés par classe dans `47-RESULTAT-CIBLE.json` ; premier run 91/94 dans `45-RESULTAT-CIBLE.json`. Robolectric n'a pas été exécuté par ces runs, aucune qualification transférée au nouveau SHA.

Quatre nouveaux contre-tests **écrits, non encore exécutés** : cause ancienne inconnue sans action inventée ; intentions du lecteur partagé sans nouveau ViewModel/écriture ; correction avec révision courante ; tombstone externe non rééditable et trace conservée. `OutdoorRecordingOpenJourneyTest` garde l'ouverture répétée, l'identité et le contrôle d'absence de START/RESUME, en passant maintenant par la page sortie puis la carte de la trace.

Contrôles locaux exécutés : `check_modal_routes.py` (16 valeurs), `check_destinations.py` (19 destinations), `verify-assembly.py`, chaîne CI et auto-déclenchement (15 workflows), `build-coverage.py` (72/72 décisions, 401 références) et `git diff --check`, verts. Ce sont des contrôles statiques/Python, pas des tests Android.

Les parcours Robolectric indépendants seront désormais lancés si leur code compile, même si une assertion JVM ciblée est rouge. L'échec JVM continue à rendre le job rouge ; le gate complet reste conditionné aux ciblés. Cela collecte les défauts indépendants sans contourner une garantie ou multiplier les campagnes complètes.

## Suite et limites

Qualifier le SHA de ce checkpoint, corriger les retours JVM/Robolectric, puis gate hôte complet sur l'arbre stabilisé. Le run natif 39335356792 porte **786a45a4df84c32898aaa8ee464d7480da97f722**, antérieur aux corrections de ce lot : compilation/exécution en cours à l'écriture, aucun succès revendiqué. La preuve native terminée b1299d reste celle de 40. Le futur reçu doit distinguer les SHA et les périmètres réellement exercés ; aucune qualification automatique d'un nouveau HEAD.

Santé : vérification du vrai raccord Main, `syncPage` remplace la page Santé et le même `SaveableStateProvider` restaure son contexte ; le lecteur est recréé et relit le reçu durable au retour. Aucun rafraîchissement artificiel ni second import n'a été ajouté. Samsung réel et Galaxy restent à qualifier selon le plan de 48, sans stub ni paquet utilisateur/Preview/Release/fusion.
