# Réception indépendante C5 dans #209 — 29 octobre 2026

**Reçu comme CANDIDATE / NON QUALIFIÉE.** Huit dossiers de recherche, aucun moteur de préparation opérationnel. Aucun sceau, soutien, périmètre ou protocole n’est qualifié par cette réception. C2 reste fermé.

Cible : `codex/integration-experience-190-20261027`, PR #209. Base réellement contrôlée : **70d70d494f3f51ae64fab1155ff69f67597ba556**. Le HEAD final est le commit portant ce reçu, également publié dans la description de #209 ; commande locale : `git log -1 --format=%H -- docs/evidence/c5-reception-20261029/RECEPTION.md`. Les empreintes des entrées effectivement vérifiées figurent dans les JSON joints ; aucun SHA de futur commit n’est prétendu connu avant sa création.

## Sources vérifiées avant réception et avant checkpoint

| Source | SHA exact | Traitement |
| --- | --- | --- |
| #227, historique C5 | 858c50b799e23fa30b7050e6c123ef83965a5b28 | Documents historiques conservés, fiches remplacées par corrections #236 |
| #236, C5 consolidé | 64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3 | Réception sélective documentaire ; trois commits au-dessus de #227, 149 fichiers dans le delta |
| #230, 19 archétypes | f15076f22c700d32da5782c390b7e544d49e4bab | Instantané épinglé candidat ; registre complet non reçu |
| #237, correctif d’archétypes | e2c318a620a2d53f94dda195d1e9818cfa9a996f | Trois fichiers examinés, **non reçus**, attente Claude ; aucun réépinglage |
| #235, convergence C1 | 02a564a877c1bf650bccaf195a3b42562f21d14b | Déjà reçu ; corpus/outils de #209 préservés, pas de nouvelle migration |
| #226, C0 M1–M6 | 4b9a99442e4a4a98406ca097a882d9b85ac0419f | Déjà reçu ; toutes les propositions C0 restent identiques |
| Claude | 9e118f188d91b67e30a3d5c1f2bf785ef6e720ca | Direction D-01…D-07 et relais CW-UX27-011/012 relus, aucune nouvelle décision inventée |

Les mêmes HEAD distants ont été constatés aux deux contrôles. [Sortie distante](REMOTE-HEADS.txt), [delta empilé exact](STACK-DELTA.json), [provenance d’instantané](../../../tools/assistant-bench/corpus/chemin-c5-preuves/snapshot/PROVENANCE.json).

## Fichiers reçus, adaptés et laissés candidats

**159 fichiers source reçus**, dont **151 à l’octet près** et **huit adaptés** ; inventaire exhaustif avec empreinte source et empreinte reçue : [RECEIVED-FILES.json](RECEIVED-FILES.json). Cela comprend les neuf preuves historiques #227, les 30 documents/registres C5 courants, les 19 preuves #236 et l’outillage/fixtures/instantanés C5. Aucun ancien commit Android ou C0/C1 repris.

Huit fichiers adaptés :

- `docs/chemin/c5/README.md` : statut candidat explicite, lien du plan réparé, statut de la forme C0 distingué des périmètres PROPOSED.
- `docs/chemin/c5/SYNTHESIS_UNREVIEWED.md` : synthèse #227 conservée mais marquée historique, supersédée par le dossier corrigé.
- `docs/chemin/c5/preuves/README.md` : dossier candidat non qualifié ; correction du raccourci « C0 non approuvée ».
- `methods/body-composition-training.md`, `preuves/methods.json`, `preuves/references.json` : l’absence de différence statistiquement significative n’est plus présentée comme une équivalence démontrée ; populations et limites préservées.
- `methods/static-dry-apnea.md`, `methods/high-expenditure-conditioning.md`, ainsi que `preuves/references.json` déjà compté : trois titres bibliographiques abrégés rétablis exactement selon NCBI (Pernett, Rappelt, Gutiérrez-Hellín).

Ajouts de réception : `review_reception.py`, `test_reception.py`, le présent dossier, `C5-RECEPTION-CONTEXT.json`, garde C0 de non-modification et préfixe HANDOFF. Le rapport C0 est régénéré uniquement pour ses nouvelles empreintes de contrôle ; couverture inchangée **0 / 22 / 20**.

**Aucun fichier du delta #237 reçu.** [Trois fichiers, SHA-256 et raisons](237-NON-RECEIVED.json). La revue confirme qu’il propose la séparation des éditions marathon, deux sources Diagonale, la distinction flexion/abduction et un avertissement sur `row`. Elle ne vaut pas adoption. Les cinq tests de #237 ne sont pas revendiqués exécutés. Aucun changement de #230, de C0, de modalité ni de décision de Claude.

## Contrôle sémantique et scientifique

