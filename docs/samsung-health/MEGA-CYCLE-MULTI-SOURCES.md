# Reconstruction multi-sources — cycle du 3 octobre 2026

**Retour physique du 4 octobre : import HC apparemment réussi, import Samsung direct bloqué
avant lecture. Le run 48 n'est pas validé globalement. Priorité exclusive au
[correctif des imports en attente](REGRESSION-RUN48.md) avant toute évolution.**

Correctif de recette livré : **run 49**, source `34604a7`, CI réussie.
Validation physique encore attendue ; manifeste exact en tête de HANDOFF.

Branche `chatgpt/samsung-health-android-043`, base
`151bb603bae4a4dbd0bd19301b064f51355cd5c0`, version **0.43.0 / code 53**.
Premier checkpoint logiciel : `dc8dc04c82753c2f64da6f01563edc3557afbe0e`.
Lot logiciel final : `607ed6898e3b885d532d7707e37115665b76757d`, livré dans l'unique APK du run 48.
Le manifeste de livraison dans HANDOFF distingue le commit logiciel et le commit documentaire.

Le propriétaire a explicitement autorisé la reprise élargie après une amélioration du blocage.
Ce retour **ne valide pas globalement le run 47**. Run 44 reste la référence physique historique
pour les 17 éléments comparés à Samsung Health. Run 45 reste une régression observée.
Aucune fonction de ce cycle n'est déclarée testée physiquement ou validée par l'utilisateur.

## Architecture réellement raccordée

| Couche | Entrée / sortie / code | Statut logiciel |
| --- | --- | --- |
| Brut | `RawHealthRecord`, `ArchiveBatch`, pages et révisions immuables | Samsung SDK 1.1.0 réel et HC 1.1.0 réel ; aucune substitution par une estimation |
| Conversion | `TrustedHealthDisplay`, `DisplayEvidence` | valeur/unité source, valeur/unité normalisée, instant/offset, règle et provenance ; déterministe, sans LLM |
| Lignée | `SourceLineage`, `EventProjection` | origine déclarée, application, canal, appareil, identités/client ID, révision, dates et étapes de transport |
| Identité | `EventIdentityResolver` | décisions explicables, comparaisons multi-critères et regroupement prudent |
| Métriques | `EventMetricResolver`, `EventAccounting` | une valeur canonique éventuelle par métrique, alternatives intactes, conflits et totaux incomplets explicites |
| Épisodes | `HealthEpisodes`, `HealthDataWorkspace` | nuits, activités, mesures du jour, détails et séries chargés à la demande ; magasin commun Samsung/HC |
| Contexte | `SessionHealthContext`, `ActivityTimeline` | vraies séances guidées, actions horodatées, révisions du plan, interruptions facultatives et mesures reçues |
| Analyse | `EpisodeEvidenceQuery`, `HealthEvidenceAnalysis` | API structurée bornée, références personnelles, observations/tendances/hypothèses locales |
| Présentation | écrans Samsung et HC, vues partagées d'épisode/source/timeline | lecture normale humaine et diagnostic séparé ; graphiques sur séries existantes |
| Assistant | aucun raccordement | prompts, modèles, moteur conversationnel et comportement inchangés |

Health Connect est un **canal**. `dataOrigin.packageName` identifie l'application qui écrit ;
il ne prouve pas le fabricant ultime d'une mesure recopiée par Strava/autre plateforme.
Cette origine reste distincte du canal et de l'appareil. Une provenance absente reste inconnue.
Aucun nom d'application n'accorde à lui seul une qualité supérieure.

## Identité d'événement et absence de double compte

Règle `event-identity-1`. Le score est une note déterministe de règle, **pas une probabilité
calibrée**. Sortie : `SAME_SOURCE_DUPLICATE`, `SAME_REAL_EVENT_HIGH_CONFIDENCE`,
`SAME_REAL_EVENT_PROBABLE`, `AMBIGUOUS`, `DISTINCT`, facteurs et contradictions.

- Copie de transport : producteur déclaré et identité partagée attestée (ID/client ID),
  avec intervalle compatible. Deux corps bruts et deux traces d'import restent conservés.
- Observations complémentaires : chevauchement, début/fin, durée, type compatible, distance,
  vitesse, FC/cadence disponibles contribuent. L'égalité des distances n'est pas exigée.
