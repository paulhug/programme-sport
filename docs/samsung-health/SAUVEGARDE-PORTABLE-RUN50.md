# Sauvegarde portable santé — consolidation après run49

Lot livré dans l’APK signé Run50, source `1e0c66c`, après gate local/CI et vérification des octets
(GATE-FINAL-RUN50 et HANDOFF). Aucune validation Galaxy revendiquée. Le journal sportif et
l'archive santé disposent de **deux sauvegardes complémentaires**, explicitement nommées dans
Gestion des données. Ce cycle ne prétend pas réaliser une transaction atomique entre les deux
bases en les remplaçant ensemble. Le mécanisme du journal et ses anciens fichiers restent compatibles.

## Parcours raccordé

Paramètres → Gestion des données → Sauvegarde des sources santé et corrections. Le parcours
existe aussi dans Samsung et Health Connect. Il ouvre le stockage local sans initialiser le SDK
Samsung ni demander une permission HC : un téléphone de remplacement peut restaurer avant
de reconnecter les fournisseurs. La fenêtre est protégée par `HealthWindowPrivacy` ; le mot
de passe utilise le dialogue sécurisé existant, sans SavedState.

Export : phrase choisie par l'utilisateur (12–256 caractères), destination SAF choisie, puis
authentification système. Le fichier effectivement écrit est relu et intégralement vérifié
par une simulation de restauration avant d'annoncer la réussite. Un échec ou une interruption
ne transforme pas un fichier partiel en sauvegarde utilisable annoncée comme terminée.

Restauration : copie privée **chiffrée** du fichier sélectionné, phrase, vérification complète
avec simulation transactionnelle annulée, inventaire/ajouts/conflits, authentification système,
puis ajout transactionnel. La version déjà présente sur le téléphone et ses décisions ont
priorité. Les autres révisions restent consultables dans l'historique source. Un reçu durable
est écrit dans la même transaction ; une panne d'affichage ultérieure ne doit pas annuler
verbalement une restauration déjà validée.

## Contenu et exclusions

| Périmètre | Traitement |
| --- | --- |
| Révisions santé confirmées, champs et provenance | Conservées sans normalisation nouvelle ni troncature |
| Version courante et suppressions explicites | État restauré pour les identités absentes ; versions locales existantes gardées |
| Relations source, décisions personnelles | Conservées ; décisions locales existantes prioritaires en cas de réunion |
| Programmes, objectifs, journal, parcours et préférences inscrites au journal | Sauvegarde générale existante, second fichier nécessaire |
| Imports non confirmés, bilans techniques d'import, curseurs et jetons SDK | Exclus ; un nouveau téléphone reprend les autorisations et lectures fournisseur |
| Auto-sync, permissions, clés Android Keystore | Non transportées et non réactivées par la restauration |
| Audits dérivés, modèles, fonds cartographiques | Exclus de l'archive santé ; reconstruction/réinstallation selon leur mécanisme et licence |

La réussite de la sauvegarde signifie que les données **déjà conservées** ont été archivées.
Elle ne prouve jamais que toutes les familles/périodes Samsung ou HC avaient été lues. Une
restauration porte un libellé dédié dans l'historique ; ce n'est pas un import fournisseur complet.

## Format et protections

`PortableHealthBackup` réutilise `EncryptedBackup` PSBACKUP v1 **sans modifier son algorithme** :
PBKDF2-HMAC-SHA256 600 000 itérations, sels aléatoires indépendants, AES-256-GCM et en-tête
authentifié existants. Aucun chiffrement, KDF, nonce déterministe ou bibliothèque crypto nouveau.
Le conteneur PSHPARTS v1 rassemble des fichiers PSBACKUP indépendants de 8 MiB de clair au plus.
Son manifeste lui-même chiffré/authentifié contient longueur totale, nombre, longueur et SHA-256
du chiffré de chaque partie **dans son ordre**. Suppression, réordonnancement, substitution,
troncature et données ajoutées sont rejetés ; le consommateur doit atteindre la fin validée.

Le flux logique PSHSNAP1 contient un inventaire versionné, les révisions immuables, les têtes
courantes/tombstones, les relations et les commandes personnelles. Il ne contient aucun nom
de chemin à extraire, aucune requête SQL à exécuter et aucune archive ZIP. Les écritures SQL
sont fixes et paramétrées. Les doublons d'identité entrants sont refusés via une table de travail
**dans SQLCipher**, jamais via une base temporaire SQLite potentiellement claire.

