# Lot groupé interne 0.16 — vérifié

La dernière bêta envoyée reste la 0.15. Ce lot est préparé pour être regroupé avec la prochaine livraison utile à essayer ; aucun APK n’est à envoyer pour ces seuls changements.

## Matériel : les deux bornes suffisent pour une machine

Dans Exercices → Matériel, saisir la charge minimale et maximale affichée sur une machine (exemple : 10 et 70 kg). Il n’est plus nécessaire d’énumérer toutes les graduations. Le formulaire reprend les extrêmes d’une ancienne liste, mais seule une sauvegarde explicite remplace cette liste par des bornes. Aucune ancienne donnée n’est convertie automatiquement.

Dans la composition, la prise de repères et l’adaptation en séance, saisir ensuite la charge exacte, par exemple 52,5 kg. Virgule et point sont acceptés ; les bornes sont inclusives. L’échauffement a sa propre charge choisie. Les valeurs sont celles affichées par l’appareil, sans conversion en force mécanique. Pour un appareil dont la tare est inconnue, les deux bornes et la charge précise désignent les kilos ajoutés ; aucun total barre comprise n’est déduit. Les poids par main, les totaux barre comprise et les autres conventions restent distincts.

Les bornes ne sont ni la force maximale personnelle ni une liste de paliers. Elles autorisent la saisie précise dans cet intervalle ; l’utilisateur choisit une graduation réellement présente. Une augmentation automatique ne peut pas être déduite des seuls minimum et maximum. Le moteur conserve une charge historique exacte encore compatible, sans inventer d’incrément. Une modification ultérieure des bornes ne réécrit jamais le réalisé, même si une ancienne charge dépasse le nouveau maximum.

## Préparer un mouvement ajouté ou remplacé

L’éditeur propose un échauffement spécifique facultatif pour les 22 mouvements contrôlés déjà couverts par le protocole de repères : dose de travail de 4 à 10 répétitions, RIR cible au moins 4. La proposition est 1 série de 4 répétitions faciles, tempo 2 / 1 / 2, repos égal à celui choisi pour le travail. La charge d’échauffement est choisie explicitement et ne peut dépasser celle du travail. Il n’y a pas de pourcentage de charge inventé.

Cette proposition passe par l’aperçu puis la validation de l’adaptation. Le guidage place la préparation avant le mouvement concerné. Ses résultats restent dans le bloc Échauffement, exclus des références et du volume de travail. Remplacer à nouveau ou retirer le mouvement retire sa préparation restante ; les résultats déjà enregistrés restent intacts. Annuler l’adaptation restaure l’état précédent et les minuteurs. Les liens restent vérifiés après réorganisation, export/restauration et préparation d’une nouvelle séance.

Limite : ce protocole court n’est pas un échauffement universel pour les exercices lourds, explosifs, asymétriques ou complexes. Les préparations spécialisées RAMP et par discipline du cahier des charges restent à étendre. Le pack général et ses 200 fiches restent présents.

## Verrouillage local facultatif

Réglage dans Profil, désactivé par défaut. L’activation et la désactivation demandent la vérification native du téléphone ; l’ouverture suivante et le retour depuis l’arrière-plan affichent un écran verrouillé. La biométrie forte compatible et le code/schéma/mot de passe système sont admis. Aucun code ou gabarit biométrique n’est reçu ou enregistré par Programme Sport.

Les écrans sensibles et leurs dialogues sont retirés de l’affichage derrière le verrou ; les brouillons sont conservés dans l’état sauvegardé. Le verrou ne valide ni ne suspend une série et ne réécrit pas le journal. L’écran n’est plus maintenu allumé par le réglage de séance pendant le verrouillage. Lorsque l’option est activée, FLAG_SECURE protège les captures et l’aperçu des applications récentes. L’option est propre à l’appareil, absente des exports du journal ; un redémarrage ne restaure jamais un état « déverrouillé ».

Une annulation, un échec, un résultat ancien ou un callback d’une autre demande n’ouvre pas l’application. Le dialogue système du code peut masquer l’activité : un succès reçu dans cet intervalle ne révèle rien en arrière-plan ; il n’est consommé qu’au retour immédiat (au plus 5 secondes), pour la même demande bornée à 2 minutes. Sinon une nouvelle vérification est requise. Les lectures Health Connect explicitement autorisées restent indépendantes du verrou d’affichage et utilisent leur journal chiffré existant.

Le verrou protège l’accès visuel local ; il n’est pas un chiffrement supplémentaire de toute la base et ne constitue pas une certification de sécurité contre un appareil compromis. Les restrictions réseau, l’interdiction des sauvegardes Android, les contrôles d’import et la signature de test restent en place.

## Traçabilité

Version interne prévue 0.16.0/code 23, moteur 0.16.0, schéma 12, pack 1.3.0. Migration 11→12 sans réécriture des entrées ; champs JSON avec valeurs par défaut. Une permission normale ajoutée : USE_BIOMETRIC, requise par le dialogue système. Aucun connecteur, domaine distant ou SDK supplémentaire. La liste des permissions attendues du contrôle APK a été modifiée explicitement pour cette permission ; tous les autres contrôles restent requis.

Références de mise en œuvre : [authentification biométrique Android](https://developer.android.com/identity/sign-in/biometric-auth), [BiometricPrompt.Builder natif](https://developer.android.com/reference/android/hardware/biometrics/BiometricPrompt.Builder). L’option reprend le verrou facultatif prévu au § sécurité du cahier des charges. Les doses reprennent le protocole de repères déjà embarqué, sans nouvelle règle physiologique revendiquée.

## Validation

**457 tests automatisés réussis** : 189 moteur, 56 connecteurs et 212 Android locaux, sans échec ni test ignoré. Les nouveaux parcours matériels et de verrouillage passent sur les API 34, 35 et 36.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances (227.31 secondes). Android Lint : 0 erreur, 2 recommandations de style UseKtx. Les appels explicites à commit sont conservés pour contrôler le succès d’écriture ; ces recommandations ne sont pas masquées. Le conditionnement exige aussi les 22 contrôles du binaire, les 9 tests des outils de sécurité et le certificat essai 2 attendu. Résultats dans `evidence/verification.json`. La remise en place des outils Android a été nécessaire après disparition des dossiers temporaires ; aucun contrôle d’intégrité des dépendances n’a été désactivé. Ce document ne certifie ni un essai sur Galaxy, ni un verdict Play Protect.

### Construction depuis un cache vide

La vérification stricte initiale a identifié sept métadonnées dont les empreintes manquaient (et non des empreintes divergentes) : guava-parent 33.4.0-jre et 33.2.1-jre POM, JUnit BOM 5.10.2/5.11.0-M2 modules, coroutines BOM 1.8.0 POM bc-jdk18on BOM 1.85 POM et Groovy BOM 4.0.29 POM. Chaque fichier a été relu depuis Maven Central, comparé octet pour octet au cache et contrôlé contre l’empreinte publiée. Seules ces sept empreintes précises ont été ajoutées ; aucune valeur existante, version verrouillée, règle de confiance globale ou option stricte n’a changé. Voir evidence/metadata-cold-cache-0.16.json.
