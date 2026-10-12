# L-CL-11 — R21, première utilisation et découverte : indication en ligne, Santé vide vraie, kit v1.7

- Identifiant : L-CL-11
- Date : 2026-10-13
- Agent : Claude
- Famille : 11 Experience (R21, décision D6 §6 à §9) ; 08 Santé (état vide)
- Fonctionnalité ou anomalie : sur une installation vierge, Aujourd'hui dit pourquoi la première séance est une prise de repères (indication en ligne, fermable, retenue, jamais en séance) ; Santé vide dit une phrase vraie (CL-14).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-10 `9bcd1c7e` (ancêtre) ; décision D6 ; Cursor : mémoire des indications fermées (contrat `FirstUseMemory`)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/…/discovery/FirstUse.kt` (nouveau) | règle pure : une indication par écran au plus, jamais en séance, retenue une fois fermée, tombe quand sa condition tombe |
| `app-ui/…/adaptive/FirstUse2027.kt` (nouveau) | `FirstUseHint2027`, `rememberFirstUseHint`, port `FirstUseMemory`, adaptateur **candidat** `PreferencesFirstUseMemory`, `LocalFirstUseMemory` |
| `app-ui/…/adaptive/Today2027.kt` | faits de l'hôte et place de l'indication (avant la séance du jour) |
| `experience-2027/…/health/HealthHome.kt`, `app-ui/…/adaptive/Health2027.kt` | CL-14 : « Aucune mesure reçue depuis le 8 septembre. », « Vos mesures apparaîtront ici », renvoi aux mesures plus anciennes |
| `experience-2027/src/test/…/discovery/FirstUseTest.kt`, `…/health/HealthEngineTest.kt`, `app-ui/src/test/…/FirstUse2027JourneyTest.kt` | tests |
| `docs/cursor/HANDOFF-CLAUDE-R21.md` | inventaire démontré, contrat de mémoire, raccords, consignes pour Mistral Lab et Grok, tableau des 8 scénarios |
| `docs/evidence/claude-l-cl-11/` | 6 captures Robolectric |
| `docs/design/*` (kit v1.7, D6 « livré R21 », CL-14), `HANDOFF.md` | kit et état |

Aucun de ces fichiers n'est recopié ici.

## Inventaire (installation vierge, vraie `MainActivity` sous Robolectric)

Entraînement, Programmes et objectifs, Progrès, Assistant et bibliothèque éditoriale disent déjà ce qui apparaîtra et proposent une action réelle : conformes, non modifiés. Deux lacunes démontrées, corrigées : Aujourd'hui (pourquoi une prise de repères) et Santé (phrase fausse au-delà de la fenêtre de lecture, double point). Outdoor : écrans Grok déjà validés au passage 3, hors périmètre.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `FirstUseTest` (installation vierge, première séance faite, proposition qui n'est plus une prise de repères, indication fermée, séance ouverte, une par écran, textes sans chiffre personnel) | oui | oui, JVM | 7 / 7 |
| `HealthEngineTest` (Santé vide vraie, pas de « .. ») | modifié | oui, JVM | vert ; `:experience-2027:test` 173 / 173 ; banc `harness.sh test` 356 / 356 |
| `FirstUse2027JourneyTest` (360 dp × 200 % clair et sombre, en-tête, « Compris » ≥ 48 dp, aucun dialogue ; fermeture retenue ; déjà fermée ; séance ouverte ; mémoire candidate après redémarrage) | oui | oui, Robolectric SDK 34 | 5 / 5 |
| `FirstUseTodayJourneyTest` (vraie application : affichée sur installation vierge, fermée, absente après recréation de l'activité) | oui | oui, Robolectric | 1 / 1 |
| Non-régression Robolectric `*2027*`, `*Today*`, `DesignSystemJourneyTest` | déjà écrits | oui | 78 / 78 |
| Banc desktop `compose-check.sh journeys` | — | oui | 60 / 60 |
| TalkBack parlé, émulateur, Galaxy | non | non | non exécuté |

Niveau : JVM et Robolectric. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : règle et composant d'indication de première fois ; indication d'Aujourd'hui ; Santé vide vraie ; consignes pour les écrans des autres agents (une règle dans `FirstUse.rules`, pas un second mécanisme).
- Absentes ou partielles : la mémoire durable est fournie par un adaptateur candidat ; sa forme définitive (et son effacement avec « Effacer toutes les données ») revient à Cursor. Aucune indication sur les écrans de Mistral Lab et Grok (aucun besoin démontré).

## Limites

- Sous Robolectric, l'archive Santé chiffrée ne s'ouvre pas : Aujourd'hui y montre « Réessayer la lecture de mes signaux ». Sur un appareil sans source, le bloc est masqué ; à confirmer sur Galaxy.
- Captures Santé prises un commit avant l'espace insécable « 8 septembre ».
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor fournit la mémoire (ou adopte l'adaptateur) et fait les raccords de `HANDOFF-CLAUDE-R21.md` §4.
- Responsable : Mistral Audit, puis Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-R21.md` §3 et §4.
