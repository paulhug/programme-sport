# Épisodes et import Samsung — lot architectural du 3 octobre 2026

> **État courant :** le méga-cycle multi-sources est autorisé par la directive utilisateur du
> 3 octobre. Le gel antérieur est historique, pas une interdiction actuelle. Voir
> [architecture, limites et validation](MEGA-CYCLE-MULTI-SOURCES.md) et
> [recette du nouveau lot](RECETTE-MULTI-SOURCES-GALAXY.md). Run 44 reste la référence
> physique des 17 éléments ; aucune validation générale nouvelle n’est revendiquée.

> **Gel après retour Galaxy du run 45 : régression observée, non validé sur appareil.**
> Correctif run 47 compilé/signé, CI ciblée réussie, **non validé sur Galaxy**.
> Reprendre uniquement la [recette stockage/lecteur/navigation](REGRESSION-RUN45.md).
> Les développements épisodes/contextualisation/analyses attendent le retour positif utilisateur.


## État et autorisation

Base du lot : `e88206a321d89e9acf6961557de70e7840a58361`, branche
`chatgpt/samsung-health-android-043`, version **0.43.0 / 53** inchangée.
Claude historique : `26a8d167c2d416a89e544161857ec3213e5279d4`, sans écriture.

L’utilisateur a confirmé que les **17 éléments du run 44 sont lisibles et correspondent
à Samsung Health sur son Galaxy**. Ce constat concerne les données effectivement comparées,
pas toutes les familles ni ce nouveau moteur. Il confirme aussi avoir neutralisé le pointeur
SDK Actions (« c’est fait ») : confirmation utilisateur, valeur du secret non relue.

La directive suivante autorise explicitement la conservation chiffrée intermédiaire pour
reprendre un import, **une confirmation globale**, puis une **synchronisation automatique
facultative expressément consentie**. Elle remplace, pour le nouveau parcours, l’ancien accord
page par page. Cette décision utilisateur est consignée ici ; aucune loi permanente réécrite.

## Parcours normal

Synchronisation → Samsung Health direct ouvre maintenant **Vos épisodes** : sommeil,
course, vélo, marche, entraînement, sport enregistré, activité quotidienne probable,
repos explicitement fourni et contexte non attribué.

1. « Importer / choisir la période » : dates locales, familles sélectionnées et GPS distinct.
2. « Autoriser la sélection » : permissions Samsung READ seulement.
3. « Lire toute la période » lit les fenêtres de 28 jours et toutes leurs pages automatiquement.
4. Bilan global : records, pages, erreurs, nouveaux, déjà connus, mises à jour, conflits,
   versions anciennes et suppressions source établies. Les données ne sont pas encore actives.
5. « Voir le détail de l’import » consulte toutes les pages en attente ; « Importer et
   conserver » confirme une seule fois ; annulation ne touche pas les données confirmées.
6. Épisodes calculés depuis les seules références confirmées. Chaque fiche garde les
   sources, leur JSON complet, les unités/instants exacts et l’historique des révisions.

Les anciennes archives **déjà confirmées** sont recopiées dans l’index local, sans mutation
ni nouvelle lecture Samsung. Le marqueur de migration n’est enregistré qu’après confirmation
transactionnelle. Une archive ultérieurement complétée est reprise sans perdre ses nouvelles
pages. Les archives d’origine restent accessibles dans « Mode recette / diagnostic ».

La synchronisation automatique est **désactivée par défaut**. La case d’accord porte sur la
sélection figée de l’import confirmé. Elle autorise une lecture à l’ouverture de cet écran,
au plus toutes les 15 minutes : snapshot des trois journées locales récentes, plus Changes
Samsung depuis le dernier démarrage réussi moins un jour. Les notifications Changes peuvent
concerner des mesures historiques. Aucun Worker, service permanent, réveil en arrière-plan
ou permission Android supplémentaire. « Désactiver » retire cet accord sans supprimer les
sources. Un import interrompu/review en cours bloque une nouvelle synchronisation automatique.

## Stockage et reprise

`HealthDataStore` utilise une **base SQLCipher indépendante**, `health-data-v1.db`, dans
`noBackupFilesDir`. `HealthDataFiles` crée une clé aléatoire 256 bits enveloppée par AES-GCM
avec une clé Android Keystore propre à ce magasin. Pas de base claire en production, pas de
clé de remplacement au-dessus d’une base existante, pas de récupération destructive.

| Structure | Rôle |
| --- | --- |
| imports | choix, tâches, état, compteurs, erreurs techniques et reçu global |
| pages / chunks | enveloppe source immuable, empreinte, fragments de 256 KiB |
| revisions | références des versions source, index temporel et décision |
| heads | version active ou tombstone pour chaque identité fournisseur/type/UID |
| links | relations sommeil explicitement fournies par Samsung |
| settings | consentement auto, curseur temporel, marqueurs de migration |

