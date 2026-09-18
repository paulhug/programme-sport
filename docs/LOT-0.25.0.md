# Lot interne 0.25 — objectifs de course reliés aux tests

Version 0.25.0/code 33 ; moteur 0.25.0 ; Room 16 et pack 1.6.0 inchangés. Bêta utilisateur 0.23.0 ; aucun nouvel APK envoyé.

## Parcours

Accueil → Course et tests → Mes objectifs de course. Huit épreuves : Cooper, Luc Léger, 5/10/15/21/30/42 km exacts. Choisir l’épreuve puis « Définir un objectif ». La cible reste facultative ; aucune performance ni échéance n’est préremplie.

- Temps : h:mm:ss, mm:ss ou secondes, y compris une fraction de seconde et les temps longs.
- Cooper : distance en mètres réellement visée pendant les 12 minutes.
- Luc Léger : palier et dernière navette entièrement réussie dans ce palier ; le nombre de navettes de la version courante est indiqué. Un palier décimal ambigu n’est pas accepté.
- Nom, priorité, échéance facultative et statut restent choisis. La modification conserve l’identifiant, la date de création, la référence initiale et les notes existantes.

Le lien « Préparer le test » ouvre sa préparation habituelle. Il ne lance rien. Les objectifs de course existants aux métriques/unités reconnues sont repris sans duplication. Leur modification depuis Progrès utilise aussi la saisie dédiée.

## Calcul descriptif

Pour chaque objectif, l’écran affiche la cible, le dernier test standardisé exploitable et sa date, le meilleur résultat aux mêmes conditions et l’écart constaté à la cible. Progrès réutilise ce suivi pour les objectifs course reconnus. Le statut ne change jamais automatiquement, même si un relevé atteint la cible.

Les données restent dans leurs entités d’origine : aucun test converti en mesure manuelle, aucune séance réalisée ajoutée, aucune référence initiale remplie silencieusement. La sauvegarde du journal conserve les mêmes formats.

Un résultat exploitable doit avoir le protocole et sa version exacts, un identifiant de tentative cohérent, des conditions valides, une préparation et une exécution confirmées, aucun écart et une date non future. Le temps, la distance exacte et le sens d’amélioration sont vérifiés ; pour Luc Léger, palier/navette/total et version audio doivent concorder. Les unités anciennes « secondes »/« mètres » sont reconnues explicitement ; aucune conversion d’unité implicite.

Le meilleur résultat est recherché avec les règles existantes de comparaison : même épreuve, version, description, préparation, surface et conditions. Une ancienne performance reste datée ; elle n’est pas déclarée capacité actuelle. Les autres distances, le 21,0975 km, les relevés libres, les anciennes versions et les données incomplètes restent visibles dans le journal mais ne deviennent pas des références comparables ici.

## Limites et suite

Ce lot organise les objectifs et leurs preuves. **Il ne constitue pas encore les programmes adaptatifs de course.** Ceux-ci restent à construire sans fin de programme, semaine imposée ni dette de séance, conformément au cahier. Pas de prévision de date d’atteinte ni de capacité déduite d’une cible.

La carte corporelle détaillée et ses restrictions du lot 0.24 restent intégrées. Sécurité, identité de signature et schéma Room inchangés. Le retour Play Protect positif est celui de la bêta utilisateur, pas une analyse de ce nouvel APK interne.

## Vérifications

Tests métier : huit protocoles et unités, saisies longues/fractionnaires, cibles facultatives et invalides, exclusions des résultats incompatibles, sens d’amélioration, conservation du statut, séparation des contextes, cohérence du Luc Léger et de la durée Cooper.

Parcours Android local API 34/36 : accès aux huit objectifs depuis l’accueil, cible 42 km en 3:30:00 après recréation, saisie Luc Léger palier/navette, modification conservant identité/date, sauvegarde/restauration et absence de performance ou activité créée. Captures inspectées. Résultats complets dans BILAN.md et docs/evidence/internal-0.25.0.
