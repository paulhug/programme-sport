# C14 : même parcours chaud, frontières séparées

Banc candidat non exécuté. Aucun résultat avant/après, temps appareil ou visa de performance n'est produit ici. Les collecteurs natifs existants restent inchangés. Ce banc séparé utilise leur fixture publique synthétique en mémoire (74 activités, 74 séances, 220 séries) et leur admission D20 existante, avant Activity/catalogue/fixture. Il ne lance ni MainActivity ni Repository, ne prépare ni n'efface aucun journal, ne crée pas de marqueur, ne modifie ni signature ni permission.

## Exécution benchLocal après admission des APK

Sur deux paires app/test D20 admises, compiler exactement les mêmes trois nouveaux fichiers androidTest `BodyC14PhaseReceipt`, `BodyC14PhaseClockTest`, `NativeDigitalBodyC14PhasesDeviceTest`. Le banc n'utilise aucun nouveau hook de production : il est applicable tel quel aux deux sources possédant le contrat existant `onFirstImage`. Le SHA fourni doit être celui des deux APK et du marqueur existant ; `requireNativeD20Fixture` le vérifie réellement. Ne pas substituer une APK Debug ou le package utilisateur.

La commande suivante **imprime** le lancement à remettre au lanceur benchLocal déjà admis ; elle n'exécute pas ADB :

```sh
python3 tools/native-durability/body-c14-phases.py command --source "$SOURCE_SHA"
```

Exécuter la commande imprimée dans le protocole D20 autorisé existant, sauvegarder la sortie instrumentation avant puis après dans deux fichiers locaux privés. Le seul reçu émis par ce nouveau test est `bodyC14Phases`, tableau de `{phase,durationNs,sourceSha}`. Aucune heure, valeur, texte Santé, région, modèle appareil, adresse, runId ou exception n'entre dans ce reçu. Les éventuels logs Android environnants ne font pas partie du reçu et ne doivent pas être publiés.

```sh
python3 tools/native-durability/body-c14-phases.py compare \
  --before "$BEFORE_LOG" --before-source "$BEFORE_SHA" \
  --after "$AFTER_LOG" --after-source "$AFTER_SHA"
```

Le comparateur refuse champs supplémentaires, doublons, phases absentes, durées invalides et SHA incohérent. Il ne montre que phases, durées et SHA. Il ne peut prouver l'identité du matériel ou des conditions : conserver même appareil, taille, échelle de texte, animations, état thermique, ordre et nombre de répétitions selon le protocole benchLocal existant. Un échec de test ne publie aucun reçu complet et ne doit pas être converti en mesure réussie. Ne comparer que cette version de banc à elle-même, jamais aux anciens seuils ou reçus.

## Frontières et limites

- `OPEN_KNOWN_READINGS_SEMANTICS` : appel d'ouverture → première observation `body-summary/body-empty`, sans attendre détails, histoire ou planning.
- `OPEN_MINIMAL_HARDWARE_COMMIT` : ouverture → vrai callback matériel d'une silhouette minimale ; pas une promesse de photon physique.
- `OPEN_MINIMAL_DRAW_DURATION` : seule durée du dessin capturé, dans son propre domaine `nanoTime` ; jamais soustraite à une horloge `elapsedRealtimeNanos`.
- `OPEN_INTERACTIVE_DETAILS_SEMANTICS` : ouverture → détails composés ; cette frontière attend géométrie ET frame minimale. Elle ne prétend mesurer ni raster seul ni compilation géométrie seule.
- `REGION_MINIMAL_HARDWARE_COMMIT` / `REGION_MINIMAL_DRAW_DURATION` : mêmes frontières après toucher réel de la première ligne canonique visible, sans geste de couche ; défilement préparatoire hors chronomètre.
- `REGION_HISTORY_SEMANTICS` : toucher → `region-exposure` réellement composé, distinct de la première image. Ne dépend pas du planning futur.

Les durées sémantiques sont des bornes observées avec le surcoût du harnais/attente Compose. Le banc avance une frame à la fois et capture les commits dans leur callback ; il ne soustrait pas artificiellement le coût d'observation. L'Activity et le catalogue synthétique sont déjà préparés avant ouverture : ce n'est ni un cold start ni le coût du host global AppModel. Il ne permet pas de chiffrer séparément la compilation interne géométrie ou l'économie d'attente du planning dans MainActivity. Ces limites restent nécessaires même si une durée baisse.

Les tests d'horloge Android (`BodyC14PhaseClockTest`) et les tests Python (`test_body_c14_phases.py`) sont écrits pour CI ; non exécutés dans ce lot. Les tests Compose C14 précédents prouvent séparément que lectures/figure arrivent avant la géométrie bloquée et que l'histoire réelle apparaît avant le planning complet. Aucune limite C14 existante n'est changée.
