# D20 — continuité des cinq ambitions après arrêt du processus

## Reprise après le refus source12

Le writer source12 `7450307f2a78dc783652025de4e8be057cbc01ad` a refusé le chemin avant vault,
sauvegarde initiale ou `READY` (PR285, reçu `6607546825`). **Aucun reader de ce run ne peut être lancé.**
Après mise à jour contrôlée vers la paire contenant le correctif, choisir un run neuf et conserver
les flags ci-dessous. Le parent canonique est acquis avant construction du namespace synthétique ;
confinement, refus de symlinks et contrôle absolu/canonique de l'enfant restent stricts.
Les témoins d'anciennes sources ne sont pas supprimés pour faire place au nouveau run.
AppModel1 et Five8 déjà PASS sur source12 ne sont pas des prérequis à rejouer.
Le writer vérifie lui-même l'état vide des propriétaires acquis ; tout refus conserve les données
et appelle un diagnostic ciblé de Work, sans nouveau `pm clear` ni purge manuelle de fichier.
L'accord d'effacement source12, déjà consommé, n'est pas une autorisation récurrente.

## Parcours et commandes

Ce scénario reprend les cinq phrases et les faits de la démonstration D42,
sans ajouter de distance ultra, de fatigue ou de déclaration D41. Il adopte
les cinq chemins par les gestes réels Main/P4, puis vérifie leur persistance
après une vraie mort du processus. Il ne qualifie pas les deux sceaux
Kite/Diagonale encore soumis à Claude : le reçu impose
`d42_seals_qualified=false`.

La paire APK doit contenir `NativeFiveProcessContinuityDeviceTest`. Réussir
d'abord tous les contrôles installés de la
[mise à jour D20 contrôlée](D20-CONTROLLED-UPGRADE.md) : source compilée des deux
APK, signatures, hashes réellement installés, UIDs et marqueur exact
`d20-fixture-v1:SHA`. Aucun argument ne remplace ces identités. L'appareil doit
être en mode avion, Wi-Fi coupé et sans réseau Internet actif.

Le test exige le journal chiffré et les deux alias Android Keystore **déjà présents**
`programme-sport-database-wrap-v1` et `programme-sport-outdoor-journal-v1`.
Il ne crée, n'exporte et ne supprime aucune clé. Le namespace Atelier doit être
absent ou réellement vide : un brouillon, un staging même vide, un fichier
inconnu ou un lien symbolique préexistant font refuser le writer avant mutation.
Avant le premier reset, il sauvegarde le journal et les préférences dans
un checkpoint authentifié, puis le relit. L'AAD lie source, run, UID et usage ;
les fichiers chiffrés ne sont pas réécrits. La présence initiale du namespace
vide est aussi authentifiée. Une absence ou une divergence interdit la mutation.

| Acteur | Sélection exacte |
| --- | --- |
| Writer | `com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest#writeNativeFiveStateBeforeActualProcessDeath` |
| Reader | `com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest#readNativeFiveStateAfterActualProcessDeath` |
| Paquet | `com.programmesport.adaptive.d20` |
| Instrumentation | `com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner` |

Réutiliser le transport `call`, le vecteur `adb` et le helper
`tools/native-durability/run.py::force_stop` du banc ayant vérifié la paire
installée. Le fragment suivant fixe les paramètres ; il ne réalise pas ces
contrôles à la place du banc et n'installe rien :

```python
suite = "com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest"
extra = ("-e", "nativePlatformFixture", "true",
         "-e", "nativeD20IsolatedFixture", "true",
         "-e", "nativeSourceSha", verified_source,
         "-e", "nativeD20FiveContinuityFixture", "true",
         "-e", "nativeFiveContinuityRun", fresh_run)
native_run.force_stop(
    adb, call, output, timeout,
    package="com.programmesport.adaptive.d20",
    runner="com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner",
    checkpoint_class=suite + "#writeNativeFiveStateBeforeActualProcessDeath",
    reader_class=suite + "#readNativeFiveStateAfterActualProcessDeath",
    ready=f"no_backup/SYNTHETIC-five-continuity-{fresh_run}/ready.json",
    result_file="files/native-platform-results.json",
    extra=extra,
    five_process_receipt=f"files/native-five-continuity-{fresh_run}-receipt.json",
)
```

