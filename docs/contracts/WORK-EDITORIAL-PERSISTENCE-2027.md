# Editorial 2027 — frontière de persistance Android

Lot Work n°3, base `2a8ad9ff830b7c14f4a543f04182897f2d95e2f2`. Contrat Claude relu au
SHA **125f1e0c970a0e7105e26ba723cdece47fa11ed1**. Ce raccord prépare l'intégration :
aucun module Editorial ou rendu Claude ajouté au graphe produit, aucune UI parallèle.
Le corpus, les catégories, les titres et les sélecteurs restent propriété Claude.

## Données et primitive retenue

`EditorialShown` conserve ID opaque, date civile d'apparition, slot DAILY/WEEK_TITLE,
semaine ISO et éventuel ID de programme. `EditorialFavorite` conserve ID et date d'ajout.
Format de payload = 1. Aucune phrase, traduction, œuvre ou copie du corpus dans ces payloads.
La date fournie reste exacte ; `journal.at` est sa projection UTC pour le tri, pas une nouvelle
date d'apparition. Les semaines ISO sont validées, y compris aux changements d'année.

Le journal Room existant, ouvert par SQLCipher en production, reçoit deux kinds :
`editorial_shown` et `editorial_favorite`. Les données personnelles restent séparées du corpus
embarqué. Elles peuvent révéler des goûts : mêmes protections, suppression par catégorie et
export chiffré que les autres données utilisateur. Le texte éditorial reste dans son module.

Cette primitive réutilise transactions, heads, tombstones, export, validation avant restauration
et effacement existants. Un fichier/SharedPreferences séparé exigerait un second contrat
d'export, de suppression et de migration, alors que le backup système est désactivé. Aucun
besoin démontré d'une nouvelle table : **Room reste version 18**, schéma et migrations SQLCipher
inchangés. Cela ne constitue pas un nouveau benchmark SQLCipher : les tests locaux emploient
Framework SQLite natif sous Robolectric, avec le vrai chiffrement portable PSBACKUP séparément.

## API indépendante du rendu

| API Repository | Garantie après succès |
| --- | --- |
| `recordEditorialShown(shown)` | Retourne la sélection réellement engagée. Première transaction gagnante ; quotidienne par date, titre par semaine ISO, même avec plusieurs Repository sur la même base |
| `setEditorialFavorite(id,on,at)` | Ajout répété sans nouvelle révision ni changement de date ; retrait répété sans duplication ; retrait via tombstone, réajout explicite possible |
| `editorialHistory(limit,offset)` / `editorialFavorites(limit,offset)` | Pages de 1…500, ordre descendant par date puis ID d'événement ; aucune limite de conservation |
| `editorialState()` | Snapshot transactionnel cohérent des deux listes, lu par pages de 500, pour le contrat synchrone Claude actuel |

Un affichage effacé n'est pas recréé implicitement par `recordEditorialShown`. Les IDs invalides,
dates/semaine incohérentes et formats futurs sont refusés. La validation d'import vérifie aussi
l'accord payload/entity/date d'index avant toute écriture. L'historique ne dépend ni de Compose
ni d'un favori. Les 510 apparitions du test dépassent la première page sans être tronquées.
Ces données sont exclues du snapshot général du dashboard : leur croissance ne doit pas
recharger tout l'historique dans Today.

`tools/platform-2027/claude-editorial-probe/JournalEditorialAdapter.kt` est un **prototype de
frontière de test**, pas un adapter branché au produit. Il implémente `EditorialStore` sans
changer les modèles Claude. L'API synchrone Claude doit être appelée sur un worker ; le probe
refuse le main thread. La couche produit future pourra matérialiser un état observable ou un
adapter suspend, à convenir avec Claude. Ne pas faire `runBlocking` sur l'UI.

## Points à convenir avec Claude avant branchement

Au nouveau HEAD `125f1e0`, Today utilise `EditorialPreferencesStore` **intérimaire**
(`editorial-2027`, clés `history`/`favorites`). Cela n'est pas le stockage durable retenu ici.
Les données sont des IDs/dates, mais `.apply()`, limite 4 200 et corruption lue comme vide
ne satisfont pas une garantie d'historique durable. Si cet intérim a été utilisé, son passage
au journal doit importer/valider les deux listes sans doublon, résoudre les conflits et ne
supprimer les preferences qu'après commit vérifié. Une liste illisible doit être signalée,
pas remplacée silencieusement. Aucune donnée de cet intérim n'existe sur la branche produit
Work ; aucune migration destructive ou suppression de preferences réalisée dans ce lot.

