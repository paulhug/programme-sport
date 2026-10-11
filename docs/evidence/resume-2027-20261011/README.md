# Reprise du mandat renforcé — preuves ciblées

Base GitHub Work `869792f535775b00339f521e1720ad30c6294e9a`, Claude
`01445b8436942fa39eb5684232ddcb5ee1735beb`, vérifiés avant le lot et son checkpoint.
Le checkout existait et ses 1 646 blobs utiles correspondaient à Work. Bundle de sauvegarde
local conservé avant intervention. Un seul chemin tronqué parasite de restauration, copie exacte
de TodayComposer, a été mis à part ; il n'existe pas sur GitHub et ne produit aucune suppression
distante. Publication différentielle sur l'arbre complet, parent réel et lease sans force.

## Lot C — sources compilées et tests exécutés

Java 21, Gradle 9.6.0, Android SDK 37/build-tools 36 ; vérification des dépendances stricte.
Samsung Health Data SDK officiel 1.1.0, AAR SHA-256
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.
Aucune permission/clé/version modifiée, aucune APK utilisateur/Preview/Release.

| Reçu | Résultat réel | Portée |
| --- | --- | --- |
| preparation-before-fix | 2/2 échoués | Une préparation mise en file survit au release ; l'ancienne tâche empêche le nouveau lancement. Échecs initiaux conservés. |
| identity-first-pass | 37/37 verts | Passage intermédiaire des frontières Assistant/Binder et régressions. Sources évoluant pendant ce passage : son fingerprint à collecte n'atteste pas tout son instant d'exécution. |
| health-before-fix | 2/2 échoués | Annulation ignorée jusqu'aux 600 jours ; changement de résolution relisant 10 pages brutes. |
| core-consolidated | 41/41 verts | Trois nouvelles contre-épreuves Santé (dont archive dense), préparation/release, identité Binder/fichier, runtime/préparation/binding/purge existants. Compilation app-ui et instrumentation source officielle réussie. |
| regression | 74/74 verts | Pipeline des tours/conversation/intake, stress/volumes/agrégations Santé et persistance mémoire/session/thread Assistant. |

Les deux derniers passages sont successifs sur les mêmes sources non documentaires gelées,
fingerprint `6e10700b54f1253837547df4efeaf5486195c6064928325eda964ad93267e992`.
Les rapports détaillent les identifiants des cas et leur statut. Aucun skipped ni échec final.
Ce sont 41 puis 74 cas ciblés, pas un gate complet ni une nouvelle union avec les 459 historiques.
Le premier essai de reprise qui n'a produit ni fin Gradle ni reçu JUnit est non qualifié.

## Archive fine dense

[Mesures exactes](core-consolidated/dense-history.json) : 3 652 enregistrements synthétiques,
1 095 600 points fins, deux sources séparées, cinq années calendaires. Construction par lots
bornés ; aucun historique tronqué pour accélérer. Annulation de l'index contrôlée toutes les
64 entrées, avant décodage brut. Correction invalidant le cache, puis effacement, vérifiés.
Réouverture froide de la base et original exact, nanosecondes/unités/provenance conservées.

| Lecture | Temps complet | Progrès index initial | Pages brutes |
| --- | ---: | ---: | ---: |
| YEAR froid, cinq ans | 16 228 ms | 1 375 ms | 459 |
| MONTH, même période et reçu | 350 ms | 38 ms | 0 |
| DAY, dernier mois | 234 ms | 6 ms | 8 |

Le progrès initial concerne l'index scalaire ; les valeurs fines utiles sont disponibles à la fin
de la lecture, pas dès ce progrès. Mémoire aux extrémités seulement, pas pic ni mesure de rétention.
Robolectric SDK34 et Framework SQLite natif : **ni SQLCipher, ni ART, ni GPU, ni Galaxy**.
Le cache contient seulement un résumé compact borné (trois entrées existantes), jamais les tableaux
bruts ; contrôles de reçu avant/après et cancellation maintenus. La première lecture reste lente
et doit être mesurée avec SQLCipher sur Android accéléré puis Galaxy.

## Assistant : limites exactes

Les fichiers minuscules des fixtures attestent l'identité et le refus avant JNI, jamais un modèle
Gemma utilisable. Aucun poids réel ni inférence réelle de ce lot. Le token de fichier associe
modèle attendu, empreinte connue, taille et date ; il ne remplace pas la vérification de hash
préexistante dans le service. Identité contrôlée avant ouverture native, après vérification et
aux fragments/réponse finale. Une réponse de mauvais modèle ne peut plus devenir une preuve
chargée/répondue ni une provenance persistée sous la sélection suivante. Poids conservés en cas
de refus ; aucun téléchargement forcé. La mort réelle du processus reste à éprouver sous ART.

## Suite utile

Ownership et annulation des imports GPX, préparation de contre-exemples reproductibles des PR
lab non adoptées, banc Android ciblé accéléré sans fallback TCG, puis recette Galaxy regroupée.
G46-MAP-01/02/05 physiques, Samsung/HC réels, Gemma réel, GPU, TalkBack et SEC-O2 ouverts.

## Lot D — imports Outdoor et préparation native

