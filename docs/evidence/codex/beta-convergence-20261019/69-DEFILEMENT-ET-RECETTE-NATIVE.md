# Checkpoint69 — défilement Aujourd’hui et reprise native

Parent `361f3d73bab2bf362b5025d7e44f539a2019e557`, #112. Le SHA publié portant ce fichier est indiqué dans la PR.

## Réception exacte

Run39419499751/job118616619879 sur le parent : compilations principale, tests hôtes et sources instrumentées réussies ; **125 tests /22 classes, 124 réussis, un échec, zéro erreur/ignoré**. Reçu détaillé `69-RESULTAT-CIBLE.json`. Les cinq tests de continuité (VMA, provenance, HYROX, anciennes données, charges/repos) passent, ainsi que les moteurs exécutés et les parcours de carte67. Aucun résultat de ce run n’est attribué au nouveau commit.

Le dernier échec précède tout choix de séance : `today-change-session` existe mais `assertIsDisplayed` échoue après `performScrollTo`. `Today2027` place le bouton dans un `HorizontalPager`, à l’intérieur de la `Page` verticale. `TodayResponsiveRecipeTest` et `UiJourneyTest` décrivent déjà ce piège du parent sémantique le plus proche. Correction du scénario : sélectionner la page verticale, revenir à son origine par son action de défilement, puis gestes verticaux bornés jusqu’au bouton visible et un seul clic réel. Même procédure pour reprendre depuis Aujourd’hui. Aucun changement du produit, délai augmenté, clic répété, résultat fabriqué ou assertion supprimée. Le geste sous Robolectric ne prouve toujours pas Galaxy.

La sélection précédente nommait à tort `RunTrainingZonesTest`, absent du dépôt ; Gradle a exécuté les autres filtres sans exécuter cette classe. Remplacement par **`RunTrainingZonesLabelTest`**, réellement présent, avec assertions Léger dernier palier complet, conversion et Cooper non prescriptif. Le reçu ne revendique pas son exécution antérieure.

## Finition Outdoor

La confirmation de suppression des cartes dit désormais « parcours prévu conservé dans Mes parcours », au lieu de « trace enregistrée ». La contre-épreuve ouvre cette confirmation, l’annule et conserve exactement parcours/manifeste, compteur de sauvegarde et compteur réseau. Aucun stockage ni moteur modifié.

## Banc natif et suite

La compilation stricte du code de production et des sources instrumentées est acquise sur le parent. Le dernier échec hôte est localisé au scénario de défilement, indépendant des deux parcours natifs existants. Le workflow natif officiel est réengagé sur ce checkpoint : préflight KVM, compilation des seules fixtures internes, campagne `functional` (recréation/notification et recherche/recréation), puis `beta` uniquement si cette première campagne réussit. Aucun résultat ART anticipé ; aucun APK téléversé ni livré au propriétaire. La sélection hôte corrigée reste exécutée en parallèle, sans lancer maintenant le gate complet.

Contrôles locaux : `verify-assembly.py`, chaîne CI, références et auto-déclenchement des workflows, `git diff --check`. Les 78 tests Python du banc ont passé au checkpoint68, scripts inchangés ; pas de nouvelle exécution revendiquée ici. Pas de Gradle local, SDK/AVD/KVM non disponibles dans cet environnement. HEAD Claude revérifié : `dabe4ec655cea975d9e5e496c67b638244375ab7`, inchangé. Illustrations gelées.

Prochaine action : recevoir les deux runs sur le SHA exact, traiter toute nouvelle anomalie prouvée, puis un gate consolidé sur le lot substantiel. Samsung/Galaxy restent ouverts ; F1–F11 restent non adoptées.
