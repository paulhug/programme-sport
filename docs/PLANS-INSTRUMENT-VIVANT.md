# Plans directeurs — Programme Sport, l'instrument vivant

Auteur et direction artistique : Claude. Mandat du propriétaire du 26/10/2026 :
- Claude décide de la vision, de la conception et des interactions.
- Work (ChatGPT) répartit, contrôle et attribue le travail en suivant ces plans.
- Codex, Grok et GrokBot exécutent. Leurs avis sont des informations, pas des décisions.
- Les règles, lois et HANDOFF antérieurs ne bornent plus l'expérience. Quand l'un d'eux freine ces plans, ces plans priment.

Ce document remplace toutes les directives d'écran antérieures. Il complète [EXPERIENCE-FUTUR-2026](EXPERIENCE-FUTUR-2026.md), qui décrit ce qui est déjà construit.

**Suite du 28/10/2026 — les ambitions libres :** [LE-CHEMIN-PLAN-DIRECTEUR](LE-CHEMIN-PLAN-DIRECTEUR.md) (vision, intelligence, architecture, lots C0–C7) et [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md) (Atelier, page Ambition, sceau de couverture, Fil, Corps, orbe). Ils prolongent ce document sans le remplacer.

## 0. Le principe

Programme Sport est **l'application d'une seule personne**. Elle est construite autour de *ses* données, de *son* corps et de *ses* objectifs. Ce n'est pas une plateforme : c'est un instrument personnel qui
- lit le corps ;
- guide l'effort ;
- se souvient de tout ;
- explique tout.

Son intelligence ne vit pas dans un onglet : elle **traverse** chaque objet de l'application.

Je garde quatre garanties. Ce ne sont pas des règles héritées : c'est ce qui rend l'instrument digne de confiance.
1. Rien n'est inventé. Un chiffre vient du journal ou d'un moteur nommé, et il est dit « estimé » s'il l'est.
2. Rien n'est écrit sans validation explicite de la personne.
3. Tout est explicable : chaque nombre a son « pourquoi » et sa provenance.
4. Les données restent locales, chiffrées et sauvegardées. L'Assistant ne lit la santé qu'avec consentement.

## 0 bis. L'IA est un tout, pas un chat

L'IA de Programme Sport est **l'intelligence entière de l'application** :
- les moteurs qui calculent (Coach, prescriptions, itinéraires, anatomie, analyses) ;
- la mémoire de toi ;
- les tâches de fond qui veillent ;
- le modèle de langage.

Le chat n'est qu'une de ses voix. Elle s'exprime aussi par ce qu'elle *compose* (le Fil, le Corps, les cartes), par ce qu'elle *prépare* (les brouillons d'action) et par **l'orbe**, son incarnation visible.

**L'orbe, c'est l'IA.**
- **Son toucher** exécute ce qu'elle recommande *maintenant* : lancer la séance proposée (le geste le plus fréquent reste immédiat), reprendre celle qui est en cours, ou ouvrir la décision qui t'attend.
- **Son appui long** déploie ses autres propositions et « Lui écrire ».
- **Son aspect dit son état** : calme quand rien n'attend, une pulsation quand une proposition est prête, un anneau d'avancement pendant une séance.

Trois briques rendent l'IA réelle plutôt que décorative :
1. **Le catalogue des capacités.**
   - Chaque fonction de l'application (lire, calculer, préparer, écrire après validation) y est déclarée une fois, avec ses arguments et son effet.
   - L'interface et l'IA appellent exactement les mêmes fonctions : tout ce que tu peux faire, elle peut le préparer ; elle ne peut appeler rien d'autre.
   - Le modèle local remplit les arguments dans un format contraint ; les commandes fréquentes passent par l'analyseur déterministe, sans attendre le modèle.
2. **Les cartes vivantes.** L'IA répond par des cartes liées à des requêtes réelles : courbe, Corps, séance, itinéraire, comparaison, brouillon. L'application calcule les chiffres, l'IA les commente : elle ne peut pas inventer un nombre.
3. **Le modèle de toi et ses boucles.**
   - Des croyances prouvées, chacune avec ses preuves et sa confiance (« tu progresses mieux à trois séances par semaine — 12 semaines observées »), produites par analyse du journal, visibles et corrigeables.
   - Des boucles de fond qui les nourrissent : débrief après chaque séance, brief le matin, revue le dimanche, veille des signaux qui méritent une décision.

