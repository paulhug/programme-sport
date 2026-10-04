# Modèle de menace — archive santé mono-utilisateur

## Mise à jour du cycle post-run49 — corrections et sauvegarde portable

Les anciennes lignes « pas encore d’export portable » décrivent les checkpoints précédents.
Le mécanisme de ce cycle est détaillé dans [SAUVEGARDE-PORTABLE-RUN50.md](SAUVEGARDE-PORTABLE-RUN50.md) :
parties PSBACKUP existantes, manifeste authentifié, fichiers temporaires seulement chiffrés,
validation complète dans une transaction SQLCipher, priorité aux données déjà présentes,
confirmation système et reçu durable. Les corrections sont dans le même stockage chiffré et
n’entrent ni dans SavedState ni dans les diagnostics SDK.

La preuve locale distingue les tests JCA du conteneur, SQLite natif synthétique, Compose avec
police 130 %, contrôles statiques et mesures JVM. Elle ne prouve pas le comportement réel du
sélecteur SAF, des biométries, de SQLCipher/Keystore sur Galaxy ou de la consommation maximale.
Les sources Android et OWASP primaires sont liées dans le document ; aucun label de certification.
Le centre commun acquiert également la protection de fenêtre avant d’exposer dates et bilans.
Les empreintes des corrections ponctuelles et types personnels restent dans SQLCipher ; aucune
valeur source ne passe dans l’historique technique expurgé. Une nouvelle valeur fournisseur ne
réutilise pas silencieusement une exclusion ancienne. Le dialogue de récupération est sécurisé,
défilable et ne restaure pas la phrase lors d’une recréation. Les trois phrases de tests sont
explicitement SYNTHETIC et reconnues par empreinte exacte dans le contrôle de secrets ; aucun
mot de passe utilisateur/service/signature n’est autorisé par ces exceptions de fixtures.
Pas de format ZIP, de chemins extraits, de SQL fourni par l’archive, d’activation cloud ni d’export
réel sans geste utilisateur. Deux fichiers complémentaires sont nécessaires pour journal + santé.

### Vérification du binaire livré Run50

Source `1e0c66c`, APK SHA-256
`5d0489e76c11128bfbd80e5d03220a64f59d3cb1ae4ca17f54137b001dbded8e` : signature historique,
identité/source, audit statique APK 22/22 et 21 composants réels vérifiés après téléchargement.
Les rapports sont dans `docs/evidence/samsung-run50/delivered-*.json`. La CI signée a réussi
ses 1 366 tests sélectionnés ; le gate local complet comprend 1 679 tests. Aucun trafic réseau
Galaxy, secret matériel ou stockage réel du propriétaire n’a été observé pour ces preuves.
Pointeur SDK neutralisé après lecture par le runner ; nettoyage éphémère réussi. Aucun secret
de signature modifié et aucune suppression serveur du blob SDK non référencé revendiquée.


## Historique du méga-cycle — 3 octobre 2026

Cette section décrit le code du 3 octobre ; la section post-run49 ci-dessus et les documents
liés font référence pour les corrections et sauvegardes désormais raccordées. Aucun audit externe ni test de résistance physique Galaxy n'est revendiqué.

