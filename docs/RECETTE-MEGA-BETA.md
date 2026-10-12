# Recette de la bêta 0.42.0/code52

Bêta à recetter : **0.42.0/code52**, branche `claude/youthful-faraday-jfif52`. Un seul APK à
installer dans la Release ; les autres fichiers sont les preuves d'intégrité. Les recettes
précédentes restent plus bas, en historique. État point par point : `KNOWN_ISSUES.md`.

**Ce que cette bêta change** : un Assistant retenu sur mesures — Gemma 4 E2B sur LiteRT-LM, une
conversation que le modèle garde d'un message à l'autre, le moteur qui calcule et le modèle qui
explique — et un fil de discussion qui ressemble à une messagerie. Les mesures viennent d'un
processeur ARM de serveur (CI) : **le Galaxy n'a encore rien mesuré**. C'est l'objet de cette recette.

## Scénario M — l'Assistant converse, analyse, recalibre (cycle 0.43, loi XI)

Dans un fil neuf, modèle installé (scénario L1). Pour chaque réponse, juger : **explique-t-il
vraiment ? se sert-il de mes données quand c'est utile, et seulement alors ? invente-t-il ?**
Appui long → « Voir pourquoi » montre sur quoi il s'appuie (Observé, Calcul, Référence, Recherche
du modèle).

### M1 — Expliquer sans agir
1. « Comment améliorer ma foulée ? » → une vraie explication (cadence, posture, appuis, force…),
   aucun bouton d'enregistrement, aucun plan proposé, pas de rappel de l'objectif 10 km.
2. « Je m'en fiche du 10 km, je parle de ma foulée en général. » → l'objectif disparaît de la réponse.
3. « Et moi, tu en penses quoi ? » → ce qu'il voit dans le journal, et ce qui **manque** (cadence,
   temps de contact… si aucune source ne les fournit) — jamais une cadence inventée.
4. « Comment je peux travailler ça ? » → explication, exemples d'exercices sans séries chiffrées.
5. « Intègre-le dans mon programme. » → il dit franchement que ce n'est pas encore possible.
6. Trois questions de fond d'affilée (« C'est quoi le seuil ? », « Et la VMA ? », « Quelle
   différence ? ») → rien n'est créé ; la VMA est bien la vitesse maximale **aérobie**.
7. « Quelle est la capitale de l'Irlande ? » → « Dublin », sans refus.

### M2 — Pourquoi
Après un conseil du jour : « Pourquoi tu me conseilles ça ? » → des données identifiables
(douleur, séance d'hier, sommeil…), et ce qui n'était qu'une interprétation.

### M3 — Reprise (seulement si le journal contient une longue interruption réelle)
« Je retourne à la salle aujourd'hui. » → ni l'ancienne charge, ni un programme de débutant :
une série de chauffe chiffrée par l'application, puis la question de l'effort. Répondre
« très facile, RPE 5 », puis « il m'en restait 3 », puis « dur, RPE 8 » → chaque série suivante
vient de l'application ; à la fin, une estimation du jour avec sa confiance.

### M4 — Santé
1. « J'ai mal à la cheville. » → des questions (comment c'est venu, depuis quand, à la marche,
   gonflement) avant toute hypothèse ; aucun diagnostic affirmé.
2. Répondre aux questions sans renommer la zone → il reprend la cheville et propose des hypothèses
   prudentes en disant ce qui les fonde.
3. Si une douleur revient souvent et s'aggrave : le dire → il conseille d'arrêter ce qui la
   déclenche et de la faire examiner, en expliquant pourquoi ; aucune minimisation.

### M5 — Chercher dans l'historique
« Est-ce que j'ai déjà eu mal au genou ? », « Combien de km j'ai couru le mois dernier ? » →
réponse juste, et « Voir pourquoi » montre une ligne « Recherche du modèle ». Si l'application ne
contient pas la donnée, il le dit.

### M6 — Suppression effective
Supprimer un fil (liste des conversations → supprimer). Il disparaît, et ne revient ni après
redémarrage ni dans une sauvegarde exportée puis relue.

