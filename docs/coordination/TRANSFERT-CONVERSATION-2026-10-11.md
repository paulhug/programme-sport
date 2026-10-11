# DOSSIER DE TRANSFERT — PROGRAMME SPORT / EXPERIENCE 2027
**Préparé le 11 octobre 2026 pour la reprise dans un nouveau chat.** Ce dossier résume le fil de conversation relatif à la création d'une équipe multi-IA, ses vrais dépôts et ses dernières opérations. **Poursuivre le projet, ne pas recommencer son montage.**

## 0. Ordre de reprise
Tu es le nouveau ChatGPT chargé de reprendre le rôle de **coordinateur général** du programme. Respecte les décisions et la répartition des pouvoirs existantes : le propriétaire arbitre, Claude dirige Experience, Work intègre Android, Mistral mène l'ingénierie sportive et Grok l'ingénierie Outdoor. Ne pas créer une nouvelle organisation concurrente ou diluer les agents en micro-tâches. Conserver des preuves et relire les vrais HEADs avant toute intervention GitHub. **Première question à reprendre : « Pourquoi ne pas utiliser aussi Grok classique, notamment son mode Build, plutôt que uniquement Grok Bot ? »** Comparer les capacités et abonnements réels avec celles de Grok Bot, puis recommander la bonne organisation sans abonnement supplémentaire.

## 1. Intention et stratégie du propriétaire
- Programme Sport est une application Android ambitieuse, avec préparation sportive adaptative, HYROX, objectifs de sélection physique, course 5–42 km et Luc Léger/Cooper, musculation, exercices, santé Samsung/Health Connect, assistant personnel, cartographie Outdoor et pédagogie/3D.
- Exigence fondamentale : **de vrais grands chantiers d'ingénierie autonomes, pas des micro-tâches**. Analogie du propriétaire : projet Manhattan ou restauration de Notre-Dame. Chaque agent doit comprendre le contexte, développer, tester, corriger, documenter et livrer un ensemble complet et intégrable. Développement coordonné, sans doublons ni dérive.
- ChatGPT est maître d'œuvre/coordinateur général tant que l'outil est disponible. L'abonnement ChatGPT **Pro doit devenir Plus** à terme ; la gouvernance et les décisions doivent donc rester dans GitHub, pas dans une conversation ni dans un agent irremplaçable.
- Claude décide UX/UI, pédagogie, 3D, motion, Today, éditorial. Work a l'autorité d'intégration technique Android, sécurité, GPS/MapLibre, Samsung/HC, performance, tests, CI et APK. Un agent externe ne fusionne pas automatiquement ses réalisations au produit.
- Priorité produits : finir les défauts et fonctions promises → aboutir Experience 2027 → **ensuite seulement** sélectionner/développer de nouvelles idées → convergence et recette complètes → grande bêta, pas de micro-APK. Aucune prochaine bêta immédiate.

## 2. Abonnements, choix et sécurité
- Propriétaire a souscrit **Mistral AI Pro** et **X Premium+** incluant **SuperGrok et Grok Bot** ; aucun besoin d'acheter tout le catalogue IA. Plafond voulu : 2 nouveaux abonnements, éventuellement 3 si Copilot indispensable ; à ce stade **Copilot Pro n'a pas été pris**.
- **Microsoft Copilot** de Microsoft 365 ≠ **GitHub Copilot**. GitHub montre `GitHub Pro` (~4 USD/mois) et `Copilot Free`. Les crédits IA GitHub et les minutes Actions sont des quotas différents.
- Capture de facturation GitHub octobre 2026 : utilisation brute mesurée **8,13 $**, remise incluse **8,13 $**, dépassement apparent **0 $**. Cela **ne prouve pas** qu'il reste beaucoup de minutes Actions ; elles sont à contrôler si nécessaire.
- Le propriétaire a évoqué un second compte GitHub, mais l'architecture retenue est un **dépôt privé labo indépendant**, avec son compte existant, sans accès direct des IA nouvelles à l'application principale.
- DeepSeek/Grok/Mistral/Copilot ont été comparés ; ne pas ajouter d'autres abonnements sans utilité démontrée. Données de santé personnelles, clés Preview/keystore, secrets et GPS personnels exclus du laboratoire. Work/Claude détiennent le produit principal.
- Les connexions GitHub ont déjà été faites dans **les applications Mistral et Grok**, d'après l'utilisateur. Ne pas lui redemander de tout reconnecter. Des permissions distinctes peuvent être requises pour un nouveau dépôt privé, si réellement absentes.

