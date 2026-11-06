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