- Événements consécutifs : intervalles disjoints exclus de la fusion. Deux courses séparées
  de deux minutes ne deviennent pas une seule course par leur proximité.
- Regroupement complet : chaque paire d'un groupe doit avoir une identité forte. Un record
  très long ne crée pas de pont transitif entre deux activités concurrentes.
- Incomplet/probable/ambigu : pas de fusion automatique ; les candidats restent auditables.
  `EventAccounting` refuse un total trompeur si l'identité est non résolue.
- Multisport : parent et segments ont des identités distinctes dans le contrat. Les segments
  SDK restent conservés et inspectables ; leur reconstruction universelle n'est pas achevée.

Les identifiants dérivés sont déterministes pour le même ensemble de sources. L'arrivée d'une
source peut changer l'identifiant d'un groupe ; la navigation conserve aussi une référence de
source pour retrouver la fiche. Ce ne sont pas encore des identifiants métier permanents de journal.

Le moteur travaille sur les têtes courantes : révision/suppression modifie le résultat dérivé,
jamais une ancienne page. L'audit de reconstruction est append-only et idempotent par empreinte.
Une reconstruction depuis les mêmes sources fournit les mêmes événements et valeurs, même si
l'ordre d'arrivée change. Aucune écriture automatique de séance dans l'ancien journal sportif.

## Choix par métrique, sans priorité globale fournisseur

Règle `metric-context-1`. La déclaration de rôle est nécessaire : appareil machine, montre,
ceinture, saisie confirmée. Une machine intérieure est pertinente pour sa distance/vitesse ;
une ceinture ou montre pour certaines mesures corporelles ; une validation utilisateur pour
charge/répétitions. Sans déclaration, le moteur conserve une qualité inconnue.

Le type Android `12` désigne une machine ; `13` désigne un accessoire et **ne reçoit pas ce bonus**.
Le client HC épinglé 1.1.0 ne déclare dans son AAR que les anciens types 0–8 : l'identification
machine est préparée si ce code est effectivement reçu, **pas promise sur Galaxy**. Le package
Technogym seul ne permet pas de l'inventer.

Divergence > 15 % entre valeurs de même rang : pas de moyenne, pas de choix canonique arbitraire.
Une préférence de contexte peut subsister avec un conflit explicitement signalé. Toutes les
alternatives, conversions et références restent consultables. Les valeurs physiquement
impossibles restent brutes/alternatives mais ne sont pas sélectionnées (ex. distance négative,
SpO₂ hors 0–100). Aucune borne clinique générique sur la FC ; altitude/température négatives possibles.

## Ingestion, reprise et données tardives

**Samsung** conserve le vrai adaptateur SDK, le lecteur direct de diagnostic et les anciennes
archives AES-GCM. Flux normal : sélection/familles/GPS distinct → autorisation → fenêtres de
28 jours et pages automatiques → bilan → une confirmation. Les changements, suppressions et
lectures associées au sommeil passent par les mécanismes existants, avec checkpoints durables.

**Health Connect** utilise les 40 mappings fitness déjà compilables. Aucune réécriture des
unités par l'UI. Permissions READ demandées seulement pour les familles choisies ; historique
au-delà de 30 jours séparé et conditionné à la capacité. Pas de READ/WRITE routes GPS HC dans ce lot.
Les familles nouvelles dépendent du support réel Android/HC et des données des producteurs.

Un jeton Changes est réservé **avant** le snapshot. La lecture du snapshot et des changements
rejoint le même staging chiffré. Les mutations ordonnées sont fractionnées sans inverser deux
révisions du même ID. Page et curseur sont atomiques ; confirmation et avancement du checkpoint
sont atomiques avec contrôle de concurrence. Un tombstone HC peut utiliser l'ID seul quand il
vient de la chaîne Changes vérifiée ; aucune date de suppression fournisseur n'est inventée.
Un snapshot ancien ne ressuscite pas une suppression connue. Les imports répétés ne créent pas
autant d'événements, et une source tardive peut enrichir une séance déjà reconstruite.

