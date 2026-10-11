# Déploiement du laboratoire Mistral + Grok — Programme Sport
**Statut : procédure à exécuter, pas une autorisation implicite de connexion.** Source principale : [DIRECTION-PROGRAMME-2027.md](DIRECTION-PROGRAMME-2027.md).

## 1. Une seule action manuelle préalable
Créer avec le compte GitHub existant **paulhug** un dépôt privé `programme-sport-lab` via <https://github.com/new>. Visibilité **Private**, README initial, aucune clé, aucun secret, aucun fichier de données personnelles. Un nouveau compte GitHub n'est pas nécessaire. **Ce dépôt n'existe pas encore au moment de rédaction** ; l'activer doit être confirmé par le propriétaire.

L'outil GitHub disponible dans cette conversation ne sait pas créer un dépôt : ne pas prétendre que le laboratoire est déjà créé.

## 2. Accès minimaux aux deux services
- Mistral Vibe : installer/autoriser l'intégration GitHub sur **Only select repositories** → seulement `paulhug/programme-sport-lab`. Ne pas choisir `All repositories`, `programme-sport` ni `programme-sport-editorial-collecte`.
- Grok Bot : lier Premium+/SuperGrok selon le produit, ouvrir les connexions GitHub si disponibles, limiter au laboratoire et aux permissions minimales. Si la plateforme ne permet pas une restriction de dépôts, **ne pas autoriser** l'accès au dépôt principal sous prétexte de simplicité ; privilégier un import/clone manuel dans le workspace cloud depuis le labo, après vérification des permissions. Ne jamais livrer mots de passe/tokens dans un prompt.
- Désactiver ou demander confirmation pour toute action locale destructive, changement de paramètres GitHub/Actions, suppression, publication et intégration. Aucun agent externe ne reçoit une clé Preview/keystore ni des archives santé privées.
- Les pages de réglage peuvent évoluer ; confirmer les permissions réellement présentées par chaque plateforme.

## 3. Un laboratoire alimenté par le vrai code, pas vide
L'atelier doit recevoir **des capsules de développement versionnées**, pas uniquement deux prompts : sources, dépendances, tests, contraintes et licences. Les agents n'ont pas à inventer un moteur incompatible avec Programme Sport.

Structure suggérée (adaptable à l'outillage effectif) :
```
README.md
SOURCE-MANIFEST.md
mandates/
  DIRECTION-PROGRAMME-2027.md
  MANDAT-MISTRAL-SPORT-2027.md
  MANDAT-GROK-OUTDOOR-2027.md
sport/
  ... snapshot Kotlin/JVM/Gradle et tests réellement suffisants ...
outdoor/
  ... snapshot Kotlin/JVM/Gradle et tests réellement suffisants ...
handoffs/
  ... rapports d'intégration, preuves et décisions ...
```

### Capsule SPORT
Copie nécessaire et minimale de modules issus du HEAD Work vérifié : `engine-core`, `domain-model`, `content` et les tests/dépendances correspondant à `Coach`, `RunningPrograms`, `GoalPrograms`, `SessionReducer`, récupération, essais et références. Ajouter seulement les contrats Claude pertinents `PROGRAMS-2027`, `TRAINING-2027`, `PROGRESS-2027`. Le snapshot doit réellement compiler ses tests, sinon marquer les dépendances manquantes et demander leur fourniture ; ne pas inventer de stubs métier non fidèles.

### Capsule OUTDOOR
Extraire de manière cohérente les composants purs et leurs dépendances : `RouteMath`, `RouteSegments`, `RouteDuration`, `GpxImport`, `BicycleRoutes`, `OsmTopologyEvidence`, `RouteController`, `route-safety-v2`, `route-export-v2`, `map-v2` quand indispensable, avec fixtures publiques/synthétiques et contrats Claude `OUTDOOR-2027`, `ROUTE-SAFETY-V2`, `ROUTE-EXPORT-V2`. Les couches Android MapLibre/GPS restent à Work ; une fixture de Grok ne valide pas le téléphone.

**Ne pas copier** : `.env` secrets, `local.properties`, `.keystore`/`.jks`, signing keys, tokens, bases privées, sauvegardes de l'utilisateur, logs privés, coordonnées GPS personnelles, SDK tiers binaires sous licence non autorisée, artefacts APK ou tout historique Git incluant de vieux secrets. Construire une **copie fraîche de sources autorisées**, sans `.git` historique ni `build/` volumineux.

Le `SOURCE-MANIFEST.md` indique pour chaque dossier le commit GitHub exact, la liste des chemins d'origine, les hashes utiles, le périmètre de dépendances et les limites. Les snapshots plus anciens ne sont pas « à jour » par défaut.

## 4. Missions et autonomie
- Mistral : lire `mandates/MANDAT-MISTRAL-SPORT-2027.md` ; branche `mistral/sport-2027` ; conduire plusieurs sous-chantiers cohérents, tests, rapports et PR **vers le labo**, jamais directement vers le produit.
- Grok : lire `mandates/MANDAT-GROK-OUTDOOR-2027.md` ; branche `grok/outdoor-2027` ; même exigence avec sources/provenance/fixtures terrain.
- Work 2 reste sur son dépôt de collecte et Claude/Work continuent sur leurs branches existantes.
- Les agents sont autorisés à poursuivre les étapes techniques du **même programme** tant que la session le permet ; checkpoints réguliers, pas d'exécution éternelle promise.

## 5. Raccord à Programme Sport
À chaque livraison majeure, Work récupère le diff et les tests depuis le laboratoire, compare le snapshot et le HEAD Work réel, puis **porte sélectivement** le code compatible dans sa branche `chatgpt/samsung-health-android-043` ; aucun `merge` automatique d'historiques indépendants, aucun force-push. Work exécute les tests hôte/Android pertinents et documente les limites. Claude arbitre les impacts sur UX/pédagogie/rendu ; il n'est pas sollicité pour chaque détail d'ingénierie.

Si les connexions GitHub de Work à ce dépôt sont indisponibles, l'agent doit demander un partage volontaire du diff/patch/PR ou une autorisation ciblée, pas prétendre avoir lu le laboratoire.

## 6. Mesure du rendement et coûts
Mesurer les **capacités réellement acceptées et intégrées**, erreurs de non-régression, preuves, temps de reprise, coût d'usage, dette et difficulté du portage ; pas le nombre de tokens/lignes/commits. Laisser GitHub Actions désactivé dans le lab tant qu'aucun test utile ne nécessite un runner payant ; commencer avec tests locaux des agents. L'usage Actions du dépôt labo appartient au compte/organisation propriétaire concerné, **un second dépôt ne double pas l'allocation GitHub Actions**.

## 7. Arrêt de sécurité
Aucun lancement Mistral/Grok avant que le propriétaire ait créé et autorisé leur espace. Si accès trop large demandé, arrêter et demander une alternative. Les abonnements déjà détenus suffisent pour commencer ; aucun achat Copilot Pro obligatoire. Aucune nouvelle bêta ni publication de l'app par cette procédure.
