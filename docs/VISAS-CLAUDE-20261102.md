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
