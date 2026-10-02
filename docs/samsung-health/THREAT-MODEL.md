# Modèle de menace — archive santé mono-utilisateur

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