| Frontière nouvelle | Protection codée / vérification | Limite réelle |
| --- | --- | --- |
| Archive et dérivations multi-sources | SQLCipher/Keystore, `noBackup`, indices/tokens/choix/audit chiffrés ; aucun fallback clair | Tests de transactions sur SQLite natif ; chiffrement et clés matérielles à recetter Galaxy |
| Anciennes données | copie AES-GCM authentifiée idempotente, originaux inchangés ; schéma 1→2 transactionnel | Corruption/clé absente bloquent avec conservation ; pas de réparation automatique inventée |
| Enveloppe de clé | préflight avant création Keystore, refus si base existante sans enveloppe, refus format invalide | Tests négatifs avant Keystore ; invalidation matérielle non simulée comme preuve |
| Données reçues sans validation | staging chiffré autorisé par le propriétaire, confirmation globale ; auto seulement opt-in enregistré | Arrêt à révocation/expiration ; conserver le staging n'autorise pas une confirmation implicite |
| Provenance trompeuse | canal/application/appareil séparés ; identifiant partagé nécessaire pour copie certaine ; facteurs/version auditables | Origine HC n'identifie pas toujours le producteur ultime ; similarité n'est pas une preuve absolue |
| Double compte / altération de sens | canonique par métrique, alternatives brutes conservées ; ambiguités empêchent totaux complets | Les anciennes statistiques du journal ne sont pas migrées automatiquement |
| Inférences | prévu/observé/inféré/confirmé ; pas d'Assistant, SQL libre, upload, adaptation ou causalité automatiques | Une hypothèse locale peut être erronée et doit rester révisable |
| Navigation / applications récentes | `FLAG_SECURE` conservé ; SavedState refs/indices/filtres seulement ; pages depuis magasin privé | Captures et aperçu récent volontairement masqués ; process death réel Galaxy non testé |
| Erreurs/logs | pas de logs SDK/payload, erreurs UI bornées rédigées ; DTO sensibles redacted | SDK/processus compromis et allocations en RAM hors garantie ; audit réseau physique non fait |
| Fichiers/import hostile | limites pages/JSON/chunks/tâches/points/temps, transactions et digest ; aucun import ZIP public nouveau | SDK peut allouer avant le contrôle ; pas de protection absolue contre données pathologiques |
| Volumétrie | brut 1 GiB, audit 64 MiB, vues/analyses bornées ; audit en panne ne bloque pas le lecteur brut | Arrêt explicite, pas d'effacement automatique ; performances SQLCipher Galaxy inconnues |
| Suppression | action totale locale confirmée existante, purge fichiers/clé/archive ciblée ; tombstones logiques séparés | Pas d'effacement physique garanti sur flash, pas d'annulation des backups déjà exportés |
| Sauvegardes | nouvelle archive exclue backups généraux ; session/actions dans journal chiffré existant | Pas encore d'export portable de l'archive ; désinstallation/perte de clé peut perdre l'accès |
| Permissions HC | 40 types READ compilés ; demande uniquement sélection, historique séparé ; GPS Samsung opt-in | Permissions manifest ne prouvent ni consentement ni disponibilité réelle ; aucun WRITE/route HC ajouté |

Aucune donnée personnelle, aucun AAR propriétaire, aucun secret Preview ni nouvelle clé ne sont
commités. Le build final réutilise le certificat historique. Le SDK officiel possède sa propre
surface réseau ; « appels locaux » ne signifie pas « aucun trafic possible du fournisseur ».
L'Assistant n'obtient aucun accès à ces tables, fonctions ni résumés dans ce cycle.

## Historique de conception WIP

> **Intégration après 0.43 :** le SDK est maintenant raccordé à Android sur `chatgpt/samsung-health-android-043`. L’état courant et les preuves sont dans [INTEGRATION-043.md](INTEGRATION-043.md). Les mentions « à raccorder / après 0.43 / hors Gradle » ci-dessous décrivent le WIP historique et ne constituent plus un motif de report. Aucune lecture Galaxy n’est revendiquée.

2 octobre 2026. Revue de conception et du code WIP, **pas un audit de sécurité externe ni une
validation Keystore/SQLCipher sur Galaxy**. Actifs : mesures, localisation, routines, douleurs,
appareils, identifiants externes, tokens d'accès/changement, clés, sauvegardes et corrélations.
Le modèle local est un consommateur de résumés ; aucune nécessité de lui ouvrir la base.

## Menaces, protections et état

