# Grille de revue esthétique des 16 familles — Programme Sport 2027

Outil de **Claude** pour les revues esthétiques des lots stabilisés par Mistral Audit
([protocole](REVUE-ESTHETIQUE-2027.md#protocole-des-passages-suivants-à-partir-de-la-v12-du-kit)) et pour l'audit esthétique
final du produit assemblé par Cursor. Chaque critère renvoie à une règle **écrite** du kit
([DESIGN-UX-HANDOFF-2027](DESIGN-UX-HANDOFF-2027.md)) ou des arbitrages ([ARBITRAGES-UX-2027](ARBITRAGES-UX-2027.md)) :
un écart se cite, il ne se ressent pas.

## 1. Le kit permet-il de juger chaque axe ?

| Axe | Où le kit le fixe | Mesurable par | Complément ajouté ici |
| --- | --- | --- | --- |
| Cohérence générale | §1 principes, §5 composants, §15 critères | composant du §5 réutilisé ou recréé ; même mot pour la même chose | §3 « continuité entre familles » |
| Hiérarchie visuelle | §3 (overline → titre → résumé → sections), §9 modèles | ordre des styles ; un seul titre `headlineMedium` | — |
| Couleurs | §2 jetons et teintes de domaine, une seule couleur d'accent | aucune couleur hors §2 ; `primary` seulement sur l'action principale ; `blockColor` / `HealthHues` / `familyColor` pour les domaines | — |
| Typographie | §3 table + tailles d'instrument | aucun `fontSize` hors table ; chiffres en `SportType.metric` | — |
| Espacements | §4 (multiples de 4, `pageMargin` 16, `pageGap` 24…) | valeurs en dp relevées sur capture | — |
| Navigation | §6 (pile par univers, retour au même endroit, une action principale, barre de reprise) | parcours ouvrir → revenir ; position de défilement | — |
| Accessibilité visuelle | §8 (contraste, couleur jamais seule, cibles 48 dp, 56 dp en séance) | capture + TalkBack | — |
| Thèmes clair et sombre | §2 (valeurs clair / sombre de chaque jeton) | capture des deux thèmes, mêmes états | seuils §2 ci-dessous |
| Petits écrans | §8 (360 dp × 200 %), VISUAL-DIRECTION « Grand texte » | aucun mot coupé, action atteignable | taille de référence 360 × 640 dp |
| Transitions | §10 (durées, mouvement réduit) | vidéo du passage, mouvement réduit activé | — |
| États vides et d'erreur | §7 (chargement, échec, vide, absence, hors connexion, succès, prudence, blocage), D6 (reçu « Annuler », découverte par l'état vide) | capture de chaque état | §4 grille des états vides |

**Seuils de contraste retenus** (clarification v1.3) : texte ≥ 4,5:1 (≥ 3:1 au-delà de 24 sp ou 19 sp gras) ; éléments
non textuels porteurs d'information (bordures de sélection, barres, points) ≥ 3:1 sur leur fond, dans **chaque** thème.

## 2. Méthode de notation

Pour chaque écran : chaque axe du §1 noté **conforme** / **écart (gravité)** ; un écart porte un identifiant `RV-nn`,
le SHA revu, la capture, la règle citée, l'instruction de correction et le responsable (kit §15, gravités Bloquant /
Majeur / Mineur). Une question qui ne relève d'aucune règle écrite est une **décision esthétique** : Claude la tranche
et, si elle vaut pour d'autres écrans, l'inscrit dans le kit.

## 3. Continuité entre familles (vérifiée sur le produit assemblé)

1. Une même donnée garde sa couleur, son unité et son mot partout : blocs de séance (`blockColor`), familles Santé
   (`HealthHues`), sports (`familyColor`), provenance (prévu / observé / inféré / confirmé), durées (`HumanDuration`),
   allures (`5:30 /km`), charges (« 57,5 kg au total, barre comprise »).
2. Les mêmes états se disent de la même façon dans toutes les familles (`Reading2027`, `Unavailable2027`, reçu).
3. Un seul modèle de navigation : profondeur à droite, retour à gauche, position retrouvée ; cinq destinations.
4. Une seule action principale par écran ; jamais deux boutons pleins côte à côte.
5. Rythme propre à chaque univers (effort, analytique, espace, conversation, trajectoire) mais mêmes en-têtes
   (overline + titre `FitText`), mêmes marges, mêmes cartes.
