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

## 5 bis. Complément Santé — photographies d'un second appareil (P1 à P14)

**Pourquoi des photos.** Toutes les pages Santé, et Progrès › Forme et capacités, posent `FLAG_SECURE`
(`HealthWindowPrivacy`) : c'est une garantie de confidentialité voulue, qui bloque les captures. Elle n'est pas
modifiée.

**Écrans montrés.** Les 14 photos montrent :
- les sous-pages Santé : « Toutes mes données », « État de mes données », bilan Health Connect, mode diagnostic,
  feuille d'import Health Connect, page de synchronisation, centre « Données et sources » ;
- Réglages ;
- Progrès › Forme et capacités, Corps, et le graphe du poids.

**Aucune ne montre l'accueil de l'onglet Santé** (`Health2027` : date, phrase de tête, brief, champ « Chercher dans
votre historique », familles). La photo titrée « Santé » est la page « Toutes mes données »
(`HealthConnectDataEntry`, `browseOnly`), ouverte depuis l'accueil.
- Le constat sur l'accueil lui-même reste ouvert.
- Si l'onglet Santé ouvre directement cette page sur le Galaxy, c'est un défaut d'hôte à vérifier (S7).

| # | Écran (photo) | Visible | Cause | Réponse | Où |
| --- | --- | --- | --- | --- | --- |
| S1 | Synchronisation (P7) | « 49 éléments attendent votre confirmation ». Étape Lecture **verte**, mais son texte dit « tentée aujourd'hui à 16:46, pas encore aboutie » | La lecture a abouti (elle a produit l'aperçu), la scène le disait mal. Surtout, **le lecteur automatique ne relit rien tant qu'un aperçu attend** (`HealthAutoReader`, `NEEDS_REVIEW`) | Lecture : « aperçu lu … ». La phrase dit que les lectures automatiques attendent la vérification. Faits : « attend votre vérification », « suspendues jusqu'à votre vérification ». Confirmation et Journal restent non terminés | **Corrigé** (CL-20) |
| S2 | Quatre écrans (P2, P6, P7 ; B28) | Quatre « dernières lectures » différentes : 4 oct. « confirmée » (bilan), 5 oct. « réussie » (Données et sources), 14 oct. 13:29 « complète » alors que l'aperçu n'est **pas confirmé** (feuille Health Connect), « tentée 16:46 » (synchronisation) | Chaque écran lit son propre registre : archive, lecteur auto, import manuel | **Vocabulaire unique** : *lue* = arrivée dans un aperçu sur le téléphone ; *confirmée* = entrée au journal ; *tentée* = essai commencé. Jamais « complète » pour un aperçu non confirmé. Une seule `SyncFacts` alimentée par tous les canaux | Cursor (contrat S2) |
| S3 | Bilan Health Connect (P2) | « Lecture interrompue » au-dessus d'un grand « 30 / 30 » : le chiffre se lit comme un succès | Hiérarchie | L'état en titre, le compte en faits secondaires (« 30 jours sur 30 avec au moins un enregistrement ») | Cursor (hôte) |
| S4 | Diagnostic (P4) | Champ date « AAAA-MM-JJ » saisi à la main ; message **rouge** dès le choix de 28 j (« dépasse la capacité d'affichage ») | Écran technique exposé tel quel | Sélecteur de date ; 28 j indisponible tant qu'il dépasse, avec sa raison en gris ; l'écran reste derrière « Sources et diagnostic » | Cursor (hôte) |
| S5 | Toutes mes données, État de mes données (P1, P5) | « Retour » en bouton pleine largeur ; trois grosses pastilles de navigation ; paragraphes permanents | Gabarit ancien | Retour par l'en-tête (N1). Lignes `ListRow`. Explications repliées | Cursor (N3 étendu) |
| S6 | Progrès › Cardio (P12) | « Aucun repère cardio récent reçu » alors que le bilan compte 1 809 enregistrements cardio ce mois | L'écran ne lit que les 24 dernières heures, et rien n'est relu depuis l'aperçu en attente (S1) | Libellé exact : « Aucune fréquence cardiaque reçue depuis 24 h ». La cause amont est S1 | **Libellé corrigé** (CL-20) |
| S7 | Réglages (P9) | La barre basse surligne **Santé** sur les Réglages (IA locale, connexions) | `syncHubOpen` est rangé dans l'onglet 6 | Les Réglages n'appartiennent à aucun onglet. Ils s'ouvrent par le menu d'en-tête (N2), sans changer l'onglet actif | Cursor (N2) |
| S8 | Progrès › Corps (P11) | « com.sec.android.app.shealth », « com.withings.wiscale2 » | Identifiant de paquet affiché | « Samsung Health », « Withings » ; un paquet inconnu reste tel quel | **Corrigé** (CL-20) |
| S9 | Progrès › Forme et capacités (P10, P12, P13) | Un héros d'une demi-page qui ne dit rien (« Un profil, plusieurs dimensions », « Indice global non fourni »). Quatre cartes vides de même taille avec un paragraphe chacune | Gabarit | Les dimensions avec données d'abord, en cartes « objet » (valeur, date, source). Les vides groupés en une ligne (« Pas encore de repère : Force, Endurance, Souplesse »). Plus de héros | Claude (lot suivant) → Cursor |
| S10 | Graphe du poids (P14) | « 03 oct. 2026 · 00:00 · 1 mesure(s) » pour une moyenne du jour ; une ligne plate relie le dernier point sur plusieurs semaines | Format ; tracé | Pas d'heure sur un jour ; « 1 mesure ». La ligne s'interrompt au-delà d'un écart (règle DATAVIZ-TRUTH) | **Format corrigé** (CL-20) ; le tracé est à confirmer sur appareil |

**À vérifier sur Galaxy** :
- ce que l'onglet Santé ouvre réellement (S7) ;
- si « Vérifier l'aperçu » mène bien aux 49 éléments, et si la confirmation relance les lectures automatiques ;
- si les étiquettes en haut du graphe (P14) sont coupées ou seulement masquées par le défilement.

## 5 ter. Accueil Santé réel (9 photos, après vidage du cache)

Écran : `Health2027` (code Claude, composeur `HealthHomeComposer`). Ordre lu sur l'écran :
1. date et phrase de tête ;
2. brief ;
3. recherche ;
4. groupes Cœur, Mouvement, Corps (graphe et lignes), Récupération, Nutrition ;
5. « Ce qui manque » ;
6. « Explorer » ;
7. « Toutes mes données », « État de mes données », « Sources et imports », mention.

Une photo de détail SpO₂.

**À garder** :
- la date et la phrase serif ;
- le brief daté (« Cet après-midi … 17:39 ») ;
- les groupes par famille avec leur couleur ;
- le détail SpO₂ (« 15 mesures · 5 jours représentés », périodes Jour → 3 mois, intervalles par jour, lien vers tout
  l'historique) : c'est le meilleur graphe Santé de la bêta.

| # | Visible | Cause | Réponse | Où |
| --- | --- | --- | --- | --- |
| H1 | Tête : « Aujourd'hui : rien de nouveau reçu pour l'instant » ; la cause (« Sources : Samsung direct : lecture à confirmer ; Health Connect : lecture interrompue ») est la **13ᵉ ligne** de « Ce qui manque », en bas de page | Composeur | Tête : « Rien de nouveau depuis le 5 octobre : la lecture de vos sources attend. » La note de lecture passe **en tête** de « Ce qui manque ». La carte d'état L-CL-15 (`syncGlance`), une fois raccordée, porte l'action « Vérifier l'aperçu » | **Corrigé** (CL-21) ; raccord N3 |
| H2 | Treize manques « depuis 9 j 17 h 40 min (dernière le 5 oct., Samsung Health · Samsung direct) », la même source répétée | Composeur | « depuis 9 jours (dernière le 5 oct.) », jamais à la minute. La source n'est répétée que si les silences en ont plusieurs. Quatre lignes, puis « Voir les N autres manques » | **Corrigé** (CL-21) |
| H3 | **Poids 82,5 kg « le 16 sept. »** et « Poids : aucune mesure depuis 28 j », alors qu'une pesée du 3 oct. existe (Progrès › Corps la montre) | La ligne prenait la série la plus fournie (la balance), pas la mesure la plus récente | La valeur montrée est la plus récente, toutes sources confondues, avec sa source ; la série la plus fournie reste celle des tendances. Le silence part de la dernière mesure | **Corrigé** (CL-21), test sur le cas |
| H4 | « Fréquence cardiaque détaillée — La journée d'aujourd'hui » proposée alors que rien n'est reçu depuis le 5 oct. | Libellé et cible fixes | « Dernière journée mesurée : 5 oct. », qui ouvre cette journée-là | **Corrigé** (CL-21) |
| H5 | Valeurs en chasse fixe (« 34,4 °C », « 82 bpm »), aspect terminal | `santeMono` | Police de l'application, demi-gras, chiffres tabulaires | **Corrigé** (CL-21) |
| H6 | Chaque ligne répète « Samsung Health · Samsung direct · +4 autres sources » | Gabarit des lignes | La date seule sous la valeur ; la source et les autres sources dans le détail (le détail SpO₂ le fait déjà) | **Corrigé** (CL-22) |
| H7 | « Température cutanée min. (source) » | Libellé du catalogue | « Température cutanée, minimum de la nuit » ; « (source) » ne dit rien à l'utilisateur | **Corrigé** (CL-22) |
| H8 | Graphe Corps du 14 sept. au 12 oct. : trois points, puis trois semaines hachurées | Fenêtre fixe de 5 semaines | L'absence hachurée reste (vérité). La fenêtre s'arrête à la dernière mesure + 7 j, avec « aucune pesée depuis le … » en légende | **Corrigé** (CL-22) |
| H9 | « Fondé sur : séances · 13 silences dans vos sources » ; mention « pas un avis médical » **deux fois** (brief et bas de page) | Textes | « 13 mesures sans nouvelles » ; une seule mention | **Corrigé** (CL-22) |
| H10 | « Explorer » relance les familles déjà montrées au-dessus | Composition | Explorer en pastilles horizontales sous la recherche, ou retiré quand toutes les familles sont déjà affichées | **Corrigé** (CL-22) |
| H11 | Détail SpO₂ : surtitre « SAMSUNG HEALTH · SAMSUNG DIRECT » en rouge capitales ; pastilles de période coupées au bord | Style ; défilement horizontal | Surtitre neutre (source en gris) ; la coupure au bord indique le défilement, à garder | **Corrigé** (CL-22) |

**À vérifier sur Galaxy** :
- comportement de la restauration de navigation (traité côté Android, hors de ce diagnostic) ;
- la ligne de poids après report de CL-21 ;
- la lecture TalkBack de la tête et de « Voir les N autres manques ».

## 5 quater. Accueil Santé terminé (L-CL-21, CL-22)

Ce qui a changé par rapport aux réponses écrites en §5 ter, et pourquoi c'est meilleur :

| # | Réponse livrée | Écart avec §5 ter |
| --- | --- | --- |
| H1 (reprise) | La tête ne dit « attend » que pour un aperçu à vérifier. L'état de lecture arrive **typé** (`SourceRead`, `SourceReadKind`) et non plus en texte libre. Interrompue, annulée, échouée, partielle, en cours, autorisation retirée : chaque cas a sa phrase. Inconnu ou texte libre : « Rien de nouveau depuis le 5 octobre. », sans cause | En CL-21, tout texte d'état produisait « la lecture de vos sources attend », y compris une interruption |
| H6 | Lignes : la date seule. La source est dite **une fois** dans l'en-tête du groupe (« 2 sources, nommées dans chaque mesure » s'il y en a plusieurs). Le détail la nomme sous le titre, avec ses autres sources | — |
| H7 | « Température cutanée minimale fournie » / « maximale fournie » : le vocabulaire de l'Assistant et de « Durée de sommeil fournie » | « minimum de la nuit » écarté : la période du minimum n'est pas connue, la dire serait inventer |
| H8 | La courbe suit la source de la valeur montrée si elle a deux pesées, sinon la plus fournie. Si sa dernière pesée a plus de 7 jours, la fenêtre s'arrête 3 jours après elle. La note sous la courbe dit : sa source, « Aucune pesée de cette source depuis le 16 septembre (28 jours) : la courbe s'arrête à sa dernière mesure », et d'où vient la valeur plus récente montrée dessous | La note nomme aussi la source de la courbe : sans elle, la courbe d'une balance à côté d'une valeur d'une autre source se contredisait |
| H9 | Brief : « 13 mesures sans nouvelles, détaillées plus bas » (la note de lecture n'est plus comptée). Mention médicale **une fois**, en bas de page, avec « parlez-en à un professionnel » | — |
| H10 | Chaque groupe porte « Tout voir » (sa famille, 48 dp, nom TalkBack). Explorer devient « Autres familles », et seulement pour les familles absentes au-dessus ; il disparaît s'il n'en reste aucune | Mieux que des pastilles : l'accès à la famille est là où on regarde le groupe |
| H11 | Détail : surtitre = la famille dans sa couleur ; la source en gris sous le titre. Pastilles de période inchangées | — |

**Trouvés à la relecture des rendus (320 dp × 200 %), corrigés dans ce lot** :
- l'en-tête de groupe coupait les mots (« MOUVE-MENT », « Samsun-g ») : le titre et « Tout voir » passent l'un sous l'autre (`LabelAndTrailing`), et la note prend toute la largeur ;
- le brief coupait sa dernière ligne (« sans autre… ») : le filet mesurait une hauteur intrinsèque fausse. Il est désormais dessiné ;
- une grande valeur repliée (« 58 / bpm au / repos ») gardait la hauteur de ligne du grand nombre ;
- « Ce qui a changé » : « : Plus haute » devient « : plus haute ».

**Écart laissé (P2)** : le groupe s'appelle « Cœur » (ou « Mouvement ») sur l'accueil, mais « Cardio » (ou « Activité ») sur la page de famille et dans le surtitre du détail. Il faut choisir un seul nom par famille. Ce choix touche la page de famille et ses parcours, donc il fera l'objet d'un lot à part.

**Cohérence du même fait d'un écran à l'autre** :

| Fait | Accueil | Détail (ouvert depuis la ligne) | Famille | Progrès |
| --- | --- | --- | --- | --- |
| Valeur | la plus récente, toutes sources | même série que la ligne → même valeur (test) | une section par source, « Aussi fournie par… » | journal confirmé (`Observation`) : autre registre |
| Date | « le 3 oct. » | instant exact de la même mesure (test) | dates de section | date de l'observation |
| Unité | `HealthCatalog.format` | idem | idem | unité du journal |
| Source | en-tête du groupe, note de courbe | sous le titre, autres sources listées | en-tête de section | nom d'application (`sourceAppFr`, L-CL-19) |
| Silences | « Poids : aucune mesure depuis 12 jours (dernière le 28 sept.) », depuis la dernière mesure toutes sources | — | hachures de la série | jours absents restent absents |
| Provenance | « Mesure originale » depuis le détail | idem | idem | provenance du journal |

**Reste hors de mon code (Cursor / Work)** :
- Progrès lit le journal confirmé, Santé l'archive reçue. Une pesée lue mais pas encore confirmée existe donc dans Santé et pas dans Progrès : c'est la règle *lue / confirmée* (S2), pas une contradiction, à condition que l'écran le dise (S2).
- Le cas « autorisation retirée » (`PERMISSION`) existe côté accueil. La couverture ne le calcule pas : Cursor le fournit depuis les faits de synchronisation (`SyncFacts`).

**À vérifier sur Galaxy** :
- la tête, sur l'état réel de lecture de la bêta (aperçu Samsung à vérifier, Health Connect interrompu) ;
- la note de courbe avec les vraies pesées ;
- « Tout voir » et sa lecture TalkBack.

## 6. Lots

| Lot | Contenu | État |
| --- | --- | --- |
| L-CL-14 | Coque Outdoor | livré, à raccorder |
| L-CL-15 | Synchronisation lisible | livré, complété par CL-19 (P0-2) |
| L-CL-16 | Changer ma séance (parcours guidé) | livré côté écran ; moteur Mistral |
| L-CL-17 | Illustrations 2027, 35 exercices | livré |
| L-CL-18 | Correctifs P0 réels CL-19 (P0-1 à P0-5) et ce diagnostic | livré `43c204c` |
| L-CL-19 | Complément Santé (photos), CL-20 : S1, S6, S8, S10 ; contrats S2 à S5, S7 | livré `91192f5` |
| L-CL-20 | Accueil Santé réel, CL-21 : H1 à H5 | livré `3bacf32` |
| **L-CL-21** | Accueil Santé terminé, CL-22 : H6 à H11, cause de lecture typée, cohérence accueil ↔ détail | ce lot |
| Suivants | P1-2 page Données et sources ; cartes de mesures Santé ; P1-3, P1-5, P1-8 ; illustrations A2 | à venir |
