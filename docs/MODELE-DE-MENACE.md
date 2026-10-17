> **Audit de gouvernance — 8 octobre 2026.** Ce modèle reste utile pour menaces/garanties ; ses constats sont datés, pas un audit permanent du HEAD futur. Les [lois](../PROJECT-LAWS.md) et [BOUNDARIES-2027](BOUNDARIES-2027.md) gouvernent les extensions.
>
> **SUPERSEDED comme obligations générales :** « chaque valeur importée exige une validation individuelle » (lot/auto-sync consentis autorisés), aucune évolution des outils/ports/types autorisée, `FLAG_SECURE` sur toute UI/conversation par principe. Les capacités réseau/SQL/écriture arbitraires du modèle restent interdites ; des actions typées passent par validation/confirmation canonique. Confidentialité du verrou et surfaces sensibles à conserver, portée/transitions à auditer (P46-07) ; aucun changement de flag codé ici.
>
> Localisation actuelle : opt-in/foreground, caméra GPS privée et pas de trace live persistée ; avant élargissement, revue de menace et consentement distinct. Les anciennes affirmations sur classes/écrans/providers précis ne figent pas l’Experience Layer.
>
> [Copie intégrale avant ce préambule](archive/pre-experience-2027/docs/MODELE-DE-MENACE.md). Le corps ci-dessous est la revue historique dans ses dates, pas une preuve nouvelle Galaxy/CI.

# Modèle de menace — Programme Sport

> Exigé par la loi XI, conséquence 12 : **une revue du modèle de menace précède tout
> élargissement de l'accès du modèle aux données**. Revue initiale : 2 octobre 2026, cycle 0.43,
> avant que l'Assistant ne reçoive analyses, états par domaine, triage et observations.
> À relire à chaque nouvelle source de données, chaque nouvelle sortie réseau, chaque nouvel
> outil donné au modèle.

## Ce qu'on protège

Plus l'application fonctionne, plus elle connaît son propriétaire : séances, charges, douleurs
et leur historique, sommeil, fréquence cardiaque, VFC, poids, mesures corporelles, position de
départ des itinéraires, et des **conversations en texte libre** où la personne décrit son corps.
C'est la donnée la plus sensible du produit : elle mêle santé et vie privée, sans structure.

## Revue Outdoor V2 — position live opt-in (7 octobre 2026)

Nouvelle donnée : position Android éphémère, activée volontairement. Elle n'est ni enregistrée
dans le journal, ni sérialisée, ni envoyée à l'Assistant, au calcul de trajet, au géocodage ou à
l'altimétrie distante. Le contrôleur s'arrête hors Outdoor repris, efface le fix et ignore les
callbacks tardifs. Pas de permission background/Wi-Fi/service de localisation. Les niveaux de
permission et la fraîcheur/qualité réelle restent séparés, avec absence explicite d'estimation.

Nouvelle menace : les requêtes de tuiles révèlent la zone visible si la caméra suit la position.
Le consentement ancien au fond en ligne ne couvre pas cet effet : un drapeau privé en mémoire
bloque les fonds après activation et après arrêt, jusqu'à un accord spécifique IGN/OSM.
Topo25 peut envoyer le centre actuel à cartes.gouv.fr ; confirmation nommée avant ouverture
d'une vue privée. Les coordonnées de caméra ne vont plus dans le saved instance state.
Un accord explicite aux fonds peut conserver leur cache de tuiles existant ; aucune série de
fixes ni historique GPS n'est conservé. Android reste responsable de ses fournisseurs système.

Tests synthétiques couvrant ces frontières et audit de l'APK final sont exigés ; ils ne prouvent
pas l'enforcement des fournisseurs OEM, la précision terrain, le GPU ni la batterie Galaxy.

## Extension Outdoor autorisée — 18 octobre 2026

La mission propriétaire autorise désormais une trace persistante, distincte de l’ancien consentement à la position éphémère. Le démarrage et la reprise passent par une confirmation dédiée puis les permissions Android. Un service privé `location` de premier plan, lancé depuis l’application visible, reçoit les positions ; il n’est ni exporté, ni sticky, ni démarré au boot. Aucune permission ACCESS_BACKGROUND_LOCATION. Pause/fin/retrait d’autorisation retirent les callbacks ; l’arrêt du processus impose une reprise volontaire et laisse la période manquante inconnue.

