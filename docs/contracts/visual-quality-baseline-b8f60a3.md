# Controle de qualite visuelle V2 — b8f60a3

**0 erreur(s), 7 avertissement(s).** Genere par `tools/v2/quality/gate.py`.

## Signalements

| Gravite | Regle | Fichier:ligne | Constat |
| --- | --- | --- | --- |
| warning | `buttons.empty-primary` | `AssistantScreen.kt:472` | `combinedClickable(onClick = {})` : TalkBack annonce « appuyer deux fois pour activer » sans effet, et l'action reelle (onLongClick) reste cachee. Donner a `onClick` la meme action (ou un `onLongClickLabel` et une action d'accessibilite). |
| warning | `drilldown.no-value` | `ProductHomeScreens.kt:75` | `SummaryTile` affiche « → » a la place d'une valeur : un raccourci de navigation habille en metrique (TalkBack lit le signe). Utiliser une ligne de navigation (`ListRow`) ou une vraie valeur avec son unite. |
| warning | `drilldown.no-value` | `ProductHomeScreens.kt:76` | `SummaryTile` affiche « → » a la place d'une valeur : un raccourci de navigation habille en metrique (TalkBack lit le signe). Utiliser une ligne de navigation (`ListRow`) ou une vraie valeur avec son unite. |
| warning | `motion.ungated` | `AdaptiveRoadmapScreen.kt:204` | `AnimatedVisibility` non conditionnee a `rememberSportMotion()`. Compose applique deja l'echelle systeme (« Supprimer les animations ») a cette primitive : l'ecart porte sur la regle de Work « un seul interrupteur », pas sur un mouvement force. |
| warning | `motion.ungated` | `CoachScreen.kt:139` | `AnimatedVisibility` non conditionnee a `rememberSportMotion()`. Compose applique deja l'echelle systeme (« Supprimer les animations ») a cette primitive : l'ecart porte sur la regle de Work « un seul interrupteur », pas sur un mouvement force. |
| warning | `motion.ungated` | `ProductHomeScreens.kt:103` | `AnimatedVisibility` non conditionnee a `rememberSportMotion()`. Compose applique deja l'echelle systeme (« Supprimer les animations ») a cette primitive : l'ecart porte sur la regle de Work « un seul interrupteur », pas sur un mouvement force. |
| warning | `motion.ungated` | `ProductHomeScreens.kt:126` | `animateContentSize` non conditionnee a `rememberSportMotion()`. Compose applique deja l'echelle systeme (« Supprimer les animations ») a cette primitive : l'ecart porte sur la regle de Work « un seul interrupteur », pas sur un mouvement force. |

## Inventaire des fichiers d'interface

Generation la plus recente des composants partages appeles par chaque fichier. **Indicatif** : un fichier « conteneurs seuls » n'est pas fautif, il n'a simplement encore aucun composant de generation produit ou V2. Colonne « retouche » : modifie depuis `b771707`.

