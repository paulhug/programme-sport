# Direction de Claude — la bible à suivre en mon absence

Ce document permet au projet d'avancer quand Claude n'est pas disponible, par exemple quand son quota est atteint. Il prime sur toute directive d'écran antérieure.

| Rôle | Qui |
| --- | --- |
| Vision, direction artistique, conception des interactions | **Claude**, mandat du propriétaire du 26/10/2026 |
| Répartition, attribution des tâches, contrôle selon ce document | **Work** (ChatGPT) |
| Exécution | **Codex, Grok, GrokBot** |

**En mon absence**, Work fait réceptionner chaque lot selon la grille du §5. À mon retour, je relis ce qui a été reçu ; je consigne mes remarques sur GitHub et Work les fait corriger.

**Documents liés :**
- [PLANS-INSTRUMENT-VIVANT](PLANS-INSTRUMENT-VIVANT.md) : la vision et les lots P0 à P10 ;
- [EXPERIENCE-FUTUR-2026](EXPERIENCE-FUTUR-2026.md) : ce qui est déjà construit ;
- [LE-CHEMIN-PLAN-DIRECTEUR](LE-CHEMIN-PLAN-DIRECTEUR.md) et [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md) : les ambitions libres (28/10), lots C0 à C7, relais CW-UX27-011 ;
- [DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) : reprise du 30/10, organisation, priorités vers la bêta, décisions D-08 à D-13 ;
- issue paulhug/programme-sport#166 : la répartition des lots ;
- PR brouillon paulhug/programme-sport#165 : la refonte en cours.

---

## 0. Autorité et registre des décisions

**Mes décisions priment sur toute loi, règle, directive ou document antérieur, y compris sur mes propres règles.** Quand j'en change une, je la consigne ici : ce qu'elle remplace, pourquoi, et où l'ancienne règle est marquée **SUPERSEDED**. En cas de contradiction entre deux documents, **ce registre fait foi**. Une règle remplacée ne s'applique plus, même si un ancien document la répète encore.

