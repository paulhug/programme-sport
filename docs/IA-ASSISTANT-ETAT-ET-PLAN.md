# L'Assistant IA — état réel et plan (31/10/2026)

Auteur et porteur : Claude (D-24). Réponse au retour consolidé des bêtas transmis par le propriétaire le 31/10. Décision **D-25**.

## 1. Le diagnostic de fond

Le retour du propriétaire le dit, et le code le confirme : **le problème n'a jamais été seulement le modèle**. Pendant deux mois, chaque couche a été corrigée séparément : moteur d'inférence, processus isolé, garde-fous, aiguillage des intentions, interface. L'ensemble n'a jamais donné une conversation naturelle sur le téléphone.

Deux causes structurelles demeurent dans le code actuel.

1. **Un modèle trop petit pour être le cerveau.** Un modèle de 2 à 4 milliards de paramètres sur le processeur d'un téléphone est lent, chauffe et se trompe sur des choses simples. Le banc du 31/10 le mesure : Gemma 4 E2B explique la VMA de travers et transforme « 1 h 52 » en « environ une heure et demie ». D'où R1, R2 et R5.
2. **Un aiguillage par mots-clés devant le modèle.** `AssistantTurnPlanner` et `AssistantSignals` (plus de 1 300 lignes d'expressions régulières) décident de l'intention **avant** que le modèle ne lise la phrase. C'est lui qui transformait « comment améliorer ma foulée » ou « un programme de 90 min » en plan de l'objectif 10 km. D'où R3 et R4. Chaque correction ajoute une règle, et chaque règle crée un nouveau cas faux.

## 2. D-25 — La nouvelle architecture

**Un modèle haut de gamme dans le cloud devient le cerveau de l'Assistant**, avec la clé personnelle du propriétaire. Le modèle local devient le **repli hors ligne**. Le modèle ne devine plus à travers des mots-clés : il **comprend la phrase et appelle les outils de l'application**.

| Couche | Rôle | Source de vérité |
| --- | --- | --- |
| **Modèle cloud haut de gamme** | Comprend la phrase entière, le contexte et les références ; décide quoi faire ; converse ; explique. | Sa compréhension, jamais ses chiffres de plan. |
| **Outils de l'application** (appels de fonctions) | Lire le journal, les mesures, les objectifs ; calculer une allure ou une séance ; construire un plan ; ouvrir un écran ; **proposer** une écriture (confirmée par la personne) ; météo ; recherche web. | Le moteur déterministe et les données canoniques. |
| **Garde du Chemin et porte de sécurité** (`AmbitionGuard`, `AssistantGateway`) | Refus des pratiques dangereuses, écritures et dépenses autorisées. | Code de l'application, jamais le modèle. |
| **Modèle local** (Gemma) | Hors ligne ou plafond de dépense atteint : conversation et explication. | Les mêmes outils, en mode réduit. |

**Ce que cela règle :**
- **R1 et R2** : le chemin principal n'exécute plus de modèle sur le téléphone. Plus de chauffe, plus de processus tué, réponse en quelques secondes.
- **R3** : un modèle haut de gamme ne ramène pas « la capitale de l'Irlande » au sport.
- **R4** : le modèle reçoit le fil et un contexte daté, puis lit lui-même ce dont il a besoin par les outils, au lieu d'un profil injecté à chaque tour.
- **R5** : les chiffres personnels viennent des outils du moteur, et le modèle les cite. La garde de réponse reste en place pour les vérifier.

**Ce qui reste local et sacré** : le journal, les écritures (toujours confirmées par la personne), les calculs du moteur, la garde de sécurité.

## 3. Le cloud : choix et sécurité

**Conditions du propriétaire** : 5 à 10 € par mois, sécurité élevée, gain net sur le local, modèle non chinois sauf s'il est premier partout.

**Candidat principal : Mistral Large 4** (Mistral, France), sorti en octobre 2026.
- **Prix** : 1,36 $ en lecture et 4,18 $ en écriture par million de jetons, 0,14 $ en lecture mise en cache. Certaines sources donnent un prix plus bas ; à confirmer à la création de la clé.
- **Fenêtre de contexte** : 1 million de jetons.
- **Coût estimé** pour 30 échanges par jour avec contexte : **2 à 5 € par mois** grâce au cache.
- **Offre nouvelle** : l'abonnement **Pro (14,99 $/mois) inclut 15 $ de crédits d'API par mois**. Si le propriétaire prend Mistral Pro au lieu d'un autre abonnement, l'Assistant de l'application devient de fait gratuit.

**Témoin de qualité : Claude Sonnet** (Anthropic). Environ 7 à 14 € par mois, ramené dans le budget par le cache. Il est mesuré pour vérifier que Mistral ne laisse pas de qualité sur la table.

**Sécurité (non négociable) :**
- clé personnelle dans l'Android Keystore, jamais dans l'APK ni dans le dépôt ;
- appel direct au fournisseur en HTTPS, sans serveur intermédiaire ;
- données minimales : le fil et ce que les outils lisent pour la question. La Santé seulement si l'accès Santé de l'Assistant est activé ;
- option de non-utilisation pour l'entraînement activée, et rétention la plus courte proposée ;
- plafond mensuel dans `CloudBudgetLedger` (déjà écrit) : au-delà, repli local automatique jusqu'au mois suivant ;
- interrupteur unique « Assistant en ligne », réversible à tout moment.

**Décision finale par mesure** : même banc pour Mistral Large 4, Claude Sonnet et le meilleur modèle local (§6). On retient le modèle qui sert le mieux l'application, pas le meilleur sur le papier.

## 4. État réel (honnête)

Échelle de preuve : **branché** (code relié à l'écran) · **testé (simulé)** (tests JVM ou Robolectric avec un faux modèle) · **testé (serveur)** (vrai modèle sur serveur) · **testé (Android)** · **constaté sur téléphone**.

| Sujet | État |
| --- | --- |
| Fil persistant, renommer, archiver, reprise de lecture (P46-04) | Branché, testé (simulé). Absence réelle de plusieurs jours : non démontrée. |
| Distinction « fichier installé » et « génère vraiment » (G46-AI-01) | `ReadinessPhase.READY_UNPROVEN` et `OPERATIONAL` existent. Génération réelle sur le S25+ : **non démontrée depuis la 0.46**. |
| Processus d'inférence isolé, délais bornés | Branché, testé (simulé). Chauffe et stabilité réelles : non mesurées. |
| Questions hors sport sans modèle | Corrigé le 31/10 (plus de renvoi à l'entraînement). Testé (simulé). |
| « Un programme de 90 min », « 1h30 », « une heure et demie » | Corrigé le 31/10 : durée lue, séance demandée. Testé (simulé). |
| Séance de renforcement de 10 min pour 90 demandées | **Ouvert** : la prise de repères est courte par conception. À confier au porteur du moteur sportif. |
| Garde-fous trop stricts (longueur, domaine, hypothèses santé) | Allégés le 31/10 (D-24). Testé (simulé). |
| Aiguillage par mots-clés (« foulée » devient un plan) | **Ouvert, cause structurelle** ; remplacé par D-25. |
| « As-tu accès à mes données ? » | Inventaire présent (`AssistantAppInventory`). Réponse réelle du modèle : non vérifiée. |
| Captures d'écran (FLAG_SECURE) | Appliqué seulement quand le verrouillage de l'application est actif. Conforme à la demande Run51 ; non reconfirmé sur téléphone. |
| Panneau « Relais Cloud IA » | Honnête : il dit qu'aucun fournisseur n'est configuré. La porte et le compteur de dépenses sont prêts, le transport n'existe pas. |
| Qualité des modèles locaux | Testé (serveur), banc du 31/10, voir §7. Gemma 4 E4B est nettement plus juste que E2B. |
| Moteur LiteRT-LM | 0.16.0 dans l'application, 0.19.0 publié (décodage contraint, modèles récents). |

## 5. Plan (porteur : Claude ; Codex pour Android et le banc D-20)

1. **Lot IA-1 — Transport cloud et clé** : client Mistral (et Anthropic pour la mesure), Keystore, branchement à `AssistantGateway` et `CloudBudgetLedger`, interrupteur « Assistant en ligne ».
2. **Lot IA-2 — Outils du modèle** : lecture du journal, des mesures et des objectifs ; calcul d'allure ; séance à la demande ; plan d'objectif ; navigation ; proposition d'écriture ; météo (Open-Meteo) ; recherche web (outil du fournisseur). Les capacités existantes (`CapabilityCatalog`) en sont la base.
3. **Lot IA-3 — Orchestration** : en ligne, le modèle reçoit la phrase **avant** tout aiguillage par mots-clés. L'aiguillage déterministe ne sert plus qu'au repli hors ligne.
4. **Lot IA-4 — Local** : Gemma 4 E4B par défaut à la place de E2B ; Gemma 12B sur le S25+ si le banc le confirme ; LiteRT-LM 0.19.
5. **Mesure** : banc identique sur les modèles cloud et locaux, puis choix (D-26).
6. **Campagne physique courte** (§6), sur une candidate consolidée.

## 6. Campagne de validation physique (une seule, discriminante)

Appareil nommé à chaque ligne (S25+ ou S21+), jamais transposé de l'un à l'autre.

| N° | Ce qu'on vérifie | Réussite |
| --- | --- | --- |
| 1 | Génération brute du modèle local sur l'appareil | Une réponse, avec le temps du premier mot |
| 2 | Dix questions à la suite dans l'Assistant complet, en ligne | Aucune erreur ; premier mot en moins de 3 s |
| 3 | Conversation libre hors sport (capitale, bivouac, météo de demain) | Réponses justes, aucun renvoi à un programme |
| 4 | Information connue utilisée à bon escient (« et pour mon objectif ? ») sans être ramenée hors sujet | Juste et pertinente |
| 5 | Expliquer une donnée du journal (séance, cumul, moyenne, record) | Bonne nature de la donnée, source dite |
| 6 | Reprise après fermeture, redémarrage, puis le lendemain | Fil intact, faits datés |
| 7 | Mode avion | Repli local qui répond ; aucune fausse promesse |
| 8 | Clavier, long message, lecture de l'historique, retour à la lecture | Utilisable |

## 7. Résultats du banc local

Voir [DIRECTION-IA](DIRECTION-IA.md) §7.

## 8. Demandes à Codex (Android, build, banc) — 01/11

1. **Réception du lot IA** (branche `ccr-2063f853-zxv9rl`) : IA-1 à IA-5. Concrètement :
   - clients Mistral et Claude, aiguillage, plafonds ;
   - arbitre ;
   - outils et connecteurs : objectifs, journal, moteur, Santé, météo, carte, web, Chemin ;
   - longueur adaptée en ligne ;
   - « As-tu accès à mes données ? » exact.

   Tests JVM et Robolectric verts ; bancs en direct verts (arbitre 15/15, outils 6/6, recherche web).
2. **LiteRT-LM 0.16.0 → 0.19.0** (`app-ui/build.gradle.kts`). C'est nécessaire pour les conversions récentes et le décodage contraint. Le passage demande la mise à jour du verrou de dépendances et des métadonnées de vérification : à faire selon tes règles de chaîne d'approvisionnement. Il faut ensuite vérifier une vraie génération de Gemma 4 E4B sur l'émulateur.
3. **Banc D-20, campagne IA sur le S25+** (§6) avec les clés Mistral et Claude saisies dans Paramètres → Assistant. Mesures à ajouter :
   - le temps du premier mot en ligne ;
   - un itinéraire demandé en langage naturel (« boucle de 10 km depuis Annecy ») qui apparaît dans Explorer ;
   - une question météo ;
   - une question de données (« mes séances de la semaine »).

## 9. Campagne physique — remplace §6 et §8.3 (01/11)

La campagne complète est dans [CAMPAGNE-IA-S25](CAMPAGNE-IA-S25.md), relais CW-UX27-025. Elle compte 18 lignes et couvre tous les lots IA-1 à IA-6.
