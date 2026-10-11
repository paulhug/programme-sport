# Q — preuves Android exactes

Run [38181370533](https://github.com/paulhug/programme-sport/actions/runs/38181370533), source Q1 `0d7369e92fd6f3591e81ebafc333c7adab3b4269`. Artefact11718328109 :101899octets,38fichiers, SHA2568dba1777c44f19c76b915bc14d3abee22f445b51f2900fc44a1bdb3752d57299 vérifié indépendamment après téléchargement. Originaux sous native-Q ; pas de reconstruction depuis un journal.

Compilation Android/fixtures stricte et6exécutions Robolectric (trois méthodes du service, SDK34/36) vertes. Deux boots KVM :62,046s et59,308s, dossiers AVD possédés nettoyés ; espace disponible reste8,76Go, la chute4,62Go de P ne se reproduit pas avec le chemin explicite. Source API34 x86_64, graphics software ; ni Samsung officiel ni poids Gemma.

| Cas ART | Résultat | Limite |
|---|---|---|
| Service |1vert,50,487s,phase SERVICE_STOPPED|Second START sans duplication, pause, notification périmée, arrêt|
| JNI |1vert|API embarquée sans poids ; aucune inférence|
| Raster |1rouge,136,610s|NATIVE_RASTER_TIMEOUT ligne126 : aucune nouvelle requête après réactivation|
| Position/cycle |1rouge,133,639s|NATIVE_POSITION_TIMEOUT ligne224 : premier at(point), pas encore la reprise|
| Activity |1vert,19,938s|Recréation Android et brouillon/engagés|
| Lecteur après force-stop |1vert,14,931s|PID distinct, application réelle ; writer arrêté non compté comme test réussi|
| Santé dense |1vert,231,861s|Réouverture/corrections/original vérifiés, données synthétiques|

Le statut global reste rouge :4/6cas plateforme verts,2rouges, plus1lecteur force-stop vert distinct. K acquis conservés et non rejoués.

Santé : import confirmé38,802s ; lecture/agrégation froide38,567s ; réouverture chaude36,703s ; cache validé0,872s ; correction concurrente36,155s ; lecture corrigée41,082s ; original35ms. Les valeurs exactes/révisions sont vérifiées, mais cette latence reste une dette de performance. Ni Galaxy ni archive privée qualifiés.

Aucune APK utilisateur/Preview/clé/Release/permission nouvelle. SHA des fixtures internes dans les reçus, pas de fichier APK livré.
