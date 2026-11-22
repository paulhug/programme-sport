# D20 — grande sauvegarde native et arrêt réel du processus

`NativeLargeSportBackupTest` réutilise `LargeSportArchive416`, extraite de la
première méthode du test host `LargeSportBackupRestoreTest`. Les mêmes cinq
événements canoniques (objectif ancien conservé octet pour octet, correction
d'activité, adoption et chemin tenu) accompagnent 411 révisions lourdes, dont
une tombe finale. L'archive JSON réellement écrite dépasse 50 MiB ; le fichier
V1 authentifié ajoute exactement 61 octets. Aucun fichier personnel n'est lu.

La classe n'accepte que D20 et toutes les gardes source/app/test/marqueur de la
[mise à jour contrôlée](D20-CONTROLLED-UPGRADE.md). Ajouter `nativeD20LargeBackupFixture=true` et
`nativeLargeBackupRun=<identifiant-neuf-8-à-64-caractères-alphanumériques-tiret-underscore>`.
Un nouvel identifiant est obligatoire pour un nouveau writer. Un dossier de
run existant n'est jamais supprimé ou réutilisé au démarrage. Aucun argument
ne remplace l'identité compilée. Le flag `nativeD20DataFixture` des petits smoke
ne suffit pas à admettre ce test lourd.

| Méthode exacte dans `com.programmesport.adaptive.NativeLargeSportBackupTest` | Phase | Preuve attendue |
|---|---|---|
| `authenticated416EventsOver50MiBRestoreThroughNativeCipher` | Aucune | Authentification AES-GCM V1, staging privé réel, restauration dans un journal non vide, deux connexions Room/SQLCipher distinctes, retry idempotent, 416 révisions exactes, quatre heads, tombe et chemin tenu conservés |
| `authenticated416EventsSurviveActualHostProcessDeath` | `durabilityPhase=write` puis `read` | Même preuve, writer restant vivant avec connexion ouverte, arrêt hôte D20, nouvelle instrumentation avec PID et instant réel de naissance du processus différents |

Les factories de production `LocalDatabase.open` et `EncryptedDatabase.factory`
ouvrent les vraies connexions SQLCipher et utilisent normalement leur enveloppe
Android Keystore. Comme dans le `NativeDurabilityHarness` existant, seul le
contexte filesystem est enraciné dans
`no_backup/SYNTHETIC-large-backup-<run>/source` et `target`. Aucune méthode
`app.repo.reset`, suppression d'alias, export de clé ou transformation du
journal principal D20 n'est utilisée. Chaque connexion vérifie réellement
`cipher_version`, `cipher_integrity_check`, `integrity_check`, le schéma 18 et
l'absence d'en-tête SQLite clair.

Pour la preuve de processus, réutiliser le helper hôte `run.py::force_stop`
déjà présent, avec le transport `call` et le vecteur `adb` du banc local
**ayant déjà réussi tous les contrôles installés de la mise à jour**. Exemple
de paramètres (ce fragment ne crée pas un runner et ne réalise aucun contrôle
installé à la place du banc) :

```python
selection = "com.programmesport.adaptive.NativeLargeSportBackupTest#authenticated416EventsSurviveActualHostProcessDeath"
extra = ("-e", "nativePlatformFixture", "true",
         "-e", "nativeD20IsolatedFixture", "true",
         "-e", "nativeSourceSha", verified_source,
         "-e", "nativeD20LargeBackupFixture", "true",
         "-e", "nativeLargeBackupRun", fresh_run)
native_run.force_stop(
    adb, call, output, timeout,
    package="com.programmesport.adaptive.d20",
    runner="com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner",
    checkpoint_class=selection,
    ready=f"no_backup/SYNTHETIC-large-backup-{fresh_run}/ready.json",
    result_file="files/native-platform-results.json",
    extra=extra,
    process_receipt=f"files/native-large-backup-{fresh_run}-receipt.json",
)
```

Avant le premier appel ADB, le helper ferme aussi ses paramètres hôte : package
D20, runner et méthode exacts, cinq flags explicites sans doublon, source SHA40,
identifiant et chemins privés concordants. Il vérifie ensuite en lecture seule
que le dossier de run est absent ; sinon il ne lance pas le writer.
Il conserve tout checkpoint de grande sauvegarde préexistant, lance la
méthode exacte en écriture, relève le checkpoint committé du run neuf et son PID encore
vivant, demande `am force-stop` du seul package D20, vérifie l'absence du PID
puis lance la lecture via une seconde instrumentation. Le reader natif exige
un autre PID **et** une naissance de processus postérieure au checkpoint, avant
d'ouvrir le journal. `ActivityScenario.recreate` ne peut pas satisfaire la garde.

Le helper contrôle la sélection JUnit exacte, le PASS réel du reader et la
concordance du reçu natif : source/run/méthode, empreintes de l'archive et du
journal, 416 événements, quatre heads, taille réellement supérieure à 50 MiB,
preuve SQLCipher/authentification/staging/retry, PID et naissance reader
concordants avec le listener. Le writer interrompu ne compte pas comme test
PASS. Un writer terminé avant checkpoint, un timeout, un reader de même PID,
un reçu ancien, incomplet ou sans authentification bloque la qualification.

Après réussite, le reader ferme ses connexions et supprime uniquement le
dossier synthétique de ce run ; le reçu de métadonnées reste dans
`files/native-large-backup-<run>-receipt.json`. Une phase en échec conserve
ses fichiers synthétiques privés pour diagnostic ; aucune réparation/reset
automatique. Les petits scénarios aquatiques/Outdoor restent distincts et ne
sont pas une preuve de sauvegarde supérieure à 50 MiB.
