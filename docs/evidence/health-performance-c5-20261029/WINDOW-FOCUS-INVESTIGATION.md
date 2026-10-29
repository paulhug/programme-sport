# Qualification eae — réception partielle et investigation

Note : ce document conserve l’investigation à eae. Le pilote 2472 et la campagne 080 ont ensuite réussi sans intervention système ; la cause de la perte de focus reste inconnue. Le reçu final distingue leurs résultats de ceux du code qualifié.

Run 40925965042, code eae67fb9, témoin 639134f6 avec sept overlays de test seulement. 170 cas hôte réussis, 0 échec/erreur/ignoré. Natif témoin 2/2 ; candidat 4/6, les deux parcours Copilote échouent par timeout. Les fichiers complets reçus sont conservés sous native-eae, ZIP SHA-256 bb222d042ba28a5a37a5b2c133e6f2387edf1d3973e8bd93ee3b2b1d85f7043b (82 678 octets). Aucune qualification complète revendiquée, comparateur final non exécuté.

Les deux reçus montrent une fenêtre Activity non focalisée, un éditeur Compose focalisé, une fenêtre active OTHER et un clavier absent. Le champ et Envoyer sont affichés dans le cas IME ; ce timeout ne démontre pas une troncature de layout. La précondition ajoutée après 342 évite le fetch prématuré, mais ne résout pas cette perte de focus réelle du banc.

Le pilote ajoute uniquement des catégories fermées SYSTEM_UI, LAUNCHER, PERMISSION_CONTROLLER et ANDROID_PLATFORM, ainsi que trois booléens de verrouillage/interactivité. Aucun nom arbitraire d'application, titre, texte d'éditeur ou contenu système exporté. Les contre-tests continuent à refuser les payloads privés et champs inconnus. Aucun dialogue inconnu n'est fermé, aucune assertion IME/viewport/Retour/P4 supprimée, aucune production UI modifiée.

La prochaine campagne weekly-review rejoue seulement les deux parcours bloqués avec ce diagnostic. Les quatre succès natifs eae et les 170 cas restent attachés à eae ; ils ne deviennent pas des succès du nouveau pilote sans explication du delta.

Santé : première lecture 37 893 → 27 940 ms (−26,27 %), ingestion 177 983 → 85 813 ms (−51,79 %). Trois lectures froides de cache, pas trois processus froids. Les pages décodées passent de 194 à 156 ; le pliage de 18 905 à 12 062 ms, le décodage de 12 973 à 10 593 ms. Objectif −30 % encore non atteint. PSS échantillonnée 200 695 → 207 641 KiB : hausse observée, aucun gain mémoire revendiqué pour cette paire. Les données numériques et plans sont conservés intégralement ; aucun chiffre 342 ou historique réattribué.

C5 candidat, #237 séparée, C2 fermé, PHANTOM-02 ouvert et SEC-O2 inchangée. Ce checkpoint est un diagnostic intermédiaire, pas le reçu final demandé.