- `semantics.py` conserve une facette absente comme inconnue. Une contradiction explicite est incompatible ; une information manquante ne devient pas une correspondance exacte. Le classement à trois classes reste un outil documentaire candidat.
- `build_matrix.py` conserve les 171 liens C1, 29 liens d’archétypes, 17 liens de périmètres, neuf renvois P et 15 liens de protocoles avec classes et raisons. Les liens exacts ont leurs raisons calculables (aucune réserve = OK), les autres gardent leurs codes et textes. Les listes historiques ne contiennent que les liens documentaires exacts. Aucun de ces liens ne décide d’une couverture M4/M6.
- 11 rattachements explicites protocole/capacité/facettes/conditions contrôlés ; aucun protocole recopié indistinctement sur une méthode entière. Seuls deux liens de protocole sont sémantiquement exacts : SLR de **flexion** et temps sec supervisé ; **aucun des deux n’est un protocole qualifié pour l’app**.
- `c5m-02` : aucun SLR de flexion admis pour l’abduction. `c5m-11` : 0 exacte / 0 candidate / 11 incompatibles côté C1 ; aucune conversion d’une facette absente en `modality=hyrox`.
- **12 lignes AUCUN_PROTOCOLE_VALIDE** avec raison explicite. **Huit UNKNOWN**, toutes avec valeur nulle, mêmes identifiants.
- Les instantanés #236 restent **strictement identiques** aux octets reçus et régénérables depuis #226/#230/#235. Les données C0/C1 utilisées correspondent aux vrais catalogues reçus dans #209. Les outils C1 propres à #209, y compris leurs corrections indépendantes, restent inchangés depuis 70d70d49.
- Limite découverte : le snapshot abrégé #236 ne projette pas `population_limits_fr` ni les limitations générales de M4. Nous conservons les pins au lieu de réécrire ce snapshot : [ACTUAL-CATALOGUE-CONTROL.json](ACTUAL-CATALOGUE-CONTROL.json) rattache à chacun des 17 liens l’objet C0 courant **complet**, avec limites, conditions et protocoles associés/qualifiés distincts. Une condition inconnue ne vaut jamais permission universelle.

[Revue scientifique par domaine](SCIENTIFIC-REVIEW.md) : populations, modèles expérimentaux, résultats principaux et conclusions non démontrées. La revue distingue mesure, efficacité, transfert et sécurité. Le contenu est recevable comme recherche bornée, pas comme huit méthodes utilisables par le moteur. Les 26 notices conservent leurs statuts historiques : VERIFIED 5, PARTIAL 14, UNVERIFIED 2, ERREUR 5 (après correction : VERIFIED 3, PARTIAL 2). Les cinq corrections d’origine sont vérifiables ; les trois titres supplémentaires sont corrigés sans changer les résultats. [Contrôle bibliographique](BIBLIOGRAPHIC-CONTROL.json).

Les 17 fichiers déclarés versionnés dans l’inventaire #236 sont tous présents avec empreintes conformes. Les **45 bruts explicitement non versionnés** restent indisponibles ; leurs SHA historiques seuls ne prouvent pas une nouvelle consultation. Les limites d’accès web et les lectures limitées aux résumés sont détaillées dans la revue scientifique. Aucun sceau préenregistré, aucune dose active ni qualification nouvelle ajouté.

## Validations réellement exécutées sur cette réception

| Contrôle | Résultat effectif |
| --- | --- |
| C5 source `test_c5_preuves.py` | **24 tests**, 0 échec/erreur/ignoré, reproduits avant puis après corrections éditoriales |
| Fixtures négatives C5 | **74 sous-cas**, tous rejetés avec le code attendu, détail [74-NEGATIVE-FIXTURES.json](74-NEGATIVE-FIXTURES.json) ; inclus dans les 24 tests, pas 74 tests unitaires supplémentaires |
| Garde de réception C5 | **2 tests**, 0 échec/erreur/ignoré, six chemins adverses runtime/build/C0/C1 |
| C0 Python | **73 tests**, 0 échec/erreur/ignoré |
| C1 formats réels | **12 tests**, 0 échec/erreur/ignoré |
| C1 contrats | **8 tests**, 0 échec/erreur/ignoré ; preuves M6 fictives/cible/role conservatrices |
| JVM structurel C1 | **1 test**, 0 échec/erreur/ignoré ; JDK17, Gradle9.6, vérification stricte des dépendances |
| Sceaux synthétiques | **35/35** inchangés ; sept divergences historiques toujours reproduites, aucune dans le banc reçu |
| Rejeu C1 sur C0 réellement reçu | 200 ambitions **HORS_CHAMP**, 40 adverses conservés ; ne prouve aucun C2 |
| Contrôles reproductibles C0/C1/M6 | `report.py --check`, `review_c1.py --check`, `audit_m6.py --check` réussis ; cinq soutiens PROXY, 12 preuves nommées toujours distinctes de l’admission |
| C5 générateurs et catalogue actuel | snapshots `--check`, `--verify-pins`, matrice `--check`, résumé `--check`, `review_reception.py --check` réussis |
| Validateur C5 réel | **0 erreur, 1 avertissement** : rowing/modalité `row`, CL-06 en attente |

