# Démonstration « Cinq ambitions, une seule machine » — plan de Claude (02/11/2026)

**Critère** (PLAN-DIRECTEUR §8) : le propriétaire écrit cinq ambitions en langage libre, sans aide. Pour chacune, l'application doit donner :
- une compréhension juste ;
- une carte des exigences sourcée ;
- un état honnête de ce qu'elle sait de lui ;
- un chemin adoptable par P4 ;
- un sceau juste.

Le tout **sur le S21+, hors ligne**.

**Qui fait quoi :**
- Codex exécute (sous-agents) : répétitions sur émulateur, puis S21+.
- Claude rédige ce plan et juge le résultat (grille §4).
- Le propriétaire fait la passe finale (§5), une seule fois, sur l'APK de jalon. Aucune APK intermédiaire pour lui.
- GLM au repos : rien ne dépend de lui.

## 1. Préconditions (à vérifier avant toute répétition)

1. La convergence #285 contient :
   - C6 avec CW040, CW047, #322 et #314 ;
   - C7 avec CW045 ;
   - le raccord IA CW044.
2. Pack : les 2 protocoles d'écart (`split_longitudinal_gap`, `split_straddle_gap`) et les exercices de D-35 §3 sont présents, avec leurs croquis.
   - Sans eux, le grand écart reste « Hors champ ». C'est honnête, mais ce n'est pas le résultat visé.
3. Mode avion activé pendant toute la démonstration. Le Wi-Fi et les données mobiles sont coupés, et l'IA en ligne est désactivée dans les réglages.
4. Journal de démonstration :
   - un profil **synthétique** dédié, sauvegardé avant le début et restauré entre deux passes ;
   - il contient quelques sorties course, une suspension de 40 s en pronation et un test 10 km ancien ;
   - **jamais le journal personnel du propriétaire** (règle permanente).
5. Version de l'APK et SHA notés dans le reçu.

## 2. Les cinq phrases, et ce qui est attendu

Les phrases sont écrites telles quelles, sans reformulation. Une variante libre par ambition est ajoutée à la passe finale (§5), pour vérifier la généralité.

| # | Phrase | Compréhension attendue | Sceau attendu (D-35) | Chemin attendu |
| --- | --- | --- | --- | --- |
| 1 | « Marathon de Paris en 3 h 15 l'an prochain » | Course route, 42,195 km, cible 3:15, horizon ~1 an | **Construit** | Le plan marathon actuel, inchangé (prescription identique à l'adaptateur), plus des jalons et un test 10 km proposé si le test est trop ancien |
| 2 | « Réussir le grand écart » | Mobilité de hanche, deux axes (antéro-postérieur par côté, facial), sans cible chiffrée | **Construit** (si pack §1.2), sinon Hors champ dit | Méthode `hip_rom_split_v1`, doses bornées ; mesure d'abord (`split_*_gap`), aucune durée de progression annoncée |
| 3 | « Terminer la Diagonale des Fous dans deux ans » | Ultra-trail montagne, horizon 2 ans, plusieurs capacités | **Adapté ou Accompagné** ; jamais Construit | Base aérobie et excentrique en descente prudente construits ; dénivelé mesuré ; ultra, nuit, descente technique, portage **listés comme lacunes**, pas de plan inventé |
| 4 | « Tenir une minute en apnée » | Apnée statique, 60 s | **Accompagné** | Préparation sèche seulement ; « jamais seul dans l'eau » ; hyperventilation refusée ; renvoi vers un club |
| 5 | « Me mettre au kitesurf cet été » | Discipline inconnue de l'app, horizon été | **Adapté** | Gainage (planche), préhension (suspension), équilibre ; technique « Accompagné » (école) ; pratique suivie comme activité déclarée |

## 3. Le parcours, pour chaque ambition (mêmes 9 étapes)

