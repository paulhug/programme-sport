# Réception D47 — outil de Root, sans build

`receive-d47.py` ne fait aucune application par défaut. Il reçoit un bundle et une qualification explicites, plus le SHA256 du manifeste revu par Root. Aucun Gradle, réseau, commit, reset, stash, nettoyage ou nouveau framework.

Dry-verify du dernier lot ignfixture26 :

```sh
python3 /workspace/d47-receive-tool/receive-d47.py \
  --bundle /workspace/d47-ready-792-ignfixture \
  --qualification /workspace/qualification-d47-792-ignfixture \
  --manifest-sha256 aa5d80214ac5c71fbd3226a48650f3603d5868374bbf0572375a198f0ee25467
```

Le mode par défaut vérifie le manifeste et les 26 patches dans leur ordre épinglé, les 87 préimages de la centrale par rapport à Git BASE792 (nouveaux chemins obligatoirement absents), les 87 fichiers finaux de l’overlay gelé soumis à qualification, l’état proposé de toutes les 3 183 entrées gelées et les sept contrôles de verrous. La centrale doit être propre et descendante de `792d4d0fced927445af0071383cedd4016de0faa` ; les commits documentaires ultérieurs sont donc admis. Le dry-run ne modifie aucun worktree et n’applique aucun patch, même temporairement : il compare les fichiers proposés à l’overlay déjà préparé pour qualification et au gel exact.

Un reçu distinct est écrit hors centrale sous `reports/`. `preflightVerified=true` ne constitue pas un visa : `actualD47GatePassed` reste faux tant que le collecteur n’a pas fourni la gate positive. La précédente version 21 patches est conservée à titre historique dans `receive-d47.v21.py` ; utiliser uniquement le script courant.

**Application réservée à l’intégrateur Root**, après réception réelle verte : reprendre exactement la commande ci-dessus en ajoutant `--apply`. Aucun agent délégué ne doit l’exécuter. Le script refuse ce mode sans `evidence/SUMMARY.json` vert, sortie OS persistée0, replay1classe/4cas verts, 23classes/92cas retenus (87v23 +5MapLayers runtime2), app96/24classes +core23 (119 au total), compilation native conservée et Lint reçus, manifeste exact et source/fingerprint avant/après inchangés.

Avant la première écriture, les préconditions sont relues. Les patches sont ensuite vérifiés et appliqués séquentiellement dans l’ordre du manifeste. Après application, les 87 hashes, les 3 183 entrées, le périmètre des changements et les sept contrôles de verrous sont revérifiés. Aucun commit n’est créé.

En cas d’exception, le reçu indique les patches achevés et l’erreur ; tout état partiel reste présent pour examen. Aucun retour arrière automatique ne peut effacer du travail. Un répertoire de rapport existant est refusé si `--report-dir` est fourni. Les reçus sont des preuves d’opérations effectuées, pas une qualification physique ou un visa APK/Claude.