Chaque transaction append écrit **la page entière et son curseur ensemble**. Interruption,
permission révoquée, erreur SDK/disque ou cycle de token : arrêt sur le dernier point
commis, code d’erreur borné, jamais message SDK personnel. Les pages ne sont rendues actives
qu’après confirmation globale atomique. La prévisualisation du bilan utilise les mêmes
règles dans une transaction annulée. Une confirmation déjà accomplie retourne son reçu,
sans rejouer des suppressions anciennes. Le curseur est durable après fermeture du processus.

Les chunks évitent la limite Android CursorWindow pour une page de plusieurs MiB. Les
lectures réutilisent une page décodée à la fois ; elles ne rechargent pas le journal entier
à chaque append. Métadonnées et index sont chiffrés, au même titre que les valeurs.

Bornes explicites : **1 GiB de pages logiques**, 8 MiB/page, 250 changements/page,
100 000 pages/import, 50 000 tâches et 1,5 MiB d’état sérialisé/import. Les garde-fous JSON
existants (profondeur, taille des chaînes/nœuds) restent actifs. Une limite arrête l’import,
elle ne tronque pas les mesures. La taille physique SQLite et les index s’ajoutent au quota
logique ; la place réellement disponible doit encore être mesurée sur Galaxy.

## Identité, révisions et suppressions

Identité stricte `(provider, type, externalId)` ; contenu canonique excluant la date d’import
pour détecter les relectures identiques. La notification de changement et toutes les pages
restent dans l’audit. Seuls un numéro de version comparable ou une date de modification
fournisseur plus récente justifient une substitution de la référence active. Une divergence
non ordonnable reste un **conflit**, conservé mais sans remplacement silencieux.

Une suppression n’agit que dans Changes et avec un instant de suppression fournisseur
établi, postérieur aux métadonnées connues. Sinon elle reste un conflit d’audit. L’absence
d’un record dans un snapshot n’est jamais une suppression. Un snapshot ne ressuscite pas
un tombstone ; une notification d’upsert doit établir un instant ultérieur. Les versions
antérieures restent auditables, hors vues courantes. Aucun rapprochement automatique par
ressemblance entre Samsung et Health Connect, ni fusion avec le journal sportif.

## Contextualisation dérivée et API structurée

`HealthEpisodes` (`health-context-1`) est pur, déterministe et reconstructible. Les objets
source ne sont jamais modifiés. Les conversions `health-display-2` étendent v1 avec pas,
cadence de pas, respiration et écart de température ; aucune règle v1 changée implicitement.
Le delta thermique reste distinct d’une température absolue. Une unité connue mais
incompatible avec un champ (par exemple FC en kg) n’est pas un point physiologique valide.

Priorité : mesure embarquée dans son épisode → activité sportive enregistrée → relation
Samsung sommeil concordante → nuit contenant la mesure. Les intervalles doivent être inclus
en entier ; aucune division proportionnelle d’un agrégat fournisseur. Les bornes de fin sont
exclusives pour les points. Plusieurs activités concurrentes : candidats conservés et
**contexte inconnu**, sans attribution arbitraire.

Sans épisode : fenêtres UTC explicites de cinq minutes, avec au moins deux familles de
mouvement concordantes (pas ≥20, vitesse ≥0,5 m/s, cadence ≥20 mouvements/pas par minute,
distance ≥20 m). Deux familles : probable ; trois : forte concordance. Ce sont des seuils
heuristiques versionnés, **pas un modèle physiologique validé**. Une mesure qui déborde la
fenêtre et un total journalier ne l’expliquent pas. FC seule : jamais preuve d’effort ou de
repos. Pas de cause précise (« escaliers », « métro »…) inventée. Les quatre confiances sont
observée, forte concordance, probable, inconnue. Les mesures restantes sont regroupées par
jour local, avec une catégorie repos seulement si le fournisseur le dit explicitement.

Les totaux ne deviennent pas des courbes. Les séries gardent chaque point exact, leur chemin
source et la preuve de conversion ; les graphes résument seulement le dessin à ≤400 sommets
avec une enveloppe min/max. Les sources/appareils/types distincts restent en séries distinctes.
Min/moyenne/max sont étiquetés **calcul local** ; moyenne arithmétique des observations,
non pondérée par la durée, arrondie à six décimales HALF_UP. Ce n’est pas nécessairement la
moyenne officielle Samsung, qui reste affichée séparément quand elle existe.