`TodayEditorial.store` est actuellement typé concrètement `EditorialPreferencesStore`.
Le futur raccord doit dépendre de l'interface, et déplacer `favorites()`, `setFavorite()` et
`QuoteSheet.of()` hors main : Today les appelle actuellement pendant composition/effets UI.
Le corpus/atlas chargent déjà sur worker. Remplacer simplement le store par un adapter Room
synchrone bloquerait l'UI ou échouerait sur notre garde main-thread ; compiler Today seul
ne prouve donc pas son intégration à la nouvelle persistance. Aucun parcours Today réécrit ici.

* `DailySelector.show()` retourne sa candidate, alors que `EditorialStore.record()` retourne
  Unit. Si une autre sélection a déjà gagné pour la date/semaine, le probe refuse le faux succès.
  Le raccord doit afficher la sélection engagée, ou relire l'historique et réessayer ; une API
  retournant l'engagement permettrait de résoudre ce conflit proprement. Ne pas réécrire ici le
  sélecteur éditorial. Les appels normaux puis cold start donnent la même sélection sans doublon.
* L'unicité WEEK_TITLE porte sur la semaine ISO, conformément à `WeekTitleSelector`, et non sur
  chaque jour de cette semaine. L'ID de programme est conservé mais ne change pas cette clé ;
  plusieurs titres simultanés par programme nécessiteraient une décision de contrat Claude.
* Un ID retiré d'un futur corpus reste conservé dans les données utilisateur. Actuellement,
  `EditorialHistory.items` ignore les références absentes via `mapNotNull`. Avant intégration,
  Claude doit prévoir un état « référence indisponible » ou une politique de stabilité des IDs.
  Persister l'ID seul ne garantit pas la restitution éternelle d'un texte retiré. Aucun texte
  protégé n'est dupliqué pour contourner ce point.
* Le snapshot List actuel fait des lectures complètes par appel. Il convient à l'historique
  personnel testé ; des lectures répétées sur main ou un historique énorme imposeraient un
  cache observable/pagination. Les 10k/25k mesures portent sur le corpus/recherche, pas sur
  25k favoris en SQLCipher.

## Mise à jour, export et restauration

Les transactions terminées survivent à la fermeture/réouverture de la base et n'exigent aucun
SavedState. Les payloads versionnés doivent recevoir des décodeurs/migrations explicites lors
d'une évolution ; aucune reconstruction du corpus ne doit effacer les préférences utilisateur.
Les anciens exports sans ces kinds restent acceptés. Les exports actuels contiennent aussi
historique, favoris, retraits et révisions, sans duplication après restauration répétée.

La restauration **complète du journal remplace le snapshot**, après le parcours existant de
prévisualisation/confirmation. Restaurer un ancien export sans Editorial remplace donc aussi
ces données : ce n'est pas une fusion automatique. L'export Santé portable reste un mécanisme
distinct, additif après confirmation. Un ancien APK ignorant ces kinds doit refuser leur
import explicitement ; le downgrade n'est pas garanti.

`allowBackup=false` et les règles d'exclusion couvrent tous les domaines. Une réinstallation
sans export chiffré utilisateur ne récupère pas ces données ; une clé Android Keystore ne se
reconstitue pas depuis une copie de fichier. Ne pas promettre une restauration automatique.
Voir [matrice](../PLATFORM-2027-PERSISTENCE-MATRIX.md) et [preuves du lot](../PLATFORM-2027-LOT3-VALIDATION.md).

## Raccord préparé après 1e10499

[Relais et cutover](../PLATFORM-2027-CLAUDE-RELAYS.md) : `EditorialPersonalStore` suspend,
`JournalEditorialPersonalStore` hors main, snapshot de lecture pour l'interface Claude,
sélection retournant le gagnant engagé, références historique/favori absentes explicites.
Migration des deux listes intérimaires validée en une transaction, conflits/tombstones refusés,
source nettoyée seulement après commit ; nouvel essai après interruption idempotent.
Export/restore/effacement app raccordés sans changement de schéma ou de corpus.
Bindings aux types Claude dans le profil isolé `claude-relays-*`, pas dans le graphe produit.

## Statut canonique des préparations — 9 octobre 2026

**PRÉPARATION PLATEFORME — NON NORMATIVE** : store concret, API et bindings sont disponibles, jamais imposés à Claude. Garanties de conservation/chiffrement/consentement restent normatives ; architecture et adoption produit demeurent ouvertes. Les tests verts ne valent aucune adoption ; aucun coût déjà engagé ne peut justifier une intégration.
