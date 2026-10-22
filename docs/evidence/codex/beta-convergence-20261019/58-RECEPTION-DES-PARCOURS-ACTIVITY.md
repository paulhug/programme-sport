# Checkpoint58 — réception des deux parcours natifs Activity existants

Parent applicatif et dernier correctif du test natif : bcc5fcc1f2a2f7635be5a2567fcc7994802e52ad. **Aucun fichier Kotlin ni code produit modifié par ce checkpoint**, aucun nouveau parcours développé. Les tests hôtes et instrumentés restent ceux de ce parent ; seules sélection du banc natif, contre-épreuve Python, workflow et preuves évoluent.

## Réception concrète

Le banc34 contient déjà `NativeFunctionalConvergenceTest`, mais la campagne beta consolidée ne l'exécutait pas. `accelerated.py --campaign beta` ajoute sa sélection complète dans **une instrumentation séparée**, après les dix méthodes plateforme et avant le banc Outdoor. Les33méthodes bibliothèque, lecteurs après force-stop, contrôles du million de points et toutes les méthodes Outdoor restent sélectionnés. Aucun test remplacé, ignoré ou dupliqué pour gonfler les résultats. Le watcher de corps existant est également reçu : ancien fichier retiré avant instrumentation ; seules identité autorisée, phase de tag technique et catégorie simple sont publiées si une erreur de nettoyage masque le corps, sans messages libres ou données.

Les deux méthodes réelles, sources compilées mais **pas annoncées exécutées** à la publication :

- `sessionNavigationNotificationActivityRecreationAndActualFinish` : vraie Activity/ViewModel et dépôt, action de notification, navigation, minimisation, pause/reprise, saisie de9répétitions, recréations et fin unique au journal. La recréation d'Activity n'est pas présentée comme une mort de processus.
- `globalSearchKeyboardCanonicalExerciseReturnAndActivityRecreation` : vrai champ de recherche et focus, fiche canonique, retour, contexte de recherche conservé après recréation, contrôle de la recherche «développée coucher».

Le lanceur `ui_platform.py` existant impose le paquet debug, marqueur d'installation jetable, vérification des APK fournis/installés, classes autorisées, inventaire des méthodes, résultat terminal et zéroignoré. Budget externe600s pour les deux méthodes ; aucun budget interne, assertion, méthode de synchronisation ou source Kotlin changé. Les seules métriques archivées restent JSON techniques ; aucun APK, base, clé ou image disque. Aucun SDK Samsung de remplacement.

## Résultats déjà reçus

Diagnostic56, **6487f9e53d2cb88cbd74e0e11f6288723e8114af**, run39349365866 /job118389644259 : compilation stricte12min03, cinq exécutions terminales, **3vertes/2rouges**, zéroignoré. La position échoue après raster et aussi seule ; passe après Santé dense. Le point est présent dans le contrôleur, puis retiré selon la fraîcheur normale. Les indicateurs de géométrie utilisent le seuil exact invalidé par la preuve57 : ils ne prouvent ni source vide ni marqueur absent. Aucun deadlock démontré. Reçu exact `56-RESULTAT-ORDRE-NATIF.json`, artefact12233925463/digest conservé ; archive non téléchargée.

Le gate hôte et la beta native au parentbcc5fcc1 sont en cours à l'écriture. Ils ne qualifient ni automatiquement ce nouveau SHA ni les deux méthodes ajoutées à la sélection. Le run natif de ce checkpoint devra fournir son bilan propre, incluant leurs identités terminales. Le correctif57 devra aussi montrer présence réelle et égalité historique fausse dans les trois booléens, ou conserver un rouge si le marqueur n'est pas rendu.

## Contrôles exécutés et limites

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **73tests Python verts**, dont sélection séparée des deux parcours et filtrage des preuves du watcher existant. Contrôles assemblage/provenance et chaîne CI exécutés avant publication. Ce ne sont pas71tests Android. Aucune nouvelle compilation locale possible (SDK/ART/KVM absents) ; Actions compile le vrai SHA en vérification stricte et utilise seulement un AVD KVM officiel jetable.

Les72décisions CV gardent leurs niveaux fonctionnels : les sélectionner ne les rend pas qualifiées. Prochaine action : lire les résultats exacts du parent et de cette sélection élargie, corriger uniquement les échecs démontrés puis publier les reçus. Ne pas répéter le gate hôte acquis pour ce seul delta d'orchestration. Samsung officiel, poids Gemma et recette physique Galaxy restent ouverts ; plan final48, aucune génération utilisateur/Preview/Release ou fusion.
