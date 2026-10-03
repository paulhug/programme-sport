# Correction de l’écran Samsung après le premier essai Galaxy

## Constat physique et cause racine

Les deux photos fournies par le propriétaire montrent le lecteur Samsung superposé à
Aujourd’hui : séance du jour, actions, dates et navigation inférieure se chevauchent.
Le premier APK signé du run 42 est donc **bloquant pour la recette**, malgré sa compilation,
sa signature valide et ses tests précédents. Aucune lecture Samsung physique réussie n’est
déduite de ces photos.

Dans `SportApp`, le centre Synchronisation se fermait puis affectait `modal = "samsung-health"`.
Le `when (modal)` était composé **après et hors du Scaffold**. `SamsungHealthEntry` produit une
`Page`, pas un `Dialog` : Aujourd’hui était de nouveau composé dans le Scaffold, puis la page
Samsung transparente était peinte au-dessus, sans ses marges. `Page` avait déjà `fillMaxSize`
et `verticalScroll` ; ces deux propriétés seules ne pouvaient pas corriger le routage.

L’audit des autres branches a retrouvé exactement le même défaut pour **l’import TCX**.
Health Connect, recherche de fonctions, carte corporelle, formulaires, composition de séance
et confirmations utilisent déjà `FormDialog`/`Dialog`/`AlertDialog` ; ils ne sont pas déplacés.

## Correction ciblée

- Deux destinations typées `SyncPage`, affichées dans une branche exclusive du contenu du
  Scaffold. Aujourd’hui et le centre Synchronisation ne sont plus composés derrière.
- `Surface` opaque à la couleur de fond du thème, remplissant l’espace disponible.
- Marges du Scaffold appliquées puis consommées ; marge IME restante sur la page.
  Navigation inférieure conservée hors du contenu défilant.
- Le scroll existant de `Page` reste responsable de rendre tous les contrôles atteignables.
- Retour visuel et retour Android ramènent à Synchronisation ; changement d’onglet ou de
  fonction quitte la page. La destruction du lecteur conserve ses protections existantes
  (annulation, aperçu effacé, restauration de `FLAG_SECURE`).

Aucun changement de version, de clé, de manifeste, de schéma de stockage, de workflow,
d’adaptateur Samsung, de prompt ou de classe Assistant. Seule la branche
`chatgpt/samsung-health-android-043` est concernée.

## Validation

Avant correction, les deux tests `NavigationRoutesTest` Samsung et TCX échouent effectivement
avec « Did not expect any node but found 1 » pour `À votre rythme` : reproduction du défaut
observé, pas seulement un test écrit après le correctif.

Les nouveaux parcours `SamsungNavigationJourneyTest` partent de **MainActivity réelle** :
Aujourd’hui → Plus → Synchronisation → Samsung, choix de famille, saisie des deux dates,
GPS décoché/coché/décoché, boutons d’autorisation/lecture, archives, Retour, retour système,
import TCX, changement d’onglet et réouverture. Ils contrôlent l’absence d’Aujourd’hui et du
hub, une seule racine UI, et les limites des contrôles par rapport à la page et à la navigation.

Les données et dates de ce banc sont explicitement **des fixtures de test**, dans un dépôt
mémoire vide. Les captures natives sont produites sous `app-ui/build/screenshots/samsung-ui-*`.
Elles ne sont pas des captures du Galaxy et ne prouvent aucune autorisation ni lecture Samsung.
Le test de clavier injecte un inset IME synthétique ; il ne simule pas le clavier Samsung complet.

Résultat local du **3 octobre 2026 UTC** : **24 tests réussis, zéro échec**, avec l’AAR
officiel 1.1.0 et vérification stricte des dépendances : 18 `NavigationRoutesTest`,
4 `SamsungNavigationJourneyTest`, 2 `SamsungHealthScreenTest`. Commande :

```sh
SAMSUNG_SDK_AAR=/chemin/officiel/samsung-health-data-api-1.1.0.aar \
  gradle :app-ui:testDebugUnitTest \
  --tests '*NavigationRoutesTest' --tests '*SamsungNavigationJourneyTest' \
  --tests '*SamsungHealthScreenTest' --dependency-verification=strict
```

Parcours natifs : **411 × 891 dp et 360 × 640 dp sur API 36**, puis **360 × 640 dp,
police 130 %, API 34**. Les captures ont été inspectées visuellement. Le cas insets
injecte barre d’état 24 px, navigation système 32 px et clavier 360 px ; il vérifie
que la page commence sous la barre supérieure et se termine au-dessus du clavier.
Un toucher du bouton Lecture avec une date de test invalide atteint bien l’action
et son erreur locale, avant tout accès au service Samsung.

`check_modal_routes.py` : 14 modales traitées ; `check_destinations.py` : 16 destinations
déclarées/routées ; `git diff --check` réussi. Les premières itérations du nouveau banc
ont révélé l’attente d’un ViewModel de test non abonné, alors que l’écran réel était chargé :
le banc attend maintenant l’état effectivement affiché et conserve l’activité réelle.
Les anciens tests en mode LEGACY restent complétés par ces nouveaux rendus NATIVE.

## Recette de l’APK corrigé

Installer le nouvel APK signé **comme mise à jour**, sans désinstaller la Preview. L’ancien
APK du run 42 ne contient pas cette correction. Le correctif est le commit `0f808f0b43de1d9d3d7948e68eb6b2d7b669cf95`,
compilé et signé par le run **43 / 37081166597**, réussi le 3 octobre en 16 min 30 s.
Son SHA-256 et les vérifications du fichier téléchargé sont consignés dans [RECETTE-SIGNEE-GALAXY.md](RECETTE-SIGNEE-GALAXY.md).

1. Ouvrir Plus → Synchronisation → Samsung Health direct. Le titre et Retour doivent apparaître
   dans une page opaque ; aucune séance d’Aujourd’hui ni ses boutons ne doivent apparaître.
2. Faire défiler jusqu’aux dates, ouvrir le clavier, modifier les dates puis refermer le clavier.
   GPS, Autoriser cette famille, Lire une page et Archives doivent rester atteignables.
3. Vérifier Retour puis le geste Retour Android : retour au centre Synchronisation. Vérifier
   aussi Importer un fichier d’activité, corrigé par le même mécanisme.
4. Reprendre alors les autorisations et la lecture de la recette Samsung signée. Les étapes
   Developer Mode déjà effectuées n’ont pas à être répétées si elles sont toujours actives.

Référence Android : [insets Material/Scaffold](https://developer.android.com/develop/ui/compose/system/material-insets)
et [consommation des insets et clavier](https://developer.android.com/develop/ui/compose/system/insets-ui).
