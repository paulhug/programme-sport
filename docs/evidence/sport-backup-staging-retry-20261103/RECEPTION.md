# Admission de restauration après un nettoyage interrompu

- Base produit : `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, indépendante de la candidate16 gelée.
- Défaut : `SportBackupStaging` déclarait le dossier initialisé avant suppression des anciens temporaires. Un premier échec refusait l'ouverture ; une seconde ouverture sautait le nettoyage et acceptait les résidus.
- Contre-épreuve sur filesystem réel : entrée synthétique non supprimable comme fichier, première admission refusée puis seconde acceptée à tort ; 2 cas / 1 FAILED (`red.txt`).
- Correctif : liste lisible exigée et admission mémorisée seulement après toutes les suppressions réussies ; exclusion `@Synchronized` conservée.
- Qualification Kotlin 2.4.20 / JVM21 / JUnit4.13.2 : classe complète **2 PASS / 0 FAILED / 0 SKIP**, dont retry après correction du blocage et conservation du preview vivant pour une seconde fenêtre (`green.txt`).
- Deux seules sources compilées pour ce contrôle, empreintes jointes ; aucune base Android, clé, archive personnelle ni sauvegarde canonique utilisée ou modifiée.
- Revue indépendante journeys favorable. Aucun test téléphone ni reprise des campagnes natives déjà acquises.
