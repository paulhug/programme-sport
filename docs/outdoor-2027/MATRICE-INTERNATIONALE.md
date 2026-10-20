# Matrice internationale N5, N6, N9

Ce n'est pas un nouveau produit. C'est l'état réel des fournisseurs déjà autorisés, et de ce qui n'a pas été branché. Une recherche qui échoue ne prouve pas qu'un lieu n'existe pas. Une carte française ne couvre pas une portion italienne. Aucune couverture mondiale n'est revendiquée.

Code de référence : `7a5daa7c`. Codex relu : `3011d900`. Aucun second moteur de parcours, de carte ou de GPS.

## Fournisseurs déjà dans le produit

| Besoin | Fournisseur actuel | Région que le code interroge | Ce qui a été vérifié |
| --- | --- | --- | --- |
| Itinéraire à pied | IGN Géoplateforme, ressource `bdtopo-pgr` | Graphe BD TOPO, France | Réponses figées déjà dans les tests du dépôt. Pas de nouvel appel pendant cette mission. Hors du graphe : non qualifié |
| Itinéraire vélo | BRouter public, `brouter.de`, profils OSM déjà utilisés | Là où cette instance répond | Fixtures publiques déjà dans le dépôt. Pas de nouvel appel. Une requête envoie les coordonnées du parcours à un hôte déjà autorisé |
| Recherche de lieu | Géocodage IGN, `data.geopf.fr` | Service français | Pas de nouvel appel. Un échec hors France n'est pas une inexistence |
| Carte hors ligne | BD TOPO et courbes, paquet `.omap` | Emprise téléchargée, France | Les portions ont une couverture, une source et un état (absente, présente, courante, périmée, échec). 20 paquets au plus, 256 Mio au total. Ce plafond de dossiers reste : le budget d'octets est la vraie limite |
| Fonds en ligne | IGN ou tuiles OSM déjà consenties | Zone affichée, révélée au fournisseur si la personne autorise | Pas de cache massif des tuiles OSM. La politique l'interdit. Cette mission n'en ajoute pas |
| Relief de corridor | IGN, ressource `ign_rge_alti_wld`, Licence Ouverte | Un seul GET réel, Queyras, France, le 2026-10-20T14:55:09Z | Le suffixe du nom de ressource n'est pas une preuve de couverture mondiale. Hors de ce secteur : non qualifié |
| Lieux utiles | Objets du paquet hors ligne déjà ouvert | Même emprise que le paquet | Eau de source : potabilité inconnue si la source ne la dit pas. Cours d'eau et plan d'eau : hydrographie, pas une eau potable. Pas d'Overpass |
| GPX importé | Fichier choisi par la personne | Quelle que soit la région des points valides | Le lecteur ne coupe pas à une frontière et n'ajoute pas de corde entre tronçons vides. Test hôte, pas un trek réel sur appareil |

GeoNames et la recherche mondiale du dossier `tools/lab-compatibility` ne sont pas dans les modules livrés. Ils ne sont pas branchés.

## Décision réservée au propriétaire

Ces sources ont été étudiées et ne sont pas activées. Les activer enverrait des coordonnées à un nouvel hôte, ou demanderait un compte. Pas de dépense engagée. Pas de clé ajoutée.

| Source | Intérêt | Pourquoi elle reste éteinte |
| --- | --- | --- |
| Copernicus DEM GLO-30 | MNT mondial gratuit, environ 30 m | Nouvel accès. Un compte ou un miroir recevrait la zone demandée |
| SRTM | MNT public, mailles plus larges, trous connus | Nouvel hôte pour obtenir les tuiles. Les trous ne seraient pas comblés |
| Tuiles terrain AWS / Mapzen | MNT tuilé sans clé annoncée | Nouvel hôte. Une tuile révèle la zone. Pas de cache massif ajouté |

Retirer le corridor IGN reste possible en enlevant `prepareAltitude`. Ce n'est pas une de ces trois sources.

## Scénarios de réception

Légende : exécuté sur appareil, test hôte, fournisseur non revérifié, Android natif ou appareil, indisponible.

