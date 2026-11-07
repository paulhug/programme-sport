# CI115 — diagnostic ciblé de réouverture carte AVD

Source inchangée `9b7ccc6ba366153d3f4ef185f2d20feed3ac6d3d`, APK SHA256 `b9e1cd6e2139c205120d3f5e38f49d5a2b7c192ddd1a7d846b62bdf33680ef2e`. AVD conservé `PREVIEW_OCT10_UPGRADE_API35`, Android15/API35. Reprise explicite Work #347/6711820328 et précision opératoire6711920333 ; même installation et même import Santé confirmé que le [lot précédent](../preview-ci115-avd-20261107/README.md).

Le consentement internet avait été accepté lors du diagnostic précédent, mais la même instance carte restait neutre. Dans cette reprise, clic au centre du dock Jour `[48,2158][246,2305]` point147/2231, puis Explorer `[634,2158][833,2305]` point733/2231. Aucune nouvelle demande Autoriser : l'accord précédent est conservé. [Première véritable réouverture](carte-jour-explorer-premiere.png) : géographie MapLibre visible sur la zone synthétique par défaut de l'émulateur, sans position du propriétaire.

Seconde séquence Jour→Explorer, mêmes centres relevés depuis l'arbre UI : [géographie conservée](carte-jour-explorer-seconde.png), demande d'autorisation toujours absente. Aucun restart, reset, effacement de cache, modification du renderer ni upgrade pendant ce diagnostic.

[État du fond après les deux réouvertures](carte-diagnostic-apres-reouvertures.png) : fournisseur OpenFreeMap, des tuiles géographiques ont été reçues, **8 demandées / 8 reçues / 0 revalidation / 0 en attente**. Les compteurs comprennent les réceptions en mémoire et ne constituent pas un taux de couverture géographique.

[Réponses observées](carte-diagnostic-reponses.png) : quatre réceptions mémoire et quatre HTTP200. Transports HTTP observés1230,1235,1243,1141ms ; préparations34,33,2,1ms. Ce ne sont pas des temps de réouverture, la file MapLibre n'est pas isolée. Aucune URL, coordonnée, valeur Santé ou identité d'appareil exportée dans ces relevés.

Verdict limité : chargement géographique et persistance de l'accord après réouvertures Jour→Explorer **réussis sur cet AVD9b7**. Le fond neutre sur l'instance précédente ne prouve plus un blocage réseau/renderer persistant ; sa cause interne exacte n'est pas diagnostiquée ici. Les preuves du premier refus STOP restent distinctes et conservées ; aucun nouvel Outdoor ni lecture Santé dans ce lot.

Captures privées réactivées temporairement pour ces quatrePNG bruts puis remises sous protection. Import Santé confirmé, points de reprise et activité témoin conservés, auto-sync non activée, thème/police inchangés. Aucun APK physique installé ni action S21+/S25+, aucun upgrade3db, aucune CI relancée, aucun nouveau manifeste. La suite physique reste soumise au nouveau feu vert Work.
