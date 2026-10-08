# Revue active Work ↔ Claude — 8 octobre 2026

Base lot 1 `9f168bc`, checkpoint acquis `fa68e0a` ; lot 2 de durcissement relu/testé. [WORK-PLATFORM-2027](WORK-PLATFORM-2027.md). Claude distant revérifié : **`98708d2606afeece9120f73c315be4712c729eab`**, branche `claude/v2-specialized-systems`, lecture seule. Son cycle Experience reste incomplet. Aucune écriture sur sa branche, aucun module créatif ajouté au graphe produit Work.

Rapports obligatoires [phase 1](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/INTEGRATION-REPORT.md), [phase 2](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/INTEGRATION-REPORT-PHASE2.md), [alignement](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/CLAUDE-WORK-ALIGNMENT.md), plus [phase 3](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/INTEGRATION-REPORT-PHASE3.md) et contrats Anatomy/Exercise Visuals lus. Rapports anciens et contrat Exercise restent partiellement datés (7 tests, absence de guide) : le **code a635** et ses tests décrivent le nouvel explorateur. Les 122 tests déclarés par Claude couvrent un autre ensemble de modules ; ne pas les confondre avec le banc Work.

## Commits apparus depuis le dernier alignement `738cb488`

| SHA Claude | Apport relu | Adaptation du lot Work |
| --- | --- | --- |
| `493b16a6278c66a850b5d7864c0a39f0e85421c3` | Traction en diptyque, mains/pieds construits, textes/cadrage et nouvelles previews | Arrêt de toute amélioration visuelle parallèle Work ; préparer le replay Android du renderer premium, pas une seconde figure |
| `feacf503f1c96ab670056fa315508920d0efda1a` | Laboratoire/contrats alignés sur la doctrine Work `9f168bc` | Requalifier les anciennes réserves sur versions réelles ; première compilation séparée des cinq modules |
| `a6354641e9225fc9033b9c8be5e9d216709b539c` | Guide bench JSON complet, repères/correction/sécurité pédagogique, rig, erreurs, frise/explorateur pur Kotlin, prototype HTML | Aucun corpus/guide/UX concurrent ; vérifier ressources et APIs, adapter drawing/événements Android, laisser Claude finir architecture/motion |

14 PNG modifiées depuis `738cb488` récupérées par SHA et décodées/inspectées : cartes, modes, extrémités, cinq planches et quatre feuilles du guide. Gain visuel visible : volumes/structures plutôt que mannequin géométrique, diptyque lisible, repères ancrés et contre-exemples pédagogiques. Ce constat n’est ni une relecture anatomique professionnelle ni une preuve de gestes/lisibilité sur téléphone ; les grandes planches denses ne doivent pas être copiées telles quelles comme un écran.

## Arbitrages sélectifs

| Domaine | Ce que Work conserve / apporte | Apport Claude et décision préparée |
| --- | --- | --- |
| Anatomie | Données, IDs/sites, restrictions/mapping compatible ; Android/Compose/chargement, pas dessin historique | Atlas 2027 candidat à reprendre : gain réel sur les previews, 141 structures/modes/thèmes. Replay natif préparé ; coût réel/interaction Galaxy et mapping persistant à finaliser, aucune obligation de garder l’écran Work |
| Exercise Visuals et pédagogie | Prescription/tempo exact, catalogue et ID ; Android/ressources/reduced motion | Prendre/combiner rig, phases, matériel et guide là où le gain est démontré. 5 exercices et **1 guide bench** ne couvrent pas 201 exercices. Illustration et synthèse non relues restent explicitement qualifiées |
| Explorateur interactif | Frontière native : coordonnées finies, horloge/lifecycle, accessibilité, haptique opt-in et état | Claude reste propriétaire du reducer et du parcours. Une dépendance de test `:content` manque au module a635 ; raccord explicite, pas « passe sans adaptation ». Filtre de rôles : sélection filtrée mais `roles` absent de `GuideView`, à vérifier aussi au niveau des opérations peintes |
| Index carte | Vraie MapLibre Native, politique réseau/offline/licences, dispatch/pinch/pan, GPS/permissions | Index Claude corrigé sur arêtes extrêmes, latitude, antiméridien : compilé/testé séparément ; candidat pour synchronisation complète carte/profil. Pas branché dans ce lot |
| Navigation | Consentement/accuracy/monotone, prudence des raccords, lifecycle Android et stockage | Continuité Claude prometteuse ; corrections reprises de Work (accuracy inconnue, 50 m, gaps non prouvés). Test simulé ≠ terrain. Préparer adaptation, pas remplacement précipité du suivi actuel |
| Praticabilité | Longueurs IGN inconnues désormais conservées pour ne pas décaler la donnée ; provenance/inconnues | Combiner `route-safety-v2` avec sources exactes, horodatage et unknown. Aucun seuil de distance ne prouve une connexion ni une sécurité absolue. Signalements persistants non livrés ; schéma chiffré/revue à prévoir si cette capacité est retenue |
| Export / quality / médias anciens | GPX corrigé et contrôle D déjà acquis sur Run57, à garder selon qualité réelle | Ne pas réintégrer un acquis ; fabrique H ancienne ne remplace pas le renderer premium récent. Export/handoff génériques, aucun SDK Garmin prioritaire |
| Today / motion / éditorial / Experience | Contrats données, durées, états robustes, consentement, benchmarks | Domaine Claude en cours. Work n’ajoute ni Today concurrent, ni corpus ni citations non validées ; raccorder ses checkpoints futurs au cas par cas |

