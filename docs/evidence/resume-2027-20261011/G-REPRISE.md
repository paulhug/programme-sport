# Work G — reprise vérifiée et convergence Android
11 octobre 2026. Base intégrale Work `9ae656561142f0559e461b07f600347153679ef2`.
Claude relu `4665c91cb7113fa6698d7986a7571a0142cb5aa5`.
Mistral PR4 `655ac20b599b4950c73f7bc72671ba951b569a0f`, Grok PR3
`df6a9f04e579e858a07ff58530d0bdf5179cd2f1` : candidats, non adoptés.

## Continuité exacte
A–F vérifiés dans la comparaison GitHub depuis `103205be` : chaque lot est enfant
du précédent, F est enfant de E. Aucun de ces raccords n'est recommencé. Aucun
checkout récent ou source locale non publiée retrouvé dans les répertoires accessibles.
Des journaux du 10 octobre et des bundles de septembre subsistent : conservés,
sans prétendre qu'ils sont le travail interrompu. Les seuls blobs réutilisés d'un
bundle sont ceux dont le SHA Git concorde avec l'arbre actuel. Les autres fichiers
utiles viennent du SHA distant figé. Les pièces jointes d'entraînement sont accessibles
à cette reprise ; elles ne constituent pas un checkout Android.

Le snapshot local reste réduit. La publication est différentielle : arbre GitHub
intégral de la base, parent réel Work, mise à jour sans force et sous lease. Aucun
push de cet historique local, reset, rebase, écrasement ou branche partenaire modifiée.

Les recettes sont publiées dans `docs/evidence/work-2027-20261011/GALAXY-NEXT-RECIPE.md`,
`docs/RECETTE-GALAXY-EXPERIENCE-2027.md` et les documents `docs/GALAXY-0460-*`.
La recherche des sorties supplémentaires du 11 octobre a retrouvé des mandats
collés, pas un développement Android non publié. Aucune récupération supplémentaire
affirmée. Les sources et résultats A–F publiés restent la preuve.

## CW-PEDAGOGY-004 : complément musculaire reporté
Cinq fichiers du complément Claude sont repris exactement : Movement3D2027, son
parcours, Figure3D, MuscleZones3D et MuscleZonesTest. Le contrat §12.9 est conservé.
Taxonomie/rôles déjà disponibles dans anatomy-v2 ; aucun modèle 3D ou choix visuel
recréé par Work. L'entrée reste fermée par défaut, la couche se retire pendant une faute.
La compilation et les interactions Android du nouveau complément sont **à qualifier**.
La contre-épreuve NativeDrawOps/Canvas compare les pixels avec/sans zones et vérifie
que retirer la couche conserve articulations, emprise et figure. Le banc des 160 scènes
inclut maintenant les rôles sur les seules postures sans faute : mesures nouvelles
non comparables directement aux reçus F. Aucun coût GPU/Galaxy ni relecture biomécanique.

## Runner : F qualifié négativement, propriétaire AVD corrigé
Artefact F récupéré avant expiration, SHA256 ZIP vérifié :
`d5ac2c8866411363af51e6ca36d5c19050a5cd85bf84b841626debbfe0465955`.
Run `38148899087`, vrai SHA F : boot KVM API34 52,223 s, compilation strict 10 min 52 s,
second lancement sorti avec PANIC_OR_FATAL. **Zéro cas ART**. Cause exacte non
classifiée dans les données conservées, jamais attribuée rétrospectivement au nouveau correctif.
Les quatre JSON et métadonnées sont préservés dans [native-F](native-F/).

Un défaut de propriété distinct est démontré dans le code : le contexte TemporaryDirectory
se fermait avant l'arrêt du processus dans finally, notamment au retour preflight.
Le répertoire survit maintenant à l'arrêt du groupe de processus (launcher + qemu),
puis seulement ses fichiers sont retirés. ANDROID_USER_HOME, ANDROID_EMULATOR_HOME
et ANDROID_AVD_HOME sont privés à chaque fixture ; noms d'AVD uniques, aucune
configuration d'AVD existante modifiée. Deux boots successifs avant compilation,
catégories panne disque/config/port/instance ajoutées sans exporter les logs bruts.
Documentation primaire : https://developer.android.com/tools/variables et
https://developer.android.com/studio/run/emulator-commandline.

**25 tests Python hôte verts** : succès/échec boot, durée de vie réelle du répertoire,
processus et enfant qui ignore SIGTERM, classification des preuves et refus de
métadonnées sensibles/incomplètes. La première vérification de l'enfant via procfs
a échoué : ce procfs hôte ne correspond pas au namespace des PID de la commande.
La contre-épreuve vérifie désormais son effet réel (heartbeat cessant après arrêt),
pas des PID d'un autre namespace. Cela ne prouve aucun boot Android.
Trois contrôles CI verts : dépendances Actions épinglées, refs explicites, absence
d'auto-déclenchement non borné. Aucune empreinte/lock désactivé.
La nouvelle campagne interne doit être lue : sa préparation n'est pas son résultat.

## CW-ENGINES-001 / laboratoire
Mistral expose désormais un candidat SportDecisions. Lecture précise des deux
contrats : les types ne sont pas identiques (stepId absent, charge en libellé,
RIR scalaire, confiance par dose, causes de confiance/feedback/déclencheurs en texte).
L'intégration directe/cast serait inexacte. À éprouver séparément : identité des
étapes répétées, dates/provenance des références, paramètres oubliés par l'empreinte,
cause douleur attribuée à une dose toujours présente. Aucun second moteur créé.
Les autres candidats SPORT/GEO restent séparés ; aucun corpus Editorial repris.

## Garanties et suite
Aucune nouvelle APK utilisateur, Preview/signature, Release, version, clé, secret,
permission sensible, fournisseur, migration ou dépense engagée. Les APK debug sont
seulement les fixtures internes du runner déjà autorisé, jamais téléversées.
La preuve interne doit distinguer compilation, JVM/Robolectric, ART réellement
terminé et Galaxy. Gemma réel absent, Samsung/HC réels non lus sur ce banc, SEC-O2
inchangé. Suite : qualifier la campagne, corriger ses défauts démontrés puis poursuivre
les interfaces et les priorités Android accessibles.
