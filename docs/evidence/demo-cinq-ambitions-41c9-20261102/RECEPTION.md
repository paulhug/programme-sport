# Répétition Robo des cinq ambitions — PARTIELLE, NON VERTE

Source figée : `41c9ee83f9bbb23df1a5c75467c333c2a404b829`, plus le seul nouveau `FiveAmbitionsApplicationJourneyTest.kt`. Référence : `docs/le-chemin/DEMO-CINQ-AMBITIONS.md` et décisions C5 présentes sur cette source. Aucun Main, AppModel, pack ou moteur modifié pour obtenir un résultat.

Les deux premières passes avaient une fixture incomplète : scores guidés avec `attempt` mais sans `BenchmarkRun` associé. Elles ne prouvent donc pas cinq bugs produit ; leurs observations restent bornées à ces entrées et aux préconditions non réunies. CW044 n’est pas reçu ; les fiches JSON D35 sont reçues/indexées, **croquis non démontrés**. Un gate de packaging ne valide pas un dessin affiché.

Une classe nouvelle réutilise le banc Main SDK36 existant, `AmbitionPlacementJourneyApplication`, le helper Repository de fixture, les vrais gestes P4 et une seconde connexion Room au fichier. Journal strictement synthétique : trois courses, un test10km de150jours et une suspension40s en pronation. Aucun Goal de profil, modèle téléchargé ou donnée Santé personnelle.

## Résultat réel

Après correction d'un défaut démontré du harnais, le second batch strict/offline/SDK Samsung officiel/worker1 sous `flock` termine **6tests,6échecs,0erreur,0ignoré**,37,065s JUnit ; Gradle1m34. Le premier batch rouge est conservé : `performScrollTo` demandait un parent scrollable sur des boutons fixes. Seul le helper a changé : défilement si parent scrollable, puis vrai clic affiché. Aucune assertion supprimée, aucune méthode privée appelée, aucune production changée.

Sous la fixture préliminaire incomplète, pour chacune des cinq phrases, étapes effectivement franchies : saisie exacte et confirmation ; lecture des exigences non vides et de leur raison textuelle ; conditions inconnues explicites lorsqu'une question existe, puis protocoles nommés offerts seulement ; P4 sans écriture avant confirmation ; adoption ; vrai geste Annuler immédiatement après capture du head en mémoire ; tombstone canonique qui supersède ce head, faits sportifs inchangés ; réadoption ; heldPath présent et Goal exact relu dans une seconde connexion Room. Cela ne valide pas à soi seul la justesse complète de la compréhension ou la qualité des sources documentaires.

| Phrase exacte | Sceau attendu du document | Affiché réellement | Limite constatée dans le parcours |
|---|---|---|---|
| Marathon de Paris en 3 h 15 l'an prochain | Construit | Hors champ | Aucun périmètre exact de course/seuil/puissance/impacts/récupération admis dans ce projet ; aucun candidat. |
| Réussir le grand écart | Construit | Hors champ | Les deux axes de hanche deviennent Construit après choix explicite ; mobilité thoracique et stabilité articulaire restent Hors champ. Aucune première mesure inventée ; aucun candidat. |
| Terminer la Diagonale des Fous dans deux ans | Adapté ou Accompagné | Hors champ | Ultra, montée, descente technique, excentrique, nuit, aérobie et portage restent Hors champ dans ce projet littéral. Aucune dose technique/ultra/nuit inventée. |
| Tenir une minute en apnée | Accompagné | Hors champ | Apnée sèche, respiration et récupération restent Hors champ ; la compréhension affichée a `targetFr=null` pour cette phrase. Aucun entraînement aquatique fabriqué. |
| Me mettre au kitesurf cet été | Adapté | Hors champ | Gainage Construit conditionnel après choix planche ; force de préhension, équilibre, aérobie et technique non couverts. Le test de suspension n'est pas transféré vers une autre capacité. |

Dans chaque cas, aucune source mesurée comparable n'est présentée et aucune séance candidate n'est disponible. L'ouverture SourceRefs exacte et le placement ne sont donc **pas exécutés** : absence constatée, sans substitution de mesure ni de prescription. Les cinq tests échouent finalement sur `DEMO_SEAL_MISMATCH`, après les assertions P4/undo/Room. Les traces détaillées se trouvent dans le XML.

Le cas commun préliminaire adopte réellement les cinq ambitions et les relit cinq fois dans Room. Il ouvre l'Assistant, saisit « Où en est mon chemin ? » et effectue un vrai clic d'envoi. Aucune réponse ni erreur observable n'apparaît dans les20s du harnais ; le dump montre encore l'accueil Assistant. Ce premier blocage d'interaction n'établit **pas** une réponse sémantique CW044 incorrecte : réception du clic/obstruction éventuelle après le reçu restent à diagnostiquer. Les questions suivantes, nouvelles mesures, comparaison C7, douleur et résolution ne sont **pas atteintes**. Les anciennes preuves C7 ne sont pas recomptées comme exécutées ici. Aucun hunk CW044 WIP ni faux modèle n'est raccordé.

## Contrôle de fixture corrigée

