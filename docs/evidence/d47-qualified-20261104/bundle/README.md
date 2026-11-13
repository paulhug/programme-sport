# D47-792-ignfixture — reprise finale limitée prête, non lancée

Base792d4d0fced927445af0071383cedd4016de0faa ; overlay /workspace/d47-overlay-792-ignfixture.
26patches vérifiés avant création ;25anciens puis fixture IGN explicite78144650. Application sans conflit, diff-check réussi,7contrôles des verrous PASS avec snapshot avant patch17. Aucun verrou manuel.
Reçu SHA256 aa5d80214ac5c71fbd3226a48650f3603d5868374bbf0572375a198f0ee25467.
Gel3183entrées :009a3bc9111690831beaa4c042d54c48f9855a70ed993e795bb8f2d792eb6971.

Root lance une seule fois :
`python3 /workspace/qualification-d47-792-ignfixture/run.py`
Après exit.json :
`python3 /workspace/qualification-d47-792-ignfixture/collect.py`

Commande :MapBackgroundPolicyTest seul (4cas) et lintDebug. Aucun autre filtre app, aucun engine:test ni compilation AndroidTest explicitement demandée.

## Réception conservée

Runtime2 clos OS1, sources inchangées ; son collecteur final archive96cas app agrégés dont1échec,0erreur/ignoré, lint réussi zéro erreur. Ses5cas MapLayers passent et sont conservés. Le rouge reste archivé.

3182/3183entrées identiques runtime2→variante26 : seul MapBackgroundPolicyTest change. Production, AndroidTest, builds et verrous inchangés. Les23classes/92cas retenus proviennent de22classes/87cas v23 et5cas MapLayers runtime2. La classe MapBackground est entièrement remplacée ; aucun ancien cas de cette classe, même passant, n’est conservé.

Les23cas core précédents et la compilation native réelle v23 restent conservés par preuves source/build et résultats authentiques. Le nouveau run ne revendique pas avoir exécuté la compilation native.

Le collecteur exige la vraie sortieOS, argv Gradle runtime exact, suite fraîche unique sans échec/erreur/ignoré, lint frais zéro erreur et gel inchangé. Il vérifie24classes app uniques, exactement96cas agrégés, et119cas avec les23core conservés. Champs summary :uniqueHostCases=96app, replayedHostCases=4actuels, retainedAppClassCount=23, aggregateAppClassCount=24, aggregateHostCasesIncludingRetainedCore=119. Les gates complètes sont dans checks.

Scripts Python/shell validés, preuves et pins vérifiés ; aucun Gradle ni changement central par cet agent. Anciens overlays, runners et rouges préservés.