Expiration Changes : arrêt explicite, données conservées, bouton de relecture qui réserve un
nouveau suivi. Une lacune de suppressions est signalée ; une absence dans un snapshot n'est
jamais interprétée comme une suppression. Révocation : arrêt, pas de confirmation implicite.
`onStop` met la lecture en pause ; réouverture puis « Reprendre » poursuit le staging.

Synchronisation automatique **facultative**, consentie à la confirmation, à l'ouverture/retour
de l'écran de la source, espacée d'au moins 15 min. Pas de Worker permanent, pas de surveillance
fermée, pas de promesse de temps réel. Le contexte de séance relit les données locales à
l'ouverture/retour de sa timeline ; il ne fait pas de polling de capteurs Samsung.
Une donnée publiée seulement en fin de séance est rattachable après import/sync.

## Sessions Programme Sport et timeline

`Session.initialPlan` garde la prescription initiale. Le journal conserve les actions datées,
les changements/annulations avec plan révisé et les annotations (gourde, toilettes, attente
machine, discussion, déplacement, autre). Les anciennes sessions restent décodables avec les
champs optionnels par défaut. Pas de migration destructive du journal principal.

- **Prévu** : prescription initiale et versions successives ; jamais une réalisation.
- **Observé** : ce qu'une source a enregistré, y compris une plage de FC non classifiée.
- **Inféré** : effort compatible avec le bloc actif, absence de validation manuelle explicite.
- **Confirmé** : action/annotation utilisateur directe, avec sa référence de journal.

Repos prévu 120 s / intervalle entre actions 170 s : les deux restent distincts ; cause inconnue.
Un oubli de clic n'est pas un exercice non réalisé. La FC seule ne permet ni répétitions, ni
charge, ni nom d'exercice. Une variation cardio concordante avec une session active peut
produire une hypothèse d'effort, sans confirmer une série. Une annotation banale ne devient
pas de la fatigue. Une ancienne session non clôturée ne sert pas indéfiniment de contexte.

Recherche des sessions : uniquement les têtes `session`, lots de 100, limite 20 000 têtes /
16 MiB décodés / 200 résultats par défaut. Pas de dépendance à l'extension SQLite JSON1 :
un test natif a révélé que `json_extract` n'était pas disponible dans cet environnement.
Un index d'intervalle dédié au journal reste une optimisation future si cette borne est atteinte.

## Sommeil, activités et analyses

Les nuits regroupent chronologie des stades et mesures associées effectivement présentes.
Deux fournisseurs ne doublent pas le temps endormi : une chronologie cohérente est retenue,
les autres restent en audit. Une couverture de stades partielle ne devient pas une nuit courte.
FC, SpO₂, HRV, température et respiration restent distinctes ; delta de température ≠ absolu.
Activités : durée/distance/FC/vitesse/cadence/puissance/altitude disponibles, séries et sources,
divergences, contexte Programme Sport, valeurs exactes et JSON complet derrière diagnostic.
GPS Samsung est conservé seulement si opt-in ; pas de nouvelle carte GPS ni de tracé inventé.

La requête UI initiale compare les deux moitiés de la période : sommeil à phases complètes et
FC à classification source, vitesse (classes 0,5 m/s) et durée (classes 15 min) comparables.
La reprise a corrigé un défaut réel : les références pouvaient mélanger des méthodes de mesure.
`declared-measurement-method-1` sépare désormais canal, famille, application, appareil déclaré
(ID/modèle/fabricant/type), méthode d’enregistrement, SDK, mapper et règle de calcul.
Cette séparation vaut pour les courbes, la FC et la chronologie de sommeil sélectionnée.
IDs de records, révisions, dates d’import et client IDs ne fragmentent pas les références.
Une métadonnée manquante reste inconnue : même clé ne prouve pas le même capteur physique.
Les tests opposent changement de capteur et amélioration répétée à méthode constante.
Terrain/météo/ressenti absents sont dits inconnus. L'API structurée accepte aussi performance,
RPE, HRV, etc. dans ses tests, mais tous ces extracteurs ne sont pas encore raccordés aux vues.