Avant toute nouvelle passe de démonstration, le score isolé a été remplacé par le cycle public existant `startBenchmark/actBenchmark` (préparation prescrite, WARMUP_DONE, BEGIN, STOP, SAVE), conservant les40s et le10km3600s vieux de150jours. Les sorties benchmark/activity/test sont liées. Le seul contrôle `canonicalFixtureHasExactMeasuredFortySecondHangAndHistoricalTenKilometres` est **vert1/0/0/0**, Gradle1m05 : `BenchmarkReducer.journalIssues` vide, `Journal.inspect` exact, lecture C4→C3 avec ses scopes et sa règle de référence28jours existants : suspension MEASUREMENT/EXACT40 ;10km MEASUREMENT/EXACT/HISTORICAL_BY_RULE3600. Aucun sceau, règle de validité ou mesure nouvelle n'est forcé.

C3 ne demandait pas le BenchmarkRun associé dans son lecteur de scores ; warmupDose1 est accepté. L'incomplétude était une garantie du journal entier, non un rejetC3 démontré. Les variantes40s et conditions sont reprises du Main `AmbitionProtocolApplicationJourneyTest` déjà qualifié. Pour les cinq phrases littérales, aucune sélection exacte hang n'était offerte (kite exige grip_strength, pas grip_endurance) ; le marathon ne reçoit pas de RUN_SCOPE par arrondi de la distance officielle. Ces limites ne doivent pas être contournées par la fixture.

Le helper précédent n'a enregistré aucun `conditions_not_invented` : les deux axes de split et la planche ont bien été choisis. Son inventaire ne couvrait cependant pas toutes les options offertes, notamment `run_continuous_minutes` pour la descente ; la répétition ne constitue donc pas une exploration exhaustive des conditions accessibles. Les cinq assertions de sceau restent inchangées et **n'ont pas été rejouées après authentification**.

## Premier défaut d'interaction reproduit après authentification

Un seul diagnostic ciblé, `assistantEntryAfterOneCanonicalReceiptReportsTheRealTapAndOfflineReply`, reprend la fixture canonique authentifiée, adopte une ambition via le vrai P4, puis ouvre l'Assistant. Cloud explicitement désactivé, politique ENGINE, aucun API/modèle ajouté. Résultat **1test/1échec/0erreur/0ignoré**,7,628s JUnit, Gradle1m04.

Avant le vrai tap, la fenêtre mesure411×891 ; le bouton Envoyer occupe(343,712)–(395,764) et Annuler du snackbar(333,713)–(391,764), avec8s d'undo restantes. Le centre du bouton Envoyer(369,738) est recouvert par Annuler. Après le tap, le texte reste « Où en est mon chemin ? », pending=null, failed=null, turns=0. Le callback `Composer.onSend`, qui vide le texte avant le sender, n'est pas atteint. L'hôte place le SnackbarHost au-dessus du contenu ; aucune correction Main n'est apportée ici. L'éventuel effet canonique du tap sur Annuler n'a pas été capturé et ne doit pas être affirmé.

Ce rouge établit un blocage d'interaction post-reçu, **pas** une réponse CW044 sémantiquement fausse. Il n'est pas transformé en vert en attendant artificiellement l'expiration du snackbar. La suite C7 reste non exécutée ; la répétition complète et les croquis restent à qualifier. Source et XML exacts joints, résultat transmis au propriétaire de Main.

## Relais physique préparé, pas exécuté

1. Reprendre le protocole canonique, le même SHA et un profil Android explicitement synthétique/jetable ; sauvegarder sa fixture. Jamais installer l'APK interne59 par-dessus un profil personnel. L'APK41c9 reste figé et identifié par SOURCE_REVISION ; la prochaine livraison propriétaire convenue exigera code>59/nom distinct.
2. Avant toute passe propriétaire, traiter les écarts ci-dessus avec les porteurs C2/C4/C5 et le raccord Assistant reçu ; ne pas changer les sceaux ou inventer des méthodes pour satisfaire le tableau. Conserver les lacunes ultra/nuit/descente technique et l'encadrement apnée/kite.
3. Sur S21 disponible, mode avion et IA en ligne désactivée, faire les cinq phrases exactes, gestes/reviews/annulation/réadoption puis placement seulement si une véritable candidate existe. Ouvrir les sources citées exactes quand elles existent. Capturer temps et états sans journal personnel.
4. Lorsque l'entrée Assistant est réellement fonctionnelle et CW044 reçu, reprendre les deux questions par ambition, chemin commun, nouvelle suspension, douleur puis résolution, sans adoption ou reprise automatique. Une simple réponse indisponible ne valide pas le sens attendu.
5. La mort de processus, le réseau vide, les captures clair/sombre360dp, le délai<3s sur téléphone, l'absence d'ANR et les garanties natives demeurent non mesurés ici. Le verdict final d'expérience appartient à Claude ; pas de passe propriétaire présentée comme prête.

**Robo/JVM seulement. D10/C10 natif : NONE.** La fumée D40 physique et une démonstration S21 ne sont pas remplacées par ces tests. Aucune campagne destinée à obtenir artificiellement un vert, aucun APK reconstruit. Le contrôle de fixture vert ne transforme pas la répétition partielle en démonstration réussie.