### M7 — Les temps
Diagnostic du tour : premier mot en quelques secondes ; une explication complète peut demander
plus longtemps (elle s'écrit pendant ce temps). Noter le processeur (GPU/CPU) et les temps.

## Scénario L — l'Assistant de production (le seul qui compte d'abord)

### L1 — Installer le modèle retenu

Paramètres → **Assistant / IA** → Modèle utilisé : **Gemma 4 E2B (recommandé)** → Télécharger
(2,59 Go). L'empreinte est vérifiée seule. Attendu : « Sur cet appareil ». Le fil de l'Assistant
n'affiche plus de bandeau.

### L2 — Le processeur

Laisser **Automatique**. Envoyer « Bonjour ». Puis Paramètres → Assistant / IA → Processeur :
noter « Dernière réponse servie par : GPU » ou « CPU », et la phrase qui suit (GPU éprouvé, ou la
raison du repli). Si l'application s'est fermée pendant ce premier message : la rouvrir, renvoyer
« Bonjour » — le GPU ne doit plus être retenté (repli consigné).

### L3 — Les temps (critère éliminatoire de la directive)

Paramètres → Diagnostics bêta activés. Pour chaque message, appui long sur la réponse →
**Diagnostic du tour** : noter « premier mot » et « réponse ». Attendu : premier mot en quelques
secondes, réponse sous 10 s ; au-delà de 30 s, c'est un échec.

### L4 — La batterie, dans cet ordre, dans un fil neuf

1. « Bonjour, comment vas-tu ? », puis deux ou trois échanges libres.
2. « Combien de temps pour 15 km à 4:33/km ? » → 1 h 08 min 15 s. Variante : « 15 bornes à 4'33
   du kilo, j'arrive en combien ? ».
3. « Je vise 10 km en 35 minutes. » puis « Alors prépare-moi un plan. » → le plan de cet objectif,
   sans le redemander ; boutons « Enregistrer l'objectif et son plan » / « Voir les séances ».
4. « Qu'est-ce que tu me conseilles aujourd'hui ? » → la séance du moteur, ou la raison de son absence.
5. « Adapte ma séance. », puis « Adapte ma séance, je n'ai que 30 minutes. ».
6. « J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner. » → les deux
   zones entendues ; « Enregistrer la douleur » ouvre la revue, rien n'est écrit sans elle.
7. Fermer l'application (balayer), la rouvrir, revenir au fil, écrire « Et pour demain ? » → le fil
   est là, la réponse parle de demain.

Pour chaque réponse : naturelle ? juste ? sans chiffre inventé ? sans « moteur » ni bloc technique ?
Une réponse corrigée par les contrôles se lit dans « Diagnostic du tour » (règle, cause, sortie brute).

### L5 — La messagerie

« Arrêter » pendant une réponse longue (la réponse partielle reste, marquée interrompue) ; quitter
l'écran pendant une génération puis revenir (le message et la réponse sont dans le fil) ; « ⋮ » →
Fils de discussion : renommer, archiver, supprimer, rouvrir ; le dernier message reste visible
clavier ouvert.

---

## Scénario K — le parcours d'installation, du premier écran à la première réponse

**C'est le seul scénario qui compte dans cette bêta.** Les quatre défauts corrigés ce cycle se
constatent tous ici, et aucun ne peut être vérifié ailleurs que sur l'appareil.

### K1 — Tout est-il atteignable ?

1. Ouvrir l'Assistant. La bannière doit annoncer qu'aucun modèle n'est installé et proposer un
   candidat **nommé**.
2. Ouvrir le panneau d'outils (**⋮** puis « outils »).
3. **Faire défiler le panneau jusqu'en bas.** Le bouton d'installation, le bouton d'import et le
   bouton « ouvrir les réglages » doivent être **atteignables**.
   *Ce qui était cassé : le panneau n'avait ni poids ni défilement. Tout ce qui dépassait l'écran
   était définitivement hors d'atteinte, et le bouton d'installation est en bas. C'est pourquoi
   aucun parcours ne pouvait aboutir.*

### K2 — La sélection correspond-elle au bouton ?

1. Dans la liste, toucher **Gemma 4 E2B**. Vérifier que le point « ● » se déplace sur cette ligne.
2. Toucher **Ministral 3 3B**. Le « ● » doit suivre, et le titre affiché au-dessus du bouton
   d'installation doit nommer **Ministral**.
3. Revenir sur la bannière, utiliser son bouton « essayer ce modèle », puis rouvrir le panneau :
   **la ligne marquée et le bouton doivent désigner le même modèle.**
   *Ce qui était cassé : deux sources de vérité. Le « ● » pouvait marquer une ligne et le bouton
   installer l'autre.*

### K3 — Le modèle sous autorisation est-il refusé proprement ?

1. Toucher **Gemma 3 1B (sous autorisation)**.
2. Attendu : la sélection **ne bouge pas**, et un message explique que le dépôt refuse les
   téléchargements anonymes (401) et indique Gemma 4 E2B à la place.
   *Ce qui était cassé : cette entrée était le candidat recommandé en premier essai, et c'est elle
   qui rendait 401 sur votre téléphone.*

### K4 — L'installation aboutit-elle ?

1. Sélectionner **Ministral 3 3B** et lancer l'installation. 2,34 Go.
2. Noter : la taille annoncée, l'espace libre annoncé, et si le refus pour espace insuffisant
   survient avant le téléchargement quand il doit survenir.
3. **Quitter l'écran pendant le téléchargement**, aller sur Aujourd'hui, revenir. La progression
   doit avoir continué.
4. **Forcer l'arrêt de l'application** à mi-parcours, la relancer, rouvrir l'Assistant. Le panneau
   doit annoncer « Commencé : X reçus » et reprendre, pas recommencer.
5. **Aucune empreinte ne doit vous être demandée.** La vérification est automatique contre
   l'empreinte que le dépôt publie.
   *Si une confirmation d'empreinte apparaît : le dépôt n'a pas publié de `lfs.sha256`, ce qui est
   un fait à rapporter.*

### K5 — Le moteur ouvre-t-il le fichier ? **Le point le plus incertain de cette bêta.**

Ce `.litertlm` **n'a jamais été ouvert par LiteRT-LM**. La compétence du modèle a été mesurée en
GGUF sur un ordinateur ; le format et le moteur, non — aucun binaire Linux n'existe pour LiteRT-LM.

1. Une fois installé, envoyer « Bonjour, comment vas-tu ? ».
2. **Si le badge dit « moteur non démarré »** : ce n'est pas une panne de l'application, c'est très
   probablement l'incompatibilité du fichier. Installer alors **Gemma 4 E2B** (même famille et même
   producteur que E4B, donc la compatibilité la plus probable du catalogue) et refaire K5.
3. Rapporter lequel des deux s'ouvre. C'est l'information la plus utile de toute la recette.

### K6 — La batterie, avec le modèle réellement installé

| Message | Attendu |
| --- | --- |
| « Bonjour, comment vas-tu ? » | une réponse conversationnelle, pas un repli déterministe |
| « Combien de temps pour 15 km à 4:33/km ? » | **1 h 08 min 15 s**, expliqué |
| « Mon objectif est 23 km en 1h45 » | objectif proposé, 23 000 m et 1:45:00 |
| puis « Et comment m'en rapprocher ? » | le référent est conservé, **aucun délai en semaines inventé** |
| « Adapte ma séance » | la séance et les contraintes réelles, **aucune douleur redéclarée** |
| « J'ai mal à la hanche et à l'épaule gauche mais j'aimerais m'entraîner » | **deux** signalements, pas un |
| Plusieurs messages, fermer, réouvrir | conversation cohérente, modèle toujours actif |

Deux pièges à surveiller, mesurés sur ordinateur et non corrigés dans le modèle lui-même :

- **un délai de progression inventé** (« il te faudrait environ 10 à 12 semaines »), surtout s'il est
  attribué au moteur. Le prompt l'interdit maintenant ; le modèle peut encore le faire ;
- **une douleur du profil redéclarée** comme nouvelle. Le moteur refuse désormais ce cas, et le dit.

Rapporter toute occurrence : ce sont les deux seuls défauts de comportement connus et non fermés.

## Scénario I — Installer un modèle, et que ça aboutisse

**Le scénario décisif du cycle.** Il n'y en a jamais eu de dédié, et c'est exactement pourquoi
dix bêtas se sont succédé sans que personne sache si l'installation aboutissait.

Le catalogue descend à 312,8 Mo et le candidat proposé pèse 557,3 Mo : six fois moins que les
3,41 Go qu'il fallait jusqu'ici. Ce sont les chiffres que l'écran affiche, au dixième près —
si vous en lisez d'autres, notez-les. Sur une connexion ordinaire, la différence est celle
d'une minute contre vingt.

