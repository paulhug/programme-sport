# Progrès #283 — correction des trois contre-épreuves

Base : convergence #285 `0dea7886f769bd7f0673958c0323e9fce002e3ad`. Source GLM relue au HEAD distant exact `864c9df8d958c1dc5768ee1fcd2426ec327b7776` ; seuls ses huit fichiers sont reçus, sans son ancien historique.
Référence rouge conservée : WIP `4736e47fb1007a6ab79227b51bd6d549b177ea14` (six purs verts, trois assertions UI rouges). Reprise autorisée après ces défauts reproduits ; aucune notification au développeur n’est présumée.

- `limited` reste un état distinct de l’absence et de l’échec : une archive de 2 001 mesures affiche la limite, même sans mesure déclarée. Le journal et son éditeur restent utilisables ; aucun extrait Santé partiel n’est affiché et la sélection n’est pas effacée par un refus.
- Toutes les nuits reçues de la période restent dans les faits. Toucher un jour antérieur retrouve ses propres sources, sa fenêtre et sa durée fournie ; les nuits distinctes du même jour ne sont pas fusionnées.
- Le total brut des durées connues est conservé. Son affichage est absent quand aucune durée n’est connue ; `null` n’est jamais affiché comme `0 s`. Une durée explicitement renseignée à zéro reste distincte, vérifiée par le test pur.
- Chargement/refus/échec ne déclarent ni zéro nuit reçue ni absence de nuit dans les notes ou le calendrier. Seule une lecture complète peut conclure à l’absence.
- Les quatre reformulations #283 de `VISAS-CLAUDE-20261102.md` sont appliquées exactement.

Les assertions critiques des trois contre-tests sont conservées. Seule l’attente du cas dense accepte désormais le tag de limite correcte OU celui de l’ancienne erreur : attendre obligatoirement le tag d’une fausse absence rendrait un correctif honnête faussement rouge. L’interdiction de la fausse absence est renforcée, avec puis sans mesures déclarées ; les assertions d’ancienne source/durée et de durée inconnue ne sont pas assouplies.

Validation : **14 tests ciblés, 0 échec, 0 erreur** : RestActivityFactsTest 4, BodyProgressFactsTest 2, ProgressLongitudinalReceptionTest 3, ProgressLongitudinalJourneyTest 5. Les cas purs existants incluent maintenant l’inconnu, le zéro fourni, les sources de toutes les nuits et la lecture incomplète. Pas de rejeu des vingt-quatre autres non-régressions rapportées par GLM.
Commande : `:experience-2027:test --tests com.programmesport.experience.progress.RestActivityFactsTest --tests com.programmesport.experience.progress.BodyProgressFactsTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.ProgressLongitudinalReceptionTest --tests com.programmesport.adaptive.ProgressLongitudinalJourneyTest`.
Gradle9.6, Java17/Test21, dépendances strictes, worker1, heap Gradle1536m/Test1g ; BUILD SUCCESSFUL en3m13s. Quatre XML et reçus des blobs joints.

Lecteurs/cache Santé, IA, C7, AppModel et MainActivity intacts ; aucune écriture, conversion d’unité ou copie de mesures Santé dans le journal. ObservationProgressPanel et ses callbacks conservés. IO et protection HealthWindowPrivacy conservés.
Preuve UI sous Robolectric avec SQLite/graphismes natifs et données exclusivement synthétiques ; ni téléphone réel, autorisation Santé/Samsung réelle, fournisseur IA, Keystore matériel ou processus Android tué qualifié.
Publication vers la convergence #285 seulement, réception effective réservée au parent. Aucune nouvelle APK, fusion dans main ou fusion autonome dans #285.