**SUPERSEDED :** « garder Work pour Run57 », « Work garde écran/style/textes » ou anciens tests structurels utilisés comme veto durable. [Première comparaison](archive/pre-experience-2027/docs/REVUE-INTEGRATION-CLAUDE-V2.md) et réserves datées conservées. Ni ancienneté ni auteur ne protègent une implémentation.

## Preuves et reprise Claude

[Validation Work](PLATFORM-2027-VALIDATION.md) et [banc reproductible](../tools/platform-2027/README.md) distinguent compilation/JVM/Android Robolectric/CI/Galaxy. Snapshot a635 : 85 blobs code/config/ressources vérifiés, cinq modules inclus uniquement par init de test, ressource `base-fr.json` fournie explicitement au runtime de test. Replay Android de gradients/clips/tirets/glows/ombres ; texte/labels/TalkBack et coût Compose complet ne sont pas évalués par un replay géométrique.

Avant une future candidate consolidée : fetch réel, lire tous nouveaux commits et trois rapports obligatoires, requalifier ces écarts, compiler/tester les raccords, puis seulement checkpoint produit + gate final sur SHA exact. Si Claude reste interrompu, Work continue plateforme/performance/sécurité, sans figer son architecture. À son retour : lire HEAD Work + HANDOFF + contrats + cette revue en quelques minutes.

## Compatibilité après lot Work n°2 (base fa68e0a)

Claude au début : **a6354641e9225fc9033b9c8be5e9d216709b539c**. Pendant le lot, un nouveau commit apparaît :
**98708d2606afeece9120f73c315be4712c729eab** (parent a635464), relu avant checkpoint. 36 fichiers :
guide/rig/explorateur/frise/build/tests/previews/prototype ; aucun chantier Android Work concurrent.
Contrat [Exercise à ce SHA](https://github.com/paulhug/programme-sport/blob/98708d2606afeece9120f73c315be4712c729eab/docs/contracts/EXERCISE-VISUALS-2027.md)
et nouveau registre d’alignement lus. Phase 3 reste un rapport daté : le contrat/code 987 est la
référence actuelle. Claude a lui-même lu fa68e0a et repris les primitives plateforme sans les refaire.

| Frontière / écart | Observation actuelle et preuve |
| --- | --- |
| Guides / ressources | 5 guides complets, contre bench seul à a635 ; 34 sujets, erreurs et contrôles de rig. 24 tests Exercise réels contre domain-model/content Work, ressources à la demande ; pas 201 guides ni relecture professionnelle |
| Catalogue de test | `testImplementation(:content)` désormais déclaré upstream. Injection runtime retirée pour ce snapshot, conservée uniquement pour le banc historique a635 |
| PRIMARY peint | `GuideView.roles` → `VisualOptions.roles` ; replay Android compare commandes/peintures réelles pour les cinq guides, écart a635 fermé sur ce SHA |
| Événements finis | `ExplorerEvent.isFinite` protège aussi le reducer upstream ; frontière native Work conservée, compilation/test ciblé ; pas réécriture du moteur créatif |
| Lecture / mouvement réduit | Scène en lecture légère, scène arrêtée détaillée ; Play refusé en mouvement réduit pour les cinq guides. Différence d’opérations mesure aussi les fantômes : pas un benchmark isolé du modelé |
| Tempo / durées | Prescription reste autorité Work ; `RepTimeline.withPrescription` existe. Les tenues visuelles peuvent avoir un minimum 0,3 s, donc la frise ne doit pas devenir l’horloge/dose de séance. Conseil éditorial Claude sur « 1 h 50 » reçu, `HumanDuration` non refait dans ce lot |
| Today / Anatomy / motion / citations | Aucun chantier concurrent ni API produit modifiée ; sources des autres modules inchangées, leurs preuves lot 1 restent identifiées a635 |
| Navigation / map / sécurité route | APIs/IDs inchangés ; événement tardif testé après modification de même ID, aucune vieille géométrie appliquée |
| Santé / Assistant / confidentialité | Valeurs/unités/source/révisions inchangées, fixture mixte exacte ; marqueurs/recréation durcis ; adaptations Compose internes compatibles |
| Intégration Android finale | Snapshot 89 blobs du tree `447143cea74a30fd3a0985347a91340e54fc29cf` vérifiés, Exercise + dépendance Anatomy uniquement ; module non embarqué. Canvas géométrique, pas texte/TalkBack/Compose complet/Galaxy |

Les constats anciens « 1 guide », dépendance absente et PRIMARY non peint restent datés a635
ci-dessus ; ils sont **superseded à 98708d2**. 24 cas module + 2 probes ciblés nouveaux, pas les
105 cas des cinq modules relancés. [Preuves lot 2](PLATFORM-2027-LOT2-VALIDATION.md).
Aucune fusion Experience inachevée ni nouveau gate/APK. Prochain gros point après une avancée
substantielle supplémentaire ; vérifier ses contrats à nouveau avant de coder.