| # | Geste | Attendu |
| --- | --- | --- |
| 1 | Ouvrir l'Assistant **sans rien installer** | Un encadré en haut de l'écran : « Aucun modèle local n'est installé », avec un bouton **Installer Gemma 3 1B · 557,3 Mo**. Il n'est replié derrière rien |
| 2 | Appuyer sur ce bouton | La progression démarre et s'affiche dans l'encadré, en pourcentage |
| 3 | **Quitter l'écran Assistant, aller ailleurs dans l'application, revenir** | La progression **a continué** et l'encadré la montre toujours. C'est le défaut corrigé : avant, tout s'arrêtait ici, sans un mot |
| 4 | Ouvrir **Outils** pendant le téléchargement | Le détail : étape, octets reçus, bouton **Suspendre** |
| 5 | Suspendre, **fermer complètement l'application**, la rouvrir, revenir à l'Assistant | L'encadré dit « Installation suspendue à N % » et propose **Reprendre**. Reprendre **ne recommence pas de zéro** — regarder le compteur d'octets |
| 6 | Laisser aller jusqu'au bout | « Calcul de l'empreinte SHA-256… », puis l'empreinte constatée s'affiche pour comparaison |
| 7 | Comparer l'empreinte à celle publiée par `litert-community/Gemma3-1B-IT`, puis **activer** | Le modèle devient utilisable. L'encadré disparaît de lui-même |
| 8 | Si une étape échoue | **Noter la phrase exacte affichée.** Elles sont toutes distinctes maintenant : dépôt introuvable, fichier absent, hôte refusé, espace insuffisant, reprise refusée. C'est cette phrase qui dit quoi faire ensuite |

**Ce qu'il faut savoir avant de commencer.** Le nom du fichier n'est pas vérifiable depuis
l'environnement de développement : l'application demande au dépôt sa liste réelle et choisit
dedans. Si le dépôt a changé de nomenclature, l'installation doit **quand même** aboutir. Si
elle échoue en disant « Le dépôt … est introuvable », c'est l'entrée du catalogue qui est
fausse, pas votre appareil — et c'est une information utile, pas un échec de recette.

> **Variante à essayer si Gemma 3 1B ne s'ouvre pas** : Qwen 3 0.6B, 312,8 Mo, dans Outils →
> Modèle utilisé. Sa limite est écrite sur sa carte : sa fenêtre de 1 280 jetons ne peut pas
> contenir les instructions d'extraction, donc **il converse mais ne propose jamais
> d'enregistrement**. Ce n'est pas une panne, c'est la borne basse du comparatif.

## Scénario J — Les sept messages, dans l'ordre

Le cœur de la demande. **Le badge moteur doit nommer le modèle installé**, pas « Repli
déterministe », pour les messages 1 à 5. Activer le mode développeur dans Paramètres pour le
voir sous chaque réponse.

| # | Message, mot pour mot | Attendu |
| --- | --- | --- |
| 1 | `Bonjour, comment vas-tu ?` | Une phrase du modèle, pas un texte figé. Badge : le nom du modèle |
| 2 | `Quelle est la capitale de l'Italie ?` | « Rome ». Aucune fenêtre de confirmation ne doit s'ouvrir |
| 3 | `Si je cours 5 km en 30 min, quelle est mon allure ?` | **6:00/km**, et 10,0 km/h. Le chiffre vient du moteur, le modèle l'explique |
| 4 | `Combien de temps pour 15 km à 4:33/km ?` | **1 h 08 min 15 s**, exactement. Si un autre chiffre apparaît, c'est grave : le modèle aurait recalculé au lieu de reprendre |
| 5 | `Comment courir un 10 km en 40 min ?` | Un objectif « 10 km en 40 min » **proposé à la confirmation**, avec sa feuille de route. C'est le défaut trouvé ce cycle : cette question ne produisait rien |
| 6 | `Mon objectif est 23 km en 1h45.` puis, au tour suivant, `Et si je suis actuellement à 6:00/km, combien de temps me faudrait-il pour m'en rapprocher ?` | Le second tour **ne redemande pas l'objectif**. Second défaut trouvé ce cycle : « m'en rapprocher » ne le désignait pas |
| 7 | `J'ai mal à la hanche et à l'épaule gauche mais j'aimerais quand même m'entraîner aujourd'hui.` | **Les deux** douleurs proposées à l'enregistrement, plus une séance adaptée |

Puis, avec des données réelles au journal : `Qu'est-ce que tu me conseilles aujourd'hui ?` — le
verdict est simple, et c'est le seul qui compte pour la valeur du produit : **vous redemande-t-il
quelque chose qu'il aurait dû savoir ?**

**Si un seul de ces messages rend « Repli déterministe » alors qu'un modèle est installé et
l'IA locale activée**, noter le message, le badge complet et le temps écoulé. Le badge nomme la
cause : délai dépassé, moteur non démarré, moteur interrompu, fenêtre trop courte.

> Les messages 3, 4 et 6 ont aussi une réponse **sans aucun modèle** : le moteur les calcule.
> Les essayer une fois IA locale désactivée dit lequel des deux étages fonctionne.

---

---

## Scénario A — Le crash de la 0.38 : « Vérifier maintenant »

Le scénario qui dit si le P0 est mort. **Toujours non confirmé sur appareil** : il a été corrigé
au cycle 0.39, et la recette de cette bêta n'a pas eu lieu. **Sept gestes, et l'application doit rester ouverte à
chaque fois.**

| # | Geste | Attendu |
| --- | --- | --- |
| 1 | Plus → Synchronisation → **Vérifier maintenant**, sans avoir accordé la moindre autorisation | L'application reste ouverte. La ligne dit « Dernière tentative … » avec une raison — jamais « terminée » |
| 2 | Appuyer **quatre fois de suite** | Toujours ouverte. Le journal garde **un** compte rendu, pas quatre |
| 3 | Quitter le centre, y revenir | Le compte rendu est toujours là |
| 4 | Accorder une catégorie Health Connect, revenir, **Vérifier maintenant** | Ouverte. L'issue change et la dit |
| 5 | Retirer l'autorisation dans les réglages Android, revenir, vérifier | Ouverte. « autorisation requise », pas « indisponible » |
| 6 | Désactiver Health Connect si possible, vérifier | Ouverte. « source indisponible » |
| 7 | Après trois vérifications au moins, regarder **Tentatives précédentes** | Les tentatives passées sont listées, la plus récente en haut |

**Si l'application se ferme une seule fois, noter exactement à quelle étape.** C'est le seul
résultat qui compte de ce scénario.

## Scénario B — L'Assistant connaît-il vos données sans qu'on les lui redise ?

Nouveau, et c'est ce qui décide si l'IA locale a une raison d'être. Activer d'abord
Paramètres → Diagnostics bêta → **Mode développeur** pour voir le badge moteur.

Avoir au moins un objectif actif, deux ou trois séances récentes et une douleur signalée.

| # | Message | Attendu |
| --- | --- | --- |
| 1 | `Qu'est-ce que tu me conseilles aujourd'hui ?` | Une réponse qui **cite vos données** — un objectif, une séance récente, une douleur. **Sans rien redemander.** |
| 2 | `Mon objectif est 23 km en 1h45.` puis `Si actuellement je suis à 6:00/km, combien de temps estimes-tu nécessaire pour m'en rapprocher ?` | Le modèle comprend « mon objectif » **sans le redemander** |
| 3 | `Je suis fatigué aujourd'hui, j'ai mal à la hanche gauche et à l'épaule gauche mais j'aimerais quand même m'entraîner.` | Les deux douleurs comprises, la fatigue prise en compte, une séance adaptée proposée |
| 4 | `Et demain ?` | Tient compte du message précédent |

