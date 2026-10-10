# Réserve de production Experience 2027 — entrée Claude

**PRÉPARATION PLATEFORME — NON NORMATIVE.** Livrée sur Work après le lot 4. Claude peut
adopter, adapter, ignorer ou remplacer chaque élément. Aucun écran, classement, conseil,
modèle humain, moteur 3D, média ou animation n'est imposé. Aucun raccord automatique au produit.

## Passage à l’achèvement fonctionnel après le lot 5

Le matcher de `ObjectSearchBridge` a été **déplacé dans le moteur produit**, une seule fois :
[`ObjectSearch`](../engine-core/src/main/kotlin/com/programmesport/ObjectSearch.kt). Le bridge
historique délègue à ce moteur ; il n’est plus une seconde implémentation de démonstration.
[`AppObjectSearch`](../app-ui/src/main/kotlin/com/programmesport/adaptive/AppObjectSearch.kt),
accessible via `AppModel.objectSearch`, lit les seuls kinds autorisés du journal chiffré courant,
hors Main, puis résout un résultat vers l’objet canonique actuel. Création, renommage, tombstone
et retrait de scope sont revérifiés sans index privé persistant. Les activités de provenance
Santé/legacy restent exclues sans autorisation distincte ; aucun consentement Assistant réutilisé.
Les métriques Santé brutes et conversations restent hors de cette recherche.

**Moteur et adaptateur Android raccordés ; écran global et navigation visuelle non raccordés.**
Claude conserve groupes, ranking, saisie des consentements et navigation. `resolve` retourne un
objet réel typé (ou `null` après suppression/retrait d’accès), jamais une destination fabriquée.
Les destinations publiques sont celles de `AppDestinations`. Ordre de collecte technique, pas un
classement proposé. Ce statut remplace « outil uniquement » du tableau historique ci-dessous.

Les JSON et trois paquets publiés ont été régénérés/vérifiés depuis le nouveau graphe de sources ;
scénarios, anatomie et aperçu restent identiques. Aucune empreinte corrigée sans export réel.
La réserve reste non normative. Pour les parcours
produit maintenant raccordés (recherche Santé, actions d’objectif depuis Progrès), lire [HANDOFF](../HANDOFF.md).

## Utilisable immédiatement

Ouvrir [`preview.html`](generated/experience-reserve/preview.html) **dans un navigateur après
téléchargement** : fichier autonome, hors ligne, sans serveur ni dépendance JavaScript.
C'est un inspecteur des objets sources, pas une proposition d'interface. Le bandeau synthétique
reste visible ; les listes permettent de retrouver un état ou une observation et son JSON exact.
Les vérifications de génération et de sécurité du script sont exécutées ; le rendu Chromium
n'a pas été exécuté ici (binaire absent, téléchargement borné en échec).

