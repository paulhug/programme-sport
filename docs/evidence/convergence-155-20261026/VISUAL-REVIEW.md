# Revue sélective L-CL-38 — 26 octobre 2026

Source `d6ef82ac70c7bf0e06d92108290a7ef4a035eaf9`, base `ad66e482037a17223ef6211185eb006355047f1a`. Revue Codex des images livrées, étape par étape, contre `content/src/main/resources/base-fr.json`, les specs et les accessoires. Planches `review-0..2.png` : gauche à droite, étapes dans l'ordre. Rendus individuels et vignettes clair/sombre dans `../grokbot/croquis-20261025/L-CL-38/rendus-themes/`. Revue visuelle de synthèses, **pas une validation biomécanique professionnelle ni une preuve Galaxy**.

| Posture | Décision | Observation / limite |
|---|---|---|
| arnold_press | AUTHORED 2D | Haltères devant les épaules, ouverture en chandelier puis montée et retour inversé ; banc/dossier dans la spec. Face : assise et paumes raccourcies, rotation schématique du manche ; pas un guide 3D. |
| cable_lateral | AUTHORED 2D | Poulie basse opposée, poignée devant la cuisse, bras latéral puis retour ; un seul côté, consigne des deux côtés conservée. |
| pec_deck | AUTHORED 2D | Appuis d'avant-bras et leviers visibles, fermeture puis réouverture, assise stable ; axe machine schématisé. |
| reverse_pec_deck | AUTHORED 2D | Vue dos, ouverture horizontale puis retour ; coussin poitrine/support présent, mouvement distinct du pec-deck. |
| hip_abduction | AUTHORED 2D | Assise et appuis externes visibles ; genoux s'écartent puis reviennent, sans substitution par le tronc. |
| hip_adduction | AUTHORED 2D | Départ écarté, appuis internes, fermeture puis retour ; sens distinct de l'abduction. |
| pallof | AUTHORED 2D | Traction latérale, mains du sternum vers l'avant puis retour, thorax conservant son orientation ; résistance à la rotation expliquée par le texte. |
| cable_fly | LEGACY conservé | La candidate ramène les mains vers le bas, pas devant la poitrine comme prescrit. Les pieds parallèles ne montrent pas les appuis décalés du catalogue. Pas de remplacement automatique de l'ancienne planche. |
| woodchop | NONE conservé | Diagonale visible, mais mains séparées autour de la poignée alors que la prise est à deux mains ; appuis très rapprochés. Réserve de fidélité, non manque de capacité moteur. |
| db_fly | NONE, revue renforcée non acquise | Projection de dessus ambiguë pour la fermeture en profondeur au-dessus du sternum et les appuis ; la seule présence d'un banc et d'haltères ne démontre pas le geste. |
| thoracic | NONE, revue renforcée non acquise | Se lit comme une assise ; les deux genoux ne se distinguent pas. Leur superposition et leur maintien pendant la rotation ne sont pas démontrés. |
| turkish_getup | NONE, revue renforcée non acquise | Départ sans genou fléchi lisible ; coude → main → bassin et retour non montrés. L'haltère est conforme au catalogue actuel : ce n'est pas le motif du refus. |
| hip90 | NONE, refus maintenu | Trois quarts et bascule des hanches améliorés par rapport au profil refusé ; une jambe reste occultée et la bascule simultanée des deux genoux insuffisamment lisible. Comparer aussi `../graphics-convergence-20261026/hip90-comparison.png` ; la nouvelle image ne lève pas le défaut concret. |

Les six specs réservées sont dans `candidates/`, hors classpath produit. Le registre et le verrou source complets sont conservés à côté. Le verrou produit contient seulement les lignes source des sept admissions (30 images), sans recalcul de signatures. La nouvelle admission est chaînée au véritable SHA-256 du registre L-CL-36 inchangé ; le reçu GUIDE L-CL-37 reste chaîné séparément à L-CL-36, sans falsifier son empreinte pour lui faire suivre L-CL-38.

Les déclarations restent exactement celles des six exercices sans posture admise, avec leurs nouveaux motifs ; les consignes du catalogue sont intactes. Les sept guides complets, six candidats 3D et deux machines bloquées sont inchangés. Les anciennes ressources row/RDL restent dans leur cohorte de postures verrouillées.
