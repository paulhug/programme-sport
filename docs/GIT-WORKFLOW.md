# Workflow Git permanent

## Reprise

Lire `HANDOFF.md`, `CHANGELOG.md`, `DECISIONS.md`, `KNOWN_ISSUES.md` et le cahier V1.9.1 dans `docs/specification/`. Récupérer le distant avec `git fetch origin --tags`, puis examiner le tag stable nommé dans le HANDOFF. Ne pas choisir le dernier commit par sa seule date. Vérifier `git status` avant toute modification ; ne jamais écraser du travail présent.

Après un clone, activer les protections locales (les hooks ne s'activent pas automatiquement) :

```sh
git config core.hooksPath .githooks
git config pull.ff only
git config push.default simple
python3 tools/check_repository.py --history
```

Le contrôle inspecte les blobs de l'index ou de tous les commits accessibles et le contenu des ZIP/DOCX/JAR. Il affiche seulement chemins et règles. Les quatre fixtures fictives admises sont figées par chemin, règle et empreinte dans `tools/secret-test-fixtures.json`. Toute nouvelle détection exige une revue privée ; ne pas élargir aveuglément les exceptions. Une analyse heuristique ne remplace pas la revue des changements, des documents binaires et des nouveaux types de secrets.

## Lots et branches

`main` est le dernier état recommandé. Un lot courant peut utiliser une seule branche `lot/description` lorsqu'il est incomplet ou risqué. Avant grosse migration/refonte, vérifier l'état propre, mettre à jour le HANDOFF, créer un commit validé, un tag `checkpoint-...` et pousser. Pas de multitude de branches.

Après chaque lot cohérent : validation pertinente, revue de `git diff`, mise à jour du changelog/HANDOFF, `git add` des fichiers examinés, contrôle de l'index, commit explicite puis push. Ne pas attendre plusieurs heures pour sauvegarder un travail important ; un checkpoint incomplet est marqué comme tel sur sa branche, jamais présenté comme stable. Fusion seulement après validation. Fin de grosse session : HANDOFF et état distant vérifiés.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
python3 tools/check_repository.py
git diff --cached --stat
git commit -m 'lot: décrire le résultat et sa validation'
git push origin main
```

Pour un lot applicatif, les 26 tests d'outils actuels ne remplacent pas le gate Android complet décrit dans le HANDOFF. Les pushes se font sans `--force`, `--force-with-lease`, `--mirror` ni suppression distante. Les hooks bloquent suppressions, remplacement de tags et push non fast-forward. Les hooks sont un garde-fou local, pas une protection serveur ; ne jamais les contourner. Pas de réécriture de l'historique partagé.

## Bêtas et Releases

Après le gate complet, vérifier l'APK exact, son manifeste, sa signature, ses empreintes, puis créer un tag annoté immuable `v0.xx.x-beta` sur le commit correspondant. Pousser ce commit et ce tag, créer une **prerelease** GitHub et téléverser l'APK original validé et son `SHA256SUMS.txt`. Ne jamais remplacer l'asset d'une version existante ; corriger dans une nouvelle version.

Les bêtas historiques importées ont une exception documentée : signature externalisée dans leurs sources Git et APK original inchangé. Leur manifeste donne les deux références sans revendiquer une reproduction bit à bit. 0.29.1 reste un checkpoint interne ; ne pas le promouvoir automatiquement en bêta utilisateur.

Ne pas envoyer les anciennes archives de sources privées : elles peuvent contenir l'ancienne configuration de signature et des pièces personnelles. Pour les sources Git, utiliser `git archive` du tag audité ; le paquet de fabrication est également contrôlé avant export. Aucun APK/keystore/backup personnel dans Git. Aucun secret GitHub Actions nécessaire à cette mise en place.

## Vérification de synchronisation

Comparer les SHA locaux avec `git ls-remote origin refs/heads/main 'refs/tags/*'`. Vérifier que le tag stable résout le commit attendu et que les assets Release téléchargés gardent leur SHA-256. Dans un nouveau clone, lire les documents racine, activer les hooks et rejouer l'audit d'historique. Documenter toute étape bloquée au lieu de déclarer la synchronisation réussie.

Si le distant est inaccessible, conserver un `git bundle create <chemin-hors-depot>.bundle --all`, vérifier avec `git bundle verify`, puis restaurer avec `git clone <bundle> <nouveau-dossier>`. Ce secours conserve commits et tags mais ne remplace pas une synchronisation GitHub effective.
