# Diagnostics de convergence Experience — 23 octobre 2026

Ce document décrit les frontières examinées, pas un verdict Galaxy. Les résultats d’exécution et leur SHA seront attachés dans le reçu de réception.

## PHANTOM-02 : verrou historique non résolu

Preuve initiale : checkpoint77, run39427981217 sur9a953512, `NativeJournalRecoveryTest.sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation`, `SQLiteDatabaseLockedException` à6723,604ms. Le reçu original ne localise ni la pile ni l’opération. Diagnostic instrumenté reçu ultérieurement : run39449064535 sur2c49c900, cas seul1/1 puis après `NativeDatabaseDurabilityTest`17/17. Ces succès historiques ne qualifient pas le nouveau code.

Hypothèse relue : l’observateur possède encore une lecture transactionnelle au moment où le banc ferme et rouvre les handles SQLCipher. `ActiveSessionRuntime.release()` appelle `Job.cancel()` sans joindre la terminaison ; le scénario appelle ensuite `scope.cancel()` puis `NativeDurabilityHarness.reopen()`. L’annulation n’est pas une barrière de terminaison. Le banc possède tous les handles et les ferme ; en production, `SportApplication.repo` possède la base pour la durée du processus, une recréation d’Activity ne ferme pas cette base.

Frontières distinctes :
- `Repository.activeSession()` exécute sa pagination sous IO, mutex du dépôt et transaction Room. L’observateur de session déclenche cette lecture lors des invalidations.
- `act()` écrit les résultats et l’état dans une transaction, contrôle les révisions et les actions déjà appliquées. Le mutex est propre au dépôt ; plusieurs handles restent coordonnés par SQLite, et non par ce mutex seul.
- `restore()` remplace journal, têtes et index dans une transaction, sous mutex et frontière d’invalidation Assistant. Les collisions immuables et tombstones sont contrôlés avant écriture. Cette opération n’appartient pas au cas de session historiquement en échec.
- Mort du processus : aucun observateur de l’ancien processus ne survit. La reprise relit l’état durable ; ses tests ne prouvent pas la sûreté de la fermeture concurrente dans le banc.
- Recréation d’Activity : nouvelle vue, même dépôt applicatif. Elle ne reproduit pas automatiquement le cycle fermer/réouvrir du banc.

Verdict limité : piste de fermeture concurrente plausible, cause historique non démontrée. Aucun changement de verrou, délai, transaction ou politique de restauration ; aucune relance identique de journal-order. Pour une nouvelle occurrence, conserver la phase enum et les références de code filtrées du listener existant avant nettoyage ; un correctif doit viser cette opération identifiée. SEC-O2 reste un arbitrage propriétaire, non modifié.

## Gemma : installation, identité et inférence ne sont pas équivalentes

Chaîne réelle relue : `AssistantModelPaths` → `LocalAssistantRuntime` → `RemoteInferenceClient` → `InferenceService` → `NativeInferenceEngine` → LiteRT-LM. Le choix est lu depuis noBackupFilesDir par les deux processus. Le chemin historique Gemma E4B et son reçu épinglé sont conservés. E2B exige confirmation de l’empreinte constatée ; taille seule ne prouve pas l’intégrité. L’identité envoyée dans les messages Binder lie modèle et fichier, et les fragments et réponse finale sont contrôlés.

Les correctifs antérieurs sont présents : attendre le mutex de préparation au lieu d’annoncer un modèle occupé comme absent ; ne pas libérer le verrou d’un autre appel lors d’une annulation ; préserver les poids dont l’empreinte est refusée ; invalider l’état chargé à la perte du processus. Les tests ciblés reprennent les chemins historiques, identité différente/manquante, annulation pendant attente et perte/reconnexion Binder. Le test natif sélectionné appelle la vraie JNI et tue/reconnecte le processus isolé sans poids : il ne génère aucune réponse.

Aucun fichier de poids réel n’est disponible dans cet environnement. Une cause sur le téléphone actuel ne peut donc pas être attribuée au GPU, à la mémoire, au délai ou au fichier. Aucun faux modèle, téléchargement implicite, réponse simulée ou appel cloud n’a été ajouté.

### Diagnostic reproductible et borné sur l’appareil concerné

1. Dans Paramètres → Assistant / IA, relever version/source, modèle réellement sélectionné, état installation/vérification et cause affichée. Ne pas supprimer ni retélécharger les poids pour faire disparaître le symptôme.
2. Dans « Test brut du modèle », choisir une invite neutre prédéfinie, conserver le même profil et lancer une fois avec instructions nues, puis une fois avec instructions de conversation. Conserver les rapports : identité, présence/format, budget, backend, chargement/génération, cause terminale, mémoire et éventuelle mort du processus. N’utiliser aucune donnée Santé privée pour cette comparaison.
3. Envoyer cette même invite dans une nouvelle conversation Assistant, avec le même modèle/profil. Brut réussi et conversation refusée orientent vers préface/budget/état du fil ; deux échecs avant génération orientent vers installation/runtime. Une réponse déterministe n’est pas une preuve Gemma.
4. Si les rapports désignent le GPU, sélectionner explicitement CPU et faire un seul essai comparatif, puis restituer le réglage initial. Le CPU local est un choix de diagnostic, pas un repli cloud. Si les rapports indiquent une identité changée, ne pas attribuer l’échec au GPU.
5. Arrêter après cette matrice bornée. Une mort de processus doit être corrélée au rapport Android existant ; ni « installé » ni une JNI chargée ne suffisent à conclure que le modèle a répondu.

## Samsung Health et Health Connect

La configuration officielle est conditionnée par `samsungSdkAar` / `SAMSUNG_SDK_AAR`. Elle exige exactement501608octets et SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654` pour le SDK1.1.0 ; elle sélectionne les sources Samsung réelles et leurs tests. Sans AAR, `BuildConfig.SAMSUNG_HEALTH_SDK` est false : ce build ne prouve aucun raccord SDK.

Aucun AAR local trouvé. Le workflow interne essaie le transport privé existant, sans modifier le secret, sans miroir et sans engager l’AAR. Si l’objet n’est plus accessible, un reçu UNAVAILABLE borne explicitement la preuve. Si accessible, empreinte obligatoire puis compilation/tests avec les sources officielles. Ni APK ni AAR dans les artefacts.

Archives pluriannuelles, unités, provenance, consentements et choix de source ne sont pas réécrits. La variante sans SDK et la variante officielle auront des reçus séparés. Galaxy Watch Ultra2 déclarée : connexion, permissions sur appareil et synchronisation réelle non éprouvées ici.

## Séance et audio

La campagne native exerce navigation, notification, véritable passage d’Activity à CREATED puis RESUMED, pause/reprise, saisie de répétitions, validation, recréation et fin durable. Le Studio est exercé depuis l’application réelle jusqu’au modèle corrigé, à la séance et au journal des seules séries réalisées.

Les tests hôtes du moteur vocal et de `LocalSpeechOutput` contrôlent voix française locale, priorités communes séance/Outdoor, ancien focus sans effet sur une nouvelle annonce, perte de focus interrompant la voix, absence de rejeu au retour du focus, refus de focus et déconnexion. Ils ne prouvent pas l’audibilité. Bluetooth, écouteurs, appel téléphonique, mise en veille prolongée, GPS/GPU réels, TalkBack sur Galaxy et autonomie restent des validations physiques.
