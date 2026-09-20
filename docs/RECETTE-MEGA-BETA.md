# Recette de la bêta 0.36.0/code46 — retour de recette Galaxy sur la 0.35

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
