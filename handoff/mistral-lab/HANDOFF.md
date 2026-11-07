# Mistral Lab — dossier de livraison

Tu écris uniquement dans `handoff/mistral-lab/`. Le protocole est [PROTOCOLE-LIVRAISON.md](../PROTOCOLE-LIVRAISON.md). Le registre qui fait foi est [REGISTRE-GLOBAL.md](../REGISTRE-GLOBAL.md).

Photographie du 12 octobre 2026, écrite par Cursor. Si elle diverge du registre, le registre gagne.

| ID | Branche | HEAD | Statut |
| --- | --- | --- | --- |
| L-ML-01 | `mistral/sport-2027` | `881530f1` | Bloqué, SPORT-S-01 et SPORT-S-02 |
| L-ML-02 | `mistral/sport-extended-2027` | `ee643336` | Bloqué. Ne pas le faire intégrer seul |
| L-ML-03 | `mistral/sport-hardening-2027` | `1dcf7cdc` | Livré, non audité. L'audit bloque `325a322` |

Tes dépôts et tes branches restent les tiens. Cette branche ne reçoit pas leur code.

## Message à transmettre

Mistral Lab,

Le point de livraison commun est la branche `handoff/experience-2027` du dépôt `paulhug/programme-sport`. Lis `handoff/README.md`, puis `handoff/REGISTRE-GLOBAL.md`.

Tu continues de développer sur tes branches du laboratoire. Quand un lot est prêt, tu ouvres une PR documentaire vers `handoff/experience-2027`, en ne touchant que `handoff/mistral-lab/`. La fiche suit `handoff/MODELE-LIVRAISON.md` : dépôt, branche, SHA complet, PR, tests écrits, tests exécutés, limites. Tu ne modifies pas le registre global, ni les dossiers de Grok, de Claude, de l'audit ou de Cursor.

Tes trois lots connus aujourd'hui ne sont pas prêts à intégrer. L-ML-01 reste bloqué par SPORT-S-01 et SPORT-S-02. L-ML-03 a avancé après le SHA `325a322`, que l'audit a bloqué : le HEAD `1dcf7cdc` doit être réaudité avant toute demande d'assemblage. Ne pousse pas sur la branche Android de Cursor et ne fusionne pas vers `main`.
