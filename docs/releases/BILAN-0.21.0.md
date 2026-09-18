# Programme Sport — protections des sauvegardes et de la base

Correctif natif du 17 septembre 2026 : le checkpoint final et les consignes exactes de reprise sont décrits dans `HANDOFF.md`, à la racine des sources. Le blocage de validation Android du checkpoint précédent est levé ; les limites physiques et de publication restent distinctes.

Lot interne **0.21.0/code29**, préparé le 17 septembre 2026. Schéma logique16 et pack1.6 conservés. Ce lot traite les deux limites de confidentialité laissées ouvertes par l’audit0.20.1 ; il ne nécessite pas l’envoi d’un petit APK.

## Changements

| Point | Protection intégrée | Limite à connaître |
| --- | --- | --- |
| Sauvegarde complète | Fichier `.psbackup` chiffré avec votre mot de passe ; vérification de l’intégrité, puis aperçu avant remplacement du journal | Sans le mot de passe, la sauvegarde ne peut pas être récupérée. Les anciennes copies JSON ne deviennent pas chiffrées rétroactivement |
| Base locale | SQLCipher et clé aléatoire protégée par Android Keystore ; copie vérifiée de l’historique avant suppression de l’ancien fichier | Une perte définitive de la clé locale nécessite une sauvegarde exploitable et son mot de passe ; aucune base inaccessible n’est effacée automatiquement |
| Correctif de migration | Création explicite du candidat privé avant `ATTACH`, tout en gardant l’ancien journal ouvert sans droit de recréation silencieuse | Le candidat n’est promu qu’après export, contrôles cryptographiques, comparaison logique et synchronisation |
| Export pour tableur | Bouton CSV distinct, explicitement non chiffré, avec confirmation | Un CSV lisible par un tableur reste en clair. Le parcours GPX exporté volontairement reste également lisible |
| Anciens fichiers | Import des JSON existants conservé, mêmes contrôles sémantiques et confirmation | Seuls les nouveaux exports complets utilisent le format protégé |

Le chiffrement est intégré avant la dernière bêta afin de vérifier la migration, la restauration et la continuité des mises à jour. La version déjà installée sur le téléphone ne change pas pendant ce travail.

## Validation

**578 tests applicatifs réussis** : 245 moteur, 66 connecteurs et 267 Android locaux, sans échec, erreur ni test ignoré. Construction complète en vérification stricte, sans filtre de tests. L’analyse Android comporte zéro erreur et trois avertissements non bloquants (deux suggestions UseKtx et un appel parent superflu). Les neuf tests des outils de sécurité et les 22 contrôles de l’APK passent. Les quatre bibliothèques natives SQLCipher du fichier APK correspondent exactement au fournisseur épinglé ; sa licence est présente et l’alignement ZIP sur 16 Kio est correct.

**Validation native terminée :** le nouvel APK d’instrumentation a été installé sur Android 15/API 35. Les 11 scénarios ont d’abord réussi séparément, puis les 11 ont réussi ensemble dans un processus unique (`OK (11 tests)`, zéro échec, erreur ou test ignoré). Sont notamment validés : base neuve réellement chiffrée, réouverture, migration de tout l’historique et du checkpoint, lignes encore dans le WAL, interruption après promotion, clé Keystore absente, clé enveloppée altérée ou manquante, base illisible, schéma incompatible, restauration `.psbackup` avec une nouvelle clé locale et compatibilité UTF-8 du fournisseur Android.

La passe diagnostique antérieure avait obtenu huit succès et trois échecs. Deux provenaient d’un vrai défaut : la connexion de l’ancien journal, ouverte volontairement sans `CREATE_IF_NECESSARY`, ne permettait pas à SQLCipher de créer le fichier attaché. Le candidat est désormais créé explicitement dans le dossier privé avant `ATTACH`, sans autoriser la recréation silencieuse de la source. Le troisième échec appartenait à la fixture WAL : Android 15 exige une requête pour le `PRAGMA` retournant une valeur. Le test impose maintenant WAL et vérifie le résultat par `query`.

Les tests Robolectric restent distincts des tests natifs et ne sont pas comptés deux fois : le total de 578 est applicatif ; les 11 scénarios Android constituent une preuve supplémentaire. L’ancienne tentative arrêtée par `system_server` est conservée sous `previous-incomplete-run/` et n’est pas attribuée rétrospectivement à l’application. Les résultats et journaux finaux sont dans `docs/evidence/encryption-0.21.0/`.

Sources compilées : `788e7a8418c14ca115ef330817ec8eaf0b5ff6a992b463f736639b148c199e0a`. APK contrôlé en interne : `d13a1974c773d622bbac0b5b9a0da8ecb7b3c72e75f48fc8cf3ae262e7cee896`. APK d’instrumentation : `2ce079bf1df0d16a5b0ac9c3b81ab9d1e1909bd089c64345e8708d8ff4dba52a`. Aucun APK transmis.

Le contrôle des dépendances du 17 septembre2026 porte désormais sur **124 coordonnées runtime** : aucun avis connu renvoyé par OSV. Cette recherche ne garantit pas l’absence de vulnérabilité, notamment dans tous les composants natifs embarqués ou dans Android. Les fichiers du nouveau composant SQLCipher sont épinglés par empreinte, et les constructions utilisent la vérification stricte. Aucun ajout de permission, composant Android exporté ou destination réseau applicative.

Les quatre bibliothèques natives SQLCipher fournies présentent des segments ELF alignés sur16Kio. Le contrôle du fichier APK vérifie également son manifeste, sa structure, sa signature et la continuité du certificat essai2. Ce n’est pas une certification Play Protect.

Le dernier échec d’assemblage provenait d’un fichier temporaire de synchronisation disparu dans les sorties Gradle. Une construction complète dans un répertoire isolé a réussi. Un parcours de calibration attend désormais explicitement l’apparition de son aperçu dans le test d’interface ; les assertions fonctionnelles sont conservées. Les contrôles de restauration ont aussi révélé un tri indéterminé pour les éléments de même date : les requêtes du journal et de sa pagination possèdent maintenant un ordre stable, vérifié avant et après restauration.

## Prochaine grande bêta

Les essais seront regroupés avec les autres évolutions : mise à jour sans perte de l’historique réellement installé, création d’une sauvegarde protégée, erreur de mot de passe, restauration sur données d’essai et sur une installation distincte. Garder au préalable une sauvegarde récupérable de l’application actuelle. La recette détaillée figure dans `RECETTE-GROUPEE-0.20.md`, complétée pour 0.21. La réussite sur émulateur lève le blocage natif ; elle ne remplace pas la recette physique du Galaxy.

Aucun test sur le Galaxy physique, verdict Play Protect ou audit de pénétration externe n’est revendiqué. Les copies externes et un téléphone déjà compromis dépassent ces protections. Détails du format, de la migration, des clés et des références officielles : `SECURITE-0.21.0.md`.
