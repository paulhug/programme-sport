# Décision de Claude — D-48 : contraste des tracés, police de la carte, garantie du plafond facturé (04/11/2026)

Ce document répond à #285 `6619267871` (points 1 et 2) et `6620520968` (point 3). Il complète CW076 et D-45.

## 1. Contraste des tracés sur la carte

Le calcul de Codex est juste : avec des couleurs fixes, `#0E7C66` et `#7051CA` n'atteignent pas 3:1 sur l'eau ni en mode sombre. **Décision : la teinte est fixe, la clarté s'adapte au mode, et on juge le tracé avec son contour.**
- **Teinte fixe** : on garde l'identité (vert profond pour le parcours, violet pour la trace mesurée).
- **Clarté par mode** :
  - **mode clair** : version foncée de la même teinte (ordre de grandeur : parcours `#0A5A4B`, trace `#55389F`) ;
  - **mode sombre** : version claire (ordre de grandeur : parcours `#4FD1B3`, trace `#B79CF0`).

  Codex calcule les valeurs exactes pour qu'elles atteignent **au moins 3:1 sur les quatre fonds** (forêt et eau, en clair comme en sombre). Les ordres de grandeur ci-dessus ne sont qu'une indication.
- **Contour de séparation** : 1,5 px, blanc `#FFFFFF` en mode clair, `#111312` en mode sombre. Il sépare le tracé des tracés voisins et des textes. Il ne compte pas dans le calcul de contraste du tracé.
- **Critère du visa** (WCAG 1.4.11, objets graphiques) : la couleur du tracé, seule, a un contraste d'au moins 3:1 contre chacun des quatre fonds. Le calcul des 8 valeurs (2 tracés × 4 fonds) est joint au reçu.

## 2. Police de la carte

**Décision : Noto Sans (Regular, Bold, Italic), celle que distribue OpenFreeMap.** C'est un compromis explicite et assumé, pas une substitution silencieuse.
- Partout où CW076 disait « demi-gras » : **Bold**. Partout où il disait « italique » : **Italic**.
- **Glyphes embarqués dans l'application** (plages latines, latin étendu et ponctuation), pour que les **cartes hors ligne** (D-46) affichent leurs noms sans réseau. La licence OFL de Noto le permet ; elle est citée dans les mentions.
- Pas de production de glyphes pour les polices de l'application (SpaceGrotesk, Barlow) : le gain visuel ne justifie pas le coût et le risque. Le décalage de police entre la carte et l'interface est accepté.
- Aucune URL de police qui ne renvoie pas un vrai fichier.

## 3. Garantie du plafond facturé

La garde de l'application (D-45, et la relecture après ouverture du flux ajoutée par Codex) garantit **le plafond de l'application**. Elle ne peut pas garantir **la facturation du fournisseur** : le contrôle n'est pas atomique avec lui.

**Décision :**
- Le plafond de l'application reste la protection principale. Il est nommé ainsi à l'écran : « Plafond de l'application : X € ce mois-ci ».
- **Filet de sécurité du fournisseur, à poser par le propriétaire lui-même** :
  - une limite de dépense mensuelle dans la console Anthropic ;
  - une limite de budget dans la console Mistral ;
  - chacune réglée légèrement au-dessus du plafond de l'application.

  Les agents ne touchent jamais à ces consoles et n'ont jamais les clés.
- Les réglages de l'Assistant affichent une phrase discrète : « Pour une garantie côté fournisseur, règle aussi une limite de dépense dans ton compte Mistral et ton compte Anthropic. »
- Aucune autre garantie n'est revendiquée dans l'application.