| Scénario | Parcours | Recherche | Lieux | Carte | Relief | Hors ligne | Niveau |
| --- | --- | --- | --- | --- | --- | --- | --- |
| A. Alpes France, Italie, Suisse | Une géométrie GPX valide serait conservée, frontières comprises. Le calcul à pied s'arrête au graphe BD TOPO. Le vélo dépend de BRouter, non rappelé ici | IGN, France. Échec possible au-delà, sans conclure à l'absence | Seulement le paquet ouvert, donc la portion française s'il a été téléchargé | Un paquet français ne couvre pas l'Italie ni la Suisse | Extrait réel rejoué : début de `run52-public-trek/leg-0.json`, Ceillac, France. Pas la traversée | Carte et grille seulement sur l'emprise française préparée | Test hôte pour la conservation de géométrie et le rejeu d'altitude. Traversée non exécutée. Fournisseur étranger non vérifié |
| B. Pyrénées, Espagne, Andorre | Même règle que A | Même limite IGN | Même limite de paquet | Même limite | Non appelé | Non préparé | Non qualifié au-delà du mécanisme français |
| C. Asie, Amérique, Océanie | GPX : pas de dépendance IGN pour lire des points valides. Calcul à pied : dépendance IGN, donc non qualifié | IGN non qualifié. Pas de second géocodeur | Pas de paquet BD TOPO | Pas de carte hors ligne | Pas de MNT activé. Le profil d'un fichier qui porte déjà des altitudes reste celui du fichier. L'altitude GPS d'un enregistrement n'est pas un relief | Indisponible sans nouveau fournisseur | Test hôte sur des points synthétiques (latitude sud, antiméridien). Aucun jeu réel hors Europe |
| D. Plusieurs semaines | 28 journées créées, plafond 84, repos sans parcours, semaines à l'écran | Inchangé | Inchangé | Plusieurs paquets restent bornés par 20 dossiers et 256 Mio | Inchangé | Plusieurs zones : mécanisme existant, pas une campagne réelle | Test hôte. Pas un voyage sur appareil |
| E. Aventure photographique | La trace du journal est relue si elle existe encore | Sans objet | Notes ancrées, sans position devinée | Bouton vers la carte existante, trace mesurée. Le parcours prévu n'est pas substitué | Altitude GPS non utilisée | La copie d'univers ne contient ni traces GPS ni grille | Test hôte : bornes d'image, refus avant chiffrement au-delà de 50 Mio, récupération d'un document interrompu. Sélecteur photo et fichier : Android natif, non ouvert ici |
| F. Terrain difficile | GPX multipartite : les sondes ne traversent pas une coupure. Parcours long sous 720 sondes | Inchangé | Inchangé | État partiel déjà distingué (présent, courant, périmé, échec, absent) | Trous laissés vides. Zone plate : 3D fermée, plan 2D ouvert. Caméra sur 480 points sans reconstruire la maille | Préparation annulée : la phrase d'altitude n'efface pas le paquet | Test hôte et Robolectric. Pas de réseau coupé sur appareil, pas de GPU |
| G. Hémisphère sud, homonymes, fuseaux, antiméridien | Point sud accepté comme position choisie. Longitudes 179 et -179 déroulées pour le trait le plus court, sans point inventé. Deux tronçons ne sont pas reliés | Les homonymes restent la règle du planificateur (`PlaceAdmission`). L'expédition ne relance pas cette recherche | Le nom ne crée pas de position | Le dessin de la trace enregistrée déroule le plus court arc | Non qualifié comme MNT | Inchangé | Test hôte. La date civile de journée n'est pas convertie. Le fuseau affiché est celui de l'activité déjà enregistrée |

## Ce qu'une personne peut faire sans réseau

Lire l'expédition, le carnet de route, les notes, les photos déjà recopiées, la trace encore dans le journal, le plan 2D, et le relief si une grille ou des courbes du bon tracé sont déjà là. Le calcul d'itinéraire à pied ou à vélo demande le réseau et le fournisseur de la région. S'il manque, l'écran le dit. Il ne fabrique pas la liaison.
