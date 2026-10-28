> Suite active : [revue riche et réception P0 #222](WEEK-REVIEW-CANDIDATE.md). Le reçu final et le nouvel APK sont publiés dans #209. Les résultats et APK ci-dessous décrivent la candidate historique avant ce lot ; ils ne qualifient pas la nouvelle interface.

# Candidate centrale du 28 octobre — réception technique par parcours

PR [#209](https://github.com/paulhug/programme-sport/pull/209), branche `codex/integration-experience-190-20261027`. Cible `integration/experience-2027@b940c1b9286a8ce3b9667a289b9efb0685ab4c86` et Claude `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca` revérifiés, inchangés.

**Source du dernier APK et de sa recette : `80867250b4371d5393ff45cc2bd60c5fe02c9ead`. Code produit : `9c22eb238c1b6f8767d3581edc170373c8a02927`**, incluant le correctif d'accessibilité après les raccords de `989b4918`. Aucun changement main/debug/Gradle après ce code produit. Entre `89fd3491` et `9c22eb23`, seule la source produit `ExerciseExplorer2027.kt` change. Les comparaisons sont dans `product-source-revisions.json` ; l'ancienne identité des 1 407 entrées `989b4918` → `8e48db6a` reste historique, pas étendue au correctif. Les métadonnées VCS générées peuvent différer : les APK ne sont pas déclarés identiques octet par octet.

**[APK Debug interne de recette](https://github.com/paulhug/programme-sport/actions/runs/40665573803/artifacts/12807176103)** — SHA-256 application `83769fd5540acb2de058009d8d19c7c1a14f38343098ef01f2c0573117ed1d46`. Build Gradle strict réussi en 14 min 7, APK effectivement installé et notification testée sur émulateur. Artefact privé, rétention annoncée jusqu'au 4 novembre ; aucune Preview/Release ni installation physique.

## Fonctions réunies

- #219 `a73436d50a3015db41226683ae40fd27dfd034bf` : delta P8-E seulement ; revue sportive, inconnus, restrictions et contrats pédagogiques. Prédicat exact `no_deep_squat` reçu sans enlever les autres interdictions ni les faits historiques.
- #220 `ca9995f213b15dc08044f21da713a66105b7d65d` : orbe/ciel, prochaine séance, Records, Corps temporel P7, partage de période et confidentialité immédiate des widgets. Restauration et corrections natives plus récentes de #209 conservées.
- #221 `90840a73288be66e479edff9393eaa912ac2b6a6` : delta de cohérence et clôture, prescriptions détaillées et cache de revue. Aucun deuxième Coach.
- Catalogue UI/Copilote : lire la semaine, préparer son adoption et préparer les disponibilités. P4 reste l'autorité d'écriture : aperçu, permis à usage unique, transaction, relecture, reçu et annulation conditionnée. Une correction concurrente, un aller-retour ABA de réglages ou une révocation de consentement invalide le brouillon.
- L'adoption crée exclusivement des activités prévues datées par le planificateur existant. Aucun fait de performance n'est ajouté. Leur aperçu ouvre le runtime guidé ; la clôture conserve l'identité, le fuseau et la provenance de la prescription.
- Records calculés par P8, adaptés pour l'interface : répétitions, type de charge, côté, qualité de technique, protocole/version et direction de test conservés. Une première valeur reste une référence. La présentation des distances courtes conserve la précision enregistrée.
- Fil, widget et Demain lisent les activités prévues du journal et les propositions du vrai planning. Une séance active ne figure plus en même temps parmi les intentions futures. Charges typées et référence d'allure conservées.
- Cache complet Pack/Session conservé ; frontière des douleurs futures et admissions réelles incluses. Les guides candidats/réservés ne deviennent pas disponibles par défaut.
- Retour depuis le Fil vers la période du Corps qui l'a ouvert ; conservation des états de lecture existants. Accueil Assistant généraliste conservé, trois suggestions avec données et aucune exploration suggérée sur journal vide.

Le parcours hebdomadaire utilise l'Assistant et la carte P4 existants. La présentation riche appartient à Copilot Pro+ : aucune contribution correspondante reçue, aucun écran concurrent ajouté. La publication de sa mission n'a pas abouti ; aucun démarrage de session externe n'est revendiqué. Contrat utilisable : `docs/contracts/WEEK-ACTIONS-RECEPTION-20261028.md`.

## Résultats JVM réels

| Passage | Résultat |
|---|---|
| Complet `740bc9b3`, Gradle strict, 29 min 27 | engine-core 1 930/1 930 ; data-local 36/36 ; Experience 454 dont un échec ; app-ui 1 657 dont trois échecs ; aucune erreur ni ignoré |
| Correctif app-ui ciblé | 20 tests verts : Chapitres clair/sombre/grand texte, Corps, adoption/relecture/annulation P4 et intentions futures ; compilation AndroidTest réussie |
| Experience après correction finale de l'accueil | 456 tests verts, zéro échec/erreur/ignoré ; vérification stricte |
| Explorateur après correction du dépassement Android | 10 tests verts, zéro échec/erreur/ignoré ; compilation AndroidTest stricte réussie |
| Harnais natif | 95 tests verts ; chaîne CI et références contrôlées |

Les quatre échecs du passage complet sont conservés dans `full-740bc9b3.json`. L'accueil vide et sa limite de trois suggestions sont corrigés sans changer leurs assertions. Les trois variantes Chapitres utilisaient une fixture de technique inconnue pour attendre un record : les séries synthétiques qualifiées sont maintenant déclarées, et un contre-test exige explicitement quatre résultats WITHHELD lorsque la technique est inconnue. Aucun seuil de fidélité ou empreinte de guide modifié.

La correction de déduplication du stockage est éprouvée : le statut supprimé faisait auparavant ignorer les tombstones d'annulation. Le test exige maintenant de retrouver exactement les contenus visibles d'origine. Les sept tests hebdomadaires couvrent aussi l'échec du deuxième insert avec rollback du lot, l'absence d'écriture avant validation, les corrections concurrentes, l'identité départ/bilan et le refus d'écraser un bilan.

Il ne s'agit pas d'une seconde campagne complète app-ui intégralement verte au dernier SHA : le passage complet et les corrections ciblées sont distingués.

## Android : reçus par parcours, sans campagne globale fictive

`native-received-scopes.json` consolide **11 lignes de réception** issues de passages ciblés. Chaque ligne exige un reçu terminal, zéro échec/ignoré et une sélection réellement validée ; les dialogues d'erreur cible/autre invalident le reçu. `single_all_green_run=false` : ce n'est pas une grande campagne entièrement verte au dernier SHA.

| Source / run | Parcours reçus |
|---|---|
| `740bc9b3` / `40626130549` | AppWidgetHost → chapitre → PNG → sélecteur Android → annulation/purge ; restauration aquatique/Outdoor sans duplication ; Outdoor, 15 exécutions et 14 méthodes distinctes, zéro échec/ignoré. |
| `4aa548d8` / `40633812229` | Revue → préparation sans écriture → confirmation P4 → activité prévue → source → aperçu → runtime → bilan de même identité ; widget immédiatement neutre au verrouillage ; URI temporaire/purge. |
| `8e48db6a` / `40638909377` | Séance complète/pause/reprise/séries/notification/recréation/bilan (187,6 s) ; Records → source → Corps → partage → retour Fil vers la même période (64,4 s). |
| `9c22eb23` / `40658356117` | Parcours complet navigation/capture (381,1 s), 29 vues ; carte native, identité/caméra et transferts conservés, MAP_TRANSFERS_CHECKED (17,7 s). |
| `80867250` / `40665573803` | Notification réelle : 0→1 série, pause, PendingIntent « Reprendre » immutable, progression conservée, retrait à la clôture et ACTIVITY_CLOSED (28,8 s). Run ciblé vert. |

Les durées sont celles des tests, pas des mesures de latence utilisateur/Galaxy. Les derniers passages `8e`, `9c` et `8086` ne signalent aucune récupération d'ANR du launcher ni dialogue d'erreur cible/autre.

### Causes démontrées et corrections

- **Crash produit d'accessibilité :** `lat_pulldown` exposait 45 actions sur un nœud Android limité à 32. Le test rouge reproduit exactement ce dépassement (`accessibility-before.json`). L'explorateur répartit les cibles par groupes de 24, réserve les commandes et annonce la position. Aucun repère supprimé : le test parcourt la liste complète (doublons inclus), ouvre une cible du dernier groupe et borne les répétitions d'un ancien nœud. Dix tests verts et parcours Android complet sans ce crash (`accessibility-after.json`). Figures, gestes, guides et empreintes conservés.
- **Lancements de fixtures :** les piles montraient Instrumentation.startActivitySync attendant pendant le rendu Android. Pour ces deux méthodes seulement, l'horloge Compose existante coordonne maintenant le lancement. La carte passe ensuite jusqu'aux transferts natifs ; pas de changement de moteur, GPU ou horloge de séance.
- **Pilote de reprise :** après la pause, le service est volontairement détaché/arrêté. Une écriture directe RESUME au dépôt ne représente pas la commande utilisateur qui le redémarre. Le pilote envoie désormais le PendingIntent publié par Android ; les assertions de progression et clôture restent inchangées. Le vrai parcours de notification passe.
- **Disque CI :** `daae58bf` compile mais ne lance aucun test, faute de marge après compilation (8 464 502 784 octets pour 8 589 934 592 requis). Le même nettoyage borné de .NET inutilisé est revérifié après le build. Seuil de 8 Gio, SDK, clés et données applicatives préservés. Le dernier run franchit tous ces prérequis.

Les JSON rouges/partiels restent dans `native-989b4918`, `native-89fd3491`, `native-9c22eb23` et `native-daae58bf`. L'image `native-4aa548d8/experience-captures/captures/01-today.png` montre un ANR Pixel Launcher recouvrant l'application : diagnostic système, pas capture produit ni preuve d'ANR Programme Sport. Le banc ne ferme que cet ANR exact sur son émulateur vérifié ; il ne masque pas une panne de l'application.

Six PNG inspectés du passage `9c22eb23` sont conservés avec leurs empreintes vérifiées ; les 29 originaux sont dans l'artefact lié à son README. **La vue 24 montre un emplacement de figure encore blanc pendant sa préparation : elle ne requalifie pas la fidélité graphique acquise.** Les images fournisseur/Robolectric sous `docs/contracts/previews/finition-20261028` restent distinctes de ces captures installées. Toutes les données sont SYNTHETIC.

## Portée des quatorze domaines

| Domaine | Preuve et limite |
|---|---|
| Installation / premier lancement | APK Debug installé et fixtures lancées sur API34 ; onboarding et premier lancement personnel non testés. |
| Jour / orbe / navigation | #220 reçu ; navigation installée et 29 captures, dont grand texte ; esthétique non visée. |
| Séance guidée | Parcours complet reçu sur `8e`, départ d'une activité adoptée reçu sur `4aa`. |
| Pause / reprise | Parcours UI complet `8e` et commande réelle de notification `8086`. |
| Notification / retour | Retour intégré `8e` ; progression, commande et retrait réels `8086`. |
| Coach / propositions | SportPlanner réel, prescriptions et contrats ciblés ; aucune mesure Gemma physique. |
| Revue hebdomadaire | Parcours Assistant → revue → P4 reçu ; présentation riche Copilot non reçue. |
| Validation P4 / relecture | Écriture PLANNED réelle et provenance sur émulateur ; no-write, rollback, ABA, consentements et undo ciblés. |
| Atlas / départ / historique | Banc Outdoor 15 exécutions reçu ; carte native/transferts `9c` ; pas de GPS physique. |
| Corps / Chapitres / Records | Source et retour de période/partage `8e`, captures installées `9c`, calculs canoniques ciblés. |
| Widget / partage | Hôte Android, PNG et sélecteur `740` ; confidentialité et URI/purge `4aa`. |
| Restauration | Scénario Android aquatique/Outdoor idempotent, journal jetable uniquement. |
| Verrou / confidentialité | Neutralisation immédiate des widgets et absence de douleur dans leur texte ; aucune donnée personnelle. |
| Grand texte / TalkBack | Présentation à 200 %, sémantique, limite d'actions et pont Android vérifiés ; service TalkBack réellement actif et physique non testés. |

## Réserves, par impact

1. **Recette matérielle avant acceptation physique :** aucun téléphone de recette accessible. Pas de certification Galaxy, GPS réel, GPU, batterie, voix installée, vibrations, Gemma physique ou TalkBack réel. Poids Gemma et SDK Samsung officiel absents de cette variante. [Procédure physique](RECETTE-PHYSIQUE.md), sans effacement ni utilisation implicite du journal personnel.
2. **Couverture fonctionnelle délimitée :** présentation riche hebdomadaire Copilot non reçue ; parcours opérationnel via Assistant/P4 existants. Wear reste un contrat sans compagnon. Restaurer arbitrairement une ancienne semaine indisponible ; seul le reçu courant est annulable sous ses conditions. Refuser ferme sans écriture, sans historique de refus inventé.
3. **À revoir avec Claude :** densité visuelle à 200 %, attente de préparation de la figure (vue 24), présentation riche de la revue. Ces points n'ont pas motivé un écran concurrent ou une modification de sa direction artistique. Fidélité des guides déjà reçue, pas réauditée.

Aucune nouvelle permission produit sensible, modification de schéma/sauvegarde/chiffrement, clé propriétaire, signature Preview/production, accès ADB au PC du propriétaire, installation physique, fusion main ou Release.
