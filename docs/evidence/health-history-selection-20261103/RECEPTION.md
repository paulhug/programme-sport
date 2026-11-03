# Historique Santé : préserver la période choisie après un import ancien

La sélection du graphique était un index. Sur l'historique 2022–2026, choisir 2024 conservait l'index 2 ; après un import de 2019 et la relecture des bornes, ce même index désignait 2021. La période montrée et l'action d'ouverture changeaient sans nouvelle sélection.

`HealthHistoryHost2027` conserve maintenant une date de la colonne sélectionnée, puis retrouve la colonne qui la contient après chaque relecture. L'ancre reste disponible pendant le chargement et couvre les premières colonnes partielles ainsi que les changements automatiques d'échelle. Un choix manuel de source, d'échelle ou de période efface la sélection comme auparavant. Un ancien état Compose contenant un entier est refusé proprement par le saver ; aucune donnée d'archive n'est migrée.

## Preuves

Runtime compilé `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, arbre `ab084ef53d1b3b9557dc4472f3f158fe0e1dd096`, profil Samsung activé/D20 désactivé, vérifiés par le runner avant et après. Manifest runtime SHA-256 : `9080CD3D2A30EDFF56B0A1997ABD2EC5E0AE894D8DB6C58C18B1D26585C9FA8B`.

Le fichier produit avant correction a le blob Git `823b7191aae9e25c20d33a786833eebdcec15a42`, identique dans cette source16 et la préparation source18 `0c5639c3b833effb4ad19f27f505603a1b827236`. La signature du composant reste inchangée. Les manifestes joints identifient les sources exactes des overlays ; les copies texte sont normalisées en LF.

| Exécution | Résultat | Preuve |
| --- | --- | --- |
| Avant : choix de 2024, import ancien, reprise après 121 secondes et nouvelles bornes | 1 test, 1 échec attendu sur la conservation de 2024 ; 28,800 s | `before.xml` |
| Après : même sélection, restauration, année → mois → jour → original, seconde restauration et retour au même jour | 1/1 PASS, 0 ignoré ; 20,565 s | `after.xml` |
| Témoin existant : provenance encore en lecture, extension des bornes et changement automatique d'échelle | 1/1 PASS, 0 ignoré ; 0,597 s | `scale-witness.xml` |

Le nouveau parcours utilise la vraie `Health2027`, ses lecteurs SQLite, ses graphiques et son dialogue de source. Il confirme aussi qu'une année absente ne devient pas zéro, que l'original est inchangé et qu'aucun import supplémentaire n'apparaît. Quatre mesures synthétiques suffisent ; aucun fournisseur, téléphone, nouveau droit ou archive volumineuse n'est utilisé.

Deux ajustements du harnais ont été nécessaires après le rouge : attendre le graphe réellement publié après le choix de l'échelle, puis utiliser le libellé exact « Mai 2024 » capitalisé par le moteur. Les assertions de période, d'original et de retour sont conservées. Le produit n'a pas changé entre ces essais après correction ; le témoin déjà vert n'a pas été rejoué. Les sorties intermédiaires restent sous `android-mandate16-evidence`, labels `health-history-selection-after` et `health-history-selection-ready` ; le parcours final est `health-history-selection-final`.

Revue indépendante lecture seule par `journeys` : pas de blocage, recherche inclusive, sélection conservée pendant `Reading`, réinitialisations manuelles et signature préservées. Le delta est qualifié en overlay et doit être repris par l'intégrateur dans une source complète ultérieure. Il n'appartient pas au gel18 et ne vaut pas visa physique ou livraison finale.
