# CLAUDE PARALLEL V2 — sous-systèmes spécialisés sans interférence avec Work

## But

Cette branche permet à Claude de travailler en parallèle du méga-cycle V2 porté par Work, sans
modifier ni perturber la branche principale de développement
`chatgpt/samsung-health-android-043`.

Analogie de référence : Work construit la coque, les volumes, les circulations et les espaces du
navire. Claude construit plusieurs sous-systèmes complexes dans un autre chantier naval, avec des
interfaces et contraintes compatibles, afin qu'ils puissent être intégrés plus tard sans surprise.

## Règles absolues

1. Ne jamais pousser sur `chatgpt/samsung-health-android-043`.
2. Ne jamais modifier les mêmes écrans/shell/navigation que Work.
3. Ne pas fusionner automatiquement dans la branche Work.
4. Lire régulièrement la branche Work en lecture seule pour vérifier les contrats et contraintes.
5. Toute adaptation à l'évolution de Work se fait dans CETTE branche.
6. Préférer nouveaux modules, nouveaux packages, nouveaux fichiers et contrats stables.
7. Aucun changement irréversible, aucune nouvelle licence/condition externe sans accord utilisateur.
8. Respecter intégralement PROJECT-LAWS.md et REFONTE-RADICALE-V2.md.
9. Pas de micro-bêta, pas d'APK utilisateur, pas de release.
10. Les prototypes isolés doivent être testables, documentés et faciles à supprimer si non retenus.

## Protocole d'alignement avec Work

Au début de chaque lot important et avant toute décision d'interface partagée :
- `git fetch origin`;
- lire le HEAD de `origin/chatgpt/samsung-health-android-043`;
- comparer avec le dernier HEAD Work observé ;
- examiner uniquement les fichiers/contrats pertinents ;
- consigner le HEAD observé dans `docs/contracts/CLAUDE-WORK-ALIGNMENT.md`.

Ne pas rebaser ni réécrire l'historique pour “suivre” Work. Si une interface change, adapter
proprement le sous-système dans cette branche.

Le but est de vérifier régulièrement les “dimensions de la salle des machines” sans intervenir dans
la construction de la coque.

---

# CHANTIER A — Anatomy Engine V2

## Objectif
Construire un moteur anatomique sérieux, indépendant de l'UI principale, pour :
- douleurs ;
- blessures ;
- tensions ;
- zones musculaires ;
- régions corporelles ;
- latéralité ;
- face/dos ;
- liens entre zone, muscle, articulation et exercice ;
- sélection précise ;
- surbrillance ;
- historique futur.

## Contraintes
- aucune silhouette enfantine ou bonhomme bâton ;
- modèle de données assez précis pour une représentation premium ;
- front/back minimum, éventuellement vues latérales si le modèle le justifie ;
- distinction région anatomique / muscle / articulation / symptôme ;
- identifiants stables ;
- pas de diagnostic médical automatique ;
- architecture compatible avec un futur rendu SVG/Vector/Compose premium.

## Livrables
- contrat Kotlin pur si possible ;
- modèle de données ;
- taxonomie ;
- mapping zone↔muscle↔articulation ;
- tests ;
- exemple de sélection multi-zone ;
- contrat d'intégration UI ;
- documentation des limites.

Ne pas construire l'écran Santé/Corps de Work.

---

# CHANTIER B — Exercise Media & Instruction Engine V2

## Objectif
Créer le système qui permet à Programme Sport de présenter un exercice comme un produit premium,
sans dépendre de dessins rudimentaires.

Le moteur doit pouvoir décrire :
- posture initiale ;
- posture finale ;
- mouvement ;
- trajectoire ;
- amplitude ;
- respiration si utile ;
- tempo ;
- points de vigilance ;
- erreurs fréquentes ;
- muscles principaux/secondaires ;
- matériel ;
- variante ;
- charge/poids du corps ;
- vidéo/image/illustration disponible ;
- fallback propre si un média manque.

## Contraintes
- ne pas coder les écrans de Work ;
- ne pas recopier d'assets propriétaires ;
- préparer un pipeline de médias sous licence compatible ;
- documenter la provenance/licence de tout asset externe éventuel ;
- formats et résolutions adaptés au mobile ;
- API permettant à Work d'afficher n'importe quel média sans connaître sa source.

## Livrables
- schéma de métadonnées média ;
- resolver ;
- validation d'assets ;
- fallback ;
- tests ;
- exemples ;
- contrat avec Anatomy Engine ;
- proposition de pipeline d'illustrations premium.

---