Les points, exclusions et marques sont dans noBackupFilesDir/outdoor-recordings, chiffrés AES-GCM avec une clé locale Keystore distincte des clés de signature. Chaque frame authentifie l’identifiant aléatoire et son rang, puis l’écriture est forcée. Une fin de frame incomplète après interruption peut être exclue ; une corruption authentifiée échoue sans remplacement par un journal vide. Pas de coordonnées dans les noms, logs, notification, Bundle, Assistant ou requêtes réseau. Suppression ciblée confirmée retire le journal complet. La sauvegarde système reste interdite ; ce magasin séparé n’est pas encore inclus dans l’export de sauvegarde général.

L’export GPX en clair exige un choix volontaire de fichier et la protection système existante. Il contient seulement la trace mesurée et conserve ses ruptures, heures et altitudes disponibles. Le lecteur GPX sécurisé existant reste intact. Aucune longueur planifiée n’est transformée en réalisé, aucun trou n’est complété. Les requêtes de tuiles restent bloquées après activation de la position privée jusqu’au consentement dédié ; le service n’appelle aucun routeur, géocodeur ou service d’altitude.

Menaces résiduelles : appareil déjà déverrouillé, clé Keystore indisponible, vol avec exécution sur appareil, épuisement de stockage, coupure avant engagement du dernier point, arrêt système/OEM. Le chiffrement et les scénarios simulés ne valident ni le matériel Keystore, ni le GPS, ni Doze/batterie/Galaxy. Les périodes non écrites ne sont pas garanties et ne sont jamais inventées.

## Qui peut menacer quoi

| Adversaire | Ce qu'il pourrait viser | Probabilité pour ce produit |
| --- | --- | --- |
| Personne qui a le téléphone déverrouillé en main | lire le fil, les douleurs, exporter | **la plus réaliste** |
| Autre application sur l'appareil | lire les fichiers, le presse-papiers, un composant exporté | moyenne |
| Sauvegarde cloud du système (Google, Samsung) | copier la base hors de l'appareil | moyenne si non bloquée |
| Réseau (Wi-Fi public, opérateur) | intercepter un trafic en clair, déduire une activité | faible |
| Fournisseur d'un service tiers (cartes, itinéraires, modèles) | recevoir plus que nécessaire | faible à moyenne |
| Le modèle de langage lui-même | inventer, écrire sans accord, faire sortir des données | **à contenir par construction** |
| Vol de l'appareil éteint / extraction physique | lire la base | faible, coûteuse |

## Ce qui est en place (vérifié dans le code le 2 octobre 2026)