`EpisodeQuery` / `HealthEpisodes.analyze` acceptent types d’épisodes, métriques, fenêtre et
limite. Résultat : épisodes ciblés, séries avec provenance/règles, métriques disponibles,
indicateur de limite et `CAUSALITY_NOT_ESTABLISHED`. Les points et intervalles doivent être
inclus dans la fenêtre demandée. Les natures observation/calcul/tendance/corrélation/hypothèse/
données insuffisantes sont explicites dans le modèle. Aucun SQL ni dump global exposé au LLM ;
**aucun raccordement Assistant**. Le moteur de tendances/corrélations complet est une étape
ultérieure, pas une capacité prétendue par l’existence de ces types.

## Sommeil et activité

Une nuit Samsung réunit ses sessions et phases sous une fiche, sans fusionner deux identifiants
fournisseur par simple proximité. Début/fin locaux et fuseau, durée/score fournisseur, chronologie
éveil/REM/léger/profond, durées et proportions sur le temps couvert, transitions observées vers
l’éveil. Chevauchement de phases : pas de totaux trompeurs ; trou : inconnu ; stade inconnu :
conservé, sans sommeil inventé. Les associations SpO₂/température sont demandées automatiquement
pour les nuits si les familles correspondantes ont été sélectionnées et autorisées.

Activité : sport français, durée/distance/calories/moyennes fournisseur, courbes fines FC,
vitesse, cadence, puissance, altitude lorsqu’elles existent, source/appareil et audit GPS.
FC et mesures nocturnes utilisent le même mécanisme de rattachement. HRV/respiration sont
préparées sur les projections Health Connect réellement typées ; **pas de promesse qu’elles
soient exposées directement par Samsung**. Energy Score reste distinct si aucun lien sûr
à une nuit n’est fourni. Le SDK 1.1.0 ne fournit pas un enum TRAIL_RUNNING dans la liste vérifiée :
une course n’est pas classée trail en devinant à partir de son GPS ou de son titre.

## Sécurité, navigation et limites

`FLAG_SECURE` demeure actif sur l’écran santé et ses dialogues héritent de la protection.
Il bloque volontairement captures et aperçu récent. La fiche/position de défilement confirmée
reste composée pendant le passage vers Samsung Health ; seuls lecture active et aperçu non
confirmé sont arrêtés. Les IDs de navigation (pas les valeurs santé) peuvent être sauvegardés
par Compose. Après redémarrage Android complet, la réouverture de la route principale dépend
encore de la navigation globale ; l’import, lui, reprend depuis son stockage durable.

Effacement global Samsung : anciennes archives, base/index, fichiers annexes, réglages et
clés supprimés avec vérification d’absence. `secure_delete` activé ; l’effacement physique de
blocs flash et la mémoire d’un appareil compromis ne sont pas garantis. Pas d’export/sauvegarde
nouveau : données volontairement exclues des sauvegardes générales tant qu’un export chiffré
spécifique n’est pas implémenté. Aucun upload, télémétrie ou réseau ajouté.

La vue borne la requête à 10 000 records, le contexte à 20 000 records / 1 000 000 points,
200 000 points par record. Si la vue dépasserait la borne, elle demande une fenêtre plus
courte au lieu d’affirmer un contexte à partir d’un extrait. Les sources restent stockées.
La liste d’imports montre les 100 derniers dans le stockage, cinq derniers dans la vue normale ;
les révisions montrent les 100 dernières. Les données plus anciennes ne sont pas effacées.
Les agrégats ont une identité de fenêtre de requête, pas un UID de mesure Samsung : éviter de
les interpréter comme des séances ou des observations fines.

Non compris dans ce lot : Worker Android de synchronisation fermée, ingestion HC automatique
dans ce nouvel index, export/backup santé complet, analyse causale, intégration au journal,
validation physique SQLCipher/Keystore de cette nouvelle base, performance multiannuelle sur
Galaxy, expiration des tokens Samsung sur appareil et disponibilité effective de chaque famille.
Le transport officiel et le contrôle de licence restent inchangés.

## Recette Galaxy à exécuter après l’APK signé

Installer en **mise à jour**, sans désinstaller. Ouvrir Samsung Health direct : les anciennes
17 sources confirmées doivent être disponibles par épisodes et audit. Comparer une séance
complète, ses heures locales et ses détails source ; basculer Samsung Health ↔ Programme Sport :
la fiche doit rester ouverte.

Importer une période courte avec exercices, sommeil, FC et, si autorisés, SpO₂/température.
Observer les pages qui avancent sans validation intermédiaire. Mettre en pause, fermer/rouvrir,
reprendre, puis vérifier le bilan et confirmer une fois. Réimporter la même fenêtre : pas de
nouvelles références identiques. Comparer une nuit (durée/stades/score) et une séance (FC,
vitesse/cadence/etc effectivement disponibles), examiner une absence réelle de données.

