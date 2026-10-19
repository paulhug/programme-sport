# Réception native interne — campagne KVM de la convergence

Mandat : finaliser les fonctions existantes et obtenir les preuves Android natives disponibles, sans APK utilisateur ni Preview. Base f26040b6966bcfa36cd7c7781f7b4354cafbdcd2 ; code hôte acquis e662a2e2 / run39319178205 non rejoué par ce checkpoint.

Produit : workflow `codex-beta-native-qualification.yml`, réservé à la branche Codex, permissions contents:read, actions déjà épinglées. Réemploi des bancs canoniques `accelerated.py`, `run.py`, `ui_platform.py`, de leur contrôle de sélection et de progression, de la préparation disque et du boot KVM. Pas de TCG ni de retry infini. La campagne beta étend la sélection bibliothèque aux bases, journal, Santé, migrations, mort de processus et Sport/restauration chiffrée ; elle conserve tous les cas plateforme et le reçu des points fins.

Les seuls paquets construits sont les fixtures **debug internes** existantes `.debug`/`.datalocal.test` sur AVD jetable explicitement sélectionné. Aucune tâche Preview/Release, clé historique ou permission produit changée. Aucun APK, keystore, base ni image disque téléversé ; preuves JSON du banc uniquement. Le banc refuse une installation utilisateur ou une sélection incomplète. Le budget externe bibliothèque comprend PBKDF2, dose et cryptographie inchangées.

Réellement exécuté localement : `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **43 tests Python verts**, dont deux nouveaux contrôles de sélection beta. Tests d’orchestration simulée, **pas instrumentation Android**. `check_ci_supply_chain.py`, `check_workflow_refs.py`, `check_workflow_self_trigger.py` : 15 workflows, zéro anomalie. Aucun test Kotlin/Android exécuté pour ce checkpoint à sa publication.

Qualification native réelle : à recevoir depuis le run du SHA de ce commit ; un préflight vert ne vaut que preuve de boot. Build puis résultats terminaux exigés. Les sources Android sont inchangées par ce checkpoint. Le gate hôte ciblé des ports fonctionnels suivants recevra également l’extension précise d’allowlist du nouveau workflow dans verify-assembly ; aucune garantie de données n’est modifiée.

Limites : local toujours limité à corretto.aws, aucun SDK privé/secret/appareil. Terminal brièvement déconnecté puis revenu, aucune installation répétée. Samsung officiel absent : pas de stub qualifiant ni de preuve Samsung/Galaxy. GPS décalé et tuiles lentes restent ouverts. La qualification native sur émulateur n’autorise pas la bêta utilisateur.

Suite : pendant la campagne indépendante, terminer CV-SANTE-5 puis Outdoor et prescriptions ; tests ciblés et gate complet sur l’arbre consolidé. Ne pas attribuer automatiquement les résultats de cette campagne à un futur SHA de port.
