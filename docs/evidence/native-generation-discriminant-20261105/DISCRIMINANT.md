# Un discriminant natif par génération — sans nouvel essai

**Question unique : pour la même génération vivante, le callback APP est-il entré puis revenu avant le terminal existant, indépendamment du callback HARNESS ?** Aucun nouveau probe, listener ou timeout n’est nécessaire : les événements RAM existants suffisent sous leur admission D20 inchangée. Prendre le snapshot après verdict seulement ; ne pas attendre un callback tardif.

| Hypothèse | Observation requise | Décision bornée |
|---|---|---|
| Initialisation SDK non admise | Robolectric initialize retourne false avant SDK ; aucune MapView native | HOST_UNOBSERVABLE, aucun APP/CALLBACK verdict |
| Création ou onCreate bloquée | ENTER sans RETURN même génération avant terminal ; capture Java seulement après délai | Localise étape, pas cause JNI ; pile/état natif manquants |
| Enregistrement bloqué | APP_GET_MAP_ASYNC_ENTER sans RETURN | Localise appel SDK ; pas assimiler absence callback |
| Enregistrement revenu, callback absent | GET_RETURN présent, aucun APP_CALLBACK_ENTER avant terminal ; owner vivant même génération | APP_CALLBACK_NOT_OBSERVED ; surface/GL/SDK encore indépartageables |
| Callback livré mais retiré | APP_CALLBACK_ENTER puis REJECTED_RETIRED | STALE_GENERATION, pas échec initialisation de la vue actuelle |
| Callback entré, traitement incomplet | APP_CALLBACK_ENTER vivant sans RETURN | APP_CALLBACK_INCOMPLETE ; chercher exception/traitement sans déclarer cause |
| Callback APP revenu mais harnais muet | APP_ENTER + APP_RETURN même génération avant terminal, aucun DISPOSE/DESTROY/retrait avant terminal ; HARNESS absent | Delivery APP courante acquise uniquement sans retrait avant terminal ; sinon livraison historique seulement |
| Harnais callback seul | HARNESS présent, pas APP preuve séparée | HARNESS_ONLY ; les quatre PASS existants ne prouvent pas APP |
| Callback prêt mais absence pixels | APP_RETURN + HARNESS acquis, PixelCopy absent/invalidé | Rendu/pixels à distinguer ; aucun pixel vert déduit |
| Trace ambiguë | dropped>0, horodatages horsordre ou identité/génération ambiguë | UNKNOWN, pas classifier négativement l’absence |

La génération est bornée par l’instance de sonde admise, la séquence VIEW_CONSTRUCTOR et viewIdentity ; ce dernier est un identityHashCode, pas un identifiant universel sans collision. Répétition/ambiguïté, buckets perdus ou horodatages hors ordre => UNKNOWN. Un ENTER ne vaut pas un RETURN ; un callback retired ne vaut pas ready actuel. Le terminal original reste la borne, aucun délai supplémentaire.

**Témoin manquant exact :** trace native D20 admise de la génération en échec avec événements APP, état Java attach/Texture/lifecycle au terminal, HARNESS et pixels séparés. La vue trouvée en313ms et le harnais muet66,774s sur f220 ne fournissent pas cette séparation ; les hooks APP n’existent pas dans cette source historique. Les PASS qemu restent HARNESS, pas preuve APP ni S21.

**Pourquoi aucun substitut hôte :** GuardedMapResources.initialize refuse Build.FINGERPRINT contenant robolectric avant SDK. Les cas D52 peuvent valider message/continuité et les tests purs valident le tampon ; ils ne peuvent discriminer onCreate/getMapAsync/GL. Ne pas forcer le fingerprint, la garde D20 ou un faux callback. Texture disponible ne prouve ni surface native créée ni pixels.

Ce livrable affine la matrice existante sans rouvrir les neuf fichiers ou nommer un coupable. Root seul soumettrait une expérience native sous admission exacte ; aucun essai ou changement produit n’est proposé ici.
