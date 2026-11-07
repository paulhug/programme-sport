# Manifeste des rapports d'audit

Les rapports ne sont pas recopiés. Les recopier créerait une deuxième source. Ils se lisent dans le dépôt éditorial.

- Dépôt : `paulhug/programme-sport-editorial-collecte`
- Branche : `mistral-audit/registre-2027`
- SHA lu le 12 octobre 2026 : `409077c7910f905223c0c64a58d31d1742af07ff`
- Date du commit : 12 octobre 2026, 11:38 UTC
- Sujet : cycle 4, périmètre Grok

| Chemin à ce SHA | Rôle |
| --- | --- |
| `audits/REGISTRE-AUDIT.md` | Entrées 1 à 5 |
| `audits/MISTRAL-AUDIT-CONSOLIDATION-2026-10-12.md` | Catalogue, conforme avec réserves |
| `audits/MISTRAL-AUDIT-CYCLE2-2026-10-12.md` | Cycle 2, 16 familles |
| `audits/HANDOFF-TO-CURSOR-2026-10-12.md` | Transmission du cycle 2 |
| `audits/MESSAGE-TO-MISTRAL-SPORT-2026-10-12.md` | Message du cycle 2 |
| `audits/MISTRAL-AUDIT-CYCLE3-2026-10-12.md` | Cycle 3, UI lab et kit v1.1 |
| `audits/MESSAGES-CYCLE3-2026-10-12.md` | Messages du cycle 3 |
| `audits/MISTRAL-AUDIT-GROK-CYCLE4-2026-10-12.md` | Cycle 4 |

Les fichiers `batches/lot-*.json` de cette branche sont la collecte éditoriale historique. Ils ne sont pas des rapports d'audit et ne sont pas importés ici.

Vérification :

```bash
git fetch origin mistral-audit/registre-2027
git rev-parse origin/mistral-audit/registre-2027
git grep -n "INTÉGRABLE" origin/mistral-audit/registre-2027 -- audits/MISTRAL-AUDIT-GROK-CYCLE4-2026-10-12.md
```

Le SHA doit être `409077c7910f905223c0c64a58d31d1742af07ff`, ou un descendant dont le message dit ce qu'il ajoute. Un descendant n'est pas encore inscrit dans le registre global.