| Mesure | Où | État |
| --- | --- | --- |
| Journal chiffré au repos (SQLCipher) | `data-local/EncryptedDatabase.kt` | en place |
| Clé du journal aléatoire, enveloppée par Android Keystore, hors sauvegarde (`noBackupFilesDir`) | `DatabaseKeyStore.kt` | en place |
| État de synchronisation santé chiffré (AES-GCM, Keystore) | `EncryptedHealthSyncStore.kt` | en place |
| Sauvegarde exportée chiffrée par mot de passe (PBKDF2-HMAC-SHA256, AES-GCM, 12 à 256 caractères) | `EncryptedBackup.kt` | en place |
| Sauvegarde système désactivée (`allowBackup=false`, règles d'extraction) | `AndroidManifest.xml` | en place |
| Trafic en clair interdit (`usesCleartextTraffic=false`, configuration réseau système) | manifeste, `network_security_config.xml` | en place |
| Aucun journal système (`Log.*`, `println`) dans le code de production | recherche dans `app-ui`, `data-local`, `engine-core`, `connectors` | **aucun trouvé** |
| Processus du modèle isolé, service non exporté | `InferenceService` (`:inference`, `exported=false`) | en place |
| Exports (sauvegarde, CSV, GPX) déclenchés par la personne, derrière l'authentification de l'appareil | `MainActivity`, `protectedAction` | en place |
| Health Connect : lecture seule, permissions par type | manifeste | en place |
| Assistant cloud désactivé par défaut ; toute sortie exige configuration, destination autorisée et budget | `AssistantGateway` (`CLOUD_DISABLED`) | en place |
| Le modèle ne peut rien écrire : les écritures passent par la revue de la personne ; une phrase qui affirme une écriture est retirée | `AssistantTurnPlanner`, `AssistantReplyGuard` | en place |
| Aucune valeur importée stockée sans validation | imports, revue | en place (loi sportive) |

## Ce que cette revue a corrigé

- **La suppression d'une conversation n'était pas effective.** Le journal est en ajout seul :
  supprimer un fil posait une tombe, et toutes les versions précédentes — le texte des messages,
  les douleurs décrites, la sortie brute du modèle des Diagnostics — restaient dans la base,
  chiffrées mais présentes, et partaient dans les sauvegardes exportées. Depuis la 0.43,
  `deleteConversation` **purge** chaque version, la tête, les métadonnées et l'index plein texte
  (`ConversationManagementTest` vérifie qu'aucune ligne ni aucun texte ne reste).

## Ce que l'Assistant reçoit, et ce qu'il ne peut pas faire

- Il reçoit un **contexte compact** préparé par le moteur pour la question (profil borné à
  1 600 caractères, notes du tour), jamais la base. La préface et les notes restent dans le
  processus d'inférence de l'appareil.
- Il n'a **aucun outil réseau, aucun outil d'écriture**. S'il obtient un jour un outil de
  recherche dans le journal, cet outil sera **en lecture seule**, borné, et exécuté hors du
  modèle sur des données déjà préparées par le moteur.
- Une **injection** (texte importé ou saisi qui tenterait de diriger le modèle) ne peut ni
  écrire, ni exporter, ni joindre le réseau : ces chemins n'existent pas côté modèle.

## Risques résiduels, assumés et datés

| Risque | Pourquoi il reste | Piste |
| --- | --- | --- |
| Une séance ou une douleur **supprimée** garde sa tombe et ses versions antérieures | la tombe d'une séance importée empêche Health Connect de la réimporter ; les versions servent à l'historique des corrections | purge des versions antérieures en gardant une tombe minimale (clé de source, sans contenu) ; à faire sans casser l'anti-réimportation |
| Le texte copié (« Copier », diagnostic du tour) passe par le presse-papiers | action volontaire ; Compose ne marque pas le contenu comme sensible | marquer `EXTRA_IS_SENSITIVE` via le `ClipboardManager` du système |
| Le CSV exporté est en clair | c'est sa fonction ; il est derrière l'authentification | avertissement avant export (déjà nommé « données personnelles ») |
| Les requêtes d'itinéraire envoient des coordonnées à l'IGN / BRouter | nécessaire au calcul ; déclenché par la personne | le dire dans l'écran d'itinéraire |
| Les pages libérées de SQLite ne sont pas mises à zéro | elles restent chiffrées par SQLCipher | `PRAGMA secure_delete` si une recette le justifie |
| Le téléchargement du modèle révèle à Hugging Face qu'un modèle est installé | aucun compte, aucun jeton, aucune donnée personnelle envoyée | aucune |

## Règles pour la suite

1. Toute nouvelle donnée envoyée au modèle passe par le moteur, compacte et datée.
2. Tout outil donné au modèle est en **lecture seule** ou passe par la revue de la personne.
3. Toute nouvelle sortie réseau est déclenchée par la personne, nommée à l'écran, et listée ici.
4. Aucune donnée personnelle dans un journal système, un nom de fichier, une URL ou un artefact CI.
5. Toute suppression demandée par la personne est effective, ou ce document dit pourquoi pas.


## Revue Run51 — accès santé local explicitement demandé (4 octobre 2026)

Le propriétaire autorise le chantier après recette physique Run50. Le modèle de menace a été
relu avant les modifications ; cette revue couvre l’élargissement en cours, pas une validation
matérielle ou du modèle natif.

- `AssistantHealthPort` expose des requêtes typées et des réponses bornées. Seul l’adaptateur
  de confiance ouvre SQLCipher et choisit les familles/périodes ; aucun SQL, base brute, GPS,
  commentaire ou titre fournisseur libre n’est donné au modèle.
- Lecture uniquement pour les questions reconnues ; les dates/conversions/dédoublonnage/
  distances sont calculés localement. Les dates contradictoires et identités ambiguës sont
  exclues des totaux. Le modèle ne remplace pas le résultat déterministe affiché ; son ajout
  éventuel sélectionne au plus deux paragraphes de méthode dans une liste vérifiée ; aucun
  ajout libre personnel/numerique. Ses fragments bruts ne sont pas diffusés
  pour une réponse santé.
- Le réglage `assistantHealthAccess` bloque les nouvelles lectures ; il ne supprime pas les
  anciens tours explicitement demandés et chiffrés. L’écran Assistant acquiert la même
  protection des captures/aperçus récents que les fiches santé.
- Pas de nouveau réseau, cloud, permission Android ou outil d’écriture. Les confirmations
  d’enregistrement existantes restent obligatoires ; leurs reçus pointent vers les identifiants
  réellement écrits dans la transaction. Un lien vers un objet supprimé donne un état explicite.
- Tests ciblés passés : périmètre/absence d’appel hors sujet, désactivation, absence de notes/GPS,
  chiffres/dates non remplacés ou diffusés par le modèle, contournement en lettres rejeté,
  archive et conversation rouvertes, reçu et hub après recréation. Gate global, mémoire et
  modèle natif restent à vérifier au périmètre final.

## Revue V2 — métrique Santé explicitement jointe (7 octobre 2026)

Revue relue avant cet élargissement. Le bouton d’une fiche Santé joint uniquement une sélection
typée métrique/source/appareil/unité et fenêtre source, valable pour un message. Aucun chiffre
copié à l’écran, JSON brut, nom libre de fournisseur, identifiant technique, GPS ou commentaire
ne devient un fait du modèle. Les identités techniques restent dans la sélection interne
chiffrée ; ses représentations `toString` sont expurgées.

Le port relit l’archive et les corrections actuelles au moment de l’envoi. Le réglage
`assistantHealthAccess` est vérifié avant toute ouverture et de nouveau avant livraison des
faits : une révocation pendant la lecture retire le résultat. Les fenêtres ont au plus 3 661
jours ; lecteurs et agrégats conservent leurs plafonds et refusent un résultat limité ou non
vérifiable. Minima/maxima/dernière mesure restent des observations exactes datées ; la moyenne
dérivée est explicitement pondérée et arrondie. Une absence demeure inconnue, sans score,
total, contexte repos/sommeil/activité ou cause inventés.

La réponse personnelle reste calculée par le moteur et n’est pas réécrite par le modèle ;
son ajout suit la liste explicative vérifiée existante. Un contexte Santé ou une question
sensible acquiert la protection des captures/aperçus récents pendant l’affichage du fil,
y compris reprises et anciens tours affichés. Une conversation ordinaire conserve son
comportement de partage. Aucun nouveau réseau, outil du modèle, permission Android ou chemin
d’écriture ; les confirmations existantes sont inchangées. Ces garanties demandent des
tests ciblés et une recette finale ; ce paragraphe ne constitue pas une validation physique.

## Revue Run51 — géographie et futur paquet de sortie (4 octobre 2026)

Revue avant l’implémentation du paquet : les coordonnées publiques de l’extraction sont envoyées
uniquement à l’IGN à la demande de l’utilisateur, comme celles du calcul. Aucun domaine nouveau,
aucune donnée santé ni clé de modèle. L’autocomplétion est activée explicitement dans l’écran ;
le biais géographique utilise le départ choisi, jamais une localisation supposée ou un suivi GPS.
Les parsers, bornes de géométrie, taille réseau, hôtes autorisés et absence de redirection restent
communs. Les textes du fournisseur sont uniquement des libellés, jamais des instructions.

Le paquet doit être conservé dans l’espace privé exclu des sauvegardes Android, chiffré et
authentifié avec une clé distincte. Manifeste atomique après toutes les pages, empreintes et
couverture vérifiées ; téléchargement incomplet jamais déclaré prêt. Relecture par viewport
bornée, annulation des lectures anciennes et état explicite si densité excessive. Taille estimée
avant accord de téléchargement, taille réelle et contenu après ; suppression disponible et
raccordée à la remise à zéro locale. Aucune promesse de routage hors ligne tant qu’un graphe
routable complet et ses restrictions ne sont pas embarqués et vérifiés.


Raccordement Android Run51 : clé `programme-sport-offline-maps-v1` indépendante, stockage
noBackup et effacement local branchés. `MapHttp(cacheResponse=false)` pour les extractions :
pas de doublon de géométries hors du paquet chiffré. Rejet des liens symboliques racine et
pages, noms opaques, taille bornée avant déchiffrement, contrôle d’authenticité avant publication.
Le contrôle réseau du paquet ne porte pas sur les fonds raster interactifs : l’UI sélectionne
explicitement la zone locale et arrête leur lecture. Les limites géographiques / par vue sont
visibles. Contre-tests : clé incorrecte, page altérée, traversée de chemin, lien racine,
remplacement incomplet et absence de cache HTTP en clair. Validation Keystore matérielle ouverte.
