# Revue de sécurité — 0.14.0

Périmètre : éditeur local de séance. Le lot Health automatique 0.13 est conservé. Aucun nouveau composant Android, permission, domaine réseau, SDK ou chargement de code distant n’est ajouté.

- Les imports ne déclenchent pas une adaptation de séance. Chaque changement passe par un aperçu, une nouvelle validation et une transaction vérifiant les révisions du journal.
- Anciennes cibles et résultats conservés ; ajout, remplacement et retrait ne créent pas de séries réalisées. Une restauration contrôle les références de volume et l’instantané d’annulation. Les volumes nuls, négatifs ou attribués à un exercice absent sont refusés.
- Room 10 protège le nouveau format contre un lecteur ancien. La migration 9→10 ne transforme ni le journal ni le checkpoint santé chiffré.
- Les tests couvrent l’aperçu périmé, l’absence d’écriture en cas de refus et les sauvegardes altérées. Les limites de taille et de structure des imports précédentes restent applicables.

Le conditionnement exige une construction complète vérifiée strictement, des tests sans échec, la correspondance des sources, un manifeste accepté par les 22 contrôles APK et le certificat essai 2 attendu. Les 9 tests des outils de contrôle font partie de cette même étape. Les résultats exacts sont dans `evidence/verification.json`, `evidence/apk-security.json` et `evidence/security-gate-tests.txt`.

Les verrous des 123 coordonnées runtime n’ont pas changé depuis l’interrogation OSV complète du 16 septembre 2026, sans avis connu signalé. Le rapport doit rester complet, récent et correspondre aux verrous pour que le paquet soit produit. Une recherche d’avis connus et ces contrôles techniques ne certifient pas l’absence de toute vulnérabilité ni un verdict Google Play Protect.