| Fichier | Generation | V2 | Produit | Systeme | Conteneurs | Chargement | Vide | Erreur | Retouche |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `ActivityFileImportScreen.kt` | signature V2 | 2 | 0 | 1 | 2 | oui | — | — | oui |
| `AdaptiveRoadmapScreen.kt` | signature V2 | 1 | 0 | 2 | 4 | — | — | — | oui |
| `AssistantContextPicker.kt` | signature V2 | 2 | 1 | 3 | 0 | — | oui | — | oui |
| `AssistantReview.kt` | signature V2 | 2 | 0 | 1 | 2 | oui | — | — | oui |
| `AssistantScreen.kt` | signature V2 | 1 | 0 | 0 | 3 | oui | — | — | oui |
| `AssistantSettingsScreen.kt` | signature V2 | 3 | 0 | 5 | 6 | oui | — | oui | oui |
| `BenchmarkScreens.kt` | signature V2 | 10 | 0 | 0 | 2 | — | — | — | oui |
| `CalibrationScreen.kt` | signature V2 | 3 | 0 | 0 | 0 | — | — | oui | oui |
| `CoachCyclePanels.kt` | signature V2 | 1 | 0 | 7 | 2 | oui | oui | — | oui |
| `CoachScreen.kt` | signature V2 | 2 | 1 | 2 | 12 | oui | — | — | oui |
| `DataManagementScreen.kt` | signature V2 | 1 | 0 | 3 | 1 | — | — | — | oui |
| `EnduranceProgressScreen.kt` | signature V2 | 1 | 1 | 1 | 3 | — | — | — | oui |
| `ExerciseDetails.kt` | signature V2 | 4 | 0 | 0 | 3 | oui | — | — | oui |
| `ExerciseProgressScreen.kt` | signature V2 | 1 | 1 | 1 | 3 | — | — | — | oui |
| `FeatureNavigation.kt` | signature V2 | 2 | 0 | 6 | 0 | — | oui | — | oui |
| `Glossary.kt` | signature V2 | 1 | 0 | 2 | 1 | — | — | — | oui |
| `GoalProgramsScreen.kt` | signature V2 | 2 | 0 | 3 | 2 | oui | oui | — | oui |
| `HealthAnalysisViews.kt` | signature V2 | 1 | 0 | 2 | 0 | oui | — | — | oui |
| `HealthAutoSettings.kt` | signature V2 | 1 | 0 | 5 | 0 | oui | — | — | oui |
| `HealthBackupPanel.kt` | signature V2 | 2 | 0 | 7 | 0 | oui | — | — | oui |
| `HealthBackupScreen.kt` | signature V2 | 1 | 0 | 2 | 0 | oui | — | — | oui |
| `HealthConnectScreen.kt` | signature V2 | 2 | 0 | 6 | 2 | oui | — | — | oui |
| `HealthDataCoverageScreen.kt` | signature V2 | 3 | 0 | 5 | 0 | oui | oui | — | oui |
| `HealthEpisodeViews.kt` | signature V2 | 2 | 0 | 3 | 0 | oui | — | — | oui |
| `HealthHomeScreen.kt` | signature V2 | 1 | 1 | 14 | 0 | oui | oui | — | oui |
| `HealthMetricViews.kt` | signature V2 | 1 | 1 | 9 | 0 | oui | oui | — | oui |
| `HealthRecordViews.kt` | signature V2 | 1 | 0 | 1 | 0 | oui | — | — | oui |
| `HealthTimelineViews.kt` | signature V2 | 1 | 0 | 1 | 0 | — | — | — | oui |
| `KnowledgeScreen.kt` | signature V2 | 2 | 0 | 4 | 1 | — | — | — | oui |
| `MainActivity.kt` | signature V2 | 6 | 0 | 8 | 5 | oui | oui | oui | oui |
| `ObservationProgressPanel.kt` | signature V2 | 1 | 0 | 5 | 0 | — | oui | — | oui |
| `OfflineMapPanel.kt` | signature V2 | 1 | 0 | 0 | 0 | oui | — | oui | oui |
| `PerformancePanels.kt` | signature V2 | 1 | 1 | 4 | 6 | oui | oui | — | oui |
| `ProductActivityVisuals.kt` | signature V2 | 1 | 0 | 5 | 0 | oui | — | — | oui |
| `ProductComponents.kt` | signature V2 | 1 | 0 | 2 | 0 | — | — | — | oui |
| `ProductHomeScreens.kt` | signature V2 | 1 | 4 | 19 | 0 | oui | — | — | oui |
| `ProgramsHubScreen.kt` | signature V2 | 1 | 0 | 2 | 0 | — | oui | — | oui |
| `ProgressHomeScreen.kt` | signature V2 | 1 | 2 | 19 | 0 | — | oui | — | oui |
| `RoutePlanner.kt` | signature V2 | 2 | 0 | 0 | 7 | oui | — | — | oui |
| `RouteTerrainDetails.kt` | signature V2 | 1 | 0 | 0 | 0 | oui | — | — | oui |
| `RouteWaypointsEditor.kt` | signature V2 | 1 | 0 | 0 | 0 | — | — | — | oui |
| `RunningBenchmarkSetup.kt` | signature V2 | 2 | 0 | 0 | 0 | — | — | — | oui |
| `RunningGoalsScreen.kt` | signature V2 | 3 | 0 | 9 | 0 | — | oui | — | oui |
| `RunningProgramsScreen.kt` | signature V2 | 1 | 0 | 1 | 0 | — | — | — | oui |
| `Screens.kt` | signature V2 | 7 | 1 | 31 | 4 | oui | oui | — | oui |
| `SettingsScreen.kt` | signature V2 | 1 | 0 | 13 | 0 | — | — | — | oui |
| `SignatureV2.kt` | signature V2 | 1 | 0 | 0 | 0 | — | — | — | oui |
| `SyncHubScreen.kt` | signature V2 | 1 | 0 | 23 | 4 | oui | — | — | oui |
| `DesignSystem.kt` | systeme de conception | 0 | 0 | 1 | 0 | — | oui | — | oui |
| `EntityLifecycle.kt` | systeme de conception | 0 | 0 | 1 | 0 | — | — | — | oui |
| `ExerciseGoalForm.kt` | systeme de conception | 0 | 0 | 4 | 0 | — | — | — | oui |
| `HealthConnectDataEntry.kt` | systeme de conception | 0 | 0 | 6 | 0 | oui | oui | — | oui |
| `RawModelSmokeTestScreen.kt` | systeme de conception | 0 | 0 | 1 | 8 | — | — | — | non |
| `TodayHealthSignals.kt` | systeme de conception | 0 | 0 | 1 | 0 | — | — | — | oui |
| `AppLock.kt` | conteneurs seuls | 0 | 0 | 0 | 1 | — | — | — | non |
| `GoalProgramComposer.kt` | conteneurs seuls | 0 | 0 | 0 | 1 | — | — | — | non |
| `HealthArchiveOverview.kt` | conteneurs seuls | 0 | 0 | 0 | 1 | oui | — | — | non |
| `LiveSessionEditor.kt` | conteneurs seuls | 0 | 0 | 0 | 3 | — | — | — | non |
| `SessionCorrections.kt` | conteneurs seuls | 0 | 0 | 0 | 1 | — | — | — | non |
| `BackupPasswordDialog.kt` | aucun composant partage | 0 | 0 | 0 | 0 | oui | — | — | oui |
| `BenchmarkSound.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `BodyMap.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | oui |
| `DesignTokens.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `Diagnostics.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `EffortFields.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `EquipmentLoadField.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `Forms.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | oui |
| `HealthArchiveNavigation.kt` | aucun composant partage | 0 | 0 | 0 | 0 | oui | — | — | non |
| `HealthEpisodeCorrections.kt` | aucun composant partage | 0 | 0 | 0 | 0 | oui | — | — | non |
| `HealthImportDiagnosticPanel.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `HealthPendingImport.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `HealthSourceV2.kt` | aucun composant partage | 0 | 0 | 0 | 0 | oui | — | — | oui |
| `MapLibreRouteRenderer.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | oui |
| `NativeMap.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | oui |
| `ProtectedActionAuthentication.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `SavedDraft.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |
| `ShuttleAudio.kt` | aucun composant partage | 0 | 0 | 0 | 0 | — | — | — | non |

Repartition : signature V2 48, systeme de conception 6, conteneurs seuls 5, aucun composant partage 18.
