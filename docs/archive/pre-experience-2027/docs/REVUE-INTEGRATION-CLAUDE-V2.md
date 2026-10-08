> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/REVUE-INTEGRATION-CLAUDE-V2.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `78ab1d24ab7731aa8a0856faf91473f2dd1b7c84`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/REVUE-INTEGRATION-CLAUDE-V2.md), pas depuis ce dossier d’archive.

---

# Revue d’intégration V2 — Work / Claude

## Reprise du 8 octobre 2026

Work vérifié sur `b33b910`, descendant exclusivement documentaire du produit Run57 `a5616c75`.
Claude revérifié en lecture seule sur **`ef70fb3f6a0ddce7018a3ed8169be2a50b20bc17`** :
`INTEGRATION-REPORT.md`, `INTEGRATION-REPORT-PHASE2.md` et `CLAUDE-WORK-ALIGNMENT.md` relus.
Aucun nouveau checkpoint ni nouvelle différence à intégrer. Le transfert de Run57 est désormais
résolu et les octets vérifiés ; preuve : [run57-local-delivery.json](evidence/v2/run57-local-delivery.json).

**Portée des décisions A/B/H :** le renderer Work est conservé pour la recette de cet APK.
Il n’est pas déclaré cible premium définitive. Moteur anatomique, taxonomie, sélection/persistance,
renderer, postures et matériel se comparent séparément. Le nouveau chantier visuel anatomique
2027 et sécurité/praticabilité Outdoor sera arbitré à chaque checkpoint Claude réel :
garder, prendre ou combiner selon le gain objectif. Les risques de l’index/navigation identifiés
dans la revue restent des faits à traiter, pas une raison de rejeter par principe un travail futur.
Aucune intégration propriétaire Garmin prioritaire ; export/handoff génériques conservés.

**Validation consolidée :** Run57 est vert sur Work `a5616c75` (2 015 tests, APK signé
et audité). Avant la remise, les deux HEAD ont été revérifiés à 23:19 UTC : Work inchangé,
Claude toujours `ef70fb3f6a0ddce7018a3ed8169be2a50b20bc17`. Les deux rapports lus sur ce
HEAD restent donc ceux comparés ci-dessous ; aucun nouvel apport à intégrer ni fusion globale.
Le seul blocage restant concerne le transfert du ZIP, consigné dans `evidence/v2/run57-ci.json`.

7 octobre 2026. Base Work distante vérifiée :
`347fe2cf1407f4879d05d7ddf954473282d6c9a8`.
Branche Claude consultée **en lecture seule** : `claude/v2-specialized-systems`,
`d16ebf1ebbe790f22de2c675ad00876b4f4e3d84`.
Les deux références d’entrée sont `docs/contracts/INTEGRATION-REPORT.md` et
`docs/contracts/CLAUDE-WORK-ALIGNMENT.md` sur ce commit. Contrats Navigation, Route Export,
Visual Quality, adaptateur WorkOutdoor et sources index/navigation/contrôle relus.
Aucune écriture ni fusion sur la branche Claude. Aucun module ajouté automatiquement.

Relecture avant consolidation : Claude a avancé sur
`26c24e33e19fda9f84ffe71df25492e8fd6f06e6` (fabrique de médias H). Les deux rapports
d’entrée ont été relus sur ce nouveau SHA ; leur contenu A–G est inchangé. Contrat
`MEDIA-FACTORY-V2.md` et rapport des poses `media-factory-report-3d66b68.md` consultés.

Relecture après Run56 : `ef70fb3f6a0ddce7018a3ed8169be2a50b20bc17`, les deux rapports
obligatoires et le nouveau `INTEGRATION-REPORT-PHASE2.md` sont consultés. Ce dernier commit
ajoute la matrice des neuf retours Run50 et l’alignement au HEAD Work `347fe2c`, sans nouveau
moteur produit. Les avertissements D et l’export qu’il cite sont corrigés par Work dans
`122a2bf` ; ne pas lire ses constats historiques comme l’état du nouveau HEAD. La revue relève
un manque réel de test UI de pause/sortie/recréation/reprise. Un parcours est ajouté dans
`LiveEditJourneyTest`, sans changer la séance. **3/3 cas réussis (API 34/35/36)**, identité et résultats enregistrés inchangés ; preuve `checkpoint-10-pause-recreation.json`.
Les autres arbitrages ci-dessous sont maintenus ; aucune fusion globale ni écriture Claude.

## Comparaison et décisions

