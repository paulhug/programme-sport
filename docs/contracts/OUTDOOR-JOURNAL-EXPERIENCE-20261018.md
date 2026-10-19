# Outdoor → journal sportif : décisions Experience (réponse Claude au relais Work du 18 octobre 2026)

Réponse au relais Work « Outdoor dans l'histoire sportive » (source Work
`a08c02cf`, PR #95, document `docs/contracts/OUTDOOR-JOURNAL-WORK-20261018.md` sur
`work/substantial-convergence-20261017`), lu sur le HEAD Work `1e126ae8`. Work garde les garanties (rien au journal
avant confirmation, pas de fusion silencieuse, source non réécrite, chiffrement, restauration sans remplacement) :
**aucune n'est modifiée ici**. Ce document décide de ce que l'on montre, avec quels mots et dans quel ordre. Les
décisions portent sur `OutdoorRecordingPanel.kt` et la fiche d'activité ; elles ne demandent aucune nouvelle donnée.

Relecture faite sur le code et les textes Work (pas de rendu Android, pas de Galaxy). Ce n'est pas une validation
produit : le montage réel reste à voir sur l'appareil.

> **Révisé le 19 octobre 2026** par [CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md) : §1.4 (fiche
> « Sortie et sources », CV-JOURNAL-5 ; ligne de trace, CV-JOURNAL-7), §2 (suppression selon l'état du journal,
> CV-JOURNAL-1 ; sortie non retenue, CV-JOURNAL-6), §3 et §6 (pastille). Relais : CW-OUTDOOR-006.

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
4. **Fiche de l'activité** « Sortie et sources » (ouverte depuis le reçu, Aujourd'hui, Progrès, Coach, la recherche et le
   journal : une seule fiche, en lecture ; CV-JOURNAL-5) : sport et date locale, état (CV-JOURNAL-6), provenance (§4),
   « Distance mesurée », durées, puis la ligne de trace (CV-JOURNAL-7, remplace « Consulter la trace source » et « Trace
   GPS supprimée de cet appareil », faux après une restauration du seul journal) :
   - trace présente : « **Consulter la trace GPS** » ;
   - trace absente : « **Trace GPS absente de cet appareil** », puis « Supprimée, ou pas encore restaurée depuis son
     fichier de sauvegarde. L'activité reste dans votre journal. », avec l'action « Restaurer une trace » ;
   - lecture en échec : « Trace illisible sur cet appareil : rien n'a été modifié. »
   Enfin « Corriger les informations » (ouvre le formulaire) et « Retirer du journal sportif ». Scène :
   `experience-2027/…/journal/ActivitySheet.kt`, composant `ActivitySheet2027`.

## 2. Les mots

| Aujourd'hui (Work) | Décision Claude | Pourquoi |
| --- | --- | --- |
| « Ajouter au journal sportif » | **inchangé** | terme déjà employé ailleurs (14 occurrences) |
| « Voir l'activité du journal » | « Voir l'activité » (dans le reçu « Ajoutée au journal sportif · … ») | le reçu dit déjà où |
| « Supprimer uniquement la trace GPS » | **trois variantes selon l'état du journal** (CV-JOURNAL-1, ci-dessous) ; au journal : « Supprimer la trace GPS » + sous-texte « L'activité reste dans votre journal. » | la conséquence se dit en phrase, pas par un adverbe ; une sortie hors du journal perd tout, il faut le dire |
| retrait (fiche) | **« Retirer du journal sportif »** + sous-texte « La trace GPS reste sur l'appareil. » | retirer ≠ supprimer : deux verbes pour deux objets |
| « Temps entre mesures de déplacement » | **« Temps en déplacement mesuré »**, info : « intervalles GPS retenus ; ce n'est pas une durée d'effort continu » | lisible d'abord, exact en second |
| « Du départ à la fin : …, pauses et interruptions incluses » | **« Durée totale »** : « 1 h 12 min · du départ à l'arrêt, pauses comprises » | une étiquette courte, la précision en sous-texte |
| « Depuis le départ : …, pauses incluses » (en cours) | « Écoulé : … · pauses comprises » | même logique pendant la sortie |
| « Trace incomplète ou non qualifiée : consultable, sans repère de progression ni référence pour le Coach. » | ~~pastille « À relire »~~ (révisé par CV-JOURNAL-6, réserve §7 : « À relire » est pris par les conflits de sources) ; selon la raison typée : **« Trace incomplète · hors comparaison »** + « Données interrompues : cette sortie ne sert pas de référence. » ; **« Mesure GPS insuffisante · hors comparaison »** + « Positions trop imprécises pour mesurer la distance : la sortie reste dans votre journal, sans servir de repère. » ; cause non conservée : « Hors comparaison » + « Consultable dans le journal ; ne sert ni de repère de progression ni de référence pour le Coach. » | l'état d'abord, la conséquence ensuite ; jamais une alerte (ni badge, ni « Conflits à arbitrer ») |
| « Sortie libre » (titre par défaut) | inchangé | |

**Supprimer, selon l'état du journal** (CV-JOURNAL-1 ; `TraceDeletion` dans `experience-2027/…/journal/TraceDeletion.kt`,
variante choisie d'après `journalReceipt`). Jamais « définitivement » tant que WC-SEC-O2 n'est pas tranché (CV-COMMUN-2).

| État | Bouton (sous-texte) | Dialogue | Boutons |
| --- | --- | --- | --- |
| Pas au journal | « Supprimer la sortie » ; dessous, le lien « Ajouter d'abord au journal sportif » | « Supprimer cette sortie ? » : « Elle n'est pas dans votre journal sportif : distance, durée et trace GPS seront effacées de ce téléphone. Seul un fichier de sauvegarde de cette trace permettrait de la restaurer. » | « Annuler » · « Supprimer la sortie » |
| Au journal | « Supprimer la trace GPS » (« L'activité reste dans votre journal. ») | « Supprimer la trace GPS ? » : « Seuls les points GPS sont effacés de ce téléphone. Votre activité reste au journal ; sa fiche dira « Trace GPS absente de cet appareil ». » | « Annuler » · « Supprimer la trace » |
| Retirée du journal | « Supprimer la trace GPS » | « Supprimer la trace GPS ? » : « Cette sortie n'est plus dans votre journal : supprimer la trace efface tout ce qu'il en reste sur ce téléphone. » | « Annuler » · « Supprimer la trace » |

Règles : jamais d'identifiant, de nom d'énumération (`HEALTH_CONNECT`, `GPS`), d'instant ISO ou de nombre d'octets à
l'écran ; les dates sont locales et humaines (« sam. 18 oct., 07:42 ») ; les distances en km avec une décimale au-delà
de 1 km, en m en dessous.

## 3. La ligne d'état d'une réalisation (avant et après l'ajout)

Une seule ligne, trois états, jamais deux à la fois :
- **Pas encore au journal** : « Pas encore dans votre journal sportif. » (gris)
- **Au journal** : « Ajoutée au journal sportif · Voir l'activité » (+ la pastille « … · hors comparaison » de §2 si non retenue, CV-JOURNAL-6)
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
- Dans Progrès, une sortie non retenue (« … · hors comparaison », §2) apparaît dans la liste avec sa pastille, mais ne crée aucun point de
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
