# CW078 — lecture brute, familles de sport

Postcandidate360724beba80846e8218faf033e9fc95668f2eac. AucunGradle/ADB/éditioncentrale. Ne retarde pas sa construction ni son admission.

Prepared classe les sports dans chaque chapitre mensuel/annuel et dans les records de distance. Lane.of recrée ses ensembles de recherche pour chaqueappel. Le correctif mémorise seulement sportbrut→Lane.of(sportbrut) pendant CETTE préparation. Chaque livre brut recommence ; aucun livre ni historique n'est retourné depuis un cache. Les tris, groupements et inconnus sont conservés.

Profil réel JFR :150livres10k/61mois sansProjection,539échantillons, Lane.ofdans17stacks. Ces stacks sont indicatifs, incluent des phasesJVM et ne constituent pas une fractionCPU garantie. JFRoriginel :/tmp/cw078-c18-raw/before.jfr, empreinteSUMMARY.json. Le JSONdéveloppé5.7MiB a été remplacé par profile-summary.json ; le JFRoriginal restepréservé.

Bancapparié :code courant renommé BaselineChapters sansautrechangement, versioncorrigée dans le mêmeclassloader, égalitécomplète vérifiée. Douzepaires alternées ; HotSpotThreadMXBean mesure ensuite cinqallocations complètes/livre. Dixmilleactivités :médiane53.46→40.99ms et allocations55.10→26.71Mo (environ−51.5%). Les logs contiennent aussi36/2000. Les premièreslectures dans cebanc partagentstartup/JIT et ne sont PASunA/B processcold indépendant.

23identitésJUnitPASS :équivalences/intégration/journallong/projection etun testenrichi29sports/alias/inconnus/duréesinconnues contreReferenceChapters. Le testenrichi a ensuite été recompile/rejoué seul1PASS après retrait de sa dépendance auhelperbaselineextérieur ; c'est la même identité, pas un24etest. Logs:test.log etfinal-test.log.

OnzeJARruntime ont étécopiés et épinglés AVANT leprofil, puisrecontrôlés. Ils restent sous/tmp/cw078-c18-raw/jars, horsoutputsrootmutables. Le déplacementvers/workspaceaéchouéEXDEV ; aucune nouvellecopie19MiB n'aétéfaite pourrespecter la borned'outputs. Sources, commandes, hashes etlogs légers sontdurables ici. Leprofiltemporaire reste≤20MiB ; nepasinventer une archivagedurable desJAR/JFR si/tmpdisparaît.

Le seuil250msS21+ resteOUVERT. Aucun nouveauprofilphysique, FPS ou garantie d'ouverture n'estrevendiqué. Les autres coûtsbruts subsistent ; le patch retire seulement letravail répété établi ici.