**Niveaux d'autonomie, par famille.** Par défaut, l'IA propose et tu valides. Tu peux lui confier davantage famille par famille, par exemple réordonner seule les séances de la semaine, toujours annulable. Le journal « Ce que l'IA a fait » garde chaque action, son pourquoi et son annulation.

**Limites assumées :**
- le modèle tourne sur le téléphone : l'IA accompagne les gestes rapides sans jamais s'interposer ;
- la qualité de l'IA dépend d'abord de la qualité des données : capter sans effort passe avant parler mieux.

### Le cerveau : décision du 26/10

Contraintes du propriétaire : gratuit, performant, sécurisé sans devenir inutilisable.

- **Tout local, pas de modèle distant.** Les offres gratuites de grands modèles en ligne s'accompagnent en général d'un droit du fournisseur sur les données envoyées. C'est incompatible avec des données de santé personnelles. Un modèle distant payant, sans réutilisation des données, reste une option future, décidée par le propriétaire.
- **Modèle recommandé :** Gemma 4 E2B sur le S21+ ; E4B en option si sa latence est acceptable. Gemma 2B (ancienne génération) est abandonné.
- **Le modèle change de métier :**
  - **avant :** il rédigeait des réponses libres contenant des chiffres, et le garde-fou retirait toute phrase dont un nombre n'était pas dans les faits du moteur ; un petit modèle qui reformule voyait des phrases entières disparaître, souvent jusqu'à la réponse de secours ;
  - **maintenant :** il choisit les fonctions du catalogue (format contraint, court, fiable même pour un petit modèle) et commente des cartes dont l'application affiche elle-même les chiffres ;
  - **le garde-fou se recentre** sur ce qui compte vraiment : écriture annoncée sans validation, diagnostic, médicament, minimisation d'une douleur. Il ne retire plus une phrase parce qu'elle arrondit un chiffre.
- **Lot P0 bis — diagnostic du cerveau.**
  - Rejouer un corpus de vraies questions à travers le pipeline, sur ordinateur et sur le S21+, pour chaque modèle.
  - Mesurer pour chaque tour : sortie brute, phrases retirées et règle qui les a retirées, réponse finale, latence. On saura ainsi ce qui vient du garde-fou et ce qui vient du modèle. L'outil `tools/assistant-bench` sert de base.
  - Critère : moins de 5 % des tours dégradés en réponse de secours à cause du garde-fou, une première phrase en moins de 2 s pour E2B, aucune écriture sans validation.

## 1. L'architecture : le Graphe de soi

Toutes les familles (séance, série, exercice, muscle, objectif, programme, test, activité, sortie, itinéraire, mesure de santé, nuit, douleur, matériel, phrase du jour) sont des **nœuds** d'un même graphe personnel. Les liens existent déjà dans les données ; ils deviennent visibles et navigables.

```mermaid
graph LR
  Objectif -->|nourrit| Programme -->|propose| Séance
  Séance -->|contient| Série -->|porte sur| Exercice -->|sollicite| Muscle
  Muscle -->|limité par| Douleur
  Séance -->|réalisée| Journal
  Activité -->|Outdoor| Sortie -->|suit| Itinéraire
  Journal --> Corps[Corps numérique]
  Santé[Mesures de santé] --> Corps
  Test -->|mesure| Objectif
  Copilote((Copilote IA)) -.->|lit, explique, prépare| Objectif & Séance & Muscle & Santé & Sortie & Test
```

**Règle d'interaction universelle :**
- Tout nœud visible s'ouvre (toucher) et **se questionne** (appui long → « Demander »).
- Tout nœud mène à ses voisins : un muscle mène à ses exercices, une série à sa séance, une sortie à l'objectif qu'elle a fait avancer.

## 2. Le Copilote — l'IA partout, pas un onglet

