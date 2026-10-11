# K — reçus I et espace disque du runner

Base après J : `4868afebfee3887a0b1f6906b42b33ecde245d4a`.
[Run I 38161337242](https://github.com/paulhug/programme-sport/actions/runs/38161337242),
job `114534705751`, source `7b274d989ef42dc4eea2d39513cd5840d9c363da`.

## Acquis réellement exécutés

- 25 tests Python du runner, deux boots KVM API34 (53,952 / 50,728 s).
- Build Gradle Android strict réussi : application debug et fixtures instrumentées app-ui/data-local compilées.
- Méthode Robolectric native corrigée : un cas exécuté, zéro échec/erreur/ignoré.
  **40 scènes** restituées pixel pour pixel après retrait des muscles, 38 scènes avec pixels musculaires ajoutés.
  Ce sont deux thèmes × cinq guides × quatre vues, pas 50 scènes.
- Avec les 72 cas verts H, la méthode en échec H est maintenant qualifiée.
  Aucun cas ART, appareil physique ou Galaxy n'est ajouté à ce total hôte.

Après le build, l'émulateur sort immédiatement avec `DISK_SPACE_LOW` + `PANIC_OR_FATAL`.
Phase `EMULATOR_BOOT`, **zéro instrumentation exécutée**. La panne de prérequis est démontrée ;
aucune attribution à l'application ni aux anciennes pannes F non classifiées.
Artifact I `11710264361`, ZIP 80 140 octets, SHA-256 :
`9c385462169c98ab3a2fd57a317b7c8675c47eb9ec6d653e6660bcbd2453bd2a`.
Ses huit JSON sont conservés sans réécriture dans [native-I](native-I/).

## Correction et prochaine preuve

Le [diagnostic Android officiel](https://developer.android.com/studio/run/emulator-troubleshooting)
indique le précontrôle de 5 Go libres. La commande officielle propose
[`-partition-size`](https://developer.android.com/studio/run/emulator-commandline).
Ce sont des sources de prérequis, pas une preuve d'exécution.

Le runner exige désormais **6 Gio** libres avant de lancer l'AVD et consigne les octets disponibles.
La partition de données de la fixture jetable est bornée à 2 048 Mo.
`prepare_disk.py` est limité au runner GitHub hébergé jetable et à son Gradle home explicite :
suppression des caches Gradle et intermédiaires générés de ce run ; conservation des sources,
configuration Gradle, SDK, APK internes et rapports. Refus des liens symboliques directs ou parents.
Si le nettoyage borné ne suffit pas, arrêter avant lancement et publier le reçu ; aucun retry TCG.
Aucune donnée persistée utilisateur ni ancienne sauvegarde touchée.

**30 tests Python hôte exécutés, zéro échec**, dont manque de disque sans lancement,
conservation APK/rapports/sources/config, refus de symlink et absence de faux « ready ».
Trois contrôles CI verts. Pas de preuve KVM/ART locale : SDK/adb/KVM absents.
La campagne suivante ne rejoue pas les tests Robolectric acquis I. Elle compile les mêmes fixtures,
consigne l'espace et tente les cas natifs encore manquants, sous le même délai 35 min.
Rapports seuls, rétention un jour, aucune APK utilisateur, Release, signature, version ou permission nouvelle.

## Retours aux propriétaires

Mistral PR4 : [commentaire 6112054273](https://github.com/paulhug/programme-sport-lab/pull/4#issuecomment-6112054273),
23 violations de raccord reproduites et critères publiés.
Grok PR3 : [commentaire 6112054409](https://github.com/paulhug/programme-sport-lab/pull/3#issuecomment-6112054409),
CE1–4 qualifiés JVM ; façade/index restent candidats.
