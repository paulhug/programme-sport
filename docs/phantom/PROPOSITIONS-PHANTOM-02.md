# Propositions PHANTOM-02 — candidates, non adoptées

Lecture du produit au SHA `16b369c9295174e49b24d44d413f1120e6551194`, complétée par l’inventaire historique du checkpoint63. Aucun de ces parcours nouveaux n’a été développé ni activé. F1–F6 conservent leur statut ; aucune décision artistique attribuée à Claude. L’absence ci-dessous porte sur les points d’entrée et modèles examinés, pas sur une prétendue inspection ligne par ligne des 186 branches historiques.

## F7 — Mes choix de séance réutilisables

**Geste nouveau :** après une proposition, « Garder ce choix » ; plus tard « Ma séance de midi » réouvre discipline, type, durée et choix de matériel. Le moteur recalcule les doses sur les faits courants. Piscine/vélo restent à confirmer pour chaque séance ; aucun résultat ou consentement réutilisé.

**Différence vérifiée :** `SessionSwitchHost`, `SessionChange`, `Training2027Host` permettent de choisir et reprendre une séance active. Leurs modèles ne conservent pas de collection personnelle de demandes nommées. Les programmes et l’historique existent déjà ; ce n’est pas une proposition de les refaire.

Réutiliser `SessionDemand`, `SessionSwitch`, les refus et le jeton de départ. Nouveau contrat minimal : demande volontaire nommée dans le journal chiffré, sans doses ni résultats figés. Coût **moyen** : persistance/restauration, écran de sélection, invalidation d’un matériel supprimé. Aucun réseau/permission supplémentaire. Réception : anciennes demandes, matériel changé, douleur récente, confirmation absente, suppression et restauration. Variante moins coûteuse : garder seulement un dernier choix temporaire, à arbitrer séparément.

## F8 — Mes notes de terrain sur un parcours

**Geste nouveau :** toucher un point du parcours ou un lieu affiché, ajouter « barrière observée le… » ou « point de rendez-vous », puis retrouver cette note hors ligne. Une note personnelle reste une observation datée, jamais une autorisation d’accès ou de potabilité.

**Différence vérifiée :** `Routes.kt` porte des `notes` de calcul, `RoutePlanner` les affiche et les lieux IGN ont des propriétés source. Aucun formulaire de notes personnelles ancrées, corrigibles et datées n’est raccordé à ces points d’entrée. Le roadbook, les étapes ordonnées et les détails POI existent déjà.

Réutiliser IDs de parcours/étapes, carte, journal et chiffrement. Ne pas déplacer la géométrie, créer un nouveau GPS ou publier les coordonnées. Coût **moyen à fort** : ancrage qui survit à une modification de tracé, note devenue hors parcours explicite, tombstone et sauvegarde. Geste de partage éventuel séparé et volontaire. Réception : GPX à coupures, parcours recalculé, note supprimée/restaurée, aucune fusion avec la donnée IGN. Une liste de notes sans ancrage est l’alternative simple.

## F9 — Un bilan Santé choisi et partageable

**Geste nouveau :** choisir une période et quelques mesures déjà reçues, relire un aperçu avec unités, sources et lacunes, puis enregistrer volontairement un document lisible. Utile pour préparer une consultation ou conserver un bilan personnel, sans diagnostic ajouté.

**Différence vérifiée :** `HealthAnalysisViews`, `Health2027` ont déjà tendances, comparaisons et contexte sommeil/séance ; proposer ces analyses comme nouveautés ferait doublon. `HealthBackupPanel` exporte l’archive chiffrée restaurable, pas un rapport composé et lisible ; aucun `PdfDocument`/export PDF n’est raccordé dans app-ui examiné.

Réutiliser lectures bornées, règles de source et composants de graphes. Coût **moyen à fort** : rendu paginé, grand texte, valeurs originales et sélection exacte, cache temporaire effacé. Pas de serveur ; consentement d’export distinct, avertissement clair si le fichier choisi n’est pas chiffré. Réception : période vide, sources incompatibles, consentement révoqué, annulation, conservation des unités. La sécurité ne doit pas être réduite pour simplifier le partage.

## F10 — Consignes parlées pendant une séance

**Geste nouveau :** activer explicitement la lecture de la prochaine étape, de la charge prescrite et du repos, sans toucher le téléphone entre deux actions. Aucun microphone ni validation vocale implicite.

**Différence vérifiée :** la voix Outdoor existe (`OutdoorGuidanceRuntime`, sortie Android) ; elle ne constitue pas une voix de séance. `Training2027Host` consomme les événements réels via `runtime.cues` et `claim`, mais ne lit pas les consignes avec TextToSpeech. Les bips du test Luc Léger sont déjà une autre capacité et restent intacts.

Réutiliser la propriété d’événements de la séance et les prescriptions affichées ; partager une primitive audio si utile, sans brancher le guidage GPS dans l’entraînement. Coût **moyen**, validation matérielle indispensable : audio focus, pause, écouteurs, changement de langue, recréation sans annonce rejouée. Voix locale absente → affichage conservé, pas de téléchargement ou service cloud implicite. Risque concret : annonce obsolète après correction ; tester l’invalidation et l’arrêt immédiat.

## F11 — Un voyage composé de parcours par jour

**Geste nouveau :** organiser plusieurs parcours réellement obtenus en journées, leur attribuer des dates choisies, préparer les cartes de chaque journée et ouvrir celle du jour. Les repos et transports déclarés restent séparés des sorties effectivement réalisées.

**Différence vérifiée :** longs GPX, variantes, ordre des étapes, cartes par portions et planning sportif existent. `RouteDuration` dit explicitement ne pas constituer un calendrier de plusieurs jours ; les modèles examinés n’assemblent pas un voyage daté avec reçus de carte par journée. Le découpage automatique en journées « faisables » n’est pas proposé : durée, météo, hébergement et accès manquants ne sont pas inventés.

Réutiliser `LongGpx`, `RoutePlanner`, `CivilInstant`, engagements et cartes chiffrées ; aucune seconde base/calcul de route. Coût **fort** : changement de fuseau/DST, modification d’une journée, cohérence des identités et annulation atomique. Dépendance éventuelle à des fournisseurs seulement pour des fonctions ultérieures explicitement adoptées ; la première version reste locale et manuelle. Réception : parcours disjoints, dates ambiguës, carte manquante, sortie interrompue et distinction prévu/réalisé.

## Ordre candidat, sans engagement de périmètre

F7 et F10 ont un geste quotidien net et réutilisent les raccords stabilisés. F8 valorise l’Outdoor hors ligne sans inventer de donnée. F9 demande une revue de confidentialité du document exporté. F11 est une extension ambitieuse à arbitrer après consolidation des briques existantes. Les propositions ne retardent pas PHANTOM-02 et ne deviennent pas des tâches adoptées par leur simple publication.