| Menace / frontière | Contrôle requis | État et preuve / limite |
| --- | --- | --- |
| Extraction des fichiers du téléphone perdu/verrouillé | sandbox privée, SQLCipher, clés enveloppées Keystore ; dossier noBackup | infrastructure existante dans le dépôt ; staging WIP AES-GCM testé avec clés JVM éphémères ; injection Keystore WIP à raccorder et tester |
| Lecture par app tierce/backup Android | aucun provider/exported service nouveau ; backups système exclus | aucun manifest modifié ; exclusions existantes observées ; recette device-transfer/cloud et permissions fichiers à refaire après raccordement |
| Altération/changement d'ordre/copie de pages | AES-GCM nonce aléatoire 96 bits, tag 128 bits ; AAD version+archive+rang+empreinte précédente | tests bit altéré, mauvaise clé, autre archive, trou interne ; aucune réinitialisation automatique |
| Rollback ou suppression de fin du journal | ancrage de tête fiable/transaction SQLCipher, contrôles cohérence | **limite WIP : une troncature de queue cohérente ou restauration complète ancienne n'est pas détectable sans ancre externe fiable** ; pas de promesse anti-rollback absolue |
| Import interrompu/disque plein | données + cursor dans même transaction ; tmp chiffré, fsync puis rename atomique, pas de repli non atomique | tests interruption/staging/reprise/CAS ; panne d'alimentation et filesystem Galaxy non testés ; échec après rename peut avoir effectivement commité : relire avant retry |
| Révocation d'autorisation | vérifier avant lecture et avant persistance ; arrêter Worker, invalider tokens, purger staging non confirmé | contrôles et tests de course pendant lecture présents ; gestion UI/notifications système et purge physique encore à intégrer |
| Fichier importé hostile / déni de service | taille avant lecture, profondeur avant parse, types/version stricts, noms de fichier internes, aucune extraction arbitraire | bornes 8 MiB, 250 mutations, JSON/nœuds, symlinks testés ; pas encore d'import/export public de cette archive ; alloc SDK avant garde-fou et duplication de clés JSON à traiter dans un futur analyseur général |
| Confusion source / relayage / doublons | identités composites, provenance conservée, conflits, confirmation des liens | tests Samsung+HC synthétiques ; aucune fusion fondée sur similarité ; automatisme historique HealthSourcePriority exclu de ce nouveau chemin |
| Pertes de finesse / fausse mesure | conserver séries/offsets/valeurs absentes ; séparer dérivé et brut | mappings HC et Samsung compilés ; fixtures synthétiques nombreuses ; service Samsung et appareils non testés ; très grosse série rejetée, jamais tronquée |
| Logs / crash reports / diagnostics bêta | aucun dump payload/token/id ; logs de codes/comptages ; diagnostics opt-in sans valeurs par défaut | aucun logging ni télémétrie ajouté ; toString des records/pages/cursors redacted ; les objets bruts du SDK ne doivent jamais être loggés à l'intégration |
| Injection de consignes par titre/notes/import | contenu traité comme données, aucune exécution, aucun SQL libre ; résumé sans texte importé | titres/notes conservés dans archive privée ; moteur descriptif ne les reprend pas. Raccordement LLM doit remplacer IDs externes par références locales opaques ; ne pas sérialiser aveuglément tous les DTO internes |
| Extraction via Assistant / cloud | pas d'accès base/clé/fichier au modèle ; allowlist familles, scope/taille, appels locaux ; cloud refusé par défaut | aucun Assistant modifié, aucune sortie réseau ajoutée. Avant futur cloud : consentement explicite spécifique contenu/destination, conformité licence et politique fournisseur à vérifier |
| Sauvegarde exportée interceptée | archive portable chiffrée authentifiée, clé dérivée passphrase avec paramètres bornés, inventaire d'intégrité, destination choisie | sauvegardes chiffrées existantes à étendre après migration ; ce WIP n'exporte rien. Ne pas exporter la clé Keystore ni pages dépendantes d'une clé perdue sans procédure de restauration |
| Suppression incomplète | annuler jobs, verrouiller store, purger brut/staging/index/cache/dérivés et tokens ; nettoyer WAL ; constater l'absence ; sauvegardes gérées séparément | **pas encore implémenté pour le nouveau staging**. Tombstone ≠ effacement. Avant activation, UI d'effacement et test de réouverture obligatoire |
| Accès sur appareil compromis/rooté/déverrouillé | limiter durée clé en RAM, aucune copie évitable, authentification export/effacement | chiffrement au repos ne protège pas une app/processus compromis en lecture ; Strings Kotlin peuvent rester en RAM ; pas de sécurité absolue |
| Épuisement stockage/batterie | budget par lecture, limites de pages, backoff, réseau absent, pause explicite | collect borne le nombre de pages ; politique WorkManager/quota et UI à raccorder ; journal WIP coûteux en relecture, pas adapté au multi-annuel |
| Binaire Samsung/supply chain | AAR officiel, contrat accepté par propriétaire, checksum constaté + provenance, stockage privé hors Git | ZIP fourni par propriétaire, AAR 1.1.0 épinglé/compilé hors Git ; aucun faux SDK ni binaire Samsung commité ; signature éditeur indépendante non vérifiée |

