# Archive santé personnelle — architecture et ingestion

> **Intégration après 0.43 :** le SDK est maintenant raccordé à Android sur `chatgpt/samsung-health-android-043`. L’état courant et les preuves sont dans [INTEGRATION-043.md](INTEGRATION-043.md). Les mentions « à raccorder / après 0.43 / hors Gradle » ci-dessous décrivent le WIP historique et ne constituent plus un motif de report. Aucune lecture Galaxy n’est revendiquée.

Révision : 2 octobre 2026. Décision de ce chantier : conserver toute information autorisée et
accessible, avec sa provenance, sans la conditionner à une utilité immédiate. La consigne
utilisateur actuelle remplace l'arbitrage « deux données utiles » du 22 septembre dans
`DECISIONS.md`. Ce fichier historique, les lois et la passation principale ne sont pas modifiés.

## État réel du code à la base

- `HealthCategory` : six catégories (exercice, poids, pas, sommeil, FC repos, HRV).
- `AndroidHealthGateway` : lectures paginées, 250 éléments/page, limites 5 000 enregistrements
  et 29 jours par fenêtre ; agrégats journaliers pas/sommeil ; séance simplifiée sport/durée.
  Les stades, séries cardio/vitesse/cadence/puissance et routes ne sont pas conservés.
- `HealthSynchronizer` : jeton réservé avant snapshot, pages de changements, checkpoint atomique,
  suppressions en attente de confirmation, reprise et relecture si jeton expiré. Base solide à
  réutiliser dans un adaptateur, sans changer son comportement pendant la 0.43.
- `EncryptedHealthSyncStore` : staging JSON chiffré AES-GCM Keystore, limité à 5 000 changements.
  `EncryptedDatabase` : Room/SQLCipher, aucune récupération destructive ni repli clair.
- `HealthSourcePriority` : choix Samsung pour certaines similarités et règles métier limitées.
  **Cette préférence ne constitue pas une preuve d'identité.** Elle ne doit pas piloter la fusion
  de la nouvelle archive. Le nouveau code produit au plus un candidat à vérifier.
- Écran HC : consentements six types, revue/confirmation, 7/14/28 jours ; ni historique étendu ni
  GPS. Son texte promet actuellement qu'aucune donnée HC n'est envoyée à une IA. Il faut une
  évolution explicite de ce texte et du consentement avant un raccordement analytique au modèle.
- Les anciens tests prouvent leur code/mappings simulés, pas l'alimentation réelle par Samsung.

## Frontières et statut du nouveau code

| Zone | Ce qui existe | Ce qui n'est pas encore raccordé |
| --- | --- | --- |
| domain-model/healtharchive | clés par fournisseur/type/ID, enveloppe brute, provenance, temps ISO, curseurs, tombstones, contrat transactionnel | nouvelle base Room et migration |
| connectors/healtharchive | 40 mappings HC explicites, lecteur snapshot réel compilé 1.1.0, ingestion par pages, révisions/doublons prudents, API analytique bornée | instance du client Android, choix/permissions UI, Worker, adaptation des Changes HC |
| connectors/src/samsungHealth | SDK fourni 1.1.0 : 15 snapshots/changes, 20 agrégations, profil, relations sommeil, GPS opt-in compilés | source set Gradle inactif ; service Android, DeviceManager, relations persistées et orchestration à raccorder |
| data-local/healtharchive | codec borné, journal de pages en attente AES-GCM, reprise après redémarrage, détection d'altération et de trou interne | injection Keystore Android, purge sélective, compactage et stockage canonique indexé |
| Assistant | aucun fichier modifié | appel du moteur local depuis les outils de l'Assistant après fin 0.43 |

**Le journal WIP est un staging chiffré de pages, pas la base multi-annuelle finale.** Il relit
le journal pour vérifier chaque append : coût cumulatif quadratique, maximum 100 000 fichiers.
Il ne faut pas l'activer comme dépôt permanent de millions d'échantillons. Cette limite explicite
permet de tester persistance/cursor/intégrité sans migrer la base utilisée par Claude.