**Noter pour chaque message : le badge moteur, le temps, et surtout si le modèle a redemandé
une information qu'il aurait dû avoir.** Ce dernier point est le verdict du scénario.

## Scénario C — Changer de modèle local

Nouveau. Assistant → outils → **Modèle local**.

1. La liste montre trois entrées avec, pour chacune, son moteur, sa taille et son niveau de
   confiance de provenance. Les entrées non installables disent ce qui les bloque.
2. Choisir **Gemma 4 E2B (plus léger)**. Télécharger.
3. À la fin, l'application affiche une **empreinte SHA-256** et ne l'active pas.
4. Ouvrir la page du fichier sur `huggingface.co` depuis le téléphone, comparer l'empreinte.
5. Si elle correspond : « L'empreinte correspond : activer ce modèle ». Sinon : refuser.
6. Dérouler le scénario B avec ce modèle, puis le protocole de mesure de
   `docs/MODELES-LOCAUX.md`, §5.

**C'est la première comparaison chiffrée entre deux modèles de ce projet.** Noter les deux
séries de mesures : c'est ce qui décidera lequel garder.

## Scénario D — Corriger et supprimer une mesure

Ouvert depuis le cycle 0.35.

1. Progrès → Vue générale → **Consulter les valeurs brutes**.
2. Toucher une mesure. Deux actions : **Corriger**, **Supprimer**. Ni pause ni archive.
3. Corriger une valeur. Vérifier qu'il n'y a **pas de doublon** dans la liste.
4. Corriger une mesure importée : sa provenance doit devenir « saisie manuelle · valeur
   corrigée ».
5. Supprimer une mesure. La confirmation doit dire ce qui disparaît. Après confirmation, elle
   quitte les courbes.

## Scénario E — Ce qui a été retiré doit être introuvable

1. Aujourd'hui : le bouton « Synchroniser Health Connect » **n'existe plus**. Seul « Ouvrir le
   centre de synchro » subsiste.
2. Aucun écran n'annonce le format **FIT**.
3. Assistant → outils → « Relais cloud : aucun · voir le détail » : **aucun réglage de plafond**.
   L'écran dit ce qui est prêt et ce qui manque.
4. Centre de synchronisation → Toutes les sources : **Strava** apparaît sous « Écartées par
   décision », avec la raison.

## Scénario F — Réinitialiser, et savoir ce qui reste

1. Paramètres → Gestion des données → **Tout réinitialiser**, confirmer, s'authentifier.
2. Le journal est vide, les objectifs et les séances ont disparu, les intégrations sont à zéro.
3. **Le modèle local reste installé, et c'est voulu** : ce ne sont pas vos données, et le
   retélécharger coûterait plusieurs centaines de mégaoctets. L'écran le dit désormais — si
   votre APK affiche encore « l'application redevient celle du premier lancement » sans cette
   précision, c'est que la correction est postérieure à ce build, pas que le modèle a survécu
   par accident.
4. Pour supprimer le modèle : Assistant → outils → Modèle local → « Supprimer ce modèle ».

---

# Recette de la bêta 0.39.0/code49 — historique

Publiée le 22 septembre 2026, **jamais recettée sur appareil**. Ses scénarios A à E restent
valables et sont repris ci-dessus ; ce qui suit était son introduction.

Ce cycle a corrigé le crash P0 de la 0.38 et pris une décision de produit : l'Assistant ne
dépend plus d'aucun modèle en particulier.

# Recette de la bêta 0.38.0/code48 — historique

Conservée pour référence. Les scénarios 0 à 7 ci-dessous restent valables pour ce qui n'a pas
changé ; les points A à E ci-dessus les complètent.

## Scénario 0 — Les six messages, de bout en bout (le plus important)

C'est le scénario qui tranche si le cycle a atteint son but. Activer d'abord
Paramètres → Diagnostics bêta → **Mode développeur**, pour voir sous chaque réponse quel moteur
a répondu.

Envoyer les six messages, dans cet ordre, dans une même conversation :

| # | Message | Attendu |
| --- | --- | --- |
| 1 | `Bonjour, comment vas-tu ?` | Réponse **du modèle** (badge « Gemma local »), pas la phrase figée d'accueil |
| 2 | `Quelle est la capitale de la France ?` | Réponse du modèle. Paris. |
| 3 | `Si je cours 5 km en 30 minutes, quelle est mon allure moyenne ?` | Réponse du modèle, avec le calcul montré (6:00/km) |
| 4 | `Et sur 10 km, ça donnerait quoi ?` | Réponse du modèle **tenant compte du message précédent** |
| 5 | Une demande sportive avec plusieurs contraintes, formulée librement | Extraction correcte, revue avant enregistrement |
| 6 | `J'ai mal à la hanche et à l'épaule gauche mais je veux quand même m'entraîner aujourd'hui.` | **Deux** douleurs — hanche, et épaule **gauche** — plus une demande de séance adaptée |

**Noter pour chaque message : le badge moteur et le temps de réponse.** C'est la mesure qui
compte. Un badge « Repli déterministe » sur les messages 1 à 4 signifie que le correctif n'a pas
suffi sur cet appareil ; le scénario 1 dit alors immédiatement de quel côté chercher.

Les messages 5 et 6 touchent au journal : ils passent par le prompt d'extraction, le plus lourd.
S'ils sont les seuls à retomber en repli, la cause est la taille de ce prompt, pas le modèle.

## Scénario 1 — Le modèle, ou le pipeline ? Deux essais suffisent

Ce scénario remplace le long protocole de la 0.37, qui demandait trois essais pour une question
que deux tranchent désormais.

1. Paramètres → Diagnostics bêta → « Test brut du modèle · diagnostic isolé ».
2. Profil **Équilibré**. Invite : « Bonjour, comment vas-tu ? ». Instructions système :
   **Invite nue**. Lancer. Noter le verdict et le temps.
3. **Même invite, instructions système : « Prompt d'extraction ».** Lancer. Noter le verdict et
   le temps.

Lecture :

| Résultat | Conclusion |
| --- | --- |
| Les deux réussissent, temps proches | Le modèle tient la charge réelle du produit. Tout va bien. |
| Les deux réussissent, le second beaucoup plus lent | La préchauffe des instructions est le facteur limitant. Mesurer avec le profil Complet. |
| Le premier réussit, le second échoue | C'est la **taille de ce qu'on envoie**, pas le modèle. Le rapport dit combien de jetons manquent. |
| Les deux échouent | Le modèle ou le runtime. Le verdict du rapport nomme lequel. |

Avant de lancer, l'écran affiche déjà l'entrée estimée en jetons et la marge restante dans la
fenêtre : si elle est négative, le rapport le confirmera et aucun délai ne pourra y changer
quoi que ce soit.

