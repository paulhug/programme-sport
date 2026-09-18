# Lot interne 0.17.0 — douleurs et progression

Ce lot poursuit les §96 et §97 du cahier des charges 1.9.1 et conserve tous les ajouts utilisateur. Il regroupe ses nouveautés avec le lot 0.16 pour une future recette sur téléphone. Dernière bêta envoyée : 0.15 ; aucun APK envoyé ici.

## Localisation et suivi des douleurs

Le formulaire commun à Aujourd’hui, au guidage et au Profil affiche une silhouette avant/arrière. Les repères gauche/droite désignent toujours le côté de l’utilisateur, inversé visuellement entre les deux vues. Les cibles tactiles mesurent 48 dp et portent un libellé accessible. La liste des huit zones, le côté central/bilatéral et « autre zone » restent disponibles. Aucune zone ni aucun côté ne sont présélectionnés lors d’un nouveau signalement.

Zone, côté, intensité, date et contexte restent obligatoires. Les précisions sont facultatives : sensation perçue, mouvement déclencheur, avis reçu/professionnel consulté et date de réévaluation. La sensation n’est pas un diagnostic ; les notes ne sont pas interprétées. La date de réévaluation est visible dans le Profil, y compris lorsqu’elle est passée ; elle ne programme pas de notification et ne lève aucune restriction. Une ancienne date de fin explicite est conservée. Replier les précisions ne les efface pas.

Correction d’un défaut existant : le formulaire recréait le signalement sans reprendre `until`. Il préserve désormais cette date et les nouveaux champs. Les modifications restent des révisions du journal. Signaler une douleur met la séance en pause dans la même transaction ; les séries et minuteurs sont conservés. Les alertes déjà définies gardent leur blocage prioritaire.

Schéma 12→13 : migration sans réécrire les événements. Les champs facultatifs sont inconnus pour les anciens signalements. Une nouvelle sauvegarde reste réservée à une version comprenant son schéma.

## Repères de performance datés

Progression → Par exercice conserve les charges, matériels, mouvements et conventions par côté séparés. Aux quatre indicateurs existants s’ajoutent la moyenne de répétitions par série et la plus longue série en durée. Un indicateur nécessitant une donnée manquante reste inconnu.

Les cartes distinguent : dernier résultat brut ; meilleur historique déclaré ; meilleur des 28 derniers jours ; référence de travail datée ; médiane et écart descriptif sur trois à cinq séances comparables récentes. Le record n’exige pas une prescription identique et le texte le précise. La comparaison exige une prescription identique et complète, une technique confirmée et un contexte habituel. Elle ne saute pas le dernier résultat inconnu, altéré ou trop ancien. Les repos réels inconnus sont signalés ; aucune donnée future ni série d’échauffement ne devient une référence.

Une e1RM admissible conserve sa formule, sa date, ses répétitions, sa charge et son RIR. Elle reste une estimation historique ; elle n’est pas un maximum mesuré ni une charge prescrite aujourd’hui. Les règles de suggestion des prochaines séances restent distinctes et inchangées.

## Analyse par qualité

Un troisième accès dans Progression présente les indices séparés de stimulus et de fatigue calculés par le moteur existant, le dernier stimulus direct retenu, les objectifs actifs et les activités contributrices. L’absence d’activité est présentée comme une absence de preuve, et non comme une mesure de récupération. Les barres sont des indices logiciels sans unité physiologique ; elles ne représentent pas un pourcentage de capacité.

Chaque mouvement réalisé ouvre sa propre analyse, en conservant le choix de qualité au retour. Les contributions d’échauffements seuls ne créent pas d’historique de travail. Les 20 dernières activités sont listées ; le calcul utilise tout le journal actif.

## Limites conservées

Les zones corporelles restent larges : pas de dessin anatomique clinique, de diagnostic, de notification de réévaluation ni de distinction musculaire détaillée. La fatigue anatomique indépendante des qualités, les capacités actuelles estimées par tous les protocoles, les projections de tous les objectifs et les comparaisons asymétriques restent partiellement couvertes. Les intégrations directes Samsung/Strava et les autres écarts V1 sont dans COUVERTURE.md.

Résultats effectifs de construction, tests et sécurité dans RECETTE.md et evidence/verification.json.
