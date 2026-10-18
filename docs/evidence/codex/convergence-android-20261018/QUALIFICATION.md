# Qualification croisée ciblée — SHA exact de la PR

Ces commandes sont proposées, **pas exécutées par Codex dans cet environnement**. Travailler dans un arbre propre du SHA publié, sur une branche indépendante ; conserver `--dependency-verification=strict`, les versions, empreintes et locks. Ne pas lancer le gate complet. Capturer le HEAD, la commande, le code de sortie et les XML ; séparer les résultats des éventuelles corrections ultérieures.

## 1. Compilation sans APK utilisateur

```sh
./gradlew :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin \
  :data-local:compileDebugAndroidTestKotlin :app-ui:compileDebugAndroidTestKotlin \
  --dependency-verification=strict --no-daemon
```

Si elle échoue, publier le journal et corriger la cause avant les tests. Ne pas qualifier un autre arbre modifié sous le même SHA.

## 2. Domaine, persistance logique et admissions

```sh
./gradlew :engine-core:test --dependency-verification=strict --no-daemon \
  --tests com.programmesport.ContributionCoherenceTest \
  --tests com.programmesport.SportPlannerTest \
  --tests com.programmesport.AssessmentBatteryTest \
  --tests com.programmesport.SportReceptionLoopTest \
  --tests com.programmesport.SportIntegrationReadinessTest \
  --tests com.programmesport.SportJournalSnapshotTest \
  --tests com.programmesport.DataInventoryTest \
  --tests com.programmesport.ActiveDurationTest \
  --tests com.programmesport.ActiveDurationIntegrationTest \
  --tests com.programmesport.SportLab46IntegrationTest \
  --tests com.programmesport.ActivityFormCorrectionTest \
  --tests com.programmesport.ConvergedSettingsTest \
  --tests com.programmesport.EnduranceProgressTest \
  --tests com.programmesport.EngineTest.contentIntegrityAndCompleteness
./gradlew :exercise-visual-2027:test --dependency-verification=strict --no-daemon \
  --tests com.programmesport.visual.AuthoredRenderLock2027Test \
  --tests com.programmesport.visual.AuthoredPose2027Test \
  --tests com.programmesport.visual.IllustrationRegister2027Test \
  --tests com.programmesport.visual.IllustrationCoverage2027Test
```

Les deux verrous doivent être vérifiés ; ne pas régénérer les empreintes pour corriger un échec de rendu. Examiner les ressources et les imports avant d'en conclure qu'un dessin est admis.

## 3. Raccords du produit et hérités

```sh
./gradlew :app-ui:testDebugUnitTest --dependency-verification=strict --no-daemon \
  --tests com.programmesport.adaptive.ActivityFormIntegrityJourneyTest \
  --tests com.programmesport.adaptive.SportConvergenceJourneyTest \
  --tests com.programmesport.adaptive.PlanningDstBoundaryTest \
  --tests com.programmesport.adaptive.OutdoorGuidanceExperienceBindingTest \
  --tests com.programmesport.adaptive.OutdoorGuidanceChainTest \
  --tests com.programmesport.adaptive.OutdoorGuidanceGpxTest \
  --tests com.programmesport.adaptive.AndroidGuidanceOutputTest \
  --tests com.programmesport.adaptive.ExerciseIllustration2027JourneyTest \
  --tests com.programmesport.adaptive.PedagogyInventoryPlatformTest \
  --tests com.programmesport.adaptive.PedagogyResources2027Test \
  --tests com.programmesport.adaptive.HealthMappingTest
```

Puis rejouer par petites classes les huit échecs encore non expliqués : `CapacitiesJourneyTest`, `OfflineMapJourneyTest`, `PerformanceReviewJourneyTest`, `SessionChangeTest`, `UiJourneyTest`. Publier les méthodes, assertions et piles précises, avec comparaison à la base en cas de nouvelle attribution. Ne pas augmenter arbitrairement un délai ou un compteur réseau.

## 4. Banc instrumenté jetable

Reprendre le banc livré `tools/grok-instrumented` et ses phases `guidance`, `guidance-service`, `service`, `death-kill`, avec les protections d'UID existantes. Les APK de banc ne sont pas des APK utilisateur et ne doivent pas être redistribuées comme bêta.

Exécuter aussi la classe de bibliothèque `com.programmesport.NativeSportJournalTest` : six tests sur le stockage réel, dont réouverture, sauvegarde chiffrée/restauration, réglages communs, refus atomique, correction, réimport et effacement sélectif. Inclure les scénarios de session de `NativeJournalRecoveryTest` et ceux de Santé dans `NativeHealthDurabilityTest` par méthodes ciblées. Conserver le chiffrement et les fabriques de production. Publier les arrêts/échecs et les phases non jouées, pas seulement la dernière ligne STARTED.

La nouvelle pause de guidage doit montrer que le journal continue de recevoir la même position, que les annonces s'arrêtent pendant cette pause et reprennent sans doublon. Vérifier aussi la fin/annulation, le contrôle de voix indisponible et le mode silencieux/Ne pas déranger existant. Un appel au vibreur sur émulateur ne prouve pas son ressenti physique.

## 5. Réception rapide durable

À chaque correction : groupe domaine concerné + parcours de raccord + test de persistance correspondant, sur le nouveau SHA, puis petit rejeu dans un ordre différent. La liste ci-dessus remplace les longues campagnes pendant ce lot, elle ne dispense pas de la qualification consolidée avant bêta. Les six chaînes A–F restent la réception finale ; elles ne se réduisent pas aux tests d'une classe du laboratoire.
