# Réception Experience et fiabilité — 23 octobre 2026

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Base `ab48cf4c083193466b75ccb57a2724f32827a1d8`. Code qualifié `ad7d34bc20ad6255a8da59532f635f8e1ceb1a03` ; les résultats finaux ci-dessous portent sur ce même SHA.

## Livraisons effectivement reçues

- Claude Outdoor/Natation `66d06f53da898dbf8a544c1fb95d2b398098cc46` et Studio/voix/adversaire/batteries `4c16db88b1ae92eea27f4e922419e0eab14dffd7` : 31 fichiers du diff réel repris ; le HANDOFF Claude n’a pas remplacé la passation canonique. Les cinq commits de son historique n’ont pas été fusionnés. [Inventaire exact, empreintes et raccords](integration.json).
- Outdoor : expéditions par phase, journées, carnet de route, relief avec légende issue des altitudes reçues, notes/photos/traces. Pagination du dépôt canonique, références des anciennes expéditions, erreurs d’écriture et brouillons conservés.
- Natation : avant/après la piscine/progression et accès direct depuis Entraînement. Écritures dans le journal existant, vraies activités associées, révision de correction, avis d’enseignant rapportés distincts des mesures Santé.
- Studio : cadre propre, espaces Séance/Ajouter/Modèles, dose/modèles/supersets/phases, vérification canonique et confirmations du jour. Interrupteurs voix/adversaire raccordés aux mêmes moteurs. Une lecture de batterie échouée affiche son indisponibilité au lieu d’une lecture infinie.

- Troisième lot Claude `3b39f099cecbcea50d8a3d9fa183337d21f9c507`, reçu final `d90aa42db77d3e93c40a30ff0f74140e7b735ace` : 10 fichiers repris, sans son HANDOFF. Aujourd’hui présente les muscles en deux temps avec une description accessible complète ; Programmes ouvre une fiche avant les actions du protocole ; Entraînement regroupe ses neuf accès sans changer les destinations. Les rendus, callbacks et tests de navigation ont été relus. Aucune illustration ni anatomie calculée n’est modifiée.

## Correction d’intégration démontrable

`OutdoorUniverse2027.traceLines` filtrait les points retenus puis les réunissait dans une seule ligne. Une pause, un rejet ou un trou GPS disparaissait donc de la géométrie du carnet. L’adaptateur appelle désormais `MeasuredTrace.read(...).segments`, déjà utilisé par la carte et le découpage GPX : aucune seconde logique GPS, aucune écriture dans la trace.

`OutdoorTraceContinuityTest` injecte un journal synthétique comportant pause/reprise, GAP, JUMP et point isolé. Trois lignes de deux points sont attendues, avec leurs extrémités exactes ; le GPX conserve aussi le point isolé comme quatrième segment. Le journal reste identique. L’ancienne adaptation produirait une ligne unique de sept points et échouerait à cette assertion. L’absence ou l’illisibilité ne produit aucune ligne inventée.

## Preuves et limites de leur portée

