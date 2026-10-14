# Diagnostic visuel de la bêta réelle 0.46 — Galaxy S25+ (14 octobre 2026)

Auteur : Claude (Experience Layer). Ce document remplace la partie « à confirmer sur captures » de
[REDRESSEMENT-BETA-046](REDRESSEMENT-BETA-046.md).

## 0. Ce qui a été examiné, et ce qu'une capture ne prouve pas

- **Programme Sport, état réel** : 30 captures de la bêta installée, numérotées B1 à B30 dans l'ordre de réception.
  - B1 à B3 : Aujourd'hui.
  - B4, B5, B24 : Entraînement, accueil et univers.
  - B6 à B14 : Outdoor, « Carte et parcours ».
  - B15 à B20 : Programmes, objectifs et tests.
  - B21 à B23 : Bibliothèque (Matériel, Lexique).
  - B25 à B27 : Progrès.
  - B28 à B30 : Santé, « Données et sources ».
  - L'accueil Santé (mesures) et une fiche d'exercice ouverte ne figurent pas dans les captures reçues : pas de
    constat sur eux.
- **Références, jamais confondues avec le produit** : Samsung Health pour l'ensemble, AllTrails pour Outdoor
  uniquement.
- **Limites** : une image ne prouve ni le comportement d'un bouton, ni la fluidité d'un geste, ni la persistance. Ces
  points sont marqués « appareil » ci-dessous. Les captures contiennent des données réelles (activités, objectifs,
  autorisations Santé) : elles ne sont ni recopiées ni publiées dans le dépôt.

## 1. À conserver absolument

| Où | Pourquoi |
| --- | --- |
| Aujourd'hui (B1) | Phrase du jour en serif italique et titre de semaine : identité propre. Héros « Prochaine séance » avec durée en grand, intensité, frise de blocs colorés, muscles sollicités sur la figure anatomique. C'est la meilleure page de l'application. |
| « Ma semaine » (B2) | Barres par jour, couleurs par famille, « point = durée inconnue » : honnête et lisible. |
| Progrès (B25) | Gros chiffres (67 activités, 18 h 30, 23 jours actifs), calendrier de régularité coloré par famille, jour sélectionné détaillé. |
| Entraînement (B4) | Prochaine séance avec frise et repère « au début », puis « Ensuite » numéroté. |
| Barre basse flottante arrondie | Proche de la qualité de la référence. Un seul défaut : son libellé tronqué (P0-1). |

## 2. P0 — défauts qui gênent ou trompent (prouvés par capture)

