# Compose conditionnel — préparation du reçu SDK a174

Repin préparé vers sourcea174154f77d4eb5589938fce24b4aeda2547cc5b et run41951104823. Ce lot ne reçoit ni n’authentifie encore ses résultats : C et F doivent confirmer les quatre vraisPASS avant toute activation. Source21ea/run41944911632 reste historiqueINFRA ; sonJUnitOK sansreçu n’est pas un préalable valide. Aucun fichier de gate, GO ou déclenchement n’est ajouté.

Le workflow n'écoute que `diagnostic/native-compose-ready-v1-20261105`, sans déclenchement dans la préparation. Permissions contents:read et mêmes actions épinglées. Le gate est exécuté AVANT SDK/nettoyage/build : pas de replay SDK, pas de permission Actions ajoutée, pas de Release/D20/signature S21.

## Reçus réels à recevoir, absents maintenant

Root doit attendre le vrai résultat du run41951104823, recevoir/authentifier son ZIP et vérifier quatrePASS SDK02a/f220 +NON_REPRODUCTION_NO_CULPRIT. Seulement ensuite, il conserve dans un commit scanné :

- `tools/native-durability/fixtures/sdk-recovery-a174-summary.json` : octets exacts du summary.json extrait, sans reconstitution.
- `tools/native-durability/fixtures/sdk-recovery-a174-provenance.json` : métadonnées réellement vérifiées par root : repository, headSha, headBranch, event, path, status, conclusion, runId, runAttempt, htmlUrl, artifactId, artifactSha256 et summarySha256.

Aucun de ces fichiers n'est fourni ou fabriqué par ce lot. Le gate refuse absence, fichier non suivi/symlink/trop grand, ancien375a/E371/EA ou autre run, résumé partiel, source/oracle/PID/deadline incohérents, moins de quatrePASS, statut autre quecompleted/success. Les vrais identifiants et hashes sont obligatoires. Le hash summary lie exactement les octets reçus ; le parseur ne prétend pas authentifier indépendamment l'origine Actions déjà vérifiée par root.

Provenance fixe : repository=paulhug/programme-sport ; headSha=a174154f77d4eb5589938fce24b4aeda2547cc5b ; runId=41951104823 ; headBranch=diagnostic/native-ready-v1-recovery-20261105 ; event=push ; path=.github/workflows/native-ready-v1-recovery.yml ; status=completed ; conclusion=success. htmlUrl correspond au runId exact.

Le premier PASS réel02a du runEA41939036847 (874053550ns) reste acquis séparément. Son second essai a échoué avant guest sur KVM ; f220 et Compose n'ont pas été exécutés. Ce reçu1PASS+INFRA ne peut pas ouvrir le nouveau gatea174.

## Préflights actuels réellement partagés

Le wrapper importe le moteur status actuel native_ready_recovery_ci, inchangé par ce repin et identique à la sourceSDK a174 : aucun remplacement par l'ancienne copieEA. Le moteur, ensure_kvm et toutes les fonctions cleanup/disque sont conservés. Seul le guard du helper admet la deuxième référence EXACTE Compose, en plus de la référence SDK.

Le runner neuf réemploie donc : suppression limitée aux trois chemins.NET/Swift préinstallés et validés ; préflight8.5Go sur workspace+AVD après build avantchaqueboot ; lstat/ACL/O_RDWR|O_NOFOLLOW|O_CLOEXEC/fstatidentity/fermeture KVM avantchaquePopen ; unique ACL UID courant seulement si nécessaire, relecture sinonINFRA. Pas d'ioctl/créationVM, groupe/kernel ou modification SDK/JDK/repo/cache/résultats. Pourquoi l'ACL a été perdue dans EA resteUNKNOWN ; open/close ne prouve pas l'accélération effective.

Une compilation par source et deux AVD/processus frais avec hashes/tailles APK identiques. Les anciennes fixturesde88/83d91 sont conservées ; les deux overlays status complets0b592 décrits ci-dessous sont les versions désormais compilées ; seule NativeRouteMapReadySmokeTest est exécutée. Marqueur COMPOSE_MAP_READY_SMOKE distinct, PID/JUnit stream/deadline5s stricts ; terminal250ms de métadonnées seulement ; productionCallbackSeparatelyObserved=false. Aucun premier pixel/visaGL/S21/cache n'est prétendu.

Calibration Compose deux fois02a puis deux foisf220 : baseline nonverte/INFRA/instable arrête ; tousPASS =non-reproduction sans coupable ; deuxPASS02a/deuxREDf220 seulement permettent un intervalle parmi les huit commits, sous limite de monotonie. Aucun seuil relâché.

Tests Python : dictionnaires de provenance explicitement synthétiques EN MÉMOIRE, dossiers temporaires et mocks syscall annoncés ; jamais de faux fichier au chemin de gate exécuté. Aucun Gradle, ADB, émulateur, KVM réel ou déclenchement CI dans cette préparation. Le run SDK21ea est historique et conservé ; son arrêt INFRA est détaillé ci-dessous.

## Raccord status durable, lot ultérieur

Le profil utilise désormais les deux overlays complets séparés sourceA0b592 : SDKstatus SHA4ea1e95fb2d91c2af97f359690fb39bb1e0f86a4a1ea23262d4fde60bc93835c et Composestatus SHAe4b752dde474356c77b54ab29186eef09c4a499756d3b8cc56ce1218671fe2fb, sous de nouveaux noms. Les anciensde88/83d91 restent historiques. Le SDK émet nativeMapReadySmokeReceipt et Compose nativeComposeMapReadySmokeReceipt, après capture du verdict, avec la mêmeString figée queprintln. Le parseur partagé reçoit cesclés exactes et garde lecontratPID/JUnit/5s.

Attention : source21ea/run41944911632 resteINFRA aprèsJUnitOK1 sansreçu structuré ; il ne fournit jamais quatrePASS et reste refusé. Le repin a174/run41951104823 est seulement préparé : ses fichierssummary/provenance doivent resterabsents jusqu’à réception réelle, authentificationC/F et décisionroot. Aucun étatd’acceptation, GO, push ou fauxreçu n’est ajouté par ce raccord.
