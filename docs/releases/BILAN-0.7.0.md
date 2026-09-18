# Programme Sport 0.7.0 · essai 2

Cette version relie la progression aux prochaines prescriptions et remplace la réduction uniforme après interruption par une reprise fondée sur les exercices réellement effectués. Le cahier des charges initial et les compléments restent applicables. La V1 complète reste à terminer.

## Nouveautés

- **Progrès → Consulter le journal → Préparer la suite de cette séance** : crée une nouvelle proposition à partir d’une séance guidée conservée. Les suites des trois dernières séances ayant du travail principal peuvent également participer aux propositions d’Aujourd’hui. Aucun entraînement n’est enregistré par cette préparation.
- **Charge ajustée dans la nouvelle proposition** : deux réussites comparables, avec toutes les séries, technique maîtrisée et RIR réel suffisant, peuvent conduire au prochain palier confirmé du matériel. Trois séances comparables sur quatre avec toutes les séries sous la cible peuvent conduire au palier inférieur confirmé. Une seule baisse conserve la charge ; aucune masse intermédiaire n’est inventée.
- **Reprise par exercice** : après 7 à 13 jours sans exposition comparable, les étapes visent environ 70 %, 80 % puis 90 % de la dose antérieure fiable. Entre 14 et 27 jours, la reprise structurée commence par une réduction de volume de 30 % et remonte selon les mêmes vérifications. La charge reste celle de la référence ; répétitions, durée ou distance sont réduites. L’arrondi des petites séries peut éloigner le volume réel du pourcentage affiché.
- **Les étapes dépendent du réalisé** : consultation, repos choisi, échauffement seul, série partielle, douleur, technique dégradée ou marge inconnue ne font pas avancer automatiquement la reprise. Pour le travail en répétitions, le RIR et la technique doivent être renseignés ; pour le travail en durée/distance, l’effort déclaré est comparé à celui de la référence. Après trois étapes confirmées, la dose de référence peut être reproposée.
- **Au moins 28 jours sans exposition comparable** : les anciens records restent historiques. Une nouvelle prise de repères fiable est nécessaire pour les réutiliser comme base d’une proposition ordinaire. Une activité externe ou un autre exercice ne réinitialise pas artificiellement cette référence spécifique.
- **Aperçu protégé** : les modifications figurent dans la fiche de la séance avant démarrage. Si le matériel ou les données changent entre l’aperçu et le lancement, la prescription doit être revue. Le message reste visible dans l’aperçu et aucune séance n’est lancée silencieusement avec d’autres cibles.

Les séances en cours et les anciennes prescriptions restent intactes. Corriger une série historique recalcule les phases de reprise à partir des valeurs corrigées ; l’ancienne valeur reste dans l’audit.

## Vérifications

**184 tests réussis**, sans échec ni test ignoré : 119 tests moteur, 19 tests des services/cartes et 46 tests Android locaux. Android Lint ne signale aucune anomalie. La construction complète a réussi en 222,2 secondes. Signature identique à celle des versions précédentes de l’essai 2.

Contrôles : seuils 7/13/14/27/28 jours, progression 70/80/90, interruptions répétées, valeurs futures écartées, marge/technique inconnues, correction rétroactive, données absentes, doses mixtes, palier matériel, répétition sans écriture, aperçu devenu obsolète, export/restauration et migrations.

Moteur 0.7.0, schéma local 8, pack d’exercices 1.3.0. Les seuils de reprise sont des règles du cahier des charges ; les règles de calcul et leurs limites sont détaillées dans `docs/PLANIFICATION-0.7.0.md`. Les captures utilisent des données synthétiques qui ne sont pas ajoutées à l’application installée. Les tests cartographiques existants sont réexécutés ; aucun nouveau calcul réseau de 200 km n’est revendiqué.

## Installation

Exporter le journal JSON depuis Profil, puis installer **Programme-Sport-0.7.0-essai2.apk** par-dessus **Programme Sport · essai 2**, sans désinstaller. Même identité et même certificat que 0.4.2, 0.4.3, 0.5.0 et 0.6.0 ; code de version 10. Le passage du schéma 7 au schéma 8 conserve les données et les corrections.

Pour 0.4.1 ou un brouillon antérieur, conserver l’ancienne application, exporter son JSON et le restaurer dans l’essai 2 installé à côté. Les sauvegardes avec les nouveaux détails d’adaptation nécessitent un lecteur compatible avec le schéma 8.

## Limites et suite

La hausse et la baisse automatiques de charge concernent le travail principal en répétitions, sur une prescription comparable et un matériel confirmé. La progression par variantes, les cycles complets course/ruck, la gestion anatomique avancée de la fatigue et les intégrations Health Connect/Strava restent à terminer. Le créateur manuel conserve les cibles explicitement saisies : une séance habituelle incompatible avec une reprise est refusée ; une prise de repères explicite reste possible.

Un repos réel absent reste inconnu ; la comparaison s’appuie alors sur le repos prescrit. Les variations de matériel, les prescriptions ambiguës ou les doses mixtes ne reçoivent pas de réduction automatique chiffrée. Les seuils de marge constituent des garde-fous logiciels, pas une mesure de récupération physiologique. La recette physique de cette version sur le Galaxy S25+ reste à faire.

Les cartes, le GPX, les 200 fiches, le lexique, les corrections et le suivi par exercice restent inclus. Topo 25 reste consultée dans le visualiseur officiel. Toutes les exigences ouvertes sont conservées dans `docs/COUVERTURE.md`.
