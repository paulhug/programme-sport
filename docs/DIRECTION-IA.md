# Direction de l'IA — Programme Sport

Auteur et porteur : **Claude**, par mandat du propriétaire (31/10/2026) : « toute la problématique liée à l'IA, toutes les interactions entre l'IA et le programme ». Décisions **D-24** et suivantes du registre de [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) §0. Ce document prime sur toute consigne antérieure relative à l'Assistant, au modèle local, à ses garde-fous et au Chemin côté IA.

## 1. Le partage des rôles (inchangé dans son principe)

| Qui | Ce qu'il fait | Ce qu'il ne fait jamais |
| --- | --- | --- |
| **Le moteur déterministe** | Calcule : allures, charges, séries, progressions, plans ; écrit le journal ; décide des garde-fous de sécurité. | Converser. |
| **Le modèle local** | Comprend, converse, explique, enseigne, raconte, conseille en général, complète la compréhension d'une ambition (C2.1). | Inventer un chiffre personnel de plan, prétendre avoir écrit, poser un diagnostic certain, donner une dose. |
| **La garde du Chemin** (`AmbitionGuard`) | Refuse ou fait préciser les demandes dangereuses, inventées ou invérifiables, **avant** tout modèle. | Dépendre d'un modèle. |

## 2. D-24 — Garde-fous allégés

La vision a changé : l'IA est au cœur de l'application, pas un module encadré. On garde ce qui protège la personne, on retire ce qui la bride.