## Chemin de données

```mermaid
flowchart TD
  A["HC / Samsung autorisés"] --> B["Pages brutes en attente chiffrées"]
  B --> C["Revue et confirmation"]
  C --> D["Archive brute versionnée"]
  D --> E["Normalisation / index local"]
  E --> F["Requête structurée et bornée"]
  F --> G["Résumé avec preuves"]
  G --> H["Modèle local"]
  E --> I["Calculs dérivés versionnés"]
  I --> F
```

Les données en attente ne deviennent pas automatiquement des faits confirmés. L'autorisation
Android/Samsung autorise une lecture ; elle ne remplace pas la confirmation d'import déjà
exigée par le produit. Une future autorisation de collecte continue doit décrire explicitement
familles, période, stockage, conservation et possibilité de retrait.

## Schéma cible, à migrer seulement après le cycle Claude

Dans une base privée SQLCipher, mêmes principes de clés système que `EncryptedDatabase` :

| Table proposée | Identité / contenu | Index / relations |
| --- | --- | --- |
| health_raw_revision | provider, type, external_id, revision_id, captured_at, source_updated_at, source_version, mapper_version, payload_schema, statut, payload brut | UNIQUE(provider,type,external_id,revision_id) ; pas d'ID dérivé de la seule valeur |
| health_raw_head | clé externe, revision active, statut confirmé/supprimé/conflit | index type+start/end ; FK révision |
| health_source | transport, application origine, appareil identifiant/modèle/type, méthode de mesure, versions fournisseur/SDK | conservation des champs absents et chaîne d'origine attestée |
| health_sample_chunk | raw_revision, série, chunk_index, premier/dernier instant, unité, nombre, contenu chiffré ou BLOB dans SQLCipher | UNIQUE(revision,série,chunk) ; séquence complète et empreinte avant activation |
| health_normalized | raw_revision, metric_id, valeur, unité normalisée, début/fin, flags qualité | index metric_id+instant ; record/mesure fournisseur séparé du calcul app |
| health_derived | formule/version, paramètres, fenêtre, calculé à, références sources/révisions, valeur, unité, incertitude | invalidation si une source change/disparaît |
| health_identity_link | deux clés externes, preuve, confirmation, règle/version, instant | relation réversible ; données brutes conservées |
| health_ingestion | fournisseur/type/fenêtre/permission-scope hash, génération, token opaque, dernière page, statut, bornes d'historique constatées | CAS et commit atomique avec les pages |
| health_tombstone | clé externe, détection locale, éventuel temps suppression fournisseur, politique de purge | aucune valeur brute dans une preuve de purge |
| health_import_audit | décision, règle/version, références, avant/après, résultat | audit chiffré ; pas un log Logcat |

Les timestamps ISO du WIP gardent les nanosecondes HC ; la base peut séparer epoch_second et
nano pour l'index. Ne pas convertir tout en millisecondes sans conserver l'original. L'offset
de départ et celui d'arrivée peuvent différer lors d'un changement d'heure ou voyage. La date
locale d'Energy Score doit conserver sa sémantique jour + fuseau, pas seulement minuit UTC.

Le `fields` JSON est une projection des champs **exposés par le SDK**, pas une copie binaire de
la base Samsung. Les champs futurs inconnus sont conservables dans l'enveloppe brute ; un type
SDK non mappé provoque une erreur explicite au lieu d'une conversion `toString` ou d'une perte
silencieuse. Une mise à jour du SDK nécessite une revue du mapping. Les 40 mappings HC portent sur
1.1.0 ; les ajouts HC 1.2 sont inventoriés séparément. Samsung 1.1.0 est désormais compilé
contre l'AAR fourni : voir SDK-ADAPTER.md pour le périmètre et les unités restant incertaines.

## Ingestion exhaustive et reprise

1. Inventaire des capacités réelles : version, feature, permission par famille, disponibilité,
   limites de licence, plus première/dernière mesure accessible. « refusé », « non supporté »,
   « aucune donnée » et « erreur » restent quatre résultats distincts.
