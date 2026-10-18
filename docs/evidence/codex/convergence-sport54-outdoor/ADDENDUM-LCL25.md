# Réception documentaire actualisée — Sport #22, L-CL-25, Outdoor #23

18 octobre 2026. Ce document complète `PREPARATION.md` et remplace ses anciennes cibles de réception. **Aucun port Android effectué.** Le chantier #102 reste exclusivement chez Grok Bot ; sa livraison qualifiée précède toute convergence touchant les mêmes composants.

## Références vérifiées

| Livraison | HEAD vérifié | Usage |
|---|---|---|
| Sport laboratoire #22 | `4244cb15b109b0a95ba6b8c057306daa0bf1ed32` | Nouvelle réception Sport 48–54, remplace #19 comme entrée de livraison |
| Préparation Outdoor laboratoire #23 | `e379c81b06930a497d12fdc0135ce8e94c62d17e` ; code `f742a22b65fc0b6b2eb99274f44d8014927d91b3` | Distincte de G52–G55 ; évaluation de port après réception #102, pas d'import automatique |
| Fiche Experience produit #103 | `25819787939f99ee454e76f6df65e5625b2a3154` | `handoff/claude/livrables/L-CL-25.md` seulement, pas le code Experience |
| **Code Experience réellement livré** | **`abb08de0f36db288fe294b619f183f30ed66c3e2`**, `claude/youthful-faraday-jfif52` | Source sélective des composants et admissions L-CL-25 ; HEAD de branche également vérifié à ce SHA |
| Outdoor Android #102 | `16adbffde51693e8258f76574eb0b6566e06a36a` | Toujours explicitement en cours dans le checkpoint et la PR |

La comparaison #19 → #22 est `ahead`, base commune exacte `72880c98f989f38824181bbd22156ea4944ea302`. Le seul nouveau commit ajoute `SportReceptionLoopTest.kt`, le reçu de réception et HANDOFF : aucun changement de moteur supplémentaire. La fermeture de dépendances préparée depuis le moteur `9e6cd3e…` reste utile, mais **les tests et preuves de #22 doivent accompagner le port** ; ne pas importer deux fois Sport 48–54.

`SportReceptionLoopTest` a été lu : dix méthodes de test présentes, blob `fe2fc961f63ad5ce0c35a340c8a1b6ad1fbd1ef2`. Les résultats 1567 annoncés par Mistral, dont la boucle et 17 Robolectric, restent des preuves du laboratoire ; aucun résultat du futur produit n'en est déduit.

## L-CL-25 : port des composants, pas de la branche entière

Contrats réellement lus au SHA livré : `PLANNING-GUIDANCE-EXPERIENCE-20261018.md`, les lignes des six relais dans `CLAUDE-WORK-RELAYS.md`, `HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md` §6 et §7, et la fiche #103.

| Relais | Capacité et composants livrés | Adaptateur produit à préparer après réception |
|---|---|---|
| CW-PLANNING-001 | `experience-2027/.../planning/*`, `app-ui/.../Planning2027.kt` | Sortie `SportPlanner.Plan` + journal → `PlanningInput2027` ; `PlanningIntent` → transactions du journal ; ouverture/révision → recalcul ; aperçu/démarrage vers le parcours de séance existant |
| CW-GUIDANCE-001 | `OutdoorGuidanceSession.kt`, `app-ui/.../OutdoorGuidance2027.kt` | État et annonces du runtime #102 → `GuidanceInput2027` ; carte native existante dans le slot ; préférences vers le propriétaire Android des annonces, sans nouvel adaptateur GPS |
| CW-CODEX-001 | `ActivityDurations`, mots et provenance | Détails : « Durée totale », explication pauses comprises, « Durée active » ; mapper le cas du verdict vers les lignes Experience. Ne pas montrer le texte technique `Verdict.reason` ni le nom brut de source |
| CW-CODEX-002 | `GroundNature`, `GroundShares` | Mapper les parts du vrai classement ; afficher ses mots Experience. Les seuils, importance 6 et injonctions du moteur restent derrière le diagnostic développeur |
| CW-CODEX-003 | `ActivityDurations.durationFr` | Durées de discipline lisibles et « Temps de pratique mesuré dans cette discipline. » ; pas de secondes brutes ou comparaison fictive avec la cible globale |
| CW-PEDAGOGY-007 | 54 admissions, outils de dessin, poses et verrou livré | Réception sélective décrite ci-dessous ; aucune admission fabriquée ou verrou régénéré par Codex |

### Planning : décisions déjà acquises de Claude