La simulation et la restauration vérifient exactement le même flux, dans une transaction unique.
La simulation la termine par rollback. Toute erreur tardive (y compris dernier bloc/fin de fichier),
quota, annulation ou erreur SQL annule toutes les nouvelles pages, révisions, têtes et décisions.
L'import HC en attente, ses réglages locaux et les données confirmées ne sont pas supprimés.
Une répétition n'ajoute pas de pages/révisions déjà connues et ne duplique pas les commandes.

Bornes : 1 200 000 000 octets de flux logique, parties de 8 MiB, manifeste ≤64 KiB,
100 000 pages source, 2 000 000 lignes par grande section, corrections ≤2 000 / 900 000 octets.
Le quota raw existant de 1 GiB continue de s'appliquer aux ajouts. Une limite refuse la sauvegarde
ou la restauration ; elle ne tronque rien. Les données personnelles restent en mémoire bornée
par page/partie et dans SQLCipher ; les seuls fichiers de travail sont chiffrés, dans
`noBackupFilesDir`, avec noms générés et nettoyage sur erreur/relance. Pas de clé Keystore exportée.
Les Strings JVM/IME et un appareil compromis restent des limites ; aucun effacement absolu de
la flash ou du processus n'est promis.

## Essais exécutés

- 8 nouveaux tests de conteneur, avec les 6 tests du chiffrement existant : **14 passent**.
  Deux véritables parties, contenu exact, aléatoire, mauvais secret, manifeste/partie altérés,
  substitution depuis une autre archive valide, troncature, octets ajoutés, consommateur partiel,
  ancien journal et nettoyage après échec source/destination.
- 5 scénarios de magasin portable passent, dont deux bases natives SQLite distinctes : création,
  simulation sans effet, restauration neuve, réouverture, révisions/corrections, tombstone HC,
  absence des consentements/jetons, répétition, conflits avec l'existant, erreur **après staging**,
  quota, erreur de chunk, mauvais secret et interruption du fichier. Les 10 tests existants du
  magasin passent aussi après centralisation du calcul d'identifiant de révision.
- 4 parcours UI 360 × 640 passent : ouverture sans fournisseur, protection de fenêtre,
  inventaire et refus de commit sans authentification système (ces deux parcours à 130 %),
  saisie réelle du mot de passe et recréation sans secret ni reprise silencieuse.
  Le dialogue sécurisé commun a été borné et rendu défilable après reproduction isolée du
  blocage du dialogue précédent sur ce banc ; journal et archive santé réutilisent le correctif.
  Les 4 parcours Gestion des données existants passent. Le sélecteur SAF et l'authentification
  biométrique réels restent à exercer sur appareil ; pas de prétendue recette Galaxy.
- 20 000 records synthétiques sur 4,56 ans : fichier chiffré 16 860 730 octets, export 2 570 ms,
  restauration 4 683 ms sur ce banc JVM/SQLite natif. Annulation après premiers ajouts : aucune
  révision partielle conservée. Réouverture et contenus exacts vérifiés. Heap avant : 266 097 728
  octets ; maximum observé par échantillonnage 10 ms : 385 711 056 octets, fixtures et JVM incluses.
  **Ce n'est ni un pic exact d'allocation ni une mesure SQLCipher/Keystore/Galaxy.** Aucune
  extrapolation de latence ou de RAM à l'archive maximale n'est faite.

Preuves compactes : `docs/evidence/samsung-run50/backup-volume.json` et suites ciblées.
Le gate complet, l'audit APK réel, les contrôles transversaux et la recette physique restent distincts.

## Références primaires consultées le 4 octobre 2026

- [Android — cryptographie](https://developer.android.com/privacy-and-security/cryptography)
- [Android — stockage privé et pratiques de sécurité](https://developer.android.com/privacy-and-security/security-best-practices)
- [Android — noBackupFilesDir](https://developer.android.com/reference/android/content/Context#getNoBackupFilesDir())
- [OWASP MASVS-STORAGE-1](https://mas.owasp.org/MASVS/controls/MASVS-STORAGE-1/)
- [OWASP MASVS-CRYPTO](https://mas.owasp.org/MASVS/06-MASVS-CRYPTO/)

Ces références guident la revue ; elles ne constituent pas une certification MASVS de l'application.