`gpx-before-fix` : deux cas, un échec produit (fichier retardé publié après invalidate), un cas
normal vert (TravelMode.WALK et aucun écrit canonique). Après raccord à `RouteController`,
trois contre-épreuves du contrôleur sont vertes : ancien lecteur non coopératif, cancel et
invalidation réentrante du callback. Quinze régressions de ce contrôleur sont également vertes.
`outdoor-app-final` : 22 cas Android hôte verts, dont deux GPX, parcours itinéraire et 19
destinations réelles. Le banc intermédiaire a exposé l'héritage du scheduler Main entre fixtures
Compose ; les fixtures de navigation utilisent v2 (recomposition mise en file) et les providers
leur looper Android explicite avec nettoyage ViewModel réel. Aucun changement d'écran pour cela.
Reçus intermédiaires/fingerprints à collecte distincts d'une exécution simultanée sur tous les modules.

[Revue lab et contre-exemples](LAB-INTEGRATION.md) : sources réelles compilées isolément,
quatre défauts Grok reproduits, générateurs Mistral compatibles à la compilation. Aucun moteur
adopté ni chiffre global de tests lab repris comme preuve Work.

Instrumentation préparée : archive fine d'un million de points dans le vrai store SQLCipher/Keystore,
coûts ouverture/ingestion/lecture/revisite/réouverture et premier index distinct du premier utile.
Métadonnées collectées sous whitelist, jamais valeurs privées ni tableaux de points.
Workflow Work-only ciblé, actions SHA déjà approuvées, historique complet, strict dependencies,
runner Ubuntu/KVM obligatoire, aucune relance TCG, rapports un jour seulement. Il assemble des
fixtures debug jetables internes sans SDK Samsung ; **aucune APK distribuée, signature Preview,
Release, clé historique ou changement de version**. Le résultat du runner doit être qualifié
séparément après exécution ; cette préparation/compilation ne suffit pas à déclarer ART validé.
`outdoor-controller-and-compile` : compilation officielle Samsung du dernier source natif réussie,
18 résultats contrôleur réutilisés par Gradle (sources inchangées), distincts des 22 app exécutés.
`native-without-samsung-compile` : variante app/data-local et instrumentation source sans Samsung
également compilées, zéro test instrumenté exécuté ici. La fixture scalaire a été découplée de
`SamsungImportChoice`, spécifique au source set optionnel ; aucun faux SDK créé.
Avant le checkpoint D, Claude a avancé à `db8c4859` : registre et delta relus ; complément
CW-PEDAGOGY-004 réservé au lot suivant, aucun code Experience nouveau présumé déjà intégré.


## Lot E — complément Claude et contre-épreuves Android

Claude `db8c4859307fbfe487b89141c30ce580cf6cfeef` revérifié au début et avant publication.
Courbe de lecture/coude/préparation native repris sélectivement ; registre canonique combine
les compléments Claude avec la réponse Work existante. Aucune adoption lab ou choix artistique.

| Reçu | Résultat | Portée exacte |
| --- | --- | --- |
| claude-3d-first | 63/65 verts | 46 cas visuel verts ; 2 échecs de fixture Android, Canvas hors viewport/non encore peint. |
| 3d-platform-first | 9/10 verts | Contre-épreuve bloquée non encore dessinée sous Robolectric ; police 200 % et six parcours verts. |
| 3d-final | 69/69 verts | 46 visuel + 23 app : 6 parcours 3D, 2 contre-épreuves plateforme, pipeline CPU, vignette, 8 explorateur, 5 fiche. |

Capture réelle requise au banc pour les frames. Le cache RenderNode peut conserver les pixels
sans rappeler `paint` : preuve finale par comparaison des pixels, pas compteur de callbacks.
Une preparation bloquée conserve la figure exacte du même guide/thème ; un nouveau guide/thème
retire les anciens pixels ; fermeture puis réouverture prépare le bon guide. Courbe lisible à
360 dp/fontScale 2 et phase modifiable. Sémantique ≠ TalkBack physique.
Fingerprint des sources au dernier reçu `72e38f15a1a584d8eb09d7f22cf4cf8913ac3ef319a2e72c432685a2049d2276`.
Compilation Android et instrumentation source Samsung du complément également réussie.
[Pipeline CPU](3d-final/pipeline.json) : 128 scènes, P95 total 5,096734 ms ; variation descriptive
entre passages, ni FPS/GPU/budget Galaxy. Préparation confluente de Claude conservée.

### Premier runner natif D — preuve négative conservée

[Run 38145295838](https://github.com/paulhug/programme-sport/actions/runs/38145295838), job
114487255427, source `f25c2bffa9e4d54aca530a84f069b1f70fa6c458` : historique complet/supply-chain
verts ; build strict internal fixtures sans Samsung réussi en 14 min 42 s. KVM présent et SDK
installé. Arrêt de l'émulateur en 3 s, avant boot : zéro cas ART, statut NOT_COMPLETED.
Les trois JSON du rapport sont dans `native-D`, aucun log brut/APK/clé. Ancien wrapper envoyait
stdout/stderr à DEVNULL ; **cause inconnue**, non attribuée rétrospectivement au GPU.
E utilise `software`, mode officiel non obsolète, et capture en journal temporaire non exporté
les seules catégories d'erreur/code retour. Précontrôle boot avant compilation, 19 tests Python
et trois contrôles CI verts ; ne qualifie pas une instrumentation. Documentation primaire :
https://developer.android.com/studio/run/emulator-acceleration (modes graphiques).
La reprise ciblée doit être qualifiée après exécution ; aucun fallback TCG ni APK utilisateur.
