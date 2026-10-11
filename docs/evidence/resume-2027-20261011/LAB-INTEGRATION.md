# Préparation d'intégration lab — candidats, aucune adoption

Work source produit C `d79904fce9bbf9d00adc47729e2b35859fd6dbd4` ; Claude
`01445b8436942fa39eb5684232ddcb5ee1735beb`. Derniers HEAD lab relus après leur progression :
Mistral `f1dd5f9676c96c4c280d62cf557e24e05bf75b48`, Grok
`9332f8a2f128aee77e0467efcd9f2e15c00fbd6a`. PR #4 et #3 restent drafts/candidates.
Les sources figées du lab dérivent de `3cfd577`, pas du HEAD Android actuel.
Aucun moteur, module Android probe, verrou, checksum, workflow lab ou migration porté au produit.
Licences/notice du dépôt lab ne dispensent pas de vérifier chaque nouveau jeu de données ou
fournisseur au moment de son adoption ; aucun dataset/réseau lab repris ici.

## Mistral : raccords déjà présents et points d'adoption

`GripPrograms` et le dernier `HyroxPrograms` compilent isolément contre les binaires engine/domain
Work. Cela ne valide pas la PR entière ni ses 1 060+ cas annoncés. Le delta Coach est une insertion
dans le Coach commun, pas un remplacement ; la base de ce fichier concorde avec Work.
Les trois nouveaux commits ajoutent progression des stations, alternance anatomique et tests de
cycle des objectifs. [Contrat de Mistral à ce HEAD](https://github.com/paulhug/programme-sport-lab/blob/f1dd5f9676c96c4c280d62cf557e24e05bf75b48/docs/evidence/mistral-sport/CONTRATS-INTEGRATION-WORK.md).

| Besoin | Raccord Work réel / frontière restante |
| --- | --- |
| Input, objectifs, matériel, restrictions, allure | `Snapshot.input(pack)` depuis les têtes du journal ; seuls les réalisés COMPLETED, objectifs via `GoalPrograms.trainingGoals`, runtime live séance/test. Aucun accès Santé requis par le Coach. |
| Prescription d'origine | `SessionReducer` conserve `Activity.targets = session.plan.steps`. Maintenir ce chemin lors de l'adoption ; une exposition sans targets reste un réalisé, jamais un repère complet inventé. |
| Tests et provenance | `Snapshot.tests`, résultats/attempts du benchmark commun ; aucune conversion d'une séance de travail en test standardisé. |
| Correction/suppression | Recalcul depuis les têtes courantes et tombstones existants ; conserver IDs/révisions, sans état parallèle du moteur. Aucun découpage arbitraire des années pour cacher le coût. |
| Pourquoi / blocages | Conserver raisons et notices par objectif ; `plan == null` avec blockers est un état attendu. Priorité de programmation distincte de l'intensité. Présentation finale à Claude. |
| Persistance | Journal transactionnel existant ; nouveaux plans dans le même runtime/reducer, pas un deuxième Coach ni journal de stations. Migration seulement si un changement réel de modèle est retenu. |
| Recette future | Test récent/expiré, référence incomplète, pause/reprise/réactivation, correction d'une série, fin de séance et retour Today/Progrès. Compilation des générateurs seule ne prouve pas ces parcours. |

## Grok : frontière Android et contre-exemples exécutés

Les nouveaux probes proposent ContentResolver/flux borné, pipeline annulable et interface hôte.
Leur document indique honnêtement 22 passages Robolectric, compilation d'instrumentation et
échec KVM local ; aucune preuve instrumentée. Ce contrat de référence n'éprouve pas RouteController.
Work possède déjà lecture SAF bornée (`InputLimits`), choix explicite TravelMode, contrôleur
annulable, GeoJSON/MapLibre et store offline. Le lot D raccorde maintenant le fichier GPX au
même propriétaire de génération que le planificateur ; nouveau fichier, annulation et invalidate
retirent ancien résultat **et** callback. Relecture enregistrée utilise cette primitive commune.

[Reçu isolé](lab-counterexamples.json), [fixture exécutable](../../../tools/lab-compatibility/OutdoorCounterexamples.kt),
[runner](../../../tools/lab-compatibility/run.py). Kotlin 2.4.20/JVM17 cible sur Java21, fichiers candidats
dont les hashes sont dans le reçu ; aucune inférence, fournisseur privé ou permission Android.
Les quatre fichiers Grok concernés sont inchangés entre `d088dd2a` et `9332f8a2`.

| Contre-exemple synthétique | Attendu avant adoption | Résultat candidat au dernier HEAD relu |
| --- | --- | --- |
| XML A à 45°/6°, deux points horodatés ; liste importée B à 46°/7°, même nombre de points/tronçons | Refus d'alignement : les heures A ne sont pas la provenance B | `forRoute(0, B)` rend les heures A, la clé étant calculée depuis B fourni par l'appelant. Le bon appariement A/A conserve bien les 123456789 ns. |
| Même Request, locale US puis ar-EG | Empreinte de demande stable | SHA différente : `%d` dépend de la locale. |
| Même route A, locale US puis ar-EG | Clé géométrique stable, cache/persistance international cohérent | Clé différente pour la même géométrie. |
| Paris, 11 octobre 2026 à 22:00 UTC, durée 30 min | Départ et arrivée nocturnes, pas « finit de jour » | `departsInNight=true` et `finishesInDaylight=true`, comparaison avec le prochain coucher. |

Ces défauts demandent correction par Grok ; Work ne reconstruit pas son parser, sa topologie,
son calcul solaire ou ses empreintes. Le pipeline lab courant passe effectivement les mêmes
bytes et routes à `GpxReceivedTimes`, limitant son exposition actuelle ; l'API reste permissive
et doit refuser un raccord accidentel/stale avant stockage de provenance.

| Capacité candidate | Compatibilité et préparation Work |
| --- | --- |
| Heures GPX reçues | Sidecar candidat versionné, rattaché aux bytes et géométrie vérifiées ; préserver ISO Instant/offset/nanosecondes. Ne pas les convertir en dates de création/import ni en vitesse observée sans validation. Aucun changement de GeoPoint/Room retenu. |
| Antiméridien | `MapBounds` Work représente une emprise non traversante. Une trace ±180° ne doit pas devenir une énorme emprise min/max ni un paquet déclaré complet. Division d'emprises/corridor à proposer par Grok ; adaptateur/caméra/offline à Work après contrat. |
| Soleil | `OutdoorPreparation`/`SolarDay` Claude sont déjà raccordés. `SunlightWindows` est un candidat, pas un second moteur produit ni une autorité de sécurité. Faire arbitrer le contrat d'affichage par Claude après correction nocturne/polaire. |
| Fraîcheur | Génération Work pour annulation/publication ; fingerprint Grok pour correspondance métier après correction de locale. Aucune clé de demande ni coordonnées privées dans les logs. |
| Offline | Manifest/hash géométrique + couverture réelle, packages partiels jamais READY. Garder migration/cache privés ; aucun transfert automatique du magasin lab. |
| Performance/gestes | Probe CPU ≠ GPU Galaxy. Garder pinch deux doigts validé ; banc MapLibre réel/fixtures et diagnostic opt-in sans export privé, puis appareil physique. |

La préparation ne fige aucune décision Experience de Claude. SEC-O2 reste au propriétaire.

## Relecture F — nouveaux HEAD, aucune intégration automatique

Mistral `f12349de7b6f595d6434118fb4525f6f116c9c12`, Grok
`740ea893a5b5c2a2a60b921b708ba545023d189f`, Work base E `937a4c9b`, Claude `b804c87c`.
Mistral ajoute trois classes `sport-android-probe/src/test/java` (14 cas Robolectric annoncés,
non réexécutés par Work). Arbre complet non tronqué relu : aucun `src/androidTest`/`sharedTest` ;
Gradle déclare seulement `testImplementation`. `testInstrumentationRunner` seul ne rend pas
ces cas disponibles sous ART. [Contre-exemple transmis à Mistral](https://github.com/paulhug/programme-sport-lab/pull/4#issuecomment-6110153730).
Aucune dépendance/checksum AGP lab copié, vérification Work toujours strict. La persistance
`Activity.targets` déjà présente est la frontière correcte, pas un journal parallèle.

Grok ajoute contrats multisport/lieux et passation instrumentée. Sources des quatre contre-exemples
D inchangées dans ce delta ; [contre-exemples transmis](https://github.com/paulhug/programme-sport-lab/pull/3#issuecomment-6109796362),
non réputés corrigés. La passation d'émulation recommande encore un mode indirect obsolète ;
le runner Work utilise software officiel et un boot préalable, aucune copie de workflow lab.

| Nouveau raccord candidat | Préparation / limite de l'adoption |
| --- | --- |
| Itinerary/Segment/Transition | Modèle lab non persistant ; aucun type Room/Codec Work existant compatible par cast. IDs et discipline doivent rester par segment ; aucune migration choisie. |
| Eau et lacunes | Aucun appel RouteService de routage pour SWIM/PADDLE ; géométrie absente reste absente, pas de ligne droite créée. Réutilisation MapLibre en couches distinctes seulement après contrat retenu. |
| GPX multisport | Segments vides/durées de transition non représentables : refus/avis avant export, aucune prétention de round-trip complet. |
| Placement des lieux | Recherche réseau soumise au consentement existant, résultat AREA distinct d'un point confirmé. État candidat/confirmé à arbitrer par Claude ; conserver le choix courant jusqu'à confirmation et annuler sans mutation. |
| Métadonnées IGN | Catégorie/commune/pays perdus au connecteur actuel selon Grok ; contrat à adopter avant enrichissement de PlaceResult. Aucun nouveau fournisseur, homonyme fusionné ou pays inventé par Work. |
| Portée | Nouveaux candidats relus pour anticiper ; aucune fonction inédite produit commencée sans sélection propriétaire. |