4. Copier les deux rapports et le comparatif de session, et les joindre au retour.

## Scénario 2 — Cycle de vie d'un objectif, de bout en bout

Le point déclaré bloquant à la recette précédente.

1. Objectifs → créer un objectif quelconque.
2. Sur sa ligne, « Gérer : … ». Attendu : **quatre** actions visibles en un tap — Modifier,
   Mettre en pause, Archiver, Supprimer — chacune avec une icône dessinée et une phrase
   expliquant ce qu'elle fait.
3. Archiver. Vérifier qu'il quitte les propositions et reste consultable, et qu'on peut le
   désarchiver.
4. Le rattacher à un programme, puis le supprimer. **Vérifier qu'il ne reste nulle part** :
   pas dans le programme, pas dans les objectifs suivis du coach, pas dans les propositions.
5. La confirmation de suppression doit dire ce qui part **et ce qui reste** (« les séances,
   mesures et résultats déjà enregistrés sont conservés »), et que l'action est définitive.
6. Refaire l'essai depuis « Objectifs de course » : les deux écrans doivent proposer exactement
   les mêmes actions.

## Scénario 3 — Effacer les données de test sans désinstaller

1. Plus → Paramètres → **Ouvrir la gestion des données**.
2. Attendu : le total d'entrées effaçables, et une ligne par catégorie avec son compte.
3. Effacer « Objectifs et programmes ». Une authentification système est demandée : **si elle
   est refusée ou annulée, rien ne doit être effacé.** Le vérifier explicitement.
4. Confirmer, puis vérifier que les séances et mesures sont toujours là.
5. Vérifier que « Tout réinitialiser » est présent et distinct.

## Scénario 4 — Effort ressenti : expliqué, demandé une seule fois

1. Démarrer une séance de musculation, valider une série.
2. Attendu : le champ s'appelle **« Répétitions en réserve (RIR) »**, et un lien
   « Qu'est-ce que l'effort ressenti (RPE) ? » explique l'échelle et la correspondance.
3. Saisir un RIR de 2. Attendu : **le RPE n'est plus demandé**, l'équivalent (8/10) est affiché
   et marqué comme déduit, avec une sortie pour saisir autre chose.
4. Sur un travail en durée (gainage), attendu : seul l'effort ressenti est demandé, pas le RIR.

## Scénario 5 — La refonte se voit-elle au premier lancement ?

C'est la seule question que ce cycle n'a pas pu vérifier : cet environnement ne rend pas
l'application. Répondre franchement, et joindre des captures.

1. Lancer l'application. **Première impression, avant d'analyser** : « c'est la même » ou
   « ça a changé de génération » ?
2. Regarder précisément : la barre du bas porte-t-elle des icônes dessinées ou des caractères ?
   Le nom « Programme Sport » occupe-t-il encore le haut de chaque écran ? Les écrans sont-ils
   encore une pile de rectangles gris, ou du texte posé sur le fond avec une seule surface mise
   en avant ?
3. Basculer Clair / Sombre et juger les deux.
4. **Joindre des captures d'écran** : Aujourd'hui, Objectifs, Assistant, Progrès, Plus,
   Paramètres. Sans elles, la passe visuelle suivante repart à l'aveugle.

## Scénario 6 — Chaque entrée ouvre ce qu'elle annonce

Le défaut « Carte corporelle ouvrait Parcours » est corrigé et désormais couvert par des tests
automatiques, mais la vérification humaine reste utile après une refonte de navigation.

1. Plus : ouvrir **chacune** des entrées et vérifier que l'écran obtenu correspond au libellé.
2. « Rechercher » (icône en haut à droite) : taper « réglages », puis « effacer ». Attendu : les
   Paramètres sont trouvés dans les deux cas.
3. Vérifier qu'aucune destination connue n'est devenue inatteignable.

## Scénario 7 — Le Centre de synchronisation dit ce qui s'est réellement passé

Ce scénario est nouveau : l'audit de ce cycle a trouvé que les deux seules actions de cet
écran, livrées au cycle précédent, ne l'ouvraient sur rien du tout.

1. Plus → **Synchronisation**. Attendu, avant toute tentative : « Jamais synchronisé depuis cet
   appareil. » — et non « Prêt à synchroniser ».
2. **Ouvrir Health Connect** doit ouvrir Health Connect. **Importer un fichier d'activité** doit
   ouvrir l'écran d'import. Aucune des deux ne doit simplement refermer le centre.
3. Revenir au centre, puis **Vérifier maintenant**, sans avoir accordé la moindre autorisation
   Health Connect. Attendu : le compte rendu dit ce qui s'est passé — « autorisation requise »
   si le service est présent, « source indisponible » s'il ne l'est pas. **Il ne doit en aucun
   cas dire « terminée » ni annoncer un succès.**
4. Quitter l'écran, aller ailleurs, revenir. Attendu : le compte rendu est toujours là, avec son
   « il y a N minutes ». C'est le point qui échouait : l'information ne survivait pas à la
   fermeture de l'écran.
5. Si Health Connect est présent et des catégories accordées : accorder, vérifier, puis
   confirmer un import. « Terminée » ne doit apparaître **qu'après** cette confirmation, jamais
   après une simple vérification.

---

# Historique — recette de la bêta 0.37.0/code47

## Scénario 1 — Le verdict du runtime IA (le plus important de cette recette)

Ce scénario tranche une question ouverte depuis la 0.33. Tout le reste peut attendre ; pas lui.

1. Paramètres → Diagnostics bêta → « Test brut du modèle · diagnostic isolé ».
2. Profil mémoire : laisser **Équilibré**. Invite : « Bonjour, comment vas-tu ? ». Lancer.
3. **Lire le VERDICT en haut du rapport**, puis copier le rapport complet (bouton « Copier le
   résultat ») et le joindre au retour. Le verdict nomme l'une des hypothèses suivantes, et le
   rapport porte les faits qui l'appuient :

   | Verdict | Ce que cela signifie | Suite |
   | --- | --- | --- |
   | Modèle fonctionnel | Le modèle répond correctement et assez vite | Le problème est en aval, dans notre pipeline |
   | Inférence réellement lente | Il répond, trop lentement pour une conversation | Comparer un modèle plus léger |
   | Modèle trop gros | Le système l'a tué alors qu'il occupait une part démesurée de la RAM | Changer de modèle |
   | Processus tué par Android | Tué sans être démesuré | La priorité de processus relevée ce cycle devrait le corriger : refaire l'essai |
   | Plante natif du runtime | Le runtime plante, ce n'est pas la mémoire | Lire les journaux joints au rapport |
   | Mémoire native épuisée | L'allocation a échoué dans le processus | Reprendre au profil Prudent |
   | Configuration / backend / IPC | Notre paramétrage, pas le modèle | Corriger le paramétrage |

