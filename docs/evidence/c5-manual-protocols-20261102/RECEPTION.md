# C5 — six mesures manuelles D35

Lot fonctionnel vers #285 : depuis une capacité C6, choisir un protocole exact, saisir une mesure réellement faite, la relire, confirmer son ajout au journal canonique, puis relire sa preuve en C3/C4 et sur la page de l'ambition.

## Filiation

- Convergence Progrès `37fdf1e70fdb3bd472e7400136f9401d944e8aa1`.
- Domaine additif `0e1f015a945183142a7cc0a716d3388aee38bbc2` (conditions typées nullable, ancien JSON inchangé).
- Santé `3e01648928f9ad910d70c6116f99834eb0805a74` reçue par merge ; aucun lecteur Santé modifié.
- Backend qualifié `5f98959ae8504d5039408efdaf1cd1f79e0dff20` reçu par merge ; aucun sous-lot ultérieur reçu.
- Callback MainActivity isolé, auteur C3 : source `489638785`, reçu comme `9f37df0da`.
- API canonique, auteur stockage : source `bca0b479e8a9b956993fa018720cf9b416ec4ee9`, reçue comme `b9693b7ab`. Les fichiers correspondent aux quatre tests Room qualifiés.

## Contrat

Les six protocoles sont `split_longitudinal_gap`, `split_straddle_gap`, `side_plank_hold`, `squat_bodyweight_max`, `run_continuous_minutes`, `ascent_rate_segment`. Leur ID, version, unité et contexte restent ceux du catalogue D35. Les champs sont déclarés par la personne ; aucune valeur, date, heure, condition de mesure ou attestation n'est préremplie à partir de C6. Le fuseau configuré est affiché et utilisé par le même contrôleur. La conversion civile réutilise CivilInstant : une heure inexistante est refusée ; une heure répétée exige un des deux décalages réels, sans changer l'heure déclarée.

La saisie et l'aperçu restent volatils. Seule la confirmation appelle `appendManualTest`, transaction append-only avec refus des collisions, altérations, tombstones et identités guidées. Un retry identique retourne le même fait. Le résultat a `attempt=null`, `warmupDose=0` ; aucune activité, séance ou série guidée n'est créée. Les anciens résultats restent byte-identiques et les anciennes versions sont présentées sans comparaison automatique.

Les conditions de comparaison C6 utilisent le backend fermé ; aucune prose n'est parsée. Une mesure sans méthode prescriptive, telle la vitesse ascensionnelle, reste une mesure. C3 décide si une mesure comparable manque ; aucune question n'est réintroduite quand une preuve réelle suffit.

## Vérification ciblée

23 méthodes distinctes démontrées vertes : 8 AmbitionProtocols, 7 contrôleur, 3 UI, 1 vraie MainActivity, 4 Repository. Les huit tests purs ont été exécutés avant le raccord app et leurs sources n'ont pas changé depuis. Les quatre tests Room valident création/retry après réouverture, tombstone et collision guidée, entrées invalides sans écriture, concurrence.

Premier défaut démontré : ancien adapter `currentHead("test")` incompatible avec sa whitelist. Corrigé en API propriétaire dédiée, sans élargir currentHead. Le test Hub attend explicitement la fin Compose après une nouvelle requête ; ses assertions de refus d'ID inconnu restent intactes.

Pas de suite générale, build APK ou appel IA. Les parcours Android ici sont Robolectric, pas une qualification de matériel physique.

HEAD distant contrôlé avant livraison : candidate `3e01648928f9ad910d70c6116f99834eb0805a74`, branche Claude `ccr-2063f853-zxv9rl` au SHA `dcbf8e6a89506f0d358c8cb583f29ba748757727`. Aucun delta Claude supplémentaire reçu.


### Passage final et preuves réutilisées

Le dernier run exécute uniquement les deux méthodes dont le sélecteur a changé : parcours UI DST et vrai MainActivity, 2/2 verts en 1 min 9 s. Le XML UI final contient donc cette seule méthode. `previous/TEST-UI-before-unmerged-selector.xml` conserve les deux autres méthodes UI vertes sur la production finale ainsi que l'ancien rouge du nouveau test, avant correction du sélecteur. Ce report est conservé intact : il n'est pas présenté comme un report de classe entièrement vert. Les sélecteurs finaux ciblent l'arbre non fusionné du supportingText et comparent sa phrase complète ; aucun comportement ni assertion de garantie n'est supprimé.

Le contrôleur 7/7 et Repository 4/4 sont conservés dans leurs XML acquis. Le test de changement d'heure prouve le refus sans choix, les deux instants pour 02:30 Europe/Paris et le refus du trou de printemps même avec un décalage déclaré. Le parcours UI prouve les deux choix non précochés, l'invalidation de la revue après changement de choix et la conservation de l'heure. Le parcours Main utilise un fuseau Europe/Paris configuré et vérifie l'instant canonique, puis C3, C4, la page et une seconde connexion Room.

Revue parent : favorable au contrat append-only et à la séparation revue/confirmation ; réserve DST corrigée avec CivilInstant et preuves ciblées. Les résultats backend D35 (23 méthodes, incluant les deux tests domaine) sont acquis séparément au commit source `5f98959ae` ; ils ne sont pas additionnés aux 23 méthodes de ce reçu.

Le HEAD cible a avancé à `2464e4f75cd2bffc4a6992ac12adb3ae21c4b6e4` (packaging pédagogique indépendant) pendant la qualification. Lecture/fetch seulement, aucune réception additionnelle ; Santé `3e016489` est conservée dans l'histoire testée de ce lot.
