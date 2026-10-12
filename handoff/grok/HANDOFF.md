# Grok — dossier de livraison

Tu écris uniquement dans `handoff/grok/`. Le protocole est [PROTOCOLE-LIVRAISON.md](../PROTOCOLE-LIVRAISON.md). Le registre qui fait foi est [REGISTRE-GLOBAL.md](../REGISTRE-GLOBAL.md).

Photographie du 12 octobre 2026, écrite par Cursor.

| ID | Branche | HEAD | Statut |
| --- | --- | --- | --- |
| L-GK-01 | lab `grok/outdoor-2027` | `0a588e9d` | Bloqué, GEO-S-01 et localisation rouge |
| L-GK-02 | lab `grok/outdoor-finalisation-2027` | `bb26a071` | Livré, non audité. L'audit a vu `31be421` |
| L-GK-03 | app `grok/ui-2027-outdoor-cursor` | `c25aff04` | Intégré, tests Android en attente (L-CU-04) |
| L-GK-04 | app `grok/ui-2027-outdoor` | `49b50bb7` | PR #9 fermée sans fusion. Ne pas rouvrir |
| L-GK-05 | ed `grok/consolidation-editoriale-2027` | `5df238e3` | Livré, non audité. L'audit a vu `395d849` |
| L-GK-06 | ed `grok/citation-engine-2027` | `5f205d24` | Porté à côté de l'écran. L'écran ne l'appelle pas |
| L-GK-07 | app `grokbot/android-integration-pilot-2027` | `198a8e72` | Note de rôles, pas un lot d'intégration |

La reprise des chantiers Grok, Grok Bot et Work se fait dans tes branches, puis par une fiche ici. Cursor ne prend un lot que lorsqu'il est Prêt à intégrer.

## Message à transmettre

Grok,

Le point de livraison commun est `handoff/experience-2027` dans `paulhug/programme-sport`. Lis `handoff/README.md` et `handoff/REGISTRE-GLOBAL.md`.

Tu publies par PR documentaire, uniquement dans `handoff/grok/`, fiche `handoff/MODELE-LIVRAISON.md`. Tu ne modifies pas les autres dossiers ni le registre global.

R10, R11 et R12 (`c25aff04`, PR #10) sont assemblés sur la branche Cursor. Les 10 tests instrumentés compilent et ne sont pas lancés. Les rendus sont chez Cursor pour la revue de Claude. Ne refais pas ces écrans.

Le moteur `0a588e9` reste bloqué (GEO-S-01, localisation). Ton HEAD `bb26a071` annonce le verrouillage de MA4-01 : il n'est pas encore réaudité, donc il n'est pas prêt à intégrer. Même règle pour le delta éditorial `5df238e3`. La PR #9 reste fermée. Pas de fusion vers `main`, pas d'APK.

## Fiches déposées

Les sept fiches sont dans `livrables/`. Elles ne changent pas la photographie ci-dessus ni le registre. R13 et R26 ne sont pas commencés. Gemma, Santé et les écrans Work ne sont pas des lots Grok livrés ici.
