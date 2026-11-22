# D20 — les trois parcours UI d’archive Samsung déjà consentie

Ce portage reprend les trois cas `SamsungUpgradeJourneyTest` restés bloqués par
NTFS. Il reste distinct de `NativeSamsungArchiveDurabilityTest` : ce dernier
qualifie le backend et les modèles SDK, sans gestes UI. Ici, `MainActivity`,
les gestes Compose et les propriétaires privés de production sont réels.
`17` désigne le nombre de records synthétiques ; aucune migration de schéma
17 vers 18 n’est revendiquée.

Les cinq sources AndroidTest ont été typées contre les classes et dépendances
AGP réelles de `f8dbd0e20afd862a32ef957ca11b4e3e6a050526`, SDK Samsung officiel
présent. La configuration Debug générée ferme l’admission D20 : ce contrôle
de compilation n’exécute aucun cas Android. Les cinq contrepreuves pures de
sélection/propriétaires/verrou sont distinctes de la qualification appareil.

## Préalables sans initialisation ni réparation

Appliquer intégralement [la mise à jour contrôlée](D20-CONTROLLED-UPGRADE.md)
et la vérification de la **nouvelle paire incluant cette classe**, source et
empreintes publiées. Le manifeste de commandes existant fournit `$Adb`,
`$Device`, `$App`, `$Runner`, `$Listener`, `$Source` et `$D20` ; il ne faut pas
remplacer ses pins par le SHA d’un téléchargement non vérifié.

Les préalables suivants doivent déjà exister dans le seul package D20, user0.
La fixture n’extrait aucune clé et ne crée, importe, exporte ou supprime aucun
alias. Elle ne donne pas de commande pour contourner un préalable absent.

| Propriétaire existant | Préalable observé avant toute fixture |
|---|---|
| Journal principal | `databases/journal-v2-encrypted.db` non tronqué, `no_backup/journal-key-v1.bin` de 61 octets, alias secret `programme-sport-database-wrap-v1` |
| Index local Santé | `no_backup/health-data-v1.db` non tronqué, `no_backup/health-data-key-v1.bin` de 61 octets, alias secret `programme-sport-health-data-wrap-v1` |
| Archives déjà confirmées | alias secret `programme-sport-samsung-confirmed-v1`, aucune archive étrangère à la fixture exacte |
| Source distante | mode avion actif, Wi-Fi éteint, aucun réseau Internet ; réglages d’automatisation Samsung/Health Connect déjà absents |
| Deux cas lecture | verrou applicatif déjà désactivé |
| Cas retour/verrou | verrou applicatif déjà activé, appareil sécurisé, authentification native Android disponible ; présence opérateur requise |

Un alias absent/non secret donne `D20_SAMSUNG_UPGRADE_REFUSED:OWNER_ALIAS`.
Un propriétaire sans ses fichiers donne `OWNER_FILES`. Un état de verrou
incompatible donne `LOCK_STATE`, une authentification indisponible
`NATIVE_AUTH_UNAVAILABLE`. Conserver le refus ; ne pas installer une fausse
factory, remplacer l’owner, changer les clés, vider D20 ou modifier le verrou
pour obtenir artificiellement un PASS. Le banc doit déclarer cette capacité
manquante si son environnement ne possède pas déjà les propriétaires requis.

Après cette admission, les factories existantes `HealthDataFiles.openExisting`
et `SamsungArchiveFiles.open` utilisent leurs chemins D20 et Android Keystore
réels. L’index doit être vide ou ne contenir que la copie déjà confirmée de la
fixture attendue. Une archive étrangère, un import en attente ou des réglages
d’automatisation arrêtent le cas, sans suppression/réinitialisation.

La seule fixture créée, si absente, est exactement l’archive synthétique déjà
consentie du test host : génération `c` répétée 32 fois, un lot, 17 records
`TEST-0` à `TEST-16`, provenance `test.synthetic`/`TEST-WATCH`/`SYNTHETIC`,
17 séances BIKING de dix minutes depuis le 1 octobre 2026 UTC, contexte
Samsung `RECORD:EXERCISE` du 1 au 2 octobre 2026 UTC. Sa confirmation de
fixture passe par le propriétaire de production existant. L’initialisation
de l’écran effectue ensuite la copie locale déjà autorisée via
`SamsungLegacyDataBridge` ; aucun nouveau consentement Samsung n’est simulé.

