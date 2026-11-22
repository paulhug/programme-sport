# Réception intégrée Santé — source18

**3/3 PASS, aucun échec, aucun test ignoré, sans overlay. Aucun rejeu.**

- Source : `d5508548576cb00913c93b6919eb8e530cfc8a35`
- Arbre : `528d396eae4c7d10b9ca2f5d53329796833b85d1`
- Profil : Debug Samsung, `D20=false` ; runtime compilé intégralement puis validé par l'intégrateur.
- Runtime SHA-256 : `6D507758D3E63AF5A9BA375B67FACE82D885AFEAEA2FFF8FEDFF1258BF65BBC1`
- Label : `health-mandate18-integrated` ; snapshot : `mandate18-recovery-source-snapshot.json`.

| Cas exécuté | Résultat | Durée | XML brut |
| --- | --- | --- | --- |
| `HealthConnectPermissionReturnJourneyTest` — accord puis révocation, plan actualisé sans import | 1/1 PASS | 24,523 s | `permission-return.xml` |
| `HealthHistoryCatchUpJourneyTest#realArchiveShowsUnreadPeriodsAndOpensTheActualChannelWithoutLaunchingAnImport` | 1/1 PASS | 2,187 s | `catchup-navigation.xml` |
| `HealthLocalHubJourneyTest#localHubDoesNotContactProviderEvenWithAutomaticImportConfigured` | 1/1 PASS | 10,818 s | `local-archive.xml` |

Les trois XML et `runtime-provenance.json` sont copiés octet pour octet depuis `C:\Users\emman\AppData\Local\Temp\e27-qualification-20261103\android-mandate18-recovery-evidence`, avec égalité SHA-256 vérifiée. Le journal contient les trois `QUALIFICATION_TEST_FINISHED` et `QUALIFICATION_RESULT` finaux correspondants.

**Sortie OS inconnue :** la session d'exécution `9209` n'était plus disponible à la récupération (`Unknown process id`). Aucun code de sortie zéro n'est déduit des XML. Les résultats finis ont été récupérés sans relancer les tests ; l'intégrateur a accepté ce reçu et réattribué le créneau mémoire.

Le témoin de navigation journalise l'absence du service Health Connect sous Robolectric ; le composant traite cette indisponibilité et le cas passe. Ces preuves concernent le raccord Android compilé et les archives synthétiques locales, sans qualification d'un fournisseur réel ou d'un téléphone. Les deux cas du correctif de sélection pluriannuelle `20747044` restent réservés à la future source19.