Baselines : médiane et dispersion absolue médiane personnelles. Trois références et trois
observations récentes sur trois jours avec concordance répétée peuvent produire une tendance
descriptive. Une observation isolée reste utilisable sans devenir surentraînement/pathologie.
Des signaux convergents peuvent produire une **hypothèse**, même sans certitude absolue.
Aucune causalité automatique ; aucune adaptation de programme appliquée. Seuil d'action et
nature de conclusion figurent dans les résultats. Pas de SQL libre ni base donnée au LLM.

## Stockage, migrations, sécurité

SQLCipher indépendant, clé enveloppée Android Keystore, dossier privé `noBackup`, mêmes noms de
base/clé qu'au run 47. Schéma 1→2 transactionnel : index de temps/type/statut, index des records
en attente, audit des dérivations et comptage des octets. Pas de reset en cas d'échec.

Archives run 44 : copie idempotente après lecture/authentification AES-GCM ; originaux inchangés.
Migration interrompue : transaction annulée, reprise au prochain essai. Import en attente :
curseur et pages conservés. Métadonnées corrompues : erreur explicite, aucune base neuve.
Enveloppe absente sur base existante : refus **avant** création d'une clé. Enveloppe invalide :
conservée pour diagnostic ; pas de génération silencieuse. SQLCipher/Keystore réel, coupure
électrique et invalidation biométrique matérielle restent à tester sur Galaxy.

Les dérivations, tokens, paramètres de sync et références persistantes de navigation sont
également sensibles et restent chiffrés. SavedState porte seulement références opaques,
indices, onglets, période/familles, pas de payload santé. `FLAG_SECURE` reste actif : captures
bloquées et aperçu récent masqué ; ce n'est pas une perte de navigation.
Aucun log/payload/crash upload/LLM ajouté ; erreurs UI rédigées sans exception brute.
Aucun nouveau fichier temporaire clair de santé. L'ancien journal session conserve sa politique
de sauvegarde existante ; la nouvelle archive santé reste exclue des sauvegardes générales.

Suppression locale totale seulement par action explicite confirmée, clés/fichiers ciblés ;
aucun effacement effectué par ce cycle. Tombstone source ≠ purge physique. Pas de sauvegarde
portable de cette nouvelle archive : une désinstallation/perte de clé peut la rendre illisible.
Ne pas désinstaller pour la recette. Pas de promesse de sécurité absolue sur appareil compromis.
Voir le [complément de menace](THREAT-MODEL.md).

## Bornes et performances

| Limite | Comportement |
| --- | --- |
| Import sélection ≤ 3 660 jours ; fenêtres 28 jours ; tâches ≤ 50 000, métadonnées ≤ 1,5 MiB | arrêt explicite si impossible, pas de prétendue complétude |
| Page ≤ 8 MiB, 250 mutations, chunks SQL 256 KiB ; Changes HC ≤ 10 000 mutations par réponse | rejet sans troncature ; allocations internes fournisseur avant retour non maîtrisables |
| Archive brute logique ≤ 1 GiB / 100 000 pages | pause/erreur ; pas de purge automatique pour faire de la place |
| Audit dérivé ≤ 64 MiB ; entrée 256 KiB / lot 8 MiB | audit indisponible signalé ; lecture brute et nouvel import restent possibles |
| Vue ≤ 10 000 records par défaut, 64 MiB de pages décodées | réduire la période ; aucune valeur manquante transformée en zéro |
| Index des jours ≤ 1 million de lignes ; rapprochement 20 000 observations / 200 000 comparaisons | arrêt explicite, pas de total incomplet présenté comme complet |
| Détail ≤ 200 000 points par record / 1 million par reconstruction | ouvrir une période plus petite ; brut toujours conservé |
| Graphes décimés pour affichage ; valeurs exactes paginées | décimation seulement visuelle, jamais stockage/analyses |
| Analyse ≤ 10 000 points / 366 jours / 12 résultats par défaut | rapport indique sa borne ; références et données complètes restent locales |
| Diagnostic imports 100 derniers ; révisions 100 dernières ; listes 20, timeline 30 | limite annoncée, pagination visuelle distincte de pagination fournisseur |

