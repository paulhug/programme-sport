# Réception graphique consolidée — Codex, 25 octobre 2026

**Verdict de livraison : dépendance Galaxy ou propriétaire.** Les sources consolidées sont prêtes pour qualification finale ; aucune APK nouvelle n’est produite, signée ou publiée. La variante Samsung et la recette physique ne sont pas qualifiées ici. Le workflow historique refuse actuellement la branche de refonte : voir `QUALIFICATION.md`. Le nom du dossier suit les reçus Experience v3 ; l’exécution de cette réception est datée du 25 octobre UTC.

## Identité et périmètre

- Intégration : `claude/ux-refonte-20261025`, parent vérifié `55dae6ec8ce907bd009217f1ec204825d05a0d21` (égal au distant avant travail et avant publication).
- Code : `claude/moteur-figures-20261025` à `3afb1a907a7d1bfe43c570e436696621cd2c89bf`.
- GrokBot : `grokbot/lcl37-guides-motions-20261025` à `26e1fac657119e4b1b5fc8146aa7a0e7584f6c25`.
- SHA de convergence : le commit portant ce reçu et le relais, publié avec un seul parent sur la branche ci-dessus ; `git rev-parse HEAD` donne son identité complète. Le message de livraison donne ce SHA immuable. Aucun historique source fusionné, aucune branche source modifiée.

Réception sélective du moteur Code : AuthoredPose2027, AuthoredWorld2027, FrontKit2027, FrontRig2027, trois fichiers de tests et leurs preuves. Les treize scènes de démonstration restent des tests, pas des postures du catalogue. Le moteur reçu conserve aussi les champs de changement L-CL-36 ajoutés dans v3. Les fichiers de moteur sont identiques aux blobs Code. `SOURCE-BLOBS.json` donne les blobs Git et SHA-256, y compris les différences intentionnelles avec GrokBot (registres d’admission, séparation des candidats, conservation des contrôles stricts plutôt que ses exceptions pending).

## Admissions et candidats

| Éléments | Décision et raccord effectif |
| --- | --- |
| `bar_row`, `bar_rdl` | Guides complets admis : Guides, mouvements 2D/3D, vignettes et revue effective. Étapes, retour, contacts, fautes, vues et rendus relus. |
| Les cinq guides antérieurs | Conservés : bench, deadlift, pullup, pushup, back_squat. Total admis : **sept**. |
| reverse_lunge, strict_press, hip_thrust, front_plank, dips, goblet_squat | Six candidats : 2D disponible, 3D insuffisante. Absents de Guides/of et des vignettes publiques. `ofCandidate` et `candidateScene` explicites pour les outils de réception. |
| leg_press, lat_pulldown | Toujours bloqués : matériel/moteur, pas de mouvement complet admis. |
| Treize scénarios Code | Capacités du moteur uniquement, aucune admission automatique. |
| hip90 | Admission différée, comparaison visuelle ci-dessous. |

Les six candidats gardent leurs limites précises : fente asymétrique ramenée à deux chevilles alignées ; strict press avec coude hors plage au rack ; hip thrust sans appui banc verrouillé ; planche sans avant-bras/symétrie fidèles ; dips avec épaule/cheville hors plage ; goblet squat avec coude/dorsiflexion hors plage. Les ressources JSON et modèles sont conservés, sans les présenter comme guides complets.

Les deux anciennes postures row/RDL restent dans la cohorte `postureEntries`, avec leurs fichiers et leurs verrous inchangés. La revue effective superpose seulement deux admissions GUIDE, dans un nouveau reçu chaîné au SHA-256 de L-CL-36. Les tests de cohorte vérifient toujours exactement les **185 postures** admises et embarquées ; ce n’est pas une exception pending. L’affichage effectif compte 183 AUTHORED, 7 GUIDE, 3 LEGACY, 10 NONE.

La réception a révélé une omission réelle dans le raccord des deux guides : aucune lecture articulaire 3D. Correction limitée à `Readings3D` : coude/hanche pour row ; genou/hanche/coude pour RDL, avec les mesures existantes du gréement. Le test initial en échec est conservé dans le reçu ; son assertion n’a pas été réduite et il réussit après correction.

## Comparaison hip90

Voir `hip90-comparison.png`, obtenue à partir des SVG : première ligne = trois étapes du scénario Code sur le moteur intégré ; lignes suivantes = quatre étapes GrokBot L-CL-38.

