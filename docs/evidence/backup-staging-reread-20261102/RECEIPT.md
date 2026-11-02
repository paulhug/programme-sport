# Relecture du spool de sauvegarde — correction distincte de #301

Base de publication distante vérifiée : `ba419a7d6d03d90036f4c5cb342b07337005275d`.
Source corrective : `ac8081e292d75d2a8efb368f0219a9c9358a1cae`.
Le buffer 8 192 caractères reçu séparément par #301 est conservé ; cette PR ne le réintroduit pas.

## Cause limitée et contrepreuve

Le run Android précédent avait franchi le décodage initial, les refus d'archives tronquée/corrompue, le rollback déclenché après l'événement 205 et le retour de la première restauration complète. Il avait ensuite atteint le timeout inchangé de 3 600 secondes dans la phase réouverture/idempotence. Les assertions finales restaient absentes. La pile active observée dans cette seconde phase contenait `Entry.serializer.deserialize → StagedEntries.get`.

Le spool précédent sérialisait une Entry complète en JSON, payload rééchappé compris. Chaque get relisait et désérialisait cet ensemble, y compris lors des passes d'index/heads. Le coût est linéaire dans les octets relus, répété sur plusieurs passes ; aucune explosion quadratique n'est démontrée. Les quatre vrais validateurs font **87 get pour 8 événements** dans le petit probe canonique. Toutes ces validations sont conservées.

Le rouge de structure constate **327 947 octets** soumis au décodeur Entry pour un en-tête de **252 caractères** sans payload. Deux autres tests passent. Ce rouge cible le travail inutile ; il n'est pas présenté comme une erreur du format public. Le contrôle indépendant du précédent encodage reproduit les allocations du spool courant avant correction.

## Exactitude avant vitesse

Un premier candidat UTF-8 brut réduisait le travail, mais la contre-épreuve demandée en revue révèle la substitution silencieuse d'une unité UTF-16 isolée : `55296 → 63`. Il n'a jamais été publié comme correctif qualifié. Le contrôle précédent encodeToString/UTF-8 perd aussi cette unité ; ce n'est donc pas une perte exclusive au candidat. Les preuves sont séparées dans `utf8-rejected/`.

La version finale conserve l'en-tête JSON sans payload et le payload séparé, chacun en unités **UTF-16BE privées**, préfixées par leur longueur en octets. Les vues CharBuffer copient en blocs, sans writeChars/readChar par caractère et sans remplacement de charset. Le test vérifie high/low surrogates isolés, escape JSON littéral, BOM, accents, CJK, emoji et NUL. Un vrai RawActivityObservation avec unité isolée est admis par Journal et décodé exactement depuis son JSON échappé avant vérification du spool. Les lectures répétées/aléatoires, append, suppression du fichier temporaire et fermeture idempotente sont aussi vérifiés.

Ce format n'est que celui du fichier privé éphémère existant, jamais rouvert depuis une version précédente du processus. Aucune archive publique, clé, crypto, table, migration, admission, transaction ou politique de restauration/purge ne change. L'entrée UTF-8 reste stricte. Seuls les offsets sont conservés en mémoire ; aucun cache de payload ni liste de documents décodés n'est ajouté. Les bornes existantes ne sont pas relevées.

**Compromis :** le spool privé peut occuper environ deux fois plus d'octets pour un texte ASCII qu'en UTF-8. La mémoire reste limitée à un événement et ses copies temporaires.

## Mesure JVM, sans extrapolation native

Même probe synthétique : 8 événements, 64 relectures, payload UTF-8 de 147 953 octets. Les temps écoulés ne sont pas des assertions de vitesse ni une prédiction Android. L'allocation mesurée est celle du thread JVM, pas un pic de heap.

| Encodage relu | Octets alloués | Temps écoulé |
| --- | ---: | ---: |
| Contrôle indépendant précédent | 73 760 592 | 43,172 ms |
| Spool final sans perte | 44 937 048 | 8,886 ms |

Soit environ 39 % d'allocation en moins dans ce probe. Le nombre de get et les validations restent inchangés.

## Validation ciblée

**7/7 verts**, 0 échec, 0 erreur, 0 ignoré ; BUILD SUCCESSFUL en 59 s :

- StagedEntriesReadTest : 4 tests, suite 0,261 s.
- StreamingBackupTest : 3 tests existants, suite 4,031 s : archive réelle v1 >50 Mio, authentification/corruptions, JSON/UTF-8 invalides, annulation et cleanup.

Commande finale exacte (sous garde disque de 1,5 GiB avant Gradle) :

```sh
flock /tmp/experience2027-gradle.lock bash -c 'available_kib=$(df -Pk /workspace | awk '\''NR==2 {print $4}'\''); if (( available_kib < 1572864 )); then echo INFRA_INSUFFICIENT_SPACE_${available_kib}; exit 70; fi; exec bash /tmp/native-backup-reader-fix-gradle.sh :engine-core:test --tests com.programmesport.StagedEntriesReadTest --tests com.programmesport.StreamingBackupTest'
```

Le wrapper exact est conservé dans ce dossier : Java 17/test 21, Gradle 9.6.0, vérification stricte, un worker. Les XML et logs sont séparés : red initial, UTF-8 rejeté, green final. Seuls les espaces terminaux des logs Gradle sont retirés ; les hashes bruts antérieurs sont conservés dans RAW-LOG-HASHES.txt. Les deux lancements d'infrastructure antérieurs n'ont exécuté aucun test (wildcard IP du sandbox puis marge disque insuffisante) et ne comptent pas dans ces résultats.

Les 7 tests ont tourné avant le changement de base Git depuis `33fef6ec8150903bb2f6d9885ab277caba21e73e`. Le rebase de la seule correction sur ba419 est sans conflit et conserve exactement les deux blobs qualifiés. StagedBackup de base, Journal, InputLimits, BenchmarkEngine, SportJournalValidation et Model sont identiques entre ces deux bases. Aucune nouvelle qualification de l'assemblage Android final n'est revendiquée.

SHA-256 de production : `2bef19246fd947da6845a3b8a6e87d31ac30fd280c28b90011e3532932dd4bf7`.
SHA-256 du test : `88b75c299b83c47c01d3e032d19bb68b44016673e975567fade6724c997b1c17`.

## Réserve physique

**Le round-trip Android volumineux reste INCOMPLET, non qualifié.** La cause exclusive TCG n'est pas prouvée ; l'environnement ne constitue pas une exonération du produit. Aucun troisième essai identique, aucun délai augmenté, aucune donnée personnelle ou intervention AVD dans ce lot. Cette preuve JVM ne clôt ni réouverture/idempotence native, ni égalité finale des événements/références, ni stagingClean, ni UI/Galaxy.