| Système | Work déjà présent | Apport Claude, vérifications et performances rapportées | Décision pour la candidate |
|---|---|---|---|
| Anatomie A | Atlas vectoriel V2, 19 zones métier `BodyLocation`, douleur et restrictions persistées | 141 structures, sélection fine, pont vers les zones ; 28 tests. Chargement 240 ms à froid / 36 ms à chaud, toucher 4,5 µs, mesures JVM Claude | Garder l’écran Work. Le stockage des sites fins n’est pas défini par le modèle actuel ; l’ajout exige une migration et un chargement hors fil principal. Aucune précision anatomique nouvelle prétendue livrée. |
| Exercices B | Figures volumiques, poses et consignes réellement accessibles ; correction traction CP6 | Résolveur/licences, figure posée ; 10 tests, environ 0,85 ms par figure JVM. Manifeste **vide**, aucun média réel | Garder le renderer Work et ses poses. Une seconde géométrie n’apporte pas de média ni de meilleur parcours démontré. Ne pas annoncer vidéo ou média sous licence absent. |
| Carte C | MapLibre Native, offline, consentements réseau, parcours segmentés, profil inspectable | Index complet et synchronisation carte/profil, style ; 11 tests. Index 5 339 points : 1,4 ms ; carte→profil 16,6 µs, profil→carte 0,3 µs | Intéressant pour une évolution, pas adopté en bloc : construction de grille non bornée sur la boîte englobante de chaque arête, recherche en longitude non ajustée à la latitude, interpolation naïve à l’antiméridien. Les données GPX admises par Work peuvent produire ces cas. Le gain de laboratoire ne prouve pas la robustesse des imports ni les performances Galaxy. |
| Navigation F | Opt-in réel, permissions, horloge monotone, précision, progression prudente, tests CP7 conservés | Continuité temporelle et index ; simulation publique ±8 m : disponibilité 100 % contre 51,9 %, distance restante 100 % contre 18,8 %, 37 µs contre 3,8 ms par position sur la JVM Claude | Ne pas remplacer pendant cette consolidation. Les seuils et le sens de « fiable » diffèrent : précision inconnue substituée, seuil d’imprécision différent, raccord de tronçons toléré à 25 m contre exigence Work de continuité géométrique. Une connexion n’est pas prouvée par un petit écart. Reprendre plus tard l’idée de continuité avec index borné et invariants Work inchangés. Aucune relance des tests Outdoor déjà validés. |
| Contrôle visuel D | Tests Compose V2, captures et contrôles statiques existants | Analyse Kotlin étroite, calibrée sur vrais anciens HEAD Work ; 28 tests | **Adopté** dans `tools/v2/quality`, exécuté strictement dans le build Preview. Les 7 avertissements de la base ont été traités : 4 primitives reliées à `rememberSportMotion`, réponse Assistant ouvrant ses options au toucher, 2 destinations utilisant des cartes de navigation au lieu d’une flèche comme valeur de mesure. |
| Export G | Export GPX planifié, multi-segments, provenance, aucun temps d’activité inventé | Signalement exact des nombres en notation scientifique près de Greenwich ; modèle d’export plus large et handoff | **Correction reprise dans l’export existant**, sans nouveau module : décimaux sans exposant ni arrondi fixe, textes XML valides, étapes nommées `<wpt>` avant la trace. Aucun service externe, format d’activité ou handoff montre ajouté. |
| Fabrique H, nouveau HEAD | Rendu Compose des poses, consignes, étapes, bancs/machines/murs et matériel dans `drawSketchEquipment` | 875 médias / 1 750 SVG / 11,3 Mo produits depuis les mêmes poses ; 9 tests annoncés, aucune illustration pédagogiquement validée. 21 séquences signalées pour proportions, 57 variables ; 48 appuis non dessinés par la fabrique | Ne pas embarquer ces SVG : ils reproduisent les poses et perdent une partie du matériel déjà dessiné par Work. Conserver les alertes de proportions pour la relecture pédagogique, sans les présenter comme résolues ni comme un avantage du nouveau renderer. Les appuis manquants décrivent la fabrique H : Work dessine bien banc/barre, mur et box (sources relues). |

Ces chiffres de performance sont **ceux rapportés par Claude**, non remesurés sur le Galaxy.
Ses tests JVM ne constituent pas un gate Android intégré. L’index C ne relie pas les géométries
lui-même ; les réserves concernent sa robustesse et les décisions de navigation prises dessus.

## Preuves de l’adoption ciblée

- Contrôle D : **28/28 tests**, zéro ignoré, y compris les quatre validations historiques.
  Le contrôle strict sur l’arbre corrigé indique zéro erreur et zéro avertissement.
- Export : les deux nouveaux tests exécutés contre le **vrai `RouteMath.gpx` de `347fe2cf`**
  échouent sur `5.0E-4` et un caractère XML interdit. Preuve compacte :
  [checkpoint-9-gpx-baseline.json](evidence/v2/checkpoint-9-gpx-baseline.json).
  La vérification corrigée conserve les coordonnées exactes, segments séparés, noms échappés,
  étapes, locales française/américaine et absence de temps inventé. Le parseur Work conserve
  la géométrie à la relecture ; il n’importe toujours pas les `<wpt>` comme étapes éditables.
- L’assertion d’ouverture du menu par toucher est ajoutée au parcours Assistant existant.
- Les résultats groupés et le verdict du gate distant sont consignés dans
  [GATE-V2-RUN53.md](GATE-V2-RUN53.md), sans les assimiler à une recette physique.

## Recouvrements et limites conservées

La candidate reste 0.46.0 / 56. Aucun changement de dépendance, ABI, schéma chiffré,
signature, permission, source réseau, calcul sportif ou contrôleur GPS. Les quatre ABI
existantes restent présentes : le gain de taille d’une variante arm64 seule est réel mais
n’est pas nécessaire pour corriger les familles observées ; ne pas confondre taille native
décompressée et taille de l’APK livré.

Le constat historique de l’archive de références tronquée est maintenu ; le scanner du dépôt
n’est ni affaibli ni déclaré vert en totalité. Les captures fournies par l’utilisateur dans
la conversation et `REFONTE-RADICALE-V2.md` restent les références, sans accès Figma en ligne.

Les retours 0.43 / Run50 / Run51 restent obligatoires : archives Santé volumineuses, dates
source, inspection tactile, pause/reprise, programmes retrouvables, Assistant généraliste,
géométrie Outdoor honnête, vraie carte offline, SQLCipher/provenance/sauvegarde/restauration
et couverture Samsung explicite. Aucun résultat de cette revue ne les efface.
