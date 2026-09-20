# Recette de la bêta 0.34.0/code44 — vérifier les dix points du retour Galaxy

Bêta à recetter : **0.34.0/code44**, branche `claude/programme-sport-handoff-jjr9go`. Remplace la
recette 0.33.0, conservée en historique plus bas. Causes racines de chaque point :
`docs/DIAGNOSTIC-RECETTE-0.33.md`. État point par point : `KNOWN_ISSUES.md`.

Chaque scénario reprend **exactement** un ou plusieurs constats du retour du 20 septembre. Le but
est de dire, pour chacun, « corrigé » ou « toujours là », pas de cocher des cases.

> ## Résultats de la recette 0.34.0 déjà obtenus
>
> Cette recette a été **partiellement exécutée** sur Galaxy. Résultats connus à ce jour :
>
> - **Scénario 1 (Assistant / moteur)** — *toujours là, mais diagnostiqué*. Le badge affiche
>   « moteur interrompu » puis « délai dépassé » : le modèle est désormais **tenté** (le garde
>   mémoire ne bloque plus) mais n'aboutit pas, et l'application ne se ferme pas. C'est un progrès
>   de diagnostic, pas une correction du moteur.
> - **Scénario 3 (objectif de course)** — *corrigé, confirmé sur appareil*. « 23 km en 1 h 45 »
>   donne bien l'allure **4:34/km**.
> - **Suivi conversationnel** — *non couvert par cette recette, et défaillant* : la question de
>   suivi sur le passage de 6:00/km à l'allure cible n'est pas comprise. À ajouter comme scénario
>   à part entière au prochain cycle.
> - **Scénario 4 (navigation et apparence)** — *partiellement régressé* : les réglages, dont
>   Apparence, se retrouvent à trois niveaux (Plus → Profil → Préférences) après la refonte de la
>   barre. Un véritable espace Paramètres est demandé.
> - **Scénarios 2 (clavier) et 5 (persistance)** — non rapportés ; restent à exécuter.
>
> Détail et état vérifié dans le code : `HANDOFF.md`, section « Retour de recette physique
> 0.34.0 », et `KNOWN_ISSUES.md`.

## Scénario 1 — Gemma est-il réellement utilisé ? (points 1 et 1b)

1. Vérifier dans Assistant → menu ⋮ → « Outils et modèle » que le modèle est installé.
2. Envoyer « bonjour », puis une question de fond (ex. « comment structurer ma semaine ? »).
3. **Sous chaque réponse, lire le badge.** Il indique désormais le moteur réellement utilisé :
   - « **Gemma local · N s** » → le modèle a répondu. C'est le résultat attendu.
   - « **Repli déterministe · <raison>** » → le modèle n'a pas été utilisé, et la raison est
     nommée (mémoire insuffisante, surchauffe, modèle absent, modèle altéré, moteur non démarré,
     moteur interrompu, délai dépassé, réponse refusée). **Relever cette raison mot pour mot.**
   - « Réponse directe » sur un simple bonjour est normal : la salutation ne sollicite pas le modèle.
4. Enchaîner 5 à 10 échanges. Surveiller chauffe, latence et surtout toute fermeture de l'application.

**Ce que ça tranche** : le point 1 n'est réglé que si une conversation réelle de plusieurs échanges
affiche « Gemma local ». Si le badge affiche un repli, sa raison dit exactement quoi corriger —
c'est précisément ce qui manquait en 0.33.

## Scénario 2 — Le clavier (point 2)

1. Ouvrir l'Assistant et commencer à écrire un message **long, sur plusieurs lignes**.
2. Vérifier pendant la frappe : le champ reste visible, le texte saisi reste visible, le dernier
   échange reste visible au-dessus du clavier.
3. Remonter volontairement dans l'historique pendant que le clavier est ouvert : l'application ne
   doit **pas** vous ramener de force en bas.
4. Fermer puis rouvrir le clavier, faire pivoter l'écran.
5. Refaire avec l'autre clavier (Samsung et Gboard).

## Scénario 3 — Objectif de course et plan, de bout en bout (points 5, 6, 7, 8)

1. Dans l'Assistant, envoyer **« Bonjour, je veux un programme d'entraînement pour courir 23 km en 1 h 45. »**
2. La réponse doit dire en français ce qui a été compris, **allure 4:34/km comprise** — pas
   « 0 modification(s) proposée(s) », pas « Course prévue ».
3. Ouvrir la revue. Elle doit tenir dans une fenêtre **à la taille de son contenu**, et afficher
   champ par champ : type, distance 23 km, temps cible 1 h 45, allure 4:34/km, plan demandé.
4. Si « Tout enregistrer » est grisé, la raison doit être écrite **juste à côté du bouton**.
5. Confirmer. L'application doit ouvrir directement la **feuille de route** de cet objectif.
6. Sur cette feuille de route, vérifier : objectif, distance, chrono, allure, phases, prochaines
   séances probables, détail des séances, progression, adaptations, et les « pourquoi ».
7. Signaler ensuite une contrainte (douleur, ou « sans matériel » depuis Aujourd'hui) et vérifier
   que la proposition du jour change réellement.

## Scénario 4 — Navigation et apparence (points 3, 9, 10)

1. Parcourir les **cinq** destinations de la barre inférieure : Aujourd'hui, Objectifs, Assistant,
   Progrès, Plus. Aucun libellé ne doit être tronqué ni écrit verticalement.
2. Ouvrir « Plus » : Exercices, Carte corporelle, Profil, Synchronisation, Tests guidés,
   Programmes, Programmes d'objectifs, Parcours doivent tous s'y trouver et s'ouvrir.
3. Dans l'Assistant, vérifier la barre du haut : retour, titre, « Nouveau », menu ⋮. Le menu
   contient « Fils de discussion » et « Outils et modèle ». **Plus aucun texte vertical.**
4. Profil → Préférences → **Apparence** : essayer successivement Système, Clair, Sombre.
   Chaque choix doit s'appliquer immédiatement **et contredire le thème du téléphone** quand on
   choisit Clair ou Sombre — y compris le fond d'écran de l'application et la barre d'état.
   Fermer et relancer l'application : le choix doit être conservé.
5. Impression d'ensemble : densité, hiérarchie, cartes vides, placement des actions.

## Scénario 5 — Persistance après redémarrage

1. Quelques échanges Assistant, un objectif modifié, une activité ajoutée.
2. Tuer l'application depuis les applications récentes, la relancer.
3. Conversations, objectifs, programmes et données ajoutées : tous présents, sans perte ni doublon.
4. Les réponses relues dans un fil rouvert doivent rester des **réponses**, pas des reçus techniques.
5. L'installation par-dessus la 0.33.0 se fait sans désinstallation ni écran de première installation.

## Ce qui reste explicitement hors de cette recette

- **Relais Cloud IA** : toujours indisponible (aucun transport ni fournisseur configuré). L'app doit
  le dire clairement, sans bouton trompeur.
- **Samsung Health direct / Strava OAuth** : non configurés ; Health Connect et les imports
  GPX/FIT/TCX restent les voies réelles.
- **Mesures matérielles chiffrées** (latence exacte, autonomie, chauffe en degrés) : observées
  qualitativement pendant le scénario 1, sans chiffre attendu de ce cycle.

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
