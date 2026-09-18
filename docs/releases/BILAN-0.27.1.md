# Bilan — audit interne 0.27.1

17 septembre 2026. Version interne **0.27.1/code36**, dernière bêta remise **0.27.0/code35**. L’utilisateur confirme Play Protect validé sur 0.27 et un fonctionnement apparemment correct.

Sept familles de bugs corrigées et nettoyage d’un tableau temporaire de mot de passe. Rapport complet : [AUDIT-SECURITE-0.27.1.md](AUDIT-SECURITE-0.27.1.md).

**651 tests applicatifs réussis**, zéro échec/erreur/ignoré ; 14 tests d’outils ; 22 contrôles APK ; lint 0 erreur/3 avertissements. Signature essai 2 et alignements 16 Kio conformes. SQLCipher comparé à l’AAR épinglé.

Audit runtime : 124 coordonnées, aucun avis connu renvoyé. Audit élargi : 501 coordonnées, **sept avis d’outillage ouverts**, hors APK. La chaîne de construction demande un lot de mise à jour dédié. Aucun test d’intrusion externe ni rejeu des 11 tests natifs historiques.

Sources : `3c9b715ddde76da085e24cb0ebabe1c6ffaf881fb14ed975f1a71e3d13532b1c`. Binaire interne : `33b4eb8876ab1e36c2783ce321aeb57e4502259585ded68f5292dcdc91750355`.

Aucun APK supplémentaire distribué. Les corrections seront intégrées dans la prochaine bêta groupée ; elles ne sont pas encore sur le téléphone. `release_go=false` maintenu.
