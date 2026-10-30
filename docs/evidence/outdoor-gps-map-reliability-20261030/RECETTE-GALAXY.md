# Recette Galaxy — sept scénarios observables

À exécuter ultérieurement sur un build autorisé correspondant au code qualifié du reçu. Cette mission ne fournit aucune APK utilisateur. Noter version et SHA connus, modèle/Android, permission précise ou approximative, localisation système, réseau, mode économie d'énergie, heure de début et état consultation/enregistrement. **Ne pas réutiliser la 0.46.0 comme preuve du nouveau code.**

Pour chaque ligne : **RÉUSSI**, **ÉCHOUÉ**, ou **NON EXÉCUTÉ**, avec durée/raison observable et nombre d'essais. Une absence de mesure reste « non mesuré ». Ne publier ni coordonnées, ni trace, ni URL de tuile, ni capture du diagnostic affichant des coordonnées. Les seuls résultats à communiquer sont catégories de fournisseur, âges, rayons annoncés, durées, états et compteurs. Pas de partage de journal GPS privé.

## 1 — Premier fix

Ouvrir la carte sans activer Ma position : attendu, localisation inactive et aucun point GPS inventé. Ne pas confondre centre neutre/départ avec un fix. Activer volontairement Ma position et répondre au dialogue Android. Les fonds autour de la position ont un consentement **distinct** : ne pas les autoriser pour mesurer le GPS seul.

En mode développeur, ouvrir le diagnostic local dès le début de l'attente, puis « Mesurer maintenant ». Relever sans coordonnées : fournisseurs enregistrés, permission, âge de session à l'ouverture, premier callback et première mesure retenue observés, réponses ponctuelles vides, motifs de refus, âge à réception, rayon Android et délai de publication. Refaire en approximatif puis précis via les réglages existants si souhaité. Distinguer temps avant activation, temps observé après ouverture et âge du fix ; aucun de ces nombres seul ne reconstitue une acquisition GNSS complète.

Réussi : état WAITING honnête puis fix frais sélectionné, ou refus explicite identifiable. Échoué : point ancien affiché comme récent, publication d'un callback après désactivation, ou attente sans transition observable. Un délai excessif physiquement mesuré doit être noté, même si les transitions sont cohérentes ; il ne valide pas le GPS par simple présence d'un point.

## 2 — Position stable et éventuel écart physique

Rester immobile à un point de référence indépendant si disponible. Actualiser plusieurs fois la mesure locale ; relever seulement âge, fournisseur, rayon et nombre de sélections/refus. Comparer localement coordonnées Android, marqueur transmis, caméra et aller-retour de projection. Si une référence est saisie, noter sa méthode et son incertitude ; une autre application peut utiliser le même fournisseur, ce n'est pas une vérité géodésique.

Réussi : marqueur conforme aux observations acceptées et absence de remplacement par un callback plus ancien ou nettement moins précis selon la règle existante. Échoué : divergence fix/marqueur ou oscillation attribuable au pipeline. Un éventuel écart au terrain est une mesure **nouvelle**, distincte de l'estimation historique de 200 m. Un rayon annoncé de 4 m ne prouve pas quatre mètres d'erreur réelle. Sans référence, verdict physique NON EXÉCUTÉ.

## 3 — Recentrage, suivi et carte libre

Avec un fix frais, utiliser « Recentrer sur moi » : attendu, cible égale au fix accepté, et non au départ de l'itinéraire. Refaire pendant une animation, sans attendre un nouveau fix. Activer le suivi, déplacer légèrement la carte à la main puis marcher brièvement : le marqueur doit continuer à s'actualiser tandis que la caméra reste libre. Réactiver explicitement le suivi, puis le désactiver. Désactiver/réactiver Ma position : le choix explicite du mode libre doit être respecté. Choisir un départ d'itinéraire ailleurs : il ne devient jamais la position Android.

Réussi : ces intentions restent distinctes, y compris après reconnecter un fournisseur. Échoué : retour silencieux au suivi, ancien idle rétablissant une ancienne cible, ou marqueur remplacé par le départ. Mesurer le délai geste → cible visible ; ne pas le nommer temps d'acquisition Android.

## 4 — Fonds en ligne IGN/OSM

