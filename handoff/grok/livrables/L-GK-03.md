# L-GK-03 — Écrans R10, R11 et R12

- Identifiant : L-GK-03
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : Recherche de lieu, itinéraire composé et zones hors ligne. L'écran affiche des faits. Il ne les calcule pas.
- Dépôt source : paulhug/programme-sport
- Branche source : grok/ui-2027-outdoor-cursor
- SHA : c25aff043400d45114fa038cbccb8932fb9f67bb
- PR : https://github.com/paulhug/programme-sport/pull/10
- Dépendances : base `cursor/android-convergence-2027` `cd806d6f`. Kit v1.1 `637c6d55` (L-CL-03). Assemblage déjà fait : L-CU-04 `b51a5998`.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| app-ui/src/main/kotlin/com/programmesport/adaptive/PlaceSearch2027.kt | R10 |
| app-ui/src/main/kotlin/com/programmesport/adaptive/LongRoutes2027.kt | R11 |
| app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineZones2027.kt | R12 |
| experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorPlanning.kt | Scènes, sans géocodeur ni téléchargement |
| app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt | Diagnostic de position seulement si la position et le mode développeur sont actifs |
| app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt | Passe `developerDiagnosticsEnabled` |
| docs/grok/ui/HANDOFF-UI-OUTDOOR.md | Transmission |
| docs/grok/ui/FICHE-RV-06.md | Exception demandée par la revue |

Aucun de ces fichiers n'est recopié ici. Le code assemblé est sur la branche Cursor, pas sur celle-ci.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| Scènes outdoor | oui | oui, par l'audit sur ce SHA | 37/37, JVM |
| app-ui Outdoor Robolectric | oui | oui, par l'audit sur ce SHA | 110/110 |
| compileDebugAndroidTestKotlin | oui | oui, par l'audit | réussi |
| OutdoorPlanning2027InstrumentedTest | oui | non | 9 tests compilés, non lancés |
| OutdoorPositionDiagnosticInstrumentedTest | oui | non | 1 test compilé, non lancé |
| Galaxy | non | non | non exécuté |

Niveau : JVM et Robolectric exécutés. Instrumentation compilée seulement. Pas d'émulateur. Pas de Galaxy.

## Limites

- Déjà assemblé en L-CU-04. Ne pas réassembler ce SHA.
- MA4-04 : les 10 tests instrumentés ne sont pas lancés.
- Les rendus sont sur la branche Cursor, pas dans ce SHA. Claude n'a pas encore tranché « Descendre » coupé ni les sous-titres ellipsés.
- La distance affichée n'est pas multipliée par les répétitions. L'hôte fournit la distance déjà comptée.
- R13 et R26 ne sont pas dans ce lot.
- Ce n'est pas Validé Android au sens Galaxy, ni Validé Galaxy.

## Fonctionnalités

- Implémentées : R10 recherche de lieu, R11 itinéraire composé, R12 zones hors ligne, diagnostic de position seulement si la position et le mode développeur sont actifs.
- Absentes ou partielles : pas de géocodeur, pas de tracé, pas de téléchargement. Dix tests instrumentés compilés et non lancés. Pas de Galaxy. R13 et R26 absents.

## Trois versions

- Dernière livrée : c25aff043400d45114fa038cbccb8932fb9f67bb
- Dernière auditée : c25aff043400d45114fa038cbccb8932fb9f67bb
- Intégrée : b51a5998db864155b4aab536bdaf74df1363c4d8 sur `cursor/android-convergence-2027`, lot L-CU-04. Pas Validé Android.

## Statut d'audit

La validation dit « conforme, intégrable ». Le registre écrit PRÊT À INTÉGRER, puis assemblé. Le fichier `handoff/audit/validations/` ne contient pas encore le mot exact PRÊT À INTÉGRER. Grok ne le réécrit pas comme un nouveau verdict. Ce n'est pas Validé Galaxy.

## Prochaine action

- Action : revue esthétique Claude, puis lancement des 10 tests instrumentés. Ne pas réassembler.
- Responsable : Claude, puis Cursor.

## Instruction d'intégration

Déjà intégré sur `cursor/android-convergence-2027`. Prochaine action du registre : revue esthétique Claude, puis lancement des 10 instrumentés par Cursor. Grok ne refait pas ces écrans.

## Extrait éventuel

aucun extrait
