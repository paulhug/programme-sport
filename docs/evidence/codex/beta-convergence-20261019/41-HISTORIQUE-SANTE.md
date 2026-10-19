# CV-SANTE-5 — historique, source et familles réellement relues

Mandat : terminer les capacités existantes, sans rejouer le socle e662a2e2 qualifié. Base de ce lot b1299d308ef2b87d8fb55954085a106db09e8ef1 ; source Claude vérifiée à dabe4ec655cea975d9e5e496c67b638244375ab7. Réception sélective des deux composants HealthHistory/HealthHistory2027, adaptés à la couverture v2 et à l'identité réelle des imports, pas import global de branche.

## Parcours développé

L'historique lie désormais une série (métrique, unité, producteur/appareil) aux tâches des imports confirmés réellement à l'origine de ses révisions. Une clé de producteur Health Connect conservée dans un ancien fichier n'est pas un import HC démontré. Les familles proviennent des tâches, pas de toute la sélection demandée ni d'un libellé de mesure. Les enfants Samsung associés au sommeil exigent les familles parent et enfant. Une identité inconnue ou mixte reste explicitement inconnue.

Les métadonnées sont lues par lots de 256 révisions, sans pages brutes ni nouvelle base. Le lecteur multirésolution existant reste unique : option de preuve activée uniquement pour ce raccord, coûts de requête ordinaires préservés. Le cache de cette option est distinct ; limites, estampilles, exclusions, totaux journaliers vérifiés et points fins ne sont pas remplacés.

Chaque trou v2 est présenté séparément, sans englober les îlots confirmés. Plage non relue, limite d'autorisation, absence de mesure, panne et consentement restent distincts. La source explicitement choisie ne devient pas un autre producteur lorsque la période est vide. Les limites HC affichées reposent sur un reçu daté de vérification existante de l'hôte, dans les settings chiffrés, lié à la sélection ; elles ne sont ni une permission accordée ni un droit actuel supposé. Un ancien reçu absent/non vérifiable invite à vérifier la source, sans inventer une date. Aucun changement de schéma ou de dose cryptographique.

« Rattraper cette période » ouvre le vrai canal au bloc existant, en consultation seule : aucun import/suivi/permission n'est déclenché par la navigation. Les actions existantes relisent les droits et les preuves de choix avant de lire. Retour vers le contexte d'historique sauvegardé. Les signatures sont étendues avec défauts compatibles et les écrans sans SDK restent explicitement indisponibles, jamais faux Samsung.

## Contrats et fichiers

Nouveau modèle non persisté HealthImportReadingScope : identité de tâche uniquement, aucune date de couverture/consentement. DataStore.readingScopes et settingsSnapshot : requêtes bornées de métadonnées, pas source de vérité parallèle. HealthSummaryReading porte cette option ; HealthHistoryReadingBinding relie les faits aux scènes Claude. MainActivity/Health2027/hôtes HC et Samsung raccordent le lien et sa navigation sans lecture automatique. Reçu d'accès HC auxiliaire dans les settings existants ; les curseurs v1/v2 et leurs identités sont conservés. Registre de provenance mis à jour avec les blobs exacts.

## Réception prévue, sans faux vert

21 nouveaux cas Kotlin écrits : 6 identité d'import, 6 scènes/plages, 7 SQLite/adaptateur, 2 parcours UI (les méthodes regroupent aussi plusieurs contre-épreuves). Le décompte exact des méthodes doit être lu dans les XML après exécution ; **aucun n'est revendiqué exécuté ici**. Contre-épreuves : fichier legacy, familles d'une autre métrique, îlots confirmés, permissions datées/futures, changement de sélection/fuseau, identité inconnue, lecture en panne, base fermée/réouverte, lien vers l'hôte réel sans import implicite, contexte après restauration Compose. Journal, raw sources et réglages restent vérifiés.

Réellement exécuté localement : 35 Python d'outillage verts, contrôles supply-chain/refs/self-trigger des 15 workflows verts. Aucun Gradle/Android local disponible ; aucune nouvelle tentative d'installation. Le gate hôte est explicitement ciblé pendant le développement ; compilation élargie et instrumentée publique restent exigées. Un gate complet sera exécuté sur l'arbre fonctionnel consolidé, pas après chaque petit commit.

Campagne native indépendante b1299d3 : run39327379494, préflight KVM et compilation des fixtures réussis, instrumentation en cours au moment de ce checkpoint. Pas de résultat native transféré au futur SHA Santé. Aucun SDK Samsung officiel fourni : sa compilation et Galaxy restent ouverts, sans stub qualifiant.

Suite : qualifier/corriger ce lot, terminer les raccords Outdoor/journal puis entraînement/Assistant et P2 existants ; qualification complète du code consolidé, préparation Samsung/Preview sans génération utilisateur. Aucune fusion, clé, secret, permission produit, dépendance, version, image/admission ou Release changée.