## Surface réseau du SDK reçu

Le manifeste de l'AAR fourni déclare INTERNET et deux queries Samsung (SDK-ADAPTER.md).
Aucun manifeste applicatif n'a été modifié et le source kit reste hors des source sets Android.
Ce constat ne prouve aucun trafic ni télémétrie effective. À l'intégration, examiner le manifeste
fusionné et mesurer le trafic ; ne pas annoncer un SDK sans réseau sur la seule foi des appels
READ locaux. Le harness utilise uniquement des réponses SYNTHETIC et ne contacte pas Samsung.

## Clés et stockage à raccorder

Le constructeur `EncryptedArchiveJournal` exige un fournisseur de `SecretKey`. En production,
le fournir via **AndroidKeyStore AES-256/GCM**, alias distinct du journal et du staging HC existant,
`KeyGenParameterSpec` limité à ENCRYPT/DECRYPT, pas d'export de clé. Choisir un enfant du
`Context.noBackupFilesDir`, permissions privées. Aucun choix de clé codé en dur ni génération
JVM silencieuse en production. L'absence/invalidation d'une clé doit afficher une erreur
récupérable par restauration autorisée, jamais créer une clé neuve sur des données existantes.

Une archive permanente utilise SQLCipher/Keystore et ses migrations non destructives ; les
échantillons en chunks ne doivent pas être copiés en clair en cache. Tout index/feature dérivé
est sensible également. Pas de clé, passphrase, base, export personnel ou GPS dans Git.

## Suppression et conservation

Distinction obligatoire : déconnexion (arrêt de lecture), suppression source (événement d'audit),
suppression locale logique (exclusion des calculs), purge effective (enlever contenu et copies).
Une suppression de Samsung/HC ne signifie pas automatiquement autorisation de détruire des
corrections locales. Les tombstones gardent le minimum pour empêcher une réimportation indésirable.
La purge totale peut détruire la clé d'archive puis retirer ses fichiers ; la purge sélective
demande réécriture/compactage et invalidation des dérivés. Vérifier qu'une recherche et une
réouverture ne retrouvent plus les valeurs, avec rapport de catégories/comptages sans contenu.

Les backups déjà remis à une autre destination ne sont pas effaçables à distance par l'app.
Les mémoires flash/wear-leveling empêchent de garantir l'écrasement physique bit par bit. Une
rotation/purge cryptographique n'annule pas une copie déjà déchiffrée. La durée de conservation
pluriannuelle et la finalité personnelle doivent être affichées, permises par chaque source,
et révocables ; aucune donnée n'est exclue simplement faute d'usage immédiat.

## Règles de mise en service

Avant de brancher le nouveau flux : injecter Keystore/dossier privé, compléter purge et politique
de consentement, migrer stockage/index sous tests, séparer étapes snapshot/changes, tester gros
volumes, vérifier le manifeste de l'APK et faire la recette Galaxy. Le résultat WIP ne revendique
pas ces contrôles comme accomplis. Aucun nouveau réseau applicatif ou upload n'a été ajouté.

Sources de référence : [Android Keystore](https://developer.android.com/privacy-and-security/keystore),
[stockage privé Android](https://developer.android.com/training/data-storage/app-specific),
[synchronisation HC](https://developer.android.com/health-and-fitness/health-connect/sync-data),
[processus Samsung](https://developer.samsung.com/health/data/process.html).
