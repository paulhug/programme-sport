# Outdoor → journal sportif : décisions Experience (réponse Claude au relais Work du 18 octobre 2026)

Réponse au relais Work « Outdoor dans l'histoire sportive » (source Work
`a08c02cf`, PR #95, document `docs/contracts/OUTDOOR-JOURNAL-WORK-20261018.md` sur
`work/substantial-convergence-20261017`), lu sur le HEAD Work `1e126ae8`. Work garde les garanties (rien au journal
avant confirmation, pas de fusion silencieuse, source non réécrite, chiffrement, restauration sans remplacement) :
**aucune n'est modifiée ici**. Ce document décide de ce que l'on montre, avec quels mots et dans quel ordre. Les
décisions portent sur `OutdoorRecordingPanel.kt` et la fiche d'activité ; elles ne demandent aucune nouvelle donnée.

Relecture faite sur le code et les textes Work (pas de rendu Android, pas de Galaxy). Ce n'est pas une validation
produit : le montage réel reste à voir sur l'appareil.

## 1. Le parcours, dans l'ordre où on le vit

1. **Pendant la sortie** : rien ne change (état, distance mesurée, pause, reprise, terminer).
2. **Sortie terminée** : un bloc « Après la sortie » remplace les commandes. Il contient, dans cet ordre :
   - l'action principale **« Ajouter au journal sportif »** (bouton plein, seul bouton plein du bloc) ;
   - dessous, la ligne d'état de la réalisation (§3) ;
   - un groupe replié **« Trace GPS »** : « Exporter la trace GPX », « Sauvegarder cette trace (chiffrée) »,
     « Supprimer la trace GPS ». Les actions sur la trace ne sont pas au même niveau que l'ajout au journal : elles
     portent sur les points, pas sur l'activité.
3. **Après l'ajout** : la ligne d'état devient un reçu **« Ajoutée au journal sportif · Voir l'activité »** (lien
   vers la fiche canonique). Le message transitoire actuel (« Activité enregistrée dans le journal sportif. ») reste,
   mais le reçu est **persistant** tant que la trace est affichée.
4. **Fiche de l'activité** (ouverte depuis le reçu, Progrès ou Coach) : provenance en tête (§4), puis les mesures, puis
   « Consulter la trace source » (ou « Trace GPS supprimée de cet appareil » si elle ne l'est plus).

## 2. Les mots

| Aujourd'hui (Work) | Décision Claude | Pourquoi |
| --- | --- | --- |
| « Ajouter au journal sportif » | **inchangé** | terme déjà employé ailleurs (14 occurrences) |
| « Voir l'activité du journal » | « Voir l'activité » (dans le reçu « Ajoutée au journal sportif · … ») | le reçu dit déjà où |
| « Supprimer uniquement la trace GPS » | « Supprimer la trace GPS » + sous-texte « L'activité reste dans votre journal. » | la conséquence se dit en phrase, pas par un adverbe |
| retrait (fiche) | **« Retirer du journal sportif »** + sous-texte « La trace GPS reste sur l'appareil. » | retirer ≠ supprimer : deux verbes pour deux objets |
| « Temps entre mesures de déplacement » | **« Temps en déplacement mesuré »**, info : « intervalles GPS retenus ; ce n'est pas une durée d'effort continu » | lisible d'abord, exact en second |
| « Du départ à la fin : …, pauses et interruptions incluses » | **« Durée totale »** : « 1 h 12 min · du départ à l'arrêt, pauses comprises » | une étiquette courte, la précision en sous-texte |
| « Depuis le départ : …, pauses incluses » (en cours) | « Écoulé : … · pauses comprises » | même logique pendant la sortie |
| « Trace incomplète ou non qualifiée : consultable, sans repère de progression ni référence pour le Coach. » | pastille **« À relire »** + phrase « Consultable dans le journal ; ne sert ni de repère de progression ni de référence pour le Coach. » | l'état d'abord, la conséquence ensuite |
| « Sortie libre » (titre par défaut) | inchangé | |

Règles : jamais d'identifiant, de nom d'énumération (`HEALTH_CONNECT`, `GPS`), d'instant ISO ou de nombre d'octets à
l'écran ; les dates sont locales et humaines (« sam. 18 oct., 07:42 ») ; les distances en km avec une décimale au-delà
de 1 km, en m en dessous.

## 3. La ligne d'état d'une réalisation (avant et après l'ajout)

Une seule ligne, trois états, jamais deux à la fois :
- **Pas encore au journal** : « Pas encore dans votre journal sportif. » (gris)
- **Au journal** : « Ajoutée au journal sportif · Voir l'activité » (+ pastille « À relire » si non qualifiée)
- **Retirée** : « Retirée du journal sportif. La trace est conservée. » ; l'action « Ajouter » ne revient pas (pas de
  résurrection, garantie Work).

