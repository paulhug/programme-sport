# Modèle de sécurité — laboratoire Android partagé

## Autorité et limites réelles

Le propriétaire garde l’ordinateur, la clé hôte ADB, l’acceptation RSA et le câble USB. Les agents soumettent des scénarios et lisent les reçus partagés ; ils n’ont aucun accès shell au poste ni au téléphone. Le coordinateur ne transforme pas une proposition en autorisation implicite d’installation.

Le catalogue, les hashes, le certificat, le paquet dédié, l’installation fraîche et les timeouts préviennent des erreurs et bornent le protocole. **Ils ne constituent pas un bac à sable contre un APK de test malveillant.** AndroidJUnitRunner/UiAutomation peut exercer des pouvoirs supérieurs à une simple interaction UI. Le code des tests, l’APK application, les dépendances, le constructeur et les outils locaux doivent être dignes de confiance. Une signature debug identique ne prouve pas l’innocuité. Une déclaration BuildConfig du SHA n’est pas une attestation cryptographique de build.

Un APK provenant d’une PR non fiable, un script de build ou une dépendance hostile peut compromettre le poste, ses fichiers ou le téléphone. Ne jamais exécuter automatiquement un artefact proposé par un agent, une PR externe ou un commentaire. Ne pas utiliser le compte Windows personnel pour un runner GitHub généraliste.

## Mesures effectives de la version locale

| Risque | Contrôle livré | Limite à connaître |
| --- | --- | --- |
| Mauvais appareil / accès réseau | Numéro USB explicite, serveur localhost:5037, transport USB, modèle/API/One UI vérifiés | Le propriétaire choisit le téléphone ; une propriété système n’est pas une preuve matérielle inviolable |
| Clé créée implicitement | Clé ADB existante obligatoire ; aucun assemble dans le contrôleur | Première association et éventuelle clé debug relèvent d’une autorisation préalable du propriétaire |
| Remplacement/effacement de données | Refus de paquet debug/test existant ; aucun `pm clear`, uninstall, `-r`, `-d`, `-g` | Fenêtre entre contrôle et install : aucun autre opérateur ne doit installer/lancer simultanément |
| Confusion Preview | APK/package/certificat/cible runner contrôlés, arrêt limité au debug | Aucun accès à la clé Preview ; le propriétaire vérifie l’empreinte debug hors du binaire proposé |
| Mauvais SHA/binaire | Hashes demande/bundle approuvés, APK recontrôlés, SHA et variante vérifiés runtime par méthode | Le constructeur et le code instrumenté restent une racine de confiance |
| Injection de commande | Demande bornée à des IDs connus, aucun argument shell libre ; filtres stricts, métacaractères `.bat` refusés | Les exécutables/chemins sont choisis par le propriétaire, pas par les demandes |
| Exécution concurrente | Verrou exclusif, cas séquentiels ; verrou hôte par checkout | Utiliser le même dossier d’état ; pas de garantie face à un autre utilisateur exécutant ADB directement |
| Hang / faux succès | Délais process/test, fin exacte, zéro skip/duplication, arrêt/pid contrôlés | Après arrêt brutal du poste : inspection manuelle du verrou et du téléphone |
| Fuite par logs/captures | Protocole filtré, captures du seul canevas synthétique, aucune collecte personnelle ni upload automatique | Une image manuelle et les XML hôte bruts exigent une relecture ; les hashes ne rendent pas un fichier privé public |

L’application debug n’obtient aucune permission Santé/GPS/notifications par ce protocole. Aucune nouvelle permission Android n’a été ajoutée aux manifests. Les permissions déjà déclarées dans l’application ne sont pas modifiées ; ne pas les accorder à cette fixture. Aucun compte, restauration, backup ou import personnel dans le debug de laboratoire. Le protocole ne requiert pas Samsung Health pour les scénarios initiaux.

## Automatisable dès maintenant, après lancement manuel autorisé

- Validation hors appareil d’une demande, calcul du plan et des empreintes.
- Scellement de deux APK déjà disponibles, sans signature ni génération de clé.
- Séquence USB locale approuvée, contrôle identité, exécution bornée, captures internes, reçu/arrêt.
- Gate hôte ciblé et sérialisé, récupération des résultats XML et événements techniques filtrés.
- Comparaison manuelle des reçus entre agents ; aucune mise en file automatique sur le téléphone.

L’outil peut fonctionner hors Internet une fois les APK et dépendances présents. Les tests initiaux ne sollicitent aucun service distant. Les résolutions Gradle passent par les dépôts autorisés, avec vérification stricte.

## Automatisation future : proposition seulement

Étape A : dépôt privé de demandes/reçus, via PR relue et approuvée. Un ordinateur local **tire** une demande précise après action du propriétaire ; il ne reçoit pas de webhook ouvert. L’approbation lie SHA source, version du contrôleur/catalogue, scénario, hashes APK, certificat, budget, expiration et identifiant de demande consommable une seule fois. Un coordinateur sérialise la file et interdit les répétitions cachées. Aucun secret n’est créé ici.

Étape B, uniquement avec nouvelle autorisation : un service local séparé, compte Windows dédié non administrateur, environnement de build isolé sans dossiers personnels, disque et caches bornés. Le service ne prend que des artefacts d’un build de confiance et une demande déjà approuvée. Contrôle physique USB conservé. Clé ADB limitée à ce compte, jamais transmise aux agents/Actions ; retirer le câble/révoquer l’autorisation stoppe l’accès. L’isolation du profil Android ou un téléphone dédié nécessite étude/accord : ne pas promettre que Secure Folder protège des tests instrumentés privilégiés.

Un runner GitHub auto-hébergé généraliste directement sur le PC personnel et relié au téléphone est **déconseillé** : un workflow peut exécuter du code arbitraire avant les filtres JSON, lire le profil Windows, toucher l’ADB et persister. Si un runner est finalement autorisé : hôte/VM dédiée et jetable, USB exclusivement attaché pendant la fenêtre approuvée, aucun workflow de fork/PR non approuvé, jamais `pull_request_target` exécutant le code de la PR, droits minimaux, Actions épinglées au SHA, environnement protégé par approbation, pas de secrets de signature, pas de montage du profil propriétaire, aucune concurrence, nettoyage/rotation/retrait hors session explicitement définis. Un simple label de runner n’est pas une frontière de sécurité.

Aucune de ces étapes n’est activée : aucun YAML de workflow, runner, service Windows, tâche planifiée, token, clé, règle réseau ou permission n’a été créé/modifié. La Preview historique conserve tous ses garde-fous et sa chaîne de signature. Les décisions d’activation appartiennent au propriétaire.
