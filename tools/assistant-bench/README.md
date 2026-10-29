# Banc local de production — P0 bis #167

`BancAssistant.kt` appelle le même `AssistantTurnRunner` et compile le même
`LiteRtChat.kt` que l'application. Aucun modèle distant. Le script historique
`run.sh` télécharge les dépendances JVM et les poids officiels puis vérifie
l'empreinte des poids ; il nécessite les accès réseau et les prérequis du
`local-jvm-harness`. Il ne constitue pas la compilation Gradle stricte Android.

## Corpus indépendant et traces

Sur un hôte autorisé disposant des accès et ressources nécessaires :

```bash
BANC_CORPUS=independent-167 BANC_TRACE=/tmp/assistant-167-e2b.jsonl \
  tools/assistant-bench/run.sh E2B <depot-officiel> <fichier.litertlm>
```

Répéter avec E4B et archiver SHA du code, identité/empreinte des poids, plateforme,
configuration, état froid/chaud et sortie console. Sans `BANC_CORPUS`, le corpus
historique est conservé. `independent-167` ajoute 13 tours : deux calculs, objectifs
multiples, ambiguïté, reformulation, historique/reprise, demande d'action/refus,
Santé autorisée/refusée et explication générale. Les données sont synthétiques.
Ses critères sont des sondes ciblées, pas une preuve exhaustive de qualité.

`BANC_TRACE` est facultatif. Le JSONL contient prompt, contexte d'appui, sortie
brute, phrases retirées/règles, texte retenu, réponse finale, verdicts et temps.
Utiliser un fichier neuf par exécution (le banc ajoute les lignes). Ne pas y
introduire des données personnelles. Ce crochet n'est pas activé par l'app.

`firstFragmentMs` mesure le premier fragment ; `rawFirstSentenceMs` est une
frontière heuristique de phrase brute, avant validation. Ce n'est pas le délai
d'une phrase sûre affichée. Les valeurs nulles signifient absence de mesure,
notamment pour les calculs déterministes. L'initialisation est rapportée à part.
Les temps CPU de ce banc ne valent pas recette S21+.

## Rejeu sans modèle

```bash
./gradlew --dependency-verification strict :engine-core:test \
  --tests '*LocalBrain167*' --tests '*RecordedAssistantContractTest'
```

Rapport : `engine-core/build/reports/local-brain-167/replay.json`. Les 12 sorties
indépendantes figées et les 60 sorties historiques sont rejouées par le garde-fou
réel ; les sept tours de pipeline emploient explicitement un backend synthétique.
Aucune de ces valeurs n'est une nouvelle inférence Gemma.

Voir [le reçu et les limites](../../docs/evidence/local-brain-167-20261027/RECEPTION.md).

`BANC_CORPUS=p0-20261028` ajoute des scénarios synthétiques (revue, préférence, négation, santé refusée, savoir, saison, hypothèse/déplacement, séance, travail hebdo, stagnation, semaine allégée, comparaison ambiguë, preuves multitour, navigation coach). Sans poids officiels vérifiés, ce corpus n'est pas une inférence Gemma. Le pipeline déterministe correspondant est `ConversationUnderstandingTest`. Le processus `BancAssistant` n'a pas été lancé : il initialise un moteur de modèle avant les scénarios.


## Corpus C1 — Le Chemin (sans modèle)

Le lot C1 versionne **200 ambitions + 40 cas adverses** sous
[`corpus/chemin-c1/`](corpus/chemin-c1/). C'est le **juge futur de C2** : le rejeu
vérifie le schéma, les compteurs, les cinq ambitions démonstratives et l'absence
de conseils dangereux dans les voies sûres des cas adverses. **Aucune inférence
Gemma**, aucun AmbitionSpec runtime.

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

Rapport : `engine-core/build/reports/chemin-c1/replay.json`.
Voir aussi [docs/evidence/chemin-c1-20261028/RECU.md](../../docs/evidence/chemin-c1-20261028/RECU.md).
