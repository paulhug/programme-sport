# C7 — chemin explicitement détenu, décisions volontaires canoniques

Base imposée et vérifiée : `0dea7886f769bd7f0673958c0323e9fce002e3ad` (#285 après #287).
Dépendance core qualifiée reçue par merge : `ad99ec2a88ad931355e5fcdcbbe0a0c268257c88` (12 tests du lot core, non rejoués ici). Aucune réception automatique de ses évolutions suivantes.

## Contrat

- `Goal.heldPath` est facultatif et absent du JSON historique quand nul. Le format v1 conserve le **PathProject entier exact**, son pack d’origine (version + SHA-256), les faits typés de référence et leurs vrais IDs immuables. Lecture sans solveur, notes, pack actuel ni permission restaurée.
- DTO explicites privés dans `HeldPathCodec` : aucune annotation globale des types C2/C3/C4. Les références des Goal sont débarrassées de tout `heldPath` ; les payloads des événements ne sont pas imbriqués dans le document.
- Bornes complètes, sans troncature : projet 256 Kio UTF-8, faits 512 Kio, document total 896 Kio, 4 096 références et 4 096 révisions dans la lecture de l’historique. Version inconnue, contenu incomplet/corrompu, dépassement ou référence absente entraînent un refus explicite. Les faits gelés sont vérifiés contre les événements réellement conservés.
- Nouvelle adoption C6 monoambition : deux révisions techniques Goal **dans la même transaction**, pour obtenir un vrai ID de référence avant de publier le chemin. Un seul Goal courant, aucune activité/séance/jalon réalisé. Un échec de la seconde révision annule également la première. L’undo8s revient à l’absence initiale. Le projet et ses prescriptions restent exactement ceux de l’aperçu.
- Ancien appel C6 multiambition + index : contrat Goal seul préservé ; la carte/reçu disent explicitement que le chemin commun n’est pas adopté. Première adoption mono depuis la page par P4 séparée.
- `readAmbitionPath` fournit Goal, chemin détenu, faits avant et faits actuels issus de la même transaction. `preparePathDecision` relit/recompose/critique les faits réels et les sélections canoniques actuelles ; il n’accepte aucun projet fourni par l’appelant. Confirmation native P4 fraîche, usage unique, pack exact et garde de **toutes** les têtes brutes, conversations et suppressions comprises.
- `ADOPT` conserve le nouveau chemin conditionnel ; `KEEP_CURRENT` garde exactement le chemin et sa référence, enregistre la décision sourcée et empêche la même reproposition. Historique compact relu via `supersedes` réel (pas l’ordre des UUID à horloge égale), avec date canonique `Event.recorded`. L’undo retire aussi le refus actif. `Goal.modified`, phrase, cible, statut, priorité, échéance, configuration et activités restent inchangés aux seules décisions de chemin.
- La date de l’aperçu/snapshot gelé ne remplace pas la date canonique de décision portée par l’événement. Le fingerprint C7 spécialisé appartient au core ; la garde P4 conserve séparément tous les IDs techniques réels.

## Correction minimale de confidentialité

`AssistantOrchestrator.request` transmettait `Entry.payload.take(1000)` dans `untrusted_evidence`. Le nouveau document Goal pouvait donc y inclure des faits historiques privés. La sentinelle synthétique `HeldPathModelBoundaryTest.automaticGoalEvidenceNeverExposesHistoricalPathOrFacts` a été exécutée **rouge** avant correction, puis **verte** après retrait du seul champ JSON racine `Goal.heldPath`, avant toute troncature. Le test vérifie que les autres champs restent strictement identiques après lecture JSON. Un Goal non décodable produit un objet vide à cette frontière, sans réémettre son payload.

Aucun transport, prompt d’instruction, routage, consentement ou accès IA nouveau. Les autres chemins effectivement lus (`canonical_goals`, Toolbox, SelectedContext, AppInventory) construisent des champs métier explicites ; aucun autre envoi brut Goal trouvé. Le document détenu et sa référence ne sont jamais un contexte automatique de modèle. Son `toString` est privé.

## Qualification ciblée

**25 tests distincts verts**, zéro erreur/ignoré : codec 4 ; frontière IA 1 ; Room C7 6 puis seul nouveau cas conditions 1 ; compatibilité adoption C6 7 ; compatibilité configuration C6 6. Le rouge volontaire IA est conservé séparément et n’est pas compté comme vert. Les XML du premier groupe Android ont été copiés avant le dernier run unitaire : aucun résultat écrasé reconstitué depuis un autre arbre.

Commandes réelles, dans ce worktree, wrapper `/tmp/chemin-c7-canonical-gradle.sh` :

```sh
bash /tmp/chemin-c7-canonical-gradle.sh :engine-core:test \
  --tests 'com.programmesport.chemin.c6.HeldPathCodecTest' \
  --tests 'com.programmesport.HeldPathModelBoundaryTest'
# 4 codec verts, sentinelle IA rouge volontaire, puis correction minimale :
bash /tmp/chemin-c7-canonical-gradle.sh :engine-core:test \
  --tests 'com.programmesport.HeldPathModelBoundaryTest'
SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
  bash /tmp/chemin-c7-canonical-gradle.sh :app-ui:testDebugUnitTest \
  --tests 'com.programmesport.adaptive.HeldPathRepositoryTest' \
  --tests 'com.programmesport.adaptive.AmbitionAdoptionTest' \
  --tests 'com.programmesport.adaptive.AmbitionConfigurationTest' -PrequireSamsungSdk=true
SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
  bash /tmp/chemin-c7-canonical-gradle.sh :app-ui:testDebugUnitTest \
  --tests 'com.programmesport.adaptive.HeldPathRepositoryTest.changedDeclaredConditionsReviseOnlyThePathAndPreserveTheNewCanonicalGoalOnUndo' \
  -PrequireSamsungSdk=true
```

Wrapper : Gradle 9.6.0, Java compilation17/tests21, `--dependency-verification=strict --no-daemon --console=plain --max-workers=1`, SDK officiel requis et présent, init test-home existant. Aucun contournement SDK/fixtures/secrets. Logs : `/tmp/chemin-c7-codec-privacy-red.log`, `/tmp/chemin-c7-privacy-green.log`, `/tmp/chemin-c7-room-compat.log`, `/tmp/chemin-c7-conditions.log`.

Les preuves Room couvrent le batch complet/deux révisions, vraie chaîne de heads, un seul Goal visible, zéro écrit avant Valider, projet exact, sauvegarde/restauration et réouverture, ancien Goal sans chemin, KEEP durable/refus idempotent, undo sous révisions, consommation unique/annulation/expiration de revue, changement de conversation ou pack, rollback par échec SQLite sur seconde révision et rejet atomique des références/versions invalides. Le cas final couvre les conditions déclarées changées après adoption, le nouveau périmètre de comparaison et leur conservation au remplacement/undo du chemin.

Limites : Linux JVM + Room/Robolectric API34 SQLite native ; ceci ne qualifie ni Samsung Health, ni Galaxy physique, ni SQLCipher natif. Aucun APK, suite générale, migration de table, chiffrement, permission ou moteur sportif modifié. Les douze tests core reçus restent des preuves séparées ; les futures évolutions C5/C7 et le parcours hôte doivent être qualifiés dans leur lot d’intégration.
