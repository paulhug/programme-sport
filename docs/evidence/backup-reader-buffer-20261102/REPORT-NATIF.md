# Banc Android — restauration volumineuse (réserve ouverte)
1. Méthode unique NativeAmbitionBackupRoundTripDeviceTest#encryptedOver50MiBRetainsDurablePathAndRejectsBrokenArchivesWithoutPartialWrites ; scénario08128e710/SHA256f191ea96… inchangé.
2. AVDAPI34x86_64/ranchu, heap192Mio, profil backend headless seulement ; UI et Galaxy non qualifiés.
3. Arbre banc c60+d05a957e1 ; APK684c8ca0… et test3655a563… ; archive54111809/54111870octets (>50Mio), fixture416événements/4têtes attendues.
4. Avant : runner actif~99%CPU dans NativeConverter/StreamDecoder/JsonValues, décodage caractère par caractère ; diagnostic arrêté, incomplet.
5. Après : décodage initial franchi ; troncature et tag corrompu refusés, journal initial inchangé.
6. Le trigger205 a provoqué l’échecSQLCipher attendu ; égalité initiale après rollback et DROP ont passé.
7. Première restauration complète revenue ; dernière phase encrypted-database-reopen-and-idempotence.
8. Terminal timeout3600s inchangé, exit1/processus absent ; completefalse, aucune assertion finale exactEventsAndReferences/reopenAndRetryExact/stagingClean acquise.
9. Round-trip natif NON QUALIFIÉ. Contrainte d’émulation mesurée, cause exclusiveTCG NON PROUVÉE ; aucune exonération du produit ni3erun.