- GrokBot : profil, jambes presque superposées et presque inchangées ; les bras rendent les étapes différentes. Cela ne rend pas la rotation alternée des hanches compréhensible.
- Code : orientation trois quarts et déplacement latéral des genoux plus lisibles ; néanmoins une jambe est largement occultée et la position des deux jambes à 90/90 n’est pas suffisamment explicite. Le scénario montre une capacité d’assise/rotation, pas une posture complète recevable.
- Décision : **aucune admission hip90**. Le JSON, l’admission proposée et le verrou L-CL-38 restent des copies candidates dans `candidates/`, hors ressources de production et hors chaîne de verrous. Les déclarations existantes restent en place. Aucun verrou régénéré.

## Vérification proportionnée

`TEST-RECEIPT.json` : **83 cas distincts réussis au dernier passage applicable**, dédoublonnés entre les étapes de réception. Pas de campagne générale. Java/Gradle/SDK Android déjà opérationnels ; `--dependency-verification strict` conservé partout. Compilation `:app-ui:compileDebugSources` réussie, variante standard uniquement.

- Moteur et compatibilité : 32 cas initiaux réussis, dont **1 486 SHA-256 SVG historiques inchangés** et **72 rendus L-CL-36 identiques** au moteur de `55dae6ec`. Référence L-CL-36 calculée avant intégration dans un dossier temporaire ; son contenu est archivé ici, sans remplacer les verrous du dépôt.
- Admission : 101 phases nominales par nouveau mouvement ; os, contacts, symétrie et limites. Contrôles existants des guides, consignes mesurées, erreurs dessinables, vignettes, explorateur et parité des registres appliqués aux sept guides.
- Android : **8 tests** ciblés réussis. Fiches row/RDL réelles → étape suivante → faute et texte de correction → fermeture → ouverture/fermeture 3D → retour ; trois parcours anciens conservés ; recyclage des vignettes clair/sombre ; peinture native des sept guides et muscles.
- `pipeline.json` : **214 images** rendues/compilées/peintes par Android Canvas CPU Skia, vues/phases/fautes et deux thèmes. Planche `admitted-guides-native-skia.png` inspectée. Ce n’est ni un budget GPU ni une mesure Galaxy.
- `V3-PRESERVATION.json` : sources Aujourd’hui, carte/itinéraires, Santé/worker, Assistant, suppression/programmes, configuration CI et ressources/verrous protégés **identiques au parent**. Les **97 cas v3** sont réutilisés pour ce même code, sans être ajoutés aux 83 nouveaux cas ni présentés comme relancés. La compatibilité du moteur graphique est contrôlée séparément.
- Audit des dépendances CI : `tools/check_ci_supply_chain.py`, 17 workflows, zéro constat. Aucun workflow lancé ou modifié.

Les figures restent des synthèses non relues professionnellement ; la 3D reste nommée prototype. Aucun visa Claude nouveau n’est inventé. Les reçus source Code/GrokBot sont conservés comme leurs preuves d’origine, distinctes de la présente réception Codex.

## Gestes à faire sur Galaxy, après autorisation d’une candidate installable

1. Depuis la bibliothèque/catalogue, chercher « Rowing barre penché », ouvrir la fiche. Vérifier la vignette, parcourir les étapes puis le retour ; les pieds restent stables et la barre monte vers le bas du torse.
2. Choisir la faute du dos arrondi, lire la correction, fermer. Ouvrir la 3D, essayer profil/trois quarts/face/dessus, choisir la flexion du coude et changer de phase. Fermer, revenir au catalogue.
3. Ouvrir le soulevé de terre roumain (`bar_rdl`) : vérifier charnière des hanches, barre près des jambes, les deux fautes et leurs corrections. Explorer les lectures hanche/genou/coude en 3D, puis revenir.
4. En thème sombre et grand texte, répéter ces deux ouvertures ; vérifier les vignettes et libellés. Ouvrir ensuite un ancien guide (pompe ou squat) et vérifier son maintien.
5. Ne pas attendre de guide complet pour les six candidats ni pour les deux machines. Hip90 doit conserver son statut antérieur, sans la nouvelle démonstration candidate.
6. Reprendre les gestes v3 déjà décrits dans `../experience-v3-20261026/RECEPTION.md` pendant la recette physique, sans confondre les preuves synthétiques avec une validation du téléphone.