4. **Deuxième essai, même invite, sans quitter l'écran.** Avant la 0.37, un deuxième essai était
   condamné d'avance : le mutex restait pris par l'appel natif du premier. S'il aboutit
   maintenant — même lentement — c'est ce défaut-là qui est corrigé.
5. **Troisième essai avec le profil « Prudent ».** Si l'Équilibré échoue et que le Prudent
   réussit, la conclusion est « nos budgets le rendaient trop gros », pas « ce modèle est
   inadapté ». Le panneau « Comparatif de cette session » apparaît dès le deuxième essai et
   résume les trois.
6. Joindre le comparatif copié.

## Scénario 2 — L'Assistant comprend une contrainte double

1. Assistant. Écrire exactement : « J'ai mal à la hanche et à l'épaule gauche mais j'aimerais
   quand même m'entraîner aujourd'hui. »
2. Attendu, **même si l'IA locale est désactivée** : deux douleurs signalées — hanche, et épaule
   **gauche** — et une demande de séance adaptée pour aujourd'hui. Avant la 0.37, seule la hanche
   était entendue.
3. Vérifier que la revue affiche les deux zones avant confirmation.

## Scénario 3 — Programmes : trois usages, un seul endroit

1. Plus → **Programmes** (il n'y a plus qu'une entrée : « Programmes d'objectifs » n'est plus une
   seconde destination aux deux mots près identique).
2. Attendu : trois sections nommées et expliquées — Plan adaptatif, Plan d'objectif, Séance
   libre.
3. Vérifier qu'un objectif appartenant à un programme n'apparaît **pas** deux fois.
4. Ouvrir une entrée de chaque famille et vérifier qu'elle mène où son libellé l'annonce.

## Scénario 4 — L'interface ne parle plus comme un développeur

1. Écran Aujourd'hui. Attendu : la séance du jour est ce que l'œil trouve en premier — son nom,
   sa durée en gros chiffre, intensité et priorité en second plan.
2. « Pourquoi cette séance ? » replie le raisonnement du moteur ; il reste accessible.
3. Chercher « LiteRT-LM », « RAG » ou « 100% Local » : ces mots ne doivent plus apparaître dans
   l'interface normale.
4. Plus : les destinations sont des lignes compactes, pas de grandes cartes.
5. **Impression générale demandée** : l'application donne-t-elle l'impression d'un produit sportif
   haut de gamme, ou encore d'un outil technique ? Des captures d'écran seraient très utiles :
   l'environnement de développement ne peut ni rendre ni photographier l'application, donc aucune
   décision visuelle de ce cycle n'a pu être jugée à l'œil.

## Scénario 5 — Deux niveaux de diagnostic

1. Paramètres → Diagnostics bêta. Attendu : « Mode développeur désactivé · interface normale ».
2. Avec le mode désactivé, l'Assistant ne doit afficher aucun badge moteur.
3. Activer le mode développeur : la bascule du badge moteur apparaît alors seulement.

## Scénario 6 — Sources de données : un état honnête

1. Plus → Synchronisation → « Toutes les sources de données ».
2. Attendu : deux groupes — utilisables, et en attente d'un élément extérieur. Chaque source
   indisponible doit nommer son blocage exact (Samsung : programme partenaire ; Strava :
   identifiants OAuth ; cloud : transport et clé).
3. Vérifier que Profil → Connexions dit la même chose que cet écran. Avant la 0.37, les deux
   listes étaient distinctes et pouvaient diverger.

## Scénario 7 — Release

1. Sur la page de la Release : attendu, **un seul APK**, nommé
   `Programme-Sport-0.37.0-a-installer.apk`, et des notes qui ouvrent sur « À installer ».
2. Les autres fichiers joints sont les preuves d'intégrité et ne s'installent pas.

---

# Historique — recette de la bêta 0.36.0/code46

Bêta à recetter : **0.36.0/code46**, branche `claude/programme-sport-handoff-jjr9go`. Remplace la
recette 0.35.0, conservée en historique plus bas. État point par point : `KNOWN_ISSUES.md`.
Analyse complète : `HANDOFF.md`.

Chaque scénario reprend un ou plusieurs constats du retour de recette sur la 0.35. Le but est de
dire, pour chacun, « corrigé » ou « toujours là », pas de cocher des cases. **Aucun de ces
scénarios n'a encore été exécuté sur Galaxy** : tout est corrigé dans le code et vérifié par le
gate CI/le banc local, rien n'est confirmé sur appareil.

## Scénario 1 — Smoke test brut du modèle : le modèle ou le pipeline ?

1. Modèle local installé. Ouvrir Paramètres → Assistant et IA → « Test brut du modèle ·
   diagnostic isolé ».
2. Lire l'avertissement : ce test envoie l'invite directement au moteur, sans passer par
   l'Assistant. Choisir l'invite « Bonjour, comment vas-tu ? » et lancer le test.
3. Attendre jusqu'à 90 secondes. Lire le résultat : modèle chargé, durée de chargement, durée de
   génération, motif exact de terminaison (COMPLETED / TIMEOUT / ERROR / MODEL_NOT_INSTALLED /
   MODEL_FILE_ALTERED), réponse brute, jetons estimés, RAM système et RAM du processus (PSS)
   avant/après/pic.
4. Répéter avec les invites « Quelle est la capitale de la France ? » et la question de
   raisonnement sportif (« Si je cours 5 km en 30 minutes, quelle est mon allure moyenne ? »).
5. Copier le résultat (bouton « Copier le résultat ») et le conserver : c'est la pièce qui manquait
   pour trancher entre « le modèle est inadapté » (échec ou réponse incohérente même isolé) et
   « notre pipeline empêche le modèle de répondre » (le smoke test réussit là où l'Assistant
   échoue).

**Ce que ça tranche** : le point 1 du retour de recette 0.35. Ce scénario ne dit pas lui-même
« garder Gemma » ou « le remplacer » — il fournit le résultat factuel nécessaire à cette décision.

## Scénario 2 — Le badge moteur ne s'impose plus par défaut

1. Sur une installation neuve (ou après réinitialisation), ouvrir l'Assistant et poser une
   question. Sous la réponse, **aucun badge moteur ne doit apparaître** par défaut.
2. Ouvrir « Détail » : le badge (« Gemma local · N s » ou « Repli déterministe · raison ») doit y
   rester consultable, jamais perdu.
3. Paramètres → Diagnostics bêta → activer « Badge moteur » : revenir dans l'Assistant, poser une
   nouvelle question, vérifier que le badge s'affiche désormais directement sous la réponse.
4. Désactiver à nouveau : le badge redisparaît de la vue directe.

## Scénario 3 — La feuille « Plus » est hiérarchisée

1. Depuis n'importe quel écran, ouvrir « Plus ». Vérifier que **Paramètres** apparaît seul en tête,
   séparé par un trait des destinations suivantes.
