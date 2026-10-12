# Point de livraison — Programme Sport, Experience 2027

Branche : `handoff/experience-2027`, dépôt `paulhug/programme-sport`.
Base : `main` `b468ff3edd1947f2838dcbdac5544bd78143cb71` (19 septembre 2026).
Créée le 12 octobre 2026. Aucun merge, aucun cherry-pick et aucun code d'agent n'a été rapporté ici.

Cette branche est le point d'entrée unique pour **savoir** où en sont les livraisons.
Elle n'est pas une branche d'intégration Android. Elle ne reçoit pas `main` en fusion inverse, ni la branche Cursor, ni les branches de développement.

| Branche | Rôle |
| --- | --- |
| `handoff/experience-2027` | Livraisons, manifests, audits cités, registres |
| `cursor/android-convergence-2027` | Application Android assemblée par Cursor. PR [#6](https://github.com/paulhug/programme-sport/pull/6) |
| `main` | Référence stable du dépôt. Cette mission ne la modifie pas |

## Lire dans cet ordre

1. [REGISTRE-GLOBAL.md](REGISTRE-GLOBAL.md) — chaque lot, son SHA, son statut.
2. [REGISTRE-ANOMALIES.md](REGISTRE-ANOMALIES.md) — défauts ouverts. Aucun n'est clos par ce document.
3. [REGISTRE-DEMANDES.md](REGISTRE-DEMANDES.md) — demandes encore ouvertes.
4. [REGISTRE-DECISIONS.md](REGISTRE-DECISIONS.md) — arbitrages déjà écrits.
5. [PROTOCOLE-LIVRAISON.md](PROTOCOLE-LIVRAISON.md) — comment publier sans écraser un autre agent.
6. [MODELE-LIVRAISON.md](MODELE-LIVRAISON.md) — fiche à copier dans son dossier.

Le registre global fait foi pour le statut. Il sépare la dernière version livrée, la dernière version auditée et la version intégrée. Les fichiers `HANDOFF.md` décrivent la méthode. La photographie du 12 octobre 2026 qui s'y trouve a été écrite par Cursor. Chaque propriétaire la remplace par ses propres fiches dans `livrables/`. Cursor ne les écrit pas à leur place.

Complément du 12 octobre 2026, après-midi : les verdicts d'audit sont BLOQUÉ, CORRECTIONS DEMANDÉES, EN ATTENTE DE PREUVES, PRÊT À INTÉGRER. Le détail est dans le protocole. Aucun lot n'a changé de qualification technique depuis la photographie du matin.

## Dossiers

```
handoff/
├── README.md
├── REGISTRE-GLOBAL.md
├── REGISTRE-ANOMALIES.md
├── REGISTRE-DEMANDES.md
├── REGISTRE-DECISIONS.md
├── PROTOCOLE-LIVRAISON.md
├── MODELE-LIVRAISON.md
├── mistral-lab/HANDOFF.md
├── mistral-lab/livrables/README.md
├── grok/HANDOFF.md
├── grok/livrables/README.md
├── claude/HANDOFF.md
├── claude/livrables/README.md
├── audit/HANDOFF.md
├── audit/rapports/MANIFESTE.md
├── audit/validations/VALIDATIONS-2026-10-12.md
├── cursor/HANDOFF.md
├── cursor/integrations/POINTEUR.md
└── cursor/livrables/L-CU-01.md … L-CU-04.md, L-WK-01.md
```

## Règle d'intégration

Un lot passe à **Prêt à intégrer** seulement après une phrase explicite de Mistral Audit, avec les réserves nommées. Cursor lit alors cette branche, vérifie le SHA source, et intègre sur `cursor/android-convergence-2027`. Il n'intègre pas un lot bloqué ni un SHA postérieur à l'audit.

Au 12 octobre 2026, **aucun lot n'est en attente au statut Prêt à intégrer**. Le lot UI Outdoor PR #10, qualifié intégrable, est déjà assemblé. Les autres lots qualifiés avec réserve, ou livrés après leur audit, attendent un réaudit ou une correction. Détail : [REGISTRE-GLOBAL.md](REGISTRE-GLOBAL.md).

## Statuts autorisés

À développer · En développement · Livré, non audité · Audit en cours · Bloqué · Corrections demandées · Prêt à intégrer · Intégration en cours · Intégré, tests Android en attente · Validé Android · Validé Galaxy.

Validé Android exige une exécution Android réelle (Robolectric, instrumentation ou émulateur), nommée. Validé Galaxy exige une recette physique Galaxy. Aucun des deux n'est atteint par les lots de cet inventaire.
