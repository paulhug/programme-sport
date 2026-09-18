# Programme Sport 0.6.0 · essai 2

Cette version poursuit le cahier des charges initial avec le suivi par exercice et la correction précise du réalisé. Les ajouts cartographiques, le matériel dans Exercices et les réparations précédentes sont conservés. La V1 complète reste à terminer.

## Ce qui change

- **Progrès → Par exercice** : recherche parmi les exercices réellement effectués, choix de la charge et du matériel, périodes de 28 jours, 90 jours, un an ou tout l’historique. Courbes des répétitions totales, de la meilleure série, de la durée ou de la distance lorsque ces valeurs sont renseignées.
- **Comparaisons explicites** : deux machines, deux charges et les quantités par côté restent séparées. Échauffements et retours au calme ne sont pas comptés dans ces performances. Les contextes allégé, douleur, prise de repères, reprise ou maladie restent visibles. Une séance qui traverse minuit compte comme une seule exposition.
- **Repères historiques datés** : meilleure série, durée et, lorsque les conditions de calcul sont réunies, e1RM estimée. Une médiane est affichée à partir de trois séances de même prescription avec technique confirmée. Ce sont des repères historiques ; une hausse de volume ne prouve pas à elle seule une hausse de capacité.
- **Conseil de charge expliqué** : après deux séances habituelles récentes avec la même prescription, toutes les séries réalisées, technique maîtrisée et RIR réel suffisant, un seul palier confirmé du matériel peut être proposé. Une restriction active, une interruption, une donnée nécessaire inconnue ou un palier trop grand empêchent la hausse. Ce conseil ne modifie pas automatiquement une séance.
- **Modifier une série enregistrée** : dans une séance en cours ou dans le journal d’une séance guidée, ouvrir « Validation par erreur ? », puis « Modifier une série enregistrée » et « Modifier cette série ». Corriger répétitions, durée, distance, charge ou ressenti selon les champs de cette série. L’identité et l’instant du réalisé, la position, les minuteurs et les autres séries sont conservés. La correction et l’ancienne valeur restent dans le journal.
- **Repos réellement observé** : nouveau champ facultatif en secondes. Un champ vide reste inconnu. Les contextes Reprise et Maladie / récupération sont disponibles pour le réalisé.
- **Créateur de séance** : possibilité de décocher « Séance de prise de repères » pour préparer une séance habituelle. La prise de repères reste le choix initial et les contrôles de prescription s’appliquent au démarrage.

Une correction de séance terminée recalcule sa contribution sans créer une seconde activité. Le bouton de fiche détaillée permet aussi le retour vers le suivi de l’exercice, à la même position.

## Vérifications

**162 tests réussis**, sans échec ni test ignoré : 102 tests moteur, 19 tests des services et du contrôleur cartographique, 41 tests Android locaux. Android Lint ne signale aucune anomalie. La construction complète a réussi en 218,2 secondes. L’APK est signé avec l’identité de l’essai 2.

Les essais couvrent les charges et prescriptions distinctes, les données inconnues, les contextes de reprise, la correction pendant une séance, la correction d’une séance terminée avec audit, l’idempotence, la restauration et les migrations. Les captures des nouveaux écrans utilisent des données de test, jamais ajoutées au journal installé.

Le journal passe du schéma 6 au schéma 7 pour distinguer la nouvelle action de correction. La migration conserve les données existantes ; les tests reprennent également les anciens schémas. Le moteur passe à 0.6.0, le pack reste 1.3.0. Aucun nouveau calcul réseau de 200 km n’est revendiqué : les correctifs des cartes sont vérifiés par les tests existants.

## Installer

Avec **Programme Sport · essai 2** déjà installé (0.4.2, 0.4.3 ou 0.5.0), exporter d’abord le journal JSON depuis Profil, puis installer **Programme-Sport-0.6.0-essai2.apk** par-dessus, sans désinstaller. Identité et signature conservées ; code de version 9. La migration s’exécute à l’ouverture.

Pour une installation 0.4.1 ou plus ancienne, exporter son journal JSON, installer l’essai 2 à côté et restaurer ce JSON depuis Profil. Conserver l’ancienne installation jusqu’à vérification des données. Un JSON contenant les nouvelles corrections exige cette version ou une version ultérieure compatible.

## Limites et suite

Le conseil de charge est volontairement limité aux séries de travail en répétitions ; il ne pilote pas encore la génération automatique. La baisse automatique, la reprise complète par paliers, les variantes au poids du corps, les tableaux par qualité et les intégrations sportives restent à terminer. Les séries modifiables sont celles des séances guidées conservées dans le journal ; l’import d’une activité sans séance associée ne crée pas ce parcours d’édition.

La comparaison utilise la prescription conservée et les champs réellement renseignés. Un repos non saisi reste inconnu, même si les repos prescrits sont identiques ; aucun contrôle automatique de posture n’est effectué. Les conditions du jour restent à vérifier avant une nouvelle prescription. Les limites précédentes des cartes restent celles du bilan 0.5 : Topo 25 dans le visualiseur officiel, couverture hivernale locale et calcul de parcours dépendant du service.

L’essai physique de cette mise à jour sur le Galaxy S25+ reste à faire. `docs/COUVERTURE.md` conserve toutes les exigences ouvertes ; cette livraison ne déclare pas la V1 complète.