Agenda **14 jours**, groupé par jour, sans remplissage automatique des jours vides. Trois natures distinctes : prévu (engagement), proposé (Coach avec sa raison), fait (journal réellement réalisé). Cours annulé toujours lisible et rétablissable, cours déplacé à sa nouvelle date avec origine ; exceptions datées séparées de la modification de toute la récurrence. Reçus annulables, validation du formulaire et raisons des séances non placées conservés.

Accès décidés : « Cette semaine » en Entraînement, « Voir le planning » vers l'agenda et une seule ligne Aujourd'hui si un cours existe ce jour. « Commencer » sur proposition seulement le jour même ; la séance ne se déplace pas manuellement, le planner la replace après modification des cours. Ces décisions remplacent les présentations provisoires proposées avant réception L-CL-25. Conserver les fenêtres, fuseaux et données de journal réelles ; aucun Google/Samsung Calendar.

Contrôle important : la présentation ne doit pas considérer un cours comme fait par simple proximité horaire d'une activité. Le fait vient du journal canonique et d'une correspondance explicite, sans écriture de résultat à partir d'une occurrence prévue.

### Guidage : articuler Experience et #102 sans double exécution

Réutiliser **le runtime, le GPS, la persistance et le propriétaire TTS/haptique de #102**. Les composants Claude ajoutent les deux bandes autour de la carte native et les commandes ; ils ne remplacent ni `OutdoorFollow`, ni `CourseCues`, ni l'enregistrement.

La phrase est celle de l'annonce G53, jamais reconstruite depuis une manœuvre. Progression le long du tracé, distance parcourue mesurée et distance d'activité restent distinctes. L'arrivée conserve sa source ou sa raison d'absence. Reprendre les états imprécis sans flèche, hors tracé sans route inventée, pause, signal perdu et arrivée. Arrêter le guidage ne termine pas la sortie.

`CuePlayback2027` décrit les canaux voulus : son raccord doit commander **une seule sortie Android**, pas doubler celle de #102. Tester annonce identifiée → affichage et canaux une seule fois, même après recomposition/recréation. Aucune seconde consommation de `hear`, aucun second curseur, aucun rappel d'annonce périmée. Mapper les états du module réellement reçu plutôt que supposer un `valueOf(name)` toujours compatible ; tester les nouvelles valeurs/états inconnus.

Préférences persistées, voix disponible ou indisponible dite en clair, arrêt/nettoyage du TTS et cycle de vie repris du propriétaire existant. Le contrat de notification D3 et la vibration écran éteint ne constituent pas une autorisation de nouvelle permission : ne pas ajouter `VIBRATE` ou changer la confidentialité pour satisfaire un prototype. Documenter les canaux réellement accessibles et les limites ; aucune APK maintenant.

### Admissions : préserver l'historique et qualifier la nouvelle réception

Comparaison **statique** des deux registres : 80 AUTHORED L-CL-24 → 134 AUTHORED L-CL-25, **54 nouveaux et aucun des 80 précédents retiré**. Nouveau snapshot : **134 AUTHORED, 5 GUIDE, 21 LEGACY, 41 NONE**, toujours 201 entrées. Ce n'est pas encore l'intégration de ces images dans Android.

**Anomalie de métadonnée observée :** le champ `version` du registre L-CL-25 au SHA `abb08de0…` contient encore `L-CL-24 · 2026-10-18`, comme l'ancien snapshot. Ne pas identifier la réception par ce champ seul. Le SHA livré, la liste exacte des nouvelles admissions et les empreintes de fichiers/rendus font foi ; ne pas remplacer silencieusement les preuves L-CL-24 par un manifeste portant les nouveaux chiffres.

Réception proposée :

1. Conserver la preuve L-CL-24 originale, ses 201 entrées et son manifeste au SHA `0cbe3338…`, ainsi que la déclaration séparée sans image de `swim_freestyle`.
2. Inventorier les 54 promotions et leur admission réelle dans les ressources/registre de Claude au SHA livré ; exclure toute évolution ultérieure de la branche non admise. Machines niveau 1 : appliquer la décision propriétaire et les champs d'admission livrés, sans inventer une seconde revue.
3. Importer ensemble les dépendances strictement nécessaires du peintre/matériel/poses et le verrou **livré** L-CL-25. Ne pas régénérer les empreintes. Vérifier les rendus précédemment admis et les nouveaux ; un écart de rendu revient à Claude, sans assouplir la tolérance.
4. Versionner explicitement les contrôles de réception : ancienne preuve figée, nouvelle preuve distincte, couverture du catalogue courant et crawl sans image toujours séparés. Ne pas changer simplement le compte 80 en 134 dans l'ancien témoin et prétendre que l'historique est inchangé.
5. Rejouer les tests de registre, construction des figures, verrou de rendu, fiches/vignettes, nombre d'étapes et descriptions accessibles. Les nombres d'images 542/571 cités dans les documents Claude désignent des périmètres à rapprocher du verrou livré, pas un décompte recompté ici.