2. Choix de familles et période. READ uniquement. Historique et background sont deux opt-ins
   séparés. Les routes GPS requièrent un consentement distinct ; le lecteur WIP les exclut.
3. Pour HC continu : réserver un Changes token **avant** snapshot, séparément par type. Lire les
   fenêtres en petites tranches contiguës et pages de 250. L'identité du lecteur WIP inclut type,
   fenêtre et politique route via un hash ; ne pas réutiliser un pageToken sur une autre requête.
4. Conserver toutes les pages acceptées avec leurs révisions/provenances. Chaque commit contient
   les données et le curseur suivant. Vérifier les permissions avant l'IPC et avant sauvegarde.
   Cancellation/exception se propage ; pas de résultat « succès vide ». Ne pas avancer le curseur
   lorsqu'une page échoue. Une révocation après le dernier contrôle reste une course possible :
   une notification de retrait et une purge du staging sont à intégrer.
5. Drain des changements après snapshot, idempotence par clé/révision ; gérer les tombstones même
   pour une mesure hors fenêtre mais déjà connue. Des modifications multiples du même ID dans
   une page doivent être scindées en sous-transactions ordonnées sans perdre le cursor fournisseur.
   **Changes HC enrichi reste à écrire.** Samsung Changes est compilé avec une mutation par page
   pour conserver les événements répétés d'un UID ; IPC et débit Galaxy non validés.
6. HC token inutilisé expirant sous 30 jours : rebootstrap explicite avec nouvelle génération et
   rapprochement des IDs. L'absence dans une relecture n'est jamais une suppression ; distinguer
   permission retirée, rétention source, intervalle exclu et vraie suppression. Conserver le gap
   de connaissance ; ne pas affirmer que toutes les suppressions anciennes ont été récupérées.
7. Samsung : `readData`, `aggregateData`, `readAssociatedData`, `readChanges` selon DataType.
   Changements filtrés par Instant de modification ; garder une borne haute de run, un recouvrement
   de sécurité et les identifiants vus à la frontière. Ne pas avancer au simple `now` si la réponse
   n'est pas exhaustive. Builders et pagination compilés/testés avec l'AAR réel et fixtures synthétiques ; comportement
   du service et limites historiques à valider sur Galaxy.
8. Backfill sur plusieurs années : `HistoryWindows` ne jette pas les années anciennes. À exécuter
   avec budget batterie/temps/stockage, pause/reprise explicites, sans changer les dates de mesure.

### Séries et gros volumes

Aucune moyenne n'écrase les échantillons. Une heure à 1 Hz représente 3 600 points par métrique ;
à raison d'une heure/jour pendant dix ans, ~13,1 millions de points par métrique (ordre de grandeur,
aucune mesure de capacité Galaxy). Stocker par chunks, conserver ordre/instants/unités/valeurs/nulls,
lien à séance et provenance. Compression bornée éventuelle avant chiffrement, jamais extraction
ZIP générale d'un import non fiable. L'index final doit permettre les dix dernières minutes d'une
séance sans relire toutes les années.

WIP : 8 MiB par page, 250 mutations/page, profondeur JSON et nombre de nœuds limités. Au-delà,
échec explicite et cursor inchangé ; **pas de troncature**. Le découpage de très grosses séries
individuelles est encore à implémenter avant activation. Un SDK qui renvoie déjà un objet géant
peut allouer avant ce contrôle : plafond IPC/protection mémoire à tester sur appareil.

## Identité, révisions et priorité

- Clé : fournisseur/transport + type + identifiant externe. Même ID Samsung et HC n'est pas une
  preuve de même événement. Une app qui relaie une autre ne garantit pas la conservation du clientId.
- Même clé/contenu source : replay idempotent. Empreinte indépendante de la date d'import et de notification Changes, incluant
  les données et provenance source. Champs objet triés ; ordre des séries préservé.
- Version client comparable seulement avec même writer/clientId ; sinon date modification fournie.
  Même version/date avec contenu divergent : conflit conservé. L'heure d'import ne tranche pas.