| # | Écran | Constat | Cause | Réponse | Où |
| --- | --- | --- | --- | --- | --- |
| P0-1 | Barre basse, partout | « Entraînemen » : libellé coupé | `SignatureNavigation` : 10 sp, espacement de lettres de `labelSmall`, une ligne coupée net | Plus d'espacement de lettres ; réduction jusqu'à 80 % seulement si le mot ne tient pas ; jamais coupé | **Corrigé** (CL-19), test `NavigationLabels2027Test` |
| P0-2 | Santé, « Données et sources » (B28, B30) | Titre « Vfc / hrv rmssd : autorisation retirée, plus lu. » : sigles écrasés. Il masque que la dernière lecture confirmée date du 5 octobre, alors qu'une tentative a eu lieu le 14 à 13:22 | La scène met tout en minuscules ; l'autorisation retirée était testée avant l'ancienneté | Sigles intacts. Une catégorie retirée ne masque plus 9 jours sans lecture : l'état devient « Aucune lecture réussie depuis 9 jours », et la catégorie retirée reste dite en fait d'alerte | **Corrigé** (CL-19), test sur le cas exact |
| P0-3 | Aujourd'hui (B2) | Quatre puces de même poids sous la séance (« Autre sport aujourd'hui », « Douleur / restriction », « Sans matériel », « Aujourd'hui, je préfère me reposer ») : elles se lisent comme des filtres ; la feuille complète n'était ouverte que par un appui long caché | Composition | Un bouton **« Changer ma séance »**, qui ouvre la feuille titrée avec les choix en lignes ; ce qui est actif (sans matériel, repos) reste en puce | **Corrigé** (CL-19). Le parcours guidé L-CL-16 s'y branchera quand le moteur existera |
| P0-4 | Programmes (B15 à B17) | Chaque objectif porte 3 à 4 lignes orange « À préciser : … », répétées à l'identique de carte en carte ; la couleur d'alerte est banalisée | `PlanCardView` | Une ligne discrète « 2 informations à compléter », dépliable sur place ; la couleur d'alerte est réservée aux vrais problèmes | **Corrigé** (CL-19) |
| P0-5 | Progrès, « Votre rythme » (B26) | Dates ISO (« 2026-07-17 → 2026-10-14 », « 2026-10-14 · 0 activités ») ; « Musculation 1 activités » | Calendrier hôte ancien | Dates françaises ; accords (« aucune activité », « 1 activité ») ; idem Lexique « 118 terme(s) » | **Corrigé** (CL-19) ; le doublon de calendrier relève de P1-4 |
| P0-6 | Outdoor (B6 à B14) | La carte est un petit rectangle au milieu d'un formulaire de neuf écrans : position, sports, GPX, fond en ligne, départ, fonds IGN, modes, champ d'adresse, mentions, interrupteurs, type, cible, distance, allure, propositions, « Retirer ce parcours » répété, hors ligne, couches. « Trek multiétape / s » coupe le mot | `RoutePlannerScreen` (Cursor) | La coque L-CL-14 (carte plein écran, panneau à crans, couches) ; contrat §2 : où va chaque contrôle | **Prêt** (L-CL-14) ; raccord Cursor |
| P0-7 | Outdoor, depuis l'onglet Entraînement (B6 à B14) | En haut, « ← Retour à Aujourd'hui » alors que l'onglet actif est Entraînement : on ne sait plus où l'on est | Hôte, navigation | Le retour nomme le lieu d'où l'on vient (« ‹ Entraînement ») ; dans la coque, un bouton rond « Retour » | Contrat Cursor (§4, N1) |

## 3. P1 — structure et organisation

| # | Écran | Constat | Proposition | Qui |
| --- | --- | --- | --- | --- |
| P1-1 | Toutes les pages (en-tête) | Trois icônes sans libellé (⇄, réglages, loupe) sur chaque page, au-dessus du titre ; ⇄ est ambigu | La loupe reste. ⇄ et les réglages vont dans un menu « ⋮ » unique, nommé pour TalkBack. Le titre de page remonte à leur hauteur, comme dans la référence | Cursor (hôte), spécification N2 |
| P1-2 | Santé, « Données et sources » (B28 à B30) | Bouton « Retour » pleine largeur en tête ; deux boutons primaires violets de même poids (« Samsung Health direct », « Health Connect · archive multi-sources ») ; cinq blocs empilés | Retour par la flèche du haut. Une seule action principale selon l'état : la carte d'état L-CL-15 en tête, puis les sources en lignes `ListRow` avec leur état. Le diagnostic est replié | Claude (composants L-CL-15) + Cursor (page hôte) |
| P1-3 | Entraînement, univers (B5, B24) | Quatre tuiles, puis une liste qui répète les mêmes destinations (Programmes ↔ « Programme de course adaptatif », Composer…) | Tuiles pour les quatre lieux ; la liste ne garde que ce que les tuiles n'ont pas (tests, repères, activité libre, historique, matériel, douleurs) | Claude (spécification) → Cursor |
| P1-4 | Progrès (B25, B26) | Deux calendriers de la même donnée l'un sous l'autre (régularité semaine par semaine, puis « Votre rythme » en 7 colonnes) | Garder le premier (`Progress2027`), retirer « Votre rythme » de la page Progrès ; le calendrier jour par jour reste dans l'analyse détaillée | Cursor (hôte `ExerciseProgressScreen`) |
| P1-5 | Programmes, tests (B18 à B20) | « Viser un objectif · Passer le test » répété sous chaque test ; tailles de texte différentes d'une section à l'autre | Une ligne par test (nom, dernier résultat ou « pas encore »), toucher = fiche du test avec ses deux actions | Claude (spécification) → Cursor |
| P1-6 | Bibliothèque (B21 à B23) | « Course et tests · Luc Léger, Cooper, distances » en lien violet sous les onglets de toutes les sous-pages ; flèches « → » ici, chevrons « › » ailleurs ; « à confirmer » répété sur chaque matériel | Ce lien rejoint la liste des tests ; un seul chevron dans toute l'application (`ListRow`) ; « à confirmer » regroupé en tête (« 5 matériels à confirmer ») | Cursor (hôte), règle du kit |
| P1-7 | Fiches et vignettes d'exercice (B3 : « Insecte mort alterné ») | Ancienne planche grise, à côté des guides 2027 | L-CL-17 (35 exercices redessinés, dont l'insecte mort) ; lots A2 à A4 | **Prêt** (L-CL-17) |
| P1-8 | Aujourd'hui (B1) | Liste des muscles en toutes lettres sous la figure, longue pour une course | Trois muscles principaux au plus, puis « +5 » dépliable | Claude, lot suivant |

