# Reprise Codex de la PR #99 après qualification Grok

18 octobre 2026. Branche exclusive `codex/integration-sport51-g51-lcl24-20261018`, parent `7437b300df4957a91216aeeade460cc209bf4dd8`. La PR #99 identifie le SHA publié à qualifier. Aucun push sur Work/Grok/Claude/Mistral/Samsung, aucune fusion, APK, version ou signature.

## Mandat et résultat produit

Reprendre les corrections démontrées de la PR #100, lever le blocage `swim_freestyle` sans inventer de revue graphique, puis faire qualifier le nouveau SHA par Grok Bot via GitHub. La reprise ne recommence aucun raccord Sport 51, G51 ou L-CL-24.

**Transfert sélectif de Grok.** Les quinze fichiers inventoriés dans `transfert-grok.json` sont identiques, modes compris, à `705ce5992f8d475bdbfa33fd902d46f8705c7ede`. Ce HEAD ajoute au checkpoint demandé `85aca1682dd29baf9d3f8e79cc1f0de6eac1d264` uniquement un ajustement de test à l'ouverture du panneau Trace GPS et ses preuves. Code repris : quatre imports `OutdoorUse`, publication de restauration sans lien physique sous SELinux et moniteur commun par racine (GK-I-01), refus avant demande de service de premier plan sans permission (GK-I-02), tests JVM/instrumentés et banc correspondant. L'exception de phrase synthétique du pre-push est reprise à empreinte et chemin exacts ; aucune règle de détection n'est supprimée.

**Couverture du catalogue sans modifier le snapshot.** Le nouveau `IllustrationCoverage2027` et la ressource `unillustrated-exercises-2027.json` distinguent : revue historique, absence d'image explicitement déclarée, oubli de déclaration. Une déclaration contient uniquement une justification et une référence catalogue : aucun verdict, aucune date de revue, aucun moyen d'accorder une image. Elle ne peut remplacer une entrée historique. Un nouvel exercice oublié reste sans image à l'exécution et fait échouer l'audit. Les déclarations orphelines, vides, superposées ou rattachées au mauvais snapshot sont refusées.

`swim_freestyle` reste dans le catalogue et sa fiche réelle affiche l'absence d'illustration et les textes existants de préparation/exécution. Les aperçus restent neutres, la 3D et les contrôles d'animation ne peuvent lui attribuer une image. Le message ne prétend pas qu'une illustration de natation a été revue puis retirée.

**Snapshot préservé.** Les 201 entrées historiques restent exactement **80 AUTHORED, 5 GUIDE, 40 LEGACY, 76 NONE**, dont les **44 nouvelles admissions Claude**. Les 63 fichiers de production verrouillés à `0cbe3338919956a701578fea3e5f07c14a7035e1` sont inchangés. Le catalogue courant compte 202 exercices : les 201 historiques et une déclaration séparée sans image. Aucun fichier de pose ou verrou de rendu n'a été régénéré.

Les fichiers modifiés sont visibles dans le diff de la PR. En plus des quinze transferts, les changements propres portent sur : `IllustrationCoverage2027` et son JSON, les tests de couverture et du registre, `ExerciseIllustration2027`, `ExerciseDetails`, le parcours Compose de la fiche, les deux outils Python et le script de qualification.

## Vérifications réellement exécutées ici

- `python tools/check_lcl24_admission.py` : succès, identité des 63 fichiers et admissions intactes (`admission.txt`).
- `python tools/check_illustration_coverage.py` : succès, 202 exercices/201 entrées/une déclaration sans image (`coverage.txt`).
- `python -m unittest discover -s tools -p test_illustration_coverage.py` : **7 tests exécutés, 7 réussis** (`python-tests.txt`). Contre-épreuves : oubli, suppression d'une entrée historique, superposition, faux verdict/date, motif vide, déclaration orpheline/mauvais snapshot.
- `python tools/check_ci_supply_chain.py` et `python tools/check_workflow_refs.py` : succès, 13 workflows existants ; aucun changement CI.
- `bash -n tools/qualify_codex_pr99.sh`, `bash -n tools/grok-instrumented/avd.sh` et analyse syntaxique Python du banc Grok : succès de syntaxe uniquement, **pas d'exécution du banc**.
- Contrôle des empreintes Git et des modes des quinze transferts : succès (`transfert-verification.json`).
- Analyse ciblée des fichiers changés avec `scan_content/allowed_fixtures` du contrôleur du dépôt : aucun constat ; cela ne remplace pas un audit complet de l'historique.
- `git diff --check` et `git diff --cached --check` : succès, nouveaux fichiers inclus.

