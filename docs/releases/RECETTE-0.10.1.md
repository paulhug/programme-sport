# Vérification 0.10.1 — sécurité de la bêta

**260 tests automatisés réussis** : 142 moteur, 40 services/connecteurs et 78 Android locaux, dont **15 nouveaux tests de sécurité**. Aucun échec ni test ignoré. Android Lint : **0 anomalie**. Les cinq tâches ont réussi lors de la construction finale en mode de vérification des dépendances strict, sans réécriture des verrous ou empreintes. Les **16 contrôles de sécurité de l’APK** passent. La signature est identique à celle de l’essai 2.

L’analyse OSV du **16 septembre 2026** couvre les **116 coordonnées Maven runtime** résolues et ne renvoie aucun avis connu pour ces versions. La première analyse en signalait deux pour Guava 31.1-android ; l’APK utilise maintenant **33.7.1-android**. L’absence d’alerte n’est pas une garantie d’absence de faille.

## Contrôles ajoutés

| Suite / contrôle | Risque vérifié |
| --- | --- |
| `InputSecurityTest` | JSON profondément imbriqué y compris dans les chaînes d’événement, guillemets échappés, limite exacte de lecture, lecteur sans progression, UTF-8 incorrect, formules CSV, nombre excessif d’événements |
| `NetworkSecurityTest` | Hôte/port/schéma inattendu, identifiants ou fragments dans l’URL, redirection, UTF-8 réseau incorrect, fichier de cache surdimensionné |
| `SecurityIntegrationTest` | Image valide encore lisible, dimensions PNG excessives, octets invalides/trop grands, aperçu de sauvegarde périmé écarté sans changer le journal, suppression restaurée sans ancien fait protégée de la désérialisation |
| Contrôle APK AAPT2 | Mode débogage/test/profilage, liste des permissions et composants publics, liaison aux ressources TLS et exclusions de sauvegarde, absence de fichiers de clé privée |
| OSV + métadonnées Gradle | Avis connus des coordonnées runtime, remplacement de Guava vulnérable, vérification SHA-256 lors d’une construction ordinaire sans réécriture |

Les suites antérieures restent requises : séances, progression, repères, corrections, migrations, import/export GPX, cinq boucles, 200 km, cartes et Health Connect. Les tests Android sont locaux avec Robolectric API 36 ; les données sont synthétiques. Les tests cryptographiques utilisent une clé injectée et ne prouvent pas le fonctionnement du Keystore matériel.

Une première compilation a détecté une provenance omise dans la fixture du nouveau test Android ; elle a été renseignée. Le test de restauration a ensuite nécessité le pompage de la boucle d’interface pendant la lecture asynchrone et la comparaison des événements conservés, sans confondre leur état avec la date d’un nouvel export. Ces ajustements concernent le banc de test. La génération des verrous n’ayant pas abouti sur cette construction en échec, la construction stricte suivante a refusé les anciennes dépendances absentes de la référence d’empreintes. La mise à jour des verrous est donc effectuée explicitement, puis vérifiée sans réécriture. Les protections ne sont pas désactivées pour contourner un échec.

## Essais à faire sur Galaxy S25+

1. Exporter le journal JSON, installer 0.10.1 sur l’essai 2 existant sans désinstaller, retrouver les séances, profils, matériel, réglages et parcours.
2. En mode avion, ouvrir une séance et une fiche, valider un réalisé, quitter et retrouver le dernier état sauvegardé.
3. Activer le réseau, tester la carte et les surcouches, les boucles course/marche/vélo et une demande de 200 km. Interrompre puis relancer un calcul : les propositions déjà obtenues doivent rester présentes pour la même demande.
4. Exporter un petit GPX valide, le réimporter ; répéter avec un fichier invalide. L’erreur doit rester lisible et le journal ne doit pas recevoir une activité fictive.
5. Vérifier un JSON valide puis un fichier invalide : l’ancien aperçu ne doit plus être proposé à la restauration. Vérifier de nouveau le JSON valide pour restaurer volontairement.
6. Autoriser une catégorie Health Connect, reprendre un aperçu après fermeture, confirmer et vérifier une mise à jour/suppression comme décrit dans `releases/RECETTE-0.10.0.md`. Révoquer la permission : la lecture doit être bloquée, les saisies manuelles conservées.
7. Vérifier l’exclusion des copies automatiques et le comportement Keystore réel. Sur un appareil de test connecté au poste autorisé, `run-as com.programmesport.adaptive.preview` doit être refusé car l’application n’est plus débogable ; cette vérification ADB physique n’a pas été exécutée ici.

La recette physique et le test d’intrusion indépendant restent ouverts. Aucune synchronisation automatique en arrière-plan n’est ajoutée dans cette bêta.
