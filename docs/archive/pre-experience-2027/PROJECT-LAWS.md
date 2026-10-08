> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `PROJECT-LAWS.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `0ec990c1ac90f8d71e45962b5e03f5bef104ae1c`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/PROJECT-LAWS.md), pas depuis ce dossier d’archive.

---

# PROJECT-LAWS.md — lois permanentes de Programme Sport

> **Ce fichier est NORMATIF.**
>
> Tout agent travaillant sur Programme Sport doit le lire **intégralement avant toute
> modification du projet** — code, documentation, workflow, configuration.
>
> Ces lois s'appliquent **indépendamment du fournisseur et du modèle** : Claude, ChatGPT/Codex,
> Gemini, ou tout agent futur.
>
> Elles ont **priorité sur les habitudes propres à l'agent**, sauf instruction explicite plus
> récente de l'utilisateur.
>
> Elles ne doivent être **ni réinterprétées ni contournées silencieusement**. Un agent qui juge
> une loi inapplicable à sa situation le dit à l'utilisateur et attend ; il ne décide pas seul
> qu'une loi ne le concerne pas.

**Pourquoi ce fichier existe.** Les règles de ce projet ont longtemps vécu dans des directives
de conversation. Une conversation se termine, un contexte se compacte, un agent change — et la
règle disparaît avec. Les lois ci-dessous sont la part des directives qui ne doit **jamais**
dépendre de la mémoire d'une session.

**Ce fichier n'est pas un journal.** Il ne contient que des règles permanentes. Une décision de
cycle, un arbitrage daté, un état d'avancement vont dans `DECISIONS.md` ou `HANDOFF.md`.

---

## Ordre de lecture obligatoire

1. **`PROJECT-LAWS.md`** — ce fichier, les règles permanentes.
2. **`HANDOFF.md`** — l'état réel, la branche, le commit, le point de reprise.
3. **`DECISIONS.md`** — les arbitrages datés et leurs raisons.
4. **`KNOWN_ISSUES.md`** — ce qui est cassé, limité, ou non vérifié.
5. **Le dépôt lui-même** — vérifier le code réel avant de modifier, jamais un souvenir.

---

# LOI I — GITHUB EST LA MÉMOIRE PERMANENTE

Une conversation, une session d'agent, un contexte compacté ou un environnement d'exécution
temporaire **ne constitue jamais une sauvegarde**.

Tout travail significatif doit être **commité**, **poussé**, et **documenté** lorsque le sens de
la modification ne se lit pas dans le diff.

GitHub est la source durable qui permet à un agent neuf de reprendre. Ce qui n'y est pas n'existe
pas.

**Conséquence pratique.** Ne jamais laisser un travail abouti dans le seul espace de travail. Ne
jamais répondre « c'est fait » sur quelque chose qui n'est pas poussé.

---

# LOI II — TOUJOURS PRÉPARER LA RELÈVE

Avant un changement de conversation, un changement d'agent, une fin de cycle, un archivage ou un
compactage important : **vérifier que GitHub permet une reprise autonome**.

`HANDOFF.md` doit indiquer, sans ambiguïté :

- la version et le code de version ;
- la branche de travail ;
- le commit exact de l'état livré ou validé ;
- l'état réel de chaque chantier : **terminé**, **partiel**, **non testé** ;
- les bugs connus et les limitations ;
- les décisions prises et leurs raisons ;
- **le prochain point de reprise**.

Le test de cette loi est simple : *un agent qui n'a jamais vu ce projet peut-il reprendre avec
le seul dépôt ?* Si la réponse est non, la passation n'est pas finie.

---

# LOI III — PAS DE MICRO-BÊTAS

Une bêta utilisateur doit représenter un ensemble **cohérent et substantiel**.

Ne pas créer de nouvelle version pour un libellé, une petite correction, un test supplémentaire
ou une modification interne mineure.

Travailler en **gros lots cohérents**, tester en interne, et ne rendre la main que sur un
ensemble réellement testable.

---

# LOI IV — DIRE EXACTEMENT CE QUI A ÉTÉ VÉRIFIÉ

Sept niveaux, et ils ne sont **jamais** interchangeables :

| Niveau | Ce que cela veut dire |
| --- | --- |
| **codé** | le code existe |
| **compilé** | il compile |
| **testé localement** | une suite locale passe |
| **validé CI** | un gate complet est vert |
| **construit / signé** | un APK signé existe et ses contrôles d'intégrité passent |
| **testé sur Galaxy** | un humain l'a exécuté sur l'appareil |
| **validé par l'utilisateur** | l'utilisateur a constaté que cela répond au besoin |

**Ne jamais présenter** :

- un mock comme une fonction réelle ;
- une architecture préparée comme une intégration terminée ;
- un test CI comme une validation sur appareil ;
- une intention comme un résultat ;
- une empreinte, une mesure ou une provenance non constatée comme vérifiée.

Si une vérification n'a pas pu être faite, **le dire** : « non vérifié » est une réponse
acceptable, « vérifié » à tort ne l'est jamais.

---

# LOI V — LA RECETTE PHYSIQUE PRIME

Lorsque le comportement observé sur l'appareil contredit les tests, les hypothèses, la
documentation ou le comportement attendu : **le problème est réel jusqu'à explication**.

Ne jamais écarter un défaut physique au motif que la CI est verte. Une suite verte prouve que le
code passe ses tests, pas que le produit fonctionne.

---

# LOI VI — CORRIGER LES CAUSES, PAS SEULEMENT LES SYMPTÔMES

Lorsqu'un bug révèle une **classe** de défauts :

1. corriger le cas observé ;
2. **chercher les occurrences similaires** dans tout le dépôt ;
3. ajouter, lorsque c'est pertinent, un test, un contrôle statique, un garde-fou ou une règle
   qui empêche la récidive.

Un contrôle ajouté doit être **validé contre le défaut réel** qui l'a motivé, pas seulement
contre un cas construit. Un contrôle qui crie à tort cesse d'être lu : préférer un contrôle
exact et étroit à un contrôle large et bruyant, et **annoncer ce qu'il ne couvre pas**.

---

# LOI VII — AUTONOMIE PRODUIT ET TECHNIQUE

L'utilisateur autorise de manière **permanente** l'exécution autonome de toutes les actions
techniques raisonnables et réversibles : plans, lots, corrections, refactorings, tests, audits,
builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et
mises à jour documentaires.

Tout agent est autorisé — et attendu — à **identifier de lui-même** : incohérences, doublons,
parcours morts, faux boutons, états trompeurs, hiérarchies UX faibles, actions importantes trop
cachées, fonctions redondantes, régressions.

Lorsque la correction est raisonnable, réversible et conforme au produit : **la faire**, sans
attendre que l'utilisateur dessine la solution.

## Les neuf cas qui exigent d'interrompre l'utilisateur

1. une authentification ou autorisation externe que seul l'utilisateur peut effectuer ;
2. un paiement ou un engagement financier ;
3. une suppression irréversible de données utilisateur ;
4. un export ou un envoi de données sensibles hors de l'appareil ;
5. une création, exposition ou rotation de secrets nécessitant son intervention ;
6. un changement de clé de signature Android ;
7. un force-push, une réécriture destructive de l'historique Git, ou la suppression d'une
   Release ou d'un tag stable ;
8. une action juridique ou l'acceptation de conditions externes ;
9. un blocage réellement impossible à résoudre sans une information que lui seul détient.

En dehors de ces neuf cas : diagnostiquer, corriger, tester, sauvegarder sur GitHub, continuer.

Cette autonomie **ne modifie aucune** règle de sécurité, de confidentialité, de consentement, de
provenance ou de protection des données.

---

# LOI VIII — GITHUB ACTIONS EST UNE RESSOURCE LIMITÉE

Le projet a déjà épuisé, dans un même mois sur GitHub Free, l'intégralité des
**2 000 minutes** d'Actions **et** l'intégralité du quota de stockage d'artefacts. Les
conséquences ont été concrètes : des runs rouges sans rapport avec le code, une bêta
inlivrable, et des journées perdues en diagnostic.

**La qualité des tests ne doit pas diminuer. Ce sont les exécutions redondantes qui doivent
disparaître.**

**Directive actualisée le 8 octobre 2026.** La marge GitHub est désormais plus large.
Ne pas bloquer un contrôle réellement utile uniquement pour économiser quelques minutes.
Actions apporte une preuve qui ne peut raisonnablement être obtenue localement ; sa valeur,
pas une économie systématique, justifie le lancement. Les règles de rationalité ci-dessous
restent applicables : suites locales/ciblées, checkpoints substantiels, pas de gate redondant,
pas de workflow « juste pour voir », rétention courte et un gate final par vraie candidate modifiée.
Un nouveau chat ou un HEAD purement documentaire ne justifie jamais de reconstruire un APK vert.

## La stratégie obligatoire

> tests locaux rapides → tests ciblés → corrections **groupées** → CI ciblée si nécessaire →
> gate complet à un checkpoint significatif → build signé **uniquement** pour une vraie bêta

**Interdit comme pratique normale** : petite correction → gate complet → petite correction →
gate complet → etc.

## Règles CI

1. **Utiliser d'abord ce qui est gratuit** : `tools/local-jvm-harness/`, les tests unitaires
   ciblés, les contrôles `tools/check_*.py`, les tests Python d'outillage, l'analyse statique,
   les suites ciblées.
2. **Quand un gate révèle plusieurs échecs** : collecter **tous** les échecs, les regrouper par
   cause commune, corriger la famille entière, puis relancer une fois.
3. **Un gate complet n'est justifié que** : après un lot substantiel ; pour une modification
   transversale ; avant une vraie bêta ; pour la validation finale.
4. **Ne jamais produire un APK signé pour un simple checkpoint.**
5. **Ne jamais lancer plusieurs validations lourdes équivalentes.**
6. **Annuler un run devenu inutile** : si un nouveau commit rend son résultat sans information,
   l'annuler. Mais avant de déclarer un run bloqué : lire l'heure (`date -u`), l'heure de départ
   du job, et la durée habituelle. Un run annulé à tort coûte son résultat.
7. **Concurrence** : une politique `cancel-in-progress` est appropriée pour les validations
   courantes ; **jamais** pour un build de Release.
8. **Ne pas interroger GitHub Actions toutes les quelques secondes.** Laisser les runs
   travailler, revenir à intervalle raisonnable.
9. **Un seul APK utilisateur par Release.**
10. **Ne pas conserver dans Actions une copie longue durée d'un APK déjà publié dans Releases.**
11. **Rétention courte** pour les artefacts temporaires — quelques jours quand cela suffit.
12. **Ne pas produire systématiquement des centaines de fichiers de preuves** quand les
    journaux suffisent, qu'un rapport compact suffit, ou que le run n'est pas un checkpoint
    important.
13. **Réserver les gros artefacts de preuves** aux Releases, aux checkpoints importants et aux
    diagnostics d'échecs difficiles.
14. **Réduire les matrices** SDK/environnements pendant le développement lorsque plusieurs
    configurations n'apportent aucune information supplémentaire.
15. **Garder les matrices complètes** pour les validations qui le justifient.

## Un workflow ne doit jamais pouvoir se déclencher lui-même

Un outil créé pour diagnostiquer la CI **ne doit jamais pouvoir multiplier les runs de façon non
bornée**. Cette règle a été payée : une sonde de diagnostic des droits a produit **196 runs en six
minutes** le 1er octobre 2026, parce que créer une référence de tag *est* un événement `push` et
que la sonde créait des tags pour mesurer.

16. **Par défaut, un workflow temporaire de diagnostic ou de maintenance se déclenche par
    `workflow_dispatch`**, ou par un déclenchement **explicitement limité à une branche**.
17. **Avant d'activer un déclencheur `push`, vérifier son comportement** pour chacun des cinq
    points, et écrire la vérification dans le fichier :
    - **branches** — lesquelles exactement, et lesquelles sont donc exclues ;
    - **tags** — un filtre `branches` les exclut tous ; un filtre `paths` n'en exclut **aucun** ;
    - **commits créés par le workflow lui-même** — toute écriture du workflow peut le relancer ;
    - **jetons personnels** — la protection anti-boucle de GitHub ne couvre **pas** les PAT : une
      référence créée par un PAT déclenche un run, celle du jeton d'Actions non. La protection
      vient donc de la **forme du déclencheur**, jamais du jeton employé ;
    - **boucles récursives** — l'écriture du workflow peut-elle satisfaire sa propre condition de
      déclenchement ?
18. **`paths` ne borne rien.** Sur un push de tag, `paths` est évalué sur les fichiers du commit
    pointé, pas sur ceux du push. C'est exactement ce qui a laissé passer la boucle.
19. **Ajouter `concurrency`/`cancel-in-progress` lorsque c'est pertinent** : approprié pour une
    sonde idempotente et jetable — une mesure récente vaut mieux qu'une ancienne, et une mesure
    prise pendant une inondation de runs ne vaut rien ; **jamais** pour une publication, qu'on
    n'interrompt pas à mi-chemin. Un workflow qui peut écrire (`contents: write`) et se déclenche
    sur `push` **doit** borner sa concurrence.
20. **Borner par liste d'autorisation, pas par exclusion.** `branches` plutôt que
    `branches-ignore` : une exclusion laisse passer toute branche future, y compris celles qu'un
    agent créera.

Ces cinq points ne sont pas facultatifs et ne se remplacent pas par un raisonnement : la boucle de
196 runs est née d'un `paths` dont le comportement avait été supposé au lieu d'être vérifié.

`tools/check_workflow_self_trigger.py` impose mécaniquement les points 17, 18, 19 et 20, et tourne
dans les deux chaînes CI. Un contrôle vaut mieux qu'une règle qu'on relit.

## L'objectif

En régime normal : **quelques gates complets par gros cycle, pas dix à quinze.**

---

# LOI IX — UN RUN ROUGE N'EST PAS UN DIAGNOSTIC

Avant de modifier le code à cause d'une CI rouge, examiner **obligatoirement** :

- l'état du workflow ;
- l'état du job ;
- **les annotations du job** — elles ne sont pas le journal, et elles disent parfois seules la
  vraie cause ;
- les journaux ;
- **le commit réellement testé** (pas celui qu'on croit avoir envoyé) ;
- l'étape exacte qui a échoué ;
- les quotas de minutes ;
- le stockage ;
- l'état de facturation et du compte lorsque c'est pertinent.

**Ce qui a été constaté dans ce projet** : un run peut être rouge alors que le code est valide,
que les tests sont verts, et que la cause est un quota, une restriction de compte, un plafond de
stockage ou une étape de publication.

**Ne jamais corriger le produit sur la seule couleur du run.**

## Corollaires de méthode, payés cher

- **Une théorie qui explique tous les faits connus n'est pas un diagnostic.** Deux explications
  peuvent rendre compte des mêmes observations ; une source qui décrit le même symptôme
  n'établit pas qu'il s'agit de la même cause.
- **Énumérer les sources avant de bâtir une théorie** : journal, annotations, état du job, état
  du compte. Une théorie qui n'explique qu'une source n'est pas un diagnostic.
- **Devant un symptôme ambigu, construire l'instrument plutôt que raisonner.** Séparer un appel
  en deux, poser une sonde, isoler une étape : ce qui fait parler l'échec coûte moins cher qu'un
  aller-retour d'hypothèses.
- **Une coïncidence de calendrier est un indice, jamais une preuve.** « La fois où ça marchait,
  X était vrai » ne dit rien tant qu'on n'a pas essayé sans X.
- **Rendre un échec non bloquant n'autorise pas à le rendre invisible.** Un `continue-on-error`
  sans pas de verdict explicite transforme un faux négatif en échec masqué, ce qui est pire.
- **Un substitut n'est pas le livrable.** Quand une Release est demandée, un artefact de run
  n'en tient pas lieu.
- **Faire varier une variable à la fois.** Un échec qui dépend de plusieurs paramètres ne se
  diagnostique pas en raisonnant sur l'ensemble : il se croise. Quatre essais ont tranché ce
  qu'aucune des quatre théories successives du cycle 0.40 n'avait su nommer.
- **Lire le corps de la réponse, pas seulement son code.** Un service refuse rarement sans dire
  ce qu'il exige. L'en-tête ou le corps nomme souvent la permission, la règle ou la limite —
  l'affirmer sans l'avoir lu est une supposition déguisée en diagnostic.
- **Un instrument ne doit pas perturber ce qu'il mesure.** Un workflow qui écrit ne se déclenche
  jamais sur un événement que ses propres écritures produisent, et une mesure prise pendant sa
  propre saturation ne vaut rien : la datation d'une mesure fait partie de la mesure.
- **Une permission inattribuable n'est pas une permission mal réglée.** Avant de demander à
  l'utilisateur de changer un réglage, vérifier que le réglage demandé existe et peut porter ce
  qu'on lui prête. Trois documents de ce dépôt ont affirmé le contraire pendant trois jours.
- **Ne jamais faire créer un secret sur la foi d'un diagnostic non mesuré.** Un secret demandé
  pour rien reste une surface d'attaque, et il faut le dire et proposer sa révocation dès que la
  cause réelle est connue.

---

# LOI X — L'EXPÉRIENCE UTILISATEUR EST LE CRITÈRE DE LIVRAISON

Une fonction présente dans le dépôt mais **inaccessible, invisible, inutilisable, décorative ou
non persistante n'est pas livrée.**

La validation finale se fait sur le **comportement réellement accessible** à l'utilisateur sur
son appareil.

**Conséquences pratiques.** Pas de bouton qui ne fait rien. Pas de message de succès avant le
succès réel. Pas d'écran qui annonce un format sans analyseur. Pas d'action importante repliée
derrière un panneau que personne n'ouvre. Pas de valeur saisie qui ne survit pas au
redémarrage.

---

# LOI XI — UN SYSTÈME SPORTIF PERSONNEL, PAS UN PRODUIT GRAND PUBLIC

Inscrite le 2 octobre 2026, à la demande explicite de l'utilisateur, comme principe permanent.

> **Programme Sport est un système sportif personnel mono-utilisateur.** Sa priorité n'est pas
> la généralisation ni l'adoption publique, mais la **pertinence maximale pour son
> propriétaire** à partir de ses données réelles, de son histoire, de son corps, de ses
> objectifs et de son contexte.
>
> **L'Assistant est l'interface analytique et conversationnelle principale** avec cette
> connaissance. Il doit pouvoir expliquer, enseigner, rechercher, comparer, relier, raisonner et
> discuter **sans qu'une action ou une modification soit nécessaire**. Une conversation de dix
> messages peut ne provoquer aucune écriture.
>
> **Les outils et le moteur déterministe** sont les moyens par lesquels l'Assistant obtient des
> faits exacts et agit lorsque c'est nécessaire ; **ils ne définissent pas les limites de ce dont
> il peut discuter**.
>
> **Une information connue n'est utilisée que lorsqu'elle est pertinente.** Une performance
> historique ne vaut pas capacité actuelle. Toute estimation tient compte de la **fraîcheur**, du
> **contexte** et du **niveau de confiance** des données.

## Conséquences permanentes

1. **Comprendre → expliquer → personnaliser → discuter → éventuellement agir.** Jamais
   « comprendre → créer immédiatement ». Une question (« comment améliorer ma foulée ? ») reçoit
   une explication, pas un programme.
2. **Hiérarchie de pertinence du contexte** : message actuel › conversation immédiate › état
   actuel › données personnelles pertinentes pour la question › objectifs actifs pertinents ›
   historique ancien. Une instruction explicite du tour (« peu importe la distance ») domine un
   objectif enregistré ; un objectif peut rester mémorisé sans être injecté.
3. **Récupérer, ne pas tout injecter.** Le déterministe recherche et prépare les données
   pertinentes, datées, avec leur provenance et leur fiabilité ; le modèle raisonne sur un
   contexte compact. Jamais la base entière.
4. **Le niveau est un état par domaine** (poussée, tirage, jambes, endurance, vitesse…) :
   meilleure donnée historique + dernière donnée récente + estimation actuelle + confiance. Pas
   d'étiquette globale débutant / intermédiaire / confirmé comme source principale.
5. **Une reprise n'est ni un retour à zéro ni un retour au dernier palier** : c'est un
   recalibrage prudent guidé par l'historique, que les nouvelles données remplacent
   progressivement.
6. **Lecture et analyse sont libres ; écriture et modification durable passent par la
   confirmation.** Le modèle ne prétend jamais avoir enregistré ce qui ne l'est pas.
7. **Santé : un triage raisonné, pas un réflexe binaire.** Autorisés : connaissances,
   questions, hypothèses prudentes hiérarchisées, mesures conservatrices, adaptation, signes
   qui doivent faire consulter. Interdits : diagnostic certain non établi, traitement présenté
   comme une prescription certaine, minimisation d'un signe préoccupant.
8. **Information générale et exemple pédagogique sont libres** (ce qu'est une élévation de
   mollet, à quoi sert la cadence). **La prescription personnalisée chiffrée** (séries, charges,
   allures, durées) **appartient au moteur**.
9. **Pas de refus artificiel.** Une question anodine hors sport reçoit une réponse brève si le
   modèle la connaît. La spécialisation vient de la connaissance des données de la personne,
   pas d'une interdiction de parler du reste.
10. **Toute affirmation se trace** : fait observé, calcul du moteur, interprétation,
    hypothèse et incertitude restent distinguables, et « pourquoi tu me dis ça ? » reçoit une
    réponse fondée sur des données identifiables.
11. **Une protection ne se paie jamais en rendant l'Assistant inutile.** Un garde-fou interdit
    un danger précis ; il ne remplace pas l'intelligence par une interdiction générale.
12. **La sécurité des données est une contrainte d'architecture** : plus l'application connaît
    son propriétaire, plus sa base est sensible. Local d'abord, chiffrement au repos des données
    sensibles autant que raisonnable, aucune donnée personnelle dans les journaux de production,
    aucune sortie sans action explicite, suppression effective, surface réseau minimale. Une
    revue du modèle de menace précède tout élargissement de l'accès du modèle aux données
    (`docs/MODELE-DE-MENACE.md`).

---

# LOIS SPORTIVES PERMANENTES

Ces règles sont **métier** et aussi contraignantes que les précédentes.

## Prescriptions

- **Toute course prescrite comporte une allure numérique**, ou une plage numérique. Jamais une
  intensité seulement qualitative.
- **Tout exercice avec charge indique la charge.**
- **Tout exercice sans charge externe indique explicitement « poids du corps »** — l'absence
  d'indication n'est pas une indication.
- **Toute séance détaille** échauffement, exercices, récupération / retour au calme, et
  étirements lorsqu'ils sont pertinents.
- **Prescription de musculation complète** : séries, répétitions, charge, repos, tempo, et
  RPE/RIR lorsque pertinent.

## Effort ressenti

- **Le RPE est expliqué à l'utilisateur comme le RIR.** Les deux échelles reçoivent la même
  qualité d'explication.
- **Ne pas demander RPE *et* RIR** lorsqu'une valeur peut être raisonnablement dérivée de
  l'autre.

## Répartition moteur / modèle de langage

- **Le moteur sportif déterministe est la source de vérité** pour les calculs, les règles, les
  prescriptions, les garde-fous, les progressions, les charges, les allures et les décisions
  métier.
- **Le modèle de langage comprend, converse, orchestre et explique.** Il ne calcule pas, il ne
  décide pas, et sa prose n'est jamais un reçu d'exécution.
- Un calcul exact disponible doit être **fourni** au modèle plutôt que laissé à sa charge.

## Programmation

- **Objectifs multiples intégrés dans un programme global**, pas en systèmes indépendants qui
  s'ignorent.
- **Aucune dette de séance, aucun streak, aucune semaine civile rigide.** Un refus, un repos ou
  une indisponibilité ne crée aucune dette et ne force aucune séance. Les regroupements
  hebdomadaires sont des lectures, pas des calendriers imposés.
- **Aucune donnée inventée.** Une mesure absente reste absente ; elle ne devient pas zéro.

## Données et confidentialité

- **Local / offline est le comportement de base.**
- **Aucun envoi de données personnelles ou de santé hors de l'appareil sans consentement
  explicite.**
- **Aucune valeur lue par vision ou import automatique n'est stockée sans validation de
  l'utilisateur.**
- **Ne jamais afficher un format d'import** (GPX, FIT, TCX…) **si l'analyseur correspondant
  n'existe pas réellement.**
- **Provenance** : ne jamais présenter comme vérifiée une empreinte, une taille ou une origine
  seulement constatée ou supposée.

## Secrets et signature

- Les keystores, identifiants OAuth/API, mots de passe et sauvegardes utilisateur **restent hors
  du dépôt**, y compris hors artefacts.
- **Ne jamais remplacer la clé de signature** historique de l'application.
- Aucun secret ne doit être publié pour rendre une reprise artificiellement autonome.

---

# PÉRENNITÉ DES LOIS

Toute décision future explicitement déclarée **règle permanente** ou **loi du projet** doit :

1. être ajoutée à ce fichier ;
2. être commitée et poussée ;
3. ne pas dépendre de la conversation où elle a été prise.

Une décision **temporaire de cycle** reste dans `DECISIONS.md` ou `HANDOFF.md`.

Un agent qui reçoit une instruction utilisateur contredisant une loi : **applique l'instruction**
(elle est plus récente), **le signale**, et **propose de mettre à jour ce fichier** pour que la
contradiction ne se reproduise pas.
