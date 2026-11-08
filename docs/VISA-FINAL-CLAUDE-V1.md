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

## Visa définitif — 8 novembre 2026

**VISA ACCORDÉ** sur la source `fcd8159878bd6d65fa31a23efea317c04be87ec1`, APK privée 13619294053 (CI 42481115523), SHA-256 `af608923bf186237589b1bef7fced34858ab86bb5c070b58195e1e79de8d8e90`, version 0.48.1-cw029 (code 59), certificat historique `df0def04…f74f`.

Preuves : 329/329 Samsung, Lint, audit 28/28 ; prévol D-53 (mise à niveau AVD sans effacement, accueil et carte) PASS ; S21+ : carte, sauvegardes, Assistant, Outdoor acquis, puis Santé manuel (automatique désactivé) PASS et silhouette Corps face et dos PASS.

Réserve levée : le seuil C14 < 100 ms n'est pas mesuré. Selon la règle de tri du propriétaire (bloquent seulement la perte de données, la sécurité, le plantage et une fonction promise qui ne marche pas), une latence non mesurée n'est pas bloquante : l'éclairage se voit avant la fiche. La mesure passe en V1.1.

Citations MiniMax (`minimax/editorial-citations-5000-20261108`) : **hors de cette APK.** Elles ne sont pas encore branchées dans l'application, et leur contrôle complet n'est pas terminé. Le registre voulu par le propriétaire est large (humour, drame, séries, culture pop, pas seulement le sport) ; la collecte actuelle ne couvre que des œuvres du domaine public. Les intégrer demanderait du code, une nouvelle construction et une nouvelle recette. Ce sera la V1.1 : une sélection qualifiée dans tous les registres voulus, versée dans le module éditorial existant avec ses tests d'admission.

Remise : le propriétaire fait sa sauvegarde chiffrée, puis installe cette APK sur le S25+ par-dessus sa version actuelle.

## Réouverture — 8 novembre 2026, 17 h 40

Recette du propriétaire sur le S25+ : la synchro Santé et la fiche de lieu de la carte rendent l’application inutilisable. Lot V1.0.1 ouvert (#285, commentaire 6724458217). Le visa reste valable pour tout le reste ; le visa de la V1.0.1 suivra sa recette sur le S21+ puis le S25+.
