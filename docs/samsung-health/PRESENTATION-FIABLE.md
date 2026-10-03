# Présentation Samsung et frontière de confiance — 3 octobre 2026

> **État courant :** le méga-cycle multi-sources est autorisé par la directive utilisateur du
> 3 octobre. Le gel antérieur est historique, pas une interdiction actuelle. Voir
> [architecture, limites et validation](MEGA-CYCLE-MULTI-SOURCES.md) et
> [recette du nouveau lot](RECETTE-MULTI-SOURCES-GALAXY.md). Run 44 reste la référence
> physique des 17 éléments ; aucune validation générale nouvelle n’est revendiquée.

## Évidence et périmètre

Retour utilisateur sur l’APK du run 43 : **lecture réelle réussie et archive confirmée de
17 éléments**, photographiées sur Galaxy. Cela établit ce parcours exercice sur cet appareil,
pas la disponibilité de toutes les familles, ni la justesse de tous les champs.
Le premier correctif de navigation a permis cette lecture. La présentation JSON dominante et
la relecture du seul premier élément étaient ensuite des défauts d’utilisabilité confirmés.

Branche `chatgpt/samsung-health-android-043`, base du présent lot
`87ffde6cfdd4fb6ea0fbc9860530417c29328675`. Version **0.43.0 / 53** maintenue.
Aucun Assistant, prompt, réseau produit, migration, adaptateur SDK, format chiffré ou workflow
modifié. Aucune nouvelle lecture fournisseur déclenchée pour consulter une archive locale.

## Contrat de confiance

`RawHealthRecord` et les pages chiffrées sont la référence conservée. C’est la projection des
champs publics réellement exposés par le SDK, **pas une capture des octets du protocole privé
Samsung**. Cette limite préexistante ne doit pas être rebaptisée fidélité binaire intégrale.

`TrustedHealthDisplay` produit un modèle de lecture éphémère. Il n’écrit ni dans l’archive,
ni dans le journal. `DisplayEvidence` lie valeur/unité brutes (JSON intact), valeur/unité
normalisées, clé fournisseur, provenance, instant/offset source, version du mapper et règle
`health-display-1`. `toString()` masque les valeurs, comme le modèle brut existant.
Les valeurs normalisées n’ont **pas** encore de table persistée ni de raccordement analytique.

- Calculs décimaux `BigDecimal`, sans passage intermédiaire en `Float`/`Double`.
- Unités admises par liste explicite et sensible à la casse. Jamais de déduction depuis le
  nombre ou le nom approximatif d’un champ. `UNVERIFIED_SOURCE_UNIT` reste non interprétée.
- Durée ISO-8601 : conversion exacte en secondes décimales puis heures/minutes/secondes,
  fractions jusqu’aux nanosecondes. `PT10M11.64S` s’affiche `10 min 11,64 s`.
- 40 min → 2 400 s normalisées → `40 min` ; 40 s → `40 s`.
- 40 mL → 0,040 L normalisés → `40 mL` ; 40 L → `40 L`.
- m/km, g/kg et sous-unités, mL/L : facteurs exacts, inverse testé. HRV en ms reste ms.
- m/s → km/h par ×3,6 exact. La réciproque vitesse→allure est **calculée et approximative**,
  marquée `≈`, arrondie à 0,01 s/km par HALF_UP ; aucune allure n’est présentée comme mesure
  fournisseur. Vitesse nulle/négative : aucune allure calculée. Le km/h fourni est conservé
  comme base exacte propre, sans division implicite potentiellement périodique par 3,6.
- °C, bpm, %, W, kcal, mmHg, mmol/L, mg/dL restent explicitement identifiés. Aucune conversion
  entre concentrations médicales, molécules, fractions et pourcentages n’est supposée.
- `null` reste absent. Un zéro explicitement fourni est affiché. Une chaîne invalide,
  durée négative, unité inconnue ou valeur non finie reste brute et non interprétée.
- Les nombres excessifs sont refusés à l’interprétation (précision/échelle bornées), sans
  suppression de la valeur brute. Cette couche ne certifie pas la plausibilité clinique.
- Aucun total/moyenne n’est inventé entre segments. Le résumé reprend seulement les valeurs
  du segment unique ; les séances multi-segments se parcourent individuellement.

La réversibilité s’entend comme **reconstitution sémantique exacte par valeur normalisée +
règle + source conservée**, pas comme analyse de la prose française. Le JSON conserve aussi
la forme lexicale reçue de la projection. Un consommateur futur ne doit jamais reparcourir
le texte affiché pour retrouver une mesure. Toute extension du registre change sa version
lorsqu’elle change une sémantique existante et doit ajouter ses vecteurs d’essai.

## Temps et fuseaux

