# Work — intégration exclusive, checkpoint U, 12 octobre 2026

Branche exclusive : `chatgpt/samsung-health-android-043` ; [HEAD réel](https://github.com/paulhug/programme-sport/commits/chatgpt/samsung-health-android-043).
Code U : `cb3cb9124aee0dfdcd4f32b741fc04a41e399c4a`. Lire AGENTS et PROJECT-LAWS.
Work garde Android/intégration/qualité ; [registre](docs/WORK-INTEGRATION-REGISTER-20261011.md),
[six transferts proposés](docs/WORK-TRANSFER-PROPOSAL-20261011.md). Aucun grand moteur concurrent.

## Continuité

Dossier local réduit sans .git, pas un checkout complet. Copie de précontrôle P : dix fichiers vérifiés.
K–T récupérés depuis leurs artefacts et sources publiées ; aucune récupération locale inventée.
[Manifestes d'originaux](docs/evidence/resume-2027-20261011/ORIGINAL-ARTIFACTS.json).
Publication différentielle sur arbre GitHub complet, parent réel, lease et force=false ; ne jamais pousser le graphe réduit.
[Passation antérieure intacte](docs/evidence/resume-2027-20261011/handoff-before-U-short.md).

## Acquis et niveaux de preuve

A–F, M et K acquis restent conservés ; pas de replay sans nécessité.
Q source `0d7369e` : compilation stricte, six exécutions Robolectric service SDK34/36 ;
quatre cas ART verts (service, JNI sans poids, recréation, Santé dense), plus lecteur app-ui après force-stop distinct vert.
Deux cartes rouges. [Reçus Q](docs/evidence/resume-2027-20261011/Q-NATIVE-RESULTS.md).

R source `94c155d` : Claude `023b590` raccordé (graphes/états/profondeur),
compilation stricte et 25 exécutions Robolectric vertes, 21 méthodes distinctes.
Retour au même défilement, objectifs inactifs gérables, points Santé exacts à 200 %.
[Reçus R](docs/evidence/resume-2027-20261011/R-CI-RESULTS.md). Aucun Galaxy/TalkBack réel.

T source `f44e381` : révocation produit termine le demandeur SDK, annulation SDK ne lui répond pas ;
six JVM transport verts et fixtures compilées. Zéro ART T : boot refusé pour disque.
[Reçu T](docs/evidence/resume-2027-20261011/T-CI-RESULTS.md).

## Chantier actuel

U configure userdata à 2 Gio, chemin et TMPDIR possédés, seuil de 6 Gio conservé ;
21 Python et trois gardes CI verts. [Justification U](docs/evidence/resume-2027-20261011/U-AVD-DATA.md).
Run [38186049124](https://github.com/paulhug/programme-sport/actions/runs/38186049124) **terminé vert** :
compilation stricte et les deux cartes ART réussies (46,217 s / 39,106 s),
[reçus U](docs/evidence/resume-2027-20261011/U-CI-RESULTS.md). Aucun replay des six JVM T ou cas Q verts.
Les six frontières restantes sont qualifiées sur Q/U, pas un gate unique du dernier HEAD ni du Galaxy.
La consommation disque résiduelle après ART reste non attribuée.

## Laboratoires

S : SPORT `881530f`, 23 JUnit verts et 38 anciens contrôles corrigés ; deux nouveaux digests rouges.
GEO `ebc86ba`, 24 JUnit et anciens invariants/temporaires verts ; .lock crée un fichier extérieur.
[Reçus S](docs/evidence/resume-2027-20261011/S-CI-RESULTS.md).
Retours [Mistral](https://github.com/paulhug/programme-sport-lab/pull/4#issuecomment-6115140265) et
[Grok](https://github.com/paulhug/programme-sport-lab/pull/3#issuecomment-6115140375) publiés.
PR3/4 restent brouillons, moteurs non adoptés.
Claude `023b590` revérifié ; Grok `0a588e9` ajoute des preuves/documentation seulement, sources S inchangées.

## Limites et prochaine action

U est lu et archivé. Conserver les réussites, vérifier les trois correctifs propriétaires S puis intégrer sélectivement.
Pas de fusion de drafts ni nouveau build utilisateur. Work ne remplace pas les propriétaires des moteurs.
Santé froide 38,567 s, cache validé 0,872 s, corrigée 41,082 s : exactitude éprouvée, performance encore à améliorer.
GPS satellite, GPU/Galaxy/One UI, archives privées, vraie inférence Gemma, TalkBack et SEC-O2 restent ouverts.
Aucune nouvelle rétention GPS ou extension de consentement.

APK utilisateur inchangée : 0.46.0/code56, Run65 `38052466440`, source `eaa99df1581ff53c330272ed6ce73743764cc882`.
Aucune APK utilisateur, Release, Preview/version/signature/clé/poids/permission nouvelle.
Fixtures CI internes, rapports seuls, rétention un jour.