## 4. P2 — finitions

- **Pages d'écrans anciens** : cartes très arrondies et dégradés sur presque chaque bloc (« Les mots pour progresser »,
  « Zones hors ligne », « Choisissez votre horizon »). Réserver le dégradé à une seule carte héros par page.
- **Densité de texte permanent** : mentions de confidentialité et d'hors ligne en paragraphes (Outdoor, Santé). Une
  ligne, puis le détail derrière « En savoir plus ».
- **Thème sombre** : toutes les captures reçues sont en clair. Les composants 2027 ont été rendus en sombre au banc,
  pas sur le Galaxy.
- **Appareil** (non prouvable par capture) :
  - fluidité des panneaux et du défilement ;
  - geste « appui long » encore actif sur la séance ;
  - TalkBack réel ;
  - persistance des choix d'Aujourd'hui.

## 5. Ce que les références apprennent, sans copie

| Principe | Référence | Traduction dans Programme Sport |
| --- | --- | --- |
| Une carte = un sujet : titre court, valeur en grand, mini-graphe, rien d'autre | Samsung Health, accueil | Cartes de mesures Santé (lot suivant) : la carte d'état L-CL-15 suit déjà ce modèle |
| Facteurs en tuiles avec une pastille d'état en mots (Bon, Correct, Excellent) | Samsung Health, score | États de synchronisation et de données en pastilles **avec mots** (déjà la règle du kit) |
| Périodes en onglets en haut du détail (Heures, Jours, Semaines, Mois) | Samsung Health, détail | Déjà présent dans Santé 2027 et Progrès ; à généraliser aux pages hôtes |
| « Autres données de cette période » en ligne horizontale | Samsung Health | Liens croisés entre Santé, Progrès et Entraînement (lot suivant) |
| Carte plein écran, panneau à crans, boutons ronds, couches en onglets, fiche avec actions fixes en bas | AllTrails | L-CL-14, déjà livré, sans tronquer « Télécharger » ni « Commencer » (la référence les coupe) |

## 6. Lots

| Lot | Contenu | État |
| --- | --- | --- |
| L-CL-14 | Coque Outdoor | livré, à raccorder |
| L-CL-15 | Synchronisation lisible | livré, complété par CL-19 (P0-2) |
| L-CL-16 | Changer ma séance (parcours guidé) | livré côté écran ; moteur Mistral |
| L-CL-17 | Illustrations 2027, 35 exercices | livré |
| **L-CL-18** | Correctifs P0 réels CL-19 (P0-1 à P0-5) et ce diagnostic | ce lot |
| Suivants | P1-2 page Données et sources ; cartes de mesures Santé ; P1-3, P1-5, P1-8 ; illustrations A2 | à venir |
