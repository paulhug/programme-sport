# #356 — variante interne D20, qualification bornée

Base convergence `4b61e7175d13b9d9c562bce94554b055ac659df4`. Aucun changement
Main/Repository/C2-C7/Santé/IA/pack, aucune installation ou clé. Pont349 inchangé.

Premier lot de contre-tests purs : **7/7 JVM verts** dans testDebugUnitTest,
2m39, dépendances strictes, Samsung officiel1.1.0 vérifié par le build existant,
Java17/Gradle9.6/testJava21, un worker sous flock. Aucun assemble/Signing task.
Les refus couvrent acteur/UID/signature/cible, paquets personnels/inconnus,
flags, vrai couple app/test de SHA différents, marqueur absent/ancien/corrompu,
et opt-in OSM indépendant. Un cas correct du paquet D20 à UID user0 est admis
par la fonction pure ; ce n'est pas un test matériel.

Commande exécutée :

```
flock /tmp/experience2027-gradle.lock /tmp/d20-variant-gradle.sh :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.D20FixturePolicyTest -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
```

XML/log conservés dans `first-guard/`. Cette première qualification porte sur le
garde pur avant création de la variante/du raccord Android. Compilation D20 et
AndroidTest restent à qualifier séparément. La configuration D20 exige une source
committée propre ; la source sera donc checkpointée avant ces tâches ciblées,
sans publication ni annonce de compilation Android anticipée.