La synchronisation automatique exige une case dédiée. La tester seulement après cette
comparaison, puis vérifier sa désactivation. Retirer une permission : la prochaine lecture
doit s’arrêter clairement, sans annoncer une réussite ni effacer le stock confirmé.
Ne pas tester l’effacement global sur l’unique copie utile sans avoir décidé de la perdre.

## Vérification locale de ce lot

- **115 tests ciblés distincts réussis** : domain-model 24 (contextes 15, conversions 9),
  connectors 38 (ingestion, mappings, analyse existants), data-local 24 (archives chiffrées),
  app-ui 29 (stockage/import 8, épisodes 3, navigation réelle 4, archives lisibles 5,
  session SDK 9). Les deux dernières suites app-ui ont été exécutées au passage précédent
  du même lot ; les suites modifiées ont été rejouées au gate final.
- Gate final `:domain-model:test`, `:connectors:testDebugUnitTest`,
  `:data-local:testDebugUnitTest`, `:app-ui:testDebugUnitTest` avec filtres des suites ci-dessus,
  **`:app-ui:lintPreview` et `:app-ui:compilePreviewKotlin` réussis**, SDK officiel 1.1.0 fourni.
- Douze contrôles statiques du workflow réussis ; `git diff --check` propre.
- Rendus natifs Robolectric inspectés à **411×891 dp** et **360×640 dp, police 130 %**,
  SDK Android 36/34. Nuit/stades, FC/course, source JSON, neuf pages absorbées avec une seule
  confirmation, retour ON_STOP/ON_RESUME conservant fiche/défilement, FLAG_SECURE contrôlé.
- Test de 8 426 records / 37 pages : interruption après treize pages, réouverture SQLite,
  reprise exacte, aperçu sans publication, confirmation globale, relecture sans doublons.
  Injection d’échec SQL, cycle de token, révocation, chunk >2 MiB, corruption, révisions,
  conflits, tombstones et migration d’archives complétées couverts.
- **Fixtures exclusivement synthétiques.** Les tests SQLite injectent Framework SQLite
  pour vérifier transactions/index ; ils ne prétendent pas exécuter SQLCipher/Keystore sur
  Galaxy. Les archives AES-GCM existantes ont leurs tests séparés. Le SDK réel compile,
  aucun faux SDK de production.
- Une tentative d’assemblage Preview local s’est arrêtée au contrôle de signature faute de
  clé locale. Aucun APK ainsi produit ni livré. Le gate local a donc été exécuté sans cette
  tâche ; la signature finale reste celle de la chaîne GitHub avec la clé Preview historique.

## Livraison et point de reprise Galaxy

**APK signé prêt pour la recette — run 45 / 37122256935 réussi.** Source construite
`0ad454efb3b5b23708387dc9cdd95c5b74499479` (code du lot `0666f4aab693a4df6b8b8fa2d36428e50f46bfec`).
Le propriétaire a effectué le dispatch ; le blocage navigateur précédent est résolu.
APK `Programme-Sport-0.43.0-Samsung-recette-episodes.apk`, SHA-256 `5f3599043235a27c6059f340f8cea74432b15ef0b0ef3e849d4577cc6475e0f2`.
Signature APK v3 et certificat Preview historique revérifiés sur le téléchargement,
package/version inchangés, SDK réel et classes du lot présents, audit APK **22/22**.
Le runner a nettoyé clé/AAR ; le seul pointeur SDK a été neutralisé, **« Secret updated »**
constaté. Aucun secret Preview changé, aucune Release/tag ni écriture sur la branche Claude.
**Prochaine action : recette physique du nouveau lot sur Galaxy**, en mise à jour sans
désinstallation. Voir [RECETTE-SIGNEE-GALAXY.md](RECETTE-SIGNEE-GALAXY.md).

Build : https://github.com/paulhug/programme-sport/actions/runs/37122256935. Artefact privé `programme-sport-samsung-recette` (ID 11273607415),
expiration `2026-10-17T12:25:40Z`. SHA-256 ZIP : `3574292aa89fe1a84a515ec6bf019f5816fa3233de4d60deb0350791898c4799`.
Les 115 tests locaux et les rendus natifs ci-dessus sont distincts de la CI, qui exécute
ses contrôles statiques, Lint, assemblage/signature, identité et audit du binaire.
Le nouvel index SQLCipher/Keystore et les contextes n’ont pas encore été validés physiquement.
Les commits documentaires après construction ne changent pas les octets de l’APK.
