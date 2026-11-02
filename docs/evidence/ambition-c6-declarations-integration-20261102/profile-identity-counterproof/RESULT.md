# Contre-épreuve de conception — Goal-profil ordinaire

Résultat rouge reproduit dans `../app4-run3/TEST-com.programmesport.adaptive.C6GoalProfileIdentityProbeTest.xml` : avant, `Coach.build(...).periodization` ne contient aucun objectif ; après création canonique du Goal ACTIVE de profil, il contient ce Goal. Le backend D35 retrouve bien cette déclaration par sa vraie révision et `AmbitionAdoption.isAmbition(profile)` est faux. Un simple préfixe distinct ne protège donc pas les autres consommateurs de Goal.

L’égalité des prescriptions vaut **true** dans cette fixture. Ce résultat prouve uniquement l’objectif supplémentaire consommé par Coach ; il ne prouve ni dose changée ni activité ou cours créé. Les faits sportifs sont explicitement identiques avant/après.

Ce n’est pas une régression imputée à Coach : c’est le rejet de l’encodage proposé pour un nouveau profil. Aucun writer de profil n’est livré et aucun filtre ou changement de statut ad hoc n’est introduit. L’identité canonique du premier profil et sa visibilité/édition/suppression doivent être arbitrées avant production.

Les deux fichiers `.kt.txt` sont les sources exactes de la contre-épreuve, conservées hors compilation courante car le rouge est attendu et bloque cette conception. Pour reproduire dans ce worktree : les recopier sous leurs noms Kotlin originaux dans `app-ui/src/test/kotlin/com/programmesport/adaptive/`, puis exécuter uniquement `com.programmesport.adaptive.C6GoalProfileIdentityProbeTest` via la commande SDK strict sous flock. Aucune exécution générale.
