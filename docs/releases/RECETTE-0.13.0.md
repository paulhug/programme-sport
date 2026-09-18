# Vérification 0.13.0

**395 tests automatisés réussis** : 162 pour le moteur, 56 pour les connecteurs et 177 contrôles Android locaux, sans échec ni test ignoré. Les cinq tâches de construction et vérification ont réussi avec contrôle strict des dépendances. Les correctifs de concurrence et de conservation des catégories en attente sont inclus dans ces résultats.

**22 contrôles de sécurité sur l’APK réussis**, ainsi que **9 tests des contrôles de livraison**. La signature correspond à l’identité essai 2 conservée. Android Lint : **0 erreur**, une suggestion de style « UseKtx » conservée pour pouvoir vérifier l’échec d’écriture des réglages. Analyse OSV complète du 16 septembre 2026 : 123 coordonnées Maven, aucun avis connu retourné. Ces contrôles ne garantissent pas l’absence de vulnérabilité.

Les captures des réglages ont été examinées ; les essais Android utilisent des services simulés sur API 34/35/36. La planification avec le vrai fournisseur sur téléphone et le verdict Google Play Protect ne sont pas validés ici.

## Contrôles automatisés

| Contrôle | Comportement vérifié |
| --- | --- |
| HealthAutoScheduleTest | Activation par défaut absente, horaires invalides rejetés, calcul local et changements d’heure, pas de rattrapage de jours manqués |
| HealthAutoReaderTest | Permissions et consentements distincts, révocation en cours de lecture, changement de génération, reprise sur erreur, absence de concurrence et d’écrasement d’un aperçu complet |
| HealthAutoAndroidTest, API 34/35/36 | Planification réutilisée après recréation, successeurs idempotents, annulation après retrait d’autorisation, préférences invalides désactivées, données WorkManager minimales ; aperçu chiffré et journal/séance inchangés ; rafraîchissement du statut sans écraser une lecture en cours |
| HealthAutoJourneyTest, API 34/35/36 | Activation volontaire, horaires contrôlés, permission de fond seulement après son propre bouton, désactivation, captures lisibles |
| HealthMappingTest / diagnostics | Six catégories et permission de fond séparée ; aucun accès GPS/écriture/alarme exacte/service de premier plan ; confidentialité protégée et service historique absent |
| Suites antérieures | Migrations/export/restauration, séances/corrections/timers, Samsung/doublons/agrégats, progression/camembert, cartes/200 km/GPX |
| Contrôle de livraison | Cinq tâches strictes, empreinte des sources testées, signature et manifeste de l’APK réel, dépendances verrouillées et avis récents, tests Python des contrôles de sécurité |

## Recette sur téléphone à réaliser

1. Exporter le journal, installer sur l’essai 2 précédent sans désinstaller, vérifier historique, réglages et séance éventuelle. Confirmer que les nouvelles lectures sont désactivées tant qu’elles ne sont pas choisies.
2. Avec seulement les permissions de catégories, activer les lectures au premier plan. Retourner à l’application puis vérifier et confirmer l’aperçu ; une nouvelle lecture ne doit pas doubler les faits.
3. Choisir une fenêtre future et la lecture de fond, accorder sa permission dédiée, verrouiller le téléphone. Contrôler ensuite la dernière tentative/réussite et l’aperçu. Une fenêtre Android reste approximative.
4. Fermer et rouvrir, redémarrer puis déverrouiller, changer de fuseau. Vérifier qu’un travail différé ne crée pas une accumulation de jours à rattraper. Un arrêt forcé peut nécessiter la réouverture de l’application.
5. Retirer une permission de catégorie ou de fond dans les réglages Health Connect. Aucune lecture non autorisée ne doit avoir lieu ; la séance, le journal et la saisie manuelle restent utilisables. Réaccorder puis ouvrir l’application pour replanifier.
6. Désactiver pendant une lecture, puis déconnecter ; vérifier l’absence de nouvelle lecture planifiée. Restaurer un export : automatisme désactivé, historique conservé, ancien curseur invalidé.
7. Confirmer les cas Samsung/Strava en doublon, pesage d’une balance et pas/sommeil à minuit. Les données préparées seules ne doivent pas apparaître comme activités réalisées ni changer une séance active.
8. Revoir les écrans avec grande police et les autorisations Android. La capture fournie montre une demande d’analyse Play Protect ; aucun verdict Google n’est déduit de ces tests. Garder la protection active.

Robolectric utilise des services simulés et ne valide pas le fournisseur Health Connect, Doze, le démarrage réel ni le Keystore matériel du Galaxy. Aucun test d’intrusion indépendant ou certificat de sécurité n’est revendiqué.
