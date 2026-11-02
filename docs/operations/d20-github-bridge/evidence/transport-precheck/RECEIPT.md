# Reçu borné — transport inactif #349

Base auteur inchangée : `79e8bb2f3e65aec7f7b6dc2ac6f8b5193750efab`.
Les empreintes de la source additionnelle figurent dans `source-sha256.json`.

Commande : `python3 -m unittest discover -s tools/windows-d20 -p 'test_*.py' -v`.
**37 tests distincts verts** : contrat 12, receveur 9, worker 11, hébergé 3,
modèles statiques 2. XML et sortie complète conservés ci-joint.

Commande indépendante : `python3 -m unittest discover -s tools/native-durability -p 'test_local_preflight.py' -v`.
**5/7 verts sur Linux, 1 échec et 1 erreur** : les deux tests CLI de la source
originale atteignent `windows_local_invocation_required` avant leur mock. Aucun
fichier original n'a été ajusté pour les rendre verts. Ce résultat n'est pas une
régression native reproduite ; il borne la réutilisation locale de leur preuve.

PyYAML 6.0.3 parse les deux modèles inactifs ; assertions des gates, événements,
permissions de structure et pins. PowerShell/pwsh n'est pas installé ici : ses
assertions statiques ne prouvent ni syntaxe runtime ni exécution Windows.

Aucun workflow activé, accès PC, outil natif, ADB, build, APK, instrumentation,
secret, token extrait ou runner installé. Les API des tests sont simulées. Le
rapport physique antérieur reste celui transmis par le propriétaire. Les limites
bloquantes sont décrites dans `TRANSPORT-PRECHECK.md`.

Delta final après `71abb353c` : politique hébergée indépendante via variable
JSON bornée passée par env, avec pin exact du commit de contrôle ; aucune variable
créée. Une contre-épreuve supplémentaire vérifie données, taille et exact pin.
**38 distincts verts finaux**, même commande, `transport38.xml/txt` et empreintes
`source-final-sha256.json`. Les 37 verts précédents restent conservés, sans
additionner les relectures. Les refus précédents sont rejoués dans ces 38.

Dernier hunk modèle uniquement : sérialisation du job de publication par clé PR+SHA+scénario, cancel=false, avant dédup commentaire. Les deux tests statiques affectés sont rejoués verts (`python3 -m unittest discover -s tools/windows-d20 -p test_templates.py -v`). Aucune source worker/contrat modifiée après les38.
