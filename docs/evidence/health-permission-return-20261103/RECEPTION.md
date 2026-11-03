# Health Connect : retour après changement d'autorisation

Le rattrapage dédié restait sur l'ancienne autorisation d'historique après un aller-retour dans les réglages Android. Son store était déjà ouvert ; l'effet initial ne relisait donc rien. L'effet automatique exclut volontairement cette route, et ne pouvait pas rafraîchir ce plan.

Le correctif relit le plan à chaque retour, une fois l'action courante terminée, en réutilisant le store. Le résultat du contrat Android invalide également le plan. `refresh()` appelle `showBackfill(false)` : aucune lecture d'enregistrements ni création d'import. L'effet automatique continue d'exclure `historyCatchUpOnly` et `browseOnly`.

## Qualification ciblée

Runtime Android compilé source `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, arbre `ab084ef53d1b3b9557dc4472f3f158fe0e1dd096`, Samsung activé, D20 désactivé. Source et profil vérifiés avant et après exécution. SHA-256 du manifeste runtime : `9080CD3D2A30EDFF56B0A1997ABD2EC5E0AE894D8DB6C58C18B1D26585C9FA8B`.

Robolectric Android 34, composant Compose et archive SQLite réels, données synthétiques. Le nouveau scénario injecte seulement le service d'autorisations ; toute lecture du fournisseur est interdite par le transport du test.

| Cas | Résultat | Preuve |
| --- | --- | --- |
| Avant : historique accordé, retour dans le même écran | 1 test, 1 échec attendu ; ancien refus encore affiché | `before.xml` |
| Après : accord puis révocation, plan à jour, aucun appel de données, imports inchangés | 1/1 PASS, 0 ignoré | `after.xml` |
| Navigation réelle vers le rattrapage puis restauration, sans import | 1/1 PASS, 0 ignoré | `catchup-witness.xml` |
| Archive locale avec import automatique configuré, sans fournisseur | 1/1 PASS, 0 ignoré | `local-witness.xml` |

Les manifestes `before-sources.json`, `after-sources.json` et `witness-sources.json` identifient exactement les sources compilées en overlay. Le code produit avant contient uniquement la même injection facultative de client que le code après ; le comportement de rafraîchissement reste celui de la source initiale dans la contre-preuve. Le fichier du nouveau test est identique avant et après.

## Incidents du harnais conservés

- Premier essai : le proxy synthétique ne gérait pas `equals`, appelé par Compose. Corrigé avant la contre-preuve ; cette sortie n'est pas une preuve produit.
- Première compilation après correction : interruption réelle de l'exécuteur, code `1073807364`, aucune classe produite ; aucun vert revendiqué.
- Reprise : nouveau scénario vert. Deux témoins initialement compilés sans argument explicite ont sélectionné l'ancienne surcharge binaire présente dans le runtime16 : `NoSuchMethodError`. Seules leurs copies temporaires ont reçu `clientOverride=null`, pour sélectionner la signature source. Leurs assertions et leur comportement sont inchangés ; les deux témoins passent ensuite. Les fichiers de test existants du dépôt ne sont pas modifiés.
- Le témoin rattrapage signale l'absence du service système Health Connect dans Robolectric ; le chemin d'indisponibilité est pris et le test passe. Cela ne prouve pas la disponibilité du fournisseur sur téléphone.

Les sorties complètes restent dans `android-mandate16-evidence` sous les labels `health-permission-return-red`, `health-permission-return-before`, `health-permission-return-after`, `health-permission-return-after-recovery` et `health-permission-callers-explicit`.

## Réception

Revue indépendante lecture seule de l'agent `claude_direction` : pas d'import implicite ; `busy` et `tried` empêchent une boucle de rafraîchissement. Les trois cas ciblés sont acquis sur le delta compilé. **Une compilation intégrée reste nécessaire**, notamment pour tous les appelants de la signature Compose qui reçoit le paramètre facultatif de test. Aucun verdict physique, APK ni visa final n'est déduit de ces tests. Les 16 cas Santé déjà verts sur source16 ne sont pas rejoués.
