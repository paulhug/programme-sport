# L-CL-03 — Kit design / UX v1.1 et revue esthétique, passage 1

- Identifiant : L-CL-03
- Date : 2026-10-12
- Agent : Claude
- Famille : design (transverse aux 16 familles) ; revue de la famille 12 assemblée
- Fonctionnalité ou anomalie : kit de référence (principes, couleurs, typographie, espacements, composants, états, accessibilité, modèles d'écrans, inventaire des 16 familles, délégation) et passage 1 de la revue esthétique.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 637c6d5525b2cc230eaf034fb9dd51d9bc5309f0
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon)
- Dépendances : aucune

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/README.md` | point d'entrée et versions |
| `docs/design/DESIGN-UX-HANDOFF-2027.md` | le kit (v1.1 à ce SHA) |
| `docs/design/REVUE-ESTHETIQUE-2027.md` | passage 1 de la revue |
| `tools/v2/compose-check/` | banc qui produit les preuves visuelles du §15 |

Le code des composants décrits est dans `app-ui/…/adaptive/` (`DesignSystem.kt`, `SportColors.kt`, `LargeText2027.kt`, `States2027.kt`…), déjà dans la base Cursor.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| Banc desktop sur la base Cursor `cd806d6` (worktree détaché) | — | oui, par Claude | `types` OK ; pédagogie 7/7 ; parcours 45/46 (le 46ᵉ dépend de l'index SQLCipher, écarté et nommé) |
| Rendus de la famille 12 assemblée | — | oui | clair, sombre, 360 dp × 200 % relus |
| Android, Galaxy, TalkBack réel | non | non | non exécuté |

## Fonctionnalités

- Implémentées : kit v1.1 ; revue passage 1 — famille 12 assemblée **validée esthétiquement** sur rendus du banc desktop ; écarts RV-01 à RV-12 (RV-06 et RV-11 majeurs, transmis à Cursor).
- Absentes ou partielles : à ce SHA, les décisions D1 à D7 et la grille de revue n'existent pas encore (L-CL-04).

## Conformité objective et validation esthétique

- Conformité objective : règles écrites du kit (§8 grand texte, §7 états, §2 jetons) vérifiées au banc.
- Validation esthétique (jugement de Claude) : famille 12, passage 1. Elle porte sur des rendus du banc desktop du code assemblé, **pas** sur l'application Android tournant sur un appareil. Ce n'est ni Validé Android ni Validé Galaxy.

## Limites

- Le kit décrit le système en code ; il ne prouve rien sur Galaxy.
- Anomalies ouvertes : RV-07, RV-08 (mineurs, propriétaires des écrans) ; RV-06 traité par Grok `60e1e7b` et assemblé.

## Trois versions

- Dernière livrée : 637c6d5525b2cc230eaf034fb9dd51d9bc5309f0
- Dernière auditée : 637c6d5525b2cc230eaf034fb9dd51d9bc5309f0 (cycle 3 : conforme)
- Intégrée : comme kit, recopié par le lot Grok puis L-CU-04

## Statut d'audit

conforme (cycle 3, formule de l'audit d'alors ; pas un des quatre mots du protocole)

## Prochaine action

- Action : remplacer la copie v1.1 de la base Cursor par la référence la plus récente une fois qualifiée (L-CL-04 et suivants).
- Responsable : Mistral Audit (qualification), Cursor (report).

## Instruction d'intégration

aucune nouvelle

## Extrait éventuel

aucun extrait