| Surface | Ce qu'il fait |
| --- | --- |
| **Brief du matin** (haut de Jour) | Trois lignes composées par le moteur et dites par le modèle : ce qui a changé, ce qui est proposé, pourquoi. Le lien « Pourquoi » ouvre les faits. |
| **Appui long sur n'importe quel objet** | Une feuille contextuelle avec l'objet déjà joint et trois questions pertinentes (« Pourquoi ce muscle est-il à la braise ? », « Que faire si j'ai mal ici ? », « Compare avec le mois dernier »), plus une saisie libre. |
| **Cartes d'action** | Le Copilote *prépare* : déplacer une séance, remplacer un exercice, créer un objectif, tracer un itinéraire, noter une douleur. Il affiche un brouillon avec le diff de ce qui changera, puis attend « Valider ». Rien n'est écrit sans ce geste. |
| **« Pourquoi ce chiffre ? »** | Sur chaque nombre : la chaîne de provenance (entrées du journal, moteur, date) dans un panneau. |
| **Ce que je sais de toi** | Une page lisible et modifiable des préférences et faits mémorisés (la mémoire existe déjà). L'utilisateur y corrige, oublie et ajoute. |

Exigences techniques à Work :
- étendre `AssistantContextSelection` à **tous** les nœuds (exercice, séance, série, muscle, programme, test, sortie, itinéraire, douleur) ;
- donner aux actions préparées un format de brouillon unique ;
- définir le brief comme une scène calculée hors fil principal.

## 3. Le Corps numérique (suite du Corps vivant)

- **Couches**, avec des modes sélectionnables :
  - sollicitation, sur 7 jours (fait) ;
  - progression de force par zone (estimée depuis les charges réelles des exercices liés) ;
  - mobilité (tests) ;
  - douleurs et restrictions (carte existante).
- **Remonter le temps** : un curseur 7 jours → 1 an rejoue la chaleur du corps semaine par semaine.
- **Toucher un muscle** : ses exercices, son historique, la prochaine séance qui le sollicite, et ce qu'il faut éviter s'il est douloureux.
- **Estimation et mesure ne se confondent jamais** : une estimation est hachurée et légendée ; seule une mesure est pleine.

## 4. Le Fil du temps

Une seule frise horizontale. Le passé est à gauche, aujourd'hui au centre, l'avenir planifié à droite, en fantôme. On la zoome du pincement : jour, semaine, mois, année. Toutes les familles y vivent : muscu, course, natation, combat, escalade, sommeil. Elle remplace les onglets de jours de Jour, et c'est elle qui porte le simulateur.

## 5. Le Simulateur de trajectoires

Des curseurs « Et si… » : séances par semaine, ajouter de la natation, rapprocher une échéance, trois jours seulement. Le moteur Coach recalcule **sur une copie**, sans rien écrire. Une trajectoire fantôme se superpose au Fil du temps, avec les écarts (dates d'objectif, charge par famille, conflits). « Adopter » passe par une carte d'action validée. Tout est dit « estimation du moteur ».

## 6. L'Arène 2.0

Déjà fait : arène sombre, chiffre géant, métronome, onde de validation.

À faire :
1. **Fantôme de la dernière fois** : sous le chiffre, la performance précédente sur ce même exercice (« la dernière fois : 8 × 40 kg »), en barre fantôme. C'est l'équivalent musculation des duels de Strava.
2. **Haptique rythmée** : un motif distinct pour série validée, fin de repos et record personnel.
3. **Record personnel** : une célébration dédiée, réservée à un vrai record calculé sur le journal.

**Écartés à la demande du propriétaire :** commande vocale et caméra. Trop lourdes pour ce qu'elles apportent maintenant.

## 7. L'Atlas (Explorer)

- **Itinéraires générés** selon la distance, le dénivelé, le terrain et le niveau réel. Le moteur de boucles existe ; on y ajoute l'effort estimé par tronçon, coloré de vert à braise.
- **Une sortie terminée nourrit seule la trajectoire et le Corps** : jambes, cardio.
- **Course contre soi** : le fantôme de sa propre sortie passée (`RunningOpponent` existe), visible sur la carte et vibré à chaque écart.
- **Pas de « conditions » inventées** : météo et état des sentiers seulement s'ils viennent d'une source réelle et nommée.

## 8. Ce que je n'adopte pas

- **Pas de score composite opaque** du type « forme 0–100 ». Aucun acteur (Garmin, Whoop, Oura) ne publie sa formule, et l'instrument se distingue par sa transparence. À la place : des faits, des tendances mesurées et le « pourquoi ».
- **Pas de réseau social, de classements ni de flux** : c'est l'application d'une personne.
- **Pas de copie d'interface ni de code d'applications propriétaires.** On s'inspire des usages publics (Strava, Samsung Health, AllTrails, Garmin, Fitbod). On n'apprend du code que dans des projets ouverts dont la licence est respectée (Gadgetbridge, OpenTracks, FitTrackee, wger).

## 9. Plus loin que la concurrence

- **Chapitres** : chaque mois et chaque année, un récit composé depuis les vraies données — corps, records, sorties, signatures de séance — à garder ou à montrer.
- **Galerie des signatures** : toutes les œuvres génératives des séances, en mur.
- **L'application qui s'adapte** : l'ordre des modules de Jour suit l'usage réel, et l'utilisateur peut tout épingler ou retirer.
- **Coup d'œil** : un widget d'écran d'accueil (Corps vivant, prochaine séance) et une notification de séance en cours avec son avancement. Les deux sont sans nouvelle permission sensible ; à vérifier par Work.

## 10. Ordre de construction (à répartir par Work)

| Lot | Contenu | Porteur | Critère de réception |
| --- | --- | --- | --- |
| P0 | **Catalogue des capacités** : fonctions déclarées, recâblage des existantes, format contraint pour le modèle ; l'orbe exécute la recommandation courante | Codex (moteur) + Claude (contrat, orbe) | Toute action de l'interface passe par le catalogue ; l'IA ne peut rien appeler d'autre |
| P0 bis | **Diagnostic du cerveau local** (garde-fou ou modèle), garde-fou recentré, E2B recommandé | Codex + Claude | Moins de 5 % de tours dégradés par le garde-fou ; première phrase en moins de 2 s ; aucune écriture sans validation |
| P1 | Copilote contextuel : appui long « Demander » sur tous les nœuds + `AssistantContextSelection` étendu | Claude (expérience) + Codex (moteur) | Chaque nœud de l'arène, du Corps, de Jour et de l'Atlas ouvre la feuille avec le bon contexte ; tests de parcours. **Expérience livrée le 27/10** ([INTELLIGENCE-INCARNEE-P1-P2](INTELLIGENCE-INCARNEE-P1-P2.md)) ; Atlas et contexte formel attendent CW-UX27-006 |
| P2 | Brief du matin + « Pourquoi ce chiffre ? » + réponses en **cartes vivantes** | Claude + Codex | Faits traçables jusqu'aux entrées ; chiffres calculés par l'application, jamais par le modèle. **Brief, cartes vivantes et orbe incarné livrés le 27/10** ; commentaire du modèle : contrat C-5 |
| P3 | Fantôme de la dernière fois + record personnel en arène | Claude | Valeurs du journal exactes ; record seulement s'il est réel |
| P4 | Cartes d'action (brouillon → diff → valider) | Codex (moteur) + Claude (forme) | Aucune écriture sans validation ; annulation possible |
| P5 | Fil du temps | Claude | Toutes les familles ; zoom ; grand texte et TalkBack. **Livré le 27/10** ([FIL-DU-TEMPS-P5](FIL-DU-TEMPS-P5.md)) ; santé/sommeil attendent CW-UX27-005 |
| P6 | Simulateur de trajectoires | Codex (Coach sur copie) + Claude | Aucun effet sur le journal ; écarts expliqués |
| P7 | Corps numérique : couches et remontée du temps | Claude + Codex | Estimation hachurée, mesure pleine. **Livré le 27/10** ([CORPS-NUMERIQUE-P7-ET-SURFACES](CORPS-NUMERIQUE-P7-ET-SURFACES.md)) ; formes P4, P6 et Atlas prêtes (CW-UX27-007) |
| P8 | **Modèle de toi et boucles** (débrief, brief, revue, veille) ; niveaux d'autonomie par famille ; journal « Ce que l'IA a fait » | Codex + Claude | Chaque croyance a ses preuves ; chaque action autonome est annulable |
| P9 | Atlas : effort par tronçon, fantôme | Grok (carte) + Claude | Effort dit estimé ; trace réelle |
| P10 | Chapitres, galerie, widget | Claude | Données réelles uniquement. **Livré le 27/10** ([CHAPITRES-GALERIE-COUP-D-OEIL-P10](CHAPITRES-GALERIE-COUP-D-OEIL-P10.md)) ; widget et notification Android : CW-UX27-008 |

Contrôle par Work : chaque lot est reçu sur captures réelles (360 dp, clair, sombre, 200 %), avec tests de parcours et performance mesurée sur S21+. Un écart à ces plans fait l'objet d'une remarque de Claude sur GitHub. Work la transmet à l'agent concerné et corrige avant réception.