`fresh_run` est neuf, de 8 à 64 caractères alphanumériques, tiret ou underscore.
`verified_source` est le SHA40 minuscule non nul réellement compilé et
installé. Chaque flag apparaît exactement une fois. Le helper fournit les
phases `write` et `read` ; une phase injectée ou une sélection de classe entière
est refusée avant ADB. Les paramètres LargeBackup et Five ne se mélangent pas.

Après chaque adoption, le writer attend la fin des vrais jobs de ce geste,
dont le clear du brouillon et le reçu d'annulation, dans une borne de 30 s.
Le namespace acquis doit être vide au checkpoint. Le writer reste vivant après le commit. Avant tout force-stop, le helper
vérifie le checkpoint admis, son UID, ses hashes de ciphertexts et son PID
encore vivant. Un checkpoint refusé n'autorise aucun force-stop, même dans le
nettoyage d'erreur. Le seul paquet admis pour l'arrêt est D20.

Le reader exige un PID différent **et** une naissance de processus postérieure
au checkpoint. Avant de lancer Main, il compare le journal complet, les
conditions benchmark et les chemins tenus. Pendant ces assertions, aucun
reset, seed ou restore n'est permis. Il constate l'absence de reprise
automatique, puis ouvre explicitement chaque ambition. Après fermeture de
l'Activity seulement, il attend la fin du scope réel capturé pendant sa vie,
réauthentifie la sauvegarde, utilise le vrai clear sur le seul namespace acquis
et restaure sa présence initiale exacte (absent ou vide). Il restaure le journal
initial entier et ses préférences, vérifie leur égalité et retire les seuls
fichiers de ce run.
Cette réouverture concerne les ambitions et leurs chemins tenus ; aucune
séance sportive n'est démarrée et la reprise d'une séance active n'est pas
qualifiée par ce test.

Le reçu vert exige un reader réellement passé, zéro erreur/ignoré, la sélection
exacte, les deux identités de processus concordantes avec le listener,
`journal_exact`, `benchmark_conditions_exact`, `held_paths_exact`,
`explicit_resume_verified`, `zero_reset_during_reader`, `fixture_restored`,
`atelier_draft_owned`, `atelier_draft_namespace_restored`,
`synthetic_files_removed` et `complete` vrais, ainsi que
`automatic_resume_observed=false`. Un writer interrompu ne compte pas comme
test PASS. Une recréation d'Activity, un reçu ancien, un timeout ou une
restauration initiale échouée ne qualifient pas ce parcours.

Validation hôte à la réception : 31 contrôles JVM et 34 contrôles Python,
dont les 18 régressions LargeBackup inchangées ; typage isolé des six sources
natives sur le vrai classpath AGP. La compilation AndroidTest de la source
finale, sa paire signée et l'exécution sur Android restent nécessaires. Aucun
résultat hôte n'est déclaré comme preuve physique.

## Borne de fixture CW068

Les deux fixtures Five n'acquièrent désormais qu'un journal initial VIDE et un catalogue de récupération automatique VIDE, contrôlés avant toute mutation. Un état initial non vide est refusé sans reset pour fabriquer la précondition. Le nettoyage après fermeture restaure cet état vide par reset seul : restore(empty) créerait une nouvelle archive automatique. Aucune archive préexistante n'est supprimée pour admettre un test.

Pour la continuité de processus, le writer lie dans son State chiffré/authentifié l'inventaire des archives qu'il possède (identifiant, date et nombre d'entrées). Le reader compare cet inventaire avant Main puis avant nettoyage ; il n'exige pas aveuglément que son journal courant ou les archives de son writer soient vides. Une archive extérieure apparue depuis le checkpoint refuse le nettoyage. Le retour exact ne revendique pas la préservation d'un journal initial non vide : cet état n'est pas admis par ce banc.