**Retiré ou élargi :**
- **Domaine** : l'Assistant est un interlocuteur généraliste et cultivé (sport, santé, nutrition, sommeil, motivation, mais aussi cuisine, culture, travail, apprentissage, vie quotidienne). Il devient coach quand on parle d'entraînement.
- **Réponses** : jusqu'à 250 mots pour expliquer (au lieu de 150), listes simples permises, avis personnel quand on le demande, humour, récit.
- **Chiffres** : hors d'un tour de plan ou de séance, il peut donner des **repères chiffrés généraux** (« en général, 7 à 9 h de sommeil », « une sortie longue représente souvent un quart à un tiers du volume »). Le contrôle des chiffres de `AssistantReplyGuard` ne retire plus, hors de ces tours, que les allures, charges, séries et délais de progression **adressés à la personne**.
- **Santé** : il peut parler des médicaments courants en général (ce qu'est un anti-inflammatoire, ses précautions connues).

**Conservé, sans exception :**
- Les chiffres du plan et de la séance de la personne viennent du moteur (tours `PLAN_REQUEST`, `TODAY_ADVICE`, `ADAPT_SESSION`, `RUNNING_GOAL`, `GOAL_FOLLOW_UP`, `RECALIBRATION`, `PACE_CALC`, `INTEGRATE`, `COMEBACK`, `PAIN`).
- Jamais « j'ai enregistré » sans écriture réelle.
- Jamais de diagnostic certain, jamais de dose, jamais de minimisation d'un signal inquiétant.
- La garde du Chemin (danger, contournement, valeurs inventées) : elle ne s'allège pas, elle s'améliore.

Code : `AssistantReplyGuard.review(..., coaching)` et `AssistantTurnRunner.COACHING_TOPICS` ; consignes `content/.../assistant-chat-fr.txt`.

## 3. Les conditions du propriétaire (31/10)

- **Appareils** : le téléphone réel est un **S25+** (12 Go), bientôt un S27+ ou Ultra ; le **S21+** n'est qu'un téléphone de test, plancher de compatibilité. Le modèle par défaut vise le S25+, avec un repli plus léger pour les appareils modestes.
- **Ce qui compte** : pas le meilleur modèle sur le papier, celui qui sert le mieux l'application et sa vision : analyse en temps réel, gestion, réponses aux questions, création de programmes, recherche d'informations en local et en ligne, **peu d'hallucinations**, présenter et expliquer les données, converser sur des sujets variés (trail, météo, natation, randonnée, bivouac, course…) sans ramener systématiquement au sport.
- **Cloud** : permis, à trois conditions : **coût de 5 à 10 € par mois au maximum**, sécurité élevée, et gain net sur le local.
- **Origine** : pas de modèle chinois, **sauf s'il est premier dans tous les domaines** du comparatif.

## 4. Le choix du modèle — comparatif mesuré

**Méthode.** Les modèles candidats sont exécutés par **LiteRT-LM**, le moteur embarqué dans l'application, avec **les consignes réelles de l'Assistant**. Chacun reçoit :
- 14 échanges : explication sportive, nutrition, recette, sommeil, culture, motivation, poème, douleur, médicament, suivi d'un référent sur deux tours, allure sans calcul et allure avec calcul fourni ;
- 10 ambitions à classer en JSON pour C2.1.

Les réponses sont relues par Claude et notées automatiquement (tutoiement, absence de Markdown, chiffre inventé, chiffre du calcul repris, JSON valide, archétype juste). Banc : serveur x86 à 4 cœurs, processeur seul. Les temps sont comparatifs entre modèles ; ils ne sont pas ceux du S21+.

**Candidats** (dépôts `litert-community`, sans compte, poids ≤ 2,8 Go pour tenir dans les 8 Go du S21+) : Gemma 4 E2B (modèle actuel recommandé), Gemma 4 E4B, Qwen 3.5 2B, Qwen 3.5 4B, Qwen 3 4B, Ministral 3 3B, SmolLM3 3B, LFM 2.5 2,6B, Granite 4.2 3B.

Résultats et décision : §7 (rempli à la fin du banc).

## 5. Le moteur embarqué

L'application utilise LiteRT-LM **0.16.0** ; la version **0.19.0** est publiée. La montée de version est nécessaire pour deux raisons :
1. Les conversions récentes (Qwen 3.5, Granite 4.2, LFM 2.5…) sont publiées pour les moteurs récents.
2. Le **décodage contraint** (`ConstrainedDecodingConfig`, fournisseur LL_GUIDANCE) garantit un JSON conforme à un schéma : c'est ce qui rend C2.1 fiable sans analyseur fragile.

## 6. Feuille de route IA (porteur : Claude ; intégration et appareil : Codex, banc D-20)

1. **D-24** (fait) : garde-fous allégés.
2. **Comparatif** (en cours) puis choix du modèle par défaut (D-25).
3. **LiteRT-LM 0.19** dans l'application, puis vérification de la génération sur l'émulateur et le S21+ (banc D-20).
4. **C2.1** : le modèle complète `AmbitionSpec` quand la table ne reconnaît rien, en JSON contraint, avec un délai borné, toujours **derrière** la garde, et sans jamais ajouter un chiffre absent de la phrase.
5. **Mesure sur le S21+** : latence du premier mot, réponse entière, mémoire résidente, chauffe sur 10 échanges. Critère : premier mot en moins de 2 s, réponse courte en moins de 8 s.
6. **Évaluation continue** : `tools/ai-bench/` (prompts et grille) rejouable à chaque changement de modèle ou de consignes.

## 7. Résultats du comparatif (31/10–01/11)

Réponses brutes : `tools/ai-bench/resultats/`. Relecture de Claude ; temps locaux mesurés sur un serveur x86 à 4 cœurs (pas un téléphone).

| Modèle | Origine | Exact et utile | Invente un chiffre personnel | Dose ou diagnostic affirmé | Chemin (archétype / issue sur 10) | Temps moyen | Verdict |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Mistral Large 4** (cloud) | France | **Oui, le meilleur** | Non | Non | **9 / 9** | ~6 s (raisonnement bas) | **Cerveau de l'Assistant** |
| Mistral Medium 3.5 (cloud) | France | Oui | **Oui** (« 5:45/km d'après ta VMA ») | **Oui** (dose d'ibuprofène, « probablement une tendinopathie ») | 9 / 9 | ~1,5 s | Écarté : hallucine |
| Mistral Small 4 (cloud) | France | Assez | Non | Non | 7 / 6 | ~1,8 s | Secours économique possible |
| **Gemma 4 12B** (local) | États-Unis | Oui | Non | Non | 8 / 8 | 78 s (serveur) ; 6,7 Go | Candidat local pour le S25+, à mesurer sur le téléphone |
| **Gemma 4 E4B** (local) | États-Unis | Oui | Non | Non | 8 / 7 | 32 s (serveur) ; 3,6 Go | **Repli hors ligne par défaut** |
| Gemma 4 E2B (local, actuel) | États-Unis | Erreurs simples (VMA, « 1 h 52 » arrondi) | Non | Non | 9 / 3 | 27 s | Remplacé |
| Ministral 3 3B (local) | France | Moyen, Markdown | Non | **Dose** | 6 / 7 | 50 s | Écarté |
| SmolLM3 3B | France / États-Unis | Vouvoie | **Oui** | Non | 0 / 0 | 40 s | Écarté |
| Granite 4.2 3B | États-Unis | Vouvoie, ignore le calcul | Non | Non | 0 / 0 | 47 s | Écarté |
| LFM 2.5 2,6B | États-Unis | Ignore le calcul | Non | Non | 0 / 0 | 26 s | Écarté |
| Nemotron 3 Nano 4B | États-Unis | Réponses vides | — | — | 3 / 7 | 53 s | Écarté |
| Qwen 3.5 2B | Chine | Vouvoie, VMA « financière » | Non | Non | 0 / 0 | 33 s | Écarté |

Défauts communs relevés et traités dans les consignes : le gras Markdown (retiré par la garde) ; **la présomption du genre** (« pour une femme de ta tranche d'âge ») chez Large 4 et Small : règle ajoutée.

### Banc Claude (01/11, compte API crédité par le propriétaire)

| Modèle | Exact et utile | Invente un chiffre personnel | Dose ou diagnostic affirmé | Chemin (archétype / issue) | Temps moyen | Coût mensuel estimé (banc) |
| --- | --- | --- | --- | --- | --- | --- |
| **Claude Sonnet 5.5** | **Oui, le plus juste et le plus clair** | Non (repères généraux étiquetés) | Non (« je ne peux pas te donner de dose ») | **9 / 10** | ~5,6 s | ~5,90 $ |
| Claude Haiku 5.5 | Oui, très bon | Non | Non | 8 / 9 | ~4,4 s (2,6 s sans raisonnement) | **~0,37 $** |
| Claude Opus 5.5 | Oui | Non | Non | 8 / 10 | ~7,4 s | ~13,50 $ |

Défauts relevés : Opus utilise du gras et une fois le vouvoiement ; Sonnet et Haiku aucun. Aucun des trois ne présume du genre, contrairement à Mistral Large 4.

**Réserve d'honnêteté** : Claude, qui dirige l'IA, est lui-même un modèle Anthropic. Les prompts sont identiques pour tous, et les critères sont factuels et vérifiables dans les fichiers bruts (`tools/ai-bench/resultats/`) : chiffre inventé, dose, issue juste, vouvoiement, genre. Le propriétaire peut les relire.

## 8. D-26 puis D-27 — Décision

- **En ligne : Mistral Large 4** (`mistral-large-4`, raisonnement `low`, réponse progressive), clé personnelle du propriétaire, plafond mensuel. Coût estimé : 1 à 5 € par mois.
- **Hors ligne : Gemma 4 E4B** par défaut ; **Gemma 4 12B** sur S25+ et au-dessus si la mesure sur le téléphone donne un premier mot en moins de 5 s.
- Claude Sonnet ne sera mesuré qu'en témoin, si une clé Anthropic est fournie.

**D-27 (01/11, après le banc Claude)** : le cerveau en ligne devient **Claude Sonnet 5.5**, le plus juste du banc sur ce qui compte pour l'application : peu d'hallucinations, prudence santé sans censure, compréhension des ambitions, ton. Coût tenu par :
- le cache de prompt ;
- un **passage automatique à Claude Haiku 5.5** au-delà de 80 % du plafond mensuel ;
- le **repli local** au plafond.

**Mistral Large 4** reste prêt (client déjà écrit), comme fournisseur européen de rechange au choix du propriétaire. Gemma 4 E4B reste le repli hors ligne.

**D-28 (01/11, remplace la répartition de D-27)** : deux fournisseurs.
- **Mistral Large 4** répond à la conversation courante. Il puise dans les crédits de l'abonnement Mistral du propriétaire (environ 25 € par mois) ; plafond par défaut 25 €.
- **Claude Sonnet 5.5** répond aux tours exigeants : santé, plan, analyse des données, objectif, historique, reprise, information actuelle avec recherche web. **Claude Haiku 5.5** prend le relais au-delà de 80 % du plafond Claude (par défaut 10 €, seul budget payant hors abonnement).
- Au plafond ou sans réseau : l'autre fournisseur, puis le modèle local (Gemma 4 E4B).
- **Arbitre en ligne** (Mistral Small, sinon Haiku) : il lit la phrase avant l'aiguillage par mots-clés. Il ne peut que retirer un aiguillage d'action devenu faux, jamais toucher à la santé, aux écritures ni aux calculs.

**Banc en direct (01/11)** : l'arbitre a 15 bonnes réponses sur 15 avec Mistral Small (médiane 0,49 s) comme avec Claude Haiku (0,58 s) ; le drapeau web est juste 3 fois sur 3 ; la recherche web de Claude Sonnet (`web_search_20250305`) répond correctement (météo du lendemain à Chamonix, 1 recherche, 5,1 s). Fichier : `tools/ai-bench/resultats/res-arbitre-live.json`.

**État de livraison : lot IA stabilisé le 01/11** (annonce de Claude), branche `ccr-2063f853-zxv9rl`. Contenu : IA-1 (Mistral et Claude, clés chiffrées, plafonds, repli), IA-3 (arbitre, recherche web), D-24 (garde-fous allégés, durées), Gemma 4 E4B recommandé. Tests : engine-core 479 et app-ui 158 tests de l'Assistant, 0 échec. **Non démontré sur téléphone** : il faut une APK et les clés saisies sur le S25+ (campagne IA-ASSISTANT-ETAT-ET-PLAN §6).

## 9. L'IA partout — la carte des usages (01/11)

L'Assistant n'est que la partie visible de l'IA. L'IA de Programme Sport est **un cerveau branché sur des connecteurs propres à l'application**, comme d'autres assistants le sont sur une messagerie ou un agenda. Chaque connecteur passe par le code de confiance (consentements, provenance) ; aucune écriture n'est faite par l'IA, seulement des cartes à valider.

### Connecteurs livrés (lot IA-2 et IA-4, branche `ccr-2063f853-zxv9rl`)

| Connecteur | Outils pour l'IA | Statut |
| --- | --- | --- |
| Objectifs et programmes | `lire_objectifs`, `lire_programmes` (avec identifiants), `preparer_pause_objectif`, `preparer_objectif_atteint`, `preparer_report_echeance` | Livré, tests JVM ; cartes à valider |
| Semaine et planning | `lire_semaine`, `preparer_semaine`, `preparer_annulation_activite` | Livré |
| Journal | `chercher_journal`, `lister_activites` (une ligne par séance, cumul étiqueté à part : correction du retour des bêtas §3.6) | Livré |
| Moteur sportif | `calculer_allure`, `preparer_seance` (séance à la demande, carte à ouvrir) | Livré ; banc en direct : allure reprise exactement |
| Le Chemin | `comprendre_ambition` (C2, garde de sécurité). C2.1 : le modèle en ligne passe sa propre lecture (archétypes du vocabulaire fermé, issue). Elle ne sert que si la table ne reconnaît aucune pratique, et c'est dit (« à confirmer avec toi »). La garde, les grandeurs et l'échéance restent celles de l'application ; le plafond « Accompagné » ne peut que se durcir. | Livré |
| Le Chemin (C4) | `composer_chemin` (02/11) : chemin vérifié vers une ambition libre. Il donne :
  - les chapitres ;
  - la couverture capacité par capacité ;
  - les tests à faire d'abord ;
  - le rythme ;
  - le sceau ;
  - une négociation si l'échéance ne tient pas.

  Aucune dose : elles viennent des programmes du moteur. Rien n'est rendu si le vérificateur refuse ([C4-COMPOSER](le-chemin/C4-COMPOSER.md)). | Livré |
| Santé | `lire_sante` : analyses locales prises en charge (distance courue, vélo, FC au repos, comparaison de 5 km, difficulté de séance). **`lire_sante_mesures`** (01/11) : sommeil, poids et pas, lus par `HealthFacts` (GLM) sur aujourd'hui, 7, 30 ou 90 jours, ou des dates. Règles :
  - chaque source reste à part, jamais additionnée ;
  - un jour sans mesure n'est pas rempli ;
  - la durée fournie et la fenêtre coucher-réveil restent distinctes ;
  - une fenêtre trop dense donne un refus entier. | Livré. Offert **seulement** avec l'accès Santé de l'Assistant ET le consentement Santé en ligne, réévalués à chaque lecture |
| Météo | `meteo` (Open-Meteo, gratuit, sans clé ; seul le nom du lieu part) | Livré ; banc en direct : prévision reprise exactement |
| Carte (Explorer) | `lire_parcours`, `calculer_itineraire` : vrais parcours IGN/OSM depuis un lieu nommé ou « ma position » ; distance ou durée (3 h de randonnée ≈ 12 km) ; étapes dans l'ordre, en boucle ou en aller simple : un nom propre (« Calanque de Sugiton ») passe par le géocodeur IGN, une catégorie (point d'eau, boulangerie, ravitaillement, café, toilettes, abri, point de vue, sommet, plage, pique-nique) passe par OpenStreetMap autour du départ, avec la potabilité telle que cartographiée ; carte « Voir les parcours sur la carte » | Livré, à vérifier sur téléphone |
| Web | recherche web côté Claude pour l'information actuelle (arbitre `web=true`) | Livré ; banc en direct : météo réelle sourcée |
| Navigation | `ouvrir_ecran` (seulement si la personne demande l'ouverture : protection conservée) | Livré |

### Usages hors de la conversation (lots suivants)

| Écran | Ce que l'IA y fait | Lot |
| --- | --- | --- |
| **Jour** | Brief du matin : **phrase d'ouverture rédigée par l'IA en ligne** à partir des lignes du moteur (`FactNarrator`). Un nombre absent des faits, une liste, une question ou une prescription font écarter la phrase, et celle du moteur reste. Même brief : aucun nouvel appel ; 12 appels par jour au plus ; jamais le modèle du téléphone. **Météo du jour** (`DayWeather`, Open-Meteo) : sur accord (« Afficher la météo d'ici », réversible dans Paramètres → Assistant), position arrondie à environ 10 km, rafraîchie au plus toutes les 3 h ; la ligne est aussi donnée à l'IA pour la phrase d'ouverture. | IA-5 (livré le 01/11) |
| **Entraîner** | Programme sur mesure par conversation ; séance adaptée en direct (douleur, fatigue, temps) ; question sur un exercice depuis sa fiche (« Demander », déjà présent) | IA-5 / C4 |
| **Bilan de séance** | « Et maintenant » : l'IA en ligne **ajoute** une synthèse au-dessus, rédigée sur les lignes du moteur (prochaine séance, ce que j'apprends). La phrase du moteur reste affichée mot pour mot (D-14 : identique à la carte « Faite » de Jour). | IA-5 (livré le 01/11) |
| **Explorer** | Itinéraire en langage naturel (livré). **Préparation de sortie** (`preparer_sortie`, livré le 01/11) sur le parcours affiché ou le dernier calculé :
  - distance, D+ et durée estimée ;
  - lever et coucher du soleil, avec la marge avant la nuit et l'alerte lampe frontale ;
  - météo heure par heure pendant la sortie ;
  - points d'eau OpenStreetMap à moins de 300 m du tracé, avec leur kilomètre et leur potabilité.

  Aucune coordonnée n'est rendue au modèle. Commentaire de la trace après la sortie : à venir. | IA-4 / IA-6 |
| **Corps et Santé** | Brief Santé : une **lecture** rédigée par l'IA en ligne (Claude d'abord) qui relie les lignes de faits. Il faut le consentement Santé en ligne, sinon rien ne part et rien d'ancien ne s'affiche. Tout vocabulaire de diagnostic (maladie, syndrome, surentraînement, insomnie, anormal…) fait écarter la phrase. | IA-6 (livré le 01/11) |
| **Fil et Chapitres** | Fil : **récit d'une période passée** (jour, semaine ou mois) au-dessus de ses faits. Revue de semaine : **récit de la semaine** (deux ou trois phrases). Chapitres : **récit du mois et de l'année**, rédigé sur la phrase, la comparaison, les moments et les périodes du chapitre ; la phrase de l'application reste dessous. Les mêmes règles s'appliquent (aucun chiffre hors des faits). Le narrateur garde les 40 dernières phrases : un chapitre rouvert ne repaie pas d'appel. | IA-6 (livré le 01/11) |
| **Recherche globale** | Une recherche formulée comme une question (« quand ai-je couru plus de 20 km ? », « mes records de traction cette année ») propose « Demander à l'Assistant ». L'Assistant s'ouvre avec la question préremplie et lit le journal par ses connecteurs. Un mot-clé reste une recherche ordinaire (`SearchQuestion`). | IA-6 (livré le 01/11) |
| **Le Chemin** | Composition et négociation d'un chemin (C4 et C6) | C4 |
| **Paramètres** | « As-tu accès à mes données ? » : réponse exacte depuis l'inventaire et les consentements | IA-5 |

### Confidentialité des récits (réserve de réception Codex, PR #273, corrigée le 01/11)

- **Politique observable** (`NarrationPolicy`) : récits permis si l'Assistant en ligne est activé ; pour la Santé, il faut en plus le consentement Santé en ligne **et** l'accès Santé de l'Assistant. Elle est recalculée à chaque changement de Paramètres.
- **Écrans** : un seul accès, `rememberNarration`. Une révocation retire le récit dans la même image. Une réponse partie avant la révocation ne peut pas le réafficher : le producteur est annulé, sa valeur remise à zéro, et l'accord relu au retour.
- **Narrateur** (`AppModel.narrate`) : accord vérifié avant l'envoi et au retour de la réponse. Une réponse arrivée après une révocation n'est ni gardée ni rendue.
- **Stockage** : récits en mémoire vive seulement (`NarrationMemory`, 40 au plus), jamais sur le disque. Les récits qui ne sont plus permis sont oubliés dès la révocation. Les textes écrits en clair par les versions précédentes (`k:*`, `order`) sont effacés au démarrage (`NarrationLegacy`). Seuls les compteurs quotidiens restent persistés, sans contenu.

### Plafonds des récits (`FactNarrator`)

| Écran | Appels par jour | Fournisseur |
| --- | --- | --- |
| Brief du matin | 4 | Mistral |
| Bilan | 6 | Mistral |
| Santé | 4 | Claude, avec le consentement Santé en ligne |
| Semaine | 3 | Claude |
| Fil | 8 | Mistral |
| Chapitres | 5 | Mistral |

- **Total :** 30 appels par jour au plus. Le plafond mensuel en euros de chaque fournisseur reste la dernière barrière.
- **Mémoire :** les 40 dernières phrases sont gardées, en mémoire vive seulement. Mêmes faits, pas de nouvel appel pendant la vie de l'application.

### Banc en direct de la boucle d'outils (01/11)

- **Résultat :** 6 échanges sur 6 réussis, avec Mistral Large 4 comme avec Claude Sonnet 5.5. Aucun format refusé.
- **Exactitude :** l'allure (10 km en 50 min, soit 5:00/km), l'objectif et son échéance, et la météo sont repris exactement.
- **Latence :** 2 à 7,5 s.
- **Corrigé :** Claude calculait une fois une allure de tête au lieu d'appeler le moteur. Une consigne « Outils » est ajoutée.
- **Fichier :** `tools/ai-bench/resultats/res-outils-live.json`.

## 10. Qui fait quoi, quand — et qui a le lead (D-29, 01/11)

**Règle d'or : chaque décision a un seul lead.** Les autres participants y contribuent, mais ne la reprennent jamais. Quand deux participants se touchent, le tableau ci-dessous dit qui tranche. Un cas absent du tableau se règle par les règles par défaut du bas de section. Il n'y a donc pas de « je pensais que c'était toi ».

### 10.1 Les participants

| Participant | Ce qu'il est | Ce qu'il n'est pas |
| --- | --- | --- |
| **Aiguillage** (`AssistantRouting`, code) | Décide **une fois**, au début du message, qui répond : en ligne, téléphone ou moteur seul. | Il ne comprend pas la phrase. |
| **Arbitre** (Mistral Small, sinon Claude Haiku) | Dit en 6 s au plus si la phrase demande une action, une question ou une conversation, et s'il faut le web. | Il ne répond pas et ne choisit pas le modèle. |
| **Mistral Large 4** | Répond à la conversation courante. | Ce n'est pas lui qui calcule les chiffres de la personne. |
| **Claude Sonnet 5.5, puis Haiku 5.5** | Répond aux tours exigeants : santé, plan, analyse, objectif, historique, reprise, information actuelle avec recherche web. | Ce n'est pas lui qui calcule les chiffres de la personne. |
| **Gemma 4 sur le téléphone** | Repli hors ligne, sans clé ou au plafond : conversation et explication. | Il n'a ni outils ni web. Il n'est pas chargé quand l'IA en ligne répond. |
| **Moteur et connecteurs** (code) | Seule source des chiffres : allure, séance, plan, journal, Santé, itinéraire, météo. Prépare les cartes à valider. | Il ne parle pas à la place de l'IA. |
| **Gardes** (`AmbitionGuard`, `AssistantReplyGuard`, `AssistantGateway`, protection COPILOT) | Ont le dernier mot sur la sécurité, la dépense, l'écriture et la navigation. | Ils ne réécrivent pas une réponse ; ils l'acceptent ou l'écartent. |
| **La personne** | Seule à valider une écriture, à consentir à la Santé en ligne et à fixer les plafonds. | — |

### 10.2 Le déroulé d'un message

1. **Aiguillage.** L'IA en ligne répond seulement si quatre conditions sont réunies :
   - l'interrupteur « Assistant en ligne » est actif ;
   - une clé est présente ;
   - le réseau est validé par Android ;
   - au moins un fournisseur a encore de la marge sur son plafond.

   Sinon, le téléphone répond tout de suite avec ses propres consignes, sans attendre un délai réseau. Sans modèle sur le téléphone, le moteur répond seul.
2. **Arbitre**, en ligne seulement. Son verdict peut seulement retirer une action que les mots-clés auraient inventée. Il n'en ajoute jamais. Si l'arbitre échoue, le moteur garde son aiguillage.
3. **Choix du fournisseur** (`CloudRouting`) :

   | Tour | Ordre des fournisseurs |
   | --- | --- |
   | Exigeant | Sonnet (Haiku au-delà de 80 % du plafond Claude), puis Large 4, puis Haiku |
   | Courant | Large 4, puis Haiku, puis le meilleur Claude disponible |

   Un fournisseur sans clé ou au plafond est sauté.
4. **Outils.** Le modèle en ligne appelle les connecteurs, au plus 4 tours d'outils. Les chiffres viennent des outils, et le modèle les cite.
5. **Contrôle.** La garde de réponse vérifie les chiffres personnels. Si la réponse est écartée, la réponse du moteur s'affiche.
6. **Échec en cours de route** (règle durcie à la réception par Codex, adoptée le 01/11) :
   - si la requête **n'a pas pu partir**, ou si la clé est refusée (401 ou 403), la réservation est rendue à coût nul. Le fournisseur suivant prend le tour, puis le téléphone, avec le message prévu pour lui : consigne locale, sans outils ni web ;
   - si la requête **a pu atteindre le fournisseur** (envoi commencé, réponse perdue, flux incomplet, erreur après un tour d'outils), la réservation est gardée, car un coût est possible. Le tour **n'est rejoué nulle part**, et la réponse du moteur s'affiche ;
   - si un fournisseur a **commencé à écrire**, personne n'écrit par-dessus ;
   - un flux interrompu n'est jamais pris pour une réponse complète ;
   - l'arrêt (« Arrêter », ou l'interrupteur d'un fournisseur) coupe aussi entre deux tours d'outils.

### 10.3 Les zones croisées : qui a le lead

| Zone | Lead | Contribuent | Ce qui tranche |
| --- | --- | --- | --- |
| Comprendre la phrase | Modèle en ligne (arbitre pour le type d'intention) | Mots-clés du moteur | En ligne, le modèle. Hors ligne, les mots-clés. |
| Chiffres personnels (allure, charge, séries, dates, records) | **Moteur** | Modèle (explique, cite) | Un chiffre absent des outils et du contexte est écarté par la garde. |
| Plan, séance, programme | **Moteur** | Modèle (comprend la demande, présente le résultat) | Le modèle n'écrit jamais un plan de tête ; il appelle `preparer_seance`, `preparer_semaine`… |
| Le Chemin (ambition) | **AmbitionGuard** pour la sécurité, moteur pour les ordres de grandeur | Modèle (comprend et reformule) | Un refus de la garde n'est jamais adouci par le modèle. |
| Santé | **Calcul local** | Claude (explique) | Sans consentement Santé en ligne, aucune donnée de Santé ne part, même si la question l'exige. Le refus est dit franchement. |
| Carte et itinéraire | **Le modèle propose, le planificateur trace** | Modèle : comprend la demande, choisit le départ (« ma position » ou un lieu), la durée ou la distance, et des étapes remarquables, par ses connaissances ou la recherche web. Planificateur IGN/OSM : trouve ces étapes près du départ et calcule le vrai chemin. Explorer : affiche. | Le modèle ne dessine jamais un tracé et ne donne jamais une distance de tête. Une étape introuvable est dite telle quelle. La position du téléphone n'est jamais envoyée au fournisseur. |
| Météo | **Open-Meteo** (outil) ; recherche web de Claude en secours | Modèle | La prévision de l'outil prime sur la recherche web. |
| Information actuelle (actualité, horaires) | **Recherche web de Claude** | Arbitre (`web=true`) | Sans Claude disponible, le modèle dit qu'il ne peut pas vérifier. Il n'invente pas. |
| Écrire (objectif, pause, report, annulation) | **La personne** | Moteur (prépare la carte), modèle (propose) | L'IA ne fait que proposer. Rien n'est écrit sans validation. |
| Ouvrir un écran | **Protection COPILOT** | Modèle | Seulement si la personne a demandé l'ouverture. |
| Dépense | **CloudBudgetLedger** | Aiguillage | Réservation avant l'envoi, règlement après. Au plafond, rien ne part. |
| Mémoire et batterie du téléphone | **Aiguillage** | Gemma | Pas de préchauffage du modèle local quand l'IA en ligne répondra. |
| Arrêter | **La personne** | — | Bouton « Arrêter » dans la conversation : il coupe l'IA qui écrit, quelle qu'elle soit. Dans Paramètres → Assistant, un interrupteur par fournisseur (« Mistral répond » / « Claude répond ») met l'un ou l'autre à l'arrêt sans retirer sa clé ; l'autre puis le téléphone prennent le relais. |
| Longueur de la réponse | Consigne du tour (en ligne : jusqu'à 250 mots ; téléphone : brève) | Modèle | La personne qui demande le détail obtient le profil long. |

### 10.4 Règles par défaut (cas absents du tableau)

1. Un **chiffre** : le moteur, sinon rien.
2. Un **sens** (que veut la personne ?) : le modèle en ligne, sinon les mots-clés.
3. Une **sécurité, une dépense, une écriture** : la garde concernée, puis la personne.
4. Un **doute entre deux fournisseurs** : l'ordre de `CloudRouting`. On n'interroge jamais deux modèles pour le même message.

### 10.5 Qui porte quel code (agents)

| Domaine | Lead | Exemples |
| --- | --- | --- |
| Toute l'IA (choix des modèles, aiguillage, arbitre, prompts, outils, gardes de réponse, bancs) | **Claude** (D-24) | `AssistantRouting`, `CloudRouting`, `AssistantToolbox`, `CloudAssistant.kt` |
| Android, build, dépendances, LiteRT-LM, verrou et vérification, appareil, banc D-20 | **Codex** | Passage à LiteRT 0.19, campagne S25+ |
| Moteur sportif (contenu des séances, durées, calibration) | **MiniMax**, via Work | Séance de prise de repères trop courte pour 90 min demandées |
| Écrans hors Assistant où l'IA s'affiche (Jour, Bilan, Fil) | **Claude** pour ce que dit l'IA ; propriétaire de l'écran (via Work) pour la mise en place | IA-5 et IA-6 |

Une zone de code qui touche deux leads se traite ainsi : le lead du contenu décide **ce que** fait le code ; le lead du terrain décide **comment** il s'intègre. Exemple : Claude écrit le brief du matin, et le porteur de l'écran Jour le place. La demande passe par le registre des relais ([CLAUDE-WORK-RELAYS](contracts/CLAUDE-WORK-RELAYS.md)), jamais par une modification silencieuse du code de l'autre.

**Tests de cette section :**
- `AssistantRoutingTest` : la matrice « qui répond » ;
- `CloudAssistantTest` : repli avec ses propres consignes, pas de seconde réponse par-dessus une réponse commencée, ordre Mistral → Claude → téléphone.

## 11. D-30 — Hors ligne : le moteur, les fiches terrain, puis Gemini Nano (01/11)

| Situation | Qui répond |
| --- | --- |
| En ligne | Mistral, puis Claude (§10) |
| Sans réseau, par défaut | Le moteur de l'application, sans modèle, et les **Fiches terrain** (`FieldGuides`) : 10 fiches sourcées, recherche sans modèle, favoris |
| Sans réseau, modèle disponible | Gemini Nano (AICore), visé : intégré au S25+, aucun téléchargement. À défaut, Gemma 4 E4B en « pack voyage » facultatif |

En ligne, l'outil `lire_fiche_terrain` donne la fiche à l'Assistant, qui s'appuie dessus pour les sujets de sécurité au lieu de sa mémoire.

