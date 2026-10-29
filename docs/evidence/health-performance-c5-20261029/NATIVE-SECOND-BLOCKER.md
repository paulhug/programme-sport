# Deuxième tentative native — défaut de propriété du reçu

Run 40904945666, source 771f3d234723e66d96238f515f2a63e3f10aba01. Contrôles C0/C1/C5 et 107 tests Python du banc réussis ; compilation complète du témoin et du pilote de révocation réussie. L'étape suivante s'arrête avant instrumentation : le helper exécuté avec sudo a créé le sous-dossier baseline, puis le helper non privilégié ne peut y écrire disk-space.json.

Correction technique : créer et vérifier ce dossier avec l'utilisateur du runner avant le premier nettoyage privilégié. Aucun assouplissement de permissions Android, repli TCG, assertion ou changement runtime. Le nettoyage reste borné aux fichiers jetables déjà autorisés.

**Zéro instrumentation créditée dans cette tentative.** L'échec est distinct de celui d'accès KVM du premier run. Les deux compilations ne deviennent pas des qualifications SQLCipher.

```text
2026-10-29T16:04:02.4800281Z BUILD SUCCESSFUL in 14m 35s
2026-10-29T16:04:03.2763226Z {"scope": "runner GitHub hébergé jetable, seul /usr/share/dotnet inutilisé", "beforeBytes": {"workspace": 11156250624, "temporary": 11156250624}, "afterBytes": {"workspace": 11156250624, "temporary": 11156250624}, "requiredFreeBytes": 8589934592, "dotnetRemoved": false, "ready": true, "androidSdkTouched": false, "userDataTouched": false}
2026-10-29T16:04:07.0782332Z PermissionError: [Errno 13] Permission denied: '/home/runner/work/programme-sport/programme-sport/build/reports/codex-beta-native/baseline/disk-space.json'
```