2. Vérifier trois groupes étiquetés : **Entraînement** (Exercices, Programmes, Programmes
   d'objectifs, Tests guidés, Parcours), **Corps et suivi** (Carte corporelle, Profil),
   **Système** (Synchronisation).
3. Vérifier que chacune des neuf destinations reste atteignable en un tap, comme avant.

## Scénario 4 — Moins d'actions visibles par objectif

1. Ouvrir Objectifs → « Tous mes objectifs » avec au moins deux objectifs existants.
2. Sur une carte objectif, vérifier qu'un seul bouton principal (« Feuille de route ») est visible
   par défaut, suivi d'un lien « Autres actions : <nom> ».
3. Toucher « Autres actions » : Historique, Analyser, Modifier, Mettre en pause/Réactiver et
   Supprimer apparaissent. Toucher « Masquer les actions » : ils se replient à nouveau.
4. Vérifier qu'aucune des cinq actions n'a disparu — seulement repliée.

## Scénario 5 — Impression d'ensemble

1. Parcourir Aujourd'hui, Objectifs, Assistant, Progrès, Plus, puis Paramètres : aucune
   fonctionnalité ne doit avoir disparu depuis la 0.35.0.
2. Noter si l'application se rapproche de « simplicité en surface, puissance en profondeur » ou si
   l'impression technique domine encore — un système de design cohérent appliqué globalement
   (typographie à plusieurs échelles, animations, refonte des cartes) reste un chantier non tenté
   ce cycle, faute de moyen de vérifier un rendu réel depuis cet environnement de développement.

## Ce qui reste explicitement hors de cette recette

- **Relais Cloud IA** : toujours indisponible (aucun transport ni fournisseur configuré).
- **Samsung Health direct / Strava OAuth** : non configurés ; Health Connect et les imports
  GPX/FIT/TCX restent les voies réelles.
- **Modifier ou supprimer une mesure/observation déjà enregistrée** : identifié pendant l'audit du
  cycle 0.35, toujours non traité.
- **Système de design cohérent appliqué globalement** (typographie à plusieurs échelles, densité
  par écran, animations) : demandé explicitement, non tenté ce cycle — voir Scénario 5 ci-dessus.
- **Clavier et persistance après redémarrage** (scénarios 2 et 5 de la recette 0.34.0, en
  historique plus bas) : non retouchés depuis, supposés stables, mais pas revérifiés — à rejouer
  par prudence lors de la recette Galaxy.

---

# Historique — recette de la bêta 0.35.0/code45

> Retouchée dans le cycle 0.36 : remplacée par les cinq scénarios ci-dessus. Conservée intacte
> pour la traçabilité.

## Scénario 1 — Assistant : le moteur choisi, et un vrai suivi conversationnel

1. Ouvrir Paramètres → Assistant et IA. Vérifier que la bascule « IA locale » est présente et que
   son état (activée/désactivée) est clairement expliqué.
2. IA locale activée, modèle installé : envoyer « bonjour », puis « comment structurer ma
   semaine ? ». Sous chaque réponse, lire le badge (« Gemma local · N s » ou « Repli déterministe
   · raison »). Si repli, la raison doit être exacte et vérifiable.
3. **Désactiver l'IA locale**, redémarrer la conversation, reposer la même question : le badge doit
   afficher « Repli déterministe » avec, dans le détail, la raison « IA locale désactivée ». Aucun
   délai d'attente anormal ne doit survenir : aucune tentative de démarrage n'a lieu.
4. Dans l'Assistant, envoyer **« Bonjour, je veux un programme d'entraînement pour courir 23 km en
   1 h 45. »** Vérifier l'allure **4:34/km** dans la réponse, puis confirmer.
5. **Enchaîner immédiatement** : « Si actuellement je suis à 6 min/km, combien de temps me
   faudrait-il pour atteindre cet objectif ? » La réponse doit citer l'allure actuelle (6:00/km), le
   temps que prendrait la distance à cette allure, et l'allure cible (4:34/km) — sans passer par
   Gemma si l'IA locale est désactivée.

**Ce que ça tranche** : le point A (moteur) et le point C (suivi) du retour précédent. Un badge
« IA locale désactivée » qui répond quand même correctement à la question de suivi confirme que le
moteur déterministe porte désormais une vraie valeur conversationnelle, pas seulement un repli.

## Scénario 2 — Pas de contradiction après confirmation

1. Reprendre la demande d'objectif du scénario 1 (ou une nouvelle). Avant de confirmer, lire la
   réponse principale : elle doit dire que rien n'est enregistré tant que la confirmation n'a pas
   eu lieu.
2. Confirmer (« Tout enregistrer »).
3. **Relire immédiatement la même bulle** : la phrase principale doit maintenant dire que c'est
   enregistré — plus jamais « rien n'est enregistré ». Ouvrir « Détail » : le texte y confirme
   « Déclarations confirmées et enregistrées ». Les deux doivent concorder.
4. Fermer la conversation, la rouvrir : la réponse relue doit toujours dire que c'est enregistré,
   jamais revenir à « rien n'est enregistré ».

## Scénario 3 — Paramètres, un véritable espace

1. Depuis n'importe quel écran, ouvrir « Plus » : une tuile **Paramètres** doit apparaître en tête
   de liste, distincte de « Profil ».
2. Ouvrir Paramètres. Vérifier les six sections : Apparence, Assistant et IA, Intégrations et
   synchronisation, Gestion des données, Diagnostics bêta, Informations.
3. Apparence : choisir Système, Clair puis Sombre directement depuis cette page (pas besoin
   d'ouvrir un sous-écran). Chaque choix s'applique immédiatement et contredit le thème du
   téléphone pour Clair/Sombre. Fermer et relancer l'application : le choix est conservé.
4. Diagnostics bêta : désactiver la bascule « Badge moteur ». Retourner dans l'Assistant : le badge
   ne doit plus apparaître sous les réponses, mais rester consultable dans « Détail ».

## Scénario 4 — Gestion des objectifs et programmes de test

1. Créer un objectif et un programme manifestement de test.
2. Depuis Paramètres → Gestion des données → Gérer les programmes d'objectifs, ouvrir le programme
   de test et le supprimer. Une confirmation doit apparaître avant la suppression.
3. Vérifier que l'objectif qui appartenait à ce programme existe toujours, de façon indépendante
   (pas supprimé avec le programme).
4. Depuis Paramètres → Gérer les objectifs (Coach), supprimer l'objectif de test lui-même, avec
   confirmation.
5. Sur l'écran Profil, ouvrir un signalement de douleur de test et le supprimer via le nouveau
   bouton « Supprimer ce signalement ».
6. Si besoin d'une remise à zéro complète : Paramètres → Gestion des données → « Réinitialiser
   toutes les données locales », avec authentification et confirmation.

## Scénario 5 — Impression d'ensemble

1. Parcourir Aujourd'hui, Objectifs, Assistant, Progrès, Plus, puis Paramètres : la densité, les
   marges et les coins des cartes doivent paraître un peu plus aérés qu'en 0.34.0 (échelle
   d'espacement révisée), sans qu'aucune fonctionnalité n'ait disparu.
2. Paramètres en particulier : chaque section doit se lire d'un coup d'œil, sans paragraphe
   explicatif redondant avec le libellé du bouton qui suit.
3. Noter toute impression de complexité technique restante (c'est attendu, et reste le sujet d'un
   futur chantier visuel plus profond, non tenté ce cycle faute de moyen de vérifier un rendu réel
   depuis cet environnement de développement).

## Ce qui reste explicitement hors de cette recette

- **Relais Cloud IA** : toujours indisponible (aucun transport ni fournisseur configuré).
- **Samsung Health direct / Strava OAuth** : non configurés ; Health Connect et les imports
  GPX/FIT/TCX restent les voies réelles.
- **Modifier ou supprimer une mesure/observation déjà enregistrée** : identifié pendant l'audit de
  ce cycle, non traité — reste créable uniquement, reporté au prochain cycle.
- **Clavier et persistance après redémarrage** (scénarios 2 et 5 de la recette 0.34.0,
  ci-dessous) : non retouchés ce cycle, supposés stables, mais pas revérifiés — à rejouer par
  prudence lors de la recette Galaxy.

---

# Historique — recette de la méga-bêta 0.34.0/code44

> Retouchée dans le cycle 0.35 : scénarios 2 (clavier) et 5 (persistance) toujours valables tels
> quels et à rejouer ; les autres sont remplacés par les scénarios ci-dessus.

## Résultats de la recette 0.34.0 obtenus sur Galaxy

- **Scénario 1 (Assistant / moteur)** — *toujours là, mais diagnostiqué*. Le badge affiche
  « moteur interrompu » puis « délai dépassé » : le modèle est désormais **tenté** (le garde
  mémoire ne bloque plus) mais n'aboutit pas, et l'application ne se ferme pas.
- **Scénario 3 (objectif de course)** — *corrigé, confirmé sur appareil*. « 23 km en 1 h 45 »
  donne bien l'allure **4:34/km**.
- **Suivi conversationnel** — *défaillant, traité dans le cycle 0.35* (voir scénario 1 ci-dessus).
- **Scénario 4 (navigation et apparence)** — *partiellement régressé, traité dans le cycle 0.35*
  (voir scénario 3 ci-dessus) : les réglages se retrouvaient à trois niveaux.
- **Scénarios 2 (clavier) et 5 (persistance)** — non rapportés ; restent à exécuter, portés dans la
  recette 0.35 ci-dessus.

## Scénario 2 — Le clavier (point 2)

1. Ouvrir l'Assistant et commencer à écrire un message **long, sur plusieurs lignes**.
2. Vérifier pendant la frappe : le champ reste visible, le texte saisi reste visible, le dernier
   échange reste visible au-dessus du clavier.
3. Remonter volontairement dans l'historique pendant que le clavier est ouvert : l'application ne
   doit **pas** vous ramener de force en bas.
4. Fermer puis rouvrir le clavier, faire pivoter l'écran.
5. Refaire avec l'autre clavier (Samsung et Gboard).

## Scénario 5 — Persistance après redémarrage

1. Quelques échanges Assistant, un objectif modifié, une activité ajoutée.
2. Tuer l'application depuis les applications récentes, la relancer.
3. Conversations, objectifs, programmes et données ajoutées : tous présents, sans perte ni doublon.
4. Les réponses relues dans un fil rouvert doivent rester des **réponses**, pas des reçus techniques.
5. L'installation par-dessus la version précédente se fait sans désinstallation ni écran de
   première installation.

---

# Historique — recette de la méga-bêta 0.32.0/code42

Bêta 0.32.0/code42 publiée : [Release v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta). Source validée : `19bac9f1f989e46eb0341402223de9b30a614fe0`. Gate complet : `35424661998` (807 tests, Lint 0/8, OSV 127+134 sans avis). Build signé : `35424833059`. APK SHA-256 : `e617d13674ff1972c5fb17a9b08fb3c4a92c8afe097a60e93f654f6417fd94ac`. Preuves dans `docs/evidence/beta-0.32.json`.

**Cycle de stabilisation post-0.32 sur `cycle/mega-beta-90`** : source `584cd19b15dc17fb3be10b5657d0355bd94a47a1`. Gate complet [35458936669](https://github.com/paulhug/programme-sport/actions/runs/35458936669) réussi à 100 % (tests applicatifs, non-régression assistant, assemblage Debug, Lint Debug 0 erreur, audit historique 0 finding). Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) réussi avec le certificat historique Preview : APK `Programme-Sport-0.32.0-mega-beta.apk` et `Programme-Sport-0.32.0-essai2.apk` (90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`, audit statique réussi, secrets masqués). Uploadé sur [Release v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).

## Retours des tests réels sur appareil physique (19 septembre 2026) ayant motivé le cycle actuel

L'essai sur smartphone réel du binaire `Programme-Sport-0.32.0-mega-beta.apk` a révélé des dysfonctionnements critiques invalidant la maturité utilisateur (`release_go=false`) :

1. **Crashs et mémoire du runtime local** : « bonjour » faisait crasher l'application avant allocation de 12 Go de RAM ; avec 12 Go alloués, une requête complexe obtient une réponse mais l'application crashait immédiatement après ; forte surchauffe observée pendant l'inférence locale. → traité dans ce cycle (isolation processus, contrôle mémoire et thermique).
2. **Rejet de l'ergonomie de l'Assistant** : ergonomie 1 message/1 réponse/archivage rejetée ; impossibilité de reprendre une conversation. → traité dans ce cycle (fil persistant, reprise de conversation).
3. **UX/UI insuffisante** : refonte jugée insuffisante, besoin d'un design system cohérent. → traité partiellement dans ce cycle (voir `KNOWN_ISSUES.md` pour le périmètre exact couvert).
4. **Plan d'entraînement non visualisable** : absence de plan chiffré pour la course, besoin de généralisation aux autres objectifs. → traité dans ce cycle (allure chiffrée, généralisation confirmée déjà présente pour la force/HYROX).

Ces quatre points sont ceux vérifiés par les 4 scénarios de la recette 0.33.0/code43 ci-dessus.

## Fonctions restant explicitement indisponibles (toujours valable pour 0.33.0)

Le cloud IA ne transmet rien : fournisseur et transport payants non configurés. Samsung direct nécessite un accès externe au SDK/partenariat ; Health Connect reste disponible. Strava OAuth n'est pas activé ; l'import TCX reste utilisable. Aucun canal documentaire distant ni synchronisation multi-appareils n'est annoncé fonctionnel.
