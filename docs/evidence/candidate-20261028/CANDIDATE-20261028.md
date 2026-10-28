# Candidate centrale du 28 octobre — recette native en cours

PR #209, branche `codex/integration-experience-190-20261027`, cible `integration/experience-2027@b940c1b9286a8ce3b9667a289b9efb0685ab4c86`. Claude : `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca`, inchangé.

Source produit et recette : `9c22eb238c1b6f8767d3581edc170373c8a02927`. Les raccords consolidés proviennent de `989b49182ba85ee4022ab327526e52a5804b227e`. Les 1 407 entrées main/debug/Gradle étaient identiques jusqu’à `8e48db6a` (`production-source-equivalence.json`). Le nouveau correctif d’accessibilité modifie une seule source produit : `ExerciseExplorer2027.kt` ; les autres entrées restent identiques (`product-source-revisions.json`). Les métadonnées VCS générées peuvent différer. Capture/navigation et carte sont reçues sur cette source, run `40658356117` ; seule la notification indépendante reste à recevoir.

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
| Harnais natif | 95 tests verts ; chaîne CI et références contrôlées |

Les quatre échecs du passage complet sont conservés dans `full-740bc9b3.json`. L'accueil vide et sa limite de trois suggestions sont corrigés sans changer leurs assertions. Les trois variantes Chapitres utilisaient une fixture de technique inconnue pour attendre un record : les séries synthétiques qualifiées sont maintenant déclarées, et un contre-test exige explicitement quatre résultats WITHHELD lorsque la technique est inconnue. Aucun seuil de fidélité ou empreinte de guide modifié.

La correction de déduplication du stockage est éprouvée : le statut supprimé faisait auparavant ignorer les tombstones d'annulation. Le test exige maintenant de retrouver exactement les contenus visibles d'origine. Les sept tests hebdomadaires couvrent aussi l'échec du deuxième insert avec rollback du lot, l'absence d'écriture avant validation, les corrections concurrentes, l'identité départ/bilan et le refus d'écraser un bilan.

Il ne s'agit pas d'une seconde campagne complète app-ui intégralement verte au dernier SHA : le passage complet et les corrections ciblées sont distingués.

## Android : reçus conservés, nouvelle qualification en cours

Passage large `740bc9b3`, run `40626130549`, application SHA-256 `a869bd5b259a34b78986f5d08948035513c29226772e59386cd68a9bdf306d15` :

- verts : séance/pause/reprise/séries/notification/recréation/bilan ; AppWidgetHost/chapitre/PNG/sélecteur Android/annulation ; restauration aquatique et Outdoor ; banc Outdoor complet (15 exécutions, 14 méthodes distinctes, zéro échec/ignoré) ;
- non reçus : semaine, capture et retour Records/Corps en échec ; Outside et carte hors délai ; zéro capture produit recueillie dans ce passage ;
- les positions des blocages sont conservées : défilement du pilote, capture Android nulle, lancement d'Activity avant création de carte. Aucun moteur n'a été accusé ou refait sur ces seuls constats.

Le passage `989b4918`, run `40630157619`, a encore échoué sur semaine, reprise et sélection de période. Les reçus rouges sont conservés dans `native-989b4918/`. La recette suivante corrige les pilotes et distingue les phases : action hebdomadaire réellement proposée à l'écran ; contrôle de visibilité avec clavier ; attente d'activation des commandes ; vrai Retour Android ; série enregistrée nécessaire à l'estimation P7 ; placement de l'onglet dans la zone visible ; arrêt explicite de la fixture vérifiée sans effacement de sa base ; cas Outside indépendants ; capture bornée avec drapeau sécurisé/focus enregistrés.

