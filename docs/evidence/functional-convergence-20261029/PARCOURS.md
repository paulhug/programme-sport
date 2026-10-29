# Parcours et niveaux de preuve

Cette campagne utilise une identité synthétique commune hôte/native pour le journal sportif. Santé est un magasin séparé et ses consentements proviennent du même journal. Elle ne démontre aucune transaction globale entre archives.

| Parcours | Preuve hôte exécutée | Portée / limite |
|---|---|---|
| Six mois course/musculation, deux objectifs, références et restriction | FunctionalConvergenceRepositoryTest, SportReceptionLoopTest | Déclarations SYNTHETIC ; aucune mesure matérielle inventée |
| Fin → journal → correction → Coach/revue | RepositoryTest + WeekReviewJourneyTest + SportReceptionLoopTest | Identité unique, séries réelles, PARTIAL/ABANDONED, CANCELLED exclu, ancienne contribution invalidée |
| Orbe/Copilote → aperçu → confirmation → reçu → relecture/annulation | WeeklyActionsP4Test, WeekReviewJourneyTest | Permis réel, rollback de seconde écriture, correction tardive, ABA et révocation ; pas de reçu sur échec |
| Long fil, IME, faible hauteur, rotation/recréation | AssistantConversationLayoutTest, AssistantLifecyclePlatformTest, AssistantThreadPlatformTest | Robolectric, sémantique et géométrie ; native reçue séparément, TalkBack physique non couvert |
| Santé absente → consentie → corrigée → révoquée | FunctionalConvergencePrivacyTest, HealthAssistantJourney152Test | Vrai archive reader et callback de consentement ; P8 conserve son contrat sportif existant, aucun apprentissage Santé ajouté |
| Retour de la conversation à la source et période | HealthAssistantJourney152Test non modifié | Défaut rouge/vert du retour ; source/curseur conservés sur hôte |
| Outdoor TO_REVIEW → revue → restauration | FunctionalConvergenceRepositoryTest, OutdoorRestorePublicationTest | Exclu tant que non revu ; publications concurrentes et frontière symlink ; pas de GPS réel |
| Sport/Santé restauration refusée et répétée | SportJournalBackupReliabilityCampaignTest, BackupRestoreReliabilityCampaignTest, RepositoryRestoreSafetyTest, HealthRestoreCleanupTest | Mauvais mot de passe, conflit, schéma, annulation, rollback, priorité locale, consentement local, exception primaire ; archives indépendantes |
| Contention et réouverture | HealthContentionConvergenceTest | Deux connexions SQLite Framework, refus atomique/retry/intégrité ; PHANTOM-02 non reproduit |
| Temps et reprise | SessionTimeTest, SessionTest, SelfModelETest, sauvegarde multiannée | Horloge monotone, reboot inconnu, pauses, DST, semaine vide ; pas de dette ni résultat fabriqué |
| Santé dense | HealthDenseConvergenceBenchmarkTest | 1 095 600 points, lectures bornées/corrections exactes ; mesures JVM, aucune accélération causale revendiquée |

Les noms exacts, nombres, JUnit et empreintes sont dans VALIDATION-HOST.json. Les scénarios sont complémentaires ; aucun total ne somme plusieurs fois les mêmes cas. Les quatre cas JVM C1/M6 rejoués sont distincts des 52 cas moteur.

Galaxy, service TalkBack, Health Connect/Samsung propriétaires, GPS, vraies inférences Gemma et mort de processus physique restent à qualifier. La procédure RECETTE-GALAXY.md sépare les lectures des écritures dans un journal jetable.
