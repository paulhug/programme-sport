# Retour téléphone de la bêta 0.22.0 — 17 septembre 2026

## Ce que le retour établit

Les captures transmises dans la conversation identifient `com.programmesport.adaptive.preview`, version 0.22.0/code 30 sur Android 16/API 36, correctif Android 2026-08-05. Le certificat et le SHA-256 de l’APK correspondent au binaire livré : `289ad10f8d3060788555e587ff2d8edf2375d0d12043646519f1ef682e5cf897`.

L’utilisateur confirme le fonctionnement de l’exportation puis récupération de données chiffrées, du verrouillage/déverrouillage et de la protection des captures lorsque le verrou de l’application est activé. Ce sont des validations rapportées par l’utilisateur sur son téléphone, distinctes des tests automatisés. Elles ne clôturent pas la recette physique complète, la migration d’un gros historique ou les essais destructifs sur données isolées.

## Play Protect : analyse incomplète

La capture indique exactement : « Impossible de terminer l’analyse » puis « Vérifiez votre connexion Internet, puis réessayez ». L’utilisateur rapporte une attente supérieure à deux minutes et une ouverture ultérieure sans nouvelle demande d’analyse.

Cette capture ne présente ni verdict malveillant ni analyse réussie. L’ouverture de l’application ne constitue pas un résultat Google. La cause technique de l’échec n’est pas établie ; aucune accusation contre l’application ou la connexion locale n’est déduite de ce seul écran. Aucune protection n’est désactivée ou contournée.

Référence : [aide officielle Google Play Protect](https://support.google.com/googleplay/answer/2812853?hl=fr). Le diagnostic local de l’application ne peut pas attester le résultat de cette analyse externe.

## Défauts reproduits et traitement 0.23

| Retour | Cause constatée | Correction |
| --- | --- | --- |
| Minimum/maximum introuvables pour certains poids | Les bornes étaient réservées aux machines et aux charges ajoutées à tare inconnue ; les haltères utilisaient une liste | Choix explicite « Minimum et maximum » ou « Liste de charges précises » pour chaque matériel à masse numérique ; deux champs et rappel des unités |
| `2 ; 50` signifie seulement deux charges | Le format était bien une liste, sans sélection visible d’un intervalle | La liste reste une liste ; bascule volontaire vers les bornes 2/50, sans migration automatique d’anciennes valeurs |
| Corps et course introuvables | Carte corporelle imbriquée dans le formulaire douleur ; tests plus bas dans Aujourd’hui ; recherche des exercices excluant la course | Trois accès en tête d’accueil, recherche globale, accès corporelle dans Profil, accès course dans Exercices, recherche des protocoles |
| « course » affiche encore Squat | Le mouvement sélectionné était conservé dans les résultats filtrés | Filtrage réel, sélection explicite et lien vers Course et tests ; aucun squat présenté comme résultat de course |
| Il faut déjà connaître un terrain Luc Léger | Géocodage par nom uniquement | Découverte de stades et salles à proximité du départ, sans nom de terrain demandé ; sélection puis calcul d’accès |
| « Aucun lieu trouvé » malgré un nom connu | L’IGN peut renvoyer `name` et `city` sous forme de listes ; ces objets étaient écartés | Décodage des chaînes et listes ; paramètre officiel `autocomplete=0` |
| Couleurs et navigation peu lisibles | Mélange de couleurs Material par défaut avec le vert personnalisé | Palette claire/sombre cohérente, cartes d’accès descriptives et recherche de fonctions |

## Distinctions à conserver

- Les huit parcours course livrés sont des **tests guidés** : Cooper, Luc Léger, 5/10/15/21/30/42 km. Le catalogue contient aussi des séances de course, mais aucun plan progressif complet sur plusieurs semaines pour chacune de ces huit cibles n’est déclaré livré. La demande de programmes reste ouverte et doit être reprise explicitement.
- La carte corporelle montre huit zones larges et les douleurs/restrictions déclarées. Elle n’est pas une carte fine de fatigue musculaire ou d’asymétrie.
- Un équipement cartographié est un candidat, pas un terrain certifié accessible ni une piste mesurée de 20 m. L’accès, le sol et la mesure sont à vérifier sur place.
- Une plage de charges autorise une valeur saisie dans ses bornes ; elle ne révèle pas les graduations réellement disponibles et ne crée pas d’incrément automatique.

Les captures ont été lues dans la conversation. Les anciens chemins locaux d’images étant absents, aucune copie physique nouvelle n’est déclarée conservée dans ce dossier.