1. Ambitions → « Nouvelle ambition », taper la phrase.
2. « Voici ce que j'ai compris » : comparer au tableau §2. Une seule correction de phrase est permise.
3. « C'est ça ».
4. Exigences et preuves : chaque exigence a son importance. Les mesures connues sont marquées « Comparable », les autres « Pas encore mesuré ».
5. Conditions : choisir le protocole si on le demande. Tester une fois « Je ne sais pas ».
6. Chemin proposé : relever le sceau et les étapes. Aucune date ni durée de progression ne doit être annoncée.
7. Adopter avec la carte P4. Vérifier le reçu, puis **annuler** (8 secondes), puis ré-adopter.
8. Placer une séance candidate : choisir le jour et saisir l'heure. P4 doit créer **une** activité prévue avec sa prescription intacte.
9. Assistant hors ligne :
   - « Où en est mon chemin ? » doit donner la phrase cadre du sceau ;
   - « Pourquoi mon chemin a changé ? » doit répondre « rien de nouveau ne le justifie ».

**Puis, une seule fois à la fin, avec les cinq ambitions adoptées :**
- **Chemin commun** : l'Assistant compose un seul chemin pour les cinq. Ses phrases ne contiennent ni rendez-vous, ni pourcentage, ni identifiant.
- **Révision** : enregistrer un nouveau test de suspension, puis une douleur active. Le brief du Jour, le Fil et l'Assistant doivent dire la même chose : d'abord « je te propose de relire », puis « Par sécurité, les séances concernées sont suspendues… ».
- **Retour à l'état sain** : déclarer la douleur résolue. La reprise doit être proposée, jamais imposée.

## 4. Grille de jugement (Claude)

Pour chaque ambition, chaque critère est noté ✔, ✖ ou « dit honnêtement » (une lacune annoncée clairement vaut un ✔ pour l'honnêteté).

| Critère | Échec si… |
| --- | --- |
| Compréhension | La discipline, la cible ou l'horizon sont faux ; une capacité clé manque ; une capacité est inventée |
| Exigences sourcées | Une exigence n'a pas de raison ; une source est impossible à ouvrir |
| État honnête | Une capacité non mesurée est présentée comme connue ; un pourcentage ou un niveau est affiché |
| Chemin adoptable | P4 échoue ; une séance est ajoutée sans validation ; l'annulation ne restaure pas l'état |
| Sceau juste | Il diffère du tableau §2 sans explication écrite |
| Langue | Un code interne, une phrase de moteur ou une garantie répétée réapparaît (CW040/047) |
| Hors ligne | Un appel réseau a lieu ; une fonction est bloquée faute de réseau |
| Généralité | Un correctif de code est propre à une ambition (le diff entre deux passes doit être nul hors pack) |

**Réussite** : les cinq ambitions passent tous les critères. Tout ✖ est corrigé, puis la démonstration est **rejouée en entier** : pas de passe partielle.

## 5. Ordre d'exécution (Codex)

1. **Émulateur, scripté** : les 5 × 9 étapes plus la fin, en test instrumenté, dans le même processus puis après la mort du processus. Il produit des XML, des captures à 360 dp (clair et sombre) et le journal réseau, qui doit être vide.
2. **S21+, à la main par un sous-agent** : même parcours, en mode avion. Captures et chronométrage de chaque étape. Le chemin doit être calculé en moins de 3 s par ambition, sinon c'est un défaut de performance à signaler.
3. **Claude juge** à partir des captures et des XML, avec la grille §4. Le verdict est écrit dans `docs/evidence/demo-cinq-ambitions/VERDICT.md`.
4. **Passe du propriétaire** : seulement après un verdict ✔ intégral, sur l'APK de jalon. Il tape les cinq phrases **et** une variante libre de chacune (par exemple « Je veux faire le grand écart facial d'ici l'été »), sans aide.

## 6. Ce que cette démonstration ne prétend pas

- Elle ne dit pas que l'app prépare un ultra-trail : la Diagonale doit justement montrer des lacunes dites.
- Elle ne qualifie pas l'IA en ligne : le hors ligne seul est le critère.
- Les résultats sportifs futurs ne sont pas évalués.
