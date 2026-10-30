# Revue des états vides — 30 octobre 2026

Auteur : Claude, directeur de l'expérience. Décision **D-16** du registre de [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) §0. Relais **CW-UX27-018**.

**Méthode.** Journal vide, base #243 + mes commits, Robolectric API 34, 411 dp, clair. Onze premiers écrans capturés par `EmptyStatesTourCaptureTest` (activé par `EMPTY_TOUR=1`, captures et arbre sémantique dans `app-ui/build/screenshots/empty-*`). C'est ce que voit une personne qui installe la bêta. Rien n'est qualifié sur appareil.

## Ce qui est déjà bon

- **Jour** : brief honnête (« Ton journal est vide : rien ne mérite encore de t'interrompre »), corps au repos qui dit qu'il s'allumera.
- **Le Fil** : « Ton fil commence aujourd'hui », brouillard au-delà du planning.
- **Chapitres** : « Aucun chapitre encore… Rien n'est inventé pour remplir la page. »
- **Entraîner · Séances** : une vraie première séance proposée (prise de repères), complète.
- **Exercices** : 203 fiches consultables, recherche.
- **Assistant** : « Comment puis-je t'aider ? », modèle absent dit clairement avec son remède.
- **Explorer** : le fond de carte désactivé est dit, avec « Afficher » (consentement réseau).

## Corrigé par Claude dans ce lot

| Écran | Défaut | Correction |
| --- | --- | --- |
| **Corps numérique** | Journal vide : toutes les commandes de temps (fenêtre, avant/après, voyage, comparaison) sur un corps éteint ; la même phrase affichée deux fois sous l'instrument | Les commandes de temps se taisent tant que le journal est vide ; une phrase (« Ton corps s'allumera avec ta première séance enregistrée. Avant, rien n'est estimé. ») et deux gestes réels : « Faire un test de repère », « Signaler une douleur ». Le résumé n'est plus répété quand il est identique à la phrase d'absence. |
| **Progrès** | « Votre histoire commence ici », « vos repères » dans un univers qui tutoie | Tutoiement. |
| **Jour · titre de la semaine** | Une citation (Skyrim) se lisait comme adressée à la personne, au masculin ; rien ne disait que c'était une citation | La source est écrite sous la citation : « titre de la semaine · Ralof — The Elder Scrolls V: Skyrim (2011) ». |

## Délégué (relais CW-UX27-018)

| Écran | Défaut | Décision | Porteur |
| --- | --- | --- | --- |
| **Santé** (archive absente) | « Archive santé indisponible » se lit comme une panne alors que rien n'a encore été connecté | Dire « Aucune donnée Santé pour l'instant » et proposer **une** action : « Connecter une source » (ouvre la synchronisation). « Indisponible » reste réservé à une vraie erreur de lecture. | GLM |
| **Santé** (accueil) | La carte « Ton corps · 7 derniers jours » (charge sportive estimée) ouvre l'univers Santé | La charge sportive vit dans Jour et dans Corps. **Santé ne montre que des mesures de santé** : retirer cette carte de l'accueil Santé. | GLM |
| **Entraîner · Programmes** | Vouvoiement (« Ce que vous suivez… », « vos premières séances ») ; bouton « Retour » sur un sous-onglet, qui n'est pas une page dont on revient | Tutoiement ; pas de « Retour » quand l'écran est un sous-onglet de l'espace Entraîner. | MiniMax (au prochain passage sur cet écran) |

## D-16 — Le registre : tutoiement partout

L'application **tutoie**. C'est un instrument personnel ; les surfaces récentes (orbe, Fil, Corps, Assistant, brief, Paramètres) tutoient déjà. Constat chiffré : environ 700 textes vouvoient encore, surtout sur les écrans anciens.

- **Règle** : tout texte nouveau ou modifié tutoie. Un agent qui touche un écran convertit les textes de cet écran au passage, et met à jour les tests qui les citent.
- **Pas de conversion massive** en un seul lot : elle toucherait tous les domaines à la fois et créerait des conflits avec les travaux en cours.
- **Exceptions** : les citations éditoriales restent dans leur langue d'origine ; les textes juridiques ou de consentement système restent tels que la plateforme les impose.
- Avant la bêta : les écrans du parcours de référence (Jour, aperçu, arène, bilan) et les états vides doivent être au tutoiement.

## Suite — parcours de référence au tutoiement (30/10, relais CW-UX27-019)

**Fait** : 112 textes convertis sur Jour, l'aperçu, l'arène, l'adaptation en direct, le changement de séance, les corrections et le bilan (`app-ui` : Today2027, Training2027, Training2027Host, TrainingHome2027, TrainingPages2027, LiveSessionEditor, SessionChange, SessionChangeSheet, SessionCorrections, SessionSwitch2027, SessionSwitchHost ; `experience-2027` : TodayComposer, DecisionExplainer, TrajectoryExplainer, SessionGuide, OnDemandWords, PlanPreview, SessionSwitch, SetDraft, TrainingCues, TrainingHome, TrainingPrescription, TrainingReport, TrainingSession). Les formules genrées ont été évitées (« Reprends quand tu veux », pas « quand tu es prêt »).

**Volontairement laissé** : les détecteurs qui reconnaissent une phrase du moteur (`OnDemandPhrases`, `TrajectoryExplainer.blocker`) et **les phrases produites par `engine-core`** (raisons du Coach, notices de volume, refus : environ 130). Elles apparaissent encore au vouvoiement dans l'aperçu. Elles doivent être converties **en même temps que leurs détecteurs**, dans un lot dédié, par le porteur du moteur sportif.

## Studio de séance (30/10, relais CW-UX27-021)

**Constat** : le Studio avait déjà reçu sa refonte 2027 (coque à onglets `Studio2027`, textes honnêtes). Une réécriture complète aurait coûté cher, avec un risque réel et presque aucun gain pour la bêta. Deux défauts réels, corrigés :
- **Hiérarchie de l'état vide** : la carte récapitulative occupait la moitié de l'écran (bouton d'enregistrement désactivé, option de prise de repères et son explication) avant tout contenu. Elle se réduit désormais au nom et à une phrase tant que rien n'est composé ; à 360 dp, « Choisir un mouvement » et la recherche sont visibles sans défiler.
- **Tutoiement** du Studio (`Studio2027`, `StudioScene2027`, textes du composeur dans `Screens.kt`).

**Noté pour plus tard, sans urgence** : quand une séance existe, la carte récapitulative reste lourde et porte une action destructive (« Supprimer ce modèle enregistré ») qui appartiendrait plutôt à l'onglet Modèles.

Outil : `EmptyStatesTourCaptureTest.tourOfTheSessionStudio`. Robolectric ne capture pas une fenêtre de dialogue par `captureToImage` ; les captures fiables du Studio restent celles de `StudioCaptureTest` (`build/screenshots/studio/`).

## Phrases du moteur sportif au tutoiement (31/10, relais CW-UX27-023)

**Fait** : 214 textes dans 43 fichiers d'`engine-core` (séances à la demande, planificateur, programmes course / HYROX / préhension / enchaînements / natation, tests et batteries, Studio, adaptation en direct, objectifs, échauffements, sécurités). Les messages qui renvoyaient à « Profil → Préférences » (écran supprimé par D-15) renvoient à « Paramètres → Préférences et disponibilités ». Coquille corrigée au passage : « comfortable » → « confortable ».

**Détecteurs bilingues** : chaque détecteur qui reconnaît une phrase du moteur (`OnDemandPhrases`, `TrajectoryExplainer.blocker`, `SessionOnDemandConversation`) accepte l'ancienne **et** la nouvelle forme : les plans enregistrés avant le tutoiement restent reconnus.

**Références** : les fichiers « golden » (`cw-engines-002`, `sportplanner-decisions`) n'ont pas été réenregistrés : seuls les mêmes remplacements de texte y ont été appliqués, ce qui garde au test sa valeur de contrôle du comportement.

**Hors de ce lot** : les textes de l'Assistant (≈120, `Assistant*`, `Conversation*`, `Capability*` : domaine de GLM), d'Outdoor (`Route*`, `Atlas*` : Codex/Grok) et **les consignes d'exercice du pack de contenu** (`content/.../base-fr.json` : « Pliez les genoux… », « Repoussez le sol… »), qui demandent une revue éditoriale à part.

Tests : `engine-core` 1 950/1 951 (le seul échec, `ObjectSearchTest.healthAndLegacyImports…`, est préexistant : ni ce code ni ce test ne sont touchés par mes commits) ; `experience-2027` 491/491 ; `app-ui` 248/248 sur 54 classes (séances à la demande, planning, Studio, tests, course, HYROX, recette Galaxy…) ; tests Android natifs compilés.
