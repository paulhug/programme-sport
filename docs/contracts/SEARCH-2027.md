# Recherche globale 2027

> Contrat Experience (Claude, branche `claude/v2-specialized-systems`), réponse au relais
> **WC-G46-SEARCH-01** (recette Galaxy 0.46 : « traction » ne trouvait aucun exercice). Moteur pur :
> `experience-2027/…/experience/search/GlobalSearch.kt` ; écran : `app-ui/…/GlobalSearch2027.kt` ;
> raccord : `GlobalSearchHost.kt` et la branche `"navigate"` de `SportApp`.

## Ce que l'on retrouve

Un seul champ (« Que cherchez-vous ? », la loupe en haut de chaque page) retrouve les **vrais
contenus** : exercices (nom français, nom anglais, variantes du catalogue), matériel (catalogue et
matériel confirmé), séances types, lexique, fonctions de l'application — et, quand **« Mes
données »** est actif, objectifs, programmes d'objectifs, séances guidées terminées, activités et
parcours enregistrés. Chaque résultat ouvre **son objet** : la fiche d'exercice, la fiche de
matériel, l'aperçu de la séance type, la trajectoire de l'objectif, le programme, le bilan de séance,
la fiche d'activité, le parcours enregistré dans le planificateur ; une définition s'ouvre sur place.
Un objet disparu entre-temps est dit (« … n'est plus disponible »), jamais remplacé.

Jamais parcourus : mesures et archive de santé (Health Connect, Samsung), conversations de
l'Assistant, notes libres des activités. Rien ne quitte le téléphone ; la page le dit sous les
résultats.

## Classement (moteur, testé)

- Mots normalisés (casse, accents, apostrophes, ponctuation), mots vides retirés, pluriel simple
  (« tractions » = « traction »). **Tous** les mots de la requête doivent répondre.
- Par mot : nom affiché exact 10 · début de mot 7 · orthographe proche 4 (distance d'édition 1 dès
  4 lettres, 2 dès 8, transposition comprise) ; autre nom réel 8/6/3 ; description 3/2.
- Bonus : nom identique à la requête +30, nom qui commence par la requête +15, autre nom identique +20.
- Groupes ordonnés par leur meilleur résultat (ordre des univers en cas d'égalité) ; 5 résultats par
  groupe, « Voir les N … » déplie (100 au plus) ; à score égal, le plus récent puis le plus court.
- La raison est dite quand ce n'est pas le nom qui a répondu : « aussi appelé « Pull-up » »,
  « dans la description », « orthographe proche » ; si tout est approché, « Vouliez-vous dire … ? ».
- Requête vide : aucune liste en vrac — suggestions et toutes les fonctions rangées par univers
  (l'ancien « Trouver une fonction » est conservé dans cet état).

## Preuves de ce lot (2026-10-10)

`GlobalSearchTest` (4, catalogue réel) ; `GlobalSearch2027JourneyTest` (2, Compose desktop, catalogue
réel) ; types Compose desktop ; captures du banc (`SearchRender`). Non vérifié ici : compilation
Android, Robolectric, Galaxy (clavier, TalkBack, grand texte) — relais **CW-SEARCH-001**.

## Arbitrage de la préparation Work (`e52f2f0`, `ObjectSearch` / `AppObjectSearch`)

**Adaptée, non adoptée telle quelle.** L'ordre de collecte de Work n'est pas un classement : le
classement, les groupes, les libellés et la navigation sont ceux de ce contrat. Les objets sont lus
dans le journal déjà chargé (`Snapshot`) ; l'adaptateur Work (lecture fraîche, périmètres
explicites) peut les fournir à la convergence sans changer l'écran, à condition de garder les mêmes
exclusions (santé, conversations, notes libres).

## Raccord Android Work — 11 octobre 2026

`GlobalSearch` vit désormais dans `engine-core/…/experience/search/GlobalSearch.kt` (même
package, même classement) pour que la façade Work puisse déléguer sans cycle de modules.
Écran Claude raccordé aux têtes autorisées via `AppObjectSearch`, révisions observées et
sélection canonique relue hors Main. « Mes données » fermé au cold start, tenu seulement
par le ViewModel ; aucune requête/activation privée dans le Bundle. [Preuves](../evidence/functional-convergence-2027/README.md).
Cette adaptation de plateforme ne modifie ni groupes, ni libellés, ni poids du contrat.
