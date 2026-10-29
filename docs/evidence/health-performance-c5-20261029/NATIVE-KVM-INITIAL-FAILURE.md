# Échec initial de la recette comparative — conservé

Run 40900655297, source f693b70251a7c895af2244478c867d0f2cb1f40e. Le boot de préflight KVM a réussi ; compilation complète du témoin 639134f6 réussie. Le lancement de sa campagne a ensuite refusé l'accès KVM. **Zéro instrumentation exécutée, zéro succès Android crédité.** Aucune mesure SQLCipher de ce run.

L'accès KVM doit être vérifié et, si nécessaire, rétabli après compilation, comme le faisait déjà l'étape existante de la convergence optimisée. Le correctif reprend ce contrôle et le nettoyage borné des intermédiaires du checkout témoin jetable ; aucun repli TCG ni diminution de garde.

Les seules adaptations suivantes concernent le banc et ses empreintes : chronométrage du refus après révocation réelle sur la même archive dense ; zéro ouverture d'archive et zéro fait exigés ; comparaison sans pourcentage fictif lorsque la référence est zéro ; export en log des reçus numériques validés pour pouvoir les conserver malgré la perte du runtime local. Aucun fichier src/main modifié depuis f693b702.

Le profil JFR local complémentaire n'est pas reçu : l'environnement est devenu indisponible. Aucun résultat non poussé n'est revendiqué. Les 167 tests hôte et leurs sources restent accessibles au commit f693b702.

Artefact initial 12910910402, SHA-256 ZIP f72705a059b4a90c2bb307d40cecb8c29fddc492f893ae97ab2d6b888e5d3788, expiration GitHub 2026-11-01T15:38:22Z. Il contient des préparatifs, pas une qualification.

Extrait technique filtré des logs :

```text
2026-10-29T15:38:20.0222313Z BUILD SUCCESSFUL in 14m 50s
2026-10-29T15:38:21.5016637Z {"source_sha": "639134f661fec5709cd2462e1b89d66a48dd8a03", "acceleration": "KVM required, no software CPU fallback", "api": 34, "samsungOfficialSdk": false, "realGemmaWeights": false, "Galaxy_physique": "NON TESTÉ", "gpu": "software emulator, no Galaxy GPU claim", "gpuMode": "software", "preflightOnly": false, "campaign": "health-performance-baseline", "diagnosticOnly": false, "status": "NOT_COMPLETED", "phase": "KVM_CHECK", "failureCategory": "RuntimeError"}
2026-10-29T15:38:21.7573831Z     raise RuntimeError("KVM unavailable; refusing TCG")
2026-10-29T15:38:21.7591889Z RuntimeError: KVM unavailable; refusing TCG
```