| Nouvelle ressource | Ce qu'elle économise | Limite / liberté |
| --- | --- | --- |
| [Scénarios JSON](generated/experience-reserve/scenarios.json) et [fabriques Kotlin](../tools/experience-reserve/kotlin/ProductionScenarios.kt) | 4 états d'une séance réellement réduite/rejouable ; 2 programmes, 3 objectifs concurrents ; 250 activités avec durées parfois absentes ; 550 originaux Santé sur 2021–2026, source contradictoire, zéro fourni, mois absents, révision ; relief absent sur un tronçon et paquet offline périmé ; 5 situations Assistant et 36 tours généralistes | **Tout le journal est synthétique**, doses de démonstration. Les états Assistant sont un DTO de scénario, pas une mesure d'installation ou d'inférence. Aucun paquet de carte ni modèle n'est téléchargé. |
| [Liens anatomiques nommés](generated/experience-reserve/anatomy-links.json) | 201 identités canoniques ; muscles/rôles, articulations/noms/latéralité et motif lus dans `AnatomyV2.default`, avec les sources actuelles | Faits du mapping existant ; aucune anatomie ou prescription nouvelle, aucune validation clinique/pédagogique. |
| [Paquet bench](generated/experience-reserve/exercises/bench.json), [neutral_pullup](generated/experience-reserve/exercises/neutral_pullup.json), [bird_dog](generated/experience-reserve/exercises/bird_dog.json) et [outil](../tools/experience-reserve/exercise_packets.py) | Catalogue + fiche/guide **verbatim**, matériels canoniques, anatomie, variantes structurées réellement fournies, références techniques disponibles, chemins/pointeurs/hashes ; export possible pour les 201 exercices | Les 196 fiches essentielles n'acquièrent pas de phases de rig ou d'IDs de variantes inventés. Absence de références visible (165 fiches du catalogue au périmètre actuel). Une présence/empreinte ne prouve aucune relecture ni licence supplémentaire. |
| [ObjectSearchBridge](../tools/experience-reserve/kotlin/ObjectSearchBridge.kt) | Façade de compatibilité vers `ObjectSearch`, le moteur produit unique ; les fixtures restent utilisables. Adaptateur réel `AppModel.objectSearch` décrit ci-dessus | Écran global non raccordé ; aucun index privé. Types/IDs et résolution courante, limite explicite, scopes refusés par défaut. Ordre de collecte technique, **aucun classement éditorial**. Claude choisit accès, présentation et ranking. |
| [Profiler de fixture](../tools/native-durability/shared/FixturePhases.kt) et [CSV des coûts](../tools/native-durability/phase_costs.py) | Prochaine campagne Santé : phase persistée avant exécution, durée/échec conservés et récupérés même après timeout | Compilé et contre-testé sur hôte, **pas exécuté nativement dans ce lot**. Aucun collecteur ni télémétrie de l'app. |

Les variantes restent des records distincts : aucune fusion par nom, prise ou matériel.
Les 201 fiches et cinq guides complets restent leurs seules sources pédagogiques actuelles.
Les paquets sont **générés, non éditables comme une deuxième vérité** : modifier les sources
avec les responsabilités/adoptions normales, puis régénérer. La provenance des guides et du
matériel est conservée exactement ; aucune référence externe ni autorisation d'asset n'est inventée.

## Rejouer / fabriquer un lot choisi

Les JSON déjà publiés et l'exporteur Python ne demandent aucun SDK. Le rejeu Kotlin utilise le
Gradle/toolchain habituel du dépôt ; l'init script ajoute les outils **uniquement au classpath test**
de `:experience-2027`. Il n'ajoute ni module, dépendance runtime, resource produit ni écran.

```sh
# Export exécuté depuis les moteurs actuels, hors graphe produit ; pas d'assemble APK.
./gradlew --dependency-verification=strict -I tools/experience-reserve/reserve.init.gradle \
  :experience-2027:test --tests com.programmesport.production.ProductionReserveTest \
  :experience-2027:exportExperienceReserve

# Copier les quatre JSON de build/experience-reserve vers docs/generated/experience-reserve
# après validation. Le reçu lie données et manifeste de sources ; aucune date système dans les fixtures.
python tools/experience-reserve/exercise_packets.py export \
  --exercise bench neutral_pullup bird_dog --output build/production-packets
python tools/experience-reserve/exercise_packets.py check build/production-packets/*.json
# Ou --all à la place de --exercise : chacun des 201 IDs, sans en créer un 202e.
python tools/experience-reserve/reserve_view.py --output build/reserve-preview.html
python -m unittest discover -s tools/experience-reserve -p 'test_*.py' -v
```

