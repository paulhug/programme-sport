# N — requalification lab réellement exécutée

[Run 38169115639](https://github.com/paulhug/programme-sport/actions/runs/38169115639), source 658f2841df6a27c029fd7afb2be2b07f70968abc, job114557783517. JDK21 hôte, JVM cible17/JUnit4 ; classes Work compilées sous vérification stricte. Trois tests Python de provenance des JAR verts. Aucun émulateur, instrumentation, physique ou Galaxy.

Grok6a23db1 : **24 JUnit exécutés verts**, zéro échec/ignoré. Les quatre invariants L passent. Les deux nouvelles contre-épreuves échouent : liens préexistants `1.gnx.part` et `manifest.json.tmp`, fichier témoin hors répertoire modifié, résultat Installed. Fixture locale synthétique, aucun fichier personnel/réseau ; exploitabilité Android non déduite. Les anciens défauts L sont corrigés, ces deux nouveaux bloquent l'adoption. [Original](native-N/lab/place.json).

Mistral4fdfc507 : compilation interrompue, **aucun test SPORT N exécuté**. Le banc Work a inclus MultisportContractTest sans le prérequis BrickPrograms candidat (`orderedPhases.phase.step`). Incompatibilité d'assemblage, aucune preuve d'échec métier ni de la branche Mistral dans son propre environnement. [Diagnostic conservé](N-CI-RESULTS.json). O retire cette suite élargie du gate des deux adaptateurs, conserve tous les candidats/tests intacts et réessaie les deux suites avec les 27+11 invariants préparés. Pas de replay des 24 Grok acquis.

Le collecteur sauvegarde désormais aussi un reçu de compilation en échec. Son test hôte de défaillance est exécuté : 1/1 vert. PR3/4 restent brouillons ouverts ; Grok64aaee4 (PMTiles/style/privacy, PlaceIndexStore inchangé), Mistralcbd54a72, Claudea6a2326 revérifiés. Aucune adoption/fusion.