- Tombstone + snapshot : résurrection interdite. Un UPSERT Changes exige un sourceChangedAt
  strictement supérieur au sourceDeletedAt ; temps source absent → conflit, ancien/égal → bloqué.
  L'ordre de transport seul ne suffit pas. Ces horodatages distincts sont archivés ; la tête
  canonique persistée reste à raccorder, sans effacer correction manuelle ou autre source.
- Chevauchement temporel, durée, type sport, distance, profil de FC et device peuvent produire un
  **candidat**, jamais une fusion automatique. Samsung ExerciseType/HC ExerciseSessionRecord sont
  comparables sémantiquement, pas identiques par définition. Une confirmation produit LinkReceipt.
- Choisir une source préférée par métrique après rapprochement prouvé ; conserver les alternatives
  et conflits. Ne pas moyenner des mesures contradictoires, ne pas sommer deux agrégats quotidiens.
- Les données fournisseur estimées (calories, VO₂ max, composition impédance, scores) restent brutes
  du point de vue ingestion, avec méthode/origine. Elles ne deviennent pas des mesures directes.

## Recherche pour l'Assistant

`HealthRetrieval.plan` sépare familles initiales et familles de suivi. Une question foulée commence
par course/charge/douleurs ; sommeil/HRV/FC repos/Energy Score nécessitent une seconde requête.
`HealthQuery` refuse fenêtre >366 jours, >10 000 points et périmètre excessif ; une comparaison
multi-annuelle devra demander des résumés agrégés bornés, pas lever ces limites arbitrairement.
`LocalHealthQueryPort` doit lire **uniquement les têtes confirmées, actives et canoniques**, via
SQL paramétré/indexé sous transaction cohérente. Pas de SQL fourni par le modèle.

Le WIP calcule des statistiques descriptives et Pearson sur paires fournies, conserve révisions,
borne 16 métriques/32 références et signale données manquantes/troncature. Les valeurs extrêmes
ou unités inconnues restent archivées mais exclues de la normalisation avec un motif. Les bornes
sont techniques larges, pas des seuils médicaux. Un résumé n'intègre ni commentaire libre ni GPS.

| Besoin futur | Requête interne proposée | Calcul / conditions |
| --- | --- | --- |
| dernières courses | sessions sport=course, ordre descendant, limite | durée/distance et séries disponibles, provenance |
| 4 semaines vs 4 précédentes | deux fenêtres explicites | mêmes métriques/unités/sources, couverture comparable |
| tendance HRV | points RMSSD + méthode/appareil | médianes journalières ; changements de méthode séparés |
| sommeil avant bonnes/mauvaises séances | join sommeil→séance selon offsets et fin réelle | définition de performance et fenêtre explicites ; échantillon/confondants |
| douleur selon séance | observations confirmées + taxonomie corps | pas d'inférence de diagnostic ; temporalité et charge |
| cadence à allure équivalente | jointure temporelle bornée vitesse/cadence | tolérance écrite, exclusions pauses, pentes ; pas rééchantillonnage caché |
| FC à allure équivalente | FC/vitesse/pente dans séances comparables | température, fatigue, capteur et coverage signalés |
| composition/poids | séries par métrique/méthode/appareil | ne pas fusionner masse musculaire %, kg et masse maigre |
| reprise après arrêt | intervalle sans activité observée | absence de données ≠ arrêt confirmé ; question utilisateur si doute |
| expliquer une question | inventaire capacités et couverture | demander seulement les familles manquantes pertinentes |

Ces recherches métier détaillées sont des **contrats à raccorder**, pas des fonctionnalités
Assistant livrées. Le Pearson WIP n'est pas une preuve causale, ni un test de significativité ;
appairage, indépendance des séances, saisonnalité, sélection, valeurs manquantes et autocorrélation
restent à contrôler. `FindingKind` distingue observation/tendance/corrélation/hypothèse/insuffisant ;
`causalityEstablished=false` dans les calculs fournis. Un modèle ne peut pas le transformer en vrai.
