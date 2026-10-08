# Revue active Work ↔ Claude — 8 octobre 2026

Base Work distante `9f168bcb922e4715cd2f2f42681fbbedbbdd9ba5` ; lot Android local conservé/restauré puis validé séparément, décrit dans [WORK-PLATFORM-2027](WORK-PLATFORM-2027.md). Claude distant revérifié : **`a6354641e9225fc9033b9c8be5e9d216709b539c`**, branche `claude/v2-specialized-systems`, lecture seule. Son cycle Experience reste incomplet. Aucune écriture sur sa branche, aucun module créatif ajouté au graphe produit Work.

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
