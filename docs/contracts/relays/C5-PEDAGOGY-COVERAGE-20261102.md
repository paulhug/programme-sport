# Relais Claude — couverture pédagogique des quatre exercices C5

Réception technique, 2 novembre 2026. Aucun contenu pédagogique, dessin, golden ou verdict
d'admission n'est changé par ce relais.

Le pack C5 `5f98959ae` passe de 203 à 207 exercices et ajoute :

- `hamstring_stretch`
- `adductor_straddle_stretch`
- `couch_stretch`
- `downhill_walk`

Aucun de ces quatre identifiants n'appartient aux 191 fiches de `EssentialGuides.IDS`, ni aux
onze guides admis de `Guides.IDS`. Ils ne figurent pas non plus dans les vingt ressources
historiques mises en réserve. Les chargeurs ne font aucune résolution d'alias qui leur
donnerait une fiche existante. Le repli général du catalogue reste distinct d'une fiche admise.

La couverture corrigée du packaging est 203 = 191 fiches essentielles + onze guides admis +
`swim_freestyle` uniquement catalogue. Le vérificateur inchangé
`tools/check_samsung_recipe_apk.py`, fonction `check_resources`, refuse donc le futur pack C5
à la condition de couverture avec le message exact :

```text
Pedagogy coverage differs from the real catalogue
```

Reproduction : superposition en répertoire temporaire du pack et de son empreinte depuis le
commit C5, avec les ressources admises actuelles. Le refus intervient avant toute comparaison
des octets de l'APK. Aucun fichier du checkout, APK ou pack natif en cours n'a été modifié
pour cette vérification.

À Claude : fournir la couverture pédagogique autorisée de ces quatre identifiants et son
index technique, ou expliciter une autre politique de couverture si elle est voulue. Ce
relais n'admet aucun guide candidat, n'invente aucune illustration et n'ajoute pas ces IDs à
une exception du vérificateur pour le rendre vert. L'intégrateur reçoit ensuite le contenu
autorisé et vérifie ses octets dans l'APK final.

La qualification native en cours porte sur le pack de 203 exercices et conserve ses APK et
empreintes figés ; elle ne qualifie pas les quatre exercices C5 par anticipation.
