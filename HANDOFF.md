# Reprise Work — grand cycle Experience 2027, 11 octobre 2026

[HEAD Work réel vérifiable](https://github.com/paulhug/programme-sport/commits/chatgpt/samsung-health-android-043).
Checkpoints publiés : A `94bc84eaefad0cdf9c434fa39b7bdb75205745a8`, B `869792f535775b00339f521e1720ad30c6294e9a`.
C publié : `d79904fce9bbf9d00adc47729e2b35859fd6dbd4`, vrai parent B.
D publié : `f25c2bffa9e4d54aca530a84f069b1f70fa6c458`, vrai parent C.
E publié : `937a4c9b52add15135a428c4f404c48fa714cc18`, vrai parent D.
Reprise du mandat renforcé : lot C basé sur B, préservation du checkout existant et comparaison
de tous ses blobs utiles avec GitHub. Une copie de restauration au chemin tronqué était seule
hors arbre distant ; conservée à part, jamais publiée comme code produit.
Claude repris au lot E : `db8c4859307fbfe487b89141c30ce580cf6cfeef` ; au lot F :
`b804c87c6e44bb2d9f7ff55aaa0c76769b833efd`.
Complément CW-PEDAGOGY-004 raccordé sélectivement au lot E : courbe, coude et préparation
native de Claude conservés ; aucune fusion aveugle.
Mandat : [issue #2, commentaire 6108581566](https://github.com/paulhug/programme-sport/issues/2#issuecomment-6108581566).
[Lot, sources et limites](docs/WORK-CYCLE-2027-20261011.md), [preuves](docs/evidence/work-2027-20261011/README.md).

**Lot C — annulation et fidélité :** préparation Assistant désormais possédée par une tâche
annulable ; fermeture/release interdit un réveil tardif. Identité modèle/fichier liée au protocole
Binder, vérifiée avant JNI et aux réponses/fragments ; provenance du tour conservée malgré une
sélection ultérieure. Aucun poids réel utilisé. Lecture des jours Santé annulable ; cache compact
des statistiques fines avec reçu avant/après, réutilisé YEAR/MONTH sans relecture brute et invalidé
par correction/effacement. Aucune migration ni donnée supprimée pour accélérer.
Compilation Android et instrumentation source Samsung officielle réussie ; 41 cas ciblés puis
74 cas de régression verts (ensembles distincts, aucun gate complet). Deux contre-épreuves de
préparation et deux Santé rouges conservées. [Reçus C](docs/evidence/resume-2027-20261011/README.md).
Archive cinq ans : 3 652 records / 1 095 600 points, deux sources, original exact après réouverture.
Hôte SQLite/Robolectric : première lecture 16,23 s, même période MONTH 0,35 s ; SQLCipher/Galaxy
non mesurés. Premier progrès index ≠ première valeur fine utile ; mémoire relevée aux extrémités,
pas au pic. SDK Samsung compilé, aucune lecture fournisseur réelle attestée.

Candidats lab relus sans adoption : Mistral PR4 `29f5a829`, Grok PR3 `d088dd2a`.
Suite en cours : ownership des imports GPX/interruption, contre-exemples des interfaces lab,
puis banc Android accéléré ciblé si runner légitime avec KVM disponible. Aucun essai TCG répété.

**Lot D — raccord Outdoor :** GPX désormais détenu par RouteController, ancienne lecture et
callback retirés à cancel/invalidate/nouvelle demande ; reprise sauvegardée partage cette primitive.
18 cas contrôleur et 22 cas app Android hôte verts ; défaut initial conservé, nettoyage des fixtures
Main/ViewModel et navigation Compose v2 éprouvés. Sources natives Samsung recompilées.
Lab réel revérifié : Mistral `f1dd5f9676c96c4c280d62cf557e24e05bf75b48`, Grok
`9332f8a2f128aee77e0467efcd9f2e15c00fbd6a`. [Compatibilité et quatre contre-exemples exécutés](docs/evidence/resume-2027-20261011/LAB-INTEGRATION.md).
Sources Mistral compatibles à la compilation, aucun Coach/moteur lab adopté. Banc natif ciblé
préparé sur runner KVM éphémère, archive fine SQLCipher million de points. Premier run réel
[38145295838](https://github.com/paulhug/programme-sport/actions/runs/38145295838) : checkout complet,
supply chain et compilation strict sans Samsung réussis (14 min 42 s), arrêt de l'émulateur avant
boot (3 s), **zéro cas ART exécuté**. Cause non enregistrée par l'ancien stdout/stderr DEVNULL.
E remplace le mode indirect obsolète par `software`, conserve uniquement des catégories de
lancement et exige un boot de précontrôle avant compilation. Une reprise ciblée doit être lue
et qualifiée, jamais assimilée à une réussite. Rapports seuls conservés.

**Lot E — convergence 3D :** courbe de lecture sur une répétition, coude du développé couché
et compilation native de Claude adoptés. Préparation non annulée à chaque frame ; dernière
figure du même exercice/thème conservée. 69 cas ciblés verts (46 visuel + 23 Android hôte),
contre-épreuves pixels/préparation bloquée/fermeture et police 200 % ; deux échecs initiaux de
fixtures conservés puis corrigés par capture réelle. Scènes CPU/Skia : 128, P95 5,10 ms descriptif,
pas FPS ni GPU Galaxy. Contrats et registre mis à jour sans retirer les réponses Work A/B.
19 tests Python du harness et trois contrôles CI verts ; poids réels, Galaxy et SEC-O2 inchangés.

**Lot F — convergence et diagnostic volontaire :** les 20 fautes 3D de Claude, cartes et
corrections exactes, raccordées. 119 cas ciblés verts (48 visuel, 71 app), dont 44 localisation
sur SDK34/36 ; sources Samsung et instrumentation compilées. Pipeline renforcé réexécuté
vert : 160 scènes CPU/Skia dont 20 fautes × deux thèmes à leur moment/vue ; pas de GPU Galaxy. Délais/callbacks comptés seulement
dans le diagnostic ouvert, première mesure observée ≠ premier fix historique ; effacement à
fermeture/pause/retrait permission, fournisseur whitelisté. Pas de journal/permission nouvelle.

Run E [38147100281](https://github.com/paulhug/programme-sport/actions/runs/38147100281) : boot KVM
API34 réel en 55,07 s, build strict 11 min 14 s ; accès /dev/kvm indisponible après build, zéro
cas ART. F revérifie et restaure l'ACL runner étroite immédiatement avant second boot ; rename
`platform.py` → `ui_platform.py` pour ne plus masquer le module Python standard. 20 tests harness
verts, trois contrôles CI verts. Résultat de la reprise F à lire/qualifier, pas de Galaxy/Gemma réel.

Mistral `f12349de`, Grok `740ea893` relus sans adoption. Banc Mistral sans sources AndroidTest
malgré passation ART : contre-exemple transmis sur PR4, commentaire 6110153730. Quatre anciens
contre-exemples Grok transmis sur PR3, commentaire 6109796362, restent sur sources inchangées.
Multisport/lieux lab : contrats relus, aucune nouvelle fonction produit non sélectionnée.

Huit relais Claude intégrés sélectivement : historique/brief/sync Santé, preuves runtime Assistant,
Outdoor préparation/relief/confiance, vignettes des guides, partition/durée d’affichage, régularité
Progrès et cinq guides 3D fermés par défaut. Carte native, viewport Assistant et acquis de reprise
conservés. Aucun contenu Editorial ni candidat Mistral/Grok intégré ; moteurs sportifs/géospatiaux
et modèles 3D restent leurs responsabilités.

Compilation Android réelle avec SDK Samsung officiel 1.1.0, unit tests et instrumentation source
réussie. **459 cas ciblés validés** dans l’union des derniers reçus (207 app-ui, 252 modules),
aucun échec/skipped restant ; dernier passage Android **44/44 vert**. Les deux contre-épreuves
tactiles initialement rouges passent ; source choisie correctement transmise au jour/original,
retour à la même période/source, diagnostic immédiatement effacé à fermeture. Rendu Android Canvas CPU : 128 scènes. Banc historique
cinq ans : 60 records / 18 000 points, aucune perte, sources et correction/revision conservées.
Ces mesures sont synthétiques/Robolectric, jamais GPU/SQLCipher/Galaxy. Reçus rouges conservés.

Diagnostic carte opt-in étendu aux témoins style/frame/HTTP ; aucune URL, coordonnée privée,
image ou export supplémentaire. Jour Santé partiel n’alimente aucun total rassurant. Dates source,
originaux, précision, corrections, consentements, FLAG_SECURE et schéma SQLCipher 4 préservés.

**Recette physique restant à regrouper :** [recette Galaxy préparée](docs/evidence/work-2027-20261011/GALAXY-NEXT-RECIPE.md).
Trajet historique/source/original/retour, recyclage vignette/thème, synchro et transport/location
validés au banc ciblé. Aucun gate complet réexécuté ni test réel d’appareil revendiqué.
Pas de KVM ici ; ne pas répéter les échecs TCG. Galaxy/Gemma réels, coût SQLCipher dense,
police 200 %, TalkBack physique, rotation/process death et SEC-O2 restent ouverts.

Le checkout local restauré est un graphe réduit de vérification. Publier une différence sur l’arbre
GitHub complet avec vrai parent Work et lease ; ne jamais pousser ce graphe sur la branche.
[Passation antérieure conservée](docs/evidence/work-2027-20261011/handoff-before.md).

Dernière candidate utilisateur historique : **0.46.0/code56**, Run65 `38052466440`,
source `eaa99df1581ff53c330272ed6ce73743764cc882`. Aucune nouvelle APK, Release, Preview run,
version, clé, secret ou permission pendant ce cycle.
