# Registre des décisions

12 octobre 2026. Une décision d'un agent n'est intégrée que si le registre global le dit. Les arbitrages Claude de L-CL-04 sont écrits sur sa branche. Ils ne sont pas audités et pas assemblés.

| ID | Décision | Où c'est écrit | Effet sur l'assemblage |
| --- | --- | --- | --- |
| DEC-01 | Cursor est le seul intégrateur Android. Work est clos | `66f0d047`, `docs/WORK-FINAL-HANDOFF-CURSOR-20261012.md` | La branche d'assemblage est `cursor/android-convergence-2027` |
| DEC-02 | Pas de fusion vers `main`, pas de Release, pas d'APK sans autorisation explicite | mandats du 12 octobre 2026 | Inchangé |
| DEC-03 | La branche `handoff/experience-2027` ne devient pas une branche d'intégration | ce dossier | Les PR vers cette branche ne contiennent que des fiches |
| DEC-04 | Prêt à intégrer seulement sur phrase explicite de Mistral Audit, SHA nommé, réserves nommées | [PROTOCOLE-LIVRAISON.md](PROTOCOLE-LIVRAISON.md) | Un ancêtre qualifié ne qualifie pas le HEAD suivant |
| DEC-05 | PR #9 fermée sans fusion, remplacée par PR #10 | PR #9 `mergedAt` vide. PR #10 contenue dans la branche Cursor | Ne pas rouvrir #9 |
| DEC-06 | GEO-S-01 n'est pas retiré du registre et n'est pas « corrigé » en changeant le verrou dans l'assemblage | mandat d'assemblage Outdoor, texte S-CI | L-GK-01 reste bloqué |
| DEC-07 | Les écrans R10–R12 ne géocodent pas, ne tracent pas, ne téléchargent pas. La distance affichée est déjà comptée | cycle 4 et `OutdoorPlanningBinding` | Déjà appliqué en L-CU-04 |
| DEC-08 | Kit de référence : `docs/design/`, pas `docs/design-system/` | v1.1 `637c6d55`, vérifié absent le chemin `docs/design-system/README.md` sur le HEAD Claude | Le kit v1.3 est plus récent et non audité |
| DEC-09 | Famille 12 : le produit dit `liveOpen`, pas `liveVisible` | L-CU-03 | Déjà appliqué |
| DEC-10 | Cinq destinations de navigation. Ne pas en ajouter | registre UI Cursor | Inchangé |
| DEC-11 | D1, D2, D4, D5 écrits au kit v1.2 `936ed4d3`. D3, D6, D7 écrits au kit v1.3 `d254d001`. R17 `65e3489e`. Séances enchaînées `eeac62d8` | branche Claude | Livré, non audité. Pas une autorisation d'assemblage |
| DEC-12 | Revue esthétique famille 12, passage 1, écrite par Claude dans le kit v1.1 | `637c6d55`, cycle 3 conforme sur ce kit | N'équivaut pas à Validé Galaxy |
| DEC-13 | Issue #7 illisible (403) | tentatives Cursor des 12 octobre 2026 | La coordination passe par cette branche et par les PR, pas par cette issue |
| DEC-14 | Verdicts d'audit à quatre mots. Trois SHA par lot. Les fiches des autres agents ne sont pas écrites par Cursor | protocole, complément du 12 octobre 2026 après-midi | Aucune intégration nouvelle |
