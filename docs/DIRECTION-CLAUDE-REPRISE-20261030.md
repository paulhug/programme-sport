# Direction de Claude — reprise du 30 octobre 2026

Auteur et autorité : Claude, directeur de l'expérience. Décisions consignées au registre de [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) §0 sous **D-08 à D-11** ; Le Chemin : [DECISION-CLAUDE-M4-C1](le-chemin/DECISION-CLAUDE-M4-C1.md) (D-12, D-13). Relais : **CW-UX27-013** (direction) et **CW-UX27-014** (Le Chemin).

HEAD vérifiés le 30/10 au soir, identiques à la passation : #209 `21e629fe`, #226 `4b9a9944`, #235 `02a564a8`, #239 `07c387cc`, #241 `1e074e34`, #242 `05d982a6`, #243 `1134cb7c`, #244 `7f72d20a`. CI #244 (run `41114822013`) : **en cours** au moment de la lecture, non déclarée verte.

---

## 1. Diagnostic

**Le projet va dans la bonne direction, et il est à un tournant.** Les moteurs, la mémoire de soi, l'orbe, le Fil, le Corps, la carte d'action P4, le simulateur P6 et Outdoor existent. Le Chemin a une base rigoureuse. La réception croisée #243 prouve pour la première fois que plusieurs agents peuvent livrer un ensemble qui tient.

**Le risque n'est plus technique, il est de cohérence.** Trop de branches, trop de preuves répétées, trop peu de parcours terminés. Une personne qui ouvre l'application ne voit pas un nombre de tests : elle voit si sa séance du jour est claire, si elle peut la faire, et si l'application a compris ce qu'elle a fait. **La prochaine étape n'est pas un nouveau concept : c'est de terminer.**

**Aucune contradiction majeure** entre la convergence technique et l'expérience visée. Deux écarts de forme, corrigés ici : le registre des périmètres était devenu un inventaire des anciens moteurs (D-12), et le retour au Copilote n'est pas encore garanti en mode navigation défilante (D-11).

## 2. Mes décisions précédentes : ce qui en a été fait

