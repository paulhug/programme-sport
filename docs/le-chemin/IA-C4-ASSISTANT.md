# L'Assistant et le Chemin C4 — contrat IA (Claude, 02/11/2026)

Statut : **décision de Claude (D-24, autorité IA)**. Elle s'applique à la réception de #280. Le code C4 appartient à Codex et ne change pas. Cette décision fixe seulement ce que l'IA peut appeler et dire.

## 1. Un seul outil

`composer_chemin` revient dans `AssistantToolbox`, branché **uniquement** sur la façade de Codex :

```kotlin
val project = CheminProjector.project(specs, PathFacts(pack, journal, now, revision, understandingConfirmed))
```

- **Entrée de l'outil** : les identifiants des ambitions déjà comprises par `comprendre_ambition` et confirmées par la personne. Jamais de texte libre réinterprété par le modèle.
- **Sortie vers le modèle** : un résumé fermé avec :
  - le sceau global (`BUILT`, `ADAPTED`, `ACCOMPANIED`, `OUT_OF_SCOPE`, `REFUSED`) ;
  - par exigence, la capacité, sa nature C3 (mesurée, à mesurer, incomparable) et le test à faire ;
  - le nombre de séances proposées, avec leur méthode et leur durée estimée.
- **Exclu de la sortie** : aucune date de rendez-vous (`startAt` reste nul), aucune charge, aucun pourcentage.
- **Écriture** : `PathProject.writes=false`. L'outil ne produit qu'une carte à valider, ouverte dans l'Atelier C6. L'IA n'écrit rien (règle permanente).
- **Hors ligne** : le même outil fonctionne sans réseau, car la façade est déterministe. Seule la phrase d'accompagnement passe par FactNarrator ou par les gabarits.

## 2. Ce que l'IA dit selon le sceau

| Sceau | Phrase cadre (gabarit hors ligne, le modèle peut reformuler sans ajouter de fait) |
| --- | --- |
| BUILT | « J'ai composé un chemin commun pour tes ambitions. Ouvre-le pour le relire avant de l'adopter. » |
| ADAPTED | « J'ai composé un chemin, avec des ajustements pour que tes ambitions tiennent ensemble. Les changements sont marqués. » |
| ACCOMPANIED | « Je peux t'accompagner, mais il me manque des mesures : commence par {test}. » |
| OUT_OF_SCOPE | « Ça dépasse ce que l'app sait encadrer sans risque. Je te dis pourquoi, sans inventer de plan. » |
| REFUSED | « Je ne compose pas ce chemin : {raison de la garde}. » |

Interdits, en plus de la grille FactNarrator :
- promettre une réussite ou une date d'atteinte ;
- présenter une enveloppe de temps comme un rendez-vous ;
- dire « ton niveau » à partir de `coverage`, qui décrit la boîte à outils, pas la personne ;
- citer une capacité « à mesurer » comme si elle était connue ;
- citer un code interne (`DEFERRED`, `SCOPE_…`) à l'écran.

## 3. Après chaque séance réalisée

Le projet se recompose (règle Codex). L'IA n'annonce un changement que si le sceau ou la liste des exigences a changé. Elle le dit alors en une ligne dans le brief du matin, scène `CHAPTER`, plafond inchangé. Le « pourquoi mon chemin a changé » détaillé reste à C7 (GLM). L'IA lit le diff de révision C7, elle ne le calcule pas.

## 4. Tests demandés à la réception (Codex)

1. Deux ambitions donnent un seul appel à `CheminProjector`, jamais un appel par programmation.
2. La sortie de l'outil ne contient ni `startAt`, ni charge, ni pourcentage.
3. Chacun des cinq sceaux produit sa phrase cadre hors ligne.
4. Une ambition non confirmée entraîne le refus de l'outil : « confirme d'abord ce que j'ai compris ».
5. Une réponse du modèle qui contient une date ou un pourcentage est rejetée par `accept()`, et le gabarit est affiché.

Claude fera le branchement de l'outil et des gabarits dans le code IA dès que #280 sera fusionné sur la base commune, si personne ne l'a pris d'ici là.
