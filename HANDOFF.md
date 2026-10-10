## Après le lot 5 — premiers raccords fonctionnels Experience 2027

Base Work distante relue `93720812e760548d23adc1e9a1b9feb2d053f06c`. Claude `f87ab65d` à
l’ouverture, puis `064e6d79d9be82a22b56dbe2ec99ee6e75cb52e2` et registre canonique relus avant
publication : Editorial et pause propriétaire, aucune nouvelle adoption Experience. Snapshot local
initial `e76c226` propre, graphe distinct de GitHub. Publication différentielle sur le parent distant
réel, arborescence complète conservée et lease ; toujours reprendre sur les HEAD réels.

**Deux parcours désormais raccordés dans l’application :**

- **Santé → recherche → métrique → période → original.** `HealthReading2027.search` consomme
  désormais `readHealthSummary` en streaming : compte exact, premières/dernières observations,
  producteurs distincts, zéro et exclusions, révisions et reçus vérifiés. L’écran existant lit des
  séries compactes, sans conserver toutes les mesures fines. Pagination des métriques au-delà de
  40, accès aux sources et retour à la requête conservés. Budgets, cancellation et refus sans résultat
  partiel préservés. Les accueils/familles Santé et leur synthèse pluriannuelle visuelle restent ouverts.
- **Progrès → objectif → gérer → modifier/suspendre/reprendre/archiver/réactiver.** Réutilisation
  de `GoalActionsSheet` et du formulaire existants selon PROGRAMS-2027 §4 / PROGRESS-2027 §7.
  Le détail reste accessible après suspension/archivage et recréation d’Activity. Les mutations de
  statut relisent la tête courante sous transaction : aucun écrasement d’un renommage concurrent,
  aucune résurrection d’un objectif supprimé, activités/faits conservés. Le placement de l’action
  reste libre pour Claude ; aucune règle de planification modifiée.

**Recherche transversale : moteur et adaptateur Android prêts, écran global non raccordé.**
`ObjectSearch` est l’unique matcher, déplacé depuis le bridge de réserve ; `AppModel.objectSearch`
lit les objets réels courants hors Main et résout par type/ID canonique. Exercices, matériels,
définitions, modèles et destinations publiques ; programmes, objectifs, séances, activités et
parcours uniquement avec scopes explicites. Activités de provenance Santé/legacy soumises à une
autorisation supplémentaire ; aucune copie des archives Santé ou conversations dans un index.
Résolution revérifiée après modification/suppression/retrait d’accès. Finder reste fonctions seul :
groupes, classement, consentements et navigation globale attendent Claude, aucun faux résultat
ni deuxième écran de démonstration. [Entrée et API](docs/EXPERIENCE-2027-PRODUCTION-RESERVE.md).

**Validation : 42 cas ciblés distincts verts**, compilation stricte incluse ; parcours Compose,
révisions/exclusions, sources et pagination, confidentialité, têtes courantes et recréation Activity.
[XML, commandes, hashes et limites](docs/evidence/functional-completion-2027/README.md).
Recherche synthétique de 20 161 observations : **4 795 ms hôte**, une série retenue avec compte exact ;
pas de mesure de pic mémoire ni de performance Galaxy. Export réel de la réserve et trois paquets
publiés régénérés/vérifiés ; scénarios/anatomie/aperçu identiques. Aucun nouveau cas natif :
Framework SQLite/Robolectric API34 et Compose Skia, pas SQLCipher ART, Keystore, GPU ou mort OS.

**Point de reprise :** Claude peut raccorder l’API de recherche et choisir les synthèses Santé sur
les primitives existantes ; Work pourra monter ces décisions adoptées sans nouvel index. GPS/tuiles
Galaxy, inférence avec vrais poids Gemma, coût natif Santé >600 s et SEC-O2 restent ouverts, sans
être des blocages globaux. L’instrumentation par phases du lot 5 reste disponible, aucun rerun dense
sans meilleures conditions. Bas Today, accueil avec séance active, vignettes/3D et axes terrain
restent décisions Experience ; ne pas lancer les concepts futurs ni retoucher le haut Today.

Aujourd’hui/201 fiches/5 guides, données, consentements, Preview, version/code56, schémas et
sauvegardes préservés. Aucune APK nouvelle, bêta, Release, Actions, fusion Editorial, écriture Claude
ou accès Work 2. [Réserve et limites du lot 5 acquis](docs/GALAXY-0460-LOT5.md),
[relais Claude détaillé](docs/GALAXY-0460-CLAUDE-HANDOFF.md).


Dernière candidate utilisateur **historique connue** : 0.46.0/code56, Run65 `38052466440`,
source `eaa99df1581ff53c330272ed6ce73743764cc882`, Preview historique ; aucune livraison nouvelle.

[Historique de passation avant ce lot](docs/archive/work-handoff-before-reserve-lot5.md) ;
[garanties](PROJECT-LAWS.md), [défauts ouverts](KNOWN_ISSUES.md),
[registre canonique Claude en lecture seule](docs/contracts/CLAUDE-WORK-RELAYS.md).