# CHANTIER C — MapLibre / Outdoor Engine V2 Lab

## Objectif
Évaluer et prototyper un moteur cartographique V2 isolé, sans modifier les écrans Outdoor actuels.

Évaluer sérieusement MapLibre Native / MapLibre Compose pour :
- style clair/sombre Programme Sport ;
- fluidité pan/zoom ;
- caméra animée ;
- rotation/inclinaison ;
- route + halo ;
- waypoints ;
- POI hiérarchisés ;
- relief/courbes de niveau si source/licence disponible ;
- profil altimétrique synchronisé avec la carte ;
- offline ;
- rendu de grandes géométries ;
- performance/mémoire ;
- accessibilité ;
- compatibilité avec les contrats IGN/OSM existants.

## Contraintes
- ne jamais inventer de segment géographique ;
- ne pas contourner les licences ;
- ne pas modifier RoutePlanner/Outdoor UI de Work ;
- prototype encapsulé dans un package/module isolé ;
- aucun serveur OSMF détourné pour offline ;
- documenter précisément ce que MapLibre résout et ce qu'il ne résout pas.

## Livrables
- contrat de moteur ;
- preuve de faisabilité minimale ;
- benchmark performance/mémoire si possible ;
- style prototype ;
- API caméra/waypoints/route ;
- synchronisation carte↔profil ;
- décision argumentée : adopter / adopter partiellement / rejeter.

---

# CHANTIER D — Visual Quality Gate V2

## Objectif
Construire des garde-fous qui empêchent la réapparition de “vestiges V1” après la refonte.

## Exemples de contrôles
- détecter l'usage de composants UI legacy explicitement dépréciés ;
- inventaire des écrans encore non migrés ;
- vérifier que les nouveaux écrans ont états loading/empty/error ;
- vérifier que les métriques drill-down respectent un contrat commun ;
- détecter les assets temporaires/placeholder ;
- rapporter les écrans qui utilisent encore des croquis grossiers ;
- vérifier le respect reduced-motion là où motion existe ;
- inventaire des destinations secondaires restées visuellement anciennes.

## Contraintes
- contrôles exacts et étroits ;
- pas de linter “bruyant” qui génère des faux positifs ;
- ne pas casser la CI actuelle ;
- intégrer seulement après validation du principe avec Work lors de l'intégration finale.

## Livrables
- scripts/outils isolés ;
- rapport lisible ;
- tests des contrôles ;
- documentation des limites.

---

# CHANTIER E — Contracts & Integration Kit

Créer des contrats explicites pour permettre à Work d'intégrer plus tard sans surprise :
- `docs/contracts/ANATOMY-V2.md`
- `docs/contracts/EXERCISE-MEDIA-V2.md`
- `docs/contracts/MAP-V2.md`
- `docs/contracts/CLAUDE-WORK-ALIGNMENT.md`

Chaque contrat doit préciser :
- entrées ;
- sorties ;
- types Kotlin ;
- erreurs ;
- lifecycle ;
- threading/coroutines si applicable ;
- performance ;
- persistance ;
- confidentialité ;
- accessibilité ;
- dépendances ;
- points d'extension ;
- hypothèses ;
- version du HEAD Work observée.

---

# Ce que Claude ne doit PAS faire

- ne pas refaire Aujourd'hui, Santé, Progrès, Assistant ou la navigation principale ;
- ne pas modifier le design system central pendant que Work le reconstruit ;
- ne pas modifier la base de données principale sans nécessité contractuelle forte ;
- ne pas toucher aux workflows de release ;
- ne pas créer de nouvelle bêta ;
- ne pas pousser sur la branche Work ;
- ne pas “aider” Work en modifiant ses fichiers lorsqu'il voit un problème : consigner le problème
  dans cette branche et adapter ses propres contrats.

---

# Ordre conseillé

1. Lire les lois et la directive V2.
2. Créer le registre d'alignement et noter le HEAD Work courant.
3. Définir les contrats A/B/C avant d'implémenter.
4. Développer Anatomy Engine + Exercise Media Engine.
5. Développer MapLibre/Outdoor Lab.
6. Construire Visual Quality Gate.
7. Re-vérifier le HEAD Work et ajuster les contrats.
8. Tester les sous-systèmes.
9. Produire un rapport d'intégration final, sans merger dans Work.

## Critère de réussite

Claude doit pouvoir remettre à Work plusieurs “salles des machines” prêtes à brancher, sans que
Work ait dû ralentir sa construction principale ni découvrir tardivement que les dimensions,
interfaces ou contraintes ne correspondent plus.
