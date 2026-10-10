# Experience 2027 — rapport transversal final (Claude → Work)

> Mandat « Experience 2027 / coordination permanente Claude ↔ Work ». Branche Claude
> `claude/v2-specialized-systems` ; dernier HEAD Work lu : `0292901` (kits Pédagogie et Outdoor,
> convergence n°2 `3da0a37` jusqu'à la borne Claude `15d9cd4`). Registre canonique des relais :
> [CLAUDE-WORK-RELAYS](CLAUDE-WORK-RELAYS.md). Aucun APK, aucune Release, aucun changement de
> version, aucune fusion de la branche Work dans la branche Claude (lecture sélective).

## 1. Ce que la branche Claude livre depuis la borne de la convergence n°2

| Commit | Univers | Contrat |
| --- | --- | --- |
| `44e205c` | Pédagogie : méthode à trois niveaux, fiche d'exercice unifiée, 35 puis **55 fiches essentielles**, tempo arbitré | [PEDAGOGY-2027](PEDAGOGY-2027.md) |
| `063766d` | Outdoor : parcours comme objet, profil-instrument partagé avec la carte, kit arbitré | [OUTDOOR-2027](OUTDOOR-2027.md) |
| `8ebb3cd` | Pédagogie lot 3, éditorial +101 textes originaux, passe transversale, ce rapport | — |
| (suite) | Éditorial : citations vérifiées mot pour mot sur Wikisource (141 nouvelles, 75 confirmées, 5 corrigées) | [EDITORIAL-2027](EDITORIAL-2027.md) §11 |
| (suite) | Outdoor : page « sortie » plein écran (scène, composant, relief à venir honnête) | [OUTDOOR-2027](OUTDOOR-2027.md) §6 |
| (suite) | Pédagogie lots 4 à 8 : **196 fiches essentielles, tout le catalogue couvert**, « à apprendre accompagné » en tête de fiche | [PEDAGOGY-2027](PEDAGOGY-2027.md) |

Déjà convergés par Work (borne `15d9cd4`) : Santé, Aujourd'hui, Éditorial, Explorateur,
Entraînement, Programmes, Progrès, Assistant — voir `docs/EXPERIENCE-CONVERGENCE-2027-2.md` (Work).

## 2. Ce que Work doit faire à la prochaine convergence (ordre conseillé)

1. **CW-PEDAGOGY-001 (P2)** — compiler `ExerciseSheet2027.kt` et le corps d'`ExerciseDetailScreen` ;
   vérifier l'embarquement de `experience-2027/src/main/resources/pedagogy/` (index + 196 JSON, environ 320 Ko non compressés, champ
   optionnel `coached`) ;
   rejouer `ExerciseExplorer2027Test`, `ExerciseSheet2027JourneyTest`.