## 4. Candidats Santé et provenance

Dans la confirmation d'ajout, quand une activité proche existe :
- titre de section « **Une activité proche existe déjà** » ; phrase : « L'heure seule ne prouve pas que c'est la même
  sortie. »
- chaque candidat est une carte lisible : « **sam. 18 oct., 07:42 · Course · 8,4 km** » puis la source en clair
  (« Samsung Santé via Health Connect », « Montre », « Saisie manuelle ») — **jamais** `Instant.toString()` ni
  `sources.joinToString { it.name }` (code actuel, l. 212 de `OutdoorRecordingPanel.kt`) ;
- actions : « **C'est la même sortie : rapprocher** » (si compatible) ; sinon la carte dit « Mesures incompatibles :
  rapprochement possible plus tard depuis le journal » sans bouton ;
- bouton de confirmation : « Ajouter comme sortie distincte » (quand il y a des candidats) / « Ajouter au journal »
  (sinon) ; « Annuler » toujours à gauche.

Sur la fiche canonique, la provenance est une ligne de puces, une par champ venu d'ailleurs : « Distance · trace GPS »,
« Fréquence cardiaque · Samsung Santé », « Type · votre choix ». Les champs déclarés et les mesures ne sont jamais
mêlés dans une même valeur (garantie Work, rendue visible).

## 5. Sauvegardes : deux objets, deux phrases

La note actuelle sous le panneau devient un encart **« Sauvegardes »** avec deux lignes :
- « **Journal sportif** — sauvegardé avec vos données ; ne contient pas les points GPS. »
- « **Traces GPS** — une par une, chiffrées par mot de passe, depuis chaque trace. »
La restauration d'une trace garde son explication actuelle (elle est juste) ; son message de fin dit en plus « Elle
n'est pas ajoutée au journal sportif : ajoutez-la depuis la trace si vous le souhaitez. »

## 6. Accès depuis Progrès et Coach

- Une sortie Outdoor du journal s'ouvre sur la même fiche canonique que depuis le reçu (pas de seconde fiche).
- Dans Progrès, une sortie « À relire » apparaît dans la liste avec sa pastille, mais ne crée aucun point de
  tendance ; la fiche dit pourquoi (phrase du §2).
- Le Coach ne la propose pas comme référence ; s'il la cite, c'est comme « sortie consultée, non retenue ».

## 7. Ce que Work garde libre

Mise en page exacte (espacements, ordre des puces), composants Material, animations, tailles ; le groupe « Trace GPS »
peut être un menu ou une section repliable. Ne pas figer : les seuils d'affichage des distances, le libellé
« À relire » s'il entre en conflit avec un terme Progrès existant (le signaler).

## 8. Ce qui est demandé à Work (CW-OUTDOOR-005)

Raccorder §1 à §6 dans `OutdoorRecordingPanel.kt` et la fiche d'activité ; formater date, sport et source des
candidats ; garder tous les tests Work verts et adapter `OutdoorJournalUiTest` aux nouveaux libellés ; Robolectric :
360 dp et police 200 % (le reçu et la carte candidat sur deux lignes au plus) ; Galaxy : lecture au soleil, TalkBack
(« Ajoutée au journal sportif, voir l'activité, bouton »). Retour attendu : captures des quatre états (§3 et §4) pour
revue Claude.

