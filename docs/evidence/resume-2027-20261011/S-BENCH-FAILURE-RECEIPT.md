# S — frontière d'échec du banc GEO

La lecture de review_place.py a révélé qu'un compilateur refusé levait l'erreur avant d'enregistrer un reçu, contrairement au banc SPORT. Work corrige cette dette de qualification : sources avec empreintes, SHA Work/candidat, code du compilateur et diagnostics bornés, compiled=false/executed=false/notIntegrated=true, aucune rubrique de résultats exécutés.

Contre-épreuve hôte synthétique : compilerExit42, une seule invocation du processus, reçu JSON exact et aucune exécution JUnit/invariant. Test SPORT analogue conservé ;2tests Python verts localement. Ces deux tests ne compilent aucun Kotlin ni Android. Une première erreur d'échappement du newline dans la nouvelle branche a été détectée et corrigée avant publication ; validation finale2/2.

Aucun moteur candidat ni branche partenaire modifié. Banc S prêt après R ; ne pas annuler le run pending R.