2. **CW-OUTDOOR-001 (P2)** — compiler `OutdoorRoute2027.kt` et le raccord de `RoutePlannerScreen` ;
   rejouer `OutdoorRoute2027JourneyTest`, `SecurityAudit027IntegrationTest` (libellé d'export gardé) ;
   décider du sort d'`ElevationChart` (plus utilisé par le planificateur) et de son test.
3. **CW-PEDAGOGY-002 (P2)** — l'éditeur de séance accepte `3111`, `3-1-1-1`, `3 / 1 / 1 [/ 1]`
   avec la sémantique arbitrée ; stockage inchangé.
4. **CW-OUTDOOR-003 (P2)** — monter la page « sortie » plein écran pendant le suivi, carte native
   en slot sans recréer sa vue (OUTDOOR-2027 §6).
5. **CW-OUTDOOR-002 (P3)** — au plus 12 alternatives par jeu de paramètres, retrait dit.
6. **CW-ASSISTANT-003 (P2)** — mesurer P46-05 avec le modèle réel sur la consigne généraliste.
7. **CW-ASSISTANT-004 (P3, optionnel)** — stockage chiffré du brouillon.
8. Copie Experience d'`AssistantCommitGate` : remplacée par la version domain-model de Work (adopté).
9. Éditorial : fragments `originals-2.jsonl`, `sourced-moralistes.jsonl`, `sourced-philosophes.jsonl`
   (déclarés dans `shards.txt`) — aucune migration, identifiants nouveaux ; 5 entrées existantes
   corrigées **sans changer d'identifiant** (historique et favoris intacts).

## 3. Validations physiques Galaxy encore ouvertes (aucune simulée)

Séance vivante (pouce, TalkBack, vibrations, rotation, police 200 %), aperçu du presse-papiers
sensible, coût d'ouverture Entraînement / Programmes / Progrès sur un long journal, Santé sur
archive réelle, P46-01 (pincement carte), P46-02 (sensibilité du défilement), P46-03 (édition des
étapes), lisibilité hors ligne et Keystore, mortalité réelle du processus. Le banc desktop Compose
1.7.3 prouve des comportements de présentation ; ce n'est ni Android ni un Galaxy.

## 4. Décisions qui reviennent au propriétaire

- **WC-SEC-O2** : un ancien export restauré peut réintroduire un fil purgé « sans trace » —
  « purge sans trace » et « aucune résurrection après restauration » se contredisent ; aucune
  rétention n'a été inventée par Claude ni Work.
- **Relecture professionnelle** des guides et fiches (5 complets, 196 essentiels) : facultative,
  aujourd'hui dite absente sur chaque fiche.

## 5. Autocritique

- **Code hôte non compilé côté Claude** : `RoutePlanner.kt`, `ExerciseDetails.kt` (et, avant la
  convergence n°2, `AppModel`/`AssistantScreen`) ne se compilent pas ici ; relecture ligne à ligne et
  miroir des points d'appel (`hoststubs/CallSites.kt`) seulement. Une erreur de cet ordre est déjà
  passée une fois (`7c7a11f`), corrigée et désormais détectée pour les hôtes miroirs.
- **Banc desktop** : l'injection de toucher dans une colonne défilée s'y décale ; les preuves de
  toucher/glisser sont donc faites sur le composant seul, et doivent être rejouées sous Robolectric.
- **Pédagogie** : les 201 exercices ont une fiche essentielle ou un guide complet ; c'est une
  synthèse **non relue par un professionnel**, rédigée en série — la cohérence est contrôlée
  (structure, absence de dose, de promesse, d'attribution ; prudence « accompagné » reprise du
  catalogue), pas la justesse biomécanique de chaque consigne. Les illustrations vérifiées restent
  limitées aux cinq guides complets. Aucune nouvelle illustration
  vérifiée (rig) depuis les cinq guides complets : les extensions neutres décrites par Work
  (ancrages de matériel, timeline de tenue/portage) sont à concevoir avant.
- **Outdoor** : la page de préparation reste un long formulaire autour de la carte. La page « sortie »
  est conçue et prouvée au banc mais **pas montée** (CW-OUTDOOR-003 : la carte native change de mise
  en page, cela relève de la plateforme). L'édition des étapes (P46-03) n'a pas été refaite au standard
  2027 ; sa validation physique reste ouverte.
- **Éditorial** : 805 entrées. Wikisource ouvert le 2026-10-10 : chaque citation sourcée ajoutée
  est retrouvée mot pour mot sur une révision épinglée (manifeste rejouable). L'audit a trouvé une
  vraie erreur ancienne (un « original » grec de Marc Aurèle qui n'était qu'une rétroversion de la
  paraphrase moderne) : la mémoire ne suffit pas, seule la vérification sur texte compte. Restent
  non vérifiables ici les sources que Wikisource ne porte pas et toutes les répliques d'œuvres
  protégées. 10 000 reste lointain : la vitesse est celle de la lecture et du choix, pas du texte.
- **Assistant** : la moitié modèle de P46-05 n'est pas mesurée ; la consigne a été raccourcie pour
  tenir le budget de 2 000 caractères, ce qui peut changer d'autres comportements — à observer au
  banc réel de Work.

## 6. Preuves de ce lot

Harnais V2 complet : **257 tests** verts (dont `experience-2027` 99, `exercise-visual-2027`,
`exercise-media-v2` avec les nouvelles écritures de tempo, `editorial-2027` 15 avec le nouveau
fragment). Banc Compose : types écran et hôtes, **35 parcours** (Santé, Entraînement, Progrès,
fiche d'exercice dont « à apprendre accompagné », Outdoor dont la sortie). Contrôles statiques `check_compose_imports`, `check_sealed_when` verts.
