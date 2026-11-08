# D-60 — Itinéraire en 10 secondes

*Claude, 8 novembre 2026. Recette du propriétaire sur le S25+ : il a mis 5 min pour saisir un trajet A → B et 5 min pour le supprimer. Le panneau « Tracer un parcours » est jugé incompréhensible, ni ergonomique ni beau. **Bloquant V1.** Le modèle est celui que tout le monde connaît : Google Maps.*

## Le principe
**Un itinéraire se saisit et s'efface en 10 secondes.** Tout le reste (archives régionales, imports de fichiers, expéditions et carnet, restauration de trace, réglages de calcul) sort du panneau principal.

## 1. Le panneau principal (replié par défaut, à mi-hauteur)
De haut en bas, rien d'autre :
1. **Deux champs**, comme Google Maps : **Départ** (prérempli par « Ma position » si elle est active) et **Arrivée**. Un bouton ⇅ inverse les deux. Une croix ✕ dans un champ l'efface. Un lien **« + Ajouter une étape »**.
2. **Le mode**, en une rangée de puces : À pied · Course · Vélo.
3. **Le résultat**, dès que les deux champs sont remplis : **distance · durée estimée · dénivelé positif**, en une ligne, et le tracé sur la carte, cadré automatiquement.
4. **Commencer** (bouton principal) et **Enregistrer** (secondaire).
5. En haut à droite du panneau, un menu **⋯** qui contient tout le reste : Circuit ou aller-retour, Préparer la carte sans réseau, Importer un parcours, Expéditions et carnet, Restaurer une trace GPS, Comment c'est calculé.

**« Démarrer une sortie »** (sans itinéraire) reste accessible depuis le bouton central ou depuis Explorer, mais il ne s'affiche plus en permanence sous un panneau d'itinéraire.

## 2. Le comportement
- **Une action ne fait jamais remonter le panneau en haut.** Le panneau garde sa position et son défilement.
- **Supprimer un itinéraire** : la croix du panneau, ou ✕ dans un champ. Une seule confirmation, et seulement si l'itinéraire a été enregistré.
- **Toucher la carte** (appui long) propose : « Départ ici », « Arrivée ici », « Ajouter une étape ici ».
- **Une étape se déplace par glisser-déposer**, plus par des boutons Monter et Descendre.

## 3. La recherche de lieu
- **Cinq résultats au plus**, **sans doublon** : « Guillestre, 05600 Guillestre — Guillestre, 05600, France » est répété trois fois aujourd'hui. Un seul résultat par lieu réel.
- **Format court**, comme Google Maps : le nom en gras, puis en dessous la commune et le département ou le pays (« Guillestre · Hautes-Alpes »). Le code postal n'apparaît que s'il départage deux lieux.
- **Une icône par type** : ville ou village, rue, sommet, lieu remarquable.
- **Les villes et villages d'abord**, puis les lieux-dits et les rues. Les lieux récents sont en tête de liste.
- Choisir un résultat **déplace la carte vers ce lieu, sans rien lancer** (point 2 du lot final). L'itinéraire ne se remplit que si l'on est dans un champ Départ ou Arrivée.

## 4. Le nom des villes sur la vue photo IGN
La vue « Photos IGN » n'affiche aucun nom de lieu. Ajouter **par-dessus la photo une couche de libellés** (villes, villages, routes principales, sommets), tirée de la carte vectorielle déjà utilisée : la vue « hybride » de Google Maps. Sur la carte vectorielle, **les noms de villes restent visibles à tous les zooms**, avec une densité réduite au besoin, mais sans disparaître en zoomant.

## 5. Ce qu'on garde
Le moteur d'itinéraire, la confidentialité de la position (D-50), le hors ligne et les cartes téléchargées : **rien ne change sous le capot.** C'est une refonte de présentation et de comportement du panneau.

## Recette
Sur le S21+, chronométré :
- saisir Guillestre → Ceillac à pied et voir le résultat en **moins de 15 s** ;
- inverser, ajouter une étape, la retirer ;
- supprimer l'itinéraire en **moins de 5 s** ;
- vérifier que la recherche « guillestre » donne un seul Guillestre en tête ;
- vérifier que les noms de villes sont visibles sur la vue photo.
