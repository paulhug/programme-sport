## Cycle de convergence fonctionnelle Experience 2027 — 11 octobre 2026

Base Work distante réelle `e52f2f04e4fcaba580fae7b1dd99b7cc09986159`, snapshot local initial
`de54366` propre (graphe de vérification distinct). Claude relu au début et pendant le cycle :
`e9d3f7ecb172e71b9fec8b4db2fb6c27b91c6cda`. Intégration sélective : `ab2b029` (séance
réductible), `50e9d71` (recherche) et `e9d3f7e` (bas Today). Aucun commit Editorial intégré,
aucune écriture sur Claude ou Work 2. La publication se fait par différence sur l’arbre distant
complet et avec lease ; ne jamais pousser le graphe local réduit par-dessus GitHub.

**Raccords réalisés dans le produit :**

- **Séance réductible / CW-TRAINING-005.** Surface Entraînement ouverte au démarrage récent,
  barre de reprise sur les univers navigables, Today normal retrouvé par Réduire ou retour.
  Navigation/réduction sans commande de pause/fin/validation. Notification ouvre la vraie séance,
  y compris depuis une recherche ou la carte ; son intent n’est pas rejoué après recréation.
  Repos lu par le runtime Work autoritaire, édition et résultats réels conservés. Brouillon de
  série gardé par ID lors de la réduction/navigation, supprimé après fermeture/changement d’ID. Une séance de
  la veille attend dans la barre ; durée non mesurée en français, aucun code legacy à l’écran.
- **Recherche globale / CW-SEARCH-001.** Écran/groupes/classement Claude raccordés à
  `AppModel.objectSearch`. Un seul matcher : `GlobalSearch` dans engine-core, façade
  `ObjectSearch` compatible. Catalogue, matériel, modèles, définitions et fonctions réels ;
  programmes, objectifs, séances terminées, activités et parcours après activation explicite de
  « Mes données ». Archives/mesures Santé, activités de provenance Santé, conversations et notes
  libres exclues. Lecture/matching/résolution hors Main ; révocation, suppression et révision
  invalident les résultats. Les têtes de parcours sont observées séparément du snapshot d’accueil.
  Sélection revérifiée par type/ID, retour au contexte de recherche tenu dans le ViewModel,
  jamais requête privée ni activation dans le Bundle ou une préférence persistante.
- **Bas Today / CW-TODAY-002.** Ma semaine sur les activités réellement terminées ; Geste du jour
  vers la fiche canonique, Cap vers la trajectoire du véritable objectif puis retour à Today.
  Primitives Claude inchangées, haut apprécié conservé. Les objectifs d’un programme suspendu
  ou archivé ne sont pas proposés comme actifs ; échéance héritée prise dans le moteur existant.
- **Programmes.** Suspension/archivage/reprise relisent la tête courante sous transaction :
  renommage récent préservé, objet supprimé non ressuscité, aucune règle sportive modifiée.
- **Parcours enregistrés.** Ouverture via la recherche et la liste existante sur IO, dans le
  contrôleur autoritaire de routes. Requête annulée/périmée sans publication ; sélection précédente
  invalidée pendant le chargement. Une sélection explicite du même ID relit sa géométrie actuelle,
  sans remplacer arbitrairement le brouillon lors d’une simple recréation.

**Validation du cycle :** voir [preuves, commandes et limites](docs/evidence/functional-convergence-2027/README.md).
Le bilan y distingue moteurs, Compose/Robolectric, instrumentation compilée et résultats Android
réellement obtenus. Aucun test Galaxy revendiqué, aucune campagne Santé dense de 600 secondes rejouée.

**Acquis conservés :** Santé → recherche → métrique → période → original et actions d’objectif
Progrès du checkpoint précédent ; 201 fiches/cinq guides, réserve synthétique/anatomique,
consentements, données, sauvegardes, version 0.46.0/code56 et signature Preview. Aucun deuxième
accueil Santé, moteur sportif, renderer pédagogique ou concept Outdoor inédit créé.

**Reprise utile :** suivre les nouveaux relais Claude. Pour le banc ART, diagnostiquer le
lancement/idle de la règle Compose sur un runner accéléré, sans répéter les mêmes timeouts TCG.
Aucun succès natif de ce cycle ; preuves négatives conservées, cause non attribuée au produit. Synthèses globales Santé/résolutions visuelles multi-familles restent à adopter ;
primitives streaming/originaux déjà disponibles. GPS/tuiles Galaxy, Gemma avec vrais poids,
coût SQLCipher de la grande archive et SEC-O2 restent ouverts. Accessibilité physique, police 200 %,
rotation/process death, cartes GPU et clavier Galaxy doivent être distingués de leurs bancs.
Les scènes/illustrations/3D/vignettes et leur relecture restent chez Claude ; aucun contenu Work 2
intégré. Aucun arbitrage propriétaire nouveau imposé ; SEC-O2 reste sa décision.

Passation détaillée : [relais Work](docs/GALAXY-0460-CLAUDE-HANDOFF.md),
[registre canonique](docs/contracts/CLAUDE-WORK-RELAYS.md),
[réserve réutilisable](docs/EXPERIENCE-2027-PRODUCTION-RESERVE.md).

Dernière candidate utilisateur **historique connue** : 0.46.0/code56, Run65 `38052466440`,
source `eaa99df1581ff53c330272ed6ce73743764cc882`, Preview historique ; aucune livraison nouvelle.

[Historique de passation avant ce lot](docs/archive/work-handoff-before-reserve-lot5.md) ;
[garanties](PROJECT-LAWS.md), [défauts ouverts](KNOWN_ISSUES.md),
[registre canonique Claude en lecture seule](docs/contracts/CLAUDE-WORK-RELAYS.md).
