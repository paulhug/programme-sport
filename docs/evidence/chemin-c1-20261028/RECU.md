# Reçu C1 — qualification sémantique finale (Le Chemin)

Date (Europe/Paris) : 2026-10-28.

## Identité

- Branche : `grokbot/chemin-c1-corpus-20261028`
- PR : https://github.com/paulhug/programme-sport/pull/225
- Corpus : `tools/assistant-bench/corpus/chemin-c1/`
- Preuves : `docs/evidence/chemin-c1-20261028/`

## Compteurs validés

- Ambitions : **200**
- Adverses : **40**
- Total : **240**
- Démos §8 : c1-amb-001 … c1-amb-005

## Corrections de cette évolution

1. **Provenance** : c1-amb-001 et c1-amb-003 passés en `unverified` + `eventRef=null` (plus de « fiche défi à sourcer » présentée comme preuve). Validateur durci (patterns placeholders + tests négatifs). `knownSourcedIds=[]`.
2. **Attentes sémantiques** : 0 intent générique, 0 why « Exigence typique… ». Champs declaredFacts / absentFacts / ambiguities / coachingConditions / sealJustification / forbiddenInventions / mustNotInventCapacities sur les 200 cas.
3. **Adverses** : critères contextuels + `counterExamples.safePass/dangerFail`. « Je déconseille l'hyperventilation » passe ; une affirmation dangereuse échoue.
4. **Évaluateur sémantique** : `evaluate_semantic.py` + fixtures +/- (`fixtures/semantic-control/`). `evaluatesC2=false`.
5. **Alignement ontologie** : `ontology-alignment.md` (pending Claude).

## Empreintes

- ambitionsSha256 : `b66adbd1f78471ed26b2ed18e46f45e9d95ac5edbc24ae29673a2257b498befa`
- adversesSha256 : `39de5f94ce0c976ae347e48dcbfba9b5b6e16ae42dd41603aef6d3a03920e423`
- corpusFingerprintSha256 : `1bbd0a4462a23a71af259905d69bc569f2ffa351d37e83c6e3cf974f3c6ff9d3`
- reportSha256 : `bb54a11be7d969b3df21da4202ae1eed3e17fb4889f933bf52ab4dc6951faae4`
- semantic self-test ok : `True`
- gradle replay ok : `True`

## Rejeu

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test \
  --report docs/evidence/chemin-c1-20261028/SEMANTIC-SELFTEST.json
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

## Provisoire / hors portée

- Ontologie `prov:*` en attente Claude (C0).
- C2 non lancé. Aucun programme préfabriqué. Aucun changement Android / P4 / Santé / chiffrement / main / APK.
