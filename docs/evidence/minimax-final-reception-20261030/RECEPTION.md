# Réception indépendante MiniMax finale — 30 octobre 2026

PR brouillon [#245](https://github.com/paulhug/programme-sport/pull/245), empilée sur #243 `1134cb7c384ecc0cc231907c0c4220a808fb49fe`. Source de production/hôte : **`2d4b7b0002e24286c2bc59c4329a21006a1b4d4d`**. Correction de fixture native uniquement : **`d68aad668ee292e98e2350f0c1e0bfcb429b614f`**. Candidate finale **`50fa8099ce5a6351b07ba6ef07cddc2daac6934f`**, avec restauration d’un appel de capture optionnelle dans le seul test P6 concerné. Le HEAD documentaire final est celui de la PR ; `CODE-FINGERPRINT.json` permet de vérifier que les sources qualifiées n'ont pas changé. Horaires de rédaction en Europe/Paris ; les horodatages bruts des XML et Actions restent ceux de leurs producteurs.

**Candidate compilée et reçue côté hôte ; réception native finale F3 non prononcée.** Deux parcours natifs existants ont réussi sur la production finale. Le nouveau cas a révélé une erreur de notre fixture, corrigée et recompilée ; sa qualification finale est bloquée avant exécution par GitHub, même après un rejeu ciblé. Aucun verdict vert global. Cette candidate n'est pas une autorisation de fusion.

## Ce qui est reçu et ce qui était déjà acquis

Les HEAD distants ont été vérifiés avant réception. MiniMax publié : `05d982a60559ff77b53b3252310e14d265328fe3`. Centrale : `21e629feeecd71e37036f60b94690ab37b106e4e`. GLM observé à `7f72d20a`, au-delà du checkpoint reçu par #243 : aucun nouveau travail GLM importé. La branche originale MiniMax, #243, Outdoor, GLM, main et centrale n'ont reçu aucun push de cette mission.

Le delta final MiniMax depuis `731429d8` touche un fichier main, deux tests et quatre documents. Seuls les trois chemins de code/tests utiles sont reçus ; les cinq documents finaux sont archivés verbatim dans notre dossier indépendant, sans remplacer ceux de #243. Aucun historique étranger fusionné, aucun conflit résolu par écrasement.

| Point | Apport MiniMax vérifié | Réception et correction indépendante |
|---|---|---|
| F1 route | Primaire de chaque tronçon indépendant du budget partagé des alternatives ; reçu par #243. | Aucun changement de routage. 17 tests connectors et 8 du moteur de recherche repassés ; refus, annulations et limites restent régis par les tests/invariants déjà reçus. |
| F2 zones | Le test moteur/adaptateur utilise désormais les mêmes faits ; choix défendable. | Trois nouveaux tests à attentes littérales UTC, Etc/UTC, Paris, DST printemps/automne, minuit civil et zone absente. Moteur sans zone → UTC, adaptateur → zone système, sans changement métier. |
| F3 retour Copilote | Le bandeau placé en navigation fixe corrige le portrait ordinaire. | Trois rouges en vue courte : l'en-tête reste lazy et le retour disparaît après défilement. Rouge supplémentaire à 200 %/portrait/clavier/carte : espace du fil insuffisant. Retour compact dans la rangée de saisie existante, seuil de faible hauteur tenant compte de fontScale, pas de nouvelle barre. |
| Test AVENIRS | Ancien état provisoire remplacé par le panneau P6 et son état inactif présents. | Test conservé et exécuté ; appel optionnel `capture("clair-fil-avenirs")` rétabli par cette réception, sa suppression dans le delta MiniMax n’était pas utile au raccord P6. Ce raccord seul ne vaut pas qualification de toute la politique P6. Les garanties P6 de #243 restent référencées à leur source. |
| Résiduel fiche exercice | L'auteur a déclaré son échec au lieu de le masquer. | Non reproduit dans quatre conditions, dont référence et campagne finale. Cause non établie ; aucun changement spéculatif de la fiche ou du test. |

## F3 : propriétés réellement contrôlées

`AssistantOriginReceptionTest` monte le vrai écran connecté et son dépôt, conserve quinze longs tours synthétiques, fait défiler jusqu'au dernier, vérifie une seule action de retour, sa visibilité/clic et la destination réelle. Cinq dimensions/tailles de texte couvrent le portrait, faible hauteur paysage, 200 %, une hauteur de clavier simulée et le portrait intermédiaire avec carte d'origine. Ces cinq tests sont **Robolectric**, pas du clavier Android réel.

Le bandeau de titre/carte est conservé ; son bouton est masqué seulement quand l'action compacte est disponible. Celle-ci réutilise `origin.back` et une description accessible « Revenir à … ». Elle occupe une place dans la rangée existante du composeur, sans hauteur supplémentaire ni déplacement artificiel de fenêtre. Le seuil de 320 dp est comparé à la taille de texte système pour éviter qu'une carte statique domine le portrait au clavier. Les règles IME, le thread et les routes d'origine restent celles de l'application.

Contre-épreuves : `RED-origin-compact.xml` conserve les trois absences de retour sur le delta MiniMax reçu ; `RED-origin-portrait-font-card.xml` conserve le manque d'espace sur notre premier checkpoint encore statique en portrait. `REFERENCE-origin-portrait.xml` montre que #243 garde l'espace mais perd le retour après défilement. `MINIMAX-ONLY-origin-portrait.xml` reproduit la hauteur insuffisante sur la production MiniMax seule (`7c1aba3f`), sans notre correctif. La vérification de hauteur y précède le défilement pour éviter le rendu coûteux du diagnostic Compose sur une liste sans hauteur ; aucune assertion retirée. Les métadonnées sont dans `BASELINE-RECIPE.json`. Les erreurs de pilote sont isolées sous `development/pilot/`, jamais comptées comme défauts du produit.

## Qualification hôte finale

**116 cas distincts réussis, zéro échec, zéro ignoré : 73 Robolectric et 43 JVM.** La campagne consolidée est rattachée à `2d4b7b00`, avec XML individuels et liste des cas, sans additionner les répétitions de développement.

| Périmètre | Classes | Cas réussis |
|---|---:|---:|
| app-ui : origines, disposition, contextes, recréation, session, fiches/lecture, zones et raccords modifiés | 15 | 78 |
| connectors : `RouteOrderedServiceTest`, `RouteAlternativeIntegrationTest` | 2 | 17 |
| engine-core : `TrajectorySimulatorV2Test`, `RouteAlternativeSearchTest` | 2 | 21 |

Complément `50fa8099` : le cas de journal vide est rejoué **avec export réellement activé**, réussi, sans échec/ignoré ; les deux PNG synthétiques API34/Robolectric, leur provenance et leur XML sont conservés dans `host/capture-followup/` et `UNIT-CAPTURE-FOLLOWUP.json`. La capture Avenirs montre le panneau P6. Ce rejeu est déjà compris dans les 116 identités distinctes ; il ne gonfle pas le total. Cette seule ligne de test est le changement hôte après la campagne consolidée, sans changement de production ou AndroidTest.

Lint passe : **0 erreur, 74 avertissements, 7 hints**. Garde d'import intégral : **762 fichiers/392 symboles**, sans exclusion ajoutée. Banc Python : **120 tests réussis** ; protections CI, références épinglées et auto-déclenchement restent stricts. Les tests déjà reçus ne sont ni supprimés ni ignorés. Les méthodes natives antérieures sont préservées octet pour octet après retrait du nouveau bloc ajouté (`REUSE-AND-PRESERVATION.json`).

Profil JVM : 800m heap, 1000m métaspace, SerialGC, forkEvery=2, un fork et un worker. Hôte 16 Gio : il ne reproduit pas les 3 Go de MiniMax. Aucun succès global de 1 013 cas n'est revendiqué. Les 3 129 cas et cinq parcours natifs de #243 restent des preuves historiques liées à leur source ; leur réutilisation est bornée aux chemins inchangés, pas recomptée ici. Aucun nouveau passage Outdoor/GLM sans nouvelle hypothèse.

## Android natif — résultats et blocage final

Premier passage [41120946455](https://github.com/paulhug/programme-sport/actions/runs/41120946455), source `2d4b7b00`, API34/KVM/GPU logiciel : deux parcours existants réussis, nouveau cas en échec avant son entrée Copilote. Notre attente interrogeait le titre enfant dans l'arbre fusionné, alors que `AskContent` fusionne son en-tête pour l'accessibilité. Le correctif de fixture `d68aad66` attend ce titre dans l'arbre non fusionné, comme l'assertion suivante le faisait déjà, et conserve la phase d'échec avant nettoyage. Aucune assertion/action/durée assouplie, aucun code produit modifié. Compilation AndroidTest et Lint repassés. Les premiers résultats assainis sont archivés dans `native/first-run.json` ; la campagne [41124816042](https://github.com/paulhug/programme-sport/actions/runs/41124816042) devait qualifier cette fixture corrigée. La présence des APK internes n'est pas un résultat d'instrumentation.

**Blocage vérifié sur `d68aad66` : deux tentatives sans runner attribué, zéro étape exécutée dans le job scope, job natif ignoré.** Jobs scope `124300351957`, puis `124302424990` après un seul rejeu ciblé ; aucune répétition supplémentaire. Une annotation existe, mais le connecteur ne permet pas d'en lire le contenu et la politique réseau refuse l'API directe. La cause détaillée (quota, facturation, capacité ou autre) reste inconnue ; aucune de ces hypothèses n'est affirmée. Le banc local ne dispose pas de `/dev/kvm`. Métadonnées exactes : `native/runner-block.json`.

Les 116 tests hôtes restent rattachés à `2d4b7b00` ; `d68aad66` ne change qu'une fixture AndroidTest, et la compilation de celle-ci/Lint ont repassé. Les deux parcours natifs réussis sur `2d4b7b00` gardent leur valeur pour cette production inchangée. **Le nouveau retour n'a aucun succès natif revendiqué**, ni sur cette source ni sur MiniMax seul. Il faudra rejouer les jobs échoués du run 41124816042 après rétablissement de l'attribution des runners, en conservant le SHA figé et toutes les assertions.

Le nouveau parcours prévu contrôle quatre modes : portrait 100 %, paysage 100 % avec IME réel, paysage 200 % avec IME réel, portrait 200 % avec IME réel. Il effectue la navigation réelle depuis une fiche d'exercice puis sa lecture contextuelle, conserve seize tours et l'identité du contexte, utilise le retour affiché et vérifie le titre exact de cette même lecture, le brouillon et l'absence de doublon dans le journal. Le callback produit existant revient à cette lecture contextuelle, pas directement à la fiche plein écran ; le test hôte vérifie séparément une destination réelle `ExerciseDetailScreen`. Deux méthodes natives existantes complètent par la recréation, les deux retours et la décision. Ne déduire leur réussite qu'à partir des résultats d'instrumentation archivés.

## Limites et évaluation

Le résiduel `exercise-sheet-tier` : **0 échec sur quatre exécutions observées dans des conditions différentes**, sans extrapolation statistique ni preuve d'absence de défaut. Analyse de synchronisation/lecture et critères de reprise dans `F4-OBSERVATIONS.md`. Les comptes de l'auteur, son ignoré et ses neuf heures ne sont pas entièrement vérifiables : audit exact dans `AUDIT-PREUVES-MINIMAX.md`, empreintes de code correctes créditées.

Galaxy physique, TalkBack réel, fournisseurs propriétaires et inférence avec poids réels **non exécutés**. L'accessibilité vérifiée est sémantique/instrumentée, pas un visa TalkBack. Aucune APK utilisateur, Release, signature, clé, permission sensible, schéma, sauvegarde ou décision du Chemin modifiée. PHANTOM-02 reste ouvert, SEC-O2 inchangée.

**Recommandation : MiniMax peut porter des lots importants bornés avec contrats et réception croisée ; cette livraison ne démontre pas encore qu'il puisse être le seul garant d'un grand parcours Android et de sa qualification finale.** F1 est solide, F2 défendable mais insuffisamment indépendant, F3 partiel. Les limites du banc expliquent plausiblement une partie du temps ; aucune répartition chiffrée des neuf heures n'est justifiable. L'analyse détaillée et les responsabilités recommandées sont dans `EVALUATION-MINIMAX.md`. Nos corrections ne sont pas créditées à MiniMax.