## Invocations fermées, une méthode à la fois

Ajouter l’opt-in **propre à ce portage** `nativeD20SamsungUpgradeUiFixture=true`
et un identifiant de reçu inédit de 8 à 64 caractères alphanumériques, tiret
ou underscore. Le choix JUnit réel et l’argument `class` doivent correspondre
exactement. Ni la classe entière, ni un ancien flag Data/Large/Archive ne
permettent ces écritures.

```powershell
$Suite = 'com.programmesport.adaptive.NativeSamsungUpgradeUiTest'
$Method = 'migration17AndImportRemainAvailableAfterActivityRecreation'
$Run = '<identifiant-neuf-8-a-64-caracteres>'
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$Suite#$Method" @D20 -e nativeD20SamsungUpgradeUiFixture true -e nativeSamsungUpgradeUiRun $Run $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
& $Adb @Device shell run-as $App cat "files/native-samsung-upgrade-ui-$Run-$Method.json"
```

Après archivage et vérification du cas précédent, remplacer explicitement
`$Method` et choisir un reçu neuf. Aucun nouveau runner/service n’est ajouté.

| Méthode exacte | Gestes et garanties exercés |
|---|---|
| `migration17AndImportRemainAvailableAfterActivityRecreation` | ouverture/copie locale des 17 records, choix des dates dans le fuseau réel, lecture locale de période, bouton de future lecture activé sans clic, recréation Activity, dates conservées, choix d’une période volontairement vide puis recréation sans retour automatique aux données récentes |
| `completeActivityRelaunchReopensExisting17RecordsAndReader` | fermeture réelle Activity, fermeture puis réouverture du propriétaire SQLCipher existant, nouvelle Activity, un seul import confirmé de 17 records, bouton de lecture activé sans clic, page source identique |
| `confirmedImportDetailSurvivesActualActivityBackgroundAndLock` | ouverture du détail confirmé puis record brut, passage Activity à CREATED puis RESUMED, verrou applicatif réel, authentification Android réelle, détail réouvert au même endroit |

Le troisième cas nécessite **deux** authentifications opérateur via la boîte
Android de production : une au premier lancement, une au retour après le
background. Le test clique seulement « Déverrouiller », puis attend jusqu’à
120 secondes par authentification. Il ne saisit ni ne lit un code, n’appelle
aucun callback/controller et ne modifie pas la préférence du verrou. Une
annulation/absence opérateur n’est pas un PASS. Ne pas capturer l’écran de
protection ni les données brutes.

Chaque résultat doit porter la source, la méthode et l’identifiant attendus,
`run_count=1`, aucun échec/ignoré/skip et `passed=true`. Le reçu propre doit
déclarer `already_consented_archive_ready=true` ; le cas verrou doit montrer
deux `native_authentication_completions`, les autres zéro. Le cas vérifie
17 records exactement, statut CONFIRMED, identité LEGACY_ARCHIVE et provenance
brute identique ; il vérifie aussi les octets chiffrés des archives source,
le journal canonique, les permissions Android, l’accord Santé de l’Assistant,
le réglage du verrou et les réglages d’automatisation inchangés. Les données
de fixture consenties restent en place ; aucune purge ou remise à zéro de
propriétaire n’est effectuée. Un refus de garde n’exécute aucun cleanup.

## Portée et exclusions

La qualification vise la copie **locale déjà consentie**, sa lecture et la
navigation/lifecycle sur de vrais propriétaires chiffrés. Le `HealthDataStore`
local du projet est utilisé ; le `HealthDataStore` du SDK Samsung distant,
`HealthDataService.getStore`, les transports/lecteurs et les comptes ne sont
jamais construits par cette fixture. Aucun bouton d’autorisation, lecture
source ou nouvelle confirmation « Importer et conserver » n’est cliqué.
Ce dernier appelle actuellement `importer()` qui résout le transport SDK :
élargir le cas à ce clic contreviendrait au zéro service distant demandé.
La production et sa relecture des permissions restent inchangées.

Ce portage ne prouve ni lecture Samsung réelle, ni nouveaux grants/révocation,
ni nouvelle confirmation après verrou, ni migration de schéma, ni mort de
processus. Recréer/relancer une Activity n’est jamais présenté comme une mort
de processus. Sans exécution du banc sur une paire vérifiée, ces trois cas
restent **à qualifier sur Android réel**.
