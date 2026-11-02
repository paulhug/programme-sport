# D37 — préparation du raccord de pratiques, 2 novembre 2026

Source de départ : candidate `52611e542c00196d7af6bcae24bdc6ec49660a29`.
Décision : D37/CW053, Claude `8f10204d3198dbd44be86f9f6c0814c0d6f9b445`.
Dépendance authentique : PR334 `74368c3039a391b8fcdf7f02f413c0bd7a826555`, reçue par merge local ; ses 26 preuves antérieures ne sont pas recomptées ici.

## Preuves acquises, portée limitée

- 7 transformations pures de sortie facile existante, XML `postpass/TEST-com.programmesport.RunSessionsOnDemandD37Test.xml` : verts. Cadences civiles 7/14 jours, douleur, sol humide/inconnu, fatigue forte, sommeil déjà lu autorisé, J+1 difficile, checklist manquante, aucune dose ajoutée. Les têtes PLANNED restent prises en compte même si elles sont exclues des inputs d’entraînement.
- 9 contre-épreuves de projection, XML `postpass/TEST-com.programmesport.chemin.c5.D37PracticeProjectionTest.xml` : verts. Vrais C2/C3/C4 et P4, journal synthétique : une transformation sur cinq candidates existantes, refus de cinq copies, déclaration absente/expirée/retirée, contexte absent/révoqué et heure modifiée, P4 PLANNED avec cibles identiques ; origine et autorisation préexistantes du classifieur ; roundtrip Held sans contexte runtime sérialisé ; horloge réelle de préparation et nouvelle tête metadata sans faux Entry.id ; UNE ambition composite canonique avec choix explicite et replay P4 réel, y compris garde transactionnelle readonly après révocation.
- 18 régressions directement touchées, XML `regression/` : Composer 15 + PrescriptionCritic 3 verts. Pas de nouvelle exécution après les seuls changements spécifiques D37.
- 4 cas UI, XML `ui/` : deux formulaires à 360 dp/200 %, clair/sombre. Aucune case, terrain ni bâtons préconfirmés ; changement de terrain exige reconfirmation ; nouveau contexte efface les choix et invalide l’aperçu ; aucun callback avant geste. Aucun parcours hôte complet revendiqué.
- Les 7 premières preuves du commit `42252c6dc` sont conservées séparément dans `core-first`. Elles ne sont pas recomptées.

Le premier essai des trois cas de projection s’arrêtait sur une fixture « courir de nuit » sans capacité nuit C2. Phrase corrigée en « courir un trail de nuit », sans changement C2. XML rouge et log conservés dans `/tmp/d37-postpass-first-preserved` ; le dernier essai utilise toutes les exigences du vrai projecteur.

Le postpass conserve l’identité, l’enveloppe, la durée et le ledger de la candidate existante. Aucun protocole personnel n’est une condition d’admission ni une capacité. Aucun champ sommeil ni permis n’est sérialisé : seul un SourceRef existant conserve une empreinte opaque du contexte de protection, relu au replay (ni révision privée, ni origine du classifieur ni horodatage sommeil exposés). Sans contexte pour une nouvelle pratique de nuit, refus explicite ; les anciens projets sans pratique gardent le défaut absent.

## Non encore livré à l’utilisateur

Le hunk PathMethods déléguant aux nouvelles API a été authoré par methods en `158fe4fc5`, puis reçu en `225e8b5b2` : SHA256 exact testé `a53912249e6b2f1bc015be6075452ad1efe48c9fdf08963b4515e7c62e93bfec`. Le bridge AmbitionProtocols, l’écriture canonique volontaire des conditions et le contexte frais preview/confirmation appartiennent à C3 ; ils restent à recevoir et qualifier. Aucun parcours utilisateur complet, APK, test natif ni lecture Santé n’est revendiqué.

38 cas distincts acquis : 7 + 9 + 18 + 4, pas les essais intermédiaires. Logs `/tmp/d37-declaration-time-frozen.log`, `/tmp/d37-postpass-final-core-first-preserved` et `/tmp/d37-ui-first.log`. L’essai 23 cas avait une erreur de test (SourceRef n’a volontairement aucun serializer direct), corrigée en vérifications de métadonnées ; les 18 régressions vertes sont réutilisées. Un essai ultérieur a échoué à compiler parce que le helper a été modifié pendant la compilation : `/tmp/d37-declaration-time-compile-race-preserved.log`. Les sources core ont ensuite été figées et la seule classe de sept cas a passé.

La validité canonique finit au start_at EXPLICITEMENT choisi dans la vraie review PathPlacement ; elle n’emprunte pas les60s du permis P4. La candidate.startAt reste null. Sans horaire choisi, aucune déclaration n’est fabriquée. Le cas d’expiration utilise un contexte frais, pour ne pas masquer le refus par l’ancienneté d’un autre garde. Un autre cas prouve la validité au-delà de60s jusqu’à l’heure choisie.

Contrat propriétaire proposé : `/tmp/d37-owner-writer-contract.md`. La garde readonly `D37PracticeProjection.replayPlacement` existe et est verte sur vrai projecteur/P4, mais son appel dans la transaction Repository n’est PAS encore reçu. Le prototype app contrôleur/host est en préparation ; trois refus Room sont acquis dans `/tmp/d37-controller-first-preserved`, sans prétendre qualifier une écriture positive. Le cas d’une base descente D35 doit encore être contre-éprouvé : ses identifiants d’étapes exacts peuvent être affectés par le marqueur D37. Aucun claim de P4 descente D35 n’est fait.

Deux cas supplémentaires verts, `markers/TEST-com.programmesport.chemin.c5.D37PracticeMarkersTest.xml` : décodeur readonly des identifiants réellement produits par les deux wrappers, stages fermés/date/ID original préservés et versions/nesting/dates invalides refusés. Total préparatoire40 distincts, sans recomptage. Le premier essai a révélé que le marqueur technique encode aussi le palier ; corrigé avant publication du helper. Aucun format canonique n’est ajouté et aucun marqueur ne prouve un réalisé, une dose ou un niveau. Log final `/tmp/d37-markers-final.log`, premier essai préservé `/tmp/d37-markers-first-preserved`.

La contre-épreuve D35 est désormais réelle : `/tmp/d37-d35-boundary-red` contient2 cas rouges (garde de placement exact de segment et cadence d’une vraie tête PLANNED). Source non activée en convergence tant que le correctif propriétaire et la garde writer ne sont pas reçus. Proposition D35 sans réécriture de faits : `/tmp/d37-d35-compat-proposal.patch`, à authorer par methods avec le décodeur qualifié ; progression/J2 reste distincte de l’espacement.

La frontière pré-P4 est fermée aussi dans le helper : `selection(head,goal,choice)` refuse tout payload/configuration différent de la vraie tête, et `validChoice(requirement,choice)` vérifie l’ID d’exigence, la capacité liée au périmètre et l’absence de facette abandonnée sans créer de sélection autoritaire. Deux cas supplémentaires verts dans la classe9 ; log `/tmp/d37-pre-p4-binding-final.log`. Une erreur de compilation nullable intermodules a été corrigée avant exécution, log préservé `/tmp/d37-canonical-selection-smartcast-preserved.log` (aucun test revendiqué pour cet essai).

Commandes : `flock /tmp/experience2027-gradle.lock bash /tmp/d37-gradle.sh :engine-core:test --tests ... -Dorg.gradle.jvmargs=-Xmx1536m`, strict, un worker, réseau explicite et contrôle 1,5 GiB libre. Aucun corpus ni suite générale exécuté.
