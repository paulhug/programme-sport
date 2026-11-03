# Réception intégrée source18

Source `d5508548576cb00913c93b6919eb8e530cfc8a35`, arbre `528d396eae4c7d10b9ca2f5d53329796833b85d1`. Compilation Android complète réelle avec SDK Samsung officiel : PASS15m24s,119tâches exécutées, sept exports de runtime,11 429 fichiers source inchangés. Les reçus de compilation sont dans `compilation/`.

La première tentative, avant compilation Kotlin, refusait un fichier de cache OneDrive non régulier. La reprise utilise un checkout et un cache temporaires hors synchronisation, sans changement de source ni suppression du cache initial. Le log brut et son empreinte sont référencés par `compilation/BUILD.json`.

Réceptions sans overlay produit : Assistant68/68, Santé3/3, Studio/Staging4/4 et guidage6/6. Les XML/provenances et limites de chaque groupe sont conservés dans leurs sous-dossiers. L'exit OS du groupe Santé est irrécupérable ; ses trois XML et résultats finaux ont été récupérés sans rejeu. Les autres groupes ci-dessus ont un exit0 observé.

Chemin/Progrès :17cas verts et un échec de sauvegarde du brouillon au parcours protocole ont été récupérés. Ce résultat intégré brut reste inchangé. Le probe et le chemin de code identifient une contrainte de synchronisation des répertoires Windows. Une fixture mémoire explicite a ensuite permis de recevoir le parcours complet avec la vraie Room réouverte, sans qualifier la durabilité du brouillon chiffré. L'oracle trop large qui attribuait la mesure de préhension à toutes les capacités est remplacé par des vérifications de leurs sources distinctes. Voir [preuves, diagnostics et limites](../journeys-source18-20261103/README.md).

Ces résultats ne couvrent pas les deltas ultérieurs : coût/transport borné, périodes Santé, nettoyage Outdoor, Binder, GPS et KeyInfo. Ils n'impliquent aucun essai physique, aucune nouvelle APK, ni visa final. Candidate16 et acquis physiques12 restent à leur source exacte.
