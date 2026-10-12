# Run49 — diagnostic du premier append et imports partiels

État de travail du 4 octobre 2026. Base exacte `b2f73843c79ac202b40ed836f095a013a4b61d19`.
Mandat : [directive propriétaire intégrale](DIRECTIVE-MEGA-CYCLE-RUN49.md).
Assistant, package, version/code et certificat restent inchangés. Aucun nouveau build signé
ni test Galaxy n’a encore été effectué pour ce correctif.

## Constat physique et limite de preuve

L’autorisation Samsung fonctionne ; l’import est créé, puis immédiatement mis en pause,
0 enregistrement / 0 page, `SOURCE_OR_STORAGE_ERROR`. Le run49 a rendu visible l’ancien import
et sa reprise/annulation mais n’a pas réussi le gros import. HC a présenté un bilan favorable.

Le compteur du run49 était incrémenté **après** `data.append`. Zéro page ne situe donc pas
l’échec avant l’appel SDK. Le catch rabattait requête, réponse, mapping, encodage et SQL sur le
même code. Sans l’état privé du Galaxy, il est impossible d’affirmer rétrospectivement l’étape.
Aucun message brut, UID ni valeur de santé ne doit être demandé à l’utilisateur pour compenser
ce défaut de diagnostic.

## Comparaison effective avec le run44

Source run44 : `79d3443d0c47487a424490664c143535f7f0ab5c`. Comparaison des blobs via GitHub :

| Fichier | SHA Git identique au run44 et au HEAD de départ run49 |
| --- | --- |
| SamsungReadSession.kt, avec SamsungReadPlan | `7e534bb3c8e672652e1f27b98018760deae9d420` |
| SamsungReaders.kt | `c19eddfda5538c9583c9eb33720ca7828c05b8ba` |
| SamsungOtherReaders.kt | `d9b79bca0ec39c19d32c764ff7a93fb077a47344` |
| SamsungRecordMapping.kt | `b0ac854b05aa6a81a20f8bcec6b33e5b326da676` |
| SamsungValues.kt | `63f20d59446954162cf494976a8a1d7748866bff` |

Le lecteur historique preview une requête choisie, valide son encodage, puis conserve une page
après confirmation. L’import global enchaîne les fenêtres de 28 jours et les familles dans
l’ordre de `choice.families`, puis écrit dans SQLCipher. Il n’y a pas de tri TOTAL/Energy Score
avant RECORD. Si la sélection persistée commence par `RECORD:EXERCISE`, c’est bien cette famille
qui est exécutée en premier, sur la première fenêtre ; les dates privées ne sont pas disponibles
ici. Le nouveau marqueur enregistre la première tâche observée avant l’appel et ne prétend pas
reconstruire les appels antérieurs à la mise à jour.

Le déplacement sur Dispatchers.Default n’est pas une cause établie : le contrat officiel du
[HealthDataStore Samsung](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data/-health-data-store/index.html)
autorise les appels depuis plusieurs threads. Ne pas ajouter une dépendance au thread principal.

## Défauts reproduits localement

1. Une première famille renvoie `ERR_UNSUPPORTED_OPERATION` : l’ancien collect s’arrête sans
   lire la seconde famille pourtant autorisée. Contre-test rouge conservé sous
   `docs/evidence/samsung-run50/red/`. Le même test passe avec résultat UNAVAILABLE + suite
   indépendante et bilan partiel.
2. Un record de séance de deux heures / 7 200 échantillons passe dans le lecteur historique.
   Une réponse SDK de huit de ces séances dépasse 8 MiB. Elles sont lues et mappées, mais
   l’encodage/append unique rejette la page ; zéro record/page conservé. Le contre-test échoue
   bien sur `attendu 8, obtenu 0` avant partition. Le test vert garde huit records et plusieurs
   pages locales, avec confirmation de huit nouvelles sources. **Ce défaut existe ; il n’est
   pas présenté comme la cause prouvée du retour physique.**