Test synthétique exécuté : **3 ans, 3 756 records, 1 576 800 points cardio à une minute,
1 095 pages, 122 903 903 octets bruts**, sommeil quotidien, pas et activités hebdomadaires
avec trois observateurs. Sur SQLite natif de cet environnement : staging 2496 ms,
confirmation 4521 ms, vue 30 jours 100 ms, détail d'une nuit 40 ms. Heap après test
514211296 octets (plafond JVM 3221225472), **pas une mesure du pic mémoire**.
Ces chiffres ne mesurent ni SQLCipher, ni la batterie, ni les performances du Galaxy.
L'aperçu filtre les types utiles et ne charge pas toutes les séries ; détail à la demande,
requêtes groupées par lots de 400 et décodage unique par page. Confirmation volumineuse reste
une transaction potentiellement longue ; test physique/disque plein restent requis.

## Preuves et validation

Les fixtures sont explicitement SYNTHETIC. Suites : `EventIdentityTest`, `EventReconstructionTest`,
`HealthReasoningTest`, `HealthEpisodesTest`, `TrustedHealthDisplayTest`, `HealthDataStoreTest`,
`HealthConnectDataImportTest`, `HealthSchemaMigrationTest`, `HealthKeyRecoveryTest`,
`HealthSessionContextTest`, `HealthSessionJourneyTest`, `HealthMultiSourceJourneyTest`,
`SamsungUpgradeJourneyTest`, `SamsungReadableArchiveTest`, `SamsungEpisodesJourneyTest`,
`HealthVolumeTest`, et tests existants adaptateur/archives/conversion/navigation/session.

Gate local transversal après reprise : 66 tests domaine, 843 moteur, 3 contenu, 110 connecteurs et
24 stockage réussis. Les suites UI sélectionnées ont révélé les défauts/tests décrits ci-dessous ;
les correctifs ont été revalidés en un passage groupé : **213 cas UI réussis**,
soit **1 259 tests Kotlin/JVM**, sans échec ni cas ignoré. Le lint Preview passe
avec 27 avertissements non bloquants. Voir `VALIDATION-MEGA-LOCAL.json`. Les 12 contrôles statiques
et 154 tests Python passent. Résultat consolidé et niveau CI dans HANDOFF.
**Livraison finale : run 48 / 37154334644 réussi**, source exacte
`607ed6898e3b885d532d7707e37115665b76757d` ; **1 258 tests CI** réussis, sans échec ni cas ignoré
(le test de charge reste local). Rapport intégral `VALIDATION-MEGA-CI.json`.
Lint/assemblage/signature réussis ; un seul APK signé avec la clé Preview historique,
source/signature/SDK et audit **22/22** revérifiés après téléchargement. Manifeste et SHA dans
HANDOFF. Aucune validation physique Galaxy acquise par ces contrôles.
Rendus Robolectric natifs 411×891, 360×640, police 130 % ; ce ne sont pas des captures Galaxy.
La simulation de recréation Activity ne vaut pas une destruction réelle du processus Android.

## Limites fonctionnelles assumées

- Pas de capteur live, Worker fermé, HC GPS, export portable de l'archive ni accès Assistant.
- Les sources théoriques Garmin/Polar/Coros/Zwift/etc. entrent par HC si présentes ; aucun SDK
  de ces marques ajouté. Le producteur ultime peut rester inconnu.
- Classification/segmentation multi-sport universelle, rapprochement GPS réel et correction
  manuelle d'une association ambiguë sont préparés dans le modèle, pas tous raccordés.
- Pas d'adaptation automatique, pas de diagnostic, pas de causalité fabriquée.
- Ne pas basculer toutes les statistiques historiques de l'app vers ce nouvel index avant
  recette physique et migration explicite du journal ; les nouvelles vues évitent le double compte.

## Références officielles vérifiées

