# Recette de la méga-bêta 0.33.0/code43 — 4 scénarios, pas 80 micro-tests

Bêta courante à recetter : **0.33.0/code43**, branche `claude/programme-sport-handoff-jjr9go`. Remplace la recette 0.32.0 ci-dessous, conservée en historique. Provenance exacte, empreinte SHA-256 et détail des validations automatiques : voir `HANDOFF.md` (section « Statut d'exécution ») et `CHANGELOG.md`.

Chaque scénario regroupe plusieurs vérifications ponctuelles en un seul parcours réaliste. Le but n'est pas de cocher des cases isolées mais de vivre l'app comme un utilisateur réel le ferait sur une session complète.

## Scénario 1 — Assistant (conversation complète)

1. Ouvrir l'Assistant (bouton « Assistant » de la barre supérieure, accessible depuis n'importe quel écran).
2. Envoyer « bonjour ».
3. Envoyer une question complexe combinant plusieurs informations (ex. « j'ai mal au genou droit depuis hier, adapte ma séance de la semaine et dis-moi où j'en suis sur mon objectif semi-marathon »).
4. Enchaîner plusieurs échanges à la suite (5 à 10 messages) sans quitter l'écran.
5. Remonter dans le fil pour relire un échange précédent.
6. Fermer l'application complètement (pas juste mettre en arrière-plan), la relancer, rouvrir l'Assistant.
7. Reprendre la même conversation (liste des fils, puis l'ouvrir) et vérifier que l'historique complet est toujours là, dans l'ordre.
8. Pendant tout le scénario : surveiller l'absence de fermeture inattendue de l'application, la fluidité du défilement, et la chauffe/le ralentissement de l'appareil pendant l'inférence.

**Ce que ça vérifie** : fil de discussion persistant, reprise de conversation, isolation du moteur IA local (un incident du moteur ne doit jamais fermer l'application), protection thermique, Assistant connecté aux données réelles (la réponse doit refléter le genou signalé et l'objectif semi-marathon existant, pas une réponse générique).

## Scénario 2 — Objectif course (semi-marathon 21,1 km en 1h50)

1. Créer un objectif de course chronométré : semi-marathon, cible 1h50.
2. Ouvrir la feuille de route de cet objectif.
3. Vérifier qu'un plan d'entraînement réel apparaît, pas une case vide ni un texte générique.
4. Vérifier que l'allure cible est **chiffrée** (m:ss/km, ex. « 5:13/km »), jamais une mention vague type « course facile ».
5. Vérifier la liste des prochaines séances probables et leurs justifications (« pourquoi cette séance »).
6. Signaler une contrainte (ex. douleur, ou « sans matériel » depuis Aujourd'hui) et vérifier que la proposition du jour s'adapte réellement (changement visible de séance ou de justification, pas juste un message).

**Ce que ça vérifie** : plan d'entraînement visible et chiffré pour la course, horizon des prochaines séances, explications « pourquoi », adaptation réelle aux contraintes signalées.

## Scénario 3 — Aujourd'hui / navigation

1. Parcourir les 6 destinations de la barre de navigation inférieure (Aujourd'hui, Progrès, Exercices, Carte, Profil, **Objectifs** — nouveau).
2. Sur Aujourd'hui : vérifier la proposition du jour (priorité colorée, intensité, durée, objectifs servis), les actions rapides (autre sport, douleur, sans matériel), et le panneau « Plus d'outils » regroupé.
3. Vérifier qu'aucun onglet de la barre inférieure ne reste marqué comme actif quand on est en fait sur l'Assistant, les Tests, un Programme ou la Synchronisation (pas de navigation fantôme).
4. Ouvrir le panneau Assistant sur le profil/Aujourd'hui et vérifier qu'il n'y a **aucun bouton qui prétend faire quelque chose sans effet réel** — en particulier le panneau « Relais Cloud IA » doit clairement indiquer qu'aucun relais n'est disponible, sans bouton « Activer » trompeur.
5. Vérifier la cohérence visuelle générale (palette corail, densité, couleurs de priorité identiques sur Aujourd'hui/Coach/Programmes/Progrès).

**Ce que ça vérifie** : navigation refondue, écran Aujourd'hui opérationnel, cohérence du design system, absence de faux boutons/fonctions décoratives (corrigé dans ce cycle).

## Scénario 4 — Persistance après redémarrage

1. Utiliser l'app normalement : quelques échanges Assistant, un objectif modifié, une activité ajoutée.
2. Fermer complètement l'application (pas arrière-plan — la tuer depuis les applications récentes).
3. La relancer.
4. Vérifier que les conversations, les objectifs, les programmes et les données ajoutées juste avant sont **tous** présents, sans perte ni doublon.
5. Vérifier que l'installation s'est faite **par-dessus** l'ancienne bêta sans demande de désinstallation ni écran de bienvenue « première installation ».

**Ce que ça vérifie** : persistance réelle du journal local, migrations Room sans perte de données, mise à jour non destructive.

## Ce qui reste explicitement hors de cette recette

- **Relais Cloud IA** : non disponible dans cette version (aucun transport ni fournisseur configuré) — le scénario 3 vérifie que l'app le dit clairement, pas qu'il fonctionne.
- **Samsung Health direct / Strava OAuth** : non configurés ; Health Connect et les imports GPX/FIT/TCX restent les voies réelles.
- **Mesures matérielles précises** (latence exacte, autonomie, chauffe chiffrée) : à observer qualitativement pendant le scénario 1, sans chiffre attendu de ce cycle.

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