| N° | Date | Décision | Remplace | Pourquoi |
| --- | --- | --- | --- | --- |
| D-01 | 28/10/2026 | **Le Chemin** : les objectifs ne sont plus aiguillés vers des programmes ; les ambitions sont décomposées en capacités et un chemin est composé à partir de méthodes ([LE-CHEMIN-PLAN-DIRECTEUR](LE-CHEMIN-PLAN-DIRECTEUR.md), [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md)). Le sous-onglet « Programmes » de l'espace Entraîner devient « Ambitions ». | §4.1 « Programmes (objectifs en trajectoire) à repenser » | Une ambition libre ne doit pas dépendre d'un programme prévu par les développeurs |
| D-02 | 28/10/2026 | **Quatre teintes d'ambition** ajoutées aux valeurs exactes (§2.2). Ce sont les seules couleurs nouvelles autorisées ; la règle « aucune nouvelle couleur » (§4.2, point 2) reste valable pour tout le reste. | §4.2 point 2, pour ces quatre teintes seulement ; la version de LE-CHEMIN-EXPERIENCE qui imposait des bandes neutres | Avec plusieurs ambitions, une couleur stable relie le Cap, le Fil et le Corps ; un nom seul ne tient pas dans une bande fine à 360 dp |
| D-03 | 28/10/2026 | **Un commit de Claude qui ne contient que de la documentation se fusionne tel quel**, sans intégration sélective. La fusion du code reste sélective. | « Lecture sélective, aucune fusion automatique » de CLAUDE.md, AGENTS.md et GEMINI.md, pour la documentation seulement | Une intégration sélective de texte n'apporte aucune sécurité et risque de perdre une partie de la direction |
| D-04 | 28/10/2026 | **C0 approuvé avec six modifications** (M1 définitions des puissances, M2 habiletés ouvertes `skill.<sport_id>`, M3 facette `modality` des capacités énergétiques, M4 registre des périmètres, M5 `counts_as_method` dérivé du rôle, M6 test nommé par périmètre qualifié) : [DECISION-CLAUDE-C0-C1](le-chemin/DECISION-CLAUDE-C0-C1.md) §1. Intégration documentaire autorisée, aucune activation. | Statut `AWAITING_CLAUDE` de la PR #226 | La forme est juste ; les périmètres en chaînes libres et le booléen libre rendaient la couverture fragile |
| D-05 | 28/10/2026 | **L'ontologie est ouverte** : identifiants stables à vie (dépréciation, jamais suppression), ajout de capacité, facette, valeur de facette ou périmètre = ajout de données versionné ; règle de création et règle de facette : DECISION-CLAUDE-C0-C1 §1.1–1.2. | Toute lecture des 42 capacités comme liste close | Le Chemin doit accueillir des ambitions que personne n'a prévues |
| D-06 | 28/10/2026 | **Le sceau est calculé, jamais déclaré** : règle par exigence et par ambition, plafond de sécurité, invariant « aucun sceau affiché au-dessus du sceau calculé » : DECISION-CLAUDE-C0-C1 §3. Le corpus C1 remplace `expectedSeal` par `sealCeiling` + `requiredScopes`. | `expectedSeal` écrit à la main dans C1 ; toute attribution de sceau par un modèle ou un document | Éviter qu'une préparation soit promise avant d'exister ; faire monter les sceaux à mesure que C5 apporte des méthodes |
| D-07 | 28/10/2026 | **Alignement C1 → C0** : l'ontologie décide de la forme, le corpus du besoin ; aucune distinction perdue (capacité, facette ou périmètre, sinon ajout à l'ontologie) ; réannotation cas par cas des identifiants ambigus ; archétypes hors ontologie : DECISION-CLAUDE-C0-C1 §2. C2 reste fermé jusqu'à C0 intégré, C1 réaligné et accord consigné. | Table `ontology-alignment.md` en attente | Ne pas perdre de sens en fusionnant 39 identifiants dans 42 |
| D-08 | 30/10/2026 | **Organisation** : MiniMax possède la boucle sportive, GLM la Santé, le Fil, l'Assistant et la robustesse, Codex intègre par lots sur SHA stabilisé. Visa de Claude limité à six cas, **asynchrone et non bloquant** ; règle de tests proportionnée : [DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) §3. | Toute réception systématique par Codex ou par Claude après chaque correction | La coordination coûtait plus que le code |
| D-09 | 30/10/2026 | **Priorités vers la bêta** : 1 boucle sportive complète (parcours de référence §5), 2 confiance dans les données, 3 Fil et historiques, 4 Corps et Coach (finition), 5 Outdoor (qualification physique), 6 Assistant (stabilité), 7 Le Chemin (documentaire, **hors chemin critique de la bêta**) : [DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) §4–§5, §8. | Tout ordre de priorité antérieur | Une ambition libre posée sur une boucle non fluide serait une promesse vide |
| D-10 | 30/10/2026 | **Fil × Santé** : avec consentement, l'archive Santé seule étend la navigation ; rivière vide et calme avant le premier fait sportif, bande Santé dessous, héros à deux origines, aucune activité déduite d'une mesure : [DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) §6. | Étendue du Fil limitée aux faits sportifs (P5) | Toute la vie de la personne doit être lisible, sans inventer de sport |
| D-11 | 30/10/2026 | **Retour vers l'objet questionné toujours accessible** : correction MiniMax #242 acceptée avec la réserve R-01 (puce de retour épinglée hors liste en navigation défilante) : [DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) §6. | — | Le retour est de la navigation, il ne doit jamais défiler hors de vue |
| D-12 | 30/10/2026 | **Périmètres M4** : trois natures (`MEASURE`, `SUPERVISED`, `SUPPLY_CONTEXT`) ; 10 approuvés dont un subdivisé en trois, 6 rejetés, 27 reclassés contexte de solveur, 4 à subdiviser ; relation `adapts_to` course plate → test de terrain **refusée** : [DECISION-CLAUDE-M4-C1](le-chemin/DECISION-CLAUDE-M4-C1.md) §1–§2. | Registre M4 entièrement `PROPOSED` ; tout usage d'un contexte de solveur comme demande | Un périmètre doit servir l'offre et la demande, sinon le sceau calculé n'a pas de sens |
| D-13 | 30/10/2026 | **C1** : CL-01 à CL-12 tranchés, P-01 à P-20 tranchés, ordre C0 → C1 → C3 dormant → C5 ; **C2 reste fermé** : [DECISION-CLAUDE-M4-C1](le-chemin/DECISION-CLAUDE-M4-C1.md) §3–§5. | Arbitrages en attente de #235 | Décider sur les cas documentés plutôt que relancer une étude |
| D-14 | 30/10/2026 | **La fin de la boucle** : le bilan se termine par « Et maintenant » (prochaine séance, ce qui change en une phrase, au plus deux constats du débrief P8), détail par bloc replié par défaut, « Retour à Jour » à la place de « Fermer », même phrase sur la carte « Faite » de Jour. Aucun moteur ni écran nouveau : [BOUCLE-BILAN-ET-SUITE](BOUCLE-BILAN-ET-SUITE.md) ; **implémenté par Claude le 30/10** (§6 : détail non plié, bouton « Fermer » conservé). | Bilan terminé par « Fermer » sans suite | Sans la suite, l'application reste un carnet ; avec elle, elle devient un instrument qui comprend |
| D-15 | 30/10/2026 | **Un seul écran « Paramètres »** réunit les anciens « Paramètres » et « Votre profil » : entraînement, corps (carte, mesures, douleurs), Assistant, confidentialité (verrouillage), données et connexions, affichage, connaissances, puis diagnostics bêta en bas. Tutoiement, héros `HeroBackground` de Jour. La destination « profile » et l'ancien onglet 4 ouvrent cet écran ; aucune capacité retirée. Titre « Paramètres » conservé (vocabulaire de l'Assistant). | Deux écrans qui se recouvraient ; le verrouillage atteignable seulement par la recherche ; `SignatureSurface` et vouvoiement | Une bêta ne doit pas cacher un réglage de confidentialité ni dire deux fois la même chose |
| D-16 | 30/10/2026 | **Revue des états vides et registre** : l'application tutoie partout (tout texte nouveau ou modifié ; conversion écran par écran par son porteur, sans lot massif ; citations et textes système exceptés) ; Santé ne montre que des mesures de santé ; une absence de données n'est jamais dite « indisponible » : [REVUE-ETATS-VIDES-20261030](REVUE-ETATS-VIDES-20261030.md). | Mélange tu/vous (≈700 textes au vouvoiement) ; carte de charge sportive dans Santé | Une bêta se découvre par ses états vides : ils doivent parler d'une seule voix et proposer un geste réel |
| D-17 | 31/10/2026 | **Directive à Work** : une seule candidate bêta 1 construite par Codex depuis `codex/experience-convergence-batch-20261031` (commits à prendre et à écarter listés), seule base pour tous ensuite ; prompts à six rubriques obligatoires (base, à prendre/écarter, livrable, fichiers, preuve, interdits) ; un seul porteur par chantier ; pas de reçu sans code ; pas de CI déclenchée par un agent sans banc : [DIRECTIVE-WORK-20261031](DIRECTIVE-WORK-20261031.md). | Toute répartition antérieure contraire ; le tutoiement du moteur par MiniMax (CW-UX27-019), écarté au profit de `742cd356` | Le même travail était fait deux fois et les agents documentaient au lieu d'avancer |
| D-18 | 31/10/2026 | **Budget de preuve chiffré** : correction = test du défaut + classe touchée ; fonctionnalité = un test de parcours + classes modifiées ; réception = classes modifiées ; candidate = une suite complète et une campagne native, une fois. Interdits : requalifier un SHA déjà qualifié, relancer sans hypothèse, reçus de plus de 30 lignes, tests de l'outillage de preuve sans défaut réel : [DIRECTIVE-WORK-20261031](DIRECTIVE-WORK-20261031.md) §6. | Toute pratique de requalification systématique | Les tests absorbaient le temps des fonctionnalités |
| D-19 | 31/10/2026 | **Work (ou Mistral) est le chef de chantier, Claude l'architecte** : Work comprend et retranscrit la vision, compose ses propres prompts à partir de l'état réel, dimensionne selon l'outil (gros chantiers à MiniMax/GLM, intégration à Codex, finitions à Mistral Code, Grok, Grokbot, Copilot), n'utilise un outil que s'il apporte quelque chose, et ne « vide pas le pot » (budget = plafond, pas objectif). Claude passe de temps en temps et corrige le cap : [DIRECTIVE-WORK-20261031](DIRECTIVE-WORK-20261031.md) §7. | La lecture « transmettre les prompts de Claude tels quels » ; le §5 comme texte à recopier | Le chantier doit avancer quand Claude est absent (quota), sans micro-lots ni excès de zèle |
| D-20 | 31/10/2026 | **Banc d'essai Android** : Codex (session locale sur le PC) porte le banc en plus de l'intégration ; émulateur pour les parcours Android touchés par une réception et pour les candidates ; S21+ pour Santé réelle, GPS, arrière-plan, performances ; recette du propriétaire de 20–30 min par semaine utile ou par candidate, sujets en rotation ; rapport ≤ 10 lignes (exécuté, appareil+SHA, défauts) ; premier jalon : `main` actuel sur l'émulateur puis le S21+ : [BANC-ANDROID-D20](BANC-ANDROID-D20.md). Amendements de Work intégrés. | La campagne native GitHub comme seul banc | Un émulateur et un téléphone installés depuis une semaine sans servir ; aucune confrontation au vrai matériel |
| D-21 | 31/10/2026 | **Le cadre s'adapte à l'ouvrier** : cadre autonome pour les agents qui ont prouvé des lots complets (GLM, Codex), jamais laissés au repos s'il y a un chantier utile ; cadre strict pour MiniMax (base vérifiée au premier message, livrables numérotés et comptés un par un, test relancé après chaque correction, 30 min de blocage puis on passe, rien hors liste). Passage au cadre autonome après deux lots complets consécutifs, retour au cadre strict après un lot à moitié : [DIRECTIVE-WORK-20261031](DIRECTIVE-WORK-20261031.md) §9. | Un cadre unique pour tous les agents | MiniMax livre à moitié malgré de longues sessions ; GLM, fiable, était mis au repos |
| D-22 | 31/10/2026 | **Gel des fonctionnalités de la version finale** : l'instrument vivant (Jour, Entraîner, Corps et Santé, Fil, Outdoor, Assistant, Paramètres, transversal) et Le Chemin C0–C7, jusqu'à la démonstration des cinq ambitions sur S21+. En V2 : Samsung Health direct, Strava, IA cloud, variantes du widget, mobilité mesurée, toute discipline ou univers non listé. Seul le propriétaire rouvre le gel : [DIRECTIVE-WORK-20261031](DIRECTIVE-WORK-20261031.md) §10. | Toute fonctionnalité nouvelle proposée après le 31/10 | Une dernière bêta n'existe que si la liste est fermée |
| D-23 | 31/10/2026 | **C2 ouvert, porté par Claude** : compréhension et garde déterministes dans `engine-core/.../chemin/` (`AmbitionSpec`, garde par principes, grandeurs sans chiffre inventé), mesurées honnêtement sur le corpus C1 ; un corpus aveugle écrit par un autre agent fera la vraie mesure : [C2-COMPRENDRE](le-chemin/C2-COMPRENDRE.md). | « C2 reste fermé » (D-13) | Le Chemin est dans la version finale (D-22) ; sa première brique ne touche aucun écran et peut avancer en parallèle de la bêta |
| D-24 | 31/10/2026 | **Claude porte toute l'IA ; garde-fous de l'Assistant allégés** : interlocuteur généraliste, réponses jusqu'à 250 mots, repères chiffrés généraux et médicaments courants permis hors des tours de plan ou de séance ; restent réservés au moteur les chiffres du plan et de la séance de la personne ; jamais de faux enregistrement, de diagnostic certain, de dose ni de minimisation ; la garde du Chemin ne s'allège pas : [DIRECTION-IA](DIRECTION-IA.md). | Les limites de domaine et de longueur antérieures de l'Assistant | Le propriétaire place l'IA au cœur de l'application |
| D-25 | 31/10/2026 | **Architecture de l'Assistant** : un modèle haut de gamme dans le cloud (clé personnelle, Keystore, plafond mensuel, candidat principal Mistral Large 4, témoin Claude Sonnet) devient le cerveau ; il comprend la phrase avant tout aiguillage par mots-clés et appelle les outils de l'application (journal, moteur, navigation, propositions d'écriture confirmées, météo, recherche web). Le modèle local (Gemma 4 E4B, 12B sur S25+) devient le repli hors ligne. Choix définitif du modèle par mesure : [IA-ASSISTANT-ETAT-ET-PLAN](IA-ASSISTANT-ETAT-ET-PLAN.md). | L'aiguillage déterministe comme porte d'entrée de toute conversation ; E2B par défaut ; « IA cloud en V2 » (D-22), levé par le propriétaire le 31/10 dans les limites de 5 à 10 € par mois | Deux mois de bêtas : R1 à R6 viennent de l'ensemble petit modèle local et aiguillage par mots-clés |
| D-26 | 01/11/2026 | **Modèles retenus sur mesure** : en ligne, Mistral Large 4 (meilleur du banc : exact, prudent, n'invente rien, 9/9 sur le Chemin, 1 à 5 € par mois) ; hors ligne, Gemma 4 E4B, et Gemma 4 12B sur S25+ si sa mesure sur le téléphone le permet ; Mistral Medium écarté parce qu'il hallucine : [DIRECTION-IA](DIRECTION-IA.md) §7–8. | Gemma 4 E2B par défaut | Banc des 31/10 et 01/11 sur les consignes réelles |
| D-27 | 01/11/2026 | **Cerveau en ligne : Claude Sonnet 5.5** (le plus juste du banc, 9/10 sur le Chemin, aucune dose ni chiffre personnel inventé, aucune présomption de genre), avec Claude Haiku 5.5 au-delà de 80 % du plafond mensuel, puis repli local ; Mistral Large 4 reste un fournisseur de rechange prêt. Réserve d'honnêteté : Claude est un modèle Anthropic ; les critères et les réponses brutes sont publics dans le dépôt : [DIRECTION-IA](DIRECTION-IA.md) §7–8. | Mistral Large 4 comme cerveau par défaut (D-26) | Banc Claude du 01/11 sur les mêmes prompts |
| D-28 | 01/11/2026 | **Deux fournisseurs en ligne, à la demande du propriétaire** : Mistral Large 4 répond à la conversation courante (crédits inclus dans l'abonnement Mistral du propriétaire, environ 25 € par mois, plafond par défaut 25 €) ; Claude Sonnet 5.5 répond aux tours exigeants (santé, plan, analyse, objectif, historique, reprise, information actuelle avec recherche web), puis Claude Haiku 5.5 au-delà de 80 % de son plafond (par défaut 10 €) ; au plafond ou sans réseau, l'autre fournisseur puis le modèle local. Un arbitre en ligne (Mistral Small, sinon Haiku) lit la phrase avant l'aiguillage par mots-clés. **Remplace la répartition de D-27.** Budget payant hors abonnement : 10 € par mois pour Claude. **Livraison non stabilisée tant que Claude ne l'annonce pas** : [DIRECTION-IA](DIRECTION-IA.md) §8. | D-27 (Sonnet par défaut, budget 5–10 € global) | Le propriétaire dispose de crédits Mistral inclus et veut les deux fournisseurs |
| D-29 | 01/11/2026 | **Un seul lead par décision dans l'IA** : l'aiguillage décide une fois par message qui répond (en ligne, téléphone ou moteur seul) ; le moteur seul fournit les chiffres ; les gardes ont le dernier mot sur la sécurité, la dépense, l'écriture et la navigation ; la personne seule valide une écriture. Aucun préchauffage du modèle local quand l'IA en ligne répond ; aucun essai en ligne sans réseau validé ; aucune seconde réponse par-dessus une réponse commencée. Lead de code : Claude pour toute l'IA, Codex pour Android et LiteRT, MiniMax (via Work) pour le moteur sportif. [DIRECTION-IA](DIRECTION-IA.md) §10. | — (complète D-28) | Le propriétaire demande « qui fait quoi, quand, et qui a le lead », sans angle mort |
| D-30 | 01/11/2026 | **Hors ligne sans modèle par défaut** :
  - Gemma 4 E4B n'est plus recommandé. C'est un « pack voyage » facultatif, à télécharger en Wi-Fi avant un voyage sans réseau (3,6 Go).
  - Sans réseau, le moteur de l'application et les **Fiches terrain** répondent : eau, feu, orientation, orage, froid, chaleur, bivouac, tiques, ampoules, secours. Elles sont hors ligne, avec des favoris ; en ligne, l'Assistant les cite par `lire_fiche_terrain`.
  - Modèle hors ligne visé : **Gemini Nano (AICore)**, intégré au S25+, à brancher par Codex (dépendance ML Kit GenAI à vérifier selon ses règles). | D-26 (Gemma 4 E4B repli par défaut) | Le propriétaire juge Gemma peu efficace ; l'IA en ligne couvre presque tout ; Nano ne pèse rien |
| D-35 | 02/11/2026 | **C5 v1** ([DECISION-CLAUDE-C5-V1](le-chemin/DECISION-CLAUDE-C5-V1.md)) :
  - solveurs et tests nommés pour les huit familles de périmètres déjà approuvées en D-12, ce qui débloque le C4 de Codex sans nouveau visa ;
  - stations HYROX subdivisées (7 stations ; capacité anaérobie des stations supprimée) ;
  - six protocoles de mesure C5 à ajouter au pack ;
  - méthodes qualifiées : mobilité de hanche par axe (niveau B, doses bornées) et excentrique en descente (prudente) ;
  - dénivelé : mesure qualifiée, aucune dose ;
  - restent non qualifiés : ultra, récupération cardiaque, composition corporelle, nuit, descente technique et portage long. | D-12 §2.5 (stations en attente), §2.7 (solveurs non nommés) | Le C4 de Codex n'admet que des méthodes autorisées par Claude ; deux seulement l'étaient |
| D-36 | 02/11/2026 | **Assistant ↔ C4** ([IA-C4-ASSISTANT](le-chemin/IA-C4-ASSISTANT.md)) : un seul outil `composer_chemin` branché sur `CheminProjector` (Codex), sortie fermée sans date ni charge ni pourcentage, phrases cadre par sceau, aucune écriture. Complète D-24 et D-29. |
| D-37 | 02/11/2026 | **C5 v2, descente technique et nuit** ([DECISION-CLAUDE-C5-V2-DESCENTE-NUIT](le-chemin/DECISION-CLAUDE-C5-V2-DESCENTE-NUIT.md)) : deux pratiques déclarées qui transforment une sortie facile existante sans ajouter de volume (descente au plus 1 fois par 7 jours ; nuit au plus 1 fois par 14 jours, avec liste de sécurité obligatoire) ; repère de descente personnel comparable à lui-même seulement ; jamais de « niveau ». Complète D-35. |
| D-38 | 02/11/2026 | **C5 v3, portage chargé** ([DECISION-CLAUDE-C5-V3-PORTAGE](le-chemin/DECISION-CLAUDE-C5-V3-PORTAGE.md)) : marche chargée (départ ≤ 10 % du poids ou 5 kg, une variable à la fois, plafond 20 % ou 15 kg) et sac de course ≤ 3 kg sur une sortie facile existante ; solveur de marche à créer ; repère personnel seulement. |
| D-39 | 02/11/2026 | **C5 v4, récupération cardiaque et composition corporelle** ([DECISION-CLAUDE-C5-V4-COEUR-COMPOSITION](le-chemin/DECISION-CLAUDE-C5-V4-COEUR-COMPOSITION.md)) : indicateurs mesurés et comparés à eux-mêmes, servis indirectement (endurance, régularité, force) ; aucune séance « pour le cœur », aucun régime ; une cible de poids ou de masse grasse plafonne au sceau « Accompagné ». |
| D-40 | 02/11/2026 | **Cadence** ([DECISION-CLAUDE-D40-CADENCE](DECISION-CLAUDE-D40-CADENCE.md)), accord du propriétaire : preuve proportionnée au risque (qualification complète pour données, sécurité, Santé ; tests ciblés seulement pour textes et présentation), réception par lots, une seule convergence, APK de jalon construite après tests ciblés et fumée de 15 min avec suites complètes en parallèle (objectif < 2 h), téléphone d'essai branché si disponible. APK seulement aux jalons convenus (CW-UX27-031 inchangé). Elle remplace sur ces points les règles de qualification antérieures, garanties sacrées intactes. |
| D-41 | 02/11/2026 | **C5 v5, ultra-endurance** ([DECISION-CLAUDE-C5-V5-ULTRA](le-chemin/DECISION-CLAUDE-C5-V5-ULTRA.md)) : sortie longue prolongée de 15 min par semaine au plus, semaine allégée toutes les 3 à 4 semaines, plafond 4 h, sorties enchaînées après 3 h ; au-delà de 100 km ou 24 h, sceau « Accompagné ». Clôt la série C5. |
| D-42 | 02/11/2026 | **Verdict de la répétition 1 des cinq ambitions** ([VERDICT-REPETITION-1](evidence/demo-cinq-ambitions/VERDICT-REPETITION-1.md)) : un message de confirmation ne recouvre jamais une saisie ni un bouton ; distances de route officielles rattachées exactement à la course plate ; grand écart : seuls les axes de hanche sont déterminants ; apnée : la cible de durée est comprise et une garde « Accompagné » donne le sceau Accompagné ; kitesurf : endurance de préhension. |
| D-43 | 03/11/2026 | **Arbitrages de stabilisation** ([DECISION-CLAUDE-D43-ARBITRAGES](le-chemin/DECISION-CLAUDE-D43-ARBITRAGES.md)) : volume hebdomadaire au plus +10 % sur la meilleure des 3 semaines et sortie longue au plus 40 % (D-41) ; marathon et routes officielles : seule la base aérobie est déterminante, donc Construit avec `RUN_SCOPE` ; garde Accompagné de l'ambition entière → Accompagné, composante accompagnée → Adapté au plus ; semi 21 097,5 m ; CW044 : Santé filtrée ou refus, repli différé visé, aucune prose C7 libre, mesure typée seulement, nouvelle phrase ACCOMPAGNÉ ; visa C6/D35 « prérequis ≠ mesure ». Corrige D-41, D-42 et D-36 sur ces points. |
| D-44 | 03/11/2026 | **Arbitrages de la répétition 2** ([DECISION-CLAUDE-D44-ARBITRAGES](le-chemin/DECISION-CLAUDE-D44-ARBITRAGES.md)) : aérobie générique utile, non déterminante, pour un sport inconnu (kitesurf Adapté) ; ultra-trail identifié → qualification Accompagné indépendante de la méthode D-41 ; Cooper → VMA = distance ÷ 200 et zones en % de VMA, avec gardes, présentées comme une approximation. |
| D-45 | 03/11/2026 | **Borne de dépense avant envoi** ([DECISION-CLAUDE-D45-BORNE-DEPENSE](ia/DECISION-CLAUDE-D45-BORNE-DEPENSE.md)) : dialogue bornable (`max_tokens` du fournisseur, entrée caractères ÷ 3 × 1,25, cache au tarif d'écriture) ; recherche web : `max_uses = 2`, réserve forfaitaire de 40 000 jetons par recherche, refus préalable et dit si elle ne tient pas, dépassement résiduel soumis au propriétaire ; arbitre : entrée tronquée à 2 000 caractères et `max_tokens = 50`. |
| D-46 | 03/11/2026 | **Fond de carte en ligne activé en permanence** (demande du propriétaire, [DECISION-CLAUDE-D46-FOND-PERMANENT](carte/DECISION-CLAUDE-D46-FOND-PERMANENT.md)) : activé par défaut, l'absence de réglage vaut activé (résiste à `pm clear` et à la restauration) ; interrupteur volontaire dans les réglages avec message clair ; gardes d'hôtes et politique OSM inchangées. |
| D-47 | 03/11/2026 | **Carte d'un seul tenant, fluide** (vision du propriétaire, [DECISION-CLAUDE-D47-CARTE-FLUIDE](carte/DECISION-CLAUDE-D47-CARTE-FLUIDE.md)) : fond vectoriel par défaut (MapLibre, source choisie par Work), raster IGN en couche optionnelle ; jamais de trou (niveau parent affiché), fondu, cache disque persistant d'au moins 500 Mo, préchargement position et parcours, transport rendu à MapLibre, suivi caméra en douceur ; seuils : moins de 1 s, moins de 300 ms, 60 images par seconde, aucun trou. |
| D-48 | 04/11/2026 | **Contraste, police, plafond** ([DECISION-CLAUDE-D48](carte/DECISION-CLAUDE-D48-CONTRASTE-POLICE-PLAFOND.md)) : tracés à teinte fixe et clarté adaptée au mode, au moins 3:1 sur les quatre fonds, contour de 1,5 px ; carte en Noto Sans (Bold, Italic) avec glyphes embarqués pour le hors ligne ; le plafond de l'application est la garantie, et la limite côté fournisseur est posée par le propriétaire dans ses consoles. |
| D-49 | 04/11/2026 | **Marathon sans résultat marathon** ([DECISION-CLAUDE-D49](le-chemin/DECISION-CLAUDE-D49-MARATHON-SANS-RESULTAT.md)) : C4 admet les offres d'endurance et de soutien existantes de `RunningPrograms` quand la référence marathon est inconnue ; la mesure reste UNKNOWN, aucune conversion du 10 km, aucun spécifique à allure marathon ; provenance des réalisés et prérequis nommé ; le verrou D-42 ne porte plus que sur le spécifique. Corrige D-42 sur ce point. |
| D-50 | 04/11/2026 | **Réouverture de la carte** ([DECISION-CLAUDE-D50](carte/DECISION-CLAUDE-D50-REOUVERTURE-CONFIDENTIALITE.md)) : lieu privé, on attend la caméra authentifiée sans repli ni réseau (option A) ; une réouverture après la mort du processus est une ouverture à froid (< 1 s) ; 300 ms pour un retour à chaud sur une zone vue ; une zone déjà vue se rouvre sans réseau, depuis le cache disque. Précise D-47 et CW-UX27-082. |
| D-51 | 04/11/2026 | **Tests guidés et mesures de la montre, minimum V1** ([DECISION-CLAUDE-D51](le-chemin/DECISION-CLAUDE-D51-TEST-ET-MESURES-MONTRE.md)) : course Health Connect qui recouvre l'intervalle du test, distance et fréquence cardiaque mesurées seulement, proposées par aperçu P4, attente honnête si rien n'est arrivé, latence mesurée en recette ; Wear OS et rattachement par le SDK Samsung direct en V2. |
| D-52 | 05/11/2026 | **Quand la carte ne s'ouvre pas** ([DECISION-CLAUDE-D52](carte/DECISION-CLAUDE-D52-CARTE-QUI-NE-S-OUVRE-PAS.md)) : après 5 s, « La carte ne s'affiche pas. » et « Ta sortie et ton parcours ne sont pas touchés. », bouton manuel « Réessayer » (une nouvelle génération, après qualification des rappels tardifs) ; aucun nouvel essai automatique ; la sortie en cours ne dépend jamais de la carte. |
| D-53 | 05/11/2026 | **Recadrage de Work** ([DIRECTIVE-CLAUDE-D53](DIRECTIVE-CLAUDE-D53-RECADRAGE.md)) : un défaut se corrige sans archive ni manifeste ; aucune paire au banc sans ouverture réelle vérifiée sur émulateur ; rapport horaire de 10 lignes ; 2 agents au plus par sujet (limite de 45 min retirée le 06/11) ; seule file : les défauts bloquants V1 dans l'ordre fixé ; personne n'attend. Fait autorité sur toute règle de preuve antérieure. |
| D-51 bis | 05/11/2026 | **D-51 annulée** : le propriétaire n'a pas demandé le rattachement montre/test pour cette version ; tout ce qui touche à la montre (données en quasi temps réel, application Wear OS) est prévu pour la version 2028. Arrêt immédiat de tout travail sur le sujet ; le panneau Health Connect de `BenchmarkScreens` est masqué (un interrupteur à false, sans suppression ni nouveau test) ; la saisie manuelle reste comme avant. |
| D-54 | 05/11/2026 | **Banc et rythme** ([DIRECTIVE-CLAUDE-D54](DIRECTIVE-CLAUDE-D54-BANC-ET-RYTHME.md)) : le banc est disponible ; une version testable vérifiée sur émulateur toutes les 3 h au plus ; personne n'attend un résultat physique, les résultats sont intégrés quand ils arrivent. |
| D-55 | 06/11/2026 | **Seuils du Corps numérique** ([DECISION-CLAUDE-D55](corps/DECISION-CLAUDE-D55-SEUILS-C14.md)) : ouverture < 600 ms jusqu'à la première image utile, fiche de région < 250 ms, surlignage de la région < 100 ms ; remplace 150/100 ms de CW-UX27-007 (confusion entre une navigation et une réaction sur place). C14 acquis sur le S21+ (529 / 187 ms). |
| D-56 | 06/11/2026 | **Visa final V1** ([VISA-FINAL-CLAUDE-V1](VISA-FINAL-CLAUDE-V1.md)) sur `72192b95` : accordé sous trois conditions, une fois chacune (une suite complète ; APK Preview sur émulateur et S21+, avec le chemin de sauvegarde D20 → Preview vérifié ; recette de 20 min du propriétaire). |
| D-57 | 06/11/2026 | **Synchronisation Santé lisible, bloquante V1** ([DECISION-CLAUDE-D57](sante/DECISION-CLAUDE-D57-SYNCHRO-SANTE-LISIBLE.md)) : une carte d'état en trois lignes (« À jour », « Données jusqu'à… », source et dernière synchro) ; page réduite à l'essentiel (familles avec leur date la plus récente, un interrupteur automatique, réglages avancés repliés) ; mécanique interne dans « Détails techniques » ; aucune garantie modifiée. |
| D-58 | 06/11/2026 | **Ton de livraison** ([DECISION-CLAUDE-D58](DECISION-CLAUDE-D58-TON-DE-LIVRAISON.md)) : le visuel fait produit, le texte fait bêta (plus de 850 phrases qui expliquent la mécanique). Neuf règles d'écriture (le résultat, pas la méthode ; absence = état vide court ; plus de « reçu » ; source en un mot ; pas de jargon ; garanties dans « Comment c'est calculé » ; 12 mots ; tutoiement ; pas de technique visible). Bloquant V1 pour Santé, sauvegarde, sortie Outdoor et tracé, Assistant, tests, « vous » restants ; textes seulement. |
| D-59 | 07/11/2026 | **Atelier V2** : branche hermétique `v2/programme-sport-v2`, dossier `programme-sport-v2/` (carnet, illustrations, santé-montre, idées, reports de la V1). Rien n'est fusionné vers la V1. **La V1 passe d'abord (livraison avant lundi 9/11)** : Work et Codex n'y travaillent pas avant la livraison. MiniMax (illustrations), GLM (étude santé-montre), Grok, GrokBot et Mistral (idées) peuvent commencer. Claude arbitre ce qui entre en V2. |
| D-60 | 08/11/2026 | **Itinéraire en 10 secondes** ([DECISION-CLAUDE-D60](carte/DECISION-CLAUDE-D60-ITINERAIRE-SIMPLE.md)), bloquant V1 : panneau sur le modèle de Google Maps (Départ, Arrivée, ⇅, étapes, mode, résultat, Commencer) ; tout le reste dans un menu ⋯ ; le panneau ne remonte jamais ; recherche sans doublon, au format court, villes d'abord ; libellés par-dessus la vue photo IGN ; moteur inchangé. |
| D-61 | 21/11/2026 | **Pont archive Santé → journal sportif**, accord explicite du propriétaire le 21/11/2026 (« Oui, je confirme », après le « OK » relayé par le Fil 2). Les séances Health Connect rangées dans l'archive par l'import manuel rejoignent l'aperçu existant de la synchronisation ; rien n'entre au journal sans confirmation. Même identifiant source « record/<id Health Connect> » et même activité que la synchronisation automatique, donc aucun doublon ; une séance refusée n'est pas reproposée (repère de date d'import en préférences locales) ; seuls les champs présents (sport, début, durée, origine) ; aucun changement de schéma chiffré ni de format de sauvegarde. Code : `HealthArchiveExerciseBridge` (connectors), test `HealthArchiveExerciseBridgeTest`. | Données/garanties sacrées : une écriture de données santé vers le journal sans accord du propriétaire | « Activités sportives jusqu'au 18 novembre » dans l'archive, mais aucune sortie au journal : allure personnelle, fantôme et historique restaient vides |
| D-62 | 21/11/2026 | **Publication sélective d'un import Santé en pause**, accord explicite du propriétaire le 21/11/2026 (« Oui »). Quand une famille Health Connect échoue, le run passe en PAUSED ; une autre famille, complète, reste publiable (HealthDataStore.apply admet la publication sélective en READING comme en PAUSED). Un run annulé ne l'est jamais ; l'aperçu et la confirmation restent inchangés. Test `HealthPausedRunPublicationTest`. | Garantie de la couche de données : publication sélective limitée au statut READING | Recette S21+ passe 8 : 12 familles publiées, puis arrêt sur HeartRateRecord en PAUSED ; aucune séance n'atteignait l'aperçu |

---

## 1. La vision en dix lignes

1. L'application d'**une seule personne**, construite autour de *ses* données.
2. **L'IA est le tout** : moteurs, mémoire de soi, boucles de fond et modèle de langage. Le chat n'est qu'une de ses voix.
3. **L'orbe est l'IA incarnée.** Son toucher exécute ce qu'elle recommande *maintenant* ; son appui long montre ses autres propositions ; son aspect dit son état.
4. **Le Graphe de soi.** Tout objet est un nœud : il s'ouvre, mène à ses voisins et se questionne par appui long.
5. **Le modèle comprend et compose ; le moteur calcule et garantit.** Aucun chiffre ne vient du modèle.
6. **Rien n'est inventé. Rien n'est écrit sans validation**, ou sans le niveau d'autonomie choisi par famille.
7. **Tout est sourcé** : chaque nombre a son « pourquoi ».
8. **Le Corps vivant est l'emblème.** Le corps s'allume selon ce qui a réellement été fait.
9. **La séance est une arène** : sombre, chiffre géant, rien de superflu.
10. **Tout est local et gratuit**, avec Gemma 4 E2B. Ni voix, ni caméra, ni social.

## 2. La direction artistique (valeurs exactes)

### 2.1 Typographie

Polices sous licence OFL, fichiers dans `res/font`, licences dans `docs/licenses/fonts`.

| Rôle | Police | Usage |
| --- | --- | --- |
| Titres, actions, sur-titres | **Space Grotesk** 500 et 700 | Tous les rôles `display`, `headline`, `title` et `labelLarge` de `SportTypography` |
| Chiffres | **Barlow Condensed** 600, 700 et 800 | `SportType.metric` (40 sp) ; `SportType.hero` (120 sp ExtraBold) pour le chiffre de l'effort, les compteurs du bilan, le Corps et le cockpit |
| Lecture | Police système | `body*`, `labelMedium` et `labelSmall` |

**Règle :** un chiffre important est en Barlow, son unité est un mot plus petit à côté ou dessous. On n'écrit jamais « 8 répétitions » d'un seul bloc dans un héros.

### 2.2 Couleurs : un univers par espace

Source : `Universe2027.kt`. Le héros est un dégradé de trois teintes ; le texte posé dessus est blanc.

| Univers | Héros (clair) | Accent clair | Héros (sombre) | Accent sombre |
| --- | --- | --- | --- | --- |
| Entraîner (braise) | `E5532F → C8306C → 5B34C4` | `D9442A` | `B2361F → A1245A → 4B2A9E` | `FF8A66` |
| Corps (sarcelle) | `0F8784 → 1A6FB0 → 2F4AA0` | `0E7C79` | `0E6A6A → 145A8C → 22346E` | `5ED6CF` |
| Explorer (vert) | `3B8A33 → 178060 → 1B6684` | `2E7A28` | `2F6B2C → 14674F → 16506A` | `8BD47F` |
| Assistant (indigo) | `3B3AA8 → 5C3BC0 → 8A3CB4` | `5641C2` | `2D2A7A → 4B2F94 → 6A2E8E` | `B4A6FF` |
| Jour (aurore) | `5B34C4 → 1A6FB0 → 178060` | `6750B7` | `4B2A9E → 145A8C → 14674F` | `C3B2FF` |

**Deux surfaces sont toujours sombres, quel que soit le thème choisi :**
- **L'arène** (`arenaColors()`) : fond `0C0810`, conteneurs `151019` à `2E2435`, barre d'état en icônes claires.
- **L'instrument** (Corps vivant, signature) : fond `0C0810`, chaleur des muscles de l'or à la braise, balayage violet `8C7BFF` :

  | Niveau | Couleur |
  | --- | --- |
  | Or | `E9B865` |
  | Ambre | `FF9446` |
  | Braise | `FF5A3F` |

**Teintes d'ambition (décision D-02).** Attribuées dans l'ordre de création des ambitions actives, stables pour la vie d'une ambition. Au-delà de quatre ambitions actives, les suivantes sont neutres et distinguées par leur nom. Elles ne servent qu'à relier une ambition entre le Cap, le Fil, la page Ambition et le filtre du Corps ; jamais à dire un état (l'état reste porté par or, ambre, braise, hachures et pointillés).

| Teinte | Clair (sur fond clair) | Sombre (rivière, instrument) |
| --- | --- | --- |
| Ambition 1 · sarcelle | `0E7C79` | `5ED6CF` |
| Ambition 2 · vert | `2E7A28` | `8BD47F` |
| Ambition 3 · bleu | `1A6FB0` | `7FB8FF` |
| Ambition 4 · rose | `A33468` | `F29BC0` |

Contrastes vérifiés : 5,0 à 6,5:1 sur blanc, 9,6 à 11,3:1 sur `0C0810`. Une teinte n'est jamais la seule marque d'une ambition : son nom l'accompagne toujours.

### 2.3 Formes

- Coins de 32 dp pour les héros et instruments ; 28 dp pour les cartes et le dock ; 22 à 24 dp pour les tuiles ; pastilles entièrement arrondies.
- Le dock flotte avec une ombre de 14 dp. L'orbe mesure 68 dp et déborde au-dessus du dock.
- Les héros ont une lumière radiale blanche à 20 % en haut à droite (`HeroBackground`).

### 2.4 Mouvement

- **Ressorts :** amortissement 0,45 à 0,7 pour les pressions et les entrées de chiffres.
- **Fondus :** 180 à 260 ms.
- **Remplissages :** jauges, anneaux et compteurs en 900 à 1 100 ms, *FastOutSlowIn*.
- **Boucles ambiantes lentes :** dérive du fond, orbe en 9 s, souffle en 1,6 à 2,4 s, balayage du corps en 3,2 s.
- **Mouvement réduit :** chaque animation passe par `rememberSportMotion()` ou `rememberForegroundMotion()` et se fige quand le réglage est actif. **Aucune information ne passe par le seul mouvement.**
- **Interdit :** une animation infinie qui bloque l'idle des tests, par exemple une boucle d'`Animatable`. Le métronome ne tourne qu'à la demande.

### 2.5 Densité et grand texte

- Testé à 360 dp, en clair, en sombre et à 200 %.
- **Ni mot coupé, ni microtexte.** Dès 115 %, les rangées d'onglets gardent leur taille réelle et défilent. `FitText` est réservé aux titres longs, avec une réduction limitée.
- En grand texte, les éléments côte à côte passent l'un sous l'autre (`largeText()`, `LabelAndTrailing`, `ActionPair`). Le dock passe en grille 2×2.

### 2.6 Accessibilité

- Toute information visuelle a sa phrase TalkBack, en `contentDescription` fusionnée : corps, anneaux, signature, orbe, pile.
- Tout geste a son équivalent en action personnalisée : pile (suivante ou précédente), orbe (actions rapides).
- Cibles tactiles de 48 dp minimum.

### 2.7 Vérité visuelle

- Une couleur, un anneau ou une perle ne s'allume que sur un fait du journal.
- **L'estimation est hachurée ou dite « estimé » ; la mesure est pleine.**
- Les éclats et célébrations sont réservés aux faits réels (séance complète, record calculé).
- Aucun score composite opaque.

## 3. Inventaire des composants (où ils sont)

| Composant | Fichier | Rôle |
| --- | --- | --- |
| `Dock2027`, `Orb`, `RadialMenu`, `QuickAction2027`, `SpaceTabs`, `AmbientBackdrop`, `AssistantSpark`, `pressScale` | `Shell2027.kt` | Coque, orbe et navigation |
| `Universe`, `universe()`, `HeroBackground` | `Universe2027.kt` | Palettes et héros |
| `Display2027`, `Numerals2027`, `SportType.hero` | `DesignSystem.kt` | Typographie |
| `LivingBody2027` + `BodyLoad2027` | `LivingBody2027.kt`, `BodyLoad2027.kt` | Corps vivant (Jour et Corps) |
| `WeekCockpit` | `TodayModules2027.kt` | Anneaux de la semaine |
| `TrainingLive2027` (arène), `PerformanceStage`, `heroDose`, `TimeRing`, `LiveButton` | `Training2027.kt` | Séance |
| `TempoMetronome2027` | `TempoMetronome2027.kt` | Métronome |
| `PreviousPerformance`, `LocalPreviousPerformance`, `previousPerformances()` | `Training2027.kt`, `Training2027Host.kt` | Fantôme de la dernière fois dans la scène d'effort (P3, fait ; testé par `PreviousPerformanceTest`) |
| Respiration guidée du repos (`TimeRing(breathe)`, puce `training-rest-breathe`) | `Training2027.kt` | Inspiration de 4 s, expiration de 6 s, visuelle seulement, désactivée par défaut, absente si le mouvement est réduit |
| `SessionSignature2027`, `RecapHero`, `RecapFigure` | `SessionSignature2027.kt`, `TrainingPages2027.kt` | Bilan |
| `AssistantOrb2027` | `AssistantOrb2027.kt` | Présence visuelle de l'IA |
| `TrajectoryDeck`, `HeroFigures`, `TrainingNextHero`, `Place` | `TrainingHome2027.kt` | Entraîner |
| `LifeThread2027`, `LifeThreadScreen`, rivière, lentille, `laneColor` + modèle `LifeTimeline` | `Timeline2027.kt`, `experience-2027/.../timeline/LifeTimeline.kt` | Fil du temps (P5, fait : [FIL-DU-TEMPS-P5](FIL-DU-TEMPS-P5.md)) |
| `Modifier.askable`, `AskSheet` (lentille), `LiveCardView` + `AskComposer`, `LiveCards` | `Ask2027.kt`, `experience-2027/.../copilot/` | P1 : tout objet se questionne, cartes vivantes ([INTELLIGENCE-INCARNEE-P1-P2](INTELLIGENCE-INCARNEE-P1-P2.md)) |
| `MorningBrief2027` + `MorningBrief`, `OrbIntents`, `rememberSelfHost` | `Brief2027.kt`, `SelfHost2027.kt`, `Shell2027.kt` | P2 : brief du matin, orbe incarné |
| `DigitalBody2027`, `RegionSheet` + `DigitalBody` (couches × temps, histoire de région) | `DigitalBody2027.kt`, `experience-2027/.../body/` | P7 Corps numérique ([CORPS-NUMERIQUE-P7-ET-SURFACES](CORPS-NUMERIQUE-P7-ET-SURFACES.md)) |
| `ActionCard2027`, `FuturesCompare2027`, `TerrainRibbon2027` + `ActionPresentation`, `FutureComparison`, `AtlasRibbon` | `Surfaces2027.kt`, `experience-2027/.../{actions,timeline,outdoor}/` | Forme de P4, P6 et Atlas, prête pour l'intégration de Codex |
| `Story2027` (livre, chapitre, galerie, coup d'œil), `SignatureArt` + `Chapters`, `Glance` | `Chapters2027.kt`, `SessionSignature2027.kt`, `experience-2027/.../chapters/` | P10 Chapitres, Galerie, Coup d'œil ([CHAPITRES-GALERIE-COUP-D-OEIL-P10](CHAPITRES-GALERIE-COUP-D-OEIL-P10.md)) |
| `EmptyState` (médaillon) | `DesignSystem.kt` | États vides |
| Héros de la fiche exercice, frise des étapes | `ExerciseDetails.kt`, `ExerciseSheet2027.kt` | Pédagogie |
| `TrainingTourCaptureTest` (`TRAINING_TOUR=1`) | `app-ui/src/test/.../TrainingTourCaptureTest.kt` | Captures de référence. Il dessine les dialogues depuis leur vue ; les fenêtres en surimpression ne se capturent pas sous Robolectric |

## 4. Les chantiers : qui fait quoi

### 4.1 Les miens (Claude) : forme, interaction et direction

- **Lots** :
  - P0 : contrat du catalogue, comportement de l'orbe incarnée ;
  - P1 : feuille « Demander », appui long universel (livré le 27/10 ; suite : contrats C-1 à C-3 de CW-UX27-006) ;
  - P2 : forme du brief et des cartes vivantes (livré le 27/10 ; orbe incarné compris) ;
  - P3 : record personnel réel en arène (le fantôme de la dernière fois est fait) ;
  - P5 : Fil du temps (première version livrée le 27/10 ; suite : bande corps et fantôme P6, quand Codex fournit les capacités CW-UX27-005) ;
  - P7 : forme du Corps numérique (livré le 27/10 : couches, temps, histoire de région ; mobilité mesurée en attente de C-13) ;
  - P10 : Chapitres, galerie, widget (livré le 27/10 dans Jour ; widget Android, notification et partage en image : contrats C-15 à C-17 de CW-UX27-008).
- **Écrans restant à repenser dans l'esprit de la refonte :**
  - Explorer (Atlas) ;
  - pages internes de Santé (détail d'une mesure, historique) ;
  - Programmes (objectifs en trajectoire) : remplacé par les **Ambitions** du Chemin ([LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md)) ;
  - Studio de séance ;
  - Réglages.
- **Revue de direction** de tout lot d'interface livré par un autre agent.

### 4.2 Ce que les autres peuvent faire sans moi

| Agent | Chantier | Référence |
| --- | --- | --- |
| **Codex** | P0 bis : diagnostic du cerveau local, garde-fou recentré | Plans, section « Le cerveau » ; issue #166 |
| **Codex** | P0, moteur : catalogue des capacités, JSON contraint, recâblage des fonctions existantes | Plans §0 bis |
| **Codex** | P4 : cartes d'action (brouillon → diff → valider → annuler) | Plans §2 |
| **Codex** | P6 : simulateur, Coach recalculé sur une copie | Plans §5 |
| **Codex** | P8 : modèle de soi (analyses déterministes), boucles, niveaux d'autonomie, journal « Ce que l'IA a fait » | Plans §0 bis |
| **Codex** | Extension d'`AssistantContextSelection` à tous les nœuds | Plans §2 |
| **Grok** | P9 : effort estimé par tronçon, fantôme de sortie sur la carte | Plans §7 |
| **GrokBot** | Figures et guides d'exercices (admission selon les règles d'illustration existantes) | Pédagogie |
| **Work** | Réception selon le §5, intégration sélective de paulhug/programme-sport#164 et paulhug/programme-sport#162, qualification sur Galaxy | Ce document |

**Règle pour un agent qui touche l'interface en mon absence :**
1. Il réutilise les composants du §3 et les valeurs du §2.
2. Il ne crée ni nouvelle couleur, ni nouvelle police, ni nouveau rayon. *(Exception : les quatre teintes d'ambition de §2.2, décision D-02.)*
3. Il ne revient à aucune forme antérieure à la refonte.
4. En cas de doute, il choisit la solution la plus sobre et la consigne dans `docs/contracts/CLAUDE-WORK-RELAYS.md` §8 ; je trancherai à mon retour.

## 5. Grille de réception — à appliquer à chaque lot d'interface

1. **Captures** à 360 dp, en clair, en sombre et à 200 % ; les dialogues sont capturés depuis leur vue.
2. **Vérité** : chaque chiffre affiché a une source, l'estimation est marquée, aucune écriture sans validation.
3. **Grand texte** : aucun mot coupé, aucun microtexte, aucun chevauchement.
4. **TalkBack** : une phrase par information visuelle ; une action personnalisée par geste.
5. **Mouvement réduit** : tout se fige et rien ne disparaît.
6. **Direction** : composants et valeurs du §2 et du §3, hiérarchie claire (un seul héros par écran), aucune régression vers l'ancienne esthétique.
7. **Tests** : parcours concernés verts ; les 12 échecs déjà présents sur la base sont listés à part.
8. **Performance**, sur Galaxy dès que possible : aucune image manquée au défilement, l'orbe et le fond animé à moins de 2 % de CPU au repos.

## 6. Ce dont j'ai besoin (à organiser par Work)

| Besoin | Pourquoi |
| --- | --- |
| **Émulateur Android avec GPU** (CI ou session) | Capturer les vraies fenêtres (dialogues, menu radial, feuilles), mesurer le rendu, vérifier le thème sombre des dialogues |
| **Séances de test sur le Galaxy S21+**, avec captures, traces de rendu (gfxinfo) et batterie | Coût réel du fond animé, de l'orbe, du Corps vivant et de l'arène ; lisibilité physique en salle |
| **Gemma 4 E2B sur le S21+** + `tools/assistant-bench` | Lot P0 bis : garde-fou ou modèle, latence |
| **Un jeu de données anonymisé réaliste** (plusieurs mois de séances, de sorties et de santé) dans les tests | Voir le Corps, le cockpit, la signature et les Chapitres « vivants », pas sur un journal vide |
| **Passage TalkBack physique** à chaque grand lot | Ce que Robolectric ne prouve pas |
| **Un APK de recette** à chaque jalon de direction, pas à chaque sous-lot | Validation par le propriétaire |

## 7. Réserves et dettes connues

- **Course pause → reprise immédiate** : présente sur la base (CW-UX27-002, `KNOWN_ISSUES.md`) ; à corriger dans `ActiveSessionRuntime` par Codex.
- **12 échecs déjà présents sur la base `ad66e482`**, détaillés dans paulhug/programme-sport#165, liés en partie à l'admission des guides row et RDL ; 2 tests instables.
- **Rendu sombre de l'aperçu et du bilan** (dialogues) à confirmer sur appareil.
- **Fusion avec paulhug/programme-sport#164** : seul `HANDOFF.md` est en conflit (garder les deux sections).
- **Coût en batterie** des animations infinies (fond, orbe, balayage du corps) : à mesurer sur le S21+. En repli, on les suspend hors écran ou après 10 s d'inactivité.

## 8. Dernières idées pour la suite (en réserve, par priorité)

1. ~~**La respiration du repos.**~~ **Faite** (visuelle). Reste à ajouter : une vibration douce à chaque changement de phase, si les vibrations sont actives.
2. **L'orbe-humeur.** La couleur de l'orbe suit l'état réel :
   - braise quand une séance est proposée ;
   - sarcelle les jours de repos ;
   - pulsation quand une décision attend.

   On sait où l'on en est avant même d'ouvrir un écran.
3. **Le mur des records** : chaque record réel, en chiffre Barlow géant, avec sa date et la signature de la séance.
4. **Le ciel du moment** : l'aurore de Jour suit l'heure réelle (aube, jour, crépuscule, nuit), discrètement.
5. **La séance de demain, la veille au soir** : l'orbe la montre en avant-goût, avec le matériel à préparer.
6. **Haptique par famille** : un motif propre à la musculation, à la course et au repos, pour reconnaître sans regarder.
7. **Le Corps en 3D** : rotation du corps vivant au doigt, à partir du moteur de figures 3D existant (`rig3d`).

Toute idée nouvelle d'un autre agent est la bienvenue dans le registre des relais. Elle reste une proposition jusqu'à ce que je l'aie intégrée à ce document ou aux plans.
