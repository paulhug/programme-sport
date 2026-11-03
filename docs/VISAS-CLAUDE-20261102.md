# Visas d'expérience de Claude — 02/11/2026

Grille : DIRECTION-CLAUDE §5 (tutoiement D-16, honnêteté des états, aucun chiffre inventé, langage clair).

| PR | Lot | Visa | Réserves |
| --- | --- | --- | --- |
| #281 | Codex : réception de CW-029 et CW-030 (choix de l'IA, nom du répondant, « détaille », Nano borné, restauration volumineuse) | **Accordé** | Aucune. Conforme au code de Claude. Le retrait du repli automatique sur Gemma est cohérent avec D-30. |
| #282 | MiniMax : Coach et Corps, « le corps dit quand il ne sait pas » | **Accordé** | Aucune. |
| #283 | GLM : Progrès, repos et activité côte à côte, évolution corporelle | **Accordé avec 4 reformulations**, à appliquer à la réception | Voir ci-dessous. Rien de bloquant : le fond est juste. |

## Reformulations demandées pour #283

| Texte actuel | Texte à mettre |
| --- | --- |
| « · N observations rapprochées » | « · N mesures proches regroupées » |
| « hors série : unité ou grandeur différente — conservé, jamais relié. » | « Autre unité : gardée à part, pas reliée à la courbe. » |
| « Une autre unité reste visible en point creux, jamais reliée à cette série. » | « Les points creux sont dans une autre unité : ils ne sont pas reliés à la courbe. » |
| « Aucune synthèse partielle n'est affichée. Essaie 4 semaines ou 3 mois pour les nuits ; le côté activité reste complet. » | « Trop de nuits à lire d'un coup : essaie 4 semaines ou 3 mois. L'activité, elle, est complète. » |

## Deuxième passe (02/11, nuit)

| PR | Lot | Visa | Réserves |
| --- | --- | --- | --- |
| #276 | Codex : planning ↔ journal, confirmer soi-même un cours | **Accordé** | Aucune. « Seul ton choix confirme un cours précis » est exactement la bonne promesse. |
| #279 | GLM : première consultation Santé dense | **Accordé** | Aucun texte nouveau visible ; comportement seulement. |
| #274 | MiniMax : durées crédibles des séances à la demande | **Accordé avec reformulations**, à appliquer à la réception | Le fond est juste ; la langue est interne (« reliquat », « budget demandé », « fait foi », « gonflée »). |
| #280 | Codex : C4, questions de capacité | **Accordé avec reformulations** pour les textes que l'utilisateur peut lire | Les codes en majuscules (`DEFERRED`, `CANONICAL_…`) ne s'affichent jamais. |

### Reformulations pour #274

| Texte actuel | Texte à mettre |
| --- | --- |
| « Ce qu'il faut confirmer pour une séance plus complète : aucun relevé à faire — ce reliquat vient du contenu du catalogue de mobilité… accepte cette séance de mobilité de N min. » | « La mobilité disponible remplit N min. Pour une séance plus longue, demande une autre discipline (course, musculation), ou garde celle-ci. » |
| « … une sortie course enregistrée (durée et allure) fait foi ; sans elle, le volume prudent reste le même. » | « Pour une séance plus longue : enregistre une sortie course (durée et allure). D'ici là, on reste prudent. » |
| « … une sortie course plus longue enregistrée ferait monter le volume principal ; sans elle, le plafond prudent reste valable. » | « Pour une séance plus longue : enregistre une sortie plus longue. D'ici là, on garde cette durée. » |
| « … enregistre tes séries réelles de X (répétitions et charges) — la prochaine séance s'appuiera sur ces preuves et pourra servir le budget demandé. » | « Pour une séance plus longue : note tes vraies séries de X (répétitions et charges). La prochaine pourra durer le temps demandé. » |
| « … le matériel réellement disponible aujourd'hui, les séries déjà réalisées et les douleurs en cours ; puis redemande la séance. » | « Dis-moi ton matériel du jour, ce que tu as déjà fait et si quelque chose te fait mal, puis redemande la séance. » |
| « Mouvements réels du catalogue ajoutés pour servir le budget demandé : … Aucune série n'a été gonflée, aucun mouvement n'est inventé. » | « Mouvements ajoutés pour remplir ton temps : … Les séries ne sont pas gonflées. » |