**Aucun nouvel essai Maven/Gradle ici.** La politique de l'environnement reste limitée à `corretto.aws`. Conformément à la reprise demandée, aucune tentative répétée de téléchargement, modification de version/checksum ou contournement de la vérification stricte.

## Ce que prouvent les résultats de Grok

- La passe 2, consignée dans la PR #100 au commit `81621b246aad427d8ecb43d9c6cb01aeb8bb43d3`, rapporte **87 réussites sur 89**, avec les deux échecs identifiés sur `swim_freestyle`. Son parent de code est `acf41e936bccf73243e38e488544f0bfaeb0bbf3` ; le commit de résultats ne change que les preuves. [Rapport](https://github.com/paulhug/programme-sport/blob/81621b246aad427d8ecb43d9c6cb01aeb8bb43d3/docs/evidence/grok/qualif-codex-pr99/run2/RESUME.txt).
- La passe après transfert, consignée dans `705ce5992f8d475bdbfa33fd902d46f8705c7ede`, rapporte **41 tests Outdoor réussis** et le message de commit indique la compilation `androidTest`. [Rapport](https://github.com/paulhug/programme-sport/blob/705ce5992f8d475bdbfa33fd902d46f8705c7ede/docs/evidence/grok/qualif-codex-pr99/run3-transfert/RESUME.txt).
- Ces rapports sont des preuves **amont** attribuées à leur état source et à leur auteur. Les résumés/XML consultés ne contiennent pas de fichier autonome attestant le SHA du checkout d'exécution. Ils ne constituent en aucun cas une qualification du futur HEAD Codex, ni une validation Galaxy.

## Qualification encore nécessaire et relais explicite

Grok Bot dispose de l'environnement opérationnel ; le propriétaire a confirmé GitHub comme relais. À exécuter **sur le SHA exact publié dans la PR #99**, dans un checkout propre :

```sh
bash tools/qualify_codex_pr99.sh <SHA_COMPLET_DU_HEAD_CODEX>
```

Le script refuse un mauvais checkout ou des modifications suivies, conserve la vérification stricte et n'appelle aucune tâche `assemble`, installation ou signature. Il exécute les cinq lots ciblés c1–c5 : moteur Sport/G51, registre/rendu/couverture, transport de variantes, compilation Android principale/tests JVM/tests instrumentés, puis parcours Compose et régressions GK-I-01/02. Il dépose le SHA effectivement exécuté et les journaux dans `build/reports/codex-pr99/<SHA>/`. Arrêt au premier échec démontré, pour correction ciblée ; aucune répétition générale.

Les **cinq nouveaux tests Kotlin** de `IllustrationCoverage2027Test` et le nouveau parcours de la fiche de natation sont **écrits, non compilés et non exécutés ici**. Les deux anciennes assertions incohérentes ne sont pas supprimées : elles vérifient désormais la couverture explicite du catalogue, en plus des décomptes historiques et des contrôles de construction/rendu inchangés. Les tests instrumentés transférés ne sont pas exécutés par cette reprise ; leur compilation reste distincte d'une exécution Android. Ne pas lancer le banc qui construit/installe des APK sans nouvelle autorisation.

## État et suite

Prêt à qualifier : correctif publié et revue graphique historique préservée. **Pas encore intégrable :** compilation et tests du nouveau HEAD attendus. La PR #99 reste en brouillon ; tout échec démontré sera corrigé sur la seule branche Codex. Le transfert présente toujours la limite documentée de publication sous moniteur dans le processus applicatif unique ; un passage futur à plusieurs processus exigerait un autre protocole de coordination.

Après qualification de la convergence : nouvelle branche indépendante pour Sport 52/53 et G52/G53 à partir de l'état qualifié, sans reprise des raccords existants. Les futurs Sport 54/G54 restent exclus. Aucune branche fonctionnelle ne doit présenter comme acquise une qualification encore attendue.

Relais Experience à Claude : vérifier le message « aucune illustration admise » dans la fiche de crawl et les textes visibles ; aucune nouvelle décision d'admission graphique n'est demandée par ce correctif technique. Les nouveaux parcours planning/guidage seront soumis séparément à sa revue Experience.
