# Contrôle de l'IA au 1er novembre 2026

Auteur : Claude (porteur de l'IA, D-24). Branche `ccr-2063f853-zxv9rl`. Ce document fait le point sur ce qui est fait, ce qui est prouvé et ce qui ne l'est pas, ainsi que sur les écarts trouvés et leur sort.

## 1. Ce qui est livré (lots IA-1 à IA-6, D-24 à D-30)

| Domaine | Livré | Preuve |
| --- | --- | --- |
| Cerveau en ligne | Mistral Large 4 (courant) et Claude Sonnet 5.5 (exigeant), puis Haiku ; arbitre ; recherche web ; plafonds par fournisseur | Tests JVM et Robolectric ; bancs en direct (arbitre 15/15, outils 6/6) |
| Qui fait quoi (D-29) | Une décision par message ; réseau validé ; pas de préchauffage local quand le cloud répond ; repli avec ses propres consignes ; arrêt par fournisseur | `AssistantRoutingTest`, `D29AndroidRoutingTest`, `CloudAssistantTest` |
| Connecteurs | Journal, objectifs, moteur (allure, séance), Chemin (C2.1), Santé (analyses prises en charge), météo, itinéraire composé (position, durée, étapes IGN et OSM), préparation de sortie (lumière, météo horaire, eau), commentaire de trace, fiches terrain | Tests par connecteur, aucune coordonnée rendue au modèle |
| Récits (`FactNarrator`) | Brief du matin (avec la météo sur accord), bilan (ajout, D-14 intact), Santé (consentement, aucun diagnostic), semaine, chapitres, Fil | `FactNarratorTest` : nombre hors des faits, liste, question ou prescription écartés ; plafonds par écran (30 par jour) |
| Recherche | Question en langage naturel confiée à l'Assistant | `SearchQuestionTest`, recherche globale verte |
| Hors ligne (D-30) | Moteur et 10 fiches terrain sourcées, avec favoris ; Gemma rétrogradé en pack voyage facultatif ; Gemini Nano visé | `FieldGuidesTest`, `FieldGuides2027Test` |

## 2. Écarts trouvés et traités

| Écart | Trouvé par | Sort |
| --- | --- | --- |
| Transport Claude et Mistral : une réservation pouvait être rendue alors qu'un coût était possible, un tour pouvait être rejoué chez un autre fournisseur après un envoi possible, et un flux incomplet pouvait passer pour une réponse | Codex, à la réception (6 contre-épreuves sur 7 en échec) | **Corrigé** : correctifs de Codex portés, avec ses tests, dans `CloudAssistant.kt`, l'arbitre et le routage |
| Le connecteur Santé annonçait sommeil, poids et pas libres, qu'il ne sait pas lire | Codex | **Corrigé** : description et réponse « accès aux données » bornées aux 5 analyses réelles. **Fait le 01/11** : `HealthFacts` (GLM, `c3953512`) est reçu et branché dans l'outil `lire_sante_mesures` (sommeil, poids, pas) |
| `comprendre_ambition` pouvait se lire comme un avis de sécurité | Codex | **Corrigé** : marqué « analyse expérimentale, non qualifiée » |
| Le Fil pouvait épuiser les récits du brief du matin | Claude, au contrôle | **Corrigé** : plafond par écran |
| Récit Santé encore affiché après la révocation (`produceState` sans dépendance à l'accord), et cache des récits écrit en clair dans `SharedPreferences` | Codex, à la réception (PR #273) | **Corrigé** : politique observable, `rememberNarration` sur les six écrans, récits en mémoire vive seulement, anciens textes purgés. Contre-épreuve de Codex au vert, plus 6 preuves (course, chemin réel des Paramètres, stockage) |
| Trois tests d'interface en échec : Fil (date du jour), puce de retour de l'Assistant, Lentille sous charge | Claude | **Corrigés**, sans affaiblir aucune assertion ; l'application est inchangée |

## 2 bis. Suites complètes (01/11, après le portage des correctifs de Codex)

| Suite | Résultat |
| --- | --- |
| `engine-core` | 2 018 tests, 0 échec |
| `app-ui` | 1 825 tests, 1 échec, 5 ignorés |

- **L'échec :** `Pedagogy2027JourneyTest` attendait encore « votre journal » alors que l'application dit « ton journal » (D-16). Le test est aligné ; ce n'est pas lié à l'IA.
- **Depuis :** `HealthFacts` a été branché. Les lots Assistant, cloud et Santé sont verts.
- **Relance complète après `HealthFacts` :**

  | Suite | Résultat |
  | --- | --- |
  | `engine-core` | 2 018 tests, 0 échec |
  | `app-ui` | 1 835 tests, 1 échec, 5 ignorés |

  L'échec est `AssistantOriginReturnPinnedTest`, une course dans le test : il comptait le fil avant que la ligne « réponse en cours » soit remplacée par la réponse. Il attend maintenant la fin de la réponse. Résultat : 3 sur 3 seul, et 183 sur 183 dans le lot Assistant, Lentille et cloud.

## 3. Ce qui n'est pas prouvé

- **Rien n'a été exécuté sur un téléphone.** La campagne [CAMPAGNE-IA-S25](CAMPAGNE-IA-S25.md) (relais CW-UX27-025, 18 lignes) reste à faire.
- **Aucun appel réel n'a été fait aux fournisseurs depuis l'application Android** (clés du propriétaire). Les bancs en direct ont été faits depuis le serveur.
- **LiteRT-LM 0.19 n'est pas reçu** : la fermeture des dépendances dépasse les verrous. C'est sans urgence depuis D-30.
- **Les tests du module `connectors` ne tournent pas hors ligne ici.** Le code est compilé par l'application.

## 4. Points de vigilance

- **Coût :** les plafonds par fournisseur restent la barrière finale. Les récits sont limités à 30 par jour et gardés en mémoire (40 phrases).
- **Confidentialité :**
  - aucune position n'est rendue aux modèles ;
  - la météo du brief part arrondie à 10 km, et seulement sur accord ;
  - la préparation de sortie envoie à Open-Meteo le point de départ du parcours, arrondi à 10 km ;
  - la Santé ne part qu'avec deux accords.
- **Écriture :** l'IA ne fait que proposer des cartes à valider. Les outils n'écrivent rien.

## 5. Suite

1. **Codex** : recevoir ce lot (fichiers IA). Brancher Gemini Nano (AICore) selon ses règles de dépendances. Faire la campagne S25+.
2. **Claude** : corriger à partir du tableau de campagne.

## 6. Revue du raccord Gemini Nano écrit par Codex (`764de863`, branche `codex/ia-d30-nano-20261101`)

**Ce qui est juste et reste tel quel :**
- statut AICore réel (`checkStatus`), jamais déduit du nom de l'appareil ;
- aucun téléchargement ni préchauffage à l'insu de la personne ;
- arrêt volontaire distinct de l'annulation, fragments tardifs écartés ;
- historique reconstruit à chaque tour ;
- priorité cloud, puis Nano, puis le pack Gemma ;
- Gemma libéré quand Nano ou le cloud répond ;
- gardes de réponse inchangées.

**À corriger avant l'essai sur téléphone (demandes à Codex, relais CW-UX27-028) :**

1. **Taille d'entrée.** Gemini Nano accepte moins de 4 000 jetons d'entrée (documentation ML Kit Prompt API). Le raccord envoie le préambule et **tout** l'historique visible, sans limite. Un fil un peu long échouera, et l'Assistant retombera sur le moteur seul. Il faut borner :
   - mesurer avec `countTokens` si l'API l'offre, sinon compter 3 caractères par jeton ;
   - garder le préambule et la question ;
   - retirer d'abord les échanges les plus anciens ;
   - viser 3 000 jetons au plus, pour laisser la place à la réponse.
2. **Taille de sortie.** `maxOutputTokens` va jusqu'à 512. La documentation ne donne pas de plafond clair, et une version ancienne évoque 256. Il faut mesurer sur le S25+ et, à défaut, plafonner à 256.
3. **Statut « à télécharger ».** Le raccord n'en sort jamais, par principe. Nano peut donc rester indisponible indéfiniment. Il faut un geste explicite dans Paramètres → Assistant : « Préparer Gemini Nano » (`download()`), en Wi-Fi, avec la progression, jamais automatique.
4. **Fiches terrain.** Rien à faire côté Codex. Depuis ce lot, le moteur de conversation donne la fiche vérifiée au modèle du téléphone, sur un sujet de terrain (voir §7).

## 7. Fiches terrain dans les réponses hors ligne (01/11)

Sans outils, Gemini Nano et Gemma reçoivent la fiche pertinente :
- un extrait de 1 400 caractères au plus ;
- avec la consigne de s'appuyer dessus ;
- ses chiffres sont permis à la garde de réponse.

En ligne, le modèle a l'outil `lire_fiche_terrain`. Son repli local transporte la même fiche. La recherche ignore désormais les mots courants : « Quelle est la capitale… » n'appelle plus aucune fiche.

Tests : `OfflineFieldGuideTest` (3), `FieldGuidesTest` (4). Lot Assistant et Chemin du moteur : 290 tests, 0 échec.