[Validation structurée, arbres runtime, cas JUnit et empreintes](VALIDATION.json). Sorties brutes conservées dans ce dossier. Les tests hôte modifiés ou ajoutés n’affectent pas la prescription. Les autres tests Kotlin éventuellement compilés/cachés ne sont pas déclarés exécutés. Aucun test Gradle C5 n’existe ni n’est inventé.

## Non-régression et frontières

Tous les fichiers suivis sous `src/main` sont identiques à **70d70d49** (arbres Git dans VALIDATION.json). Aucun fichier de production, ressource Android, dépendance/build runtime, manifeste, permission, signature, clé, chiffrement, schéma ou format de sauvegarde ne change. La garde compare aussi le worktree et les fichiers non suivis, et refuse un changement de C0/C1 déjà reçu sous couvert de C5.

Prescription, entraînement, Santé, P4, Copilote/clavier, sauvegarde et Android conservent donc leur code et ressources exacts. Leurs campagnes antérieures gardent leur propre SHA : aucune nouvelle preuve native, Galaxy/SQLCipher ou TalkBack revendiquée ; aucune ancienne campagne répétée ou réattribuée, aucune APK créée. Les limites physiques et de sécurité déjà documentées dans les reçus précédents restent ouvertes ; pas de nouveau risque d’accès ou de compatibilité runtime introduit par ce lot documentaire.

C0 est documentaire : **runtime_enabled=false, dispatch_enabled=false, adaptateurs NOT_IMPLEMENTED**. Les **47 périmètres et l’unique relation restent PROPOSED**, les cinq soutiens rétrogradés restent PROXY et `technical_qualifications` reste vide. Pas d’exigence C1 migrée, pas de nouveau programme préfabriqué, pas d’activation des méthodes C5, pas d’interface Ambition, **C2 fermé**. Branches Claude/GrokBot inchangées, aucune fusion main.

## Décisions à transmettre à Claude, sans les trancher

1. **M4/C1 toujours ouverts** : approuver, subdiviser ou refuser les 47 périmètres et leur relation candidate ; les questions de terrain, distances et rattachement run-on-demand du reçu M6 restent inchangées.
2. **C5-D-01/07** : quelle règle d’admission scientifique et quelle portée donner à la classification documentaire à trois classes ? Une référence PARTIAL et une correspondance exacte ne suffisent pas à valider une méthode personnelle.
3. **C5-D-02/03/04/08** : cadre d’encadrement/plafond de l’apnée, protocole HRR, recherche d’abduction et choix pour les 12 lignes sans protocole. Les deux rattachements sémantiques existants restent non qualifiés.
4. **C5-D-05/09/10** : confirmer les rétrogradations Tabata/piscine et décider du maintien de c5m-11 comme recherche, sans cible HYROX/Top 100 inventée.
5. **C5-D-06/11, CL-06** : relire #237 séparément, décider de `modality=row` et d’un éventuel réépinglage #230. Aucun de ces arbitrages n’est appliqué ici. Un accord d’ouverture C2 reste une décision explicite distincte.

## Reproduction

Depuis la racine du dépôt, objets Git épinglés présents (sinon les contrôles de pins échouent explicitement ; récupérer les HEAD de PR correspondants, sans écrire sur leurs branches) :

```bash
python3 tools/assistant-bench/corpus/chemin-c5-preuves/build_snapshots.py --check
python3 tools/assistant-bench/corpus/chemin-c5-preuves/build_snapshots.py --verify-pins
python3 tools/assistant-bench/corpus/chemin-c5-preuves/build_matrix.py --check
python3 tools/assistant-bench/corpus/chemin-c5-preuves/build_summary.py --check
python3 tools/assistant-bench/corpus/chemin-c5-preuves/validate_c5_preuves.py
python3 tools/assistant-bench/corpus/chemin-c5-preuves/test_c5_preuves.py
python3 tools/assistant-bench/corpus/chemin-c5-preuves/test_reception.py
python3 tools/assistant-bench/corpus/chemin-c5-preuves/review_reception.py --check
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0 -p 'test_*.py'
python3 tools/le_chemin_c0/review_c1.py --check
python3 tools/le_chemin_c0/audit_m6.py --check
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/validate_alignment.py
python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/test_c0_alignment.py
python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/test_reception_contract.py
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test --report /tmp/c1-selftest.json
python3 tools/assistant-bench/corpus/chemin-c1/replay.py /tmp/c1-replay
./gradlew :engine-core:test --tests '*CheminC1CorpusReplayTest' \
  --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
```

Dans cet environnement, Gradle 9.6 déjà installé a exécuté la dernière commande avec JAVA_HOME=/workspace/sport-toolchain/java17 et GRADLE_USER_HOME=/workspace/sport-build/gradle-home. Aucun SDK Android ou artefact utilisateur n’est requis pour ce seul test JVM.
