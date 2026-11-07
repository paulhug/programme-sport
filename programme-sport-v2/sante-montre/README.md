# Santé et montre (V2)

## Objectif du propriétaire
Que les données de la Galaxy Watch arrivent dans l'application **presque en temps réel**, pour tous les sports, et pouvoir un jour lancer une séance ou un test depuis la montre.

## Ce qui existe déjà (V1)
- La lecture de Samsung Health (SDK officiel) et de Health Connect, avec une archive locale chiffrée.
- Une lecture à chaque ouverture de l'application (entrée directe si elle est complète), et des lectures d'arrière-plan à heures fixes, qui demandent une validation (D-57).
- Le rattachement d'un test chronométré à une course de la montre (D-51), codé puis masqué en V1 (D-51 bis).

## Première étape : une étude (GLM pressenti), sans code
Répondre en 30 lignes au plus, avec sources datées :
1. **Fréquence réaliste** : quelle lecture d'arrière-plan Android permet sans abîmer la batterie (WorkManager, contraintes Samsung) ? Quel délai réel entre la fin d'une séance sur la montre et sa disponibilité dans Samsung Health, puis dans Health Connect ?
2. **Ce que le SDK Samsung donne en plus de Health Connect** : route, fréquence cardiaque fine, cadence, etc.
3. **Application montre** : télécommande via le Wearable Data Layer, ou suivi propre avec Health Services ? Avec le conflit connu : un seul exercice actif à la fois sur la montre.
4. **Garantie à décider** : faire entrer les lectures d'arrière-plan sans aperçu. Quels risques, quelles protections ?

Claude tranche ensuite ce qui est fait et dans quel ordre.