Les chaînes d’instants originales ne changent pas. La vue utilise `ZoneId.systemDefault()` :
par exemple `2025-09-27T10:43:59.268Z` → `27/09/2025 12:43:59.268 · Europe/Paris (UTC+02:00)`.
L’identifiant de zone **et** l’offset effectif sont affichés. Le changement d’heure est donc
non ambigu, même quand 02:30 existe deux fois. Toutes les fractions sont conservées.
L’offset fourni par Samsung reste distinct de la zone du téléphone ; un offset absent
n’est jamais réinventé. Le JSON complet expose les instants, offsets, import et provenance.

## Parcours

- Aperçu et archive : liste humaine paginée (20 éléments affichés à la fois), sport français,
  date locale et résumé. Tous les sports du SDK 1.1.0 fourni ont un libellé français testé
  contre l’énumération réelle. Un futur sport inconnu est explicitement non interprété.
- `Voir les N éléments` ouvre l’archive complète page source par page source. L’intégralité
  de l’archive est authentifiée ; une seule page déchiffrée est retenue pour la consultation.
- Fiche : précédent/suivant, mesures présentes, source/appareil, segments, séries fines et
  points GPS consultables. GPS exclu reste « non demandé », pas « trajet vide ».
- `Vérifier · …` expose la trace de conversion d’une mesure ; `Données techniques brutes`
  donne l’enveloppe complète (y compris nulls, unités inconnues et provenance) par blocs de
  4 000 caractères. **La concaténation des blocs est exactement le JSON complet** ; l’ancienne
  limite d’affichage à 16 000 caractères disparaît.
- Passage en arrière-plan : détails, aperçu et page déchiffrée fermés/effacés de l’état UI.
  Les archives chiffrées restent intactes. Protection écran FLAG_SECURE existante conservée.

## Validation locale et limites

Fixtures explicitement synthétiques, clés AES temporaires, aucune archive personnelle copiée
au dépôt et aucun appel au service Samsung dans ces tests.

- Conversions : inverses exacts sur chaque unité admise testée, durée fractionnaire,
  secondes/minutes/heures, m/km, m/s/km/h/allure, g/kg, mL/L, °C, bpm, ms, %, unités médicales,
  null vs zéro, valeurs invalides, inconnues, très grandes, changement d’heure été/hiver,
  fraction à neuf décimales, aller-retour d’instants et non-mutation du JSON source.
- Chiffrement : consultation de pages sans modifier leurs octets, seconde page accessible,
  mauvaise clé/corruption non masquées, limites de pages et reprise existantes.
- UI Robolectric rendu natif : 17 éléments tous accessibles, fiche du 17e, précédent/suivant,
  durée lisible, heure locale explicite, null masqué, vérification d’une conversion, JSON
  exact, retour liste, deuxième page source, série de 240 points, JSON >16 000 caractères.
- Formats 411 × 891 et 360 × 640 à 130 % de police ; régression navigation Samsung/TCX,
  insets clavier et contrôles de lecture existants réexécutés.

Ces tests n’établissent pas une nouvelle recette physique. Sur Galaxy, comparer les 17
éléments déjà archivés avec Samsung Health, puis contrôler les séries/GPS réellement reçus.
Aucun besoin de supprimer/réimporter l’archive. Aucun raccordement Assistant dans ce lot.
Le gate Android complet transversal reste distinct du build de recette ciblé autorisé.

Exécution finale locale : **73 tests, 0 échec/erreur** (9 domaine, 8 archives chiffrées,
56 sélection Samsung app-ui/SDK), Gradle `BUILD SUCCESSFUL` en **1 min 44 s**.
Les 12 contrôles statiques du workflow de recette et `git diff --check` passent.
Les rendus natifs 411 × 891 / 360 × 640 à 130 % ont été inspectés. Les trois points
quantifiés (recette physique précédente, tests locaux, APK signé) restent distincts.

## Livrable signé vérifié

Run **44 / 37099507715**, source **`79d3443d0c47487a424490664c143535f7f0ab5c`**, réussi.
APK **92 664 333 octets**, SHA-256
`e174b6ddf05fb71d85bfa028993f8c4e659b5c619ba3fa9cfb555975d79a5c38`.
Signature v3 Preview historique, package/version inchangés, classes de cette présentation
et du SDK réel présentes, audit 22/22 : vérifiés sur les octets téléchargés.
Le commit de passation suivant ne change que la documentation. Aucun nouveau build requis.

Le runner a nettoyé sa clé et son SDK. La neutralisation du pointeur SDK Actions a rencontré
la vérification d’identité GitHub et n’est pas confirmée ; action propriétaire précise
dans [RECETTE-SIGNEE-GALAXY.md](RECETTE-SIGNEE-GALAXY.md). Cela ne modifie ni la signature,
ni les protections de l’APK déjà produit. Nouvelle recette physique toujours à effectuer.
