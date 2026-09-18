# Programme Sport 0.12.0 — Samsung prioritaire et camembert

Health Connect reste le canal d’import. Samsung Health est proposé en priorité lorsque plusieurs sources décrivent une même séance ou une mesure cardiaque avec correspondance forte. Les données de pesage et les apports sans équivalent Samsung restent disponibles. Toutes les exigences antérieures, y compris Android 14 minimum, restent en vigueur.

## Changements

- **Priorité fondée sur l’origine exacte** de la donnée, y compris Samsung reçu par Health Connect. Un nom libre « Samsung » ne suffit pas. Le mode actuel concerne les six catégories Health Connect déjà prises en charge ; il n’ajoute pas une connexion directe Strava ou Samsung.
- **Une seule copie comptée**, même si l’autre source est arrivée avant Samsung. Le remplacement se confirme dans l’aperçu ; les copies et la trace du choix restent dans l’audit. Rien n’est supprimé dans les applications sources. Les corrections manuelles, données explicitement distinctes et cas incertains restent protégés.
- **Pas et sommeil complétés sans chevauchement** : Samsung sur ses plages enregistrées, Health Connect dans les plages restantes. Les nuits commencées la veille sont recherchées. Si une plage manque au calcul, celui-ci échoue sans confirmer un total incomplet. Un zéro enregistré reste distinct d’une absence de données.
- **Camembert dans Progrès → Vue générale** : chaque part représente la proportion des mesures dans un intervalle de valeurs. La légende donne les bornes, effectifs et pourcentages. Le toucher et les boutons de légende sélectionnent une part. Les filtres, unités et statistiques des cinq formes précédentes sont conservés. Il ne s’agit pas d’un pourcentage de composition corporelle.

## Vérifications et sécurité

**352 tests réussis** : 159 moteur, 47 connecteurs, 146 Android locaux. Aucun échec ni test ignoré. **Lint : 0 anomalie**. Les cinq tâches requises ont réussi en vérification stricte en 289,41 s. **17 contrôles sur l’APK réel réussis** : identité essai 2, version 0.12.0/code 18, minimum API 34, signature, permissions, composants, débogage, réseau et sauvegardes.

Les nouveaux contrôles couvrent les deux ordres d’arrivée, la relecture, les mises à jour, la protection des corrections et choix de séparation, les choix contradictoires, les statuts fabriqués, l’export/restauration, les plages qui traversent minuit, les journées de 23/25 heures, le zéro et les trous de couverture. Les scénarios de navigation Health sont exécutés localement sur Android 14, 15 et 16 ; les graphiques sont vérifiés sur API 36 avec données synthétiques.

La première compilation a révélé deux smart casts Kotlin impossibles entre modules, corrigés. La première passe complète a ensuite réussi 350 tests. La lecture du service Android a révélé que les filtres bruts portent sur le début des enregistrements : le correctif de couverture et deux tests supplémentaires ont été ajoutés avant la validation finale. Aucun test de protection existant n’a été retiré.

Aucune dépendance runtime, permission ou destination réseau de santé supplémentaire. L’import reste en lecture seule et son aperçu en attente reste chiffré. Les remplacements sont recalculés dans une transaction sur le journal courant ; un aperçu périmé ou contradictoire ne peut pas appliquer une partie du lot. Le rapport d’avis connus du 16 septembre 2026 sur 116 coordonnées Maven correspond aux dépendances inchangées. Ces contrôles ne garantissent pas l’absence de toute vulnérabilité.

## Installation et essai

Exporter le journal JSON puis installer **Programme-Sport-0.12.0-essai2.apk** par-dessus **Programme Sport · essai 2**, sans désinstaller. Même identité et signature ; versionCode 18. Android 14 minimum (API 34), cible/compilation API 37 stables, base 9 et pack 1.3.0 conservés. Moteur 0.12.0 pour tracer la règle d’import, sans changer les coefficients sportifs.

1. Dans Profil → Configurer Health Connect, relire les catégories souhaitées. Comparer les deux sources d’une séance connue et confirmer le choix Samsung. Relire : une seule séance doit être comptée. Une pesée de balance sans copie doit rester proposée.
2. Comparer pas et sommeil avec les applications sources, notamment une nuit commencée avant minuit et une journée partiellement enregistrée par Samsung. Vérifier aussi le cas sans Samsung. La recette avec le fournisseur réel reste à faire sur ton téléphone.
3. Dans Progrès → Vue générale, choisir Camembert, une période et une source, puis comparer les parts à quelques valeurs brutes. Les pourcentages affichés sont arrondis.

## Limites conservées

Le retour utilisateur confirme la connexion Health sur son appareil. Il ne prouve pas les nouveaux calculs de couverture, les délais de lecture réels, le Keystore physique ni tous les scénarios de permission. Aucun téléphone physique n’est connecté à cet environnement. Une journée très fragmentée ou une source qui change pendant la lecture peut faire échouer l’aperçu ; le journal déjà confirmé est conservé.

Un rapprochement fort reste à vérifier : même sport, durées proches et recouvrement important pour les séances ; même instant et unité pour les mesures cardiaques. Les cas incertains restent décochés. Les copies présentes dans le journal sont rapprochées lors d’un aperçu contenant l’une d’elles, sans nettoyage global à l’installation. Une copie archivée n’est pas réactivée automatiquement si Samsung est supprimé plus tard. Le choix « donnée distincte » protège la copie aux lectures suivantes.

La synchronisation automatique, les connecteurs directs Samsung/Strava, la signature de production et les exigences restantes de la V1 restent ouvertes. Voir `SAMSUNG-CAMEMBERT-0.12.0.md`, `RECETTE.md` et `COUVERTURE.md` dans les sources.
