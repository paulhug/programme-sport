# D37 — préparation du raccord de pratiques, 2 novembre 2026

Source de départ : candidate `52611e542c00196d7af6bcae24bdc6ec49660a29`.
Décision : D37/CW053, Claude `8f10204d3198dbd44be86f9f6c0814c0d6f9b445`.
Dépendance authentique : PR334 `74368c3039a391b8fcdf7f02f413c0bd7a826555`, reçue par merge local ; ses 26 preuves antérieures ne sont pas recomptées ici.

## Preuves acquises, portée limitée

- 7 transformations pures de sortie facile existante, XML `postpass/TEST-com.programmesport.RunSessionsOnDemandD37Test.xml` : verts. Cadences civiles 7/14 jours, douleur, sol humide/inconnu, fatigue forte, sommeil déjà lu autorisé, J+1 difficile, checklist manquante, aucune dose ajoutée. Les têtes PLANNED restent prises en compte même si elles sont exclues des inputs d’entraînement.
- 3 contre-épreuves de projection, XML `postpass/TEST-com.programmesport.chemin.c5.D37PracticeProjectionTest.xml` : verts. Vrais C2/C3/C4 et P4, journal synthétique : une transformation sur cinq candidates existantes, refus de cinq copies, déclaration absente/expirée/retirée, contexte absent/révoqué et heure modifiée, P4 PLANNED avec cibles identiques.
- Les 7 premières preuves du commit `42252c6dc` sont conservées séparément dans `core-first`. Elles ne s’ajoutent pas aux 10 cas distincts.

Le premier essai des trois cas de projection s’arrêtait sur une fixture « courir de nuit » sans capacité nuit C2. Phrase corrigée en « courir un trail de nuit », sans changement C2. XML rouge et log conservés dans `/tmp/d37-postpass-first-preserved` ; le dernier essai utilise toutes les exigences du vrai projecteur.

Le postpass conserve l’identité, l’enveloppe, la durée et le ledger de la candidate existante. Aucun protocole personnel n’est une condition d’admission ni une capacité. Aucun champ sommeil ni permis n’est sérialisé : seul un SourceRef existant conserve une empreinte opaque du contexte de protection, relu au replay. Sans contexte pour une nouvelle pratique de nuit, refus explicite ; les anciens projets sans pratique gardent le défaut absent.

## Non encore livré à l’utilisateur

Qualification avec le hunk PathMethods déléguant aux nouvelles API, appliqué localement mais propriété de methods : `/tmp/d37-pathmethods-shared.patch`. Son commit authentique reste à recevoir. Le bridge AmbitionProtocols, l’écriture canonique volontaire des conditions et le contexte frais preview/confirmation appartiennent à C3 ; ils restent à recevoir et qualifier. Les formulaires UI sont en préparation, pas encore exécutés ni raccordés. Aucun parcours utilisateur complet, APK, test natif ni lecture Santé n’est revendiqué.

Commandes : `flock /tmp/experience2027-gradle.lock bash /tmp/d37-gradle.sh :engine-core:test --tests ... -Dorg.gradle.jvmargs=-Xmx1536m`, strict, un worker, réseau explicite et contrôle 1,5 GiB libre. Aucun corpus ni suite générale exécuté.