[Changes HC](https://developer.android.com/health-and-fitness/health-connect/sync-data),
[HealthConnectClient](https://developer.android.com/reference/androidx/health/connect/client/HealthConnectClient),
[Metadata](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/metadata/Metadata),
[Device Android](https://developer.android.com/reference/android/health/connect/datatypes/Device),
[Device AndroidX](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/metadata/Device).
Types compilés également vérifiés dans les AAR officiels locaux. Documentation ≠ observation Galaxy.

## Défauts révélés par le gate transversal

Reprise : audit Git bloqué par l’URL synthétique `example.invalid` du test de rejet des
identifiants dans les URL SDK (fichier déjà présent depuis le run 42). Revue du fichier entier :
aucun identifiant réel. Ajout du seul triplet chemin/règle/empreinte à la liste des fixtures,
sans modifier le scanner ni désactiver les hooks.

- Recherche de sessions : JSON1 absent dans SQLite natif → requête de têtes et décodage par
  lots bornés ; même chemin sur la production, sans nouvelle dépendance SQLite facultative.
- Protection des fenêtres : le shell pouvait retirer FLAG_SECURE demandé par une route santé
  lors d'une recomposition. `HealthWindowPrivacy` arbitre verrou + propriétaires imbriqués ;
  test de recomposition, sortie d'un enfant et verrou toujours actif.
- Audit dérivé : budget/erreur distincts du chemin brut ; une panne ne désactive ni lecteur
  éprouvé ni nouvel import. La vue dit explicitement que l'audit n'a pas été enregistré.
- Instant de série HC : prendre `sample.time`, pas le début du record, dans la preuve de
  conversion. Test UI de l'instant exact et de l'offset de début du record conservé.
- Suite Robolectric : singleton AndroidViewModelFactory gardait l'Application d'un cas
  précédent (séance précédente visible dans une autre suite). Réinitialisation du singleton
  **dans TestSportApplication uniquement**, application de test vérifiée par identité.
- Tests de reset : Android Keystore absent sur JVM, explicitement remplacé pour ce test de
  journal/formulaire/cache uniquement. Ce test ne revendique pas la purge matérielle de clés.
- Test de session : attendre un flux sans drainer la boucle UI bloquait l'observation du résultat ;
  attente de l'état rendu, puis preuve de l'annotation dans la timeline et après recréation.


## Correspondance des scénarios exigés

| Scénario | Preuve synthétique principale |
| --- | --- |
| Samsung direct + copie HC | EventReconstructionTest / EventIdentityTest : deux bruts, un événement |
| Samsung + machine complémentaire | EventReconstructionTest + parcours HealthMultiSource : 4,82/5,00 km conservés |
| Garmin 4,99 / Samsung 5,02 / Strava 5,01 | EventIdentityTest : trois horodatages, une course |
| Deux courses adjacentes | EventIdentityTest / EventReconstructionTest : deux événements |
| Segments multisport | EventIdentityTest : contrat parent/segments distincts ; projection universelle encore partielle |
| Horaires légèrement décalés | EventIdentityTest : facteurs de bornes/chevauchement, pas d'égalité exigée |
| Distance très divergente | EventIdentityTest : conflit audité, préférence conditionnelle ou canonique absente |
| Source tardive / reconstruction | EventReconstructionTest / HealthReasoningTest : recalcul idempotent, brut intact |
| Révision / suppression | HealthDataStoreTest / HealthConnectDataImportTest : Changes ordonnés, tombstones, pas de résurrection par snapshot |
| Provenance incomplète | EventIdentityTest : candidat, pas de fusion certaine |
| Nuit + SpO₂ + température | EventReconstructionTest / SamsungEpisodesJourneyTest : chronologie unique et séries distinctes |
| FC seule / FC + pas | EventReconstructionTest : inconnu vs activité quotidienne probable, sans escaliers inventés |
| Programme concordant / contradictoire | HealthReasoningTest / HealthSessionJourneyTest : observé/inféré, contradiction conservée |
| Clic de série oublié | HealthReasoningTest : hypothèse d'effort, aucune répétition inventée |
| Repos plus long | HealthReasoningTest : 120 s prévus / 170 s entre clics, cause inconnue |
| Dix réimports | EventIdentityTest / HealthConnectDataImportTest : pas de dix événements ni de dix preuves indépendantes |
| Surinterprétation / paralysie | HealthReasoningTest : cas isolés descriptifs, tendances répétées et hypothèses convergentes possibles |
| Conversions / DST / unités inconnues | TrustedHealthDisplayTest et audit UI : aller-retour linéaire, instants exacts, inconnu non deviné |

Vérification du périmètre Assistant en lecture seule : aucune dépendance ajoutée de ses classes
vers `healtharchive`, aucun champ de contexte nouveau consommé par ses extracteurs ; `session`
n'appartient pas aux kinds autorisés de sa recherche brute `MemoryQuery`. Aucun outil LLM nouveau.