La partition conserve chaque record entier et les mêmes champs. Elle n’abaisse pas les bornes,
ne modifie pas la requête ou son token et ne fabrique aucun succès vide. Toutes les pages locales
issues de la réponse et le token final sont commis ensemble. Un record individuel hors borne
reste un échec explicite ; les curseurs intermédiaires ne sont jamais reprenables.

## Diagnostic et résultats

Étapes distinctes : préparation, permission, construction, appel SDK, réponse, mapping,
ArchiveLimits, encodage, quota, transaction SQL, chunks, curseur et publication UI.

Codes fermés : SAMSUNG_REQUEST_ERROR, SAMSUNG_SDK_READ_ERROR, SAMSUNG_SDK_RESPONSE_ERROR,
SAMSUNG_MAPPING_ERROR, SAMSUNG_PAGE_VALIDATION_ERROR, SAMSUNG_NOT_AVAILABLE,
SAMSUNG_PERMISSION_REQUIRED/REVOKED/CHECK_ERROR, HEALTH_PAGE_ENCODING_ERROR,
HEALTH_STORAGE_APPEND_ERROR, HEALTH_STORAGE_QUOTA_ERROR et codes d’état/UI.
Les [codes officiels Samsung](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.error/-error-code/index.html)
sont reconnus par liste fermée. Aucun message/cause SDK n’est conservé dans l’erreur rendue.

L’écran local protégé montre première tâche, famille, RECORD/TOTAL/CHANGES/association,
fenêtre/fuseau, méthode SDK, étape, numéro d’élément en cours de conversion si utile, appels
tracés/réponses/pages conservées, puis toutes les tâches paginées. RECORD Energy Score et TOTAL
conservent leur filtre local ; les autres snapshots/Changes utilisent leurs bornes d’Instant.
Les associations anciennes sans fenêtre enregistrée le signalent au lieu d’inventer des dates.

Résultats : PENDING, SUCCESS, EMPTY, MISSING_PERMISSION, UNAVAILABLE, SOURCE_ERROR, LOCAL_ERROR.
Les pannes locales, quotas, pannes globales du service et révocations pendant lecture arrêtent
le run. Les autres tâches restent intactes. Une panne de mapping/validation n’avance jamais le
curseur et ne conserve pas une partie cachée du record. Les erreurs source isolées laissent
continuer les autres tâches. Après reprise, seules les tâches en erreur/incomplètes sont relues.

Un REVIEW peut être partiel. Il propose une reprise et « Conserver cet import partiel », jamais
« import complet ». Sans aucune page, aucune confirmation n’est proposée. Un succès partiel
n’avance pas auto_last et ne déclenche pas de confirmation automatique. Les données déjà
confirmées, les révisions et les runs HC ne sont ni réécrits ni annulés.

## Validation en cours

Premier groupe local : 40 tests passés (9 session historique, 17 readers, 14 nouveaux scénarios).
Deux contre-tests rouges conservés. Le groupe élargi Samsung/HC/SQLite/UI a passé **121 tests**
sans échec ni cas ignoré, dont rollback du groupe de pages, reprise et annulation Samsung avec
HC confirmé intact. Trois rendus natifs 360×640 / police 130 % ont été inspectés (code, tâche,
actions lisibles). Rapport compact : `docs/evidence/samsung-run50/checkpoint-tests.json`.
De petites précisions de libellés ajoutées ensuite seront revérifiées au gate final.
Au checkpoint décrit ci-dessus, aucun succès CI/Galaxy n’était annoncé. Le lot consolidé est
désormais livré dans l’APK signé Run50, source `1e0c66c`, après gate local/CI et audit des octets
(GATE-FINAL-RUN50 et HANDOFF). Le test Galaxy et la cause exacte de la tentative privée restent ouverts.

La recette suivante utilisera une seule sélection complète : lire/reprendre, puis consulter
immédiatement le diagnostic si une tâche échoue. Pas de débogage manuel famille par famille.
