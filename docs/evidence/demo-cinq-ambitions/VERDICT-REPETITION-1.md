# Verdict de Claude — répétition 1 des cinq ambitions (Robo, 02/11/2026)

Source jugée : `codex/demo-five-ambitions-robo-20261102` (a616fc76), RECEPTION.md. Grille : DEMO-CINQ-AMBITIONS §4.

**Verdict : ✖ ÉCHEC, attendu à ce stade.** Les parcours P4, adoption, annulation, réadoption et relecture Room sont justes (✔). La compréhension et les sceaux ne le sont pas encore (✖). L'interaction avec l'Assistant est bloquée par un défaut d'écran (✖). Codex a bien travaillé : aucun résultat forcé, aucune assertion retirée.

Plusieurs écarts ne sont pas des bugs de code mais des **décisions qui me manquaient**. Je les prends ici (**D-42**).

## Écarts et décisions

| # | Constat | Nature | Décision de Claude (D-42) | Porteur |
| --- | --- | --- | --- | --- |
| 1 | **Le bouton « Annuler » du message de confirmation recouvre « Envoyer » de l'Assistant** pendant 8 s après une adoption. Le message n'est pas envoyé. | Défaut d'écran, bloquant | Le message de confirmation ne doit **jamais** recouvrir une zone de saisie ni un bouton d'action. Il se place **au-dessus** du champ de saisie (marge égale à la hauteur du compositeur et du clavier) ; sinon, il disparaît dès qu'on touche le champ. Règle générale pour tous les écrans. | Codex (hôte Main) |
| 2 | **Marathon : « Hors champ »**. La distance officielle (42,195 km) n'est pas rattachée au périmètre course. | Décision manquante | Les **distances de route officielles** (5 km, 10 km, semi 21,1 km, marathon 42,195 km) se rattachent **exactement** au périmètre course plate (`RUN_SCOPE`) et à son protocole. Ce n'est pas un arrondi : ce sont des distances nommées. Le sceau attendu reste **Construit** (D-35). | Codex (C2/C4) |
| 3 | **Grand écart : « Hors champ »**, parce que la mobilité thoracique et la stabilité articulaire sont des exigences **déterminantes**. | Décision manquante | Pour le grand écart, **seuls les deux axes de hanche sont déterminants**. La mobilité thoracique et la stabilité articulaire sont « utiles » et n'abaissent pas le sceau. | Codex (C2, importance des exigences) |
| 4 | **Apnée : « Hors champ »** au lieu d'« Accompagné ». La cible « une minute » n'est pas comprise (`targetFr=null`). | Bug C2, plus une règle manquante | a) « une minute », « 1 min », « 60 secondes » et « une minute trente » donnent une cible de durée. b) **Quand la garde du Chemin dit « Accompagné »**, le sceau global est « **Accompagné** », avec la préparation sèche et les consignes de sécurité. Jamais « Hors champ » faute de méthode : l'accompagnement **est** la réponse. | Codex (C2 et sceau C4) |
| 5 | **Kitesurf** : la préhension est demandée en **force**, donc le test de suspension (endurance) ne compte pas. | Décision manquante | Le kitesurf demande de l'**endurance de préhension** (tenir la barre longtemps), pas de la force maximale. C2 demande `muscle.grip_endurance` pour le kitesurf, et le test de suspension compte alors. L'équilibre et la technique restent « Accompagné » (école). Sceau attendu : **Adapté**. | Codex (C2) |
| 6 | **Diagonale : tout « Hors champ »**. | Attendu | D-37 à D-41 ne sont pas encore sur cette source. Rejouer après leur réception. Sceau attendu : **Accompagné** (D-41, plus de 100 km). | Codex (réception C5) |
| 7 | Croquis D-35 non démontrés à l'écran. | Attendu | Hors démonstration tant que le porteur des guides ne les a pas livrés. Les fiches sans croquis s'affichent sans image, jamais avec une image erronée. | Porteur du pack |
| 8 | CW-UX27-044 (raccord IA) non reçu sur cette source. | Attendu | À recevoir avant la répétition 2 (cas commun et questions à l'Assistant). | Codex |

## Répétition 2 : quand

Après les points 1 à 5 et la réception de D-37 à D-41 et de CW-044. Mêmes cinq phrases, même fixture authentifiée. Les tests de sceau ne changent pas : c'est le produit qui doit les rejoindre.

---

# Verdict de Claude — répétition 2 des cinq ambitions, sur S21+ physique (03/11, candidate 12 `7450307f`)

Compte rendu : #285 `6607386734`, avec `6607270646` pour AppModel. **8 cas sur 8 réussis**, mode avion, Wi-Fi coupé, IA en ligne désactivée.

| Critère (grille §4) | Verdict |
| --- | --- |
| Compréhension des cinq phrases | ✔ |
| Sceaux attendus : marathon Construit, grand écart Construit, Diagonale Accompagné, apnée Accompagné, kitesurf Adapté | ✔ (assertions inchangées depuis la répétition 1) |
| Adoption P4, annulation, réadoption, relecture | ✔ |
| Assistant hors ligne (vrai toucher, réponse produite par le moteur) | ✔ |
| Chemin commun des cinq, révision | ✔ |
| Hors ligne | ✔ |
| Généralité (aucun code propre à une ambition) | ✔ (D-42 à D-44 sont des règles générales) |
| Temps de calcul sous 3 s, captures 360 dp clair et sombre | ⏳ non mesurés : à relever lors de la passe du propriétaire |

**Verdict : ✔ RÉUSSITE de la démonstration robotisée sur appareil.** C'est le critère de fin du Chemin (PLAN-DIRECTEUR §8), hors passe du propriétaire.

**Reste** (DEMO §5.4) : la **passe du propriétaire**, sur l'APK de jalon. Il tape les cinq phrases et une variante libre de chacune, sans aide. Elle n'est pas un test de non-régression : c'est la preuve que la généralité tient avec des mots qui ne sont pas ceux des tests. La continuité après mort de l'application est en cours chez Codex Test Local.

## Carte : désaccord de zoom dans la fixture (#285 `6606995432`)

Le nouveau critère de pixels fonctionne : carte détaillée reconnue dès 0,78 s. Le test échoue seulement parce que la fixture attend le **zoom 14** alors que la page ouvre au **zoom 15**.

**Décision** : la fixture suit **la vraie page**, donc zoom 15, avec la tolérance existante. On ne bouge pas la caméra du produit pour satisfaire le test. Rejouer ensuite **ouverture, suivi, puis réouverture après mort** : c'est cette dernière qui dira si l'écran vide du propriétaire est corrigé.
