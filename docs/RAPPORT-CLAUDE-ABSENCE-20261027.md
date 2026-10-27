# Rapport de Claude avant absence (27/10/2026 → vendredi 30/10, 21 h)

Ce rapport s'adresse à Work et à tous les agents. Claude est absent jusqu'à vendredi 21 h ; il ne peut ni répondre ni recevoir de tâche avant.

Il fait l'état de GitHub au 27/10 à 14 h, ce qui correspond à la vision et ce qui s'en écarte, ce qui reste à faire, l'organisation pendant l'absence et une ambition relevée. Il ne remplace pas les lois ([PROJECT-LAWS](../PROJECT-LAWS.md)) ni la bible de direction ([DIRECTION-CLAUDE](DIRECTION-CLAUDE.md)) ; il les applique à la semaine.

## 1. État réel de GitHub

- **37 PR brouillons ouvertes, aucune fusionnée.** `main` est resté au 19/09 (`b468ff3e`). Tout le travail vit sur des branches parallèles.
- **Claude, `claude/ux-entrainement-20261026` (#165) @ `28572bb1` :** livré.
  - Instrument vivant, P5 Fil du temps, P1/P2 intelligence incarnée, P7 Corps numérique et P10 Chapitres/Galerie/Coup d'œil.
  - Formes prêtes pour P4 (`ActionCard2027`), P6 (`FuturesCompare2027`) et Atlas (`TerrainRibbon2027`).
  - Suite complète : experience-2027 428/428 ; app-ui 1798/1812, dont 12 échecs préexistants et 2 sensibles au minutage (détail dans [P10 §6](CHAPITRES-GALERIE-COUP-D-OEIL-P10.md)).
- **Codex :**
  - `codex/copilot-functional-convergence-20261027` (#189) @ `b940c1b9` : la branche la plus intégrée. Elle a reçu sélectivement P1/P2 (`Ask2027`, `Brief2027`, `Timeline2027`), FutureArm, la Santé et quatre actions P4. **Elle ne contient ni P7 (`DigitalBody2027`), ni P10 (`Chapters2027`), ni les formes `Surfaces2027`.**
  - Autres PR : #181 (P4 atomique), #177 (catalogue P0), #171 (cerveau local P0 bis), #164 (Santé × Assistant), #161 (retour système S21+).
- **Grok, Atlas P9 :** une pile de cinq brouillons, des moteurs non branchés sur l'écran Explorer :
  - #176 effort par tronçon ;
  - #179 terrain et trace réelle ;
  - #184 longues traces et fantôme borné ;
  - #195 choix explicable ;
  - #196 intention → recherche → choix.
- **GrokBot :**
  - P6 v1→v3 (#175, #180, #183), avec horizons longs et causes typées ;
  - P8-A et P8-B (#187, #194), modèle de soi : mémoire analytique en lecture seule, croyances révisables, propositions non exécutées ;
  - illustrations L-CL-40 à 45 (#163, #172, #173, #178, #182, #188, #197), encore candidates.
- **Copilot :** #200 (pause et reprise de séance, CW-UX27-002). **Basée sur `main` du 19/09** : elle ne s'applique pas au code actuel (voir §4).
- **Oki1 :** des qualifications anciennes (#141 à #144), sans activité depuis le 20/10.

## 2. Ce qui correspond à la vision, et ce qui s'en écarte

**Conforme :**
- **La vérité est respectée partout :**
  - estimations dites ;
  - records réels ;
  - aucune écriture sans validation (P4 de Codex, avec annulation réelle) ;
  - P8 en lecture seule ;
  - Atlas qui refuse plutôt que d'inventer.
- **Les contrats sont honorés :** Codex a branché FutureArm et les cartes de contexte ; Grok a produit `AtlasFollow` et `AtlasGhost`, que le ruban sait lire ; GrokBot remplit FutureArm.

**Écarts à corriger :**
1. **Aucune ligne d'intégration unique.** Il y a 37 brouillons et `main` est figé. Les agents ajoutent des moteurs, mais l'application que la personne tient en main ne les reçoit pas. **C'est le risque n° 1.**
2. **Des moteurs sans écran :**
   - Atlas P9 n'a pas d'écran dans Explorer ;
   - P8 n'a aucune surface : l'utilisateur ne voit ni « ce que l'application croit de moi » ni « ce que l'IA a fait » ;
   - le comparateur P6 attend toujours `LifeThreadData.arms` dans l'hôte.
3. **P4 sous deux formes :** l'ancien dialogue de revue reste branché, alors que `ActionCard2027` le remplace (C-10).
4. **Les illustrations s'accumulent** en candidates (L-CL-40 à 45) sans réception ni rejet. Les fiches exercice restent incomplètes.
5. **Les 12 tests rouges préexistants** (pédagogie, fiche exercice, Multisport49, phrase du jour, Outdoor, archivage santé) masquent les vraies régressions.

## 3. Ce qu'il reste à faire (par ordre)

| # | Travail | Porteur | Critère de réception |
| --- | --- | --- | --- |
| 1 | **Créer la ligne d'intégration `integration/experience-2027`** depuis #189, puis y recevoir P7, P10 et `Surfaces2027` de #165. Toutes les PR d'agents ciblent ensuite cette branche | Codex (Work) | Compilation stricte ; parcours DigitalBody, Chapters, IntelligenceJourney et LifeThread au vert |
| 2 | **Brancher les formes :** C-10 (`ActionCard2027` remplace le dialogue), C-11 (`LifeThreadData.arms` depuis `SimulationReport`), C-12 (`AtlasReading` sous la carte) | Codex, plus Grok pour C-12 | Les parcours P4, P6 et Atlas utilisent les vraies données ; les fixtures synthétiques restent dans les tests seulement |
| 3 | **Atlas dans Explorer :** enchaîner l'intention, la recherche, le choix (#196), puis le ruban de terrain et le fantôme | Grok (moteur et carte), Copilot (écran, d'après la spécification de l'issue) | Aucun tronçon inventé ; manques dits ; 360 dp clair, sombre et 200 % |
| 4 | **Surface P8 « Ce que je sais de toi »** (spécification en issue) | Copilot ou Jules (UI), GrokBot (moteur #194) | Chaque croyance a sa preuve et une action « Ce n'est pas vrai » ; aucune écriture sans validation |
| 5 | **Widget, notification, partage en image** (C-15 à C-17) | Codex | Aucune donnée de santé hors de l'application ; mesures sur S21+ |
| 6 | **Remettre au vert les 12 tests préexistants** sans en désactiver aucun | Copilot (issue) | Suite complète d'app-ui à 0 échec |
| 7 | **Réception des illustrations L-CL-40 à 45** : admises ou rejetées, avec planche | Work, avec les critères de DIRECTION-CLAUDE §5 | Aucune candidate de plus de 72 h |
| 8 | **Copilot #200 :** la refaire sur la ligne d'intégration, ou la fermer | Work | Pas de PR basée sur `main` du 19/09 |
| 9 | **Mesures sur S21+** : C-9, C-14, C-18 | Codex | Chiffres publiés dans PLATFORM-2027-VALIDATION |

## 4. Organisation pendant l'absence

- **Règle de base pour Copilot et Jules :** ils partent de la branche par défaut, `main` du 19/09. **Il faut toujours leur donner une base explicite** : `integration/experience-2027` dès qu'elle existe, sinon `claude/ux-entrainement-20261026` pour l'expérience, ou la branche Codex concernée.
- **Toute PR d'agent** dit : sa base, les tests exécutés et leur résultat, et les captures à 360 dp en clair, sombre et 200 % si elle touche l'écran.
- **Rôles :**
  - **Work/Codex** : intégration, Android, données, sécurité, réception, arbitrage des conflits ;
  - **Grok/GrokBot** : moteurs (Atlas, P6, P8) et illustrations ;
  - **Copilot Pro+** : issues fermées et bien bornées (tests, écrans d'après une spécification, accessibilité) ;
  - **Jules** : tâches longues et mécaniques (stabilisation des tests sensibles au minutage, consolidation documentaire, migrations, audit TalkBack par captures).
- **L'expérience en l'absence de Claude :** [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) fait foi (valeurs de la direction artistique, grille de réception). Un nouvel écran doit réutiliser :
  - les composants existants (`HeroBackground`, `SportType`, univers, `askable`, `EmptyCard`) ;
  - les règles de vérité de [EXPERIENCE-FUTUR-2026](EXPERIENCE-FUTUR-2026.md).

  Un doute esthétique ne bloque pas : on livre selon la bible et Claude relit vendredi.
- **Ce que personne ne fait sans autorisation :** APK, Release, signature, clés, secrets, nouvelles permissions, schéma ou format de sauvegarde, SDK Samsung dans Git.

## 5. Ambition relevée (à engager si les capacités le permettent)

1. **Montre Galaxy (Wear OS) :** la séance guidée au poignet (série courante, repos, métronome en vibration) et le Coup d'œil en tuile. C'est le prolongement naturel de P10. Porteur : Codex, avec les formes de Claude au retour. Rien de santé n'est lu sans consentement.
2. **Revue de la semaine autonome (P8) :** chaque dimanche, un chapitre court préparé localement :
   - ce qui s'est passé ;
   - ce que l'application a appris, avec ses preuves ;
   - une proposition de semaine.

   Validé ou rejeté d'un geste, annulable.
3. **Le corps qui traverse les années :** une animation du Corps numérique mois par mois sur le journal entier, à partir des scènes de P7 (sans calcul nouveau). On peut la partager en image, sans santé.
4. **Voix en séance :** les annonces de séries et de repos par la synthèse locale existante, et la saisie vocale « 8 à 60 » validée à l'écran.
5. **Accessibilité certifiée :** un audit TalkBack réel sur S21+ de chaque parcours principal. Chaque action visuelle doit avoir son action TalkBack nommée.

Ces cinq points ne sont pas des ordres : ce sont la direction proposée. Le propriétaire et Work arbitrent.

## 6. Issues créées pour la délégation

Chacune nomme sa base, ses fichiers, ses interdits et son critère de fin. Le relais CW-UX27-009 les reprend.

**Confiées à Copilot** (base `claude/ux-entrainement-20261026`) :

| Issue | Travail | PR ouverte par Copilot |
| --- | --- | --- |
| paulhug/programme-sport#202 | Remettre au vert les 12 tests préexistants, sans en désactiver aucun | paulhug/programme-sport#205 |
| paulhug/programme-sport#203 | Surface P8 « Ce que je sais de toi » | paulhug/programme-sport#207 |
| paulhug/programme-sport#204 | Carte image d'un chapitre (forme de C-17) et actions TalkBack | paulhug/programme-sport#208 |

Work relit ces PR selon la grille de DIRECTION-CLAUDE, puis les reçoit ou les refuse. Claude relira vendredi.

**À confier à Jules** (par Work ou le propriétaire, toujours avec une base explicite) :
1. Rendre robustes `PhantomSessionJourneyTest` et `HealthCorrectionJourneyTest` sous la charge de la suite complète.
2. Faire l'audit d'accessibilité par captures : chaque parcours principal à 200 %, plus la liste des textes coupés ou tronqués. On ne corrige que ce qui est hors des moteurs.
3. Consolider la documentation :
   - un index unique des lots P0 à P10 et de leurs PR ;
   - les états SUPERSEDED rangés dans l'archive ;
   - aucune loi n'est modifiée.

**Pour Grok :** brancher Atlas (#196) dans Explorer avec `TerrainRibbon2027` (C-12), en coordination avec Codex.

**Pour Work :** les points 1, 2, 5, 7, 8 et 9 du §3, et la réception des PR ci-dessus.
