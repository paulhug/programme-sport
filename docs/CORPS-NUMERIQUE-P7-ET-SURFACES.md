# P7 — Le Corps numérique, et la forme de P4, P6 et Atlas (27 octobre 2026)

Branche `claude/ux-entrainement-20261026`, PR brouillon paulhug/programme-sport#165. HEAD de départ vérifié : `284e8dc3`.

Contrats lus en lecture seule :

| PR | Contenu | Branche |
| --- | --- | --- |
| paulhug/programme-sport#181 | Actions P4 | `codex/experience-convergence-p4-20261027` |
| paulhug/programme-sport#180 | P6 v2 | `grokbot/p6-v2-fil-du-temps-2027` |
| paulhug/programme-sport#179 | Atlas P9 v2 | `grok/atlas-p9-terrain-20261027` |

Aucun de ces moteurs n'est modifié ni fusionné ici.

## 1. Le Corps numérique (fonctionnel, données réelles)

**Accès :**
- **Espace Corps :** il s'ouvre sur le sous-onglet **Corps**, puis Santé et Progrès.
- **Destination « Santé »** (depuis un hub ou une mesure) : elle ouvre toujours Santé.
- **Depuis Jour :** le détail du Corps vivant propose « Traverser le temps dans le Corps numérique ».

### Quatre couches, quatre natures, jamais confondues

| Couche | Ce qu'elle montre | Nature dite | Ce qu'elle n'est pas |
| --- | --- | --- | --- |
| **Sollicitation** | Séries du journal × rôle anatomique (principal 1, secondaire ½, stabilisateur ¼), par région | *Estimation* ; la figure est **hachurée** | Ni une fatigue ni une récupération |
| **Charges** | Charges **déclarées** par exercice, par région, et leur évolution | *Déclaré* | Pas une force mesurée |
| **Mobilité** | Séries d'exercices de mobilité réellement faites | *Pratique* | **Aucune amplitude mesurée** : le catalogue n'a aucun test de mobilité, et l'écran le dit |
| **Douleurs** | Douleurs déclarées, actives (rose vif) ou passées (atténuées), avec leurs restrictions en mots | *Déclaré* | Pas un diagnostic. Une zone non reconnue est comptée et dite, jamais placée au hasard |

La couche affichée est toujours nommée dans l'en-tête de l'instrument, même si sa puce sort de l'écran en grand texte.

### Le temps comme dimension

- **La fenêtre :** 7 jours, 30 jours, 3 mois, 12 mois ou tout. On remonte avec « ‹ Avant » et on revient avec « Après › », sans jamais dépasser aujourd'hui.
- **« Comparer à la période d'avant » :** l'écart s'affiche en flèches sur la liste des régions (↑ en hausse, ↓ en baisse, = stable, + nouveau, − absent, avec la valeur d'avant). Il n'y a pas de second corps qui encombrerait l'écran.
- **Sur « Tout »,** il n'y a pas de période d'avant, donc aucune flèche n'est affichée. Ce défaut a été trouvé par le parcours de test et corrigé.
- **« Voir cette période dans le Fil » :** ce bouton ouvre le Fil du temps à la date de la fenêtre.
- **Pendant un recalcul,** l'ancienne figure s'estompe et affiche « Lecture… ». Une couche n'est jamais affichée sous le nom d'une autre.

### Du muscle vers l'histoire sportive (une région)

Toucher une région ouvre son histoire, tirée du moteur anatomique réel (`AnatomyV2`, régions larges de la taxonomie). Elle contient :

- **la dernière exposition** et le nombre de séances qui l'ont sollicitée ;
- **les exercices du journal**, avec leur rôle, la dernière série, la meilleure charge déclarée et l'évolution d'une séance à l'autre ;
- **les séances**, à leur date, avec « Situer dans le Fil » ;
- **les douleurs et restrictions** déclarées sur la région ;
- **les objectifs qu'elle sert**, ceux dont l'exercice cible la sollicite ;
- **à venir :** les séances proposées dont le plan réel la sollicite ;
- **à découvrir :** les exercices du catalogue qui l'ont comme muscle principal ;
- **ce qui n'est pas mesuré :** fatigue, récupération, mobilité, charge inconnue.

**Retour à la région d'origine.** Une fiche exercice, un bilan de séance, un objectif ou l'aperçu d'une séance à venir, une fois refermés, rouvrent la même région. Le parcours de test le vérifie pour la fiche et pour le bilan.

## 2. P4 — La forme des actions (`ActionCard2027`, `ActionPresentation`)

