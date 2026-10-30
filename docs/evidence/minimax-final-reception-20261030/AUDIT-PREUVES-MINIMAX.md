# Confrontation des déclarations aux preuves accessibles

Les cinq fichiers sont archivés sans modification dans `source-minimax-05d982a6/`. Le dossier original déjà reçu par #243 est conservé. `SOURCES.json` fixe leurs empreintes et le HEAD publié ; `SOURCE-AUDIT.json` enregistre les contrôles indépendants.

## Démontré

- HEAD MiniMax publié `05d982a60559ff77b53b3252310e14d265328fe3`, deux commits sur la centrale ; le delta restant depuis `731429d8` est un fichier main, deux tests et quatre documents modifiés/nouveaux.
- Les six SHA-256 et tailles de code/tests de `SHAS.json` correspondent au contenu de `05d982a6`. Il existe donc une traçabilité utile du contenu, même si les suites ne sont pas liées par XML à ce SHA.
- F1 était déjà reçu dans #243 ; les deux fichiers de production et le test d'alternatives sont restés identiques.
- F2 conserve deux conventions différentes voulues : moteur sans zone → UTC ; adaptateur sans zone → zone système. Les nouveaux oracles de cette réception utilisent des attentes civiles explicites et ne relisent pas `TrajectoryBinding.facts`.
- F3 corrige le portrait ordinaire mais laisse disparaître le retour de l'en-tête lazy en vue courte ; trois contre-épreuves rouges indépendantes le montrent.

La mise à jour du test AVENIRS retirait aussi un appel de capture optionnelle, sans nécessité pour remplacer l’ancien tag. L’appel est rétabli en `50fa8099`, sans changer les assertions P6. Le mode export est vérifié séparément ; ce retrait ne constituait pas une suppression de test ou d’assertion métier.

## Déclaré, non vérifiable intégralement

Le total de 2 772 tests des six modules et les sept passes app-ui ne disposent pas de XML individuels ou d'artefacts de campagne attachés dans le delta publié. Les chiffres sont des déclarations, pas des cas indépendamment reçus ici. La réception #243 possède ses propres preuves, conservées séparément ; elles ne prouvent pas la campagne MiniMax complète.

La passe finale app-ui est déclarée à 1 013 cas, un échec et un ignoré ; elle n'est pas verte. Le timeout Gradle serait survenu après les tests, pendant les rapports. Sans leurs résultats complets, nous ne qualifions ni sa terminaison ni la cause de l'ignoré. Aucun nouveau `@Ignore` n'est ajouté par le delta MiniMax ; l'identité du cas ignoré manque dans `TESTS.json`.

La requête GitHub Actions sur la branche MiniMax et la requête des runs associés au dernier commit ne renvoient aucune campagne lors de la lecture. Cela signifie absence de qualification Actions indépendante observable pour ce checkpoint ; pas une preuve que ses exécutions locales n'ont pas eu lieu.

## Incohérences documentaires précises

- `TESTS.json.published_commits` ne contient que `731429d8`. `SHAS.json` décrit le second commit sans son SHA ; les six empreintes de contenu sont néanmoins correctes. Le lien du dernier verdict au checkpoint doit donc être complété par une réception indépendante, sans conclure à une falsification.
- `REPRODUCTION.md` prescrit encore le profil de test 1 400 Mo / 512 Mo / fork 5 et un daemon de 380 Mo. `PERFORMANCE.md` décrit le profil final 800 Mo / 1 000 Mo / fork 2 et daemon 256 Mo. Les commandes de reproduction ne décrivent donc pas la dernière passe.
- La rubrique « Quatre passes » contient six lignes, de 2 à 7. Un paragraphe parle de 101 échecs puis énumère 101 + 5 + 3 + 4 + 1 = 114, tandis que le tableau donne 114 avec une autre répartition/attribution. Sans résultats bruts, aucune de ces répartitions n'est choisie comme vérité.
- La fréquence « une fois sur quatre passes complètes » ne correspond pas aux tableaux : des passes citées sont interrompues avant 1 013 cas. Les conditions et identités exécutées diffèrent ; ce n'est pas un estimateur homogène d'intermittence.
- `failed_classes` est vide malgré un échec annoncé, et le cas ignoré n'est pas nommé. La table de PR omet également le nombre d'ignorés qui apparaît dans les documents.

## Attribution prudente

| Catégorie demandée | Lecture de cette réception |
|---|---|
| Résultat démontré | Sources publiées et empreintes ; F1 déjà reçu ; nouvelles contre-épreuves et campagnes propres dans RECEPTION. |
| Déclaré non vérifiable | Comptes/durées/OOM des campagnes MiniMax sans XML ou journaux bruts accessibles ; neuf heures non reconstituables. |
| Défaut préexistant | Retour générique perdu dans l'en-tête lazy après longue conversation, encore présent en vue courte ; comparaison avec #243 conservée. |
| Défaut introduit | Le bandeau désormais statique peut réduire le transcript sous 24 dp en portrait 200 %/clavier/carte. La référence #243 conserve cette hauteur mais perd son retour après défilement. |
| Défaut du banc | Nos erreurs initiales de fixture (largeur/hauteur hors fenêtre et comparaison Integer/Long) sont archivées comme erreurs de pilote. Notre première instrumentation cherchait aussi le titre enfant de AskContent dans son arbre fusionné ; sa correction et l’échec restent archivés, sans attribution à MiniMax. Les OOM MiniMax sont plausibles mais restent déclarés, sans réattribution au produit. |
| Test intermittent | Le résiduel `exercise-sheet-tier` est déclaré intermittent ; nos observations par condition sont détaillées séparément. Pas d'exonération automatique du produit. |
| Non exécuté | Galaxy physique, TalkBack réel et inférence avec poids réels ; suite app-ui complète de 1 013 cas non rejouée dans cette mission. |
