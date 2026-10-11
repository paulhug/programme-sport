# Résultats mesurés — pilote Grok Bot 3 (comptes réels, aucun chiffre estimé)

Niveaux : C = compilé, JVM = test JVM pur, EMU-SW = émulateur logiciel box (-accel off), EMU-GH = émulateur KVM runner GitHub, PHY = appareil physique (jamais).

| Run | Niveau | Résultat | Durée mesurée |
|---|---|---|---|
| Box, build pilote + 4 tests JVM | C + JVM | 4/4 verts | 33 s (incrémental) |
| Box, tests instrumentés Mistral `sport-android-probe` (lab @431af47) | EMU-SW (AVD **probe34** d'un autre agent, choisi par erreur par le serveur adb partagé) | 4/4 verts | 383 s |
| Box run 1 pilote | EMU-SW pilot34 | 7 exécutés / 12 : 5 verts, 2 rouges (GPS D2 ; arrêt de suite causé par `pm revoke` D3) | 371 s suite |
| Box run 2 pilote (après D3) | EMU-SW pilot34 | 12/12 exécutés, 11 verts, 1 rouge (GPS D2bis) | 11 min 39 s |
| GitHub run 38179243779 (commit 15358ed) | EMU-GH API 34 sdk_gphone64_x86_64 | instrumentés 12/12 exécutés, 11 verts, 1 rouge (GPS) ; scénarios hôte 7/7 verts | JVM+build 278 s, instrumentés 113 s, hôte 108 s |

Boot émulateur logiciel box : 700 s, nombreux ANR système. Boot KVM GitHub : prêt < 2 min (uptime 1 min à la preuve).
| GitHub run 38180065144 (commit 575dfe2, D2bis) | EMU-GH | instrumentés 12/12 exécutés, 10 verts, 2 rouges (GPS toujours ; `lifecycle_arrierePlanPremierPlan` : timeout `moveToState(CREATED)`, vert au run précédent → instable) ; hôte 7/7 | voir artefacts |

Hypothèse GPS D2ter : limites de localisation en arrière-plan (instrumentation sans activité au premier plan). Correctif : activité ouverte pendant le scénario. Voir run suivant.
