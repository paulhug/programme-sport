# Synchronisation des répertoires du banc hôte

Le lot ciblé source090 a atteint les écritures du vrai propriétaire :51cas,9échecs,42succès,0ignoré ; le log, la sortie1 et les XML sont conservés séparément. Robolectric4.17 ouvre les répertoires avec RandomAccessFile, qui produit EIO.

Ce correctif ne touche que quatre fichiers de test : interception Os bornée aux namespaces de fixture, vrais FileChannel.force(true) et close, erreurs propagées, descripteurs oubliés fermés puis signalés. Les autres appels sont délégués à Robolectric. La production Android reste sur Os.open/fsync/close.

Contre-revue Health favorable. Cinq témoins sur SDK34/36 et deux classes de roundtrip doivent encore être exécutés ; aucune preuve Android, SQLCipher matériel ou coupure électrique n'est déduite.
