# Restauration volumineuse — preuve hôte ciblée

Base `0175c16f9c149ad447f75139d2e5102946a03c4b` ; source test `2459bb086a38e4aa4dc31b3289aae2b6297eb750`.
Une seule méthode ajoutée à `LargeSportBackupRestoreTest`, aucun code de production modifié. Même fixture native :411 révisions de grande observation brute, dont le tombstone final, et5 événements canoniques (ancien Goal JSON inchangé, activité corrigée, adoption P4 Held).
Archive réelle :54 111 865 octets JSON (>50 Mio),54 111 926 chiffrés v1 AES-GCM, PBKDF2 600 000 inchangé ;416 événements et4 têtes.
**Exécuté :1 réussi,0 échec/erreur/ignoré,12,897s JUnit ; BUILD SUCCESSFUL en3m28.** Commande stricte/hors ligne filtrée sur cette seule méthode, SDK Samsung officiel vérifié ; heap1536m fixé après configuration, verrou Gradle global.
Authentification et staging réels → restauration canonique dans un journal non vide → fermeture Room → seconde connexion → reprise idempotente ; les12 colonnes du journal sont contrôlées (métadonnées et empreinte complète), y compris payload, supersedes, source, schema et tombstones.
Empreinte du journal attendu/restauré identique :`8e71e89f246ea3c23a0f01161cbeb78c730ede0ea65266b33b1bf30d39051f08`. Quatre têtes, ancien JSON exact, activité corrigée, projections Held et suppression conservés ; fichiers initiaux inchangés et staging nettoyé.
Les empreintes d'archive et phases horodatées figurent dans `result.json` et le XML. L'ancien banc déclarait54 111 809 octets ; le présent relevé porte sur les événements canoniques produits par la candidate actuelle, sans revendiquer une identité binaire entre ces deux fixtures. La structure411+5 et le format v1 sont conservés.
Aucun délai ni facteur PBKDF2 augmenté, aucun modèle/donnée personnelle/secret/clé utilisé. Aucun scénario de refus ou rollback déjà acquis rejoué.
**Limites :** Robolectric SDK34/SQLite natif hôte ; ni SQLCipher/Keystore Android, mort de processus, S21+ ou S25+. Les refus tronqué/corrompu et rollback natifs précédemment prouvés sont conservés ; leur ancien run2 n'a pas achevé le reopen/retry, donc le round-trip natif reste **non qualifié**.