Autoriser explicitement les fonds de la vue, choisir IGN puis OSM, zoomer/pincer dans les deux sens, activer/désactiver les couches de relief existantes. Le panneau d'état distingue réseau désactivé, attente, refus HTTP, revalidation et octets reçus. Noter temps du premier fond neutre et de la première image de carte réellement visible, requêtes/refus et statut des dernières observations. Contrôler attribution, niveaux publiés et maintien des gestes.

Réussi : tuiles visibles cohérentes, ou refus/indisponibilité explicitement identifié. Un 304 seul n'est pas une image affichée ; une réponse HTTP 200 peut encore échouer au décodage/rendu. Un fond neutre ne suffit pas pour le verdict d'affichage en ligne. Pour comparer « froid/chaud », nommer le cache testé : un nouveau processus refroidit le cache mémoire, **pas nécessairement le cache disque du SDK**. Ne pas effacer les données de l'application.

## 5 — Réseau indisponible puis rétabli

Couper le réseau sans désactiver volontairement le GPS. Refaire un mouvement/zoom et observer une zone hors cache. Attendu : fond neutre ou données hors ligne effectivement disponibles, avec motif d'absence ; le point et les éléments locaux restent utilisables. Rétablir le réseau et réessayer par l'action existante, sans contourner un refus 429 ni lancer une rafale de téléchargements.

Réussi : pas de faux succès, pas de résultat de couche retirée qui remplace la nouvelle, reprise observable des fonds autorisés. Échoué : spinner sans transition, statut d'un ancien essai attribué au nouveau, ou blocage des gestes. Vérifier aussi le passage d'un paquet hors ligne existant au fond autorisé en ligne ; couverture absente ne devient pas couverture inventée.

## 6 — Cycle de vie et recréation

En consultation, passer à une autre application, verrouiller/déverrouiller, revenir : l'observation est suspendue hors de la vue, puis relancée seulement selon le consentement de session existant. Vérifier âge et source après reprise. Déclencher une rotation/recréation, avec mode libre choisi : ce choix doit rester libre. Le nouveau code **ne sauvegarde pas les coordonnées de caméra ni le fix** ; ne pas exiger leur restauration depuis un Bundle. La consultation ne doit pas restaurer silencieusement une autorisation GPS éphémère.

Réussi : callbacks retirés sans repère tardif, style et marqueur réactualisables, choix de suivi conservé sans réactivation non demandée. Échoué : ancien callback après fermeture, vue détruite recevant encore des mutations, perte des commandes ou reprise d'un suivi désactivé. Le banc de restauration de choix et le banc natif de pause/reprise sont des preuves distinctes ; le reçu indique les niveaux effectivement exécutés.

## 7 — Enregistrement Outdoor

Créer volontairement une courte sortie de recette séparée, sans supprimer ni exporter une trace personnelle. Vérifier la phase et la notification du service. Se déplacer : carte et enregistrement doivent recevoir le fix du service actif. Les mesures stockées peuvent être filtrées comme ACCEPTED/STILL/refusées par les règles existantes : un nombre de points différent d'un nombre de callbacks n'est pas automatiquement une perte de GPS.

Passer en arrière-plan, revenir, mettre la sortie en pause, reprendre puis terminer. Attendu : même identité de sortie, pas de second enregistrement, libération des observations aux pauses/fin selon le contrat du service, aucun ancien callback ajouté à la nouvelle génération. En phase RECORDING, les compteurs du contrôleur de consultation ne doivent pas être présentés comme ceux du service : les délais non observés sont annoncés indisponibles. Comparer localement le point du service, le marqueur et le tracé mesuré sans publier la trace.

Réussi : continuité de la sortie, source de position cohérente et transitions explicites. Échoué : doublon de service/sortie, position de consultation utilisée à la place du service, ou point ajouté après fin. Les performances batterie/Doze/OEM et l'exactitude physique restent à qualifier sur ce téléphone ; les tests hôte ne les garantissent pas.

## Compte rendu minimal sans localisation

Pour chacun des sept scénarios : verdict, build/SHA, permission, fournisseur catégorisé, état de session, âge/rayon annoncé si observés, durées nommées, état du style, frames signalées si disponibles, réponses HTTP/revalidations/refus, action qui rétablit ou non la situation. Ajouter « non mesuré » pour frames manquées/FPS/mémoire si aucun instrument fiable n'a été utilisé. Conserver localement les captures précises ; aucun envoi de coordonnées n'est nécessaire pour cette recette. PHANTOM-02 et SEC-O2 ne sont pas clos par ce protocole.