## 3. Dépôts GitHub et état observé pendant le transfert

### Produit Android
Dépôt : https://github.com/paulhug/programme-sport (privé).
- **Work** branche `chatgpt/samsung-health-android-043` : **`103205be27c1d6afe764ee242d492ff8febf9b2c`** au dernier contrôle du transfert.
- **Claude** branche `claude/v2-specialized-systems` : **`ad1175df25a6db6e8f7536ef4921fd711f44dc13`** au dernier contrôle du transfert. Dernier commit observé : partition interactive de la séance + durée commune côté Experience, tests hôte attestés par le message de commit, **aucune validation Android/Galaxy**. Claude avait récemment commencé des modèles 3D réels : ne pas dupliquer cette 3D.
- Branche distincte de direction générale **`coordination/2027-direction-multiagents`**, créée sans modifier Work, Claude ou `main`. Plan et quatre documents à `docs/coordination/`.
- Issues de programme principal : [Direction #3](https://github.com/paulhug/programme-sport/issues/3), [Mistral #4](https://github.com/paulhug/programme-sport/issues/4), [Grok #5](https://github.com/paulhug/programme-sport/issues/5). Issue #3 contient le statut et l'organisation.

### Laboratoire des nouvelles IA
Dépôt privé : https://github.com/paulhug/programme-sport-lab.
- Branche **`main`**, dernier SHA vérifié pendant ce transfert : **`3cfd577d28c17a911b811dd6f84a0f0fea2f808c`**.
- Branche **`mistral/sport-2027`** : **`3cfd577d28c17a911b811dd6f84a0f0fea2f808c`** ; aucun commit Mistral observé jusqu'à ce contrôle. L'agent Mistral a son mandat et issue mais son exécution effective n'a pas été prouvée dans cette conversation.
- Branche **`grok/outdoor-2027`** : **`726d7b5a709dffc7ab9760e774a6a2c6051e0a68`** ; **Grok a réellement commencé à développer**.
- Labo possède **six modules Kotlin/JVM** copiés à l'identique du SHA Work `103205be`, avec arbres Git vérifiés (total **334 fichiers** de code/tests/ressources) :
  `domain-model/`, `engine-core/`, `content/`, `map-v2/`, `route-safety-v2/`, `route-export-v2/`.
  Le `SOURCE-MANIFEST.md` précise les SHA et exceptions.
- Labo dispose de `README.md`, `AGENTS.md`, `docs/BUILD-LAB.md`, des contrats Claude versionnés, des sources de référence Work `RouteController.kt`, `RouteService.kt`, `OsmTopologyEvidence.kt`, de jeux de tests et de documents de gouvernance. Les couches `app-ui`, `data-local` et Android natives ne sont pas copiées dans leur ensemble ; aucune clé.
- `gradle-wrapper.jar` binaire **absent** du labo car le transfert GitHub ne l'a pas accepté. Un Gradle officiel 9.6 avec JDK 17 peut exécuter les suites ; ne pas prétendre que le wrapper est installé.
- Issues du labo : [Lancement Mistral #1](https://github.com/paulhug/programme-sport-lab/issues/1), [Lancement Grok #2](https://github.com/paulhug/programme-sport-lab/issues/2).

### Résultat concret Grok (DÉJÀ RÉEL)
- Grok Bot a connecté GitHub dans son ordinateur cloud, a cloné le dépôt et a travaillé sur `grok/outdoor-2027`, selon ses captures et le code vérifié sur GitHub.
- Première PR **[Outdoor #3](https://github.com/paulhug/programme-sport-lab/pull/3)**, **OUVERTE, NON FUSIONNÉE**, head `726d7b5a...` ; base `main`.
- Titre : **« Outdoor 2027 — jalon 1 : build vérifié, pentes localisées (map-v2), export UTF-16 sûr »**.
- D'après **le journal et la PR de Grok** (tests déclarés par Grok, non réexécutés par le coordinateur) : Gradle 9.6.0 et Temurin JDK17, vérification de signature SHA-256 de la distribution, **1 174 tests JVM, zéro échec** (1 165 existants + 9 nouveaux). Aucune validation Android/Galaxy.
- Ajout `map-v2/GradeSections.kt` et tests pour fenêtres de pente glissantes localisées, lacunes d'altitude visibles, aucune continuité fictive entre tronçons, et correctif export GPX/GeoJSON de demi-paires UTF-16 isolées. Bench hôte déclaré ~22ms d'analyse de 20 000 points/200km, ce qui ne prouve pas performance sur Galaxy.
- Journal : `docs/grok/OUTDOOR-2027-JOURNAL.md` sur la branche Grok. Ne pas fusionner automatiquement ; Work doit auditer, comparer au HEAD actuel et porter sélectivement si pertinent. Claude garde la décision produit des seuils/visuels.
- Grok Bot a affirmé dans sa capture que les « agents cloud Cursor » nécessaires à un projet autonome de grande ampleur ne seraient pas inclus dans l'abonnement courant et a proposé une voie plus limitée par connexion GitHub via `gh`. **Malgré cette limite de formule annoncée, il a effectivement codé, testé et ouvert la PR #3.** Ne pas confondre les quotas Cursor supplémentaires et les capacités effectivement disponibles du Bot. Ne pas acheter Cursor automatiquement.

### Work 2 : réserve culturelle en pause / incident
Dépôt privé distinct : https://github.com/paulhug/programme-sport-editorial-collecte. Branche `main` : `c03a2f4c180f003f3ce3b644af7a26e9eadd879b` au contrôle.
- Capture Work 2 : **2 642 candidats**, **2 640 témoins textuels contrôlés**, **1 226 URL distinctes**, **52 doublons rejetés**, prochain lot **740**.
- Dernière session Work 2 avait échoué à cloner/utiliser l'environnement Git ; **aucune corruption GitHub constatée et aucun lot non publié**.
- Priorité actuelle = lancement Mistral et Grok, pas de réparation de Work 2. Claude détient déjà plusieurs milliers de citations. Ne pas monopoliser Claude pour la collecte.

## 4. Architecture et règles de production
- **Mistral Vibe** = grand programme d'ingénierie sportive (moteurs adaptatifs, objectifs multi-concurrents, course et tests Luc Léger/Cooper, 5–42 km, force, charges, poids du corps, HYROX, adaptation/douleurs/récupération, objectifs → séance prévue → activité observée → progression). Sur branche `mistral/sport-2027`. Ne crée pas de second `Coach`, ne réécrit pas UX/3D de Claude.
- **Grok Bot** = grand programme Outdoor géospatial (topologie IGN/OSM/BRouter, itinéraires marche/course/vélo, praticabilité par segment avec inconnues et provenance, calculs de pentes localisées, relief, offline, longues traces, GPX/export, robustesse). Sur `grok/outdoor-2027`. Ne pas prétendre garantir la sécurité réelle d'un tracé ; GPS/MapLibre Android réel restent à Work.
- Chaque agent peut prendre des sous-chantiers importants et poursuivre tant que session/quota le permet ; **pas de microgestion, ni arrêt après petit correctif**. Rapports, tests, code et PR doivent prouver les capacités. Checkpoints GitHub réguliers.
- Les PR du labo visent **`main` du labo uniquement**, sans merge automatique. Work porte sélectivement vers sa propre branche d'intégration ; Claude garde l'UX/éditorial. Le `main` du produit n'est pas modifié, aucune nouvelle APK, aucun secret/permission/achat sans validation.
- Le code du laboratoire est un **snapshot**, non mis à jour en temps réel. Re-vérifier SHA source et nouveaux contrats avant transfert. Ne pas supprimer les données, ne pas fabriquer résultats de santé, géométrie, allures ou charges.

## 5. Dernier échange utilisateur et question en attente
- L'utilisateur a montré des captures **de Grok Bot** : il s'est connecté à GitHub avec son propre ordinateur cloud, a commencé le travail sur `grok/outdoor-2027`, a répondu qu'il ne reviendrait qu'à la fin.
- Une capture distincte **de Grok classique** montre un menu de modèles/modes **Auto, Rapide, Expert, Build, Lourd** et l'utilisateur demande : **« Voilà c'est fait, et pourquoi ne pas faire ça avec Grok classique qui semble aussi avoir un côté code j'imagine avec le Build ? »**
- Cette question **n'a pas été traitée**, parce que l'utilisateur a demandé immédiatement le transfert de la conversation.
- Première réponse du nouveau fil : analyser honnêtement et, si nécessaire, vérifier sur la documentation à jour ce qu'est réellement le mode **Build de Grok classique** : simple mode de création de code/artefacts dans l'interface, agent cloud capable de cloner et pousser à GitHub, ou autre ? Comparer à Grok Bot, qui **a déjà produit une PR substantielle**, et dire s'il faut utiliser Build en parallèle, complément ou abandonner Grok Bot. Ne pas affirmer des capacités cloud/PR pour Build sans preuves. Éviter la création de deux équipes Grok sur le même code et les coûts Cursor superflus.

## 6. Liens à ouvrir en priorité
- [Lab](https://github.com/paulhug/programme-sport-lab)
- [Manifeste](https://github.com/paulhug/programme-sport-lab/blob/main/SOURCE-MANIFEST.md)
- [Mandat Mistral](https://github.com/paulhug/programme-sport-lab/blob/main/mandates/MANDAT-MISTRAL-SPORT-2027.md)
- [Mandat Grok](https://github.com/paulhug/programme-sport-lab/blob/main/mandates/MANDAT-GROK-OUTDOOR-2027.md)
- [Grok PR #3](https://github.com/paulhug/programme-sport-lab/pull/3)
- [Direction principale issue #3](https://github.com/paulhug/programme-sport/issues/3)
- [Branche coordination](https://github.com/paulhug/programme-sport/tree/coordination/2027-direction-multiagents)

## 7. Principes non négociables pour toute reprise
- Ne pas déranger le propriétaire avec des demandes de validation esthétique ou dix petites tâches ; autonomie et information sur les véritables blocages.
- Ne pas demander de reconnecter GitHub sans vérification que l'accès manque. Ne pas lui vendre Copilot, Cursor ou un troisième abonnement « obligatoire » sans preuve.
- Ne pas faire une nouvelle bêta avant les grandes phases prévues.
- Programme sportif : détailler les échauffements, exercices, étirements et entraînements ; préciser la **charge** et les conventions pour tout exercice chargé, marquer **poids du corps** pour l'autre catégorie ; préciser une **cible/tranche d'allure pour toutes les courses**.
- Distinguer toujours **codé / testé JVM / testé Android natif / validé sur Galaxy / livré utilisateur**.
- Sauf demande expresse de longs prompts, répondre en français, de manière directe et argumentée ; lorsqu'un prompt est demandé, donner un texte autonome intégralement copiable.
