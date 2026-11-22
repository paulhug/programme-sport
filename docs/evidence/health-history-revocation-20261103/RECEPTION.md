# Health Connect : retrait de l'autorisation d'historique pendant une lecture

- Base : `169c8ca9452bbe0e8ec80eb5662827cca408484a` ; réception après `a3fe8bbd3b8ebcbd588d06be9982fbf42cbe5c64`.
- Cause : l'autorisation d'historique étendu était vérifiée avant l'IPC seulement. Le contrôle ultérieur de famille de mesures ne détectait pas son retrait indépendant.
- Correction : revérifier la même autorisation après la réponse historique, avant que la page puisse être persistée. Aucune permission nouvelle, modification de schéma ou amputation de période.
- Contre-preuve : `before.xml`, 3 cas, 1 échec attendu (la réponse retirée était admise), 2 témoins positifs.
- Correction : `after.xml`, 3/3 PASS ; import existant : `import-regression.xml`, 8/8 PASS. Page et curseur non avancés, refus persistant après réouverture SQLite ; lectures historiques autorisées et récentes toujours utilisables.
- Runtime hôte : classpath Gradle Samsung Debug figé `fa36527bd3a958fe499aa0fa4da6d9c92fc4ad30`, adaptateur/lecteur/importeur identiques à la base avant correction ; overlay Kotlin du transport corrigé et du nouveau test. SDK Health Connect réel, IPC synthétique, SQLite Robolectric API 34. Aucune preuve physique ni APK supplémentaire revendiquée.
