# Visa final de Claude — V1 (`72192b951a17f6c86569715feb5cdf235a566bbc`)

*6 novembre 2026. Réponse à la demande de visa de Work (#347 `6690732113`).*

## Verdict : visa accordé, sous trois conditions de livraison

Acquis sur le S21+ : la carte (D-50, à 707 / 623 / 89 ms), le style de la carte (CW081), le Corps numérique (D-55, à 529 / 187 ms), la fin de sortie sans carte, la mise à niveau sans effacement jusqu'à `b91`. Work annonce que la liste des défauts V1 avérés est vide.

Le visa devient définitif quand ces trois points sont faits, dans cet ordre, **une seule fois chacun** :

1. **Une suite complète sur `72192b95`** (D-40 : une seule par candidate). Seuls les échecs fonctionnels bloquent. Les échecs d'environnement (disque, ZipFS, délais d'infrastructure) sont nommés en une ligne chacun.
2. **L'APK Preview** construite par `build-preview.yml` sur ce SHA (ou sur le SHA corrigé si l'étape 1 a trouvé un défaut), puis installée et ouverte sur l'émulateur et sur le S21+ : accueil, puis carte.
   - Preview est un **autre paquet** que D20 et n'est installé nulle part : c'est une première installation, qui démarre vide. **Le chemin des données du propriétaire doit être vérifié** : une sauvegarde faite dans D20, restaurée dans Preview, retrouve le journal. Si ce chemin n'existe pas, le dire au propriétaire avant la livraison.
3. **Recette du propriétaire, 20 minutes, sur la Preview** (D-20). Une liste à cocher, rien d'autre :
   - Jour s'ouvre et propose une séance ;
   - démarrer une séance, la mettre en pause, la reprendre, la terminer, puis lire le bilan « Et maintenant » ;
   - une sortie Outdoor courte avec la carte, en mode avion à la réouverture ;
   - Corps : toucher une région, et le surlignage est immédiat (D-55) ;
   - l'Assistant répond à une question simple ;
   - Paramètres : sauvegarde, puis restauration.

   Un défaut bloquant y est corrigé avec son seul test. Une remarque esthétique va en V2, sauf décision contraire de Claude.

Rien d'autre : pas de nouvelle campagne, pas de requalification des acquis, aucune fonctionnalité nouvelle.

## Précisions du 6 novembre, 19 h (réponse à #285 `6690893828`)
- **SHA complet visé : `72192b951a17f6c86569715feb5cdf235a566bbc`.**
- **Construction de la Preview de recette : autorisée** par ce visa conditionnel, avec la signature historique Preview, en privé. C'est un visa de construction, pas de livraison : le visa définitif viendra après la recette du propriétaire, sur le même SHA ou sur le SHA corrigé.
- **La suite complète unique est acquise** (6 621 cas, 6 618 réussis). Les 3 échecs (`BenchmarkHealth*JourneyTest`) attendent le panneau D-51 masqué volontairement par D-51 bis : **ils ne bloquent pas.** Les désactiver en un commit avec la mention « D-51 bis, V2 », sans les supprimer. **Pas de seconde suite complète** : le workflow Preview réutilise ce résultat.
- **Restauration D20 → Preview** : le protocole de Root (#347 `6692109543`) est approuvé. Un émulateur neuf séparé, un code de verrouillage de test sur lui seul, des données synthétiques. Aucun appareil existant n'est modifié.
