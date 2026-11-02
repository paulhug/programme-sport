# C6 — conditions déclarées, raccord applicatif

Base : `b206a581b688981e6a18945813ce44de8c38f064`, convergence expérience, hors main/#277.

La configuration optionnelle canonique appartient à `Goal.ambitionConfiguration`. Le brouillon chiffré conserve le même type, sans projet, aperçu P4 ou permis. Un choix déclaré ne crée ni résultat ni activité. Les options proviennent exclusivement des adaptateurs C4 déjà qualifiés ; D35/D36 restent une autorité documentaire, aucune méthode supplémentaire n’est activée.

## Sources reçues sans modification

- Backend `88b01e2dc3909e7075a02ca43cc8ebe4cb3032f3` → `3c226c6f9` : 7 fichiers, 19 tests verts (6 moteur, 6 Room configuration, 7 adoption historique).
- UI `f04c0eead` → `8f2cd2a4f` : 5 fichiers, 4 tests UI verts. L’inventaire et les questions C3 partagent un plafond global de trois questions utiles.

Les reçus JSON détaillent l’identité des blobs ; les XML source sont conservés dans `components`. Ces 23 tests ne sont pas rejoués dans le raccord. Le rouge UI intermédiaire est conservé : le test attendait à tort un sceau global BUILT à partir d’un choix seul et d’un ancien test sans conditions. L’auteur a vérifié l’admission exacte du protocole et l’absence de séance ; le produit n’a pas été modifié pour relever le sceau.

## Raccord

`AmbitionAtelierController` compose avec les sélections typées, garde les choix de création dans le brouillon et réouvre un Goal exact en édition de conditions. Toute adoption et toute modification canonique a son propre aperçu P4 puis une confirmation explicite ; seul le dépôt détient l’undo de huit secondes. La mise à jour ne change ni phrase, statut, cible ou notes de l’ambition.

`MainActivity` ouvre le vrai protocole guidé du pack via BenchmarkHub, sans modèle, résultat ou séance automatique, puis revient au brouillon/éditeur en relisant les faits. La saisie locale n’accorde aucun permis. `AmbitionPageBinding` et le chargement du placement passent les mêmes sélections au moteur. Une configuration périmée reste visible comme Goal canonique mais ne fournit ni chemin courant, sceau, preuves ou séances ; elle demande une nouvelle revue explicite. Les notes ne sont jamais relues comme configuration ou chemin tenu.

## Qualification hôte

**12 tests distincts verts** : nouveau parcours MainActivity (1), lecture page legacy/périmée (1), compatibilité Controller (3) et DraftStore (7). Les 11 compatibilité/page ont passé au premier run ; seul le nouveau parcours a été relancé après ses corrections d’interaction. La compilation Debug et celle des tests sont vertes avec le SDK officiel, vérification stricte et un worker. `host/first-12-command.sh` et `host/final-journey-command.sh` conservent les commandes exactes, les quatre XML finaux sont dans `host/`.

Le premier parcours attendait à tort `benchmark-ready` malgré l’absence de prise de repères : l’attente vérifie désormais le vrai protocole et son prérequis canonique visible. Les runs suivants diagnostiquent un clic non reçu lorsque le bouton amené au bas de la page est couvert par le snackbar d’annulation ; le parcours effectue maintenant un vrai défilement supplémentaire puis un vrai clic. Le dernier run est vert en 59 s. Aucun code produit, mesure ou prérequis n’a été changé pour ces corrections de test. Les XML rouges et diagnostics sont conservés dans `host-history/`.

Pas de suite générale, APK, fusion main/#277, C7 ou changement de moteur C4.

Revue indépendante finale `/root/s25_packaging` : **positive, aucun blocage** ; détail dans `PEER-REVIEW.md`. Aucune suite supplémentaire exécutée par le reviewer.

## Limites

Les faits des tests sont synthétiques mais traversent le vrai dépôt, C3/C4, hôte et UI. Le second lecteur Room lit la même base disque dans le même processus ; aucune mort de processus, Keystore matériel, appareil Samsung ou qualification native n’est revendiquée. C6 ne conserve toujours aucun PathProject typé tenu durable et ce lot ne livre pas C7.
