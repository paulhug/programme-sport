# Candidate Experience consolidée — 31 octobre 2026

[PR brouillon #249](https://github.com/paulhug/programme-sport/pull/249), branche `codex/experience-convergence-batch-20261031`, empilée sur **#246 `e549c3b604a9f64fa66170f1d204bbd4ac350eaa`**. Sources compilées/testées figées : **`202c059d972d81082bc48b58e48aaac7368b14bb`**. Le HEAD final de la PR ajoute le reçu et une protection d'autorisation du workflow ; aucun changement supplémentaire de production ou de test. Dates de rédaction en Europe/Paris ; XML et métadonnées GitHub conservent leurs dates UTC.

**Consolidation reçue côté hôte : 128 cas distincts réussis, zéro échec/ignoré ; compilation Kotlin principale et AndroidTest réussie ; Lint zéro erreur.** Les sept fichiers main modifiés réunissent les corrections utiles. DEX/packaging APK et instrumentation restent ouverts pour les raisons distinctes décrites ci-dessous. Candidate technique exploitable pour réception et prochains deltas, sans autorisation de fusion.

## Sources reçues et choix d'intégration

| Source publiée | Reçu sur #246 | Volontairement non repris |
|---|---|---|
| #245 `f18753165aa0314f4cb5ba3186c0a6755186e5d3` | `Ask2027`, `AssistantConversationLayout`, `AssistantScreen`, contre-épreuves `AssistantOriginReceptionTest`/`TrajectoryZoneReceptionTest`, raccords `ConvergenceBindingsTest`/`IntelligenceJourneyTest`, nouveau parcours Android de retour avec attente du titre non fusionné corrigée | Archives volumineuses et ancien workflow : le [reçu original](https://github.com/paulhug/programme-sport/blob/f18753165aa0314f4cb5ba3186c0a6755186e5d3/docs/evidence/minimax-final-reception-20261030/RECEPTION.md) reste à son SHA. Aucun succès natif du nouveau retour hérité. |
| #244 `d83c5da19dc815e282d3b0db2a80c25877ed479b` | `MapDiskCache` : remplacement NIO atomique avec repli ; clé civile de `TimelineHealthBand` et tests ; deux empreintes aapt2 Windows vérifiées sur le téléchargement officiel | `Chapters`, oracle, `RouteService`, corrections déjà reçues dans #243/#246, preuves/audits historiques et HEAD d'autres missions GLM |
| #248 `fe9526ece8650408aad55f8673df2ff18fadcb3c` | Nouveaux statuts `SKIPPED`, `DEFERRED`, `INTERRUPTED`, leurs libellés et tests ; correction indépendante du cas partiellement réalisé puis reporté ; couleurs neutres existantes | Anciennes versions des textes au vouvoiement, documents de direction déjà présents dans #246 ; aucune nouvelle boucle « Faite » de Jour |

Les HEAD ont été lus avant réception (`SOURCES.json`). La centrale et #243 avaient avancé : leur nouveau contenu n'est pas substitué à la base choisie. Aucun historique étranger fusionné, aucun travail local d'un autre agent reçu, aucun push sur les branches sources ou PR #243/#244/#245/#246/#248. `MANIFEST.json` inventorie les chemins effectivement modifiés.

## Conflit Santé et garanties conservées

Un conflit textuel réel dans `TimelineHealthBand.kt` opposait l'ajout D-10 de Claude à l'insertion du helper GLM. **Les deux sont conservés** : `rememberTimelineHealthOrigin` reste identique à #246 et la clé de bande dépend du jour civil de son fuseau, pas de la minute.

Le lecteur quotidien utilise l'instant uniquement pour son jour civil (`HealthDaily.build`). Les tests GLM d'équivalence dans une journée sont conservés. Une contre-épreuve supplémentaire contrôle le retour d'heure d'octobre à Paris, la révision, le fuseau, le consentement et la fenêtre. Les collectors `archives`/`data.changes`, les générations et la garde de publication restent inchangés : une modification/suppression/reprise d'archive invalide sans attendre le lendemain. Le retrait du consentement masque immédiatement la bande et l'origine autorisée ; aucune mesure n'est transformée en activité sportive. Les lecteurs SQL et les modèles D-10 sont également testés.

Goose Bay et son repli historique restent identiques à #246, contre-épreuve exécutée. Les primaires des tronçons, le budget global des alternatives, les refus et annulations ne sont pas réécrits ; tests de routage et audit de cache repassés. Le remplacement de fichier conserve les bornes de cache et la suppression du temporaire. **Windows n'a pas été exécuté** : seules les empreintes de l'artefact officiel et les comportements du cache sur cette JVM/Linux sont reçus (`WINDOWS-AAPT2.json`).

## Bilan corrigé sans perte du réalisé

Le nouveau cas `aPerformedSetThenDeferredExerciseRemainsPartialAfterStopping` utilise le vrai réducteur : deux échauffements, une série de travail, report pour matériel occupé, arrêt. Il était rouge avec **PARTIAL attendu / DEFERRED obtenu** sur la logique #248 reçue. XML et recette de reconstitution conservés sous `development/`.

À la fermeture, une étape pending contenant des résultats devient maintenant **PARTIAL**. Sans résultat elle reste **DEFERRED** ; un report ouvert reste **PENDING**. Les résultats, leurs identifiants, les totaux et les remplacements restent conservés. Un vrai saut reste **SKIPPED**, une étape jamais atteinte après arrêt reste **INTERRUPTED**. Le nouveau parcours Robolectric exerce aussi validation → report → arrêt → bilan, avec série conservée et texte « Partiel · 1 sur 3 ».

`TrainingPages2027` change uniquement le raccord des trois nouveaux états à `onSurfaceVariant`, déjà utilisé pour les états neutres. Le détail reste déplié, la section **« Et maintenant »** et le bouton **« Fermer »** restent identiques. Deux anciennes attentes « non fait » des tests deviennent les attentes exactes d'interruption autorisées ; assertions de quantités, corrections et tutoiement conservées, aucune assertion supprimée pour obtenir un succès.

## Base Claude préservée

`MainActivity`, `Screens`, `SettingsScreen`, `Timeline2027`, `SelfKnowledgeBinding`, `NextAfterSession`, `Chapters`, la contre-épreuve Goose Bay et les moteurs de route protégés sont identiques à la base (`PRESERVED.json`). Aucun `ProfileScreen` réintroduit. La destination `profile` et l'ancien onglet 4 conduisent toujours aux Paramètres. Le nouveau parcours recherche réellement « profil », ouvre les Paramètres unifiés et vérifie les accès aux douleurs, TCX, connaissances, restauration de trace et gestion des données.

Les 112 formulations de Claude ne sont pas réimportées depuis d'anciennes branches. Aucun lot massif de textes du moteur. Le Studio et Jour ne sont pas modifiés : leur hiérarchie et la future phrase de carte « Faite » restent au porteur prévu. Aucun nouveau mécanisme concurrent.

## Vérifications réellement exécutées

| Périmètre | Classes | Cas réussis |
|---|---:|---:|
| Experience : TrainingEngine, NextAfterSession, LifeTimeline, Goose Bay | 4 | 29 |
| Connecteurs : MapResourceAudit, RouteOrderedService, RouteAlternativeIntegration | 3 | 30 |
| Moteur : RouteAlternativeSearch | 1 | 8 |
| app-ui : origines, zones, disposition, Santé, continuité, bilan, Paramètres, raccords | 9 | 61 |
| **Total dédupliqué** | **17** | **128** |

**70 JVM et 58 Robolectric**, zéro échec/ignoré. XML de cette source et cas dédupliqués sous `host/`. La contre-épreuve rouge de développement n'est pas effacée ni comptée comme résultat final. Les 3 129 tests de #243 et les autres archives restent des preuves de leurs sources, pas des cas rejoués ici.

Gradle 9.6.0/JDK17, tests app-ui JDK21, SDK37 ; banc Linux 16 Gio/quatre CPU, deux workers, configuration mémoire du dépôt. Compilation `experience-2027`, `app-ui` principal, tests et **AndroidTest Kotlin** réussie. Build consolidé : **7 min 52 s**, 159 tâches (42 exécutées/117 à jour). **Lint : 0 erreur, 74 avertissements et 7 hints** conservés. Garde d'import intégral : 763 fichiers/392 symboles, sans exemption ajoutée. Banc Python natif : **120 tests réussis**, distincts d'une instrumentation. Trois gardes CI : 21 workflows, sans neutralisation des contrôles.

## Android : deux limites explicites

1. **Infrastructure** : [campagne 41147264127](https://github.com/paulhug/programme-sport/actions/runs/41147264127) sur `202c059d`. Scope `124375163810` échoué sans runner et sans étape ; native `124375176320` ignoré. **Zéro cas natif exécuté.** Pas de rejeu identique, conformément au mandat. Cause détaillée non établie ; aucun diagnostic de facturation/quota inventé. Le banc local n'a pas KVM. Voir `NATIVE.json`.
2. **Assemblage des APK** : la commande locale des fixtures internes a été rejetée avant exécution par le contrôle automatique, qui l'a classée comme nouvelle APK utilisateur interdite. Les garanties `.debug`/`PRIVATE_RECIPE=true` et l'exception des fixtures éphémères de PROJECT-LAWS §bêtas fantômes ont été vérifiées ; le réexamen a encore refusé la même action. Aucune autre tentative ni contournement. **DEX et packaging APK non vérifiés** ; ce refus n'annule pas les compilations Kotlin et AndroidTest déjà réussies. Voir `ASSEMBLY-BLOCK.json`.

Le workflow réutilise les scripts API34/KVM reçus et garde tous leurs contrôles. Une protection supplémentaire interdit son job natif tant que le propriétaire n'a pas explicitement autorisé l'assemblage privé et que le label `native-fixtures-approved` n'a pas été appliqué sur cet accord. **Label absent.** Ce verrou n'est pas une réussite de test. Une autorisation rendra possible l'assemblage privé ; elle ne prouvera pas que GitHub a rétabli les runners.

Les deux parcours compilés/prévus restent : retour Copilote après longue conversation, fenêtres courtes/200 %/vrai IME ; Fil sans sport avec archive Santé, suppression/réimport le même jour et retrait du consentement, sans création d'activité/session. Ils nécessitent un passage réel avant visa natif. Aucune qualification Galaxy, TalkBack physique, poids réels ou fournisseur propriétaire déduite.

## Suite

Nouvelle livraison majeure MiniMax depuis #246 et deuxième mandat GLM restent indépendants et **non reçus**. Ils pourront être réceptionnés par delta sur cette candidate après publication. Aucun schéma, sauvegarde, permission sensible, secret, signature, Release ou activation du Chemin modifié. Aucune APK livrée ou publiée. PHANTOM-02 et SEC-O2 restent ouverts. PR maintenue en brouillon, sans fusion.
