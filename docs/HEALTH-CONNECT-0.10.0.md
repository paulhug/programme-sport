# Health Connect 0.10.0 — changements et reprise

## Utilisation

Dans **Profil → Configurer Health Connect**, choisir les catégories et la période initiale, puis **Actualiser les données et l’aperçu**. La lecture reste demandée par l’utilisateur, au premier plan. Les changements lus sont conservés sur l’appareil jusqu’à la confirmation. Fermer puis rouvrir cet écran retrouve l’aperçu ; cela ne lit pas de nouvelles données du fournisseur.

La première lecture des séances, du poids, de la fréquence cardiaque au repos et de la VFC couvre 7, 14 ou 28 jours. Les lectures suivantes suivent les changements par catégorie. Une modification d’un élément déjà connu peut avoir une date plus ancienne que la période initiale. Élargir la période provoque une lecture complémentaire, après consommation de l’ancien suivi. Une donnée créée pendant la lecture est comparée à l’heure de réception des changements et conservée, même si elle dépasse l’heure de fin du premier aperçu. Pas et sommeil sont toujours recalculés avec les agrégats journaliers du fournisseur sur la période choisie.

**Confirmer la vérification** enregistre les éléments cochés et termine cet aperçu. Un élément laissé décoché est ignoré pour ce lot. Une prochaine modification du même élément peut être proposée à nouveau. Fermer l’écran ou modifier la sélection ne confirme rien.

## Suppressions

Le fournisseur signale des identifiants supprimés, sans date de suppression. L’interface affiche donc une **date de détection**. Seule une copie importée restée intacte peut être retirée du journal actif depuis cet écran, par une case initialement décochée. Une activité manuelle associée ou une correction locale reste conservée. Le signalement et la décision sont audités et inclus dans les exports du journal. Une copie retirée ne contribue plus aux calculs ; son historique reste traçable.

Les suppressions antérieures à l’activation de ce suivi ne peuvent pas être reconstituées. Si Health Connect indique un suivi expiré, l’application relit la période choisie et affiche une limite explicite : les suppressions pendant l’interruption ne sont pas déduites de données absentes. Un résultat agrégé absent n’est ni une preuve de suppression, ni un zéro. Les anciens totaux de pas/sommeil restent alors conservés et peuvent être corrigés manuellement.

## Reprise et confidentialité

Une page de changements et son nouveau curseur sont enregistrés ensemble dans une transaction Room. Une interruption reprend depuis cette dernière page durable. L’écriture du journal confirmé est une autre transaction : si l’application se ferme avant l’acquittement de l’aperçu, les identifiants et les reçus de suppression empêchent un double comptage au redémarrage.

Les curseurs et l’aperçu sont chiffrés avec AES-GCM et une clé Android Keystore. Ce suivi local n’est jamais ajouté aux exports JSON/CSV. Une restauration ou un effacement du journal l’invalide dans la même transaction. Une ancienne lecture en cours ne peut pas le rétablir ensuite. La déconnexion et la réinitialisation du suivi effacent également cet état, en conservant le journal déjà confirmé. En cas de clé devenue inaccessible, l’erreur reste visible et **Réinitialiser le suivi des imports** permet une nouvelle lecture ; aucun effacement implicite du journal.

Une permission retirée empêche la confirmation et retire les changements non confirmés de cette catégorie lors de la prochaine vérification des autorisations. La saisie manuelle reste accessible. Aucun nouveau droit de lecture en arrière-plan, d’historique étendu, d’écriture ou de localisation n’est demandé.

## Limites de cette étape

- Pas encore de planification automatique WorkManager ni de fenêtres 15 h / 23 h.
- Pas de rattrapage garanti des suppressions après expiration, réinstallation, restauration, réinitialisation du suivi ou mise à jour depuis la 0.9 sans curseur existant.
- Pas de suppression automatique à partir d’un agrégat absent ; les changements plus anciens que la période relue des agrégats ne sont pas explorés.
- Les activités associées conservent leurs valeurs locales ; une modification de la source ne réécrit pas leur réalisé.
- Limites de lecture/staging : 5 000 éléments, 100 pages par flux et appel borné. Une interruption conserve les pages déjà enregistrées. Vérifier les éléments en attente avant de poursuivre un volume dépassant cette limite.
- Vérification réelle du fournisseur et d’Android Keystore sur Galaxy S25+ encore à effectuer. Les tests locaux utilisent des fournisseurs contrôlés, une base Room réelle sous Robolectric et une clé AES de test injectée ; ils ne valident pas le dialogue système du téléphone.

## Références techniques

Les API de changements et leur expiration suivent la [documentation Android Health Connect](https://developer.android.com/health-and-fitness/health-connect/sync-data). Le chiffrement utilise les mécanismes décrits par [Android Keystore](https://developer.android.com/privacy-and-security/keystore). Dépendance conservée : `androidx.health.connect:connect-client:1.1.0` ; les signatures ont été vérifiées dans ses sources officielles. Aucun accès privé supplémentaire à un fournisseur n’est supposé.