Première réception `acb0375d` : [run39865124738](https://github.com/paulhug/programme-sport/actions/runs/39865124738), compilation stricte réussie et 280 tests / 42 classes, aucun échec, erreur ou ignoré. [Reçu XML](targeted-1.json), archive SHA-256 vérifiée. Ce premier SHA ne contient pas le correctif de coupures GPS.

Code final **`ad7d34bc20ad6255a8da59532f635f8e1ceb1a03`** :

- [Hôte](https://github.com/paulhug/programme-sport/actions/runs/39873870311) : compilation stricte et ciblés réussis, puis **3918 tests / 632 classes / neuf modules**, zéro échec, erreur ou ignoré. [Reçu des XML téléchargés](consolidated-7-receipt.json), source et SHA-256 de l’archive vérifiés.
- [Android KVM API34 x86_64](https://github.com/paulhug/programme-sport/actions/runs/39873870270) au même SHA : **33 exécutions / 32 méthodes distinctes**, zéro échec ou ignoré. Cinq cas de plateforme/stockage, quatre parcours Activity, neuf migrations/journal et quinze exécutions Outdoor, dont deux arrêts réels de processus. [Reçu strict](native-7-receipt.json) : empreinte de l’archive, SHA checkout/événement/workflow, ensemble exact des méthodes, résultats terminaux et empreintes des fixtures installées contrôlés ; reçu Outdoor recalculé.

Les nouveaux parcours Android passent par les vrais écrans : Studio (modèle, dose corrigée, recréation, lancement, séries effectuées et fin canonique), Programmes (objectif/protocole exacts et recréation sans résultat inventé), natation (préparation puis saisie manuelle canonique de 20 minutes dans la fixture et observation PRACTICED distincte d’un avis enseignant), séance (notification, navigation, voix activée/désactivée sans écriture, fermeture modale par Retour système, arrière-plan de l’Activity, pause/reprise, correction, recréation et fin durable).

Les cas de plateforme exercent aussi la vraie JNI LiteRT, l’absence de poids et la reconnexion après mort du processus d’inférence, ainsi que le service de séance rejetant une ancienne notification. Ils ne prouvent aucune réponse Gemma, ni connexion Samsung, ni audibilité. Les fixtures utilisent la variante sans SDK Samsung officiel.

L’environnement local a été indisponible pendant une partie de CI, puis rétabli : les archives finales ont bien été téléchargées et vérifiées localement. Les commits suivant ce code ne portent que sur documentation et reçus ; aucun résultat historique n’est transféré à un code différent.

Échec conservé du candidat `cd028c2` : 313 tests,312 réussis/1 échec du nouveau banc GPS. La fixture écrivait ses marques de pause après tous les points, alors que `OutingStore` déduit leur indice depuis l’ordre du journal. Le test a été corrigé pour écrire PAUSE/RESUME entre les segments ; les attentes géométriques restent identiques. [Reçu de l’échec](targeted-2.json). Les campagnes intermédiaires ont été remplacées explicitement après réception du troisième lot puis correction de cette fixture ; aucune qualification complète ne leur est attribuée.

Le dernier contrôle du SDK officiel sur `0da4eec5` a effectivement tenté le transport configuré : **SDK_UNAVAILABLE_NOT_QUALIFIED**, aucune compilation Samsung ni test SDK exécuté. [Reçu vérifié](samsung-receipt.json). Le succès technique du job signifie uniquement que ce contrôle a produit son reçu ; il n’étend pas la preuve de la variante sans SDK. AAR, APK et secrets absents des artefacts publiés.

Les 83 tests Python du banc natif, les 19 destinations et les contrôles de chaîne CI ont été exécutés localement. Le dépôt local étant un instantané partiel, la publication utilise l’arbre distant comme base et préserve les fichiers non repris, notamment les grosses fixtures de données ouvertes.


Autres échecs de préparation conservés : `0da4eec5` a passé compilation/ciblés hôtes mais androidTest appelait un helper disponible uniquement en JVM ; `19ee501a` remplace ce helper par des préconditions explicites du Snapshot. Sa campagne Android a exécuté 33 cas avec un échec de retour de fenêtre modale : le banc appelait directement le dispatcher de l’Activity au lieu d’envoyer Retour à la fenêtre de la feuille. [Reçu de cet échec](native-5-failed-receipt.json), archive et source vérifiées. `34576323` utilise `sendKeyDownUpSync(KEYCODE_BACK)` ; fermeture de feuille, maintien de l’écran et égalité du journal restent exigés. Ces corrections ne rallongent aucun délai et ne retirent aucune assertion.

Le consolidé hôte sur `19ee501a` a ensuite exécuté 3918 tests/632 classes avec quatre échecs conservés dans [son reçu XML](consolidated-5-failed-receipt.json).

Deux callbacks de fixture utilisaient une lambda finale désormais associée à Natation ; ils nomment explicitement `chooseSession`, comme le raccord de production. Le parcours bibliothèque déclenche le clic accessible de sa ligne puis attend le catalogue réel pour éviter le déplacement asynchrone du hero. La fixture de bilan navette construit ses étapes avec `BenchmarkReducer`, puis publie une seule fois le bilan REVIEW : exposer un RUNNING synthétique sans lecteur sonore permettait à la protection audio du produit de le déclasser avant le défaut tardif prévu par le test. Les assertions score standardisé, faute audio tardive, dédoublonnage et restauration sont conservées, et les chips sont explicitement vérifiées sélectionnées. Ces classes et le focus audio sont ajoutés au ciblé. Le consolidé hôte précédent est conservé comme verdict distinct ; seul le reçu final ci-dessus qualifie le SHA final. [Historique des campagnes](campaign-history.json).

La réception Claude compte **40 chemins distincts / 41 versions** (31 fichiers des deux premiers lots, puis dix dont TrainingHome repris une seconde fois). Les **50 fichiers modifiés avant documentation finale** et leurs blobs correspondent aux fichiers locaux vérifiés. Les dix fichiers du prototype Grok restent dans une copie de revue isolée ; aucun n’est repris dans le produit.

## Réserves et prochaine candidate

[Diagnostic détaillé](DIAGNOSTICS.md) : PHANTOM-02 reste ouvert, faute de cause établie du verrou historique. L’annulation de l’observateur avant fermeture du banc est une piste, pas un correctif démontré. Aucun rejeu identique de journal-order ni changement de politique SEC-O2.

Gemma : contrôle des chemins historiques, reçu, identité Binder, attente de préparation, erreurs et perte du processus ; aucune inférence réelle sans les poids. Le protocole borné sur l’appareil compare test brut nu, test brut avec préface de conversation et Assistant, puis CPU uniquement si le rapport met en cause le GPU. Aucun remplacement simulé ni appel cloud.

Avant une candidate de bêta :

1. Les trois lots Claude sont reçus ; traiter uniquement les écarts révélés par la qualification et la recette physique, sans rouvrir une refonte parallèle.
2. Rétablir un accès exploitable au même AAR Samsung officiel et recevoir la compilation/tests de cette variante ; éprouver consentements, provenance et synchronisation réelle de la Watch Ultra2.
3. Exécuter le diagnostic Gemma sur le téléphone portant les poids ; conserver cause et rapport de processus, sans effacer les preuves.
4. Éprouver sur Galaxy l’arrière-plan prolongé, GPS réel, GPU, voix audible, Bluetooth/appels, photo picker, verrouillage et TalkBack. Les captures et l’émulateur ne remplacent pas ces mesures.
5. Conserver PHANTOM-02 et SEC-O2 ouverts jusqu’à preuve ou arbitrage approprié. Le prototype Grok `64e7ec3c` a été reçu pour revue et non admis : récupération après mort du processus absente, lectures intégrales au budget proposé et aucun rendu Android vérifié. [Revue précise et conditions d’admission](GROK-REVIEW.md). Une carte hors ligne ne prouve pas le calcul d’itinéraire hors ligne.

Aucune fusion de PR, APK utilisateur, Bêta Révélation, Release publique, nouvelle clé/signature, modification de secret, nouveau développement de boxe, illustration ou compagnon Wear OS dans ce lot.
