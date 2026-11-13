# C7 — chemin explicitement détenu, décisions volontaires canoniques

Base imposée et vérifiée : `0dea7886f769bd7f0673958c0323e9fce002e3ad` (#285 après #287). Dépendances core qualifiées reçues par véritables merges : `ad99ec2a88ad931355e5fcdcbbe0a0c268257c88`, `624fe11e6e9b2ee0c4ea9212881722b17ddf792d` (inclut `d4bac2721`), `bfaa93324bba207ae58233719b27a50182b3fc53`. Leurs preuves core restent séparées, sans les additionner aux tests ci-dessous.

Le commit préparatoire `d3f4ce481` **n’est pas recevable seul** : la revue a révélé la régression gros journal ci-dessous. Le commit correctif contenant ce reçu, après les merges core, est indispensable.

## Contrat final

- `Goal.heldPath` est facultatif, absent du JSON historique quand nul. Le format v1 conserve le **PathProject entier exact**, son pack d’origine (version + SHA-256), un contexte de lecture réduit et les vrais IDs immuables des événements de référence. Lecture sans solveur, notes, pack actuel ni permission restaurée.
- DTO explicites privés dans `HeldPathCodec` : aucune annotation globale des types C2/C3/C4. `referenceContext` contient uniquement l’équipement initial du pack, le grant historique, les guides admis, `declined` et les réglages par défaut **seulement en l’absence de tête Settings**. Ce contexte ne peut pas être reconstruit depuis des événements qui n’existent pas. Aucun Input, TestResult, Observation, activité ou payload d’événement n’y est copié.
- Les valeurs métier sont réhydratées depuis les événements existants et vérifiés, dans l’ordre des IDs gelés. Leurs Goal sont débarrassés du seul champ JSON `heldPath`, sans expansion des valeurs par défaut omises dans les anciens JSON. La capture vérifie que la reconstruction retrouve exactement les faits donnés. Les décisions metadata conservent elles aussi le JSON métier original : un simple ajout de champ par défaut ne crée pas un faux changement C7.
- Bornes complètes en octets, **inchangées après la contre-épreuve** : projet 256 Kio UTF-8, contexte 512 Kio, document total 896 Kio. La liste complète des IDs relève du budget total, sans plafond arbitraire de 4 096 têtes et sans troncature. La lecture d’historique est bornée à 4 096 révisions Goal ; les références structurées d’une décision à 1 024 et sa raison à 16 000 caractères. Un dépassement, une version inconnue, un contenu corrompu ou une référence manquante entraîne un refus explicite avant publication. Des journaux dont la liste d’IDs/projet dépasse le budget ne sont pas déclarés pris en charge.
- Nouvelle adoption C6 monoambition : deux révisions techniques Goal **dans la même transaction**, pour obtenir un vrai ID de référence avant publication du chemin. Un seul Goal courant, aucune activité/séance/jalon réalisé. Un échec de la seconde révision annule aussi la première. L’undo8s revient à l’absence initiale. Le projet et ses prescriptions restent exactement ceux de l’aperçu.
- Ancien appel C6 multiambition + index : contrat Goal seul préservé ; carte/reçu disent explicitement que le chemin commun n’est pas adopté. Première adoption mono depuis la page par P4 séparée.
- `readAmbitionPath` fournit Goal, chemin détenu, faits avant et faits actuels depuis la même transaction. `preparePathDecision` relit/recompose/critique les faits réels et les sélections canoniques actuelles ; il n’accepte aucun projet fourni par l’appelant. Confirmation native P4 fraîche, usage unique, pack exact et garde de **toutes** les têtes brutes, conversations et suppressions comprises.
- `ADOPT` conserve un nouveau chemin conditionnel. `KEEP_CURRENT` garde exactement le chemin et sa référence, enregistre le refus sourcé et empêche la même reproposition. `RECONFIRM_CURRENT` est distinct : le helper core qualifié exige STABLE, de nouvelles activités réellement observées, tous les faits hors activités identiques, même pack/registre, relecture C4 et contenu/doses/preuves inchangés. Seule la référence de faits est renouvelée après P4, sans progression déduite. Une intention PLANNED, une correction, une autre contrainte ou une nouvelle prescription ne passe pas cette voie.
- Historique compact relu via `supersedes` réel, avec date canonique `Event.recorded` ; pas l’ordre des UUID à horloge égale. L’undo retire aussi le refus/reconfirmation actifs. `Goal.modified`, phrase, cible, statut, priorité, échéance, configuration et activités restent inchangés aux seules décisions de chemin. La date du snapshot gelé ne remplace pas la date de décision portée par l’événement.
- Le fingerprint C7 spécialisé appartient au core ; la garde P4 conserve séparément tous les IDs techniques réels. Le pack historique n’est jamais recalculé avec le pack courant pour réécrire le projet adopté.

## Contre-épreuve gros journal : rouge, correction, vert

Le reproducer livré `C7LargeReferenceProbe.java`, exécuté sur les classes déjà compilées avec Java17 et **`-Xmx256m`**, génère 5 000 observations manuelles synthétiques, chacune une tête canonique validée par `Journal.validate`. Il n’écrit aucune sauvegarde fixture dans Git et n’utilise aucune donnée propriétaire.

Résultat sur le commit préparatoire :

```text
heads=5000 canonicalPayloadBytes=2332780 legacyGoalReadable=true
DURABLE_CAPTURE=REFUSED: Ce chemin dépasse le format durable pris en charge. Aucun chemin n’a été adopté.
```

Le Goal C6 pouvait être produit ; la nouvelle copie redondante des faits empêchait seule le chemin durable. Après remplacement par contexte + références, **même source Java, mêmes données et même heap** : `DURABLE_CAPTURE=ACCEPTED`. Les logs `large-reference-red.txt` et `large-reference-green.txt` sont conservés. La limite totale n’a pas été augmentée.

La preuve finale Room `journalOverFiveThousandHeadsAndTwoMegabytesAdoptsExactlyWithoutCopyingItsFacts` passe la véritable restauration fixture canonique, préparation, confirmation, lecture des 5 001 références (dont le vrai premier événement Goal), copie de la sauvegarde vers un autre dépôt et undo. Tous les faits d’origine sont retrouvés exactement ; le contexte reste sous 32 Kio et ne contient ni observations, tests, ni Input. Un seul Goal nouveau est visible, les 5 000 observations restent intactes.

Exécution exacte du probe : classes `engine-core/build/classes/kotlin/main`, `domain-model/build/classes/kotlin/main`, `content/build/classes/kotlin/main`, ressources content/engine et jars runtime Kotlin2.4.20 + serialization1.9.0 ; classpath effectif conservé dans `/tmp/c7-probe-classpath`.

```sh
c7_probe_cp=$(cat /tmp/c7-probe-classpath)
/workspace/sport-toolchain/java17/bin/javac -cp "$c7_probe_cp" -d /tmp /tmp/C7LargeReferenceProbe.java
/workspace/sport-toolchain/java17/bin/java -Xmx256m -cp "/tmp:$c7_probe_cp" C7LargeReferenceProbe
```

## Correction minimale de confidentialité

`AssistantOrchestrator.request` transmettait `Entry.payload.take(1000)` dans `untrusted_evidence`. Le nouveau document Goal pouvait donc y inclure des faits historiques privés. La sentinelle synthétique `HeldPathModelBoundaryTest.automaticGoalEvidenceNeverExposesHistoricalPathOrFacts` a été exécutée **rouge** avant correction, puis **verte** après retrait du seul champ JSON racine `Goal.heldPath`, avant toute troncature. Le test vérifie que les autres champs restent strictement identiques après lecture JSON. Un Goal non décodable produit un objet vide à cette frontière, sans réémettre son payload.

Le filtre AssistantOrchestrator est strictement inchangé depuis ce rouge→vert : preuve réutilisée avec accord root après le remplacement interne du JSON retiré. Aucun transport, prompt d’instruction, routage, consentement ou accès IA nouveau. Les autres chemins effectivement lus (`canonical_goals`, Toolbox, SelectedContext, AppInventory) construisent des champs métier explicites ; aucun autre envoi brut Goal trouvé. Le document détenu et sa référence ne sont jamais un contexte automatique de modèle. Son `toString` est privé.

## Qualification finale

**28 tests distincts verts**, zéro erreur/ignoré : codec 4 ; Room C7 10 ; compatibilité adoption C6 7 ; configuration C6 6 ; frontière IA 1 réutilisée inchangée. Le rouge IA volontaire n’est pas compté vert. Les XML finaux codec/Room remplacent les résultats préparatoires de l’ancien format. Le dernier cas conditions est désormais inclus dans les 10 Room et n’est plus compté séparément.

Batch réel final dans ce worktree, après fin des builds antérieurs :

```sh
SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
  flock /tmp/experience2027-gradle.lock bash /tmp/chemin-c7-canonical-gradle.sh \
  :engine-core:test --tests 'com.programmesport.chemin.c6.HeldPathCodecTest' \
  :app-ui:testDebugUnitTest --tests 'com.programmesport.adaptive.HeldPathRepositoryTest' \
  --tests 'com.programmesport.adaptive.AmbitionAdoptionTest' \
  --tests 'com.programmesport.adaptive.AmbitionConfigurationTest' -PrequireSamsungSdk=true
```

**BUILD SUCCESSFUL 3m17s**, 96 tâches, 27 tests exécutés au total. Source du wrapper conservée dans `/tmp/chemin-c7-canonical-gradle.sh` : Gradle9.6.0, Java compilation17/tests21, `--dependency-verification=strict --no-daemon --console=plain --max-workers=1`, SDK officiel requis, init test-home existant. Aucune garde désactivée. Log final `/tmp/chemin-c7-reference-reconfirm-final.log`. Logs IA `/tmp/chemin-c7-codec-privacy-red.log` et `/tmp/chemin-c7-privacy-green.log`.

Les preuves couvrent batch atomique/deux révisions, vrais heads, zéro écrit avant Valider, chemin exact, sauvegarde/restauration/réouverture, gros journal sans copie de faits, ancien Goal aux champs optionnels omis, KEEP durable/idempotent, RECONFIRM exacte et rejet des intentions, undo sous révisions, usage unique/annulation/expiration, changement de conversation ou pack, rollback SQLite sur seconde révision et rejet atomique des références/versions invalides. Les conditions déclarées changées après adoption sont conservées au remplacement/undo du chemin, sans nouvelle mesure ni activité.

Limites : Linux JVM + Room/Robolectric API34 SQLite native ; ceci ne qualifie ni Samsung Health, ni Galaxy physique, ni SQLCipher natif. Aucun APK, suite générale, migration de table, chiffrement, permission ou moteur sportif modifié. Les futures évolutions C5/C7 et le parcours hôte restent à qualifier dans leur lot d’intégration.