Le garde-fou antérieur « 63 fichiers de production identiques à L-CL-24 » reste une preuve de **cette ancienne réception**. Le nouveau peintre admis peut nécessiter des changements autorisés par L-CL-25 ; leur acceptation exige la comparaison des rendus historiques et le nouveau verrou, pas le contournement du garde-fou ou une fausse affirmation d'identité des fichiers.

## Outdoor #23 : examen de valeur différé, sans import immédiat

Le contrat `docs/grok/PREPARATION-SORTIE.md` a été lu. La décision de portage reste postérieure à la réception de #102. Grille préparatoire :

- Priorité de fidélité si défaut réellement présent dans le produit reçu : aucune source de lieu ≠ réponse vide ; tracé conservé ≠ carte disponible ; GPX prévu ≠ trace réalisée ; aucune jonction entre géométries multisports séparées. Vérifier d'abord les protections déjà dans le produit pour ne pas les refaire.
- Comparaison de variantes : `weigh` peut compléter la lecture de géométries reçues, sans conseil de sécurité ni troisième sonde. Ne pas remplacer `RouteVariantSearch/RouteNetworkRank` ou le routeur.
- Recherche mondiale/PMTiles et sauvetage GPX : évaluer coût, données réellement distribuées, licences/attributions et bénéfice de la grosse bêta ; pas d'index mondial ni téléchargement de tuiles implicite. Aucun corps automobile inventé.
- Heures GPX reçues : conserver seulement si la clé de géométrie correspond ; fichier tronqué jamais complété artificiellement. Garder `RecordedGpx`, les sessions et le journal Android existants.

Cette grille n'est ni une nouvelle mission Outdoor concurrente ni un engagement d'intégrer tout #23.

## Qualification des six chaînes : compléments au plan initial

1. Ajouter `SportReceptionLoopTest` au socle de témoins moteur. Porter ses dix étapes sur les frontières Android réelles déjà décrites, sans présenter le test pur comme une validation d'écran.
2. Planning : tester les composants `Planning2027JourneyTest` sur les écritures réelles, la portée « ce jour/tous les cours », le reçu Annuler et les 14 jours ; aucune occurrence annulée masquée ou activité réalisée inventée.
3. Guidage : conserver d'abord les preuves de #102 ; après raccord Experience, rejouer les mêmes événements à travers ses bandes et préférences. Aucun double TTS/haptique, aucune modification de position/progression par le renderer.
4. Fiches : L-CL-24 historique intact comme preuve ; nouvelle réception L-CL-25 avec les 54 admissions ; crawl toujours sans image et pédagogique. La correction de ciblage `53a675ec` est déjà héritée de #102.
5. Réutiliser les tests Claude des mots `ActivityDurations`/`GroundNature` et ajouter les raccords aux vraies provenances produit ; diagnostic technique fermé par défaut, valeurs stockées inchangées.
6. Les deux autres chaînes (batterie partielle et import/correction Santé) gardent les témoins de `PREPARATION.md`. Le nouveau renderer ou la façade ne doit créer aucune seconde vérité.

Tous ces tests sont **à raccorder et à exécuter ultérieurement**. Cette préparation n'en a exécuté aucun. Les prototypes et résultats annoncés par Claude restent des preuves de sa branche : JVM 241/241 et 64/64, Robolectric 7/7 + 7/7 + 9/9 ; aucun Galaxy/voix réelle, aucune preuve du futur HEAD de convergence.

## Checkpoint de l'addendum

Produit : ce plan sélectif actualisé, le relevé de références et les relations d'ascendance. Aucun fichier Android, moteur, ressource graphique, test Kotlin, permission, CI, version ou clé modifié. Aucun correctif concurrent sur #102 et aucune branche d'un autre agent écrite.

Vérifié ici : accès aux sources exactes, comparaison #19 → #22 (tests et documents uniquement), source du test de réception, comptage statique des catégories et promotions dans le JSON Claude, présence des six relais et lecture des contrats. Pas de compilation, d'exécution JVM/Robolectric/instrumentée ou de rendu graphique. Validation documentaire/syntaxique et scanner ciblé consignés dans la PR ; cela ne constitue pas une qualification produit.

Blocage de convergence : #102 explicitement en cours et non réceptionnée. Prochaine action : réception de son SHA réellement qualifié, vérification des nouveaux HEAD et ancêtres, puis branche de convergence propre intégrant Sport #22 et les composants sélectionnés de L-CL-25. Évaluation de #23 ensuite selon le besoin réel de bêta. Aucun arbitrage intermédiaire du propriétaire requis ; les autorisations réservées restent hors de ce lot.
