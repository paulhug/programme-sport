# Réception native interne — campagne KVM de la convergence

Mandat : finaliser les fonctions existantes et obtenir les preuves Android natives disponibles, sans APK utilisateur ni Preview. Base f26040b6966bcfa36cd7c7781f7b4354cafbdcd2 ; code hôte acquis e662a2e2 / run39319178205 non rejoué par ce checkpoint.

Produit : workflow `codex-beta-native-qualification.yml`, réservé à la branche Codex, permissions contents:read, actions déjà épinglées. Réemploi des bancs canoniques `accelerated.py`, `run.py`, `ui_platform.py`, de leur contrôle de sélection et de progression, de la préparation disque et du boot KVM. Pas de TCG ni de retry infini. La campagne beta étend la sélection bibliothèque aux bases, journal, Santé, migrations, mort de processus et Sport/restauration chiffrée ; elle conserve tous les cas plateforme et le reçu des points fins.

Les seuls paquets construits sont les fixtures **debug internes** existantes `.debug`/`.datalocal.test` sur AVD jetable explicitement sélectionné. Aucune tâche Preview/Release, clé historique ou permission produit changée. Aucun APK, keystore, base ni image disque téléversé ; preuves JSON du banc uniquement. Le banc refuse une installation utilisateur ou une sélection incomplète. Le budget externe bibliothèque comprend PBKDF2, dose et cryptographie inchangées.

Réellement exécuté localement : `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **43 tests Python verts**, dont deux nouveaux contrôles de sélection beta. Tests d’orchestration simulée, **pas instrumentation Android**. `check_ci_supply_chain.py`, `check_workflow_refs.py`, `check_workflow_self_trigger.py` : 15 workflows, zéro anomalie. Aucun test Kotlin/Android exécuté pour ce checkpoint à sa publication.

Qualification native réelle : à recevoir depuis le run du SHA de ce commit ; un préflight vert ne vaut que preuve de boot. Build puis résultats terminaux exigés. Les sources Android sont inchangées par ce checkpoint. Le gate hôte ciblé des ports fonctionnels suivants recevra également l’extension précise d’allowlist du nouveau workflow dans verify-assembly ; aucune garantie de données n’est modifiée.

Limites : local toujours limité à corretto.aws, aucun SDK privé/secret/appareil. Terminal brièvement déconnecté puis revenu, aucune installation répétée. Samsung officiel absent : pas de stub qualifiant ni de preuve Samsung/Galaxy. GPS décalé et tuiles lentes restent ouverts. La qualification native sur émulateur n’autorise pas la bêta utilisateur.

Suite : pendant la campagne indépendante, terminer CV-SANTE-5 puis Outdoor et prescriptions ; tests ciblés et gate complet sur l’arbre consolidé. Ne pas attribuer automatiquement les résultats de cette campagne à un futur SHA de port.

## Résultat terminal — 19 octobre 2026, 21:54 UTC

Run [39327379494](https://github.com/paulhug/programme-sport/actions/runs/39327379494), job 118316597807, SHA **b1299d308ef2b87d8fb55954085a106db09e8ef1** : succès natif réel sous KVM/API 34. Préflight 63,636 s, compilation stricte des fixtures debug internes réussie ; 33 cas bibliothèque et 9 cas plateforme, zéro échec/ignoré, puis deux lecteurs après arrêt forcé (un par paquet), tous terminaux complets. Les six classes sélectionnées couvrent SQLCipher/durabilité, journal/récupération, Santé, migrations, mort du processus et restauration chiffrée Sport. Les neuf cas plateforme couvrent notamment notification/service réel, historique fin SQLCipher et réouverture, carte/GPS injecté, hors ligne et recréation Activity.

Commandes : `python3 tools/native-durability/accelerated.py --preflight-only --output build/reports/codex-beta-native/preflight`, puis `python3 tools/native-durability/accelerated.py --campaign beta --output build/reports/codex-beta-native` après les tâches assembleDebug/assembleDebugAndroidTest internes détaillées dans le workflow. Les budgets englobent le coût de PBKDF2 sans changer la cryptographie.

Reçu durable : `40-NATIVE-KVM-RESULTAT.json`, transcrit des résumés terminaux du job. Artefact JSON détaillé 12224462251 conservé jusqu'au 22 octobre ; son empreinte est dans le reçu. Aucun APK ni base/clé/AVD publié. Ne pas additionner les deux lecteurs de reprise aux 42 scénarios principaux comme s'il s'agissait de nouveaux parcours fonctionnels.

**Périmètre** : ce SHA contient le socle applicatif e662a2e et l'outillage natif, pas les ports Santé/Outdoor suivants. Aucune qualification Samsung officielle, Galaxy, GPU physique, voix disponible sur appareil ou inférence avec de vrais poids. Rejouer le banc sur l'arbre consolidé avant le jalon privé.