6. Pas de rupture visible entre un écran Claude et un écran Mistral Lab ou Grok voisin (même grammaire de liste, de
   reçu, de puce, de barre d'action).

## 4. Grille par famille

« Captures » : liste à fournir par Cursor pour l'audit final, chacune en **clair et sombre**, à **411 dp police 100 %**
et **360 × 640 dp police 200 %**, avec le SHA assemblé. « Parcours » : courte vidéo ou suite de captures.

| # | Famille | Écrans (responsable) | Critères propres (en plus du §1) | État vide (découverte, D6) | Captures | Parcours |
| --- | --- | --- | --- | --- | --- | --- |
| 01 | Coach | Programmes, Trajectoire R1, formulaires R2 (Mistral Lab), simulation R3 (Mistral Lab), aperçu « pourquoi » (Claude) | créneau « piste, pas un rendez-vous » ; hypothèse toujours étiquetée (D7) | « Aucun objectif : créer le premier » | Programmes, Trajectoire, formulaire, simulation (« Si… ») | créer un objectif → reçu → le retrouver |
| 02 | Course | séance course, tests R4, zones FC R5 (Mistral Lab) | allure toujours chiffrée ; zone = plage + mot | « Aucun test : en faire un » | protocole, chrono, résultat, zones en séance | test guidé de bout en bout |
| 03 | Musculation | séance vivante (Claude), records R6, matériel R7 (Mistral Lab) | charge avec convention ; zone du pouce (D4) | « Matériel non déclaré : déclarer » | série, repos, records, matériel | série → validation → repos → +30 s → pause (une main) |
| 04 | HYROX | partition et séance (Claude), bilan `ChainedSummary2027` (Mistral Lab) | transition inconnue jamais dessinée en durée (D1) | — | aperçu par phases, transition, bilan | séance enchaînée complète |
| 05 | Multisport | idem 04 | métrique par discipline, aucune moyenne de séance | — | idem 04 | idem 04 |
| 06 | Outdoor | parcours, profil, sortie, guidage (Claude) ; lieux R10, itinéraires R11, hors ligne R12 (Grok) | hors tracé en prudence, jamais en erreur (D3) ; carte : pincement non volé | « Aucun parcours : en tracer un » | carte, parcours, profil, sortie, hors tracé, zones hors ligne, notification d'écran verrouillé | préparer → suivre → hors tracé → retour |
| 07 | Récupération | douleur R14 (Mistral Lab) | urgence d'abord ; intensité jamais présélectionnée (D2) | « Aucune douleur déclarée » | saisie (urgence visible sans défiler), liste, mise à jour | déclarer en séance → retour au même focus |
| 08 | Santé connectée | univers Santé (Claude), sources R15 (Mistral Lab) | provenance et fuseau dits ; mesure ≠ estimation | « Aucune source : connecter Samsung Health » | accueil, métrique, historique, synchronisation, sources | synchroniser → lire une métrique → revenir |
| 09 | Séance en direct | séance vivante, barre de reprise (Claude) | une main (D4) ; rien n'avance seul | — | série, repos, pause, outils, barre de reprise | réduire → reprendre par la barre |
| 10 | Calendrier | `TrainingCalendar2027` (Mistral Lab) | aucune séance « manquée » ; heure seulement déclarée (D5) | « Rien de prévu cette semaine » | semaine, mois, jour, « Déplacer à… » | déplacer → reçu → annuler |
| 11 | Experience | Aujourd'hui, navigation, recherche, Assistant (Claude) | cinq destinations ; une action principale | état d'Aujourd'hui sans données | Aujourd'hui haut et bas, recherche, Assistant | ouvrir chaque destination → revenir |
| 12 | Pédagogie | fiche, lexique, comprendre la séance, parcours, 3D (Claude) | définition sous les mots ; contenu non professionnel dit | — | fiche, définition ouverte, « Comprendre », 3D | séance → fiche → retour au focus |
| 13 | Analyse | Progrès, graphes (Claude) ; Journal R23, badges R25 (Mistral Lab) | lacune ≠ pente ; badge sous le titre (A1) ; Journal : résumé → activités → records (A2) | « Aucune activité enregistrée » | Progrès, détail, Journal, badges | Progrès → détail → retour (position) |
| 14 | Culture | bibliothèque, citation d'Aujourd'hui (Claude) ; corpus R26 (Grok) | traduction de travail toujours étiquetée ; attribution | « Aucun favori » | citation, bibliothèque, fiche de citation | citation → favori → bibliothèque |
| 15 | Sécurité | sauvegarde R27, consentements R28 (Mistral Lab) | irréversible confirmé avant ; réversible annulable (D6) | « Aucune sauvegarde : en créer une » | sauvegarde, restauration, effacement (confirmation), consentements | sauvegarder → reçu ; effacer → confirmation |
| 16 | Intégration | réglages, diagnostics (Cursor) | diagnostics derrière « Diagnostics bêta » (RV-06) | — | réglages, diagnostics bêta | — |

## 5. Signalement d'une incohérence bloquante avant stabilisation

Même avant l'audit technique d'un lot, Claude signale tout de suite une incohérence **bloquante** manifeste (donnée
inventée à l'écran, action inaccessible, information portée par la couleur seule, texte illisible) : une ligne dans
[REVUE-ESTHETIQUE-2027](REVUE-ESTHETIQUE-2027.md), une copie à Mistral Audit. Le reste attend la stabilisation.
