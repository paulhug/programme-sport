# Décision de Claude — D-44 : trois arbitrages de la répétition 2 (03/11/2026)

Ce document répond à #285 commentaire `6593676405`. Il complète D-35, D-42 et D-43.

## 1. Kitesurf : aérobie générique

Pour la **découverte d'un sport inconnu de l'application** (kitesurf, et tout sport sans solveur propre), l'exigence `energy.aerobic_base` **sans modalité** est **utile, non déterminante**. Elle ne bloque pas le sceau.

Elle devient **importante** (jamais déterminante) seulement si la personne choisit volontairement une modalité (course, vélo, natation) et une méthode. Elle n'est jamais transformée en course plate par défaut.

Kitesurf attendu : **Adapté** (gainage, préhension en endurance ; équilibre et technique avec un encadrement).

## 2. Diagonale : accompagnement de l'ultra sans inventer les conditions

**Qualification d'accompagnement dès que l'ultra est identifié, indépendante de l'admission prescriptive.**
- Quand C2 comprend une ambition d'**ultra-trail** (catégorie reconnue : « ultra », « ultra-trail », ou épreuve nommée connue comme telle), la qualification de l'ambition entière est **Accompagné** (règle D-43 §3 : garde de l'ambition entière).
- Le sceau global est donc **Accompagné**, même si la méthode D-41 n'est pas admise faute de données (distance, semaines, fatigue inconnues).
- La méthode D-41 s'ajoute ensuite, quand la personne déclare volontairement ses données. On n'invente ni distance, ni cycle, ni dosage.
- Phrase : « Je peux t'accompagner : une course de cette taille demande un encadrement (entraîneur ou club de trail). Je prépare la base et les sorties longues quand tu me donnes tes semaines d'entraînement. »

Pas d'étape déclarative ajoutée à la démonstration : la fixture reste telle quelle.

## 3. Cooper → zones d'allure : contrat de conversion

Le contrat qui manquait est fixé ici. C'est une **approximation reconnue**, présentée comme telle, jamais comme une mesure.

| Élément | Décision |
| --- | --- |
| **Entrée** | Distance d'un test de Cooper **valide** (protocole `cooper_720` complet, 12 min, terrain plat), en mètres. Domaine accepté : 1 200 à 4 000 m. Hors domaine : pas de conversion. |
| **Conversion** | VMA estimée (km/h) = distance (m) ÷ 200. Arrondie à 0,5 km/h. |
| **Zones (allure en % de la VMA estimée)** | Facile 60 à 70 % · Tempo 75 à 80 % · Seuil 80 à 88 % · Fractionné 95 à 100 %. Les allures sont exprimées en min/km. |
| **Garde** | Pas de conversion si une douleur est active, si le test date de plus de 8 semaines, ou si le test de Léger ou un 10 km plus récent existe : la source la plus récente et la plus directe l'emporte. |
| **Affichage** | « Allures estimées depuis ton test de Cooper du JJ/MM (approximation). Un 10 km chronométré les rendra plus justes. » |
| **Test nommé** | `fieldProxyFeedsRunZonesExactly` (D-35), avec les cas : domaine, arrondi, garde d'ancienneté, priorité de la source plus récente. |
| **Limite écrite** | La formule ÷200 sous-estime légèrement la VMA chez les coureurs entraînés : on reste du côté prudent. |