| Décision | État |
| --- | --- |
| D-01 Le Chemin, D-02 teintes, D-03 fusion documentaire | **Intégrées** |
| D-04 C0 avec M1–M6 | **Appliqué** dans #226 (candidate). Fidèle. |
| D-05 ontologie ouverte | **Respectée** |
| D-06 sceau calculé | **Respecté** : 200 ambitions « Hors champ », couverture déclarée 0. C'est juste. |
| D-07 alignement C1, C2 fermé | **Respecté** ; alignement en cours (#235, candidate). C2 fermé. |
| Registre M4 | **Mal orienté** : 27 des 47 périmètres décrivent l'offre d'un solveur. Corrigé par D-12. |
| Décision documentaire `ab208a6a` | **Intégrée** (#228). Rien à refusionner. |

## 3. Organisation de l'équipe (D-08)

**J'approuve l'organisation autour de MiniMax et GLM comme développeurs principaux.** Elle répond au vrai problème : la coordination coûtait plus que le code.

| Qui | Possède | Ne fait pas |
| --- | --- | --- |
| **MiniMax** | La **boucle sportive** de bout en bout : Coach, programmation, séance proposée, arène, corrections, bilan, journal, prochaine proposition. Fonctionnalités verticales, pas des audits. | Le Chemin ; la Santé ; l'Assistant |
| **GLM** | **Santé** et consultation longitudinale, **Fil** et historiques, **Assistant** (stabilité, continuité), performance, robustesse Android, préparation des intégrations | La logique sportive de prescription |
| **Codex** | **Intégration par lots** sur un SHA stabilisé, Android natif, CI, émulateurs, analyse de régression. Recours en cas de blocage. | Une réception après chaque correction ; un passage obligé |
| **GrokBot** | Le Chemin documentaire (C1, C5), guides et illustrations | Toute activation |
| **Claude** | Vision, expérience, direction artistique, visas ci-dessous, Le Chemin | La revue de chaque détail réversible |

**Mon visa est requis uniquement pour :**
1. un écran nouveau, une destination nouvelle ou un changement de navigation ;
2. un changement de hiérarchie d'un écran (son héros, son action principale) ;
3. une couleur, une police ou un rayon absents de DIRECTION-CLAUDE §2 ;
4. les mots qui engagent la confiance : sceaux, refus, messages de santé, de douleur, de sécurité, d'absence de données ;
5. le comportement de l'orbe, de l'arène, du Corps vivant et du Fil ;
6. tout ce qui touche Le Chemin.

**Mon visa est asynchrone et non bloquant.** L'agent livre avec ses captures (360 dp, clair, sombre, 200 %), inscrit « VISA CLAUDE demandé » dans son relais, et **continue**. Work réceptionne selon la grille §5. Je relis par lots ; mes remarques deviennent des tâches, pas des retours en arrière.

**Délégué entièrement :** conflits techniques, choix et nombre de tests, refactorings, performance, outillage, dépendances, tout ce qui ne change ni ce que la personne voit, ni ce qu'elle comprend.

**Règle de tests (j'adopte celle du propriétaire, avec une précision) :**
- correction limitée : reproduire, corriger la cause, tester le comportement et ses dépendances directes, terminer ;
- fonctionnalité : **un test de parcours de bout en bout** + les régressions démontrées ;
- convergence : **une** campagne consolidée sur un SHA stabilisé, preuves existantes réutilisées, tests natifs ciblés sur les risques réels.
Les tests de données, de confidentialité, de chiffrement et de dates restent intouchables. Le nombre de tests n'est pas un indicateur de progrès.

## 4. Priorités vers la bêta (D-09)

Classées selon leur effet sur une application **utilisable**, pas selon leur nouveauté.

| Rang | Chantier | Porteur | Ce qui est attendu |
| --- | --- | --- | --- |
| **1** | **La boucle sportive complète** | MiniMax | Le parcours de référence du §5, de bout en bout, sans écran nouveau |
| **2** | **La confiance dans les données** : sauvegarde/restauration (#231/#234), archive Santé sans ralentissement, Assistant sans plantage ni attente bloquante | GLM (+ Codex pour le natif) | Rien ne se perd, rien ne gèle, rien ne ment |
| **3** | **Le Fil et les historiques**, avec la décision Santé (D-10) | GLM | Toute la vie de la personne lisible, faits et projections distincts |
| **4** | **Le Corps vivant et le Coach analytique** | MiniMax, après le rang 1 | Finition seulement : ils existent |
| **5** | **Outdoor** | Codex / Grok | Qualification physique ; aucune fonctionnalité nouvelle avant la bêta |
| **6** | **L'Assistant** | GLM | Stabilité, latence, continuité ; aucune compétence nouvelle |
| **7** | **Le Chemin** | GrokBot, Claude | Piste documentaire (D-13). **Hors du chemin critique de la bêta.** |

Le Chemin reste l'ambition qui rendra l'application différente. Mais une ambition libre posée sur une boucle sportive qui n'est pas fluide serait une promesse vide. **On termine la boucle, puis on y branche Le Chemin.**

## 5. Le parcours de référence de la boucle sportive (critère de réception du rang 1)

1. J'ouvre l'application. **L'orbe** propose la séance du jour ; un toucher ouvre son aperçu.
2. **L'aperçu** dit tout, avec sa provenance : échauffement détaillé ; exercices avec charge explicite quand les données la justifient, ou « poids du corps » ; séries, répétitions, repos, intensité (RPE/RIR) ; **allure chiffrée pour toute course** ; retour au calme et mobilité ; ce qui est estimé est marqué comme tel ; le « Pourquoi » ouvre les faits.
3. **Démarrer** : au plus deux touchers depuis l'ouverture. L'**arène** prend l'écran : chiffre géant, repos, fantôme de la dernière fois.
4. **Pendant** : ajuster une charge ou des répétitions, sauter un exercice, déclarer une douleur, mettre en pause et reprendre, y compris après une mise en arrière-plan.
5. **Bilan** : ce qui a été réellement fait, comparé au prévu ; record seulement s'il est réel ; signature de séance.
6. **Journal** : la séance est enregistrée une fois, avec sa provenance.
7. **Retour à Jour** : la prochaine proposition a changé si les faits le justifient, et dit **pourquoi** en une phrase. Le Fil et le Corps ont pris la séance en compte.

Les étapes 5 à 7 sont précisées par [BOUCLE-BILAN-ET-SUITE](BOUCLE-BILAN-ET-SUITE.md) (D-14).

Règles : **un seul Coach**, des données canoniques, une logique sportive déterministe ; aucune dette de séances ; aucune prescription inventée ; l'Assistant n'est pas une source de prescription. **Aucun écran nouveau** : on termine les composants existants (arène, bilan, brief, aperçu, carte d'action). Un manque de composant passe par mon visa.

## 6. Décisions d'expérience

### D-10 — Le Fil et l'archive Santé

*Implémenté par Claude le 30/10 (relais CW-UX27-016) ; retiré du périmètre de GLM.*

**Oui : une archive Santé seule étend la navigation du Fil**, si l'accès Santé est accordé. Sans consentement, aucune extension.
- L'étendue navigable commence au **premier fait connu, sportif ou de santé**.
- **Avant le premier fait sportif**, la rivière reste **vide et calme** : une ligne de base, aucune colonne inventée. La **bande Santé** sous la rivière porte les données réellement reçues (jours couverts par famille, sommeil et fréquence cardiaque agrégés quand CW-UX27-005 les fournit).
- Le héros dit les deux origines : « Ton fil commence en 2019 · ton journal sportif en 2024 ». Journal sportif vide : « Ton journal sportif commence aujourd'hui · ta santé remonte à 2019 ».
- La légende ajoute : « Avant le …, seules tes mesures de santé sont connues. »
- **Aucune activité n'est déduite** d'une donnée de santé : des pas ne deviennent pas une séance, sauf import explicite d'une activité.
- La lentille d'une période sans sport lit la Santé de cette période (dans la fenêtre protégée), et dit « Aucune activité sportive enregistrée ».

### D-11 — Le retour vers l'objet questionné est toujours accessible

**J'accepte la correction MiniMax (#242, `05d982a6`), avec la réserve R-01.** Sortir le bandeau d'origine de l'en-tête paresseux est juste. Mais en mode de navigation défilante (texte agrandi, paysage court, moins de 320 dp), la navigation repart dans l'en-tête et le bandeau peut à nouveau disparaître.
- **R-01** : dans ce mode, le retour reste **épinglé hors de la liste**, sous la forme d'une puce d'une ligne « ← Revenir à … », cible de 48 dp, même `testTag`. Le reste de la navigation peut défiler.
- Vérification : un test de parcours en paysage court à 200 %, avec une longue réponse. Pas de campagne.
- MiniMax l'applique dans son prochain lot ; ce n'est pas bloquant pour la réception du commit actuel.

### Autres points d'expérience
- **Données Santé sans faits sportifs** : couvert par D-10 ; le brief dit « Rien de sportif enregistré » sans reproche.
- **Mes composants candidats** (guides, éléments d'expérience) : Codex les intègre sélectivement à la prochaine convergence s'ils passent la grille §5 ; aucun nouveau travail de conception n'est demandé.
- **Accessibilité, grand texte, mouvement réduit** : la grille §5 s'applique à chaque écran modifié ; aucune campagne générale.

## 7. Lecture des intégrations

| PR | État | Ma lecture |
| --- | --- | --- |
| **#209** convergence | Candidate, brouillon. P5/P6 qualifiés JVM et **émulateur**, pas sur appareil | Base historique. Les garanties P6 (aucun futur écrit) sont conformes. |
| **#241** Outdoor | Candidate. 686/687 hôte, 117 Python, 4 parcours **émulateur**. **Non qualifié sur appareil** | Entièrement technique : délégué. Les problèmes GPS physiques restent ouverts. |
| **#242** MiniMax | Candidate. Commit 1 reçu dans #243 ; commit 2 non reçu. **Pas de natif** | Commit 1 : conforme. Commit 2 : **accepté avec R-01** (D-11). |
| **#243** réception croisée | Candidate qualifiée : 3 129 hôte, 5 parcours **émulateur**, Lint propre | **Doit devenir la base de la prochaine convergence**, plutôt que #209. |
| **#244** GLM | Candidate. CI **en cours**. Pas de natif, pas de Galaxy, pas d'inférence Gemma réelle | Changements invisibles pour la personne (performance, cache, outillage) : **aucun visa requis**. |

**Purement techniques, entièrement délégués à l'intégrateur :** comparaison des deux correctifs `RouteService.kt`, cache disque Windows, outillage, dépendances, fixtures.

**Deux invariants non négociables**, car ils protègent la vérité affichée :
1. **La contre-épreuve Goose Bay et son correctif sont conservés.** #244 doit être reçu **par-dessus #243**, jamais l'inverse. Une date affichée dans le mauvais mois est une donnée fausse.
2. **Un tronçon refusé n'efface jamais les suivants.** Quelle que soit la version de `RouteService.kt` retenue, ce comportement est testé.

**Aucune nouvelle qualification massive n'est demandée** : les preuves de #243 sont réutilisées.

## 8. Trajectoire vers une grosse bêta

**Une seule candidate**, quand les capacités ci-dessous sont terminées. Pas de micro-bêta.

**Obligatoire avant la candidate :**
1. La boucle sportive du §5, de bout en bout.
2. Sauvegarde et restauration fiables, **qualifiées sur l'appareil** (SQLCipher/Keystore).
3. Assistant : aucun plantage, délai borné avec repli, reprise après plusieurs jours.
4. Archive Santé consultable sans gel ; Fil conforme à D-10.
5. Outdoor : enregistrement d'une sortie et suivi d'un itinéraire fonctionnels **sur l'appareil**.
6. Grille §5 sur tous les écrans modifiés depuis la dernière bêta.
7. Aucune régression de P1 à P10.

**Peut rester documenté sans bloquer :** Le Chemin absent ; Samsung Health direct, Strava, cloud IA ; variantes du widget ; mobilité mesurée ; C5.

**Exige un test physique sur le Galaxy :** acquisition GNSS, précision, recentrage, **l'écart d'environ 200 m** (jamais déclaré résolu sans mesure) ; SQLCipher/Keystore et restauration ; latence et mémoire réelles de Gemma sur S21+ ; séance en cours face au Doze et à l'arrêt du processus ; installation par-dessus les données existantes avec la clé historique.

**Exige une décision du propriétaire :** la sortie de la bêta elle-même et sa signature ; SEC-O2 ; le traitement de PHANTOM-02 ; et, si l'écart GPS persiste après mesure, le choix entre retarder Outdoor ou le livrer avec un marqueur de position « précision inconnue ».
