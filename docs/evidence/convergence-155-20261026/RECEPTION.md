# Réception #155 — convergence Android, 26 octobre 2026

Branche dédiée `codex/convergence-155-20261026`, base `ad66e482037a17223ef6211185eb006355047f1a`. Les trois HEAD annoncés ont été contrôlés à l'ouverture et avant le checkpoint. Aucun historique source fusionné, aucune écriture sur Claude, Grok, GrokBot, main ou le laboratoire S21+.

## Code reçu et corrections

- Grok L6 : delta `d70dbad8bc959bb80211eeeed71b472b511757ec` → `b5ed95d8d9a05a67408e579964505fe36ba718a1`, douze fichiers source. `RouteService` conserve les raccords de propagation des refus de la convergence. Recherche réellement appelée après un refus d'accès démontré ; alternatives service, autre profil vélo et évitement local passent les parseurs existants sur toute la géométrie. Aucun effacement de mètres interdits, raccord droit ni promesse de praticabilité.
- Corrections de réception : plafond de trois demandes partagé entre les tronçons/orientations ; délai monotone de vingt secondes partagé depuis la première recherche supplémentaire ; réponse tardive non publiée ; arrêt réseau/429/5xx partagé et annulation propagée. Aucun démarrage d'alternative après une sonde interrompue. Le transport Android existant utilise `retryTransient=false` pour ces appels.
- Alternative retenue ajoutée à `kept`, `display` et `order` : elle est effectivement sélectionnable et publiée par le service. Refus initiaux et suivants conservés jusqu'au message tronqué de l'interface. `use_sidepath` reste interdit sur les voies et l'est aussi sur les nœuds.
- Raccord Android : les cinq positions Arnold ne sont plus masquées par une ancienne condition exigeant autant d'étapes que la planche LEGACY (trois). La fiche lit déjà la séquence admise ; garde d'admission et absence de 3D automatique conservées. Les assertions des cinq positions ont été maintenues.
- Dernière sonde interrompue : `RouteVariantSearch.interpret` ne transforme plus un HTTP 429 en état COMPLETE au seul motif que toutes les sondes ont répondu.
- GrokBot : blobs sélectifs de `d6ef82ac70c7bf0e06d92108290a7ef4a035eaf9`, PR #154. Sept nouvelles postures 2D, trente images verrouillées / soixante rendus clair-sombre ; six réservées, dont les quatre cas renforcés. [Revue individuelle](VISUAL-REVIEW.md). Les 13 admissions automatiques et le vidage des déclarations de la branche source ne sont pas importés en bloc. Verrous historiques intacts, lignes du nouveau verrou reprises sans recalcul ; véritable chaîne SHA-256 vers L-CL-36.

[Provenance des blobs](SOURCE-BLOBS.json). Les 115 tests annoncés par GrokBot restent une preuve de sa branche ; ils ne sont pas comptés dans cette réception.

## Qualification réelle

**82 tests distincts réussis, zéro échec/erreur/ignoré au dernier passage applicable.** [Reçu dédoublonné](FINAL-TESTS.json), [commandes et environnement](VALIDATION.json), [échecs initiaux et corrections](DIAGNOSTICS.json). Répartition : 14 moteur, 24 transport, 24 graphiques, 20 Android.

Compilation `:app-ui:compileDebugSources` réussie avec `--dependency-verification strict`, Gradle 9.6.0, JDK 21 / outil 17, SDK 37. Code de production qualifié : `98adb650831c8f153a79810d4d4cb801980b6268`. Le commit final du reçu ajoute seulement les preuves, relais et le compteur exact du test Android ; aucune modification de production supplémentaire.

1 486 empreintes SVG historiques et 72 rendus L-CL-36 contrôlés ; les nouveaux rendus correspondent aux blobs admis dans les deux thèmes. Sept fiches Android : toutes leurs étapes, consignes, retour et réouverture ; [14 captures natives inspectées](android-captures.png), Canvas CPU/Skia. Le test du registre exige exactement 190 AUTHORED / 7 GUIDE / 1 LEGACY / 5 NONE et vérifie individuellement chaque entrée, tout en conservant le snapshot historique. Les parcours des sept guides existants et les refus à pied/vélo sont couverts par les tests ciblés et l'identité des ressources.

Les tests graphiques inchangés sont réutilisés depuis le premier passage de cette réception, les suites corrigées remplacées par leur dernier résultat. Les anciens 83/97 cas des réceptions acquises ne sont pas comptés comme réexécutés.

Échecs rencontrés conservés : ancien compteur des fautes 3D à 20 pour sept guides (réparé en gardant exactement les 20 historiques et en exigeant les 1+2 de row/RDL) ; diagnostic de dernière sonde 429 marqué COMPLETE (corrigé dans le moteur, assertion maintenue). Amorçage local : répertoire Android writable, restauration des JDK 17/21 officiels avec les empreintes épinglées du dépôt. Aucun assouplissement Gradle ni dépendance modifiée.

## Préservation et limites

[PRESERVATION.json](PRESERVATION.json) : 1 106 fichiers préexistants protégés identiques à la base, dont Android principal/Aujourd'hui, Santé, Assistant, catalogue, anatomie, guides 2D/3D, anciens registres/verrous et preuves v3/graphiques. Trois exceptions documentées : ajout sélectif à la chaîne d'admissions, déclarations restantes et raccord Android `ExerciseIllustration2027` qui cesse de comparer la séquence admise à l'ancienne planche. Les sept guides complets, six candidats 3D et deux machines bloquées ne changent pas. #152 reste indépendant.

Tests JVM et Robolectric/Canvas CPU : pas de preuve GPU, Galaxy, GPS réel ou acceptation professionnelle. Les itinéraires sont des réponses publiques enregistrées par Grok, rejouées hors réseau ; aucun nouveau sondage terrain. Compilation de la variante Android standard ; Samsung officiel non qualifié ici. Aucun APK utilisateur, Preview, Release, nouvelle clé/signature, ADB, schéma, permission, politique de sauvegarde ou SEC-O2 modifié.

## Recette physique après autorisation d'une candidate installable

1. Carte : Lille–Amiens vélo, conserver les mentions 84/11 m en cas de refus ; une alternative doit être une nouvelle géométrie mesurée, jamais le tracé interdit modifié. Pont de la Citadelle : vérifier le refus 8 m, le refus éventuel 5 m et l'absence de faux remplacement trail/carrossable.
2. Couper le réseau pendant la recherche, révoquer l'accord réseau, annuler et réessayer ; aucun appel après arrêt, aucune sélection tardive. Ne pas déduire une autorisation de passage des tags du service.
3. Catalogue : ouvrir les sept nouvelles fiches, parcourir toutes les positions (cinq pour Arnold), retour/réouverture, clair/sombre et grand texte. Lire les limites ; aucun bouton de guide 3D créé par l'admission 2D. Vérifier que cable_fly conserve son ancienne planche et que les cinq autres réserves n'affichent pas la candidate.
4. Vérifier row/RDL et un ancien guide, puis les parcours v3 déjà reçus. Cette recette reste à réaliser par le propriétaire ; rien n'est déclaré validé sur téléphone.