Une action se lit comme une **transformation** : le verbe, l'objet, puis chaque champ **avant → après** en deux pastilles.

| Phase | Cadre | Ce qu'elle dit |
| --- | --- | --- |
| Préparée | Braise pointillé | « PRÉPARÉ · RIEN N'EST ÉCRIT ». Ce qui est conservé. « Lu à l'instant dans ton journal. Si l'objet change avant ta validation, rien ne sera écrit. » Boutons **Valider** / **Pas maintenant** |
| Écriture | Pointillé | « Écriture dans ton journal… ». Des mots seulement, aucun faux avancement |
| Faite | Or plein | L'avant est barré et le reçu affiché. **Annuler (8 s)**, avec un anneau qui se vide pendant la fenêtre réelle ; puis « La fenêtre d'annulation est close » |
| Annulée | Neutre | « Annulé : … retrouve son état d'avant » |
| Refusée | Erreur | « RIEN N'A ÉTÉ ÉCRIT », avec la raison du moteur |

**Ce qui n'apparaît jamais :**
- aucun numéro de révision ;
- aucun fuseau horaire brut ;
- aucun identifiant ;
- aucune boîte de dialogue Material.

**Lecture des textes actuels.** `ActionPresentation.fromDraftStrings` lit les textes actuels de `ActionDraft.before` / `after` (formats de `Repository.prepareAction`, PR #181). Le contrat C-10 demande à Codex de fournir directement des champs structurés.

## 3. P6 — Comparer plusieurs avenirs (`FuturesCompare2027`, `FutureComparison`)

**Ce qu'on voit :**
- **Deux rivières hebdomadaires superposées :**
  - « Tel qu'il est », avec le prévu en contour plein et le proposé en pointillé ;
  - l'hypothèse choisie, en **fantôme** violet de balayage.
- **Une légende en cinq états :** accompli, prévu, proposé, sous hypothèse, non calculable.
- **Une hypothèse refusée, ou non calendaire,** n'a aucune barre : une bande hachurée « non calculable » la remplace, avec la phrase du moteur.
- **« Pourquoi elles divergent » :** chaque écart dit sa cause, tirée des lectures `FutureArm` elles-mêmes :
  - séance retirée ou ajoutée, avec la date ;
  - statut d'objectif qui change (« Semi : couvert → non couvert aujourd'hui ») ;
  - calendrier lu autrement ;
  - propositions sans date ;
  - refus.
- **La provenance,** et un rappel : « Une hypothèse n'est ni un fait ni un engagement : l'adopter passera par une action préparée et validée. »

**Le Fil affiche la comparaison dès que l'hôte lui passe au moins deux lectures** (`LifeThreadData.arms`). Tant que l'adaptateur de Codex n'est pas relié, il affiche honnêtement « Le simulateur … n'est pas encore relié ».

**Captures :** elles utilisent des **fixtures synthétiques** marquées en tête de chaque planche (`09-…-SYNTHETIQUE-…`). Ce ne sont pas des données sportives.

## 4. Atlas — Le ruban de terrain (`TerrainRibbon2027`, `AtlasRibbon`)

Un parcours se lit comme un **ruban** à l'échelle de ses tronçons.

**Les états des tronçons :**
- **Parcouru :** plein vert.
- **En partie :** demi-teinte.
- **À l'envers :** ambre.
- **Non parcouru :** contour.
- **Non prouvé :** hachures. Ce sont les causes du moteur, par exemple un trou de temps ou une précision insuffisante.

**Ce que le ruban montre aussi :**
- **la pente** de chaque tronçon, en petite marche au-dessus, jamais une altitude inventée ;
- **le résumé**, par exemple « La trace et l'itinéraire divergent · 56 % du tracé prouvé · 1 tronçon sans preuve » ;
- **le temps actif**, ou « temps actif non prouvé » ;
- **le détail d'un tronçon**, en le touchant ;
- **« Ce que la trace ne prouve pas ».**

**Le fantôme** ne parle d'écart (« 14 s d'avance sur la sortie de référence ») que pour `TIME_DELTA`, posé à sa distance mesurée. Sinon il dit pourquoi il se tait : chemin différent, dénivelé divergent, interruption GPS, pause, ou non mesuré.