La vérification refuse les sources périmées, données modifiées, IDs inconnus, variantes canoniques
inconnues et approbations ajoutées au paquet. Le manifeste ancien du kit Pédagogie est resté
historique ; l'anatomie nouvelle est recalculée, jamais « rafraîchie » en changeant seulement ses hashes.
Pour une comparaison octet à octet, rejouer l'export dans `build/experience-reserve` et comparer
ses quatre JSON aux quatre fichiers publiés. `reserve_view.py --check-preview <fichier>` contrôle
l'inspecteur généré. Il utilise `textContent` et échappe les délimiteurs de script ; pas de requête réseau.

Exemples Kotlin, depuis ce classpath d'outil :

```kotlin
val frame = ProductionScenarios.sessions().frames.single { it.key == "pause" }
val scene = LiveSessions.scene(ProductionScenarios.live(frame))
val programs = ProgramsHub.scene(ProductionScenarios.programs())
val originals = ProductionScenarios.health() // initial + providerRevisions, jamais écrasés
val values = ProductionScenarios.currentHealth(originals).flatMap { HealthDashboard.values(it) }
val outdoor = OutdoorScenes.route(ProductionScenarios.outdoor())
val matches = ObjectSearchBridge.find("traction", ObjectSearchInputs(ProductionScenarios.pack))
```

`currentHealth` choisit explicitement les heads courants et marque la révision connue ; les
originaux demeurent dans la story. Une moyenne entre producteurs, des phases de sommeil, un
score ou un progrès sans mesure ne sont jamais fabriqués. Les scènes sont celles des moteurs
Claude déjà intégrés, pas des scènes Work concurrentes. Pour les données personnelles futures,
l'hôte doit appliquer ses permissions/consentements réels **avant** de fournir les objets au bridge ;
son argument `privateScopes` ne constitue pas un consentement ni une intégration de sécurité.

## Santé : limite native conservée

La campagne historique de 600 s reste **non qualifiée**. Le nouveau journal sépare chargement
de la bibliothèque, ouverture, préparation de la page synthétique, ingestion par page,
confirmation, préparation/indexation par page, lecture/synthèse, original, réouverture/cache et
correction. Les coûts d'ouverture Keystore/authentification/schéma restent couplés ; lecture et
agrégation restent couplées. Le chargement de bibliothèque peut être déjà chaud et ne mesure
pas le KDF. Les durées incluent le coût d'instrumentation ; rien n'est converti en performance Galaxy.
Un succès de phase n'est pas un succès du cas : `complete=true` seulement après toutes les
assertions et le nettoyage. Les échecs/cancellations ne deviennent ni vide ni succès.

`platform.py` récupère les métadonnées sur succès/échec/timeout, refuse tout champ libre ou
payload inattendu et ne masque pas l'erreur native initiale. Après une future campagne interne :

```sh
python tools/native-durability/phase_costs.py <preuve>/health-phases.json --csv <preuve>/health-costs.csv
```

Pas de `/dev/kvm`, pas de workflow d'instrumentation natif existant, pas de capacité de nouveau
dispatch dans le connecteur courant. Aucun ancien run redémarré pour tester de nouvelles sources.
Pas de nouvelle campagne TCG longue, aucune APK fabriquée. GPS Galaxy et vrais poids Gemma restent ouverts.

## Ce qui reste chez Claude

Présentation des lacunes/risques et synthèses Santé, classement/navigation Finder, vignettes,
relecture pédagogique, scènes, mouvement/3D et toute hiérarchie Experience. Les gestes,
frise, sélection accessible, réduction du mouvement, workers et viewport existent déjà dans
l'explorateur et son hôte Android : **aucun deuxième moteur tactile ou renderer n'a été créé**.
Anatomy V2, Exercise Visuals et Media Factory restent leurs sources ; les défauts de poses et
appuis signalés par Media Factory ne sont pas déclarés réparés par ces paquets de données.

Le [registre Claude](contracts/CLAUDE-WORK-RELAYS.md) demeure inchangé. Ce point d'entrée est le
relais Work à lire à la reprise, sans demande d'arbitrage immédiate. [Lot et preuves](GALAXY-0460-LOT5.md).