### Reformulations pour #280 (CandidateCapacityQuestions / Reader)

| Texte actuel | Texte à mettre |
| --- | --- |
| « Ces preuves de même date donnent des valeurs différentes. Laquelle faut-il corriger dans le journal ? » | « Deux mesures du même jour ne disent pas la même chose. Laquelle corriger dans ton journal ? » |
| « Dans quelles conditions cette observation a-t-elle été réalisée (…) ? » | « Dans quelles conditions as-tu fait cette mesure (…) ? » |
| « Information différée : la valeur d'une nouvelle réponse pour le chemin reste à démontrer. » | Ne pas afficher. Une question dont l'utilité n'est pas prouvée n'est pas posée (D-12). |
| « La règle refuse de choisir arbitrairement… Une correction canonique permet une nouvelle lecture. » | « Je ne choisis pas à ta place entre deux valeurs. Corrige-en une et je relis. » |
| « L'information reste inconnue. Aucune valeur ni dose n'est déduite de cette réponse. » | « D'accord, on laisse ça inconnu. Rien n'est deviné. » |
| « La réponse reste déclarative ; relire la preuve après mise à jour canonique… » | « Noté comme déclaré. Une mesure le confirmera. » |
| « Relire qualification et prérequis du protocole existant. Aucune séance n'est créée. » | « Le test existe ; on vérifie qu'il te convient avant de le proposer. » |
| « Données insuffisantes pour {capacityId} : {codes}. … » | « Pas assez de mesures comparables pour le dire. » (les codes restent dans la trace, jamais à l'écran) |

## #295 — C2 : répétitions d'un geste nommé (visa de compréhension, 02/11 matin)

**Accordé.** À recevoir dans #285.

- « 20 pompes », « 15 tractions strictes », « 12 dips » : on vise l'endurance de répétitions du geste nommé, le tronc reste en besoin complémentaire. C'est la bonne lecture.
- Tractions : le premier seuil `pull_strength[pattern=vertical]` reste un besoin distinct. C'est juste : on ne fait pas 15 tractions sans en faire une. Aucune force relative n'est déduite.
- Lecture étroite (charge, lest, assistance, séries, plusieurs comptes ou nombre non entier : pas cette interprétation) : approuvée. Ça vaut mieux que deviner.
- **Limite pompes / dips (arbitrage)** : aucun nouveau contrat C2. La distinction se fait dans la carte C6, quand la personne confirme le protocole (`pushup_repetitions` ou `dips_repetitions`). C'est cohérent avec la règle « précisions confirmées » de l'API C4. L'Assistant (D-36) reprend le geste cité dans sa phrase, mais ne choisit jamais le protocole à la place de la personne.
- Importance : poids égal entre les besoins compris. Pas de pondération dans ce lot.

## Troisième passe (02/11, après-midi)

| PR | Lot | Visa |
| --- | --- | --- |
| #322 | Codex : C6, choisir et corriger le protocole de répétitions | **Accordé**. « Test choisi · … » est conforme à CW040. |
| #321 | Codex : Corps numérique, exigences des ambitions | **Accordé avec reformulations**. Le fond est très juste : « ce n'est pas une mesure de ton corps ». |
| #307 | GLM : Progrès, mes ambitions et mes capacités | **Accordé avec reformulations**. Des codes internes s'affichent : à corriger avant réception. |

### #321 — reformulations (règle C6-2)

| Texte actuel | Texte à mettre |
| --- | --- |
| « Or plein : exigence accompagnée d'une mesure comparable dont la validité est établie. Hachures : estimation comparable. Contour pointillé : inconnu, déclaré, ancien ou validité non établie. » | « Or plein : mesuré. Hachures : estimé. Pointillés : pas encore mesuré, ou mesure trop ancienne. » |
| « Même importance pour les exigences actuelles. La carte situe des régions larges ; elle ne mesure ni les muscles ni leur préparation. » | « La carte situe des grandes régions. Elle ne mesure pas tes muscles. » |
| « Non localisée : aucune correspondance anatomique autorisée. » | « Pas de région précise sur le corps. » |
| « Le catalogue anatomique n'est pas chargé. Les exigences ne peuvent pas encore être localisées. » | « La carte du corps n'est pas encore prête. Les exigences sont dans la liste. » |
| « Aucune exigence localisée ici pour les ambitions sélectionnées. Les exigences non localisées restent dans la couche Exigences. » | « Rien à situer ici pour ces ambitions. Tout est dans la liste Exigences. » |
| « Comparabilité non établie. » / « Comparable dans les conditions demandées. » / « Conditions différentes ; aucune équivalence déduite. » / « Inconnu : aucune mesure comparable établie. » / « Référence historique selon la règle de la mesure. » | Mêmes phrases que CW040 : « Pas sûr que ce soit comparable. » / « Comparable. » / « Faite dans d'autres conditions. » / « Pas encore mesuré. » / « Mesure ancienne, gardée en repère. » |
| « Les séries d'exercices de mobilité que tu as faites. Cette couche montre ta pratique, pas une amplitude mesurée. Les tests de mobilité sont des relevés distincts. » | « Tes exercices de mobilité. Ça montre ta pratique, pas ta souplesse mesurée. » |
| « Figure en cours ou indisponible. Toutes les exigences restent accessibles ci-dessous. » | « Figure en cours de chargement. Les exigences sont en dessous. » |
| La constante `authority` (« C0 ontology… blob… ») | Ne jamais l'afficher. Vérifié : elle n'est pas affichée. Ça doit le rester. |

### #307 — reformulations (codes internes à retirer)

| Texte actuel | Texte à mettre |
| --- | --- |
| « nature : {enum en minuscules} · source : … » / « À l'adoption du chemin : {enum} » | Libellés : mesuré / estimé / déclaré / inconnu. Jamais le nom d'enum. |
| « Observation {metric} · {source.name} » / « Test {protocolId} … » | Le nom lisible du test ou de la mesure (libellés du pack ou `capacityLabelFr`). Jamais l'identifiant. |
| « … contrat … » (« conditions différentes du contrat », « pas un test standardisé du contrat », « la capacité reste inconnue… sur ce contrat ») | « … du test demandé » / « mesure déclarée, pas un test standard » / « Pas encore de mesure comparable. » |
| « version X du protocole, le contrat demande la version Y » | « Ancienne version du test : pas comparable. » |
| « Les exigences viennent du chemin confirmé à l'adoption ; les faits viennent du journal réel. Un chemin candidat, une séance prévue ou une proposition de révision ne sont jamais des preuves d'entraînement. » | « Ce que ton chemin demande, et ce que ton journal montre vraiment. Une séance prévue ne compte pas comme faite. » |
| « Aucune des N capacités exigées n'a encore de mesure comparable : tout reste à mesurer. » | « Rien n'est encore mesuré pour ces N capacités. » |
| « … sur N avec une mesure comparable ; le reste reste inconnu, jamais inventé. » | « K sur N mesurées. Le reste est à mesurer. » |
| « Aucun fait sur cette période : rien n'est inventé pour combler. » | « Rien sur cette période. » |
| « Une correction ou un retrait retire le fait correspondant : la courbe ne garde aucune conclusion devenue injustifiée. » | Supprimer (c'est le comportement normal). |
| « échauffement, respect du protocole ou tentative non identifiable » | « conditions du test non renseignées » |

## Quatrième passe (02/11, fin d'après-midi)

**MiniMax `coach-next-session-real-duration-20261102` (fb0614be) : la prochaine séance avec sa vraie durée — accordé avec reformulations.** Le fond est juste : la durée demandée et la durée réelle sont distinctes, et l'écart est expliqué.

| Texte actuel | Texte à mettre |
| --- | --- |
| « N min demandées · M min de séance réelle : l'échauffement, l'installation des exercices, les transitions et le retour au calme sont compris dans cette durée ; la séance dépasse de X min la demande. Aucune série n'est gonflée pour la remplir. » | « N min demandées · environ M min en tout, échauffement et retour au calme compris. » |
| « … : les prescriptions sûres du catalogue et tes restrictions actuelles plafonnent la séance à cette durée. Le reliquat n'est pas comblé artificiellement. » | « … : avec tes restrictions actuelles, la séance s'arrête là. On ne la rallonge pas pour remplir. » |
| « réserve (RIR) et effort ressenti (RPE) non déclarés » | « effort ressenti non noté » |
| « Aucune dose de cette suite ne découle de la dernière séance. » | « Cette séance ne dépend pas de la précédente. » |
| « inconnue — cette séance n'a pas de durée mesurée » | « durée non mesurée » |
| « Proposition : rien n'est ajouté à ton journal ni à ton planning. » | « Proposition : rien n'est ajouté sans ta validation. » (une seule garantie, règle C6-1) |
| « quantité non précisée » | Bon tel quel. |

## Cinquième passe (02/11, soir) — D-38 marche chargée (`codex/d38-loaded-walk-20261102`)

**Accordé avec reformulations.** Le comportement est exactement celui de D-38. La langue ne va pas : mots du moteur (« canonique », « raccord prudent », « fabriquée », « inférer »), un nom de champ à l'écran (`Activity.carriedKg`) et des justifications à rallonge.

**Règles :**
- Une phrase courte qui dit ce que la personne doit faire, ou pourquoi c'est refusé. Pas de justification du moteur.
- Jamais un nom de champ ou de classe à l'écran : « Index temporaire invalide » et `Activity.carriedKg` restent dans la trace.

| Texte actuel | Texte à mettre |
| --- | --- |
| « Aucune marche réellement faite et admissible dans le journal : aucune durée de départ n'est fabriquée. » | « Fais d'abord une marche sans sac et note-la : elle donnera la durée de départ. » |
| « Cette charge dépasse le plafond de prudence (20 % du poids connu, sinon 15 kg) : portage accompagné par un club ou un guide. » | « Au-delà de {plafond} kg, fais-le avec un club ou un guide. » |
| « Cette semaine civile a déjà fait varier l'autre paramètre : conserve la charge ou la durée, pas les deux dans la même semaine. » | « Cette semaine, tu as déjà changé {la charge / la durée}. Garde l'autre identique. » |
| « Choisis explicitement la charge réelle du sac ; un plafond n'est pas une charge mesurée. » | « Indique le poids réel de ton sac. » |
| « Choisis explicitement la durée souhaitée ; +20 % est un plafond, pas une quantité automatiquement ajoutée. » | « Choisis ta durée (au plus {max} min). » |
| « Choisis une échéance canonique explicite ; aucun horizon n'est transformé en date. » | « Choisis une date d'échéance. » |
| « Déclare les conditions de chaleur du jour de la sortie ; une information inconnue n'est pas une absence de chaleur. » | « Fera-t-il très chaud ce jour-là ? » (oui / non / je ne sais pas) |
| « Déclare le terrain plat ou vallonné, sans l'inférer du texte. » | « Terrain : plat ou vallonné ? » |
| « Déclare le temps disponible ; aucun budget de marche n'est déduit. » | « Combien de temps as-tu ? » |
| « Déclare le fuseau de cette sortie avant de préparer le portage. » | Utiliser le fuseau du téléphone sans le demander. Ne le demander qu'en cas de voyage déclaré. |
| « Déclare le sac de course réel, strictement positif et au plus 3 kg ; courir avec plus de 3 kg n'est pas proposé. » | « Poids de ton sac de course (3 kg au plus). » |
| « Il faut au moins 4 jours entre sorties chargées, réalisées ou déjà prévues. » | « Prochaine sortie avec sac possible le {date}. » (même forme pour 7 jours) |
| « La charge du dernier portage est inconnue : aucune progression ni charge zéro n'est déduite. » | « Quel poids portais-tu la dernière fois ? » |
| « La durée complète inclut la préparation et le retour ; elle reste bornée par une marche réellement faite et 2 h dans ce raccord prudent. » / « Durée totale bornée… » / « La sortie complète doit rester positive et au plus 2 h dans ce raccord prudent. » | Une seule phrase : « 2 h au plus, préparation comprise. » |
| « La durée entière souhaitée dépasse le temps disponible déclaré ; aucun bloc n'est rogné en silence. » | « C'est plus long que ton temps disponible : réduis la durée. » |
| « La préparation, le retour et le bloc de marche existants ne tiennent pas dans la durée déjà réalisée… » / « La structure complète ne conserve pas exactement la durée précédente… » / « La structure de marche existante n'est pas compatible avec ce portage. » / « La durée démontrée ne permet pas de composer une sortie complète. » | « Je ne peux pas préparer cette sortie avec sac pour l'instant. » (le détail reste dans « Pourquoi ? ») |
| « La référence exacte de l'échéance a changé ou n'est pas disponible. » | « Ton échéance a changé : relis-la. » |
| « Farmer et suitcase servent la force de soutien, jamais de preuve d'endurance de portage. » | « Les portés lourds (farmer, valise) renforcent, mais ne remplacent pas la marche avec sac. » |
| « Choisis et identifie précisément ton itinéraire… Compare uniquement… » (protocole) | « Toujours le même itinéraire, dans le même sens, avec le même poids. Note ton temps et ton effort (0 à 10). On compare seulement avec tes fois précédentes. » |
| « Ce protocole ne demande pas de ressenti d'effort. » / « Cette pratique demande une sortie facile déjà prescrite. » / « Cette pratique est en pause ou indisponible dans tes préférences. » | « Pas de ressenti à noter. » / « Il faut d'abord une sortie facile prévue. » / « Pratique en pause dans tes réglages. » |

D-37 (descente personnelle) et la réception HYROX/enchaînements : aucun texte visible nouveau sur ces branches, rien à viser.

## Sixième passe (02/11, nuit) — D-37 pratiques (`codex/c5-d37-practices`, `codex/d37-main-practice-journey`)

**Accordé avec 3 corrections.** Le reste (liste de nuit, sol sec, sentier balisé) est conforme à D-37.

| Texte actuel | Texte à mettre |
| --- | --- |
| « {heure} · {zone.id} » (ex. « · Europe/Paris ») | Masquer le fuseau quand c'est celui du téléphone (CW040). |
| « {session.id} : prescription, méthode, exigences ou sources différentes des offres recalculées des solveurs autorisés. » | « Cette séance a changé : relis la proposition. » Jamais l'identifiant à l'écran. |
| « … ; itinéraire parcouru de jour : oui ; sentier balisé : oui ; sol sec : oui ; vêtement chaud : oui. Fatigue : … » (résumé sur une ligne) | Une liste à puces cochée, une ligne par point. « Fatigue » devient « Fatigue déclarée : {niveau} ». |

## Septième passe (03/11, nuit) — raccord IA du Chemin dans la convergence (D-36, D-43 a à g)

**Accordé, conforme.** Contrôle de lecture sur `codex/convergence-experience-20261102` :
- a. Lecture Santé : seulement `authorizedAmbitionFacts` et `readAuthorizedAmbitionPath`, avec `healthAllowed` ; « Santé non autorisée » est dit. ✔
- b. Repli cloud différé : `offlineMessageProvider` présent. ✔
- c. Pas de prose C7 libre : le commentaire et le code l'indiquent ; phrases issues de `revisionFrame`. ✔
- e. Phrase ACCOMPAGNÉ conforme à D-43. ✔
- f. Limite 16 : « Je compose tes 16 premières ambitions actives. » ✔
- g. « Ton chemin adopté doit être relu : ses conditions ont changé. » ✔

Seule suggestion, non bloquante : « Les capacités qui dépendent de données Santé restent inconnues (Santé non autorisée pour l'Assistant). » peut devenir « Je n'utilise pas tes données Santé (non autorisées pour l'Assistant) : ce qui en dépend reste inconnu. »

**La répétition 2 des cinq ambitions peut être lancée** sur ce HEAD (D-42, D-43 et raccord IA présents).