**Les types reprennent mot pour mot** `AtlasFollow.Report` et `AtlasGhost.Frame` (PR #179). Codex les remplit (C-12).

## 5. Finition

| Point | Résultat |
| --- | --- |
| « Gastrocnémien » coupé à 200 % (bandeau du Copilote) | Le nom a sa propre ligne, et les titres utilisent la césure française avec équilibre des lignes (`readable()`). Même traitement pour l'en-tête de la lentille, les avenirs et l'histoire de région |
| Nom d'avenir et calendrier qui se chevauchent | Sur deux lignes |
| Évolution qui écrasait le nom d'exercice à 200 % | Placée sous le nom |
| Couche Douleurs invisible sur la figure | Teintes dédiées dans la palette « hologramme » : douleur active, passée, zone choisie |
| Destination « Santé » qui tombait sur le Corps numérique | Corrigée |
| Comparaison inventée sur « Tout » | Corrigée |

## 6. Tests

**JVM :**

| Test | Résultat | Ce qu'il couvre |
| --- | --- | --- |
| `DigitalBodyTest` | 4/4 | Couches, comparaison, mobilité honnête, douleurs, histoire de région, navigation temporelle |
| `SyntheticSurfacesTest` | 4/4 | Fixtures synthétiques : divergences, refus non calculable, action sans jargon, ruban et fantôme |
| `LifeTimelineTest` | 6/6 | — |
| `CopilotSurfacesTest` | 8/8 | — |

**Application réelle :** `DigitalBodyJourneyTest` 5/5, sur deux ans de séances réelles.
- Couches, fenêtres, comparaison et remontée dans le temps.
- « Tout » sans flèche.
- Région ouverte, puis fiche exercice et retour à la région ; bilan de séance et retour à la région.
- Journal vide, animations réduites.
- Clair, sombre et 200 %.

**Composants :** `SurfacesSyntheticTest` 9/9 (actions, avenirs, Atlas, en clair, sombre et 200 %).

**Régression :** 568 tests sur 45 classes, puis la navigation relancée.
- 2 échecs, présents déjà sur la base : `ExperienceConvergence.todayPhrase` et `HealthIntegration.anArchivedAssociation…`.
- La suite complète n'a pas été relancée.

**Planches :** dans `docs/contracts/previews/ux-refonte-totale-20261026/`, les planches `08-corps-numerique-{clair,sombre,grand}.png`, `09-actions-avenirs-atlas-SYNTHETIQUE-{clair,sombre,grand}.png` et `06-intelligence-lentille-grand.png` (régénérée).

## 7. Contrats pour Codex (relais CW-UX27-007)

- **C-10 — Actions P4 structurées et phases.**
  - `ActionDraft` expose `objectFr`, `changes: List<(labelFr, beforeFr, afterFr)>` et `keptFr`, en mots et sans révision.
  - L'hôte relie `AppModel.actionDraft` à `ActionPresentation.prepared`.
  - `confirmCapabilityAction` passe par `writing`, puis `done(receipt)` ; une erreur donne `refused(raison)`.
  - `journalUndo` alimente `undoSecondsLeft` à la seconde ; l'annulation passe par `undoing`, puis `undone`.
  - La carte remplace le dialogue Material de revue, partout : lentille, Copilote, objectif, planning.
- **C-11 — Avenirs.**
  - L'adaptateur `SimulationReport → FutureArm` (la correspondance de P6 v2 le prouve champ par champ) alimente `LifeThreadData.arms` : la lecture actuelle d'abord, puis les hypothèses.
  - Le calcul se fait hors du fil principal.
  - Les hypothèses proposées sont celles du moteur, dans les mots de leur `label`.
  - Adopter une hypothèse passe par C-10.
- **C-12 — Atlas.**
  - `AtlasFollow.Report` et `AtlasGhost.Frame` donnent `AtlasReading`. Les `GeoCause` deviennent des phrases ; les identifiants restent `route#index#mètre`.
  - **Placement :** sous la carte, dans le détail d'une sortie enregistrée (trace contre itinéraire) et dans le détail d'un itinéraire (fantôme de la dernière sortie sur le même chemin).
  - Le ruban est le composant de lecture. La carte garde la trace colorée par le même état de tronçon.
- **C-13 — Lectures anatomiques.**
  - Un **catalogue de tests de mobilité**. Sans lui, la couche Mobilité restera une pratique, jamais une mesure.
  - `Pain.zone` écrit en `StructureId` canonique.
  - Un `exerciseTarget` renseigné quand un objectif porte sur un exercice.
  - Une lecture « charge déclarée par exercice et par semaine » exposée par le moteur, si Codex souhaite la mutualiser avec Progrès.
- **C-14 — Mesures S21+.**
  - `DigitalBody.scene`, puis `compileHolo`, sur 5 ans de journal : cible inférieure à 150 ms hors du fil principal.
  - Changement de couche ou de fenêtre perçu en moins de 250 ms.
  - Ouverture d'une région en moins de 100 ms.
