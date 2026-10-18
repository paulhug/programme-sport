# Reprise après qualification croisée de d3e3ef11

Le reçu Grok `docs/evidence/grok/qualif-codex-pr105-d3e3ef11/RECU.md` établit l'échec de compilation de d3e3ef1136fe81c846f4e4613f65177ea47cf132. Les 90 JVM et 4/5 instrumentés du diagnostic 62f0458e ne qualifient pas notre commit.

Corrections : valeurs locales stables pour les bornes de validité d'un engagement ; provenances mesurées synthétiques explicites aux trois constructeurs Activity des tests ; contrôle de l'origine dans startAt et du report dans movedTo conformément au moteur et à SportPlannerTest. Le planificateur n'est pas modifié. Toutes les assertions de sauvegarde chiffrée, restauration, intégrité et absence d'activité sont conservées.

Contrôles locaux : diff sans erreur ; types journal et six tests Python réussis ; contrôle de frontière réussi. Kotlin et instrumentation non rejoués ici : dépendances verrouillées toujours absentes du cache, réseau Maven interdit. Aucune nouvelle tentative de téléchargement. Le nouveau SHA exact figure dans la PR #105 ; sa requalification stricte est demandée au même banc.