Run `40633812229`, source `4aa548d8` : trois parcours reçus — semaine P4 complète (revue, aperçu sans écriture, confirmation, activité prévue, source, aperçu de séance, départ guidé et bilan conservant l'identité), neutralisation immédiate des widgets au verrouillage, URI de partage temporaire/purge. Application SHA-256 `92f393fa9705264069284b3d937ba6966899277916ac288eedec9d60f140e2a7`. Reprise, capture, Corps, carte et notification restent non reçus sur ce passage. Le reçu de visibilité hebdomadaire indique un clavier absent : aucun défaut de clavier produit n'est déduit.

La capture diagnostique montre le dialogue système « Pixel Launcher isn’t responding » recouvrant l'application, avec focus perdu. Ce n'est ni une capture produit recevable ni une preuve d'ANR Programme Sport. La correction `8e48db6a` surveille uniquement les émulateurs ranchu/goldfish vérifiés : elle peut fermer l'ANR exact de Pixel Launcher, sans effacer ses données ; tout dialogue de panne de l'application ou d'une autre application invalide le reçu. Les captures exigent une fenêtre appartenant à l'application. Les gestes des pilotes et la fixture Corps sont corrigés, sans changer les sources produit.

Run `40638909377`, source `8e48db6a` : compilation Debug stricte réussie ; séance complète (187,6 s) et Records/Corps/partage/retour de période (64,4 s) reçus, chacun avec zéro échec/ignoré. Application SHA-256 `b81ed3e960dbe21c80d0cbb89961e807c0889f6606e199902744b0a790f1dd28`. Aucun dialogue d'erreur cible/autre ni récupération d'ANR du launcher détectés.

Le passage global reste rouge : 24 captures obtenues puis absence de reçu terminal ; carte et notification indépendante hors délai avant création d'Activity. Quatre images inspectées et les JSON bruts sont conservés dans `native-8e48db6a/`. Ne pas déduire un succès de scénario de la seule présence d'une image. La collecte suivante ajoute des codes de fin et des piles de méthodes bornées sans messages ni valeurs ; seuls ces trois cas restent sélectionnés, sans rejouer séance et Corps. Le passage intermédiaire `a682b5b0` a été remplacé ; il n'est pas une preuve de qualification.

### Défaut produit d'accessibilité reproduit et corrigé

Le run `40642989313` (`89fd3491`) confirme un crash Java dans la création/prélecture des nœuds d'accessibilité, distinct des délais de lancement. Le test ajouté pour le guide admis `lat_pulldown` échoue avant correction : **45 actions personnalisées pour une limite Android de 32** (`accessibility-before.json`). Le code du délégué Compose 1.12.1 interdit ce dépassement.

L'explorateur répartit maintenant ses cibles par groupes de 24, avec actions « Autres repères » / « Repères précédents » et position annoncée. Il réserve les identifiants nécessaires aux commandes de lecture, sélection et zoom. Aucun repère n'est supprimé : le test compare la liste complète accessible à celle du moteur, doublons de libellés inclus, et ouvre une cible du dernier groupe. Les gestes, figures, guides et empreintes sont conservés. Une répétition d'action provenant d'un ancien nœud est bornée.

Premier passage après correction : **10 tests de l'explorateur verts**. Vérification finale incluant le garde de répétition : **10 tests verts, zéro échec/erreur/ignoré**, et compilation AndroidTest stricte réussie (3 min 37). Réception native réussie sur `9c22eb23` : parcours complet de navigation/capture, 29 PNG, zéro échec/ignoré (381,1 s), aucun crash d’accessibilité ni récupération d’ANR du launcher. Cette correction touche réellement une source produit ; l'identité des 1 407 entrées entre `989b4918` et `8e48db6a` n'est donc pas étendue implicitement au prochain APK.

Les piles de la carte et de la notification restent dans `Instrumentation.startActivitySync` et le rendu Android aux échantillons 30/90 s (180 s aussi pour la carte). Ces deux fixtures utilisent maintenant, pour ces seules méthodes, l'horloge Compose existante ; assertions métier et rendu natif restent intacts. Aucun moteur, backend GPU ou horloge du runtime de séance modifié. Le transfert de carte passe ensuite en 17,7 s jusqu’à MAP_TRANSFERS_CHECKED. La notification atteint désormais l’Activity, vérifie 0→1 série et la pause, mais échoue à la reprise : le pilote écrivait directement au dépôt après l’arrêt volontaire du service. Il utilise désormais le vrai PendingIntent « Reprendre », sans changer le runtime ni les assertions. Seul ce cas sera rejoué.

Les captures de fournisseur sous `docs/contracts/previews/finition-20261028/` sont SYNTHETIC/Robolectric, pas des captures de cette candidate installée.

## Portée des quatorze domaines demandés

La table distingue les faits déjà reçus des essais encore ouverts ; aucune ligne ne vaut qualification physique.

| Domaine | Preuve et portée |
|---|---|
| Installation / premier lancement | APK Debug installé et fixtures lancées sur API34 ; premier lancement personnel et onboarding à vérifier physiquement. |
| Jour / orbe / navigation | #220 reçu ; Chapitres clair/sombre/200 % corrigés et tests ciblés verts ; 29 captures installées et scénario complet reçus sur `9c22eb23`. |
| Séance guidée | Runtime complet vert sur `740bc9b3` ; départ depuis l'activité hebdomadaire adoptée vert sur `4aa548d8` ; reçu à nouveau sur `8e48db6a`. |
| Pause / reprise | Cas natif complet vert sur `740bc9b3`, reprises suivantes perturbées ; reçu à nouveau sur `8e48db6a`. |
| Notification / retour | Couvert par la séance `740bc9b3` ; notification indépendante encore hors délai au lancement ; retour couvert par séance `8e48db6a`. |
| Coach / propositions | SportPlanner et prescriptions réutilisés ; tests de contrats et d'adoption ciblés verts ; aucune mesure Gemma physique. |
| Revue hebdomadaire | Parcours UI Assistant vers revue et préparation P4 vert sur `4aa548d8` ; présentation riche Copilot non reçue. |
| Validation P4 / relecture | Transaction réelle, PLANNED et provenance vérifiés sur émulateur ; no-write, rollback, ABA et undo éprouvés par tests ciblés. |
| Atlas / départ / historique | Banc Outdoor 15 exécutions natives vertes sur `740bc9b3` ; carte native et transferts reçus sur `9c22eb23` ; pas de GPS physique. |
| Corps / Chapitres / Records | Calculs canoniques et source vérifiés par tests ciblés ; retour de période et partage Android reçus sur `8e48db6a`. |
| Widget / partage | AppWidgetHost, chapitre, PNG et sélecteur Android verts sur `740bc9b3` ; confidentialité et URI/purge verts sur `4aa548d8`. |
| Restauration | Scénario Android aquatique/Outdoor idempotent vert sur `740bc9b3`, uniquement journal jetable. |
| Verrou / confidentialité | Neutralisation immédiate et absence de douleur dans les widgets reçues sur `4aa548d8` ; aucune donnée personnelle utilisée. |
| Grand texte / TalkBack | Tests de présentation 200 % et sémantique ciblés ; service TalkBack réellement actif, voix et focus physique non testés. |

## Limites et suite de recette

Pas d'accès KVM/USB de recette visible dans l'environnement de travail ; banc GitHub API34/x86_64/KVM. Aucun téléphone personnel utilisé. Pas de certification Galaxy, GPS réel, GPU, batterie, voix installée, vibration, Gemma physique ou TalkBack réel. Poids Gemma et SDK officiel Samsung absents de cette variante. La procédure physique est `RECETTE-PHYSIQUE.md` ; l'APK livré devra être celui du reçu final, pas l'ancien APK de diagnostic.

Wear reste un contrat sans infrastructure compagnon. Restaurer arbitrairement une ancienne semaine reste indisponible ; seul le reçu courant est annulable sous ses conditions. Refuser une proposition signifie fermer sans écriture, pas fabriquer un refus historique. Les propositions conditionnelles restent distinctes des séances réellement adoptées.

Direction artistique et interactions Claude conservées. Aucune nouvelle permission produit sensible, modification de schéma/sauvegarde/chiffrement, clé propriétaire, signature Preview/production, installation physique, fusion main ou Release.
